package uz.m1.v5.games

import uz.m1.v5.MainActivity
import uz.m1.v5.net.Room
import uz.m1.v5.screens.Screen

/** Qanday o'ynaladi: bot bilan (daraja 1..3), bir telefonda navbat bilan yoki xonada boshqa odamlar bilan. */
sealed class PlayMode {
    data class Bot(val level: Int) : PlayMode()
    data class Local(val players: Int) : PlayMode()
    data class Online(val room: Room) : PlayMode()
}

/** O'yinlar ro'yxati: har bosqichda yangi o'yin shu yerga qo'shiladi. */
object Games {
    private val factories = LinkedHashMap<String, (MainActivity, PlayMode) -> Screen>()

    fun register(id: String, f: (MainActivity, PlayMode) -> Screen) { factories[id] = f }
    fun available(id: String) = factories.containsKey(id)
    fun create(host: MainActivity, id: String, mode: PlayMode): Screen? = factories[id]?.invoke(host, mode)
}
