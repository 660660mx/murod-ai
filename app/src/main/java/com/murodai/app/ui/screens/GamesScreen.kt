package com.murodai.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.murodai.app.AppGraph
import com.murodai.app.agent.BuiltinAgents
import com.murodai.app.games.GameModes
import com.murodai.app.games.TicTacToe
import com.murodai.app.ui.Routes
import com.murodai.app.ui.theme.Coral
import com.murodai.app.ui.theme.Indigo
import com.murodai.app.ui.theme.Teal
import kotlinx.coroutines.delay

@Composable
fun GamesScreen(g: AppGraph, onBack: (() -> Unit)?, go: (String) -> Unit) {
    Column(Modifier.fillMaxSize()) {
        ScreenBar("🎲 O'yinlar", onBack)
        Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) {
            TicTacToeCard()
            SectionTitle("AI bilan birga o'ynash")
            Hint("O'yin ustasi agenti siz bilan suhbat orqali o'ynaydi, kerak bo'lsa AI ekranida maydon chizadi.")
            GameModes.all.forEach { m ->
                Card(Modifier.fillMaxWidth().padding(vertical = 5.dp).clickable {
                    g.chat.newChat(BuiltinAgents.GAME_MASTER.id, m.starter); go(Routes.CHAT)
                }) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(m.emoji, fontSize = 30.sp, modifier = Modifier.padding(end = 12.dp))
                        Column {
                            Text(m.title, fontWeight = FontWeight.SemiBold)
                            Hint(m.subtitle)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TicTacToeCard() {
    var board by remember { mutableStateOf(CharArray(9) { ' ' }) }
    var level by rememberSaveable { mutableIntStateOf(1) }
    var score by remember { mutableStateOf(Triple(0, 0, 0)) } // siz, AI, durang
    var aiTurn by remember { mutableStateOf(false) }
    val result = TicTacToe.winner(board)
    val line = TicTacToe.winningLine(board)

    LaunchedEffect(aiTurn) {
        if (aiTurn && TicTacToe.winner(board) == null) {
            delay(350)
            val b = board.copyOf(); b[TicTacToe.bestMove(b.copyOf(), 'O', level)] = 'O'; board = b
            aiTurn = false
            when (TicTacToe.winner(b)) { 'O' -> score = score.copy(second = score.second + 1); 'D' -> score = score.copy(third = score.third + 1) }
        }
    }

    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(MaterialTheme.colorScheme.surfaceVariant).padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("❌⭕ X-O: siz va AI", fontWeight = FontWeight.Bold, fontSize = 18.sp)
        Text("Siz ${score.first} · AI ${score.second} · Durang ${score.third}", style = MaterialTheme.typography.labelLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(vertical = 6.dp)) {
            listOf("Oson", "O'rta", "Yengilmas").forEachIndexed { i, t -> FilterChip(level == i, { level = i }, label = { Text(t) }) }
        }
        Column(Modifier.fillMaxWidth(0.8f).aspectRatio(1f)) {
            for (r in 0..2) Row(Modifier.weight(1f)) {
                for (c in 0..2) {
                    val i = r * 3 + c
                    val win = line?.contains(i) == true
                    Box(
                        Modifier.weight(1f).fillMaxSize().padding(4.dp).clip(RoundedCornerShape(16.dp))
                            .background(if (win) Teal.copy(alpha = 0.35f) else MaterialTheme.colorScheme.surface)
                            .clickable(enabled = board[i] == ' ' && result == null && !aiTurn) {
                                val b = board.copyOf(); b[i] = 'X'; board = b
                                when (TicTacToe.winner(b)) {
                                    'X' -> score = score.copy(first = score.first + 1)
                                    'D' -> score = score.copy(third = score.third + 1)
                                    null -> aiTurn = true
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(board[i].toString(), fontSize = 40.sp, fontWeight = FontWeight.Bold, color = if (board[i] == 'X') Indigo else Coral)
                    }
                }
            }
        }
        val msg = when (result) { 'X' -> "🎉 Siz yutdingiz!"; 'O' -> "🤖 AI yutdi"; 'D' -> "🤝 Durang"; else -> if (aiTurn) "AI o'ylayapti…" else "Sizning navbatingiz (X)" }
        Text(msg, modifier = Modifier.padding(top = 8.dp), fontWeight = FontWeight.Medium, color = if (result == 'X') Color(0xFF16A34A) else MaterialTheme.colorScheme.onSurface)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { board = CharArray(9) { ' ' }; aiTurn = false }) { Text("Yangi o'yin") }
            OutlinedButton(onClick = { board = CharArray(9) { ' ' }; aiTurn = true }) { Text("AI boshlasin") }
        }
    }
}
