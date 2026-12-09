package com.murodai.app

import android.content.Context
import com.murodai.app.ai.model.ModelManager
import com.murodai.app.ai.orchestrator.AiOrchestrator
import com.murodai.app.ai.provider.OpenAiCompatibleProvider
import com.murodai.app.ai.runtime.LlmRuntime
import com.murodai.app.ai.runtime.LocalRuntimeFactory
import com.murodai.app.core.security.SecretStore
import com.murodai.app.core.settings.SettingsRepository
import com.murodai.app.core.system.DeviceMonitor
import com.murodai.app.data.ChatHistoryStore

/** Oddiy qo'lda DI konteyneri (MVP). Keyingi bosqichda Hilt'ga o'tkaziladi. */
class AppContainer(context: Context) {
    private val app = context.applicationContext
    val settings = SettingsRepository(app)
    val secrets = SecretStore(app)
    val deviceMonitor = DeviceMonitor(app)
    val modelManager = ModelManager(app)
    val history = ChatHistoryStore(app)
    val localRuntime: LlmRuntime? = LocalRuntimeFactory.create()
    val onlineProvider = OpenAiCompatibleProvider()
    val orchestrator = AiOrchestrator(localRuntime, onlineProvider, deviceMonitor)
}
