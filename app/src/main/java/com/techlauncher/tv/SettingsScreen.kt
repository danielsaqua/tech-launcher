package com.techlauncher.tv

import android.provider.Settings
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

enum class SettingsTab(val icon: String, val label: String) {
    GENERAL("⚙️", "Geral"),
    FAVORITES("⭐", "Favoritos"),
    FOLDERS("📁", "Pastas"),
    WALLPAPER("🖼️", "Papel de parede"),
    REMOTE("🎮", "Controle remoto"),
    KEYBOARD("⌨️", "Teclado"),
    PHONE("📱", "Celular"),
    UPDATE("⬆️", "Atualização"),
    BACKUP("🛡️", "Backup e permissões"),
    SYSTEM("🔧", "Sistema"),
}

private val SOFT_TEXT = Color.White.copy(alpha = 0.7f)
private val CODE_TEXT = Color(0xFFFFD38A)

/** Ajustes com abas: lista à esquerda, conteúdo da aba à direita. */
@Composable
fun SettingsPanel(state: UiState) {
    val accent = state.accent
    val tabRequesters = remember { SettingsTab.values().associateWith { FocusRequester() } }

    // Ao abrir, o foco vai para a aba selecionada (o conteúdo só puxa o foco depois)
    var opened by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(120)
        runCatching { tabRequesters.getValue(state.settingsTab).requestFocus() }
        delay(300)
        opened = true
    }

    Row(
        Modifier
            .fillMaxSize()
            .background(Color(0xB3140A04))
            .padding(horizontal = 40.dp, vertical = 28.dp),
        horizontalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        // ------------------------------------------------ abas (compactas, com ícone; rolam se precisar)
        val ctx = LocalContext.current
        var setupOk by remember { mutableStateOf(true) }
        LaunchedEffect(Unit) {
            while (true) {
                setupOk = AutoSetup.allOk(ctx)
                delay(5000)
            }
        }
        Column(Modifier.width(220.dp).fillMaxHeight()) {
            T("Ajustes", 24, weight = FontWeight.SemiBold)
            Box(Modifier.size(1.dp, 10.dp))
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                SettingsTab.values().forEach { tab ->
                    TabItem(
                        icon = tab.icon,
                        label = tab.label,
                        selected = state.settingsTab == tab,
                        accent = accent,
                        badge = (tab == SettingsTab.UPDATE && state.update != null) ||
                            (tab == SettingsTab.BACKUP && !setupOk),
                        modifier = Modifier.focusRequester(tabRequesters.getValue(tab)),
                    ) { state.settingsTab = tab }
                }
            }
            T("Voltar: tela inicial", 11, SOFT_TEXT, modifier = Modifier.padding(start = 6.dp, top = 6.dp))
        }

        // ------------------------------------------------ conteúdo
        val shape = RoundedCornerShape(22.dp)
        Box(
            Modifier
                .weight(1f)
                .fillMaxHeight()
                .clip(shape)
                .background(Color(0xEB24140A))
                .border(1.dp, accent.copy(alpha = 0.28f), shape)
        ) {
            // key: cada aba é desenhada do zero (e o foco entra nela ao trocar)
            key(state.settingsTab) {
                Column(
                    Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(24.dp)
                ) {
                    CompositionLocalProvider(LocalEmbeddedPanel provides true, LocalEmbeddedAutoFocus provides opened) {
                        when (state.settingsTab) {
                            SettingsTab.GENERAL -> GeneralTab(state)
                            SettingsTab.FAVORITES -> FavoritesTab(state)
                            SettingsTab.FOLDERS -> FoldersTab(state)
                            SettingsTab.WALLPAPER -> WallpaperPanel(state)
                            SettingsTab.REMOTE -> RemotePanel(state)
                            SettingsTab.KEYBOARD -> KeyboardTab(state)
                            SettingsTab.PHONE -> PhoneTab(state)
                            SettingsTab.BACKUP -> SetupPanel(state)
                            SettingsTab.UPDATE -> UpdateTab(state)
                            SettingsTab.SYSTEM -> SystemTab(state)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TabItem(
    icon: String,
    label: String,
    selected: Boolean,
    accent: Color,
    badge: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (focused) 1.03f else 1f, tween(160), label = "tab")
    val shape = RoundedCornerShape(11.dp)
    Row(
        modifier
            .fillMaxWidth()
            .onFocusChanged { focused = it.isFocused }
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(shape)
            .background(
                when {
                    focused -> accent
                    selected -> accent.copy(alpha = 0.22f)
                    else -> Color.Transparent
                }
            )
            .border(1.dp, if (selected && !focused) accent.copy(alpha = 0.6f) else Color.Transparent, shape)
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        T(icon, 15, maxLines = 1)
        T(
            label, 14, if (focused) INK else Color.White,
            if (selected) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1, modifier = Modifier.weight(1f),
        )
        if (badge) {
            Box(Modifier.size(8.dp).clip(androidx.compose.foundation.shape.CircleShape).background(Color(0xFFFF8A65)))
        }
    }
}

// ------------------------------------------------------------------ abas simples

@Composable
private fun GeneralTab(state: UiState) {
    val accent = state.accent
    var cityText by remember { mutableStateOf(state.city) }
    PanelScaffold("Geral", "Cor, clima e modo relógio", accent, {}) { first ->
        T("Cor de destaque", 15, weight = FontWeight.Medium)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            TvButton("Automática", accent, Modifier.focusRequester(first), selected = state.accentIndex == ACCENT_AUTO) {
                state.updateAccent(ACCENT_AUTO)
            }
            ACCENTS.forEachIndexed { i, c ->
                ColorDot(c, selected = i == state.accentIndex) { state.updateAccent(i) }
            }
        }
        T("\"Automática\" pega a cor do papel de parede (âmbar na praia, azul à noite…).", 12, SOFT_TEXT)

        Line()
        T("Cidade do clima", 15, weight = FontWeight.Medium)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                value = cityText,
                onValueChange = { cityText = it },
                singleLine = true,
                modifier = Modifier.weight(1f),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedBorderColor = accent,
                    unfocusedBorderColor = Color.White.copy(alpha = 0.2f),
                    cursorColor = accent,
                ),
            )
            TvButton("Salvar", accent) { state.updateCity(cityText.trim().ifEmpty { "São Paulo" }) }
        }

        Line()
        T("Modo relógio", 15, weight = FontWeight.Medium)
        T("Depois de um tempo sem usar o controle, mostra só o relógio e o clima.", 12, SOFT_TEXT)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            listOf(0 to "Desligado", 2 to "2 min", 5 to "5 min", 10 to "10 min", 30 to "30 min").forEach { (m, label) ->
                TvButton(label, accent, selected = state.saverMinutes == m) { state.updateSaverMinutes(m) }
            }
        }
    }
}

@Composable
private fun FavoritesTab(state: UiState) {
    val accent = state.accent
    // apps e pastas na ordem da tela inicial: (chave, nome)
    val favApps = state.favorites.mapNotNull { p ->
        if (p.startsWith("folder:")) state.folders.firstOrNull { "folder:" + it.id == p }?.let { p to "📁 " + it.name }
        else state.apps.firstOrNull { it.pkg == p }?.let { p to it.label }
    }
    PanelScaffold("Favoritos", "Os apps grandes da tela inicial", accent, {}) { first ->
        T(
            "Dica: na tela inicial, segure OK por 2 segundos num favorito para mover, trocar ou remover.",
            12, SOFT_TEXT,
        )
        TvButton("Adicionar ou tirar favoritos", accent, Modifier.focusRequester(first)) {
            state.allAppsPickFavorites = true
            state.screen = Screen.ALL_APPS
        }

        Line()
        T("Ordem atual (${favApps.size} de $MAX_FAVORITES)", 15, weight = FontWeight.Medium)
        if (favApps.isEmpty()) T("Nenhum favorito.", 13, SOFT_TEXT)
        favApps.forEachIndexed { i, (key, label) ->
            if (i == 0) T("Linha principal (blocos grandes, até $FAV_MAIN_ROW)", 12, accent, FontWeight.SemiBold)
            if (i == FAV_MAIN_ROW) T("Segunda linha (blocos menores, até $FAV_SECOND_ROW)", 12, accent, FontWeight.SemiBold)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                T("${i + 1}.", 14, accent, FontWeight.SemiBold)
                T(label, 14, modifier = Modifier.weight(1f), maxLines = 1)
                if (i > 0) TvButton("▲", accent) { state.moveFavorite(key, -1) }
                if (i < favApps.lastIndex) TvButton("▼", accent) { state.moveFavorite(key, 1) }
                TvButton("Trocar", accent) { state.startReplacing(key) }
            }
        }
    }
}

@Composable
private fun UpdateTab(state: UiState) {
    PanelScaffold("Atualização", "Novas versões do Saquá Launcher", state.accent, {}) { first ->
        UpdateSection(state, state.accent, Modifier.focusRequester(first))
    }
}

@Composable
private fun SystemTab(state: UiState) {
    val ctx = LocalContext.current
    val accent = state.accent
    PanelScaffold("Sistema", "Tela inicial padrão e configurações do Android", accent, {}) { first ->
        TvButton("Configurações do Android", accent, Modifier.focusRequester(first)) {
            Optimizer.openSettings(ctx, Settings.ACTION_SETTINGS)
        }

        Line()
        T("Usar como tela inicial padrão", 15, weight = FontWeight.Medium)
        T(
            "Para o botão Home abrir este launcher, o launcher do Google TV fica desativado. No app de ADB:",
            12, SOFT_TEXT,
        )
        T(
            "pm disable-user --user 0 com.google.android.apps.tv.launcherx\n" +
                "pm disable-user --user 0 com.google.android.tungsten.setupwraith",
            11, CODE_TEXT, mono = true,
        )
        T("Para voltar ao Google TV original:", 12, SOFT_TEXT)
        T(
            "pm enable com.google.android.apps.tv.launcherx\n" +
                "pm enable com.google.android.tungsten.setupwraith",
            11, CODE_TEXT, mono = true,
        )

        Line()
        T("Saquá Launcher " + Updater.installedName(ctx), 12, Color.White.copy(alpha = 0.5f))
    }
}

@Composable
private fun KeyboardTab(state: UiState) {
    val ctx = LocalContext.current
    val accent = state.accent
    var isDefault by remember { mutableStateOf(TvKeyboardService.isDefault(ctx)) }
    var message by remember { mutableStateOf<String?>(null) }
    var test by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
        while (true) {
            delay(2000)
            isDefault = TvKeyboardService.isDefault(ctx)
        }
    }
    PanelScaffold("Teclado", "Teclado feito para o controle remoto", accent, {}) { first ->
        T(
            if (isDefault) "O teclado do Saquá Launcher está em uso." else "Hoje a TV usa outro teclado.",
            14, if (isDefault) accent else SOFT_TEXT, FontWeight.SemiBold,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (!isDefault) {
                TvButton("Usar o teclado do Saquá Launcher", accent, Modifier.focusRequester(first)) {
                    val ok = TvKeyboardService.setDefault(ctx, true)
                    isDefault = TvKeyboardService.isDefault(ctx)
                    message = if (ok) "Pronto! Abra qualquer campo de texto para usar." else
                        "Não consegui ativar sozinho. Use os comandos abaixo."
                }
            } else {
                TvButton("Voltar ao teclado anterior", accent, Modifier.focusRequester(first)) {
                    TvKeyboardService.setDefault(ctx, false)
                    isDefault = TvKeyboardService.isDefault(ctx)
                    message = "Teclado anterior restaurado."
                }
            }
            TvButton("Limpar recentes", accent) {
                ctx.getSharedPreferences(Backup.PREFS_NAME, android.content.Context.MODE_PRIVATE).edit().remove("kb_recents").apply()
                message = "Recentes apagados."
            }
        }
        message?.let { T(it, 13, accent) }

        Line()
        T("Testar", 15, weight = FontWeight.Medium)
        OutlinedTextField(
            value = test,
            onValueChange = { test = it },
            singleLine = true,
            placeholder = { T("Clique aqui para abrir o teclado", 13, SOFT_TEXT) },
            modifier = Modifier.fillMaxWidth(),
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White,
                focusedBorderColor = accent,
                unfocusedBorderColor = Color.White.copy(alpha = 0.2f),
                cursorColor = accent,
            ),
        )

        Line()
        T("Como usar", 15, weight = FontWeight.Medium)
        T(
            "• Segure OK numa vogal para os acentos (á, ã, ç…).\n" +
                "• ◀ ▶ dão a volta na linha. O numérico fica à direita.\n" +
                "• ⏯ dá espaço; ⏪ ⏩ movem o cursor; os números do controle digitam direto.\n" +
                "• Segure OK no Apagar para apagar sem parar. Voltar fecha o teclado.\n" +
                "• Alguns apps (YouTube, Netflix) usam o teclado próprio deles na busca.",
            12, SOFT_TEXT,
        )

        Line()
        T("Se o botão acima não funcionar, no app de ADB:", 12, SOFT_TEXT)
        T(
            "ime enable com.techlauncher.tv/.TvKeyboardService\n" +
                "ime set com.techlauncher.tv/.TvKeyboardService",
            11, CODE_TEXT, mono = true,
        )
    }
}

@Composable
private fun PhoneTab(state: UiState) {
    val ctx = LocalContext.current
    val accent = state.accent
    var enabled by remember { mutableStateOf(PhoneRemote.isEnabled(ctx)) }
    var url by remember { mutableStateOf(PhoneRemote.url(ctx)) }
    var running by remember { mutableStateOf(PhoneRemote.running) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(2000)
            url = PhoneRemote.url(ctx)
            running = PhoneRemote.running
        }
    }
    PanelScaffold("Controle pelo celular", "Use o celular como controle e teclado da TV", accent, {}) { first ->
        TvButton(if (enabled) "Ligado" else "Desligado", accent, Modifier.focusRequester(first), selected = enabled) {
            enabled = !enabled
            PhoneRemote.setEnabled(ctx, enabled)
            running = PhoneRemote.running
        }
        if (enabled) {
            if (KeyMapService.instance == null) {
                T("Precisa do serviço do controle ligado (aba Backup e permissões).", 13, Color(0xFFFF8A65))
            } else if (url == null) {
                T("A TV está sem rede no momento.", 13, Color(0xFFFF8A65))
            } else {
                T("No celular, conectado ao mesmo Wi-Fi da TV, abra no navegador:", 13, SOFT_TEXT)
                Box(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Color(0x40000000))
                        .border(1.dp, accent.copy(alpha = 0.6f), RoundedCornerShape(14.dp)).padding(16.dp)
                ) {
                    T(url ?: "", 26, accent, FontWeight.SemiBold, maxLines = 1)
                }
                T(
                    if (running) "Pronto para conectar." else "Iniciando… (se não iniciar, desligue e ligue de novo)",
                    12, SOFT_TEXT,
                )
                T(
                    "Dica: no celular, use \"Adicionar à tela inicial\" no menu do navegador para abrir como um app.",
                    12, SOFT_TEXT,
                )
                TvButton("Gerar novo código", accent) {
                    PhoneRemote.newToken(ctx)
                    url = PhoneRemote.url(ctx)
                }
                T("O código no fim do endereço impede que outras pessoas da rede usem sem saber.", 11, SOFT_TEXT)
            }
        }

        Line()
        T("O que dá para fazer pelo celular", 15, weight = FontWeight.Medium)
        T(
            "• Setas e OK (com Voltar e Início logo abaixo).\n" +
                "• Volume + e − (segure para mudar rápido).\n" +
                "• Liga/Desliga: coloca a Mi Box para dormir ou acorda.\n" +
                "• ⌨️ Digitar na TV pelo teclado do celular.\n" +
                "• 📦 Instalar um APK que está no celular.\n" +
                "• 🖼 Mandar uma foto da galeria para virar o papel de parede.\n" +
                "• Abrir qualquer app da TV.",
            12, SOFT_TEXT,
        )
    }
}
