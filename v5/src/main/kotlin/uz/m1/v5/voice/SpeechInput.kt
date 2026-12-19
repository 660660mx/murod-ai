package uz.m1.v5.voice

/** Nutqni matnga aylantiruvchi manba. Hamma chaqiruvlar va javoblar asosiy oqimda. */
interface SpeechInput {
    interface Listener {
        fun onPartial(text: String)
        fun onFinal(text: String)
        /** Ovoz balandligi 0..1 (mikrofon halqasini jonlantirish uchun). */
        fun onLevel(level: Float) {}
        fun onListening(on: Boolean)
        fun onError(message: String)
    }

    val name: String
    /** Uzluksiz tinglay oladimi ("Pegasus" deb chaqirish uchun). */
    val continuous: Boolean
    fun start(listener: Listener)
    fun stop()
    /** O'zimiz gapirayotganda o'z ovozimizni eshitmaslik uchun. */
    fun pause(paused: Boolean) {}
    fun release()
}
