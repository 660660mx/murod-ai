package com.murodai.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.murodai.app.AppGraph
import com.murodai.app.ui.screens.AgentsScreen
import com.murodai.app.ui.screens.AiHubScreen
import com.murodai.app.ui.screens.AiScreenScreen
import com.murodai.app.ui.screens.BrowserScreen
import com.murodai.app.ui.screens.ChatScreen
import com.murodai.app.ui.screens.DashboardScreen
import com.murodai.app.ui.screens.BuildCenterScreen
import com.murodai.app.ui.screens.CommandCenterScreen
import com.murodai.app.ui.screens.ProjectsScreen
import com.murodai.app.ui.screens.ResearchScreen
import com.murodai.app.ui.screens.ModelCenterScreen
import com.murodai.app.ui.screens.GamesScreen
import com.murodai.app.ui.screens.HomeScreen
import com.murodai.app.ui.screens.KnowledgeScreen
import com.murodai.app.ui.screens.LabScreen
import com.murodai.app.ui.screens.SettingsScreen
import com.murodai.app.ui.screens.StudioScreen
import com.murodai.app.ui.screens.TutorScreen
import com.murodai.app.ui.screens.VoiceScreen
import com.murodai.app.ui.theme.MurodTheme

object Routes {
    const val HOME = "home"; const val CHAT = "chat"; const val BROWSER = "browser"; const val SCREEN = "screen"
    const val TUTOR = "tutor"; const val GAMES = "games"; const val VOICE = "voice"; const val STUDIO = "studio"
    const val LAB = "lab"; const val KNOWLEDGE = "knowledge"; const val AIHUB = "aihub"; const val AGENTS = "agents"; const val SETTINGS = "settings"
    const val DASHBOARD = "dashboard"; const val MODELCENTER = "modelcenter"
    const val COMMAND = "command"; const val PROJECTS = "projects"; const val RESEARCH = "research"; const val BUILDCENTER = "buildcenter"
}

private data class BottomTab(val route: String, val emoji: String, val title: String)

private val bottomTabs = listOf(
    BottomTab(Routes.HOME, "🏠", "Bosh"), BottomTab(Routes.CHAT, "💬", "Agent"),
    BottomTab(Routes.BROWSER, "🌐", "Brauzer"), BottomTab(Routes.SCREEN, "🖥", "AI ekran"),
)

@Composable
fun MurodRoot(g: AppGraph) {
    val settings by g.settings.collectAsStateWithLifecycle()
    val stack = remember { mutableStateListOf(Routes.HOME) }
    val current = stack.last()
    fun go(route: String) {
        if (bottomTabs.any { it.route == route }) { stack.clear(); if (route != Routes.HOME) stack.add(Routes.HOME); stack.add(route) }
        else if (current != route) stack.add(route)
    }
    val back: () -> Unit = { if (stack.size > 1) stack.removeAt(stack.lastIndex) }
    BackHandler(enabled = stack.size > 1 && current != Routes.BROWSER) { back() }
    LaunchedEffect(Unit) { g.nav.collect { go(it) } }
    val openChat: (String?) -> Unit = { text -> if (!text.isNullOrBlank()) g.chat.send(text); go(Routes.CHAT) }

    MurodTheme(darkOverride = settings.darkTheme) {
        Scaffold(
            bottomBar = {
                NavigationBar {
                    bottomTabs.forEach { t ->
                        NavigationBarItem(
                            selected = current == t.route,
                            onClick = { go(t.route) },
                            icon = { Text(t.emoji, fontSize = 20.sp) },
                            label = { Text(t.title) },
                        )
                    }
                }
            },
        ) { pad ->
            Box(Modifier.fillMaxSize().padding(pad)) {
                val onBack: (() -> Unit)? = if (stack.size > 1) back else null
                when (current) {
                    Routes.HOME -> HomeScreen(g, ::go, openChat)
                    Routes.CHAT -> ChatScreen(g, onBack, ::go)
                    Routes.BROWSER -> BrowserScreen(g, onBack, openChat)
                    Routes.SCREEN -> AiScreenScreen(g, onBack, openChat)
                    Routes.TUTOR -> TutorScreen(g, onBack)
                    Routes.GAMES -> GamesScreen(g, onBack, ::go)
                    Routes.VOICE -> VoiceScreen(g, onBack)
                    Routes.STUDIO -> StudioScreen(g, onBack, openChat)
                    Routes.LAB -> LabScreen(g, onBack)
                    Routes.KNOWLEDGE -> KnowledgeScreen(g, onBack)
                    Routes.AIHUB -> AiHubScreen(g, onBack)
                    Routes.AGENTS -> AgentsScreen(g, onBack, ::go)
                    Routes.SETTINGS -> SettingsScreen(g, onBack, ::go)
                    Routes.DASHBOARD -> DashboardScreen(g, onBack, ::go)
                    Routes.MODELCENTER -> ModelCenterScreen(g, onBack)
                    Routes.COMMAND -> CommandCenterScreen(g, onBack, ::go)
                    Routes.PROJECTS -> ProjectsScreen(g, onBack, ::go)
                    Routes.RESEARCH -> ResearchScreen(g, onBack, ::go)
                    Routes.BUILDCENTER -> BuildCenterScreen(g, onBack, ::go)
                    else -> HomeScreen(g, ::go, openChat)
                }
            }
        }
    }
}
