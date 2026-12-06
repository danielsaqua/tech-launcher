package com.techlauncher.tv

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.Size
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.runtime.rememberCoroutineScope
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDate

object WallpaperStore {
    private fun dir(ctx: Context): File = File(ctx.filesDir, "wallpapers").apply { mkdirs() }

    fun photos(ctx: Context): List<File> =
        dir(ctx).listFiles()?.filter { it.isFile && it.name.endsWith(".jpg") }?.sortedBy { it.name } ?: emptyList()

    /** Qual fundo usar agora: "beach", "tech" ou "photo:<arquivo>". */
    fun resolve(ctx: Context, mode: String): String {
        return when (mode) {
            "daily" -> {
                val options = listOf("beach", "beach_night", "tech") + photos(ctx).map { "photo:" + it.name }
                options[LocalDate.now().dayOfYear % options.size]
            }
            "time" -> {
                val p = Prefs(ctx)
                if (isNight(p)) p.wallNight else p.wallDay
            }
            else -> mode
        }
    }

    /** Noite = entre o pôr do sol e o nascer do sol (vindos do clima; padrão 18h–6h). */
    fun isNight(p: Prefs): Boolean {
        val now = java.time.LocalTime.now()
        val m = now.hour * 60 + now.minute
        return m < p.sunriseMin || m >= p.sunsetMin
    }

    /** Versão noturna da praia: escurece, puxa para o azul e acende algumas estrelas. */
    private fun nightBeach(ctx: Context): ImageBitmap? {
        val src = BitmapFactory.decodeResource(ctx.resources, R.drawable.wall_beach) ?: return null
        val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(out)
        val cm = android.graphics.ColorMatrix(
            floatArrayOf(
                0.22f, 0.05f, 0.02f, 0f, 2f,
                0.04f, 0.26f, 0.06f, 0f, 8f,
                0.06f, 0.14f, 0.55f, 0f, 26f,
                0f, 0f, 0f, 1f, 0f,
            )
        )
        canvas.drawBitmap(src, 0f, 0f, android.graphics.Paint().apply { colorFilter = android.graphics.ColorMatrixColorFilter(cm) })
        val star = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
        val rnd = java.util.Random(7)
        repeat(90) {
            val x = rnd.nextFloat() * out.width
            val y = rnd.nextFloat() * out.height * 0.26f
            star.color = android.graphics.Color.argb(80 + rnd.nextInt(150), 255, 255, 240)
            canvas.drawCircle(x, y, 0.8f + rnd.nextFloat() * 1.6f, star)
        }
        // lua no lugar do sol
        val moon = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
        val cx = out.width * 0.5f
        val cy = out.height * 0.21f
        moon.shader = android.graphics.RadialGradient(
            cx, cy, out.width * 0.06f,
            intArrayOf(0x66DDE6FF, 0x00DDE6FF), null, android.graphics.Shader.TileMode.CLAMP,
        )
        canvas.drawCircle(cx, cy, out.width * 0.06f, moon)
        moon.shader = null
        moon.color = 0xFFF2F4FF.toInt()
        canvas.drawCircle(cx, cy, out.width * 0.016f, moon)
        src.recycle()
        return out.asImageBitmap()
    }

    /** null = fundo tecnológico desenhado */
    fun load(ctx: Context, resolved: String): ImageBitmap? = try {
        when {
            resolved == "beach" -> BitmapFactory.decodeResource(ctx.resources, R.drawable.wall_beach)?.asImageBitmap()
            resolved == "beach_night" -> nightBeach(ctx)
            resolved.startsWith("photo:") -> {
                val f = File(dir(ctx), resolved.removePrefix("photo:"))
                if (f.exists()) BitmapFactory.decodeFile(f.absolutePath)?.asImageBitmap() else null
            }
            else -> null
        }
    } catch (e: Throwable) {
        null
    }

    fun thumb(file: File): ImageBitmap? = try {
        val opts = BitmapFactory.Options().apply { inSampleSize = 4 }
        BitmapFactory.decodeFile(file.absolutePath, opts)?.asImageBitmap()
    } catch (e: Throwable) {
        null
    }

    /** Copia uma foto da TV para o launcher, reduzida para no máximo 1920 px. Retorna o nome salvo. */
    fun add(ctx: Context, uri: Uri): String? = try {
        val cr = ctx.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= 1920 || bounds.outHeight / (sample * 2) >= 1080) sample *= 2
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        val bmp = cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) } ?: return null
        val scale = minOf(1f, 1920f / bmp.width, 1080f / bmp.height).let { if (it <= 0f) 1f else it }
        val out = if (scale < 1f) Bitmap.createScaledBitmap(bmp, (bmp.width * scale).toInt(), (bmp.height * scale).toInt(), true) else bmp
        val name = "foto_${System.currentTimeMillis()}.jpg"
        FileOutputStream(File(dir(ctx), name)).use { out.compress(Bitmap.CompressFormat.JPEG, 88, it) }
        name
    } catch (e: Throwable) {
        null
    }

    fun delete(ctx: Context, name: String) {
        File(dir(ctx), name).delete()
    }

    fun permission(): String =
        if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_IMAGES else Manifest.permission.READ_EXTERNAL_STORAGE

    fun hasPermission(ctx: Context) = ctx.checkSelfPermission(permission()) == PackageManager.PERMISSION_GRANTED

    /** Fotos encontradas na TV (Download, pendrive etc.), mais novas primeiro. */
    fun deviceImages(ctx: Context, limit: Int = 60): List<Uri> {
        val out = ArrayList<Uri>()
        try {
            ctx.contentResolver.query(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                arrayOf(MediaStore.Images.Media._ID),
                null, null,
                MediaStore.Images.Media.DATE_ADDED + " DESC",
            )?.use { c ->
                val idCol = c.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
                while (c.moveToNext() && out.size < limit) {
                    out += ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, c.getLong(idCol))
                }
            }
        } catch (e: Exception) {
        }
        return out
    }

    fun deviceThumb(ctx: Context, uri: Uri): ImageBitmap? = try {
        if (Build.VERSION.SDK_INT >= 29) {
            ctx.contentResolver.loadThumbnail(uri, Size(320, 180), null).asImageBitmap()
        } else {
            val opts = BitmapFactory.Options().apply { inSampleSize = 8 }
            ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }?.asImageBitmap()
        }
    } catch (e: Throwable) {
        null
    }
}

private data class WallImage(val key: String, val image: ImageBitmap?)

/** Cor de destaque tirada do papel de parede: a cor viva que mais aparece, clareada para ler bem no vidro escuro. */
object AutoColor {
    fun from(img: ImageBitmap): Color = try {
        val src = img.asAndroidBitmap()
        val small = Bitmap.createScaledBitmap(src, 64, 36, true)
        var x = 0.0
        var y = 0.0
        var weight = 0.0
        val hsv = FloatArray(3)
        for (py in 0 until small.height) {
            for (px in 0 until small.width) {
                android.graphics.Color.colorToHSV(small.getPixel(px, py), hsv)
                val s = hsv[1]
                val v = hsv[2]
                if (s < 0.25f || v < 0.25f) continue
                val w = (s * v).toDouble()
                val rad = Math.toRadians(hsv[0].toDouble())
                x += Math.cos(rad) * w
                y += Math.sin(rad) * w
                weight += w
            }
        }
        if (small !== src) small.recycle()
        if (weight < 3.0) {
            Color(0xFFFFC46B)
        } else {
            var hue = Math.toDegrees(Math.atan2(y, x)).toFloat()
            if (hue < 0) hue += 360f
            Color(android.graphics.Color.HSVToColor(floatArrayOf(hue, 0.55f, 1f)))
        }
    } catch (e: Throwable) {
        Color(0xFFFFC46B)
    }
}

/** Fundo da tela: foto (com sombra para leitura) ou o fundo tecnológico. Troca com transição suave. */
@Composable
fun WallpaperLayer(state: UiState, dimmed: Boolean = false) {
    val ctx = LocalContext.current
    var resolved by remember { mutableStateOf<String?>(null) }
    var current by remember { mutableStateOf<WallImage?>(null) }
    // confere a cada minuto qual fundo vale agora (por horário / troca diária)
    LaunchedEffect(state.wallMode, state.wallVersion) {
        resolved = null
        while (true) {
            val r = withContext(Dispatchers.IO) { WallpaperStore.resolve(ctx, state.wallMode) }
            if (r != resolved) resolved = r
            delay(60_000)
        }
    }
    LaunchedEffect(resolved, state.wallVersion) {
        val r = resolved ?: return@LaunchedEffect
        val img = withContext(Dispatchers.IO) { WallpaperStore.load(ctx, r) }
        // cor de destaque automática: tirada da imagem (fundo tecnológico = ciano)
        val auto = withContext(Dispatchers.Default) { if (img == null) Color(0xFF4FD1FF) else AutoColor.from(img) }
        state.autoAccent = auto
        current = WallImage(r + "#" + state.wallVersion, img)
    }
    Crossfade(targetState = current, animationSpec = tween(1400), label = "wall") { w ->
        when {
            w == null -> Box(Modifier.fillMaxSize())
            w.image == null -> TechBackground(state.accent)
            else -> Box(Modifier.fillMaxSize().graphicsLayer()) {
                Image(bitmap = w.image, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                Box(
                    Modifier.fillMaxSize().background(
                        Brush.verticalGradient(
                            0f to Color(0x4D140A04),
                            0.25f to Color(0x00140A04),
                            0.55f to Color(0x0D140A04),
                            1f to Color(0xB30F0803),
                        )
                    )
                )
            }
        }
    }
    if (dimmed) Box(Modifier.fillMaxSize().background(Color(0x99000000)))
}

// ------------------------------------------------------------- TELA DE ESCOLHA

@Composable
fun WallpaperPanel(state: UiState) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val accent = state.accent
    var photos by remember { mutableStateOf(WallpaperStore.photos(ctx)) }
    var browsing by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) browsing = true else message = "Sem permissão para ver as fotos (veja o comando abaixo)."
    }

    BackHandler(enabled = browsing) { browsing = false }

    if (browsing) {
        DevicePhotoPicker(
            accent = accent,
            onCancel = { browsing = false },
            onPick = { uri ->
                scope.launch {
                    val name = withContext(Dispatchers.IO) { WallpaperStore.add(ctx, uri) }
                    photos = WallpaperStore.photos(ctx)
                    if (name != null) {
                        state.updateWallMode("photo:$name")
                        state.wallVersion++
                        message = "Foto adicionada e aplicada."
                    } else {
                        message = "Não consegui abrir essa foto."
                    }
                    browsing = false
                }
            },
        )
        return
    }

    PanelScaffold("Papel de parede", "Escolha o fundo da tela inicial", accent, { state.screen = Screen.SETTINGS }) { first ->
        T("Fundos prontos", 15, weight = FontWeight.Medium)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            TvButton("Praia ao pôr do sol", accent, Modifier.focusRequester(first), selected = state.wallMode == "beach") {
                state.updateWallMode("beach")
            }
            TvButton("Praia à noite", accent, selected = state.wallMode == "beach_night") { state.updateWallMode("beach_night") }
            TvButton("Tecnológico", accent, selected = state.wallMode == "tech") { state.updateWallMode("tech") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            TvButton("Por horário (dia e noite)", accent, selected = state.wallMode == "time") { state.updateWallMode("time") }
            TvButton("Mudar todo dia", accent, selected = state.wallMode == "daily") { state.updateWallMode("daily") }
        }
        if (state.wallMode == "time") {
            val p = state.prefs
            var dayChoice by remember { mutableStateOf(p.wallDay) }
            var nightChoice by remember { mutableStateOf(p.wallNight) }
            val options = listOf("beach" to "Praia", "beach_night" to "Praia à noite", "tech" to "Tecnológico") +
                photos.mapIndexed { i, f -> ("photo:" + f.name) to "Foto ${i + 1}" }
            fun hm(m: Int) = String.format(java.util.Locale("pt", "BR"), "%02d:%02d", m / 60, m % 60)
            T(
                "Muda sozinho no nascer do sol (${hm(p.sunriseMin)}) e no pôr do sol (${hm(p.sunsetMin)}) da sua cidade.",
                12, Color(0xFFFFD9A3),
            )
            T("De dia:", 13, weight = FontWeight.Medium)
            options.chunked(4).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { (key, label) ->
                        TvButton(label, accent, selected = dayChoice == key) {
                            dayChoice = key; p.wallDay = key; state.wallVersion++
                        }
                    }
                }
            }
            T("À noite:", 13, weight = FontWeight.Medium)
            options.chunked(4).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { (key, label) ->
                        TvButton(label, accent, selected = nightChoice == key) {
                            nightChoice = key; p.wallNight = key; state.wallVersion++
                        }
                    }
                }
            }
        }
        T("\"Mudar todo dia\" alterna entre os fundos prontos e as suas fotos.", 12, Color.White.copy(alpha = 0.7f))

        Line()
        T("Minhas fotos", 15, weight = FontWeight.Medium)
        if (photos.isEmpty()) {
            T("Nenhuma foto ainda. Envie fotos para a TV (ex.: app Send Files to TV) e adicione aqui.", 12, Color.White.copy(alpha = 0.7f))
        }
        photos.chunked(3).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { f ->
                    val key = "photo:" + f.name
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        PhotoThumb(
                            loader = { WallpaperStore.thumb(f) },
                            cacheKey = f.name,
                            selected = state.wallMode == key,
                            accent = accent,
                        ) { state.updateWallMode(key); state.wallVersion++ }
                        TvButton("Remover", accent, Modifier.fillMaxWidth()) {
                            WallpaperStore.delete(ctx, f.name)
                            if (state.wallMode == key) state.updateWallMode("beach")
                            photos = WallpaperStore.photos(ctx)
                            state.wallVersion++
                        }
                    }
                }
                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        TvButton("+ Adicionar foto da TV", accent) {
            message = null
            if (WallpaperStore.hasPermission(ctx)) browsing = true else permLauncher.launch(WallpaperStore.permission())
        }
        message?.let { T(it, 13, accent) }
        T(
            "Se a TV não mostrar o pedido de permissão, rode no app de ADB:\n" +
                "pm grant com.techlauncher.tv " + WallpaperStore.permission(),
            11, Color(0xFFFFD38A), mono = true,
        )
    }
}

@Composable
private fun DevicePhotoPicker(accent: Color, onCancel: () -> Unit, onPick: (Uri) -> Unit) {
    val ctx = LocalContext.current
    var uris by remember { mutableStateOf<List<Uri>?>(null) }
    LaunchedEffect(Unit) { uris = withContext(Dispatchers.IO) { WallpaperStore.deviceImages(ctx) } }
    PanelScaffold("Fotos da TV", "Escolha uma foto para o fundo", accent, onCancel) { first ->
        val list = uris
        LaunchedEffect(list?.size) {
            if (!list.isNullOrEmpty()) {
                kotlinx.coroutines.delay(120)
                runCatching { first.requestFocus() }
            }
        }
        when {
            list == null -> T("Procurando fotos…", 13, Color.White.copy(alpha = 0.7f))
            list.isEmpty() -> T(
                "Nenhuma foto encontrada. Envie imagens para a pasta Download da TV e tente de novo.",
                13, Color.White.copy(alpha = 0.7f),
            )
            else -> list.chunked(3).forEachIndexed { r, row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    row.forEachIndexed { c, uri ->
                        Box(Modifier.weight(1f)) {
                            PhotoThumb(
                                loader = { WallpaperStore.deviceThumb(ctx, uri) },
                                cacheKey = uri.toString(),
                                selected = false,
                                accent = accent,
                                modifier = if (r == 0 && c == 0) Modifier.focusRequester(first) else Modifier,
                            ) { onPick(uri) }
                        }
                    }
                    repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
private fun PhotoThumb(
    loader: () -> ImageBitmap?,
    cacheKey: String,
    selected: Boolean,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    var img by remember(cacheKey) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(cacheKey) { img = withContext(Dispatchers.IO) { loader() } }
    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f)
            .onFocusChanged { focused = it.isFocused }
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)
            .clip(shape)
            .background(Color(0xFF2A1A0E))
            .border(
                if (focused || selected) 3.dp else 1.dp,
                when {
                    focused -> Color.White
                    selected -> accent
                    else -> Color.White.copy(alpha = 0.1f)
                },
                shape,
            ),
    ) {
        img?.let { Image(bitmap = it, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
        if (selected) {
            Box(
                Modifier.align(Alignment.BottomStart).padding(6.dp).clip(RoundedCornerShape(6.dp))
                    .background(accent).padding(horizontal = 6.dp, vertical = 2.dp)
            ) { T("Em uso", 10, INK, FontWeight.SemiBold) }
        }
    }
}
