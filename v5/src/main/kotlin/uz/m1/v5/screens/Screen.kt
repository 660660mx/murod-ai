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

    /** true: ko'rinish butun ekranni egallaydi, tizim chiziqlari ostiga ham; bo'lim [onInsets] bilan o'zi moslaydi. */
    open val edgeToEdge: Boolean get() = false
    open fun onInsets(safe: android.graphics.Rect) {}

    abstract fun createView(): View
    open fun onShown() {}
    open fun onHidden() {}
    /** Kuzatuv oqimidan: tez bo'lsin, asosiy oqimni kutmasin. */
    open fun onFrame(frame: TrackFrame) {}
    /** Asosiy oqimdan, har ekran kadrida. */
    open fun onVsync(nowMs: Long) {}
}
