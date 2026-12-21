package uz.m1.v5.screens

import android.view.View
import uz.m1.v5.MainActivity
import uz.m1.v5.kernel.Feature
import uz.m1.v5.kernel.TrackFrame

/**
 * Ilova bo'limi. Har bo'lim o'ziga kerakli modellarni aytadi ([features]) — boshqalari yoqilmaydi (NF-03).
 */
abstract class Screen(protected val host: MainActivity) {
    abstract val title: String
    /** Shu bo'limda kerakli kuzatuv modellari. */
    open val features: Set<Feature> get() = emptySet()
    /** Qo'l kursori yoqilsinmi (HAND kerak bo'lsa odatda ha). */
    open val handCursor: Boolean get() = Feature.HAND in features
    /** Kamera tasviri fonda ko'rinsinmi. */
    open val wantsPreview: Boolean get() = false
    /**
     * Bo'lim kamerani o'zi ochadi (ARCore yoki orqa kamera): umumiy "qo'l bilan boshqarish" old kamerani yoqmaydi —
     * ikki kamera bir vaqtda ochilsa ko'p telefonlarda ikkalasi ham ishlamay qoladi.
     */
    open val ownsCamera: Boolean get() = false
    /** Qo'l kursori yonida kuzatilgan qo'l tasviri chizilsinmi (bo'lim o'zi chizsa false). */
    open val showHandSkin: Boolean get() = true

    /** true: ko'rinish butun ekranni egallaydi, tizim chiziqlari ostiga ham; bo'lim [onInsets] bilan o'zi moslaydi. */
    open val edgeToEdge: Boolean get() = false
    open fun onInsets(safe: android.graphics.Rect) {}

    abstract fun createView(): View
    open fun onShown() {}
    open fun onHidden() {}
    /** Kuzatuv oqimidan: tez bo'lsin, asosiy oqimni kutmasin. */
    open fun onFrame(frame: TrackFrame) {}
    /**
     * Ovozli buyruqni bo'limning o'zi bajarishi (masalan brauzer "pastga", deraza "markazla").
     * @return javob matni yoki null (umumiy ishlovchiga o'tadi).
     */
    open fun onCommand(c: uz.m1.v5.kernel.voice.Command): String? = null
    /** Diktovka va "... deb yoz" matni shu maydonga yoziladi (bo'lsa). */
    open val textTarget: android.widget.EditText? get() = null

    /** Asosiy oqimdan, har ekran kadrida. */
    open fun onVsync(nowMs: Long) {}

    /** Ilova orqa fonga ketdi / qaytdi (bo'lim ochiq turganda). Kamerani o'zi boshqaradigan bo'limlar uchun. */
    open fun onPauseScreen() {}
    /** Orqaga tugmasi: bo'lim ichida yopiladigan narsa bo'lsa yopib true qaytaradi (bo'lim yopilmaydi). */
    open fun onBack(): Boolean = false
    open fun onResumeScreen() {}
}
