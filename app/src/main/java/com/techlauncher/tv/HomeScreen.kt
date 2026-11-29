package com.techlauncher.tv

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Text
import kotlinx.coroutines.delay
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private val PT_BR: Locale = Locale("pt", "BR")

@Composable
fun HomeScreen(state: UiState, weather: Weather?) {
    val ctx = LocalContext.current
    val accent = state.accent
    val favApps = state.favorites.mapNotNull { p -> state.apps.firstOrNull { it.pkg == p } }
    val dockApps = state.apps.filter { it.pkg !in state.favorites }.take(8)
    val firstFocus = remember { FocusRequester() }

    LaunchedEffect(favApps.isNotEmpty()) {
        if (favApps.isNotEmpty()) {
            delay(150)
            runCatching { firstFocus.requestFocus() }
        }
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 48.dp, vertical = 30.dp)) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
        ) {
            ClockBlock()
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                val net = rememberNetInfo()
                var setupOk by remember { mutableStateOf(true) }
                LaunchedEffect(Unit) {
                    while (true) {
                        setupOk = AutoSetup.allOk(ctx)
                        delay(10_000)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (!setupOk) {
                        PillButton("Configurar", accent, { state.settingsTab = SettingsTab.BACKUP; state.screen = Screen.SETTINGS }) { T("!", 13, it, FontWeight.Bold) }
                    }
                    state.update?.let { up ->
                        PillButton("Atualizar", accent, { state.settingsTab = SettingsTab.UPDATE; state.screen = Screen.SETTINGS }) {
                            T("↑", 13, it, FontWeight.Bold)
                        }
                    }
                    if (state.sleepAt > System.currentTimeMillis()) {
                        PillButton("Timer", accent, { state.screen = Screen.QUICK }) { T("☾", 13, it) }
                    }
                    val netLabel = when {
                        net.type == "Sem conexão" -> "Sem conexão"
                        !net.online -> "Sem internet"
                        else -> "↓ " + NetStatus.formatRate(net.rxRate)
                    }
                    PillButton(netLabel, accent, { state.screen = Screen.QUICK }) { fg ->
                        NetGlyph(if (net.online) fg else Color(0xFFFF8A65), net.bars, net.type == "Cabo")
                    }
                    PillButton("Otimizar", accent, { state.screen = Screen.OPTIMIZE }) { BoltGlyph(it) }
                    PillButton("Tela", accent, { state.screen = Screen.DISPLAY }) { SunGlyph(it) }
                    PillButton("Ajustes", accent, { state.screen = Screen.SETTINGS }) { GearGlyph(it) }
                }
                WeatherCard(weather, accent)
            }
        }

        Spacer(Modifier.weight(1f))

        if (favApps.isEmpty()) {
            T(
                if (state.apps.isEmpty()) "Carregando apps…" else "Nenhum favorito ainda. Abra Todos os apps → Editar favoritos.",
                12, Color.White.copy(alpha = 0.7f),
            )
        }
        LazyRow(
            Modifier.fillMaxWidth().height(122.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Bottom,
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
        ) {
            itemsIndexed(favApps, key = { _, a -> a.pkg }) { i, app ->
                FavoriteTile(
                    app, accent,
                    if (i == 0) Modifier.focusRequester(firstFocus) else Modifier,
                    onLongPress = { state.startReplacing(app.pkg) },
                ) { AppRepository.launch(ctx, app.pkg) }
            }
        }

        Spacer(Modifier.height(10.dp))

        val dockShape = RoundedCornerShape(18.dp)
        Row(
            Modifier
                .clip(dockShape)
                .background(Color(0x99081222))
                .border(1.dp, accent.copy(alpha = 0.18f), dockShape)
                .padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            dockApps.forEach { app ->
                DockItem(app.label, accent, { AppRepository.launch(ctx, app.pkg) }) {
                    Image(bitmap = app.icon, contentDescription = null, modifier = Modifier.size(28.dp))
                }
            }
            DockItem("Todos", accent, { state.screen = Screen.ALL_APPS }) { GridGlyph(Color.White) }
        }
    }
}

@Composable
fun ClockBlock() {
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = LocalDateTime.now()
            delay(1000L - System.currentTimeMillis() % 1000L)
        }
    }
    val greeting = when (now.hour) {
        in 5..11 -> "Bom dia"
        in 12..17 -> "Boa tarde"
        else -> "Boa noite"
    }
    val date = now.format(DateTimeFormatter.ofPattern("EEEE, d 'de' MMMM", PT_BR))
        .replaceFirstChar { it.titlecase(PT_BR) }
    Column {
        T(greeting, 14, Color.White.copy(alpha = 0.72f), FontWeight.Medium)
        Text(
            now.format(DateTimeFormatter.ofPattern("HH:mm")),
            color = Color.White,
            fontSize = 88.sp,
            lineHeight = 90.sp,
            fontWeight = FontWeight.ExtraLight,
            letterSpacing = (-3).sp,
        )
        T(date, 15, Color.White.copy(alpha = 0.8f))
    }
}

@Composable
fun WeatherCard(w: Weather?, accent: Color) {
    val shape = RoundedCornerShape(16.dp)
    Column(
        Modifier
            .width(280.dp)
            .clip(shape)
            .background(Color(0x800A1628))
            .border(1.dp, accent.copy(alpha = 0.22f), shape)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (w == null) {
            T("Carregando clima…", 12, Color.White.copy(alpha = 0.7f))
            return@Column
        }
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                T(w.city, 10, Color.White.copy(alpha = 0.7f), maxLines = 1)
                Text("${w.temp}°", color = Color.White, fontSize = 42.sp, lineHeight = 44.sp, fontWeight = FontWeight.Light)
                T(WeatherApi.describe(w.code), 11, Color.White.copy(alpha = 0.85f))
            }
            WeatherGlyph(w.code, Modifier.size(60.dp))
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(accent.copy(alpha = 0.2f)))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            w.hourly.take(6).forEachIndexed { i, (hour, temp) ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    T(if (i == 0) "Agora" else hour, 9, Color.White.copy(alpha = 0.65f))
                    T("$temp°", 14, weight = FontWeight.Medium)
                }
            }
        }
    }
}
