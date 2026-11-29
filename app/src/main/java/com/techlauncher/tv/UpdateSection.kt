package com.techlauncher.tv

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Seção "Atualização" dos Ajustes. */
@Composable
fun UpdateSection(state: UiState, accent: Color, buttonModifier: Modifier) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var status by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var progress by remember { mutableIntStateOf(-1) }
    var repoText by remember { mutableStateOf(state.repo) }
    val soft = Color.White.copy(alpha = 0.7f)

    T("Atualização", 15, weight = FontWeight.Medium)
    T("Versão instalada: " + Updater.installedName(ctx), 12, soft)
    val up = state.update
    if (up != null) {
        T("Nova versão disponível: ${up.name}", 14, accent, FontWeight.SemiBold)
    }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        if (up != null) {
            TvButton(
                when {
                    progress in 0..99 -> "Baixando… $progress%"
                    busy -> "Aguarde…"
                    else -> "Baixar e instalar"
                },
                accent, buttonModifier,
            ) {
                if (busy) return@TvButton
                if (!Updater.canInstall(ctx)) {
                    status = "Libere a instalação: rode no app de ADB\n" +
                        "appops set com.techlauncher.tv REQUEST_INSTALL_PACKAGES allow"
                    Updater.openInstallPermission(ctx)
                    return@TvButton
                }
                busy = true
                progress = 0
                status = null
                scope.launch {
                    val apk = withContext(Dispatchers.IO) {
                        Updater.download(ctx, up) { p -> scope.launch { progress = p } }
                    }
                    busy = false
                    progress = -1
                    if (apk == null) {
                        status = "Falha no download. Tente de novo."
                    } else {
                        status = "Confirme a instalação na tela que abriu."
                        Updater.install(ctx, apk)
                    }
                }
            }
        }
        TvButton(
            if (busy && progress < 0) "Verificando…" else "Verificar agora",
            accent,
            if (up == null) buttonModifier else Modifier,
        ) {
            if (busy) return@TvButton
            busy = true
            status = null
            scope.launch {
                val r = withContext(Dispatchers.IO) { Updater.check(ctx, state.repo) }
                busy = false
                when (r) {
                    is UpdateResult.Available -> { state.update = r.info; status = null }
                    UpdateResult.UpToDate -> { state.update = null; status = "Você já está na versão mais nova." }
                    is UpdateResult.Error -> { status = r.message }
                }
            }
        }
    }
    status?.let { T(it, 12, if (it.startsWith("Libere")) Color(0xFFFFD38A) else accent, mono = it.startsWith("Libere")) }
    T("Repositório do GitHub (usuário/nome):", 12, soft)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
            value = repoText,
            onValueChange = { repoText = it },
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
        TvButton("Salvar", accent) { state.updateRepo(repoText.trim()) }
    }
}
