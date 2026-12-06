package com.techlauncher.tv

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

@Composable
fun AllAppsScreen(state: UiState) {
    val ctx = LocalContext.current
    val accent = state.accent
    // Vindo da aba Favoritos: modo de escolha fixo (clicar só marca/desmarca)
    val picking = remember { state.allAppsPickFavorites }
    var edit by remember { mutableStateOf(picking) }
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        delay(120)
        runCatching { first.requestFocus() }
    }
    DisposableEffect(Unit) { onDispose { state.allAppsPickFavorites = false } }
    fun leave() {
        if (picking) {
            state.settingsTab = SettingsTab.FAVORITES
            state.screen = Screen.SETTINGS
        } else {
            state.screen = Screen.HOME
        }
    }
    BackHandler(enabled = picking) { leave() }

    Column(
        Modifier
            .fillMaxSize()
            .background(Color(0x99140A04))
            .padding(horizontal = 48.dp, vertical = 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                T(if (picking) "Escolher favoritos" else "Todos os apps", 26, weight = FontWeight.SemiBold)
                T(
                    when {
                        picking -> "Clique num app para marcar ou desmarcar como favorito (${state.favorites.size} de $MAX_FAVORITES). " +
                            "Depois dos 6 primeiros, os novos vão para a segunda linha."
                        edit -> "Modo edição: clique para pôr ou tirar dos favoritos"
                        else -> "${state.apps.size} apps instalados"
                    },
                    12, if (edit) accent else Color.White.copy(alpha = 0.7f),
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (picking) {
                    TvButton("Concluir", accent, selected = true) { leave() }
                } else {
                    TvButton(if (edit) "Concluir" else "Editar favoritos", accent, selected = edit) { edit = !edit }
                    TvButton("Voltar", accent) { leave() }
                }
            }
        }
        LazyVerticalGrid(
            columns = GridCells.Fixed(6),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(8.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            itemsIndexed(state.apps, key = { _, a -> a.pkg }) { i, app ->
                AppCard(
                    app = app,
                    accent = accent,
                    isFav = app.pkg in state.favorites,
                    edit = edit,
                    modifier = if (i == 0) Modifier.focusRequester(first) else Modifier,
                ) {
                    if (edit) {
                        if (!state.toggleFavorite(app.pkg)) {
                            android.widget.Toast.makeText(ctx, "Limite de $MAX_FAVORITES favoritos (6 + 8)", android.widget.Toast.LENGTH_SHORT).show()
                        }
                    } else AppRepository.launch(ctx, app.pkg)
                }
            }
        }
    }
}

@Composable
fun AppCard(
    app: AppEntry,
    accent: Color,
    isFav: Boolean,
    edit: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (focused) 1.08f else 1f, tween(220), label = "card")
    val shape = RoundedCornerShape(12.dp)
    Column(
        modifier
            .onFocusChanged { focused = it.isFocused }
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)
            .graphicsLayer { scaleX = scale; scaleY = scale },
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .softGlow(accent, 12.dp, spread = 10.dp) { if (focused) 1f else 0f }
                .clip(shape)
                .background(Color(0xFF2A1A0E))
                .border(if (focused) 2.dp else 1.dp, if (focused) Color.White else Color.White.copy(alpha = 0.1f), shape),
        ) {
            val banner = app.banner
            if (banner != null) {
                Image(bitmap = banner, contentDescription = app.label, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            } else {
                Image(bitmap = app.icon, contentDescription = app.label, modifier = Modifier.size(40.dp).align(Alignment.Center))
            }
            if (isFav || edit) {
                Box(
                    Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(if (isFav) accent else Color.Black.copy(alpha = 0.55f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        if (isFav) Icons.Filled.Star else Icons.Filled.Add,
                        contentDescription = if (isFav) "Favorito" else "Adicionar aos favoritos",
                        tint = if (isFav) INK else Color.White,
                        modifier = Modifier.size(14.dp),
                    )
                }
            }
        }
        T(app.label, 11, Color.White.copy(alpha = 0.85f), maxLines = 1)
    }
}

/** Aberta ao segurar OK por 2 segundos num favorito: escolhe o app que entra no lugar. */
@Composable
fun ReplaceFavoriteScreen(state: UiState) {
    val accent = state.accent
    val oldPkg = state.replacing
    val oldApp = state.apps.firstOrNull { it.pkg == oldPkg }
    val oldLabel = oldApp?.label ?: state.folders.firstOrNull { "folder:" + it.id == oldPkg }?.let { "📁 " + it.name } ?: ""
    val candidates = state.apps.filter { it.pkg !in state.favorites }
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        delay(150)
        runCatching { first.requestFocus() }
    }
    fun done() {
        state.replacing = null
        state.screen = Screen.HOME
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(Color(0x99140A04))
            .padding(horizontal = 48.dp, vertical = 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val pos = if (oldPkg != null) state.favorites.indexOf(oldPkg) else -1
            Column {
                T("Editar favorito: $oldLabel", 26, weight = FontWeight.SemiBold, maxLines = 1)
                T(
                    "Posição ${pos + 1} de ${state.favorites.size} · mova ou escolha abaixo o app que entra no lugar",
                    13, accent,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (oldPkg != null) {
                    TvButton("◀ Mover", accent) { state.moveFavorite(oldPkg, -1) }
                    TvButton("Mover ▶", accent) { state.moveFavorite(oldPkg, 1) }
                    TvButton("Remover", accent) {
                        state.removeFavorite(oldPkg)
                        done()
                    }
                }
                TvButton("Concluir", accent) { done() }
            }
        }
        if (candidates.isEmpty()) {
            T("Todos os apps já estão nos favoritos.", 14, Color.White.copy(alpha = 0.7f))
        }
        LazyVerticalGrid(
            columns = GridCells.Fixed(6),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(8.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            itemsIndexed(candidates, key = { _, a -> a.pkg }) { i, app ->
                AppCard(
                    app = app,
                    accent = accent,
                    isFav = false,
                    edit = false,
                    modifier = if (i == 0) Modifier.focusRequester(first) else Modifier,
                ) {
                    if (oldPkg != null) state.replaceFavorite(oldPkg, app.pkg)
                    done()
                }
            }
        }
    }
}
