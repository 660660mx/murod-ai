package uz.m1.core.games

import uz.m1.core.Rig
import uz.m1.core.Shape

/**
 * AR o'yinlar qahramonlari: KayKit skeletlari (CC0, Kay Lousberg). Animatsiyalar bir marta kadrlarga pishiriladi
 * va o'yin davomida xotirada turadi. Har o'yin faqat o'ziga kerakli kliplarni yuklaydi.
 */
class Squad(private val plan: Map<String, List<String>>, private val base: Int) {
    class Kind(val name: String, val clips: Map<String, Pair<Int, Int>>, val fps: Float) // klip → (birinchi to'r raqami, kadrlar soni)
    class Lib(val meshes: Map<Int, Shape>, val textures: Map<Int, ByteArray>, val kinds: Map<String, Kind>)
    @Volatile var lib: Lib? = null; private set
    private val lock = Any()
    /** [read] — models/NOMI.glb baytlarini beradi. Bir marta pishiriladi, keyin tayyor qaytadi. */
    fun load(read: (String) -> ByteArray): Lib = lib ?: synchronized(lock) {
        lib ?: run {
            val meshes = HashMap<Int, Shape>(); val tex = HashMap<Int, ByteArray>(); val kinds = HashMap<String, Kind>(); var id = base
            for ((name, clips) in plan) {
                val r = Rig(read("models/$name.glb")); val map = HashMap<String, Pair<Int, Int>>()
                for (c in clips) { val frames = r.bake(c, Army.FPS, if (name.endsWith("Warrior")) 1.85f else 1.75f); map[c] = id to frames.size; for (f in frames) { meshes[id] = f; r.texture?.let { tex[id] = it }; id++ } }
                kinds[name] = Kind(name, map, Army.FPS)
            }
            Lib(meshes, tex, kinds).also { lib = it }
        }
    }
}

object Army {
    const val BASE = 100; const val FPS = 15f
    /** Konter AR: yuruvchi, sehr otuvchi va mushtlashuvchi skeletlar. */
    val strike = Squad(mapOf(
        "Skeleton_Rogue" to listOf("Walking_A", "Spellcast_Shoot", "Hit_A", "Death_A", "Running_Strafe_Left"),
        "Skeleton_Warrior" to listOf("Running_A", "Unarmed_Melee_Attack_Punch_A", "Hit_A", "Death_A"),
    ), BASE)
    /** Futbol AR: darvozabon (sakrash, chetga otilish, quvonch) va to'p tepuvchi. */
    val ball = Squad(mapOf(
        "Skeleton_Warrior" to listOf("Idle_Combat", "Dodge_Left", "Dodge_Right", "Jump_Full_Short", "Cheer", "Hit_B"),
        "Skeleton_Rogue" to listOf("Idle", "Unarmed_Melee_Attack_Kick", "Taunt", "Cheer"),
    ), 400)
    val lib get() = strike.lib
    fun load(read: (String) -> ByteArray) = strike.load(read)
}
