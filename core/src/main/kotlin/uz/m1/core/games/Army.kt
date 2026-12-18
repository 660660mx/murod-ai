package uz.m1.core.games

import uz.m1.core.Rig
import uz.m1.core.Shape

/**
 * Konter AR qahramonlari: KayKit skeletlari (CC0, Kay Lousberg). Animatsiyalar bir marta kadrlarga pishiriladi
 * va o'yin davomida xotirada turadi. Ilova buni fon oqimida oldindan yuklaydi.
 */
object Army {
    class Kind(val name: String, val clips: Map<String, Pair<Int, Int>>, val fps: Float) // klip → (birinchi to'r raqami, kadrlar soni)
    class Lib(val meshes: Map<Int, Shape>, val textures: Map<Int, ByteArray>, val kinds: Map<String, Kind>)
    const val BASE = 100; const val FPS = 10f
    @Volatile var lib: Lib? = null; private set
    private val lock = Any()
    private val PLAN = mapOf(
        "Skeleton_Rogue" to listOf("Walking_A", "Spellcast_Shoot", "Hit_A", "Death_A", "Running_Strafe_Left"),
        "Skeleton_Warrior" to listOf("Running_A", "Unarmed_Melee_Attack_Punch_A", "Hit_A", "Death_A"),
    )

    /** [read] — models/NOMI.glb baytlarini beradi. Bir marta pishiriladi, keyin tayyor qaytadi. */
    fun load(read: (String) -> ByteArray): Lib = lib ?: synchronized(lock) {
        lib ?: run {
            val meshes = HashMap<Int, Shape>(); val tex = HashMap<Int, ByteArray>(); val kinds = HashMap<String, Kind>(); var id = BASE; val fps = FPS
            for ((name, clips) in PLAN) {
                val r = Rig(read("models/$name.glb")); val map = HashMap<String, Pair<Int, Int>>()
                for (c in clips) { val frames = r.bake(c, fps, if (name.endsWith("Warrior")) 1.85f else 1.75f); map[c] = id to frames.size; for (f in frames) { meshes[id] = f; r.texture?.let { tex[id] = it }; id++ } }
                kinds[name] = Kind(name, map, fps)
            }
            Lib(meshes, tex, kinds).also { lib = it }
        }
    }
}
