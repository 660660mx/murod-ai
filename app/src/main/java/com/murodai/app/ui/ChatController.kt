package com.murodai.app.ui

import com.murodai.app.AppGraph
import com.murodai.app.agent.AgentEvent
import com.murodai.app.agent.AgentProfile
import com.murodai.app.agent.ToolContext
import com.murodai.app.data.ChatMessage
import com.murodai.app.data.ChatRepository
import com.murodai.app.data.Conversation
import com.murodai.app.engine.Msg
import com.murodai.app.knowledge.MemoryRanker
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class ChatUi(
    val conversation: Conversation = Conversation(System.currentTimeMillis(), "Yangi suhbat", System.currentTimeMillis(), emptyList()),
    val profileId: String = "universal",
    val draft: String? = null,
    val status: String? = null,
    val busy: Boolean = false,
)

/** Suhbat holati ilova darajasida — ekranlar almashganda ham javob davom etadi. */
class ChatController(private val g: AppGraph) {
    private val _ui = MutableStateFlow(ChatUi())
    val ui: StateFlow<ChatUi> = _ui.asStateFlow()
    private val _list = MutableStateFlow<List<Conversation>>(emptyList())
    val list: StateFlow<List<Conversation>> = _list.asStateFlow()
    private var job: Job? = null

    init { g.scope.launch { _list.value = g.chats.list() } }

    val profile: AgentProfile get() = g.agents.find(_ui.value.profileId)

    fun newChat(profileId: String = _ui.value.profileId, starter: String? = null) {
        stop()
        val now = System.currentTimeMillis()
        _ui.value = ChatUi(Conversation(now, "Yangi suhbat", now, emptyList()), profileId)
        if (!starter.isNullOrBlank()) send(starter)
    }

    fun open(c: Conversation) { stop(); _ui.value = ChatUi(c, _ui.value.profileId) }

    fun setProfile(id: String) { _ui.value = _ui.value.copy(profileId = id) }

    fun delete(c: Conversation) = g.scope.launch {
        g.chats.delete(c.id); _list.value = g.chats.list()
        if (_ui.value.conversation.id == c.id) newChat()
    }

    fun stop() {
        job?.cancel(); job = null
        _ui.value = _ui.value.copy(busy = false, draft = null, status = null)
    }

    private fun append(m: ChatMessage) {
        val c = _ui.value.conversation
        val title = if (c.messages.isEmpty() && m.role == "user") ChatRepository.titleFrom(m.text) else c.title
        _ui.value = _ui.value.copy(conversation = c.copy(title = title, updatedAt = System.currentTimeMillis(), messages = c.messages + m))
    }

    private fun persist() = g.scope.launch { g.chats.save(_ui.value.conversation); _list.value = g.chats.list() }

    fun send(text: String) {
        val t = text.trim()
        if (t.isEmpty() || _ui.value.busy) return
        append(ChatMessage(System.nanoTime(), "user", t))
        // "Eslab qol: ..." kabi gaplardan faktni darhol xotiraga yozish
        MemoryRanker.extractFact(t)?.let { f -> g.scope.launch { g.db.addFact(f, "suhbat") } }
        val history = _ui.value.conversation.messages.filter { (it.role == "user" || it.role == "assistant") && !it.isError }
            .takeLast(24).map { Msg(it.role, it.text) }
        val ctx = object : ToolContext {
            override fun showOnScreen(html: String) {
                g.showOnScreen(html)
                append(ChatMessage(System.nanoTime(), "tool", "🖥 AI ekranida ko'rsatdi", source = "screen"))
            }
            override fun openBrowser(url: String) {
                g.openInBrowser(url)
                append(ChatMessage(System.nanoTime(), "tool", "🌐 $url", source = "browser"))
            }
        }
        _ui.value = _ui.value.copy(busy = true, draft = "", status = "O'ylayapti…")
        job = g.scope.launch {
            try {
                g.agent.run(history, profile, g.settings.value, ctx).collect { e ->
                    when (e) {
                        is AgentEvent.Draft -> _ui.value = _ui.value.copy(draft = e.text)
                        is AgentEvent.ToolStarted -> _ui.value = _ui.value.copy(draft = "", status = "🔧 ${toolTitle(e.name)}…")
                        is AgentEvent.ToolFinished -> append(ChatMessage(System.nanoTime(), "tool", "🔧 ${toolTitle(e.name)}: " + e.result.take(300).replace('\n', ' '), source = e.name))
                        is AgentEvent.Final -> append(ChatMessage(System.nanoTime(), "assistant", e.text, source = e.engine))
                        is AgentEvent.Failed -> append(ChatMessage(System.nanoTime(), "assistant", e.message, isError = true))
                    }
                }
            } finally {
                _ui.value = _ui.value.copy(busy = false, draft = null, status = null)
                persist()
            }
        }
    }

    companion object {
        fun toolTitle(name: String) = when (name) {
            "web_search" -> "Internetdan qidirmoqda"
            "read_url" -> "Sahifani o'qimoqda"
            "knowledge_search" -> "Bilim bazasini ko'rmoqda"
            "learn_topic" -> "Mavzuni o'rganmoqda"
            "save_note" -> "Eslatma saqlamoqda"
            "remember" -> "Eslab qolmoqda"
            "ask_ai" -> "Boshqa AI'dan so'ramoqda"
            "show_screen" -> "Ekranda chizmoqda"
            "express" -> "So'zsiz ifodalamoqda"
            "open_browser" -> "Brauzerni ochmoqda"
            "calculate" -> "Hisoblamoqda"
            "current_time" -> "Vaqtni bilmoqda"
            "create_agent" -> "Yangi agent yaratmoqda"
            else -> name
        }
    }
}
