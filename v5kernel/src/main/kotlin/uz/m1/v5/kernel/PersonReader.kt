package uz.m1.v5.kernel

/** Qo'l ishoralari (kursor uchun ishlatiladigan [HandShape] dan kengroq, o'yin va Pegasus uchun). */
enum class HandGesture(val uz: String) {
    UNKNOWN("—"), OPEN("ochiq kaft"), FIST("musht"), POINT("ko'rsatish"), PINCH("chimchilash"),
    THUMBS_UP("bosh barmoq yuqoriga"), THUMBS_DOWN("bosh barmoq pastga"), VICTORY("V belgisi"),
    OK("OK belgisi"), ROCK("shox belgisi"), CALL("qo'ng'iroq belgisi"), THREE("uch barmoq"), FOUR("to'rt barmoq"),
}

/** Bitta qo'lning to'liq o'qilishi. */
data class HandRead(
    val side: Side,
    val gesture: HandGesture,
    /** Yozilgan barmoqlar soni 0..5. */
    val fingers: Int,
    val curls: FloatArray,
    /** Kaft kameraga qaragan (true) yoki orqasi (false). */
    val palmToCamera: Boolean,
    /** Qo'l qiyaligi: bilak → o'rta barmoq asosi yo'nalishi, gradus (0 = tik yuqoriga, + = o'ngga). */
    val tiltDeg: Float,
    val pinch: Float,
)

/**
 * Odamni bir butun o'qish: qo'llar, yuz va tana → tushunarli o'zbekcha holatlar ro'yxati.
 * Laboratoriya, Pegasus va o'yinlar shu yerdan foydalanadi.
 */
object PersonReader {
    private const val DEG = (180.0 / Math.PI).toFloat()

    fun hand(h: HandObs, aspect: Float = 0.75f): HandRead {
        val pose = HandAnalysis.analyze(h)
        val c = pose.curls
        val ext = BooleanArray(5) { i -> c[i] < (if (i == 0) 0.45f else 0.4f) }
        val curled = BooleanArray(5) { i -> c[i] > (if (i == 0) 0.55f else 0.55f) }
        val n = ext.count { it }
        val img = h.image
        // Bosh barmoq yo'nalishi (tasvirda, y pastga): yuqoriga yoki pastga qaraganmi.
        val thumbDy = img[HandIdx.THUMB_TIP].y - img[HandIdx.THUMB_MCP].y
        val thumbDx = (img[HandIdx.THUMB_TIP].x - img[HandIdx.THUMB_MCP].x) * aspect
        val thumbVertical = kotlin.math.abs(thumbDy) > kotlin.math.abs(thumbDx) * 1.2f
        val fourCurled = curled[1] && curled[2] && curled[3] && curled[4]
        val okRing = pose.pinch < 0.45f && ext[2] && ext[3] && ext[4]
        val g = when {
            fourCurled && ext[0] && thumbVertical && thumbDy < 0 -> HandGesture.THUMBS_UP
            fourCurled && ext[0] && thumbVertical && thumbDy > 0 -> HandGesture.THUMBS_DOWN
            okRing -> HandGesture.OK
            pose.shape == HandShape.PINCH -> HandGesture.PINCH
            ext[1] && ext[2] && curled[3] && curled[4] -> HandGesture.VICTORY
            ext[1] && ext[4] && curled[2] && curled[3] -> HandGesture.ROCK
            ext[0] && ext[4] && curled[1] && curled[2] && curled[3] -> HandGesture.CALL
            ext[1] && ext[2] && ext[3] && curled[4] -> HandGesture.THREE
            !ext[0] && ext[1] && ext[2] && ext[3] && ext[4] -> HandGesture.FOUR
            pose.shape == HandShape.OPEN -> HandGesture.OPEN
            pose.shape == HandShape.FIST -> HandGesture.FIST
            pose.shape == HandShape.POINT -> HandGesture.POINT
            else -> HandGesture.UNKNOWN
        }
        // Kaft normali: (ko'rsatkich asosi − bilak) × (jimjiloq asosi − bilak), z belgisi.
        val w = h.world ?: img
        val a = w[HandIdx.INDEX_MCP] - w[HandIdx.WRIST]
        val b = w[HandIdx.PINKY_MCP] - w[HandIdx.WRIST]
        val nz = a.x * b.y - a.y * b.x
        // O'ng qo'l kaftini ko'rsatganda (ko'zgulanmagan kadrda) normal kameraga: belgisi tomonga bog'liq.
        val palm = if (h.side == Side.RIGHT) nz < 0 else nz > 0
        val up = img[HandIdx.MIDDLE_MCP] - img[HandIdx.WRIST]
        val tilt = kotlin.math.atan2(up.x * aspect, -up.y) * DEG
        return HandRead(h.side, g, n, c, palm, tilt, pose.pinch)
    }

    /** Hozirgi kadrda odam nima qilayotganini qisqa iboralar bilan aytadi (eng muhimlari oldin). */
    fun describe(f: TrackFrame, mirrored: Boolean = true): List<String> {
        val out = ArrayList<String>(8)
        f.face?.let { face ->
            val hd = HeadAnalysis.analyze(face, mirrored)
            val d = FaceDetailAnalysis.analyze(face)
            if (hd.yaw > 18) out += "boshini o'ngga burdi" else if (hd.yaw < -18) out += "boshini chapga burdi"
            if (hd.pitch > 14) out += "yuqoriga qaradi" else if (hd.pitch < -14) out += "pastga qaradi"
            if (kotlin.math.abs(hd.roll) > 15) out += "boshini yonga egdi"
            when {
                d.blinkLeft > 0.6f && d.blinkRight > 0.6f -> out += "ko'zlarini yumdi"
                d.blinkLeft > 0.6f -> out += "chap ko'zini qisdi"
                d.blinkRight > 0.6f -> out += "o'ng ko'zini qisdi"
                (d.eyeWideLeft + d.eyeWideRight) / 2 > 0.5f -> out += "ko'zlarini katta ochdi"
            }
            if (d.browInnerUp > 0.5f || (d.browUpLeft + d.browUpRight) / 2 > 0.5f) out += "qoshlarini ko'tardi"
            else if ((d.browDownLeft + d.browDownRight) / 2 > 0.45f) out += "qovog'ini soldi"
            if (d.tongueOut > 0.5f) out += "tilini chiqardi"
            if (d.jawOpen > 0.35f) out += "og'zini ochdi"
            if (d.teethVisible > 0.5f) out += "tishlari ko'rinyapti"
            if (d.smile > 0.45f) out += "jilmaydi"
            if (d.pucker > 0.5f) out += "lablarini cho'chchaytirdi"
            if (d.cheekPuff > 0.4f) out += "lunjini shishirdi"
            if (d.noseSneer > 0.4f) out += "burnini jiyirdi"
        }
        for (h in f.hands) {
            val r = hand(h, f.aspect)
            if (r.gesture != HandGesture.UNKNOWN) out += (if (h.side == Side.LEFT) "chap" else "o'ng") + " qo'l: " + r.gesture.uz
        }
        f.pose?.let { p ->
            val b = BodyAnalysis.analyze(p, f.aspect)
            if (b.leftArmUp && b.rightArmUp) out += "ikkala qo'lini ko'tardi"
            else if (b.leftArmUp) out += "chap qo'lini ko'tardi"
            else if (b.rightArmUp) out += "o'ng qo'lini ko'tardi"
            if (b.armsOut) out += "qo'llarini yonga yoydi"
            if (b.shrug > 0.55f) out += "yelkasini qisdi"
            if (b.squat > 0.55f) out += "cho'kkaladi"
            else if (b.bendForward > 0.45f) out += "oldinga egildi"
            if (kotlin.math.abs(b.torsoLean) > 12) out += if (b.torsoLean > 0) "tanasini bir yonga egdi" else "tanasini boshqa yonga egdi"
            b.liftedFoot?.let { out += if (it == Side.LEFT) "chap oyog'ini ko'tardi" else "o'ng oyog'ini ko'tardi" }
        }
        return out
    }
}
