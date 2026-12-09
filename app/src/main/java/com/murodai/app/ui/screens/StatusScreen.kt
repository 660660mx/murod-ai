package com.murodai.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.murodai.app.BuildConfig
import com.murodai.app.core.system.DeviceMonitor
import com.murodai.app.ui.MainViewModel
import kotlinx.coroutines.delay

@Composable
fun StatusScreen(vm: MainViewModel) {
    val d by vm.device.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) {
        while (true) { vm.refreshDevice(); delay(2000) }
    }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text("Tizim holati", style = MaterialTheme.typography.titleLarge)
        Row2("Qurilma", d.androidVersion)
        Row2("Protsessor (SoC)", d.socModel)
        Row2("ABI", d.abis.joinToString())
        HorizontalDivider()
        Row2("RAM (bo'sh / jami)", "${d.availRamMb} / ${d.totalRamMb} MB")
        Row2("Xotira tanqisligi", if (d.lowMemory) "HA" else "yo'q")
        Row2("Ilova heap", "${d.appHeapUsedMb} / ${d.appHeapMaxMb} MB")
        Row2("Bo'sh disk", "${d.freeStorageMb} MB")
        HorizontalDivider()
        Row2("Batareya", if (d.batteryPercent >= 0) "${d.batteryPercent}%" + (if (d.charging) " (zaryadlanmoqda)" else "") else "?")
        Row2("Harorat holati", DeviceMonitor.thermalLabel(d.thermalStatus))
        Row2("Internet", if (d.networkAvailable) "bor" else "yo'q")
        Row2("Resurs bosimi", if (d.isStressed) "YUQORI: onlaynga o'tish afzal" else "normal")
        HorizontalDivider()
        Row2("Lokal runtime", if (BuildConfig.LITERT_ENABLED) "LiteRT-LM (CPU/GPU)" else "o'chirilgan")
        Row2("NPU", "integratsiya qilinmagan (sinovdan o'tmaguncha e'lon qilinmaydi)")
        Button(onClick = vm::refreshDevice) { Text("Yangilash") }
    }
}

@Composable
private fun Row2(label: String, value: String) {
    Row(Modifier.fillMaxWidth()) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        Text(value, Modifier.weight(1.3f), style = MaterialTheme.typography.bodyMedium)
    }
}
