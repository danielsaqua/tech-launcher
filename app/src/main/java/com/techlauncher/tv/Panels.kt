package com.techlauncher.tv

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val MUTED = Color.White.copy(alpha = 0.7f)

@Composable
fun PanelScaffold(
    title: String,
    subtitle: String,
    accent: Color,
    onBack: () -> Unit,
    content: @Composable ColumnScope.(FocusRequester) -> Unit,
) {
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        delay(120)
        runCatching { first.requestFocus() }
    }
    Box(Modifier.fillMaxSize().background(Color(0x9904060C)), contentAlignment = Alignment.Center) {
        val shape = RoundedCornerShape(22.dp)
        Column(
            Modifier
                .width(620.dp)
                .heightIn(max = 490.dp)
                .clip(shape)
                .background(Color(0xF20A1628))
                .border(1.dp, accent.copy(alpha = 0.28f), shape)
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    T(title, 24, weight = FontWeight.SemiBold)
                    T(subtitle, 12, MUTED)
                }
                TvButton("Voltar", accent, onClick = onBack)
            }
            content(first)
        }
    }
}

// ------------------------------------------------------------------ OTIMIZAR

@Composable
fun OptimizePanel(state: UiState) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val accent = state.accent
    var mem by remember { mutableStateOf(Optimizer.memInfo(ctx)) }
    var message by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var anim by remember { mutableFloatStateOf(Optimizer.animScale(ctx)) }
    val canWrite = remember { Optimizer.canWriteSecure(ctx) }

    PanelScaffold("Otimizar", "Deixe a Mi Box mais leve e rápida", accent, { state.screen = Screen.HOME }) { first ->
        val (avail, total) = mem
        val used = total - avail
        val pct = if (total > 0) (used * 100 / total).toInt() else 0

        T("Memória RAM", 15, weight = FontWeight.Medium)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            T("${Optimizer.formatGb(used)} de ${Optimizer.formatGb(total)} em uso", 12, MUTED)
            T("$pct%", 12, accent, FontWeight.SemiBold)
        }
        Box(Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(5.dp)).background(Color.White.copy(alpha = 0.1f))) {
            Box(
                Modifier.fillMaxHeight().fillMaxWidth(pct / 100f)
                    .background(if (pct > 85) Color(0xFFFF8A65) else accent)
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            TvButton(if (busy) "Limpando…" else "Limpar memória RAM", accent, Modifier.focusRequester(first)) {
                if (!busy) {
                    busy = true
                    scope.launch {
                        val freed = withContext(Dispatchers.IO) { Optimizer.cleanRam(ctx) }
                        mem = Optimizer.memInfo(ctx)
                        message = if (freed > 0) "Pronto! $freed MB liberados." else "Pronto! A memória já estava otimizada."
                        busy = false
                    }
                }
            }
            TvButton("Limpar cache do launcher", accent) {
                val mb = Optimizer.clearOwnCache(ctx)
                message = "Cache do launcher limpo ($mb MB)."
            }
        }
        message?.let { T(it, 13, accent) }

        Line()
        T("Velocidade das animações do sistema", 15, weight = FontWeight.Medium)
        T("Desligar ou acelerar as animações deixa a navegação mais ágil em todo o sistema.", 12, MUTED)
        if (canWrite) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf("Desligadas" to 0f, "Rápidas (0,5x)" to 0.5f, "Normais" to 1f).forEach { (label, v) ->
                    TvButton(label, accent, selected = anim == v) {
                        Optimizer.setAnimScale(ctx, v)
                        anim = Optimizer.animScale(ctx)
                    }
                }
            }
        } else {
            T(
                "Para liberar este ajuste, rode uma vez no computador (com ADB):\n" +
                    "adb shell pm grant com.techlauncher.tv android.permission.WRITE_SECURE_SETTINGS",
                11, Color(0xFFFFD38A), mono = true,
            )
        }


        Line()
        T("Atalhos do sistema", 15, weight = FontWeight.Medium)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            TvButton("Armazenamento", accent) { Optimizer.openSettings(ctx, Settings.ACTION_INTERNAL_STORAGE_SETTINGS) }
            TvButton("Apps instalados", accent) { Optimizer.openSettings(ctx, Settings.ACTION_APPLICATION_SETTINGS) }
            TvButton("Opções do desenvolvedor", accent) { Optimizer.openSettings(ctx, Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS) }
        }
    }
}

// ---------------------------------------------------------------------- TELA

@Composable
fun DisplayPanel(state: UiState) {
    val ctx = LocalContext.current
    val accent = state.accent
    var canOverlay by remember { mutableStateOf(Settings.canDrawOverlays(ctx)) }

    PanelScaffold("Tela", "Filtros de imagem e ajustes de vídeo", accent, { state.screen = Screen.HOME }) { first ->
        T(
            "O brilho e o contraste do painel ficam no menu Imagem da sua TV (controle da TV). " +
                "Aqui você tem filtros que valem para todo o sistema e atalhos para os ajustes de vídeo da Mi Box.",
            12, MUTED,
        )
        if (!canOverlay) {
            T(
                "Para usar os filtros, libere a permissão de sobreposição. No computador (com ADB), rode:\n" +
                    "adb shell appops set com.techlauncher.tv SYSTEM_ALERT_WINDOW allow",
                11, Color(0xFFFFD38A), mono = true,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TvButton("Já liberei, verificar", accent, Modifier.focusRequester(first)) {
                    canOverlay = Settings.canDrawOverlays(ctx)
                }
                TvButton("Abrir tela de permissão", accent) {
                    try {
                        ctx.startActivity(
                            Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + ctx.packageName))
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    } catch (e: Exception) {
                        // Google TV costuma não ter essa tela: use o comando ADB
                    }
                }
            }
        } else {
            Stepper("Escurecer a tela", state.dim, 70, 10, accent, Modifier.focusRequester(first)) {
                state.updateDim(it)
                FilterService.apply(ctx)
            }
            Stepper("Filtro de luz azul (tom mais quente)", state.warm, 60, 10, accent) {
                state.updateWarm(it)
                FilterService.apply(ctx)
            }
            TvButton("Desligar filtros", accent) {
                state.updateDim(0)
                state.updateWarm(0)
                FilterService.apply(ctx)
            }
        }

        Line()
        T("Ajustes de vídeo da Mi Box", 15, weight = FontWeight.Medium)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            TvButton("Resolução, HDR e cor", accent) { Optimizer.openSettings(ctx, Settings.ACTION_DISPLAY_SETTINGS) }
            TvButton("Protetor de tela", accent) { Optimizer.openSettings(ctx, Settings.ACTION_DREAM_SETTINGS) }
            TvButton("Todas as configurações", accent) { Optimizer.openSettings(ctx, Settings.ACTION_SETTINGS) }
        }
    }
}

// -------------------------------------------------------------- CONFIGURAÇÕES

@Composable
fun SettingsPanel(state: UiState) {
    val ctx = LocalContext.current
    val accent = state.accent
    var cityText by remember { mutableStateOf(state.city) }

    PanelScaffold("Ajustes", "Personalize o launcher", accent, { state.screen = Screen.HOME }) { first ->
        UpdateSection(state, accent, Modifier.focusRequester(first))

        Line()
        T("Configuração e backup", 15, weight = FontWeight.Medium)
        T("Libera todos os recursos com um comando e guarda seus ajustes.", 12, MUTED)
        TvButton("Abrir configuração e backup", accent) { state.screen = Screen.SETUP }

        Line()
        T("Favoritos", 15, weight = FontWeight.Medium)
        T("Dica: na tela inicial, segure OK por 2 s num favorito para mover, trocar ou remover.", 12, MUTED)
        TvButton("Editar favoritos", accent) { state.screen = Screen.ALL_APPS }

        Line()
        T("Papel de parede", 15, weight = FontWeight.Medium)
        TvButton("Escolher papel de parede", accent) { state.screen = Screen.WALLPAPER }

        Line()
        T("Modo relógio", 15, weight = FontWeight.Medium)
        T("Depois de um tempo sem usar o controle, mostra só o relógio e o clima.", 12, MUTED)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            listOf(0 to "Desligado", 2 to "2 min", 5 to "5 min", 10 to "10 min", 30 to "30 min").forEach { (m, label) ->
                TvButton(label, accent, selected = state.saverMinutes == m) { state.updateSaverMinutes(m) }
            }
        }

        Line()
        T("Controle remoto", 15, weight = FontWeight.Medium)
        T("Mude o que os botões Netflix, YouTube e outros fazem.", 12, MUTED)
        TvButton("Mapear botões do controle", accent) { state.screen = Screen.REMOTE }

        Line()
        T("Cor de destaque", 15, weight = FontWeight.Medium)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ACCENTS.forEachIndexed { i, c ->
                ColorDot(c, selected = i == state.accentIndex) { state.updateAccent(i) }
            }
        }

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
        T("Usar como tela inicial padrão", 15, weight = FontWeight.Medium)
        T(
            "No Google TV, o botão Home só abre este launcher depois de desativar o launcher original. No computador (com ADB), rode:",
            12, MUTED,
        )
        T(
            "adb shell pm disable-user --user 0 com.google.android.apps.tv.launcherx\n" +
                "adb shell pm disable-user --user 0 com.google.android.tungsten.setupwraith",
            11, Color(0xFFFFD38A), mono = true,
        )
        T("Para voltar ao original, rode os mesmos comandos trocando \"disable-user --user 0\" por \"enable\".", 12, MUTED)
        TvButton("Configurações do Android", accent) { Optimizer.openSettings(ctx, Settings.ACTION_SETTINGS) }
        T("Tech Launcher", 10, Color.White.copy(alpha = 0.45f))
    }
}
