package uz.m1.v5.kernel.konter

import uz.m1.v5.kernel.Vec3
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Harakat boshqaruvchisi: ikki mustaqil tizimni bitta o'yin holatiga birlashtiradi.
 *
 * REAL: ARCore (yoki qadam sensori) bergan telefon joyi va burilishi. Real qadam [realScale] ga ko'paytiriladi.
 * Kuzatuv yo'qolsa real siljish e'tiborga olinmaydi; tiklanganda yangi nuqtadan davom etadi — sakrash bo'lmaydi.
 * Bir kadrda 1.5 m dan katta real "sakrash" (ARCore qayta joylashishi) ham e'tiborsiz.
 *
 * VIRTUAL: joystik (oldinga/orqaga/yonga), ekranni surib burilish, sakrash, cho'kish.
 * Sakrash va yugurish faqat virtual — real dunyoda sakrash yoki yugurish talab qilinmaydi.
 *
 * Uslublar: yurib + joystik (asosiy), faqat joystik (o'tirgan joyda xavfsiz), faqat yurib.
 * Natija to'siqlar bilan to'qnashuvdan o'tadi (devor bo'ylab sirpanadi).
 */
class MovementOrchestrator(var map: MapDef) {
    enum class Style(val label: String) {
        WALK_AND_STICK("Yurib + joystik"),
        STICK_ONLY("Faqat joystik (o'tirgan joyda)"),
        WALK_ONLY("Faqat yurib"),
    }

    var style = Style.WALK_AND_STICK
    /** Joystik to'liq og'ganda tezlik, m/s. */
    var stickSpeed = 3.6f
    /** Ekran kengligi bo'ylab surish = shuncha radian burilish. */
    var turnPerScreen = PI.toFloat() * 0.9f
    var realScale = 1f
    var radius = 0.3f
    var standEye = 1.6f
    var crouchEye = 1.1f

    // Natija
    var x = 0f; private set
    var z = 0f; private set
    var eyeY = standEye; private set
    var yaw = 0f; private set
    var jumpY = 0f; private set
    var crouching = false; private set
    var speed = 0f; private set
    var trackingLost = false; private set
    val airborne get() = jumpY > 0f || vy > 0f

    /** Real yo'nalishga qo'shiladigan burilish (surish + boshlang'ich moslash). */
    var theta = 0f; private set
    private var vy = 0f
    private var lastReal: Vec3? = null
    private var realEyeBase = 0f
    private var lostFrames = 0

    fun reset(spawnX: Float, spawnZ: Float, spawnYaw: Float, real: Vec3?, realYaw: Float) {
        x = spawnX; z = spawnZ
        theta = spawnYaw - realYaw
        yaw = spawnYaw
        lastReal = real
        realEyeBase = real?.y ?: 0f
        jumpY = 0f; vy = 0f; speed = 0f
    }

    /**
     * @param real telefonning real joyi (metr) yoki null (kuzatuv yo'q)
     * @param realYaw telefonning real gorizontal yo'nalishi
     * @param stickX, stickY joystik −1..1 (Y: oldinga musbat)
     * @param turnDx shu kadrda ekranni surish (ekran kengligi ulushida, o'ngga musbat)
     * @param realEye ko'z balandligi real o'lchanadimi (ARCore): cho'kish real ham ishlaydi
     */
    fun update(
        dt: Float, real: Vec3?, realYaw: Float, trackingOk: Boolean,
        stickX: Float, stickY: Float, turnDx: Float, jump: Boolean, crouch: Boolean, realEye: Boolean,
    ) {
        if (dt <= 0f) return
        // Burilish: ekranni o'ngga surish — o'ngga burilish (yaw kamayadi).
        if (style != Style.WALK_ONLY) theta -= turnDx * turnPerScreen
        yaw = wrap(realYaw + theta)

        var dx = 0f; var dz = 0f
        // REAL
        val ok = trackingOk && real != null
        if (!ok) { lostFrames++; trackingLost = lostFrames > 3 }
        if (ok) {
            val prev = lastReal
            if (prev != null && style != Style.STICK_ONLY) {
                val rx = (real.x - prev.x); val rz = (real.z - prev.z)
                if (lostFrames == 0 && hypot(rx, rz) < 1.5f) {
                    val c = cos(theta); val s = sin(theta)
                    dx += (c * rx + s * rz) * realScale
                    dz += (-s * rx + c * rz) * realScale
                }
            }
            lastReal = real; lostFrames = 0; trackingLost = false
        }
        // VIRTUAL
        if (style != Style.WALK_ONLY) {
            var sx = stickX.coerceIn(-1f, 1f); var sy = stickY.coerceIn(-1f, 1f)
            val m = hypot(sx, sy)
            if (m < 0.12f) { sx = 0f; sy = 0f } else if (m > 1f) { sx /= m; sy /= m }
            val sp = stickSpeed * (if (crouch) 0.45f else 1f)
            val fx = -sin(yaw); val fz = -cos(yaw)          // oldinga
            val rx = cos(yaw); val rz = -sin(yaw)           // o'ngga
            dx += (fx * sy + rx * sx) * sp * dt
            dz += (fz * sy + rz * sx) * sp * dt
        }
        val ox = x; val oz = z
        slide(dx, dz)
        speed = speed * 0.7f + 0.3f * hypot(x - ox, z - oz) / dt

        // Sakrash (faqat virtual)
        if (jump && !airborne && style != Style.WALK_ONLY) vy = JUMP_V
        if (airborne) {
            vy -= G * dt
            jumpY += vy * dt
            if (jumpY <= 0f) { jumpY = 0f; vy = 0f }
        }
        // Ko'z balandligi
        crouching = crouch
        val base = when {
            realEye && real != null && style != Style.STICK_ONLY -> (standEye + (real.y - realEyeBase)).coerceIn(0.5f, 2.0f)
            else -> standEye
        }
        eyeY = (if (crouch) minOf(base, crouchEye) else base) + jumpY
    }

    /** O'yin joyni o'zi o'zgartirsa (xarid chegarasi, to'siq): burilish saqlanadi, sakrash to'xtaydi. */
    fun place(nx: Float, nz: Float) { x = nx; z = nz }

    /** Real bosh balandligini qayta o'lchash (masalan raund boshida tik turganda). */
    fun recalibrateEye(real: Vec3?) { real?.let { realEyeBase = it.y } }

    private fun slide(dx: Float, dz: Float) {
        // Katta siljishni bo'laklab tekshiramiz — yupqa devordan o'tib ketmasin.
        val n = (hypot(dx, dz) / (radius * 0.5f)).toInt().coerceIn(1, 32)
        val sx = dx / n; val sz = dz / n
        repeat(n) {
            val nx = x + sx; val nz = z + sz
            if (!map.blocked(nx, nz, radius)) { x = nx; z = nz }
            else if (!map.blocked(nx, z, radius)) x = nx
            else if (!map.blocked(x, nz, radius)) z = nz
        }
    }

    /** O'yin dunyosidagi ko'rish matritsasi: real kamera o'qlari [theta] ga burilgan, ko'z (x, eyeY, z) da. */
    fun view(a: Axes): FloatArray {
        val c = cos(theta); val s = sin(theta)
        fun rot(v: Vec3) = Vec3(c * v.x + s * v.z, v.y, -s * v.x + c * v.z)
        val xr = rot(a.right); val yr = rot(a.up); val zr = rot(a.back)
        val v = FloatArray(16)
        v[0] = xr.x; v[4] = xr.y; v[8] = xr.z
        v[1] = yr.x; v[5] = yr.y; v[9] = yr.z
        v[2] = zr.x; v[6] = zr.y; v[10] = zr.z
        v[12] = -(xr.x * x + xr.y * eyeY + xr.z * z)
        v[13] = -(yr.x * x + yr.y * eyeY + yr.z * z)
        v[14] = -(zr.x * x + zr.y * eyeY + zr.z * z)
        v[15] = 1f
        return v
    }

    companion object {
        const val G = 9.81f
        /** Sakrash balandligi ~0.5 m, havoda ~0.64 s. */
        val JUMP_V = sqrt(2 * G * 0.5f)

        fun wrap(a: Float): Float {
            var r = a
            val tp = (2 * PI).toFloat()
            while (r > PI) r -= tp
            while (r < -PI) r += tp
            return r
        }

        fun angleDiff(a: Float, b: Float) = abs(wrap(a - b))
    }
}
