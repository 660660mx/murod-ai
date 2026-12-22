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
import uz.m1.v5.kernel.voice.Command
import uz.m1.v5.kernel.voice.Intent as VIntent
import uz.m1.v5.kernel.voice.Replies
import uz.m1.v5.screens.ClickTestScreen
import uz.m1.v5.screens.LabScreen
import uz.m1.v5.screens.ParallaxScreen
import uz.m1.v5.screens.PegasusScreen
import uz.m1.v5.voice.Pegasus
import uz.m1.v5.voice.PegasusOrb
import android.media.AudioManager
import android.view.inputmethod.EditorInfo
import android.widget.EditText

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
    lateinit var pegasus: Pegasus; private set
    private lateinit var orb: PegasusOrb
    private lateinit var invite: uz.m1.v5.net.InviteBanner
    private val governor = QualityGovernor()
    private val stack = ArrayList<Screen>()
    @Volatile private var current: Screen? = null
    private var lastGovernor = 0L
    private var resumed = false
    /** Ilova hozir ekranda (orqa fonda emas). */
    val isActive get() = resumed

    /** Bosh menyudagi "qo'l bilan boshqarish" (bo'lim o'zi qo'l so'ramasa ham). */
    var globalHand = false
        set(v) { field = v; prefs.edit().putBoolean("globalHand", v).apply(); applyTracking() }

    var diagVisible = true
        set(v) { field = v; prefs.edit().putBoolean("diag", v).apply(); diag.visibility = if (v) View.VISIBLE else View.GONE }

    val safeInsets = android.graphics.Rect()
    private val prefs by lazy { getSharedPreferences("v5", MODE_PRIVATE) }

    private var permsDone: ((Boolean) -> Unit)? = null
    private val askPerms = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { r ->
        permsDone?.invoke(r.values.all { it }); permsDone = null
    }

    /** Bir nechta ruxsatni so'rash; hammasi bor bo'lsa darhol true. */
    fun requestPerms(perms: Array<String>, done: (Boolean) -> Unit) {
        val missing = perms.filter { ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED }
        if (missing.isEmpty()) { done(true); return }
        permsDone = done
        askPerms.launch(missing.toTypedArray())
    }

    fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()

    fun isInStack(s: Screen) = stack.contains(s)

    private val askCamera = registerForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) applyTracking()
        else Toast.makeText(this, "Kamera ruxsati berilmadi. Ilova kamerasiz ishlayveradi.", Toast.LENGTH_LONG).show()
        current?.let { refreshScreen(it) }
    }

    private val askMic = registerForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) pegasus.tap()
        else Toast.makeText(this, "Mikrofon ruxsati berilmadi. Pegasus'siz ham ilova ishlaydi.", Toast.LENGTH_LONG).show()
    }

    val hasMic get() = ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    fun requestMic() {
        if (hasMic) return
        if (prefs.getBoolean("askedMic", false) && !shouldShowRequestPermissionRationale(Manifest.permission.RECORD_AUDIO)) {
            startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)))
            return
        }
        prefs.edit().putBoolean("askedMic", true).apply()
        askMic.launch(Manifest.permission.RECORD_AUDIO)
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
        pegasus = Pegasus.get(this)
        orb = PegasusOrb(this, pegasus)
        invite = uz.m1.v5.net.InviteBanner(this)
        // Orb kontent ichida: qo'l kursori bilan ham bosiladi.
        setContentView(root)

        ViewCompat.setOnApplyWindowInsetsListener(root) { _, insets ->
            val b = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            safeInsets.set(b.left, b.top, b.right, b.bottom)
            (diag.layoutParams as FrameLayout.LayoutParams).setMargins(0, b.top + dp(8), b.right + dp(8), 0)
            diag.requestLayout()
            (orb.layoutParams as? FrameLayout.LayoutParams)?.setMargins(0, 0, b.right + dp(16), b.bottom + dp(16))
            orb.requestLayout()
            (invite.layoutParams as? FrameLayout.LayoutParams)?.setMargins(b.left + dp(12), b.top + dp(8), b.right + dp(12), 0)
            for (i in 0 until content.childCount) content.getChildAt(i).takeIf { it !== orb && it !== invite }?.let { applyPad(it) }
            insets
        }

        hand = HandInput(content, cursor)
        engine = TrackingEngine(this, ::onTrackFrame)
        diagVisible = prefs.getBoolean("diag", true)
        globalHand = prefs.getBoolean("globalHand", false)

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() { if (!back()) finish() }
        })
        uz.m1.v5.games.BoardScreen.register()
        uz.m1.v5.konter.KonterScreen.register()
        uz.m1.v5.tennis.TennisScreen.register()
        uz.m1.v5.kids.KidsHubScreen.register()
        uz.m1.v5.football.FootballScreen.register()
        uz.m1.v5.car.CarScreen.register()
        uz.m1.v5.net.NetHub.init(this)
        uz.m1.v5.net.NetHub.start()
        uz.m1.v5.net.NetHub.addListener(object : uz.m1.v5.net.NetHub.Events {
            override fun onInvite(from: uz.m1.v5.net.NetHub.Friend, game: String, code: String) {
                // Shu xonada allaqachon bo'lsak — taklif kerak emas.
                if ((current as? uz.m1.v5.screens.RoomScreen)?.room?.code == code) return
                invite.show(from, game, code)
            }
        })
        open(HomeScreen(this))
        handleLink(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleLink(intent)
    }

    /** m1v5://f/ID?n=ISM — do'st qo'shish; m1v5://j/KOD?g=OYIN — xonaga kirish. */
    private fun handleLink(i: Intent?) {
        // Pegasus ilova yopiq paytda ilova buyrug'ini olgan: ilova ochilib, shu yerda bajariladi.
        i?.getStringExtra("peg_intent")?.let { name ->
            val intent = runCatching { VIntent.valueOf(name) }.getOrNull()
            val num = i.getIntExtra("peg_number", Int.MIN_VALUE).takeIf { it != Int.MIN_VALUE }
            i.removeExtra("peg_intent")
            if (intent != null) content.post {
                val r = execute(Command(intent, i.getStringExtra("peg_text").orEmpty(), num))
                r?.let { pegasus.speaker.say(it) }
            }
        }
        val u = i?.data ?: return
        if (u.scheme != "m1v5") return
        val seg = u.pathSegments.firstOrNull() ?: return
        when (u.host) {
            "f" -> if (uz.m1.v5.net.NetHub.addFriend(seg, u.getQueryParameter("n") ?: "Do'st")) toast("Do'st qo'shildi: ${u.getQueryParameter("n") ?: seg}")
            "j" -> {
                val code = uz.m1.v5.kernel.net.Topics.normalizeCode(seg)
                open(uz.m1.v5.screens.RoomScreen(this, uz.m1.v5.net.Room(code, u.getQueryParameter("g") ?: "", isHost = false)))
            }
        }
        i.data = null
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
        // Bo'lim ichidagi oyna (masalan mashina monitori) avval o'zi yopiladi.
        if (stack.lastOrNull()?.onBack() == true) return true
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
        // Pegasus tugmasi har bo'limda eng ustida (kontent ichida, qo'l bilan ham bosiladi).
        (orb.parent as? ViewGroup)?.removeView(orb)
        content.addView(orb, FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM or Gravity.END).apply {
            setMargins(0, 0, safeInsets.right + dp(16), safeInsets.bottom + dp(16))
        })
        (invite.parent as? ViewGroup)?.removeView(invite)
        content.addView(invite, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP).apply {
            setMargins(safeInsets.left + dp(12), safeInsets.top + dp(8), safeInsets.right + dp(12), 0)
        })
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
        if (globalHand && !s.ownsCamera) f += Feature.HAND
        return f
    }

    /** Yuz suratlarini olish (suhbatdosh bo'limi): null — o'chiq. */
    fun setFaceCrop(sink: ((uz.m1.v5.track.FaceCrop) -> Unit)?, everyMs: Long = 400L) {
        if (!::engine.isInitialized) return
        engine.faceCropEveryMs = everyMs
        engine.faceCrop = sink
    }

    fun applyTracking() {
        if (!::engine.isInitialized) return
        val s = current
        val want = if (resumed) wantedFeatures() else emptySet()
        val handOn = resumed && Feature.HAND in want && (s?.handCursor == true || (globalHand && s?.ownsCamera != true))
        hand.enabled = handOn && hasCamera
        hand.showHand = s?.showHandSkin != false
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
        current?.onResumeScreen()
        pegasus.activity = this
        pegasus.resumeAll()
    }

    override fun onPause() {
        resumed = false
        current?.onPauseScreen()
        pegasus.activity = null
        pegasus.pauseAll()
        Choreographer.getInstance().removeFrameCallback(this)
        applyTracking()
        super.onPause()
    }

    // ---------- Ovozli buyruqlar ----------

    /** Pegasus buyrug'ini bajaradi. @return javob matni; null = bu bosqichda hali yo'q. */
    fun execute(c: Command): String? {
        current?.onCommand(c)?.let { return it }
        val audio = getSystemService(AUDIO_SERVICE) as AudioManager
        return when (c.intent) {
            VIntent.HOME -> { while (back()) Unit; Replies.forIntent(c.intent) }
            VIntent.BACK -> if (back()) Replies.forIntent(c.intent) else "Bosh sahifadasiz."
            VIntent.OPEN_LAB -> { open(LabScreen(this)); Replies.forIntent(c.intent) }
            VIntent.OPEN_CLICK_TEST -> { open(ClickTestScreen(this)); Replies.forIntent(c.intent) }
            VIntent.OPEN_PARALLAX -> { open(ParallaxScreen(this)); Replies.forIntent(c.intent) }
            VIntent.OPEN_PEGASUS -> { if (current !is PegasusScreen) open(PegasusScreen(this)); Replies.forIntent(c.intent) }
            VIntent.HAND_ON -> { globalHand = true; if (!hasCamera) requestCamera(); refreshCurrent(); Replies.forIntent(c.intent) }
            VIntent.HAND_OFF -> { globalHand = false; refreshCurrent(); Replies.forIntent(c.intent) }
            VIntent.DIAG_SHOW -> { diagVisible = true; Replies.forIntent(c.intent) }
            VIntent.DIAG_HIDE -> { diagVisible = false; Replies.forIntent(c.intent) }
            VIntent.TIME -> Replies.time()
            VIntent.DATE -> Replies.date()
            VIntent.HELP, VIntent.WHO, VIntent.STOP -> Replies.forIntent(c.intent)
            VIntent.DICTATE_START -> if (textField() == null) "Avval yozish maydonini oching: \"buyruqlar ro'yxati\" deng."
                else { pegasus.startDictation(); Replies.forIntent(c.intent) }
            VIntent.DICTATE_STOP -> { pegasus.stopDictation(); Replies.forIntent(c.intent) }
            VIntent.TYPE -> if (insertText(c.text + " ")) "Yozdim." else "Yozish maydoni yo'q."
            VIntent.CLEAR -> textField()?.let { it.setText(""); Replies.forIntent(c.intent) } ?: "Yozish maydoni yo'q."
            VIntent.ENTER -> textField()?.let { it.onEditorAction(EditorInfo.IME_ACTION_DONE); "Yuborildi." } ?: "Yozish maydoni yo'q."
            VIntent.VOLUME_UP -> { audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_RAISE, AudioManager.FLAG_SHOW_UI); Replies.forIntent(c.intent) }
            VIntent.VOLUME_DOWN -> { audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_LOWER, AudioManager.FLAG_SHOW_UI); Replies.forIntent(c.intent) }
            VIntent.MUTE -> { audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_MUTE, AudioManager.FLAG_SHOW_UI); Replies.forIntent(c.intent) }
            VIntent.GAMES -> { open(uz.m1.v5.screens.GamesScreen(this)); "O'yinlar." }
            VIntent.OPEN_GAME -> { open(uz.m1.v5.screens.GameStartScreen(this, c.text)); "${uz.m1.v5.net.GameNames.of(c.text)}: qanday o'ynaymiz?" }
            VIntent.FRIENDS -> { open(uz.m1.v5.screens.FriendsScreen(this)); "Do'stlar." }
            VIntent.UNDO, VIntent.RESTART, VIntent.RESIGN, VIntent.HINT -> "Bu buyruq shaxmat yoki shashka o'yini ichida ishlaydi."
            VIntent.OPEN_BROWSER -> { open(uz.m1.v5.browser.BrowserScreen(this)); "Brauzer ochildi." }
            in BROWSER_INTENTS -> { open(uz.m1.v5.browser.BrowserScreen(this, c)); "Brauzer ochilmoqda." }
            else -> null
        }
    }

    private companion object {
        val BROWSER_INTENTS = setOf(VIntent.SEARCH, VIntent.OPEN_SITE, VIntent.NEW_TAB)
    }

    private fun refreshCurrent() { current?.let { if (it is uz.m1.v5.screens.HomeScreen) refreshScreen(it) } }

    private fun textField(): EditText? = (content.findFocus() as? EditText) ?: current?.textTarget

    /** Kursor turgan joyga matn qo'shadi. */
    fun insertText(s: String): Boolean {
        val f = textField() ?: return false
        val start = f.selectionStart.coerceAtLeast(0)
        val end = f.selectionEnd.coerceAtLeast(0)
        f.text.replace(minOf(start, end), maxOf(start, end), s)
        return true
    }

    override fun onDestroy() {
        if (isFinishing) uz.m1.v5.net.NetHub.stop()
        pegasus.removeView(orb)
        engine.release()
        super.onDestroy()
    }
}
