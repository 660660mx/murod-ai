package com.murodai.app.ui

import com.murodai.app.AppGraph
import com.murodai.app.agent.BuiltinAgents
import com.murodai.app.engine.Msg
import com.murodai.app.tutor.Cefr
import com.murodai.app.tutor.TutorPrompts
import com.murodai.app.tutor.TutorTags
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class TutorLine(val id: Long, val fromStudent: Boolean, val text: String, val fixes: List<Pair<String, String>> = emptyList(), val words: List<Pair<String, String>> = emptyList())

data class TutorChatUi(val lines: List<TutorLine> = emptyList(), val draft: String? = null, val busy: Boolean = false, val error: String? = null)

/** Ingliz tili suhbat darsi: darajaga moslashgan, xatolarni tuzatadi, yangi so'zlarni kartochkaga qo'shadi. */
class TutorController(private val g: AppGraph) {
    private val _ui = MutableStateFlow(TutorChatUi())
    val ui: StateFlow<TutorChatUi> = _ui.asStateFlow()
    private var job: Job? = null

    fun reset() { job?.cancel(); _ui.value = TutorChatUi() }

    fun send(text: String, onReply: (String) -> Unit = {}) {
        val t = text.trim()
        if (t.isEmpty() || _ui.value.busy) return
        val st = g.tutor.state.value
        _ui.value = _ui.value.copy(lines = _ui.value.lines + TutorLine(System.nanoTime(), true, t), busy = true, draft = "", error = null)
        job = g.scope.launch {
            try {
                val (engine, reason) = g.agent.pickEngine(BuiltinAgents.TEACHER, g.settings.value)
                if (engine == null) { _ui.value = _ui.value.copy(error = reason); return@launch }
                val system = TutorPrompts.conversation(st.level ?: Cefr.A2, st.interests, st.goal, st.mistakes, g.settings.value.userName)
                val history = _ui.value.lines.takeLast(16).map { Msg(if (it.fromStudent) "user" else "assistant", it.text) }
                val sb = StringBuilder()
                engine.generate(listOf(Msg("system", system)) + history, 400).collect { sb.append(it); _ui.value = _ui.value.copy(draft = TutorTags.parse(sb.toString()).clean) }
                val parsed = TutorTags.parse(sb.toString())
                _ui.value = _ui.value.copy(lines = _ui.value.lines + TutorLine(System.nanoTime(), false, parsed.clean, parsed.fixes, parsed.words))
                g.tutor.addMistakes(parsed.fixes)
                g.tutor.addWords(parsed.words)
                g.tutor.reward(if (parsed.fixes.isEmpty()) 6 else 4)
                onReply(parsed.clean)
            } catch (c: kotlinx.coroutines.CancellationException) {
                throw c
            } catch (e: Throwable) {
                _ui.value = _ui.value.copy(error = e.message ?: "Xato")
            } finally {
                _ui.value = _ui.value.copy(busy = false, draft = null)
            }
        }
    }

    fun transcript(): String = _ui.value.lines.takeLast(30).joinToString("\n") { (if (it.fromStudent) "Student: " else "Teacher: ") + it.text }
}
