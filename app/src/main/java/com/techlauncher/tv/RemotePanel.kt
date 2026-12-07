package com.techlauncher.tv

import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

private val SOFT = Color.White.copy(alpha = 0.7f)
private val CODE = Color(0xFFFFD38A)

private sealed interface RemoteMode {
    data object List : RemoteMode
    data object Learning : RemoteMode
    data class Edit(val id: String) : RemoteMode
    data class Pick(val id: String, val long: Boolean) : RemoteMode
}

@Composable
fun RemotePanel(state: UiState) {
    val ctx = LocalContext.current
    val accent = state.accent
    val scope = rememberCoroutineScope()
    var enabled by remember { mutableStateOf(KeyMapService.instance != null || KeyMapService.isEnabled(ctx)) }
    var connected by remember { mutableStateOf<Boolean?>(null) }
    var maps by remember { mutableStateOf(KeyMapStore.all(ctx)) }
    var mode by remember { mutableStateOf<RemoteMode>(RemoteMode.List) }

    fun refresh() { maps = KeyMapStore.all(ctx) }
    fun goList() {
        KeyMapStore.learning = null
        mode = RemoteMode.List
    }

    // Confere sozinho a cada 2 s (e tenta ligar o serviço se puder)
    LaunchedEffect(Unit) {
        while (true) {
            withContext(Dispatchers.IO) { AutoSetup.ensureAccessibility(ctx) }
            enabled = KeyMapService.instance != null || KeyMapService.isEnabled(ctx)
            connected = KeyMapService.instance != null
            delay(2000)
        }
    }

    // Ao sair da tela, desliga o modo "aprender"
    DisposableEffect(Unit) { onDispose { KeyMapStore.learning = null } }

    // Voltar sobe um nível dentro desta tela
    BackHandler(enabled = mode != RemoteMode.List) {
        when (val m = mode) {
            RemoteMode.List -> { state.screen = Screen.SETTINGS }
            RemoteMode.Learning -> { goList() }
            is RemoteMode.Edit -> { goList() }
            is RemoteMode.Pick -> { mode = RemoteMode.Edit(m.id) }
        }
    }

    when (val m = mode) {
        RemoteMode.List -> PanelScaffold(
            "Controle remoto", "Mude o que cada botão do controle faz", accent,
            { state.screen = Screen.SETTINGS },
        ) { first ->
            if (connected == false && AutoSetup.looksBlocked(ctx)) {
                T("O Android bloqueou o serviço do controle depois da atualização.", 14, Color(0xFFFF8A65), FontWeight.SemiBold)
                T("Para liberar, rode no app de ADB:", 12, SOFT)
                T("appops set com.techlauncher.tv ACCESS_RESTRICTED_SETTINGS allow", 11, CODE, mono = true)
                T("Depois aperte o botão abaixo.", 12, SOFT)
                TvButton("Já liberei, ativar", accent, Modifier.focusRequester(first)) {
                    scope.launch {
                        withContext(Dispatchers.IO) { AutoSetup.forceRebind(ctx) }
                        delay(2000)
                        connected = KeyMapService.instance != null
                        enabled = connected == true || KeyMapService.isEnabled(ctx)
                    }
                }
            } else if (!enabled && Optimizer.canWriteSecure(ctx)) {
                T("Ligando o serviço do controle…", 14, accent, FontWeight.SemiBold)
                TvButton("Ativar agora", accent, Modifier.focusRequester(first)) {
                    scope.launch {
                        withContext(Dispatchers.IO) { AutoSetup.ensureAccessibility(ctx) }
                        delay(1500)
                        enabled = KeyMapService.instance != null || KeyMapService.isEnabled(ctx)
                    }
                }
            } else if (!enabled) {
                T(
                    "Para mapear os botões, ative o serviço de acessibilidade do Saquá Launcher. " +
                        "No app de ADB, rode um comando de cada vez:",
                    12, SOFT,
                )
                T(
                    "settings put secure enabled_accessibility_services com.techlauncher.tv/com.techlauncher.tv.KeyMapService",
                    11, CODE, mono = true,
                )
                T("settings put secure accessibility_enabled 1", 11, CODE, mono = true)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    TvButton("Já ativei, verificar", accent, Modifier.focusRequester(first)) {
                        enabled = KeyMapService.isEnabled(ctx)
                    }
                    TvButton("Abrir acessibilidade", accent) {
                        Optimizer.openSettings(ctx, Settings.ACTION_ACCESSIBILITY_SETTINGS)
                    }
                }
            } else {
                TvButton("+ Mapear novo botão", accent, Modifier.focusRequester(first)) {
                    mode = RemoteMode.Learning
                    KeyMapStore.learning = { id, name ->
                        if (KeyMapStore.all(ctx)[id] == null) {
                            KeyMapStore.save(ctx, KeyMapping(id, name, "none", ""))
                        }
                        refresh()
                        mode = RemoteMode.Edit(id)
                    }
                }
                if (maps.isEmpty()) {
                    T("Nenhum botão mapeado ainda.", 13, SOFT)
                }
                maps.values.sortedBy { it.name }.forEach { km ->
                    Line()
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            T(km.name, 15, weight = FontWeight.SemiBold, maxLines = 1)
                            T("Toque: " + KeyMapStore.actionLabel(ctx, km.short), 12, SOFT, maxLines = 1)
                            if (km.long.isNotEmpty()) {
                                T("Segurar: " + KeyMapStore.actionLabel(ctx, km.long), 12, SOFT, maxLines = 1)
                            }
                        }
                        TvButton("Editar", accent) { mode = RemoteMode.Edit(km.id) }
                    }
                }
                Line()
                T(
                    "Dica: os botões do Google Assistente e de ligar normalmente são presos pelo sistema " +
                        "e não podem ser mapeados. As setas, OK, Voltar, Home e volume ficam protegidos.",
                    11, SOFT,
                )
            }
        }

        RemoteMode.Learning -> PanelScaffold(
            "Mapear botão", "Aguardando o botão do controle…", accent,
            { goList() },
        ) { first ->
            T("Aperte agora o botão do controle que você quer mapear.", 18, accent, FontWeight.SemiBold)
            T(
                "Se nada acontecer, esse botão é preso pelo sistema da TV e não dá para mapear.",
                12, SOFT,
            )
            TvButton("Cancelar", accent, Modifier.focusRequester(first)) { goList() }
        }

        is RemoteMode.Edit -> {
            val km = maps[m.id]
            if (km == null) {
                LaunchedEffect(m.id) { mode = RemoteMode.List }
            } else {
                PanelScaffold(km.name, "Escolha o que este botão faz", accent, { goList() }) { first ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            T("Toque rápido", 15, weight = FontWeight.Medium)
                            T(KeyMapStore.actionLabel(ctx, km.short), 13, accent)
                        }
                        TvButton("Trocar", accent, Modifier.focusRequester(first)) {
                            mode = RemoteMode.Pick(km.id, long = false)
                        }
                    }
                    Line()
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Column(Modifier.weight(1f)) {
                            T("Segurar o botão", 15, weight = FontWeight.Medium)
                            T(KeyMapStore.actionLabel(ctx, km.long), 13, accent)
                        }
                        TvButton("Trocar", accent) { mode = RemoteMode.Pick(km.id, long = true) }
                        if (km.long.isNotEmpty()) {
                            TvButton("Tirar", accent) {
                                KeyMapStore.save(ctx, km.copy(long = ""))
                                refresh()
                            }
                        }
                    }
                    Line()
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        TvButton("Concluir", accent) { goList() }
                        TvButton("Remover mapeamento", accent) {
                            KeyMapStore.remove(ctx, km.id)
                            refresh()
                            goList()
                        }
                    }
                    T("Ao remover, o botão volta a fazer o que fazia antes.", 11, SOFT)
                }
            }
        }

        is RemoteMode.Pick -> PanelScaffold(
            if (m.long) "Ao segurar o botão" else "Ao tocar o botão",
            "Escolha a ação", accent,
            { mode = RemoteMode.Edit(m.id) },
        ) { first ->
            val choose: (String) -> Unit = { action ->
                val km = maps[m.id]
                if (km != null) {
                    KeyMapStore.save(ctx, if (m.long) km.copy(long = action) else km.copy(short = action))
                    refresh()
                }
                mode = RemoteMode.Edit(m.id)
            }
            T("Ações", 14, weight = FontWeight.Medium)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TvButton("Tela inicial", accent, Modifier.focusRequester(first)) { choose("home") }
                TvButton("Limpar RAM", accent) { choose("ram") }
                TvButton("Filtro de tela", accent) { choose("filter") }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TvButton("Configurações", accent) { choose("settings") }
                TvButton("Painel rápido", accent) { choose("quick") }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TvButton("Desligar (dormir)", accent) { choose("sleep") }
                TvButton("Não fazer nada", accent) { choose("none") }
            }
            Line()
            T("Abrir um app", 14, weight = FontWeight.Medium)
            state.apps.chunked(3).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    row.forEach { app ->
                        TvButton(app.label, accent, Modifier.weight(1f)) { choose("app:" + app.pkg) }
                    }
                    repeat(3 - row.size) {
                        Column(Modifier.weight(1f)) {}
                    }
                }
            }
        }
    }
}
