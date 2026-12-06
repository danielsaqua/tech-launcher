package com.techlauncher.tv

import android.content.Context
import android.content.pm.ApplicationInfo
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import kotlinx.coroutines.delay
import org.json.JSONArray
import org.json.JSONObject

data class Folder(val id: String, val name: String, val apps: List<String>)

object FolderStore {
    fun load(p: Prefs): List<Folder> = try {
        val arr = JSONArray(p.foldersJson)
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            val apps = o.optJSONArray("apps")
            Folder(
                o.getString("id"),
                o.optString("name", "Pasta"),
                if (apps == null) emptyList() else (0 until apps.length()).map { apps.getString(it) },
            )
        }
    } catch (e: Exception) {
        emptyList()
    }

    fun save(p: Prefs, list: List<Folder>) {
        val arr = JSONArray()
        for (f in list) {
            arr.put(JSONObject().put("id", f.id).put("name", f.name).put("apps", JSONArray(f.apps)))
        }
        p.foldersJson = arr.toString()
    }

    fun newId() = "f" + System.currentTimeMillis().toString(36)

    private val STREAMING = setOf(
        "com.netflix.ninja", "com.google.android.youtube.tv", "com.amazon.amazonvideo.livingroom",
        "com.disney.disneyplus", "com.globo.globotv", "com.hbo.hbonow", "com.wbd.stream", "com.max.android",
        "com.apple.atve.androidtv.appletv", "com.paramountplus.android.pplus", "com.crunchyroll.crunchyroid",
        "com.plexapp.android", "org.xbmc.kodi", "tv.pluto.android", "br.com.claro.now", "com.google.android.youtube.tvkids",
        "tv.twitch.android.app",
    )
    private val MUSIC = setOf(
        "com.spotify.tv.android", "com.google.android.youtube.tvmusic", "deezer.android.tv",
        "com.amazon.music.tv", "com.aspiro.tidal", "com.apple.android.music",
    )

    /** Cria Streaming / Música / Jogos / Utilidades com os apps instalados (só as que tiverem apps). */
    fun autoOrganize(ctx: Context, apps: List<AppEntry>): List<Folder> {
        val pm = ctx.packageManager
        val streaming = ArrayList<String>()
        val music = ArrayList<String>()
        val games = ArrayList<String>()
        val utils = ArrayList<String>()
        for (a in apps) {
            val info = try { pm.getApplicationInfo(a.pkg, 0) } catch (e: Exception) { null }
            val cat = info?.category ?: ApplicationInfo.CATEGORY_UNDEFINED
            @Suppress("DEPRECATION")
            val isGame = cat == ApplicationInfo.CATEGORY_GAME || ((info?.flags ?: 0) and ApplicationInfo.FLAG_IS_GAME) != 0
            when {
                a.pkg in MUSIC || cat == ApplicationInfo.CATEGORY_AUDIO -> music += a.pkg
                a.pkg in STREAMING || cat == ApplicationInfo.CATEGORY_VIDEO -> streaming += a.pkg
                isGame -> games += a.pkg
                else -> utils += a.pkg
            }
        }
        val out = ArrayList<Folder>()
        var n = System.currentTimeMillis()
        fun add(name: String, list: List<String>) {
            if (list.isNotEmpty()) out += Folder("f" + (n++).toString(36), name, list)
        }
        add("Streaming", streaming)
        add("Música", music)
        add("Jogos", games)
        add("Utilidades", utils)
        return out
    }
}

// ------------------------------------------------------------------ bloco de pasta (tela inicial)

/** Bloco de pasta: vidro com os ícones dos 4 primeiros apps. OK abre; segurar OK 2 s edita o favorito. */
@Composable
fun FolderTile(
    folder: Folder,
    apps: List<AppEntry>,
    accent: Color,
    modifier: Modifier,
    small: Boolean = false,
    onLongPress: () -> Unit,
    onClick: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    var holding by remember { mutableStateOf(false) }
    var ready by remember { mutableStateOf(false) }
    val focusAnim = animateFloatAsState(if (focused) 1f else 0f, spring(dampingRatio = 0.78f, stiffness = 420f), label = "ffocus")
    val holdProgress by animateFloatAsState(
        if (holding) 1f else 0f,
        if (holding) tween(2000, easing = LinearEasing) else tween(150),
        label = "fhold",
    )
    val w = if (small) 94.dp else 125.dp
    val h = if (small) 68.dp else 91.dp
    val corner = if (small) 12.dp else 15.dp
    val shape = RoundedCornerShape(corner)
    val icons = folder.apps.mapNotNull { p -> apps.firstOrNull { it.pkg == p } }.take(4)
    Box(Modifier.zIndex(if (focused) 2f else 0f)) {
        Box(
            modifier
                .size(w, h)
                .graphicsLayer {
                    val f = focusAnim.value
                    scaleX = 1f + (if (small) 0.1f else 0.12f) * f
                    scaleY = 1f + (if (small) 0.1f else 0.12f) * f
                }
                .softGlow(accent, corner, spread = 14.dp) { focusAnim.value }
                .clip(shape)
                .background(Brush.linearGradient(listOf(Color(0x4DFFECD2), Color(0x66462812))))
                .border(if (focused) 2.dp else 1.dp, if (focused) accent else Color.White.copy(alpha = 0.3f), shape)
                .onFocusChanged {
                    focused = it.isFocused
                    if (!it.isFocused) { holding = false; ready = false }
                }
                .onPreviewKeyEvent { ev ->
                    val k = ev.key
                    if (k != Key.DirectionCenter && k != Key.Enter && k != Key.NumPadEnter) return@onPreviewKeyEvent false
                    val native = ev.nativeKeyEvent
                    val held = native.eventTime - native.downTime
                    when (ev.type) {
                        KeyEventType.KeyDown -> {
                            if (native.repeatCount == 0) { holding = true; ready = false }
                            if (held >= 2000L) ready = true
                        }
                        KeyEventType.KeyUp -> {
                            val longPress = ready || held >= 2000L
                            holding = false
                            ready = false
                            if (longPress) onLongPress() else onClick()
                        }
                    }
                    true
                }
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)
                .padding(if (small) 6.dp else 9.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(if (small) 2.dp else 4.dp)) {
                val iconSize = if (small) 17.dp else 26.dp
                for (r in 0..1) {
                    Row(horizontalArrangement = Arrangement.spacedBy(if (small) 3.dp else 6.dp)) {
                        for (c in 0..1) {
                            val a = icons.getOrNull(r * 2 + c)
                            Box(
                                Modifier.size(iconSize).clip(RoundedCornerShape(5.dp)).background(Color(0x22FFFFFF)),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (a != null) Image(bitmap = a.icon, contentDescription = null, modifier = Modifier.fillMaxSize())
                            }
                        }
                    }
                }
                if (small) T(folder.name, 10, weight = FontWeight.Medium, maxLines = 1)
            }
            if (holdProgress > 0.15f || ready) {
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f)), contentAlignment = Alignment.Center) {
                    T(if (ready) "Solte para editar" else "Editar…", if (small) 10 else 13, weight = FontWeight.SemiBold)
                }
            }
        }
        if (!small && focused) {
            val balloon = RoundedCornerShape(9.dp)
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .floatingBelow(16.dp)
                    .clip(balloon)
                    .background(Color(0xEB28160A))
                    .border(1.dp, accent.copy(alpha = 0.85f), balloon)
                    .padding(horizontal = 12.dp, vertical = 5.dp)
            ) { T("📁 ${folder.name} · ${folder.apps.size}", 15, weight = FontWeight.SemiBold, maxLines = 1) }
        }
    }
}

// ------------------------------------------------------------------ tela da pasta aberta

@Composable
fun FolderScreen(state: UiState) {
    val ctx = LocalContext.current
    val accent = state.accent
    val folder = state.folders.firstOrNull { it.id == state.openFolder }
    if (folder == null) {
        LaunchedEffect(Unit) { state.screen = Screen.HOME }
        return
    }
    val apps = folder.apps.mapNotNull { p -> state.apps.firstOrNull { it.pkg == p } }
    val first = remember { FocusRequester() }
    LaunchedEffect(folder.id) {
        delay(150)
        runCatching { first.requestFocus() }
    }
    val shape = RoundedCornerShape(24.dp)
    Box(Modifier.fillMaxSize().background(Color(0x99140A04)), contentAlignment = Alignment.Center) {
        Column(
            Modifier.width(800.dp).height(440.dp).clip(shape).background(Color(0xEB24140A))
                .border(1.dp, GLASS_BORDER, shape).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(Modifier.weight(1f)) {
                    T("📁 " + folder.name, 26, weight = FontWeight.SemiBold, maxLines = 1)
                    T("${apps.size} apps", 12, Color.White.copy(alpha = 0.7f))
                }
                TvButton("Editar pasta", accent) {
                    state.editFolder = folder.id
                    state.screen = Screen.FOLDER_EDIT
                }
                TvButton("Voltar", accent) { state.screen = Screen.HOME }
            }
            if (apps.isEmpty()) T("Pasta vazia. Use \"Editar pasta\" para colocar apps.", 14, Color.White.copy(alpha = 0.7f))
            LazyVerticalGrid(
                columns = GridCells.Fixed(5),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 10.dp, end = 10.dp, top = 12.dp, bottom = 40.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalArrangement = Arrangement.spacedBy(34.dp),
            ) {
                itemsIndexed(apps, key = { _, a -> a.pkg }) { i, app ->
                    Box(contentAlignment = Alignment.Center) {
                        GlassFavoriteTile(
                            app, accent,
                            if (i == 0) Modifier.focusRequester(first) else Modifier,
                            onLongPress = {},
                        ) { AppRepository.launch(ctx, app.pkg) }
                    }
                }
            }
        }
    }
}

// ------------------------------------------------------------------ editar pasta

@Composable
fun FolderEditScreen(state: UiState) {
    val ctx = LocalContext.current
    val accent = state.accent
    val folder = state.folders.firstOrNull { it.id == state.editFolder }
    fun leave() {
        state.settingsTab = SettingsTab.FOLDERS
        state.screen = Screen.SETTINGS
    }
    BackHandler(enabled = true) { leave() }
    if (folder == null) {
        LaunchedEffect(Unit) { leave() }
        return
    }
    var name by remember(folder.id) { mutableStateOf(folder.name) }
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        delay(150)
        runCatching { first.requestFocus() }
    }
    fun update(f: Folder) = state.updateFolders(state.folders.map { if (it.id == f.id) f else it })

    Column(
        Modifier.fillMaxSize().background(Color(0x99140A04)).padding(horizontal = 48.dp, vertical = 26.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(Modifier.weight(1f)) {
                T("Editar pasta", 26, weight = FontWeight.SemiBold)
                T("Clique nos apps para colocar ou tirar da pasta (${folder.apps.size} na pasta)", 12, accent)
            }
            TvButton("Concluir", accent, Modifier.focusRequester(first), selected = true) { leave() }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                singleLine = true,
                label = { T("Nome da pasta", 12) },
                modifier = Modifier.width(360.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedBorderColor = accent,
                    unfocusedBorderColor = Color.White.copy(alpha = 0.25f),
                    cursorColor = accent,
                ),
            )
            TvButton("Salvar nome", accent) { update(folder.copy(name = name.trim().ifEmpty { "Pasta" })) }
        }
        LazyVerticalGrid(
            columns = GridCells.Fixed(6),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(8.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            itemsIndexed(state.apps, key = { _, a -> a.pkg }) { _, app ->
                val inside = app.pkg in folder.apps
                AppCard(app = app, accent = accent, isFav = inside, edit = true, modifier = Modifier) {
                    update(folder.copy(apps = if (inside) folder.apps - app.pkg else folder.apps + app.pkg))
                }
            }
        }
    }
}

// ------------------------------------------------------------------ aba "Pastas" dos Ajustes

@Composable
fun FoldersTab(state: UiState) {
    val ctx = LocalContext.current
    val accent = state.accent
    var message by remember { mutableStateOf<String?>(null) }
    val soft = Color.White.copy(alpha = 0.7f)
    PanelScaffold("Pastas", "Agrupe os apps por categoria", accent, {}) { first ->
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            TvButton("Organizar automaticamente", accent, Modifier.focusRequester(first)) {
                val auto = FolderStore.autoOrganize(ctx, state.apps)
                val existing = state.folders.map { it.name.lowercase() }.toSet()
                val added = auto.filter { it.name.lowercase() !in existing }
                state.updateFolders(state.folders + added)
                message = if (added.isEmpty()) "As pastas automáticas já existem." else
                    "Criadas: " + added.joinToString { it.name } + ". Coloque na tela inicial abaixo."
            }
            TvButton("+ Nova pasta", accent) {
                val f = Folder(FolderStore.newId(), "Nova pasta", emptyList())
                state.updateFolders(state.folders + f)
                state.editFolder = f.id
                state.screen = Screen.FOLDER_EDIT
            }
        }
        message?.let { T(it, 13, accent) }
        T(
            "\"Organizar automaticamente\" cria Streaming, Música, Jogos e Utilidades com os apps instalados.",
            12, soft,
        )
        if (state.folders.isEmpty()) {
            Line()
            T("Nenhuma pasta ainda.", 13, soft)
        }
        state.folders.forEach { f ->
            Line()
            val key = "folder:" + f.id
            val onHome = key in state.favorites
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(Modifier.weight(1f)) {
                    T("📁 " + f.name, 15, weight = FontWeight.SemiBold, maxLines = 1)
                    T("${f.apps.size} apps" + if (onHome) " · na tela inicial" else "", 12, soft)
                }
                TvButton(if (onHome) "Tirar da tela inicial" else "Pôr na tela inicial", accent, selected = onHome) {
                    if (!state.toggleFavorite(key)) message = "Limite de $MAX_FAVORITES favoritos."
                }
                TvButton("Editar", accent) {
                    state.editFolder = f.id
                    state.screen = Screen.FOLDER_EDIT
                }
                TvButton("Excluir", accent) {
                    state.updateFolders(state.folders.filter { it.id != f.id })
                }
            }
        }
        Line()
        T("Na tela inicial, a pasta aparece como um bloco com os ícones dos apps. OK abre a pasta.", 12, soft)
    }
}
