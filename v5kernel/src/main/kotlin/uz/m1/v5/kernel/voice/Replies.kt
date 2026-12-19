package uz.m1.v5.kernel.voice

import java.util.Calendar

/** Pegasus javoblari: qisqa, aniq, xushmuomala (Jarvis uslubi), o'zbekcha. */
object Replies {
    private val months = arrayOf("yanvar", "fevral", "mart", "aprel", "may", "iyun", "iyul", "avgust", "sentabr", "oktabr", "noyabr", "dekabr")
    private val days = arrayOf("yakshanba", "dushanba", "seshanba", "chorshanba", "payshanba", "juma", "shanba")

    fun time(c: Calendar = Calendar.getInstance()) =
        "Hozir soat %d:%02d.".format(c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE))

    fun date(c: Calendar = Calendar.getInstance()) =
        "Bugun ${c.get(Calendar.DAY_OF_MONTH)}-${months[c.get(Calendar.MONTH)]}, ${days[c.get(Calendar.DAY_OF_WEEK) - 1]}."

    const val HELP = "Men ilovani ovoz bilan boshqaraman: bo'lim ochaman, qo'l boshqaruvini yoqaman, " +
        "matn yozaman, ovozni o'zgartiraman, vaqtni aytaman. Brauzerda qidiraman, sayt ochaman, videoni boshqaraman."
    const val WHO = "Men Pegasus, 3D M1 yordamchisiman. Buyruq bering, bajaraman."
    const val UNKNOWN = "Kechirasiz, tushunmadim. \"Nima qila olasan\" deb so'rang."
    const val NOT_YET = "Bu bo'lim keyingi bosqichda qo'shiladi."
    const val DONE = "Bajarildi."
    const val BYE = "Xizmatdaman."

    fun forIntent(i: Intent): String = when (i) {
        Intent.HOME -> "Bosh sahifa."
        Intent.BACK -> "Orqaga qaytdim."
        Intent.OPEN_LAB -> "Kuzatuv laboratoriyasi ochildi."
        Intent.OPEN_CLICK_TEST -> "Bosish sinovi ochildi."
        Intent.OPEN_PARALLAX -> "Deraza ochildi. Boshingizni qimirlating."
        Intent.OPEN_PEGASUS -> "Buyruqlar ro'yxati."
        Intent.HAND_ON -> "Qo'l boshqaruvi yoqildi."
        Intent.HAND_OFF -> "Qo'l boshqaruvi o'chirildi."
        Intent.DIAG_SHOW -> "Diagnostika ko'rsatildi."
        Intent.DIAG_HIDE -> "Diagnostika yashirildi."
        Intent.RECENTER -> "Markazlandi."
        Intent.DICTATE_START -> "Aytavering, yozib boraman."
        Intent.DICTATE_STOP -> "Yozish to'xtatildi."
        Intent.CLEAR -> "Matn tozalandi."
        Intent.VOLUME_UP -> "Ovoz balandlatildi."
        Intent.VOLUME_DOWN -> "Ovoz pasaytirildi."
        Intent.MUTE -> "Ovoz o'chirildi."
        Intent.STOP -> BYE
        Intent.WHO -> WHO
        Intent.HELP -> HELP
        else -> DONE
    }
}
