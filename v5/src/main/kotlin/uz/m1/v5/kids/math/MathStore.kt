package uz.m1.v5.kids.math

import android.content.Context
import uz.m1.v5.games.PlayMode
import uz.m1.v5.kernel.kids.math.GameId
import uz.m1.v5.kernel.kids.math.Learner
import uz.m1.v5.kernel.kids.math.ParentSettings
import uz.m1.v5.kernel.kids.math.PlayKind
import java.util.TimeZone

/**
 * Bolaning natijalari va ota-ona sozlamalari — faqat telefonda (SharedPreferences "kids_math").
 * Hech qayerga yuborilmaydi; shaxsiy ma'lumot sifatida faqat yosh saqlanadi.
 */
object MathStore {
    private const val PREFS = "kids_math"
    private var learner: Learner? = null

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun learner(ctx: Context): Learner = learner ?: Learner().also { it.decode(prefs(ctx).getString("learner", null)); learner = it }
    fun saveLearner(ctx: Context) { learner?.let { prefs(ctx).edit().putString("learner", it.encode()).apply() } }

    fun settings(ctx: Context): ParentSettings = ParentSettings.decode(prefs(ctx).getString("settings", null))
    fun saveSettings(ctx: Context, s: ParentSettings) = prefs(ctx).edit().putString("settings", s.encode()).apply()

    /** Mahalliy kun raqami (yarim tunda almashadi). */
    fun today(): Int { val now = System.currentTimeMillis(); return ((now + TimeZone.getDefault().getOffset(now)) / 86_400_000L).toInt() }

    /** AR xavfsizlik eslatmasi kuniga bir marta tasdiqlanadi. */
    fun safetyOk(ctx: Context) = prefs(ctx).getInt("safetyDay", -1) == today()
    fun setSafety(ctx: Context) = prefs(ctx).edit().putInt("safetyDay", today()).apply()

    /** Ota-ona bugunga qo'shib bergan daqiqalar. */
    fun extraMinutes(ctx: Context): Int = if (prefs(ctx).getInt("extraDay", -1) == today()) prefs(ctx).getInt("extra", 0) else 0
    fun addExtra(ctx: Context, min: Int) = prefs(ctx).edit().putInt("extraDay", today()).putInt("extra", extraMinutes(ctx) + min).apply()

    /** Bugun o'ynaladigan qolgan soniyalar (cheklov yo'q bo'lsa — Int.MAX_VALUE). */
    fun secondsLeft(ctx: Context): Int {
        val s = settings(ctx)
        if (s.minutes <= 0) return Int.MAX_VALUE
        val l = learner(ctx)
        val used = if (l.secondsDay == today()) l.secondsToday else 0
        return (s.minutes + extraMinutes(ctx)) * 60 - used
    }

    fun reset(ctx: Context) { learner = Learner(); prefs(ctx).edit().remove("learner").apply() }
}

/** Bitta o'yin sozlamasi. [robo] — robot do'st darajasi (0 — yo'q). */
data class MathConfig(
    val game: GameId, val level: Int, val kind: PlayKind, val mode: PlayMode, val robo: Int, val seed: Long, val count: Int,
)
