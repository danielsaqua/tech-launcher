package com.techlauncher.tv

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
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
import androidx.compose.ui.zIndex
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun HomeScreen(state: UiState, weather: Weather?) {
    val ctx = LocalContext.current
    val accent = state.accent
    // favoritos podem ser apps ou pastas ("folder:<id>")
    val allFav: List<Any> = state.favorites.mapNotNull { p ->
        if (p.startsWith("folder:")) state.folders.firstOrNull { "folder:" + it.id == p }
        else state.apps.firstOrNull { it.pkg == p }
    }
    val favApps = allFav.take(FAV_MAIN_ROW)
    val favApps2 = allFav.drop(FAV_MAIN_ROW).take(FAV_SECOND_ROW)
    val counts = remember(state.apps) { Prefs(ctx).launchCounts() }
    val trayApps = remember(state.apps, state.favorites, counts) {
        state.apps
            .filter { it.pkg !in state.favorites }
            .sortedWith(compareByDescending<AppEntry> { counts[it.pkg] ?: 0 }.thenBy { it.label.lowercase() })
            .take(6)
    }
    val firstFocus = remember { FocusRequester() }
    val trayFocus = remember { FocusRequester() }
    LaunchedEffect(favApps.isNotEmpty()) {
        if (favApps.isNotEmpty()) {
            delay(150)
            runCatching { firstFocus.requestFocus() }
        }
    }

    Box(Modifier.fillMaxSize()) {
        // ------------------------------------------------ conteúdo
        Column(Modifier.fillMaxSize().padding(start = 88.dp, end = 48.dp, top = 28.dp, bottom = 24.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                GlassWeatherCard(weather, accent) { state.screen = Screen.WEATHER }
                Box(contentAlignment = Alignment.BottomCenter) {
                    AnalogClock(160.dp, accent)
                    if (state.sleepAt > System.currentTimeMillis()) {
                        val hora = DateTimeFormatter.ofPattern("HH:mm")
                            .format(Instant.ofEpochMilli(state.sleepAt).atZone(ZoneId.systemDefault()))
                        Box(
                            Modifier.offset(y = 12.dp).clip(RoundedCornerShape(10.dp))
                                .background(Color(0xD928160A)).padding(horizontal = 10.dp, vertical = 4.dp)
                        ) { T("☾ desliga às $hora", 11, Color(0xFFFFD9A3), FontWeight.Medium) }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            if (favApps.isEmpty()) {
                T(
                    if (state.apps.isEmpty()) "Carregando apps…" else "Nenhum favorito ainda. Abra Ajustes → Favoritos.",
                    13, Color.White.copy(alpha = 0.8f),
                )
            }
            Row(
                Modifier.fillMaxWidth().height(120.dp).zIndex(1f).padding(horizontal = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                favApps.forEachIndexed { i, item ->
                    key(favKey(item)) {
                        FavoriteItem(state, item, if (i == 0) Modifier.focusRequester(firstFocus) else Modifier, small = false)
                    }
                }
            }

            // segunda linha de favoritos (menores, até 8)
            if (favApps2.isNotEmpty()) {
                LazyRow(
                    Modifier.fillMaxWidth().height(92.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
                ) {
                    itemsIndexed(favApps2, key = { _, a -> favKey(a) }) { _, item ->
                        FavoriteItem(state, item, Modifier, small = true)
                    }
                }
            }

            Spacer(Modifier.weight(1f))

            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom,
            ) {
                GlassTray {
                    trayApps.forEachIndexed { i, app ->
                        TrayItem(
                            app.label, app.tint, accent, { AppRepository.launch(ctx, app.pkg) },
                            if (i == 0) Modifier.focusRequester(trayFocus) else Modifier,
                        ) {
                            Image(bitmap = app.icon, contentDescription = null, modifier = Modifier.size(26.dp))
                        }
                    }
                    Spacer(Modifier.size(4.dp))
                    TrayItem(
                        "Todos os apps", Color(0xFFFFECD2), accent, { state.screen = Screen.ALL_APPS },
                        if (trayApps.isEmpty()) Modifier.focusRequester(trayFocus) else Modifier,
                    ) {
                        AllAppsGlyph(Color.White)
                    }
                }
                DateBlock()
            }
        }

        // ------------------------------------------------ barra lateral (por cima, para o balão do nome)
        HomeSideBar(state, if (favApps.isNotEmpty()) firstFocus else trayFocus, trayFocus)
    }
}

/** Barra lateral da tela inicial (internet e avisos se atualizam aqui dentro, sem redesenhar o resto). */
@Composable
private fun HomeSideBar(state: UiState, toFav: FocusRequester, toTray: FocusRequester) {
    val ctx = LocalContext.current
    val accent = state.accent
    val net = rememberNetInfo()
    var setupOk by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        while (true) {
            setupOk = AutoSetup.allOk(ctx)
            delay(10_000)
        }
    }
    // ▶ na barra lateral: ícones de cima vão para os favoritos, o de baixo para a bandeja
    GlassSideBar {
        SideItem("Início", accent, active = true, rightTarget = toFav, onClick = {}) { HomeGlyph(it) }
        SideItem("Todos os apps", accent, rightTarget = toFav, onClick = { state.screen = Screen.ALL_APPS }) { AllAppsGlyph(it) }
        SideItem("Favoritos", accent, rightTarget = toFav, onClick = {
            state.settingsTab = SettingsTab.FAVORITES
            state.screen = Screen.SETTINGS
        }) { StarGlyph(it) }
        SideItem("Otimizar", accent, rightTarget = toFav, onClick = { state.screen = Screen.OPTIMIZE }) { BoltGlyph(it) }
        SideItem("Tela", accent, rightTarget = toFav, onClick = { state.screen = Screen.DISPLAY }) { SunGlyph(it) }
        val netLabel = when {
            net.type == "Sem conexão" -> "Sem conexão"
            !net.online -> "Sem internet"
            else -> "Internet · ↓ " + NetStatus.formatRate(net.rxRate)
        }
        SideItem(netLabel, accent, badge = !net.online, rightTarget = toFav, onClick = { state.screen = Screen.QUICK }) {
            WifiGlyph(if (net.online) it else Color(0xFFFF8A65), net.bars)
        }
        Spacer(Modifier.weight(1f))
        val updateReady = state.update != null
        SideItem(
            when {
                updateReady -> "Ajustes · atualização disponível"
                !setupOk -> "Ajustes · falta configurar"
                else -> "Ajustes"
            },
            accent,
            badge = updateReady || !setupOk,
            rightTarget = toTray,
            onClick = {
                when {
                    updateReady -> state.settingsTab = SettingsTab.UPDATE
                    !setupOk -> state.settingsTab = SettingsTab.BACKUP
                }
                state.screen = Screen.SETTINGS
            },
        ) { GearGlyph(it) }
    }
}

private fun favKey(item: Any): String = when (item) {
    is Folder -> "folder:" + item.id
    is AppEntry -> item.pkg
    else -> item.toString()
}

/** Um favorito da tela inicial: app ou pasta. */
@Composable
private fun FavoriteItem(state: UiState, item: Any, modifier: Modifier, small: Boolean) {
    val ctx = LocalContext.current
    val accent = state.accent
    when (item) {
        is AppEntry -> GlassFavoriteTile(
            item, accent, modifier,
            onLongPress = { state.startReplacing(item.pkg) },
            small = small,
        ) { AppRepository.launch(ctx, item.pkg) }
        is Folder -> FolderTile(
            item, state.apps, accent, modifier,
            small = small,
            onLongPress = { state.startReplacing("folder:" + item.id) },
        ) {
            state.openFolder = item.id
            state.screen = Screen.FOLDER
        }
    }
}
