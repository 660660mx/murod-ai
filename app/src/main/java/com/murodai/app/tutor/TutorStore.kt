package com.murodai.app.tutor

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.LocalDate

data class TutorState(
    val level: Cefr? = null,
    val goal: String = "",
    val interests: String = "",
    val xp: Int = 0,
    val streak: Int = 0,
    val lastDay: String = "",
    val mistakes: List<String> = emptyList(),
    val cards: List<Card> = emptyList(),
    val sessions: Int = 0,
)

/** Ingliz tili o'quvchisi profili va natijalari: bitta JSON fayl, atomik yozish. */
class TutorStore(root: File) {
    private val file = File(root, "tutor.json")
    private val lock = Mutex()
    private val _state = MutableStateFlow(load())
    val state: StateFlow<TutorState> = _state.asStateFlow()

    suspend fun update(f: (TutorState) -> TutorState) = lock.withLock {
        val n = f(_state.value)
        _state.value = n
        withContext(Dispatchers.IO) { write(n) }
    }

    /** XP qo'shish + kunlik ketma-ketlik (streak). */
    suspend fun reward(xp: Int, today: LocalDate = LocalDate.now()) = update { s ->
        val t = today.toString()
        val streak = when (s.lastDay) {
            t -> s.streak
            today.minusDays(1).toString() -> s.streak + 1
            else -> 1
        }
        s.copy(xp = s.xp + xp, streak = streak, lastDay = t)
    }

    suspend fun addMistakes(fixes: List<Pair<String, String>>) {
        if (fixes.isEmpty()) return
        update { s -> s.copy(mistakes = (fixes.map { "${it.first} → ${it.second}" } + s.mistakes).distinct().take(40)) }
    }

    suspend fun addWords(words: List<Pair<String, String>>) {
        if (words.isEmpty()) return
        update { s ->
            val known = s.cards.map { it.word.lowercase() }.toSet()
            s.copy(cards = s.cards + words.filter { it.first.lowercase() !in known }.map { Card(it.first, it.second) })
        }
    }

    private fun load(): TutorState = runCatching {
        val o = JSONObject(file.readText())
        val cards = o.optJSONArray("cards") ?: JSONArray()
        val mistakes = o.optJSONArray("mistakes") ?: JSONArray()
        TutorState(
            level = Cefr.parse(o.optString("level")),
            goal = o.optString("goal"), interests = o.optString("interests"),
            xp = o.optInt("xp"), streak = o.optInt("streak"), lastDay = o.optString("lastDay"),
            mistakes = List(mistakes.length()) { mistakes.getString(it) },
            cards = List(cards.length()) {
                val c = cards.getJSONObject(it)
                Card(c.getString("w"), c.optString("m"), c.optString("e"), c.optDouble("ease", 2.5), c.optInt("i"), c.optInt("r"), c.optLong("d"))
            },
            sessions = o.optInt("sessions"),
        )
    }.getOrDefault(TutorState())

    private fun write(s: TutorState) {
        val o = JSONObject().put("level", s.level?.name ?: "").put("goal", s.goal).put("interests", s.interests)
            .put("xp", s.xp).put("streak", s.streak).put("lastDay", s.lastDay).put("sessions", s.sessions)
            .put("mistakes", JSONArray(s.mistakes))
            .put("cards", JSONArray().also { arr ->
                s.cards.forEach { c -> arr.put(JSONObject().put("w", c.word).put("m", c.meaning).put("e", c.example).put("ease", c.ease).put("i", c.interval).put("r", c.reps).put("d", c.due)) }
            })
        val tmp = File(file.parentFile, file.name + ".tmp")
        tmp.writeText(o.toString())
        if (!tmp.renameTo(file)) { file.delete(); tmp.renameTo(file) }
    }
}
