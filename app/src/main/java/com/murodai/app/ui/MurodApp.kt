package com.murodai.app.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.murodai.app.ui.screens.ChatScreen
import com.murodai.app.ui.screens.LabScreen
import com.murodai.app.ui.screens.MoreScreen
import com.murodai.app.ui.screens.StudioScreen
import com.murodai.app.ui.screens.VoiceScreen
import com.murodai.app.ui.theme.MurodTheme

private data class Tab(val title: String, val icon: ImageVector)

private val tabs = listOf(
    Tab("Chat", Icons.Filled.Home),
    Tab("Ovoz", Icons.Filled.Call),
    Tab("Studiya", Icons.Filled.Face),
    Tab("Lab", Icons.Filled.Build),
    Tab("Ko'proq", Icons.Filled.Menu),
)

@Composable
fun MurodApp(vm: MainViewModel) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    var selected by rememberSaveable { mutableIntStateOf(0) }
    val goToChat: (String) -> Unit = { text -> vm.sendFromElsewhere(text); selected = 0 }
    MurodTheme(darkOverride = settings.darkTheme) {
        Scaffold(
            bottomBar = {
                NavigationBar {
                    tabs.forEachIndexed { i, tab ->
                        NavigationBarItem(
                            selected = selected == i,
                            onClick = { selected = i },
                            icon = { Icon(tab.icon, contentDescription = tab.title) },
                            label = { Text(tab.title) },
                        )
                    }
                }
            }
        ) { padding ->
            Box(Modifier.fillMaxSize().padding(padding)) {
                when (selected) {
                    0 -> ChatScreen(vm)
                    1 -> VoiceScreen(vm)
                    2 -> StudioScreen(vm, goToChat)
                    3 -> LabScreen(vm)
                    else -> MoreScreen(vm)
                }
            }
        }
    }
}
