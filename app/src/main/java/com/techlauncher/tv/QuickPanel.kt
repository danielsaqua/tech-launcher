package com.techlauncher.tv

import android.bluetooth.BluetoothManager
import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val DIM_TEXT = Color.White.copy(alpha = 0.7f)

private fun audioOutputs(ctx: Context): List<String> = try {
    val am = ctx.getSystemService(AudioManager::class.java)
    am.getDevices(AudioManager.GET_DEVICES_OUTPUTS).mapNotNull { d ->
        when (d.type) {
            AudioDeviceInfo.TYPE_HDMI, AudioDeviceInfo.TYPE_HDMI_ARC, AudioDeviceInfo.TYPE_HDMI_EARC -> "HDMI (TV)"
            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP -> "Bluetooth: " + d.productName
            AudioDeviceInfo.TYPE_USB_HEADSET, AudioDeviceInfo.TYPE_USB_DEVICE -> "USB: " + d.productName
            AudioDeviceInfo.TYPE_WIRED_HEADPHONES, AudioDeviceInfo.TYPE_WIRED_HEADSET -> "Fone com fio"
            else -> null
        }
    }.distinct()
} catch (e: Exception) {
    emptyList()
}

private fun bluetoothOn(ctx: Context): Boolean? = try {
    ctx.getSystemService(BluetoothManager::class.java)?.adapter?.isEnabled
} catch (e: Exception) {
    null
}

@Composable
fun QuickPanel(state: UiState) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val accent = state.accent
    val net = rememberNetInfo()
    val am = remember { ctx.getSystemService(AudioManager::class.java) }
    val maxVol = remember { am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1) }
    var vol by remember { mutableIntStateOf(am.getStreamVolume(AudioManager.STREAM_MUSIC)) }
    var outputs by remember { mutableStateOf(audioOutputs(ctx)) }
    var bt by remember { mutableStateOf(bluetoothOn(ctx)) }
    var speed by remember { mutableStateOf<String?>(null) }
    var testing by remember { mutableStateOf(false) }
    var now by remember { mutableStateOf(System.currentTimeMillis()) }

    LaunchedEffect(Unit) {
        while (true) {
            delay(3000)
            outputs = audioOutputs(ctx)
            bt = bluetoothOn(ctx)
            vol = am.getStreamVolume(AudioManager.STREAM_MUSIC)
            now = System.currentTimeMillis()
            state.refreshSleepAt()
        }
    }

    PanelScaffold("Painel rápido", "Internet, Bluetooth, som e timer", accent, { state.screen = Screen.HOME }) { first ->
        // ---------------- Internet
        T("Internet", 15, weight = FontWeight.Medium)
        val status = when {
            net.type == "Sem conexão" -> "Sem conexão"
            !net.online -> "${net.type} conectado, mas sem internet"
            net.bars >= 0 -> "${net.type} conectado · sinal ${net.bars}/4"
            else -> "${net.type} conectado"
        }
        T(status, 13, if (net.online) accent else Color(0xFFFF8A65))
        T("Usando agora: ↓ " + NetStatus.formatRate(net.rxRate), 12, DIM_TEXT)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            TvButton(if (testing) "Testando…" else "Testar velocidade", accent, Modifier.focusRequester(first)) {
                if (!testing) {
                    testing = true
                    speed = null
                    scope.launch {
                        val mbps = withContext(Dispatchers.IO) { NetStatus.speedTest() }
                        speed = if (mbps == null) "Não consegui testar agora."
                        else String.format(Locale("pt", "BR"), "Velocidade: %.0f Mbps", mbps)
                        testing = false
                    }
                }
            }
            TvButton("Configurar Wi-Fi", accent) { Optimizer.openSettings(ctx, Settings.ACTION_WIFI_SETTINGS) }
        }
        speed?.let { T(it, 14, accent, FontWeight.SemiBold) }

        Line()
        // ---------------- Bluetooth
        T("Bluetooth", 15, weight = FontWeight.Medium)
        T(
            when (bt) {
                true -> "Ligado"
                false -> "Desligado"
                null -> "Estado desconhecido"
            },
            13, DIM_TEXT,
        )
        TvButton("Parear fone ou controle", accent) { Optimizer.openSettings(ctx, Settings.ACTION_BLUETOOTH_SETTINGS) }

        Line()
        // ---------------- Som
        T("Som", 15, weight = FontWeight.Medium)
        T("Saída: " + (outputs.joinToString(" + ").ifEmpty { "HDMI (TV)" }), 13, DIM_TEXT)
        if (am.isVolumeFixed) {
            T("O volume é controlado pela TV (use o controle da TV).", 12, DIM_TEXT)
        } else {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TvButton("−", accent) {
                    am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_LOWER, AudioManager.FLAG_SHOW_UI)
                    vol = am.getStreamVolume(AudioManager.STREAM_MUSIC)
                }
                Box(
                    Modifier.weight(1f).height(8.dp).clip(RoundedCornerShape(4.dp))
                        .background(Color.White.copy(alpha = 0.1f))
                ) {
                    Box(Modifier.fillMaxHeight().fillMaxWidth(vol.toFloat() / maxVol).background(accent))
                }
                TvButton("+", accent) {
                    am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_RAISE, AudioManager.FLAG_SHOW_UI)
                    vol = am.getStreamVolume(AudioManager.STREAM_MUSIC)
                }
            }
        }
        TvButton("Configurações de som", accent) { Optimizer.openSettings(ctx, Settings.ACTION_SOUND_SETTINGS) }

        Line()
        // ---------------- Timer pra dormir
        T("Timer pra dormir", 15, weight = FontWeight.Medium)
        val svc = KeyMapService.instance
        if (svc == null) {
            T(
                "Precisa do serviço do controle ligado (Ajustes → Mapear botões do controle).",
                12, DIM_TEXT,
            )
        } else {
            val at = state.sleepAt
            if (at > now) {
                val hora = DateTimeFormatter.ofPattern("HH:mm")
                    .format(Instant.ofEpochMilli(at).atZone(ZoneId.systemDefault()))
                val mins = ((at - now) / 60_000L) + 1
                T("A Mi Box vai desligar às $hora (em $mins min)", 13, accent)
            } else {
                T("Desligado", 13, DIM_TEXT)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf(30, 60, 90, 120).forEach { m ->
                    TvButton("$m min", accent) {
                        svc.scheduleSleep(System.currentTimeMillis() + m * 60_000L)
                        now = System.currentTimeMillis()
                        state.refreshSleepAt()
                    }
                }
                if (at > now) {
                    TvButton("Cancelar", accent) {
                        svc.cancelSleep()
                        state.refreshSleepAt()
                    }
                }
            }
        }
    }
}
