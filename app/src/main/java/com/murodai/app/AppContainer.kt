package com.murodai.app

import android.content.Context
import com.murodai.app.ai.model.ModelManager
import com.murodai.app.ai.orchestrator.AiOrchestrator
import com.murodai.app.ai.provider.OpenAiCompatibleProvider
import com.murodai.app.ai.runtime.LlmRuntime
import com.murodai.app.ai.runtime.LocalRuntimeFactory
import com.murodai.app.ai.service.AiService
import com.murodai.app.core.security.SecretStore
import com.murodai.app.core.settings.SettingsRepository
import com.murodai.app.core.system.DeviceMonitor
import com.murodai.app.data.ChatRepository
import com.murodai.app.lab.LabProjectStore
import com.murodai.app.memory.MemoryStore
import com.murodai.app.vision.VisionAnalyzer
import com.murodai.app.voice.Speaker
import com.murodai.app.voice.SpeechInput

/** Qo'lda DI konteyneri: barcha xizmatlar bitta joyda yaratiladi. */
class AppContainer(context: Context) {
    val app: Context = context.applicationContext
    val settings = SettingsRepository(app)
    val secrets = SecretStore(app)
    val deviceMonitor = DeviceMonitor(app)
    val modelManager = ModelManager(app)
    val chats = ChatRepository(app.filesDir)
    val memory = MemoryStore(app.filesDir)
    val lab = LabProjectStore(app.filesDir)
    val localRuntime: LlmRuntime? = LocalRuntimeFactory.create()
    val onlineProvider = OpenAiCompatibleProvider()
    val orchestrator = AiOrchestrator(localRuntime, onlineProvider, deviceMonitor)
    val ai = AiService(orchestrator, settings, secrets, memory)
    val speaker by lazy { Speaker(app) }
    val speech by lazy { SpeechInput(app) }
    val vision by lazy { VisionAnalyzer() }
}
