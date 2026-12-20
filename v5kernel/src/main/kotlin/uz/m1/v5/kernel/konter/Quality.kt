package uz.m1.v5.kernel.konter

/**
 * Qurilma imkoniyatiga qarab sifat (LOW / MEDIUM / HIGH). Telefon ishga tushganda bir marta tekshiriladi,
 * o'yin davomida qizib ketsa (thermal) bir pog'ona pasaytiriladi.
 */
data class Device(
    val ramMb: Int,
    val cores: Int,
    val arcore: Boolean,
    val depth: Boolean,
    /** Android PowerManager.getCurrentThermalStatus: 0 yo'q … 6 o'chirish. */
    val thermal: Int = 0,
    val sdk: Int = 33,
)

enum class Profile(val label: String) { LOW("Yengil"), MEDIUM("O'rta"), HIGH("Yuqori") }

data class QualitySettings(
    val profile: Profile,
    /** Haqiqiy narsalar virtual narsalarni to'sishi (ARCore chuqurlik). */
    val depthOcclusion: Boolean,
    /** Ekran o'lchamiga nisbatan render masshtabi. */
    val renderScale: Float,
    /** Har jamoada eng ko'p bot. */
    val maxBotsPerTeam: Int,
    /** Bot "ko'rish" tekshiruvi oralig'i, s. */
    val botSenseS: Float,
    /** Odamni topish (kiyim belgisi) kadr oralig'i, ms. */
    val personGrabMs: Long,
    val shadows: Boolean,
    val fx: Boolean,
)

object Quality {
    fun profile(d: Device): Profile {
        var p = when {
            d.ramMb >= 6000 && d.cores >= 8 -> Profile.HIGH
            d.ramMb >= 3500 && d.cores >= 6 -> Profile.MEDIUM
            else -> Profile.LOW
        }
        if (d.thermal >= 3) p = Profile.LOW else if (d.thermal >= 2 && p == Profile.HIGH) p = Profile.MEDIUM
        return p
    }

    fun settings(d: Device, forced: Profile? = null): QualitySettings {
        val p = forced ?: profile(d)
        return when (p) {
            Profile.LOW -> QualitySettings(p, depthOcclusion = false, renderScale = 0.75f, maxBotsPerTeam = 3, botSenseS = 0.25f, personGrabMs = 250, shadows = false, fx = true)
            Profile.MEDIUM -> QualitySettings(p, depthOcclusion = d.depth, renderScale = 0.9f, maxBotsPerTeam = 4, botSenseS = 0.18f, personGrabMs = 160, shadows = true, fx = true)
            Profile.HIGH -> QualitySettings(p, depthOcclusion = d.depth, renderScale = 1f, maxBotsPerTeam = 5, botSenseS = 0.15f, personGrabMs = 120, shadows = true, fx = true)
        }
    }

    /** Qizib ketganda bir pog'ona pastga. */
    fun cooler(p: Profile) = when (p) { Profile.HIGH -> Profile.MEDIUM; else -> Profile.LOW }
}
