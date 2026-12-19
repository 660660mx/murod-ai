package uz.m1.v5

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
import android.provider.Settings
import android.view.Choreographer
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import uz.m1.v5.diag.Diag
import uz.m1.v5.diag.DiagOverlay
import uz.m1.v5.input.CursorView
import uz.m1.v5.input.HandInput
import uz.m1.v5.kernel.Feature
import uz.m1.v5.kernel.QualityGovernor
import uz.m1.v5.kernel.TrackFrame
import uz.m1.v5.screens.HomeScreen
import uz.m1.v5.screens.Screen
import uz.m1.v5.track.TrackingEngine
import uz.m1.v5.ui.dp

/**
 * Yagona oyna. Bo'limlar ([Screen]) stek bo'lib almashadi; kamera va modellar faqat
 * joriy bo'lim so'raganda ishlaydi. Asosiy oqim faqat chizadi: kuzatuv o'z oqimida.
 */
class MainActivity : ComponentActivity(), Choreographer.FrameCallback {
    private lateinit var root: FrameLayout
    private lateinit var content: FrameLayout
    private lateinit var preview: PreviewView
    private lateinit var cursor: CursorView
    private lateinit var diag: DiagOverlay
    lateinit var hand: HandInput; private set
    private lateinit var engine: TrackingEngine
    private val governor = QualityGovernor()
    private val stack = ArrayList<Screen>()
    @Volatile private var current: Screen? = null
    private var lastGovernor = 0L
    private var resumed = false

    /** Bosh menyudagi "qo'l bilan boshqarish" (bo'lim o'zi qo'l so'ramasa ham). */
    var globalHand = false
        set(v) { field = v; prefs.edit().putBoolean("globalHand", v).apply(); applyTracking() }

    var diagVisible = true
        set(v) { field = v; prefs.edit().putBoolean("diag", v).apply(); diag.visibility = if (v) View.VISIBLE else View.GONE }

    val safeInsets = android.graphics.Rect()
    private val prefs by lazy { getSharedPreferences("v5", MODE_PRIVATE) }

    private val askCamera = registerForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) applyTracking()
        else Toast.makeText(this, "Kamera ruxsati berilmadi. Ilova kamerasiz ishlayveradi.", Toast.LENGTH_LONG).show()
        current?.let { refreshScreen(it) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        root = FrameLayout(this)
        preview = PreviewView(this).apply {
            implementationMode = PreviewView.ImplementationMode.PERFORMANCE
            scaleType = PreviewView.ScaleType.FILL_CENTER
            visibility = View.GONE
        }
        content = FrameLayout(this)
        cursor = CursorView(this)
        diag = DiagOverlay(this)
        root.addView(preview, match())
        root.addView(content, match())
        root.addView(cursor, match())
        root.addView(diag, FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP or Gravity.END))
        setContentView(root)

        ViewCompat.setOnApplyWindowInsetsListener(root) { _, insets ->
            val b = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            safeInsets.set(b.left, b.top, b.right, b.bottom)
            (diag.layoutParams as FrameLayout.LayoutParams).setMargins(0, b.top + dp(8), b.right + dp(8), 0)
            diag.requestLayout()
            for (i in 0 until content.childCount) applyPad(content.getChildAt(i))
            insets
        }

        hand = HandInput(content, cursor)
        engine = TrackingEngine(this, ::onTrackFrame)
        diagVisible = prefs.getBoolean("diag", true)
        globalHand = prefs.getBoolean("globalHand", false)

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() { if (!back()) finish() }
        })
        open(HomeScreen(this))
    }

    private fun match() = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)

    // ---------- Navigatsiya ----------

    fun open(s: Screen) {
        current?.onHidden()
        stack += s
        show(s)
    }

    /** @return orqaga qaytildi; stek boshida bo'lsa false. */
    fun back(): Boolean {
        if (stack.size <= 1) return false
        stack.removeAt(stack.lastIndex).onHidden()
        show(stack.last())
        return true
    }

    private fun show(s: Screen) {
        current = s
        content.removeAllViews()
        val v = s.createView()
        content.addView(v, match())
        applyPad(v)
        s.onShown()
        applyTracking()
    }

    private fun applyPad(v: View) {
        val s = current ?: return
        if (s.edgeToEdge) s.onInsets(safeInsets)
        else {
            v.setPadding(safeInsets.left, safeInsets.top, safeInsets.right, safeInsets.bottom)
            (v as? ViewGroup)?.clipToPadding = false
        }
    }

    /** Bo'lim ko'rinishini qayta quradi (masalan ruxsat berilgandan keyin). */
    fun refreshScreen(s: Screen) { if (s === current) show(s) }

    // ---------- Kuzatuv ----------

    val hasCamera get() = ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED

    /** Ruxsatni faqat kerak bo'lganda so'raydi (NF-05). Butunlay rad etilgan bo'lsa sozlamalarni ochadi. */
    fun requestCamera() {
        if (hasCamera) return
        if (prefs.getBoolean("askedCamera", false) && !shouldShowRequestPermissionRationale(Manifest.permission.CAMERA)) {
            startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)))
            return
        }
        prefs.edit().putBoolean("askedCamera", true).apply()
        askCamera.launch(Manifest.permission.CAMERA)
    }

    private fun wantedFeatures(): Set<Feature> {
        val s = current ?: return emptySet()
        val f = s.features.toMutableSet()
        if (globalHand) f += Feature.HAND
        return f
    }

    fun applyTracking() {
        if (!::engine.isInitialized) return
        val s = current
        val want = if (resumed) wantedFeatures() else emptySet()
        val handOn = resumed && Feature.HAND in want && (s?.handCursor == true || globalHand)
        hand.enabled = handOn && hasCamera
        if (want.isEmpty() || !hasCamera) {
            engine.setPreview(null)
            preview.visibility = View.GONE
            engine.configure(emptySet())
            if (want.isNotEmpty() && !hasCamera && resumed) requestCameraOnce()
            return
        }
        val showPreview = s?.wantsPreview == true
        preview.visibility = if (showPreview) View.VISIBLE else View.GONE
        engine.setPreview(if (showPreview) preview else null)
        engine.configure(want, governor.tier)
    }

    private var askedThisScreen: Screen? = null
    private fun requestCameraOnce() {
        if (askedThisScreen === current) return
        askedThisScreen = current
        if (!prefs.getBoolean("askedCamera", false)) requestCamera()
    }

    private fun onTrackFrame(f: TrackFrame) {
        hand.onFrame(f)
        current?.onFrame(f)
    }

    // ---------- Kadr sikli ----------

    override fun doFrame(frameTimeNanos: Long) {
        if (!resumed) return
        val now = SystemClock.uptimeMillis()
        Diag.uiFps.tick(now)
        Diag.uiJank.frame(frameTimeNanos)
        hand.onVsync(now)
        current?.onVsync(now)
        if (diagVisible) diag.tick()
        if (now - lastGovernor > 500) {
            lastGovernor = now
            if (engine.running) {
                governor.update(now, Diag.trackFps.rate(now), Diag.thermalStatus)?.let { applyTracking() }
            }
        }
        Choreographer.getInstance().postFrameCallback(this)
    }

    override fun onResume() {
        super.onResume()
        resumed = true
        Diag.uiJank.pause()
        Choreographer.getInstance().postFrameCallback(this)
        applyTracking()
    }

    override fun onPause() {
        resumed = false
        Choreographer.getInstance().removeFrameCallback(this)
        applyTracking()
        super.onPause()
    }

    override fun onDestroy() {
        engine.release()
        super.onDestroy()
    }
}
