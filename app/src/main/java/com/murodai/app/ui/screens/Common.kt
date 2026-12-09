package com.murodai.app.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

fun copyToClipboard(context: Context, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText("Murod AI", text))
    Toast.makeText(context, "Nusxalandi", Toast.LENGTH_SHORT).show()
}

fun toast(context: Context, text: String) = Toast.makeText(context, text, Toast.LENGTH_LONG).show()

/** Matnni oddiy qismlarga va ``` kod bloklariga ajratib ko'rsatadi; kod bloklarida nusxalash tugmasi. */
@Composable
fun RichText(text: String) {
    val context = LocalContext.current
    val parts = remember(text) { splitCode(text) }
    Column {
        parts.forEach { (isCode, content) ->
            if (isCode) {
                Column(
                    Modifier.fillMaxWidth().padding(vertical = 4.dp)
                        .background(MaterialTheme.colorScheme.inverseSurface.copy(alpha = 0.92f), RoundedCornerShape(8.dp))
                        .padding(8.dp)
                ) {
                    SelectionContainer {
                        Text(
                            content,
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.inverseOnSurface,
                        )
                    }
                    TextButton(onClick = { copyToClipboard(context, content) }) { Text("Kodni nusxalash") }
                }
            } else if (content.isNotBlank()) {
                SelectionContainer { Text(content.trim(), style = MaterialTheme.typography.bodyMedium) }
            }
        }
    }
}

fun splitCode(text: String): List<Pair<Boolean, String>> {
    val out = mutableListOf<Pair<Boolean, String>>()
    val regex = Regex("```[a-zA-Z0-9_+-]*[ \\t]*\\r?\\n?([\\s\\S]*?)(```|$)")
    var last = 0
    for (m in regex.findAll(text)) {
        if (m.range.first > last) out += Pair(false, text.substring(last, m.range.first))
        out += Pair(true, m.groupValues[1].trimEnd())
        last = m.range.last + 1
    }
    if (last < text.length) out += Pair(false, text.substring(last))
    return out
}
