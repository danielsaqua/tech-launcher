package com.techlauncher.tv

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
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

/** Configuração inicial (permissões) e backup. */
@Composable
fun SetupPanel(state: UiState) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val accent = state.accent
    var checks by remember { mutableStateOf(AutoSetup.checks(ctx)) }
    var lastBackup by remember { mutableLongStateOf(Backup.lastBackup()) }
    var message by remember { mutableStateOf<String?>(null) }

    fun refresh() {
        scope.launch {
            withContext(Dispatchers.IO) { AutoSetup.ensureAccessibility(ctx) }
            checks = AutoSetup.checks(ctx)
            lastBackup = Backup.lastBackup()
        }
    }

    // Confere sozinho a cada 3 s (para ver o resultado logo depois de rodar o comando)
    LaunchedEffect(Unit) {
        while (true) {
            delay(3000)
            refresh()
        }
    }

    PanelScaffold("Configuração e backup", "Libere tudo com um comando só", accent, { state.screen = Screen.SETTINGS }) { first ->
        T("Situação", 15, weight = FontWeight.Medium)
        checks.forEach { c ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    Modifier.size(12.dp).clip(CircleShape)
                        .background(if (c.ok) Color(0xFF5CF2B4) else Color(0xFFFF8A65))
                )
                T(c.label + if (c.ok) " · ok" else " · falta liberar", 13, if (c.ok) Color.White else Color(0xFFFFB199))
            }
        }

        if (!checks.all { it.ok }) {
            Line()
            T("Cole este comando (é uma linha só) no app de ADB e envie:", 13, Color.White.copy(alpha = 0.8f))
            Box(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Color(0x33000000)).padding(12.dp)
            ) {
                T(AutoSetup.SETUP_COMMAND, 11, Color(0xFFFFD38A), mono = true)
            }
            T("O mapeamento dos botões liga sozinho logo depois. Esta tela se atualiza sozinha.", 12, Color.White.copy(alpha = 0.7f))
        }
        TvButton("Verificar agora", accent, Modifier.focusRequester(first)) { refresh() }

        Line()
        T("Backup", 15, weight = FontWeight.Medium)
        if (!Backup.canUse()) {
            T("O backup precisa da permissão de arquivos (está no comando acima).", 12, Color.White.copy(alpha = 0.7f))
        } else {
            val txt = if (lastBackup > 0) {
                "Último backup: " + DateTimeFormatter.ofPattern("dd/MM HH:mm")
                    .format(Instant.ofEpochMilli(lastBackup).atZone(ZoneId.systemDefault()))
            } else "Nenhum backup ainda"
            T(txt + " · o backup é feito sozinho sempre que você muda algo.", 12, Color.White.copy(alpha = 0.7f))
            T("Fica salvo na pasta TechLauncher da TV e sobrevive à desinstalação.", 12, Color.White.copy(alpha = 0.7f))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TvButton("Fazer backup agora", accent) {
                    scope.launch {
                        val ok = withContext(Dispatchers.IO) { Backup.save(ctx) }
                        lastBackup = Backup.lastBackup()
                        message = if (ok) "Backup salvo." else "Não consegui salvar o backup."
                    }
                }
                if (lastBackup > 0) {
                    TvButton("Restaurar backup", accent) {
                        scope.launch {
                            val ok = withContext(Dispatchers.IO) { Backup.restore(ctx) }
                            message = if (ok) "Restaurado. Reiniciando o launcher…" else "Não consegui restaurar."
                            if (ok) {
                                delay(800)
                                (ctx as? android.app.Activity)?.recreate()
                            }
                        }
                    }
                }
            }
        }
        message?.let { T(it, 13, accent) }
    }
}
