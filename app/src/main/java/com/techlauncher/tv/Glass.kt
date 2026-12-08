package com.techlauncher.tv

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDateTime
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

// Paleta do vidro âmbar
val GLASS_BORDER = Color(0x99FFD6A0)
val GLOW = Color(0xFFFFA03C)
private val GLASS_TOP = Color(0x38FFEBCD)
private val GLASS_BOTTOM = Color(0x2E78461E)
private val PT_BR_LOCALE: Locale = Locale("pt", "BR")

private fun glassBrush() = Brush.linearGradient(listOf(GLASS_TOP, GLASS_BOTTOM))

// ------------------------------------------------------------------ clima

@Composable
fun GlassWeatherCard(w: Weather?, accent: Color, onClick: () -> Unit) {
    val shape = RoundedCornerShape(19.dp)
    var focused by remember { mutableStateOf(false) }
    val focusAnim = animateFloatAsState(if (focused) 1f else 0f, spring(dampingRatio = 0.8f, stiffness = 420f), label = "wcard")
    Row(
        Modifier
            .width(290.dp)
            .height(120.dp)
            .onFocusChanged { focused = it.isFocused }
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)
            .graphicsLayer {
                val f = focusAnim.value
                scaleX = 1f + 0.05f * f
                scaleY = 1f + 0.05f * f
            }
            .softGlow(if (focused) accent else GLOW, 19.dp, spread = 14.dp) { 0.7f + 0.3f * focusAnim.value }
            .clip(shape)
            .background(glassBrush())
            .border(if (focused) 2.dp else 1.dp, if (focused) accent else GLASS_BORDER, shape)
            .padding(horizontal = 18.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(15.dp),
    ) {
        if (w == null) {
            T("Carregando clima…", 13, Color.White.copy(alpha = 0.8f))
            return@Row
        }
        WeatherGlyph(w.code, Modifier.size(width = 88.dp, height = 72.dp))
        Box(
            Modifier.width(1.dp).fillMaxHeight().background(
                Brush.verticalGradient(listOf(Color.Transparent, Color(0xB3FFE6BE), Color.Transparent))
            )
        )
        Column {
            T(w.city, 15, weight = FontWeight.Medium, maxLines = 1)
            Text("${w.temp}°", color = Color.White, fontSize = 46.sp, lineHeight = 48.sp, fontWeight = FontWeight.Normal)
            T(WeatherApi.describe(w.code), 11, Color.White.copy(alpha = 0.92f), maxLines = 1)
        }
    }
}

// ------------------------------------------------------------------ relógio

@Composable
fun AnalogClock(clockSize: Dp, accent: Color) {
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = LocalDateTime.now()
            delay(1000L - System.currentTimeMillis() % 1000L)
        }
    }
    Box(
        Modifier
            .size(clockSize)
            .softGlow(GLOW, clockSize / 2, spread = 14.dp) { 0.8f }
            .clip(CircleShape)
            .background(Brush.radialGradient(listOf(Color(0x47FFF0D7), Color(0x405A3214))))
            .border(1.5.dp, Color(0xB3FFD6A0), CircleShape)
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val r = size.minDimension / 2f
            val c = center
            fun dir(deg: Float): Offset {
                val rad = deg * PI.toFloat() / 180f
                return Offset(sin(rad), -cos(rad))
            }
            for (i in 0 until 12) {
                val d = dir(i * 30f)
                drawLine(
                    Color.White.copy(alpha = 0.92f), c + d * (r * 0.76f), c + d * (r * 0.92f),
                    strokeWidth = r * 0.04f, cap = StrokeCap.Round,
                )
            }
            val h = now.hour % 12
            val m = now.minute
            val s = now.second
            val hd = dir(h * 30f + m * 0.5f)
            val md = dir(m * 6f + s * 0.1f)
            val sd = dir(s * 6f)
            drawLine(Color(0xFFFFFAF2), c - hd * (r * 0.1f), c + hd * (r * 0.52f), strokeWidth = r * 0.085f, cap = StrokeCap.Round)
            drawLine(Color(0xFFFFFAF2), c - md * (r * 0.1f), c + md * (r * 0.78f), strokeWidth = r * 0.055f, cap = StrokeCap.Round)
            drawLine(accent, c - sd * (r * 0.14f), c + sd * (r * 0.82f), strokeWidth = r * 0.025f, cap = StrokeCap.Round)
            drawCircle(Color(0xFFF2E6D6), radius = r * 0.075f, center = c)
        }
    }
}

// ------------------------------------------------------------------ relógio "Anel" (digital)

private val InterDisplayLight = androidx.compose.ui.text.font.FontFamily(
    androidx.compose.ui.text.font.Font(R.font.inter_display_light, FontWeight.Light)
)

/**
 * Relógio digital dentro de um círculo de vidro, com um anel âmbar que vai enchendo com os segundos.
 * O anel anda de forma contínua (só o desenho é refeito, nada da tela é recalculado).
 */
@Composable
fun RingClock(clockSize: Dp, accent: Color) {
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    val progress = remember { androidx.compose.animation.core.Animatable(LocalDateTime.now().second / 60f) }
    LaunchedEffect(Unit) {
        while (true) {
            val t = LocalDateTime.now()
            now = t
            if (t.second == 0) progress.snapTo(0f)
            launch { progress.animateTo((t.second + 1) / 60f, tween(1000, easing = LinearEasing)) }
            delay(1000L - System.currentTimeMillis() % 1000L)
        }
    }
    val dow = now.dayOfWeek.getDisplayName(java.time.format.TextStyle.SHORT, PT_BR_LOCALE).replace(".", "").uppercase(PT_BR_LOCALE)
    val mon = now.month.getDisplayName(java.time.format.TextStyle.SHORT, PT_BR_LOCALE).replace(".", "").uppercase(PT_BR_LOCALE)
    Box(
        Modifier
            .size(clockSize)
            .softGlow(GLOW, clockSize / 2, spread = 14.dp) { 0.8f }
            .clip(CircleShape)
            .background(Brush.radialGradient(listOf(Color(0x47FFF0D7), Color(0x4D5A3214))))
            .border(1.dp, Color(0x8CFFD6A0), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        // anel dos segundos
        Canvas(Modifier.fillMaxSize().graphicsLayer()) {
            val stroke = size.minDimension * 0.022f
            val inset = stroke * 1.6f
            val arcSize = Size(size.width - inset * 2, size.height - inset * 2)
            val topLeft = Offset(inset, inset)
            drawArc(Color.White.copy(alpha = 0.12f), 0f, 360f, false, topLeft, arcSize, style = Stroke(width = stroke))
            val sweep = 360f * progress.value
            // brilho por trás do anel
            drawArc(accent.copy(alpha = 0.25f), -90f, sweep, false, topLeft, arcSize, style = Stroke(width = stroke * 3.2f, cap = StrokeCap.Round))
            drawArc(accent, -90f, sweep, false, topLeft, arcSize, style = Stroke(width = stroke, cap = StrokeCap.Round))
            // pontinho na ponta
            val r = arcSize.width / 2f
            val ang = (sweep - 90f) * PI.toFloat() / 180f
            val p = Offset(center.x + r * cos(ang), center.y + r * sin(ang))
            drawCircle(accent.copy(alpha = 0.45f), radius = stroke * 2.4f, center = p)
            drawCircle(Color(0xFFFFF4DC), radius = stroke * 1.25f, center = p)
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                "%02d:%02d".format(now.hour, now.minute),
                color = Color.White,
                fontFamily = InterDisplayLight,
                fontSize = (clockSize.value * 0.29f).sp,
                lineHeight = (clockSize.value * 0.3f).sp,
                letterSpacing = (-1.5).sp,
            )
            T("${now.second.toString().padStart(2, '0')} s", 12, accent, FontWeight.Medium)
            Box(Modifier.height(5.dp))
            Text(
                "$dow · ${now.dayOfMonth} $mon",
                color = Color(0xFFFFE2B8),
                fontSize = 9.sp,
                letterSpacing = 2.sp,
            )
        }
    }
}

// ------------------------------------------------------------------ relógio "Neon âmbar"

private val MontserratLight = androidx.compose.ui.text.font.FontFamily(
    androidx.compose.ui.text.font.Font(R.font.montserrat_light, FontWeight.Light)
)
private val MontserratMedium = androidx.compose.ui.text.font.FontFamily(
    androidx.compose.ui.text.font.Font(R.font.montserrat_medium, FontWeight.Medium)
)

/** Hora em letreiro aceso: números claros com halo em camadas (cor de destaque), data espaçada embaixo. */
@Composable
fun NeonClock(accent: Color) {
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = LocalDateTime.now()
            delay(1000L - System.currentTimeMillis() % 1000L)
        }
    }
    val warm = lerp(accent, Color.White, 0.35f)
    val time = "%02d:%02d".format(now.hour, now.minute)
    val dow = now.dayOfWeek.getDisplayName(java.time.format.TextStyle.FULL, PT_BR_LOCALE)
        .substringBefore("-").uppercase(PT_BR_LOCALE)
    val mon = now.month.getDisplayName(java.time.format.TextStyle.SHORT, PT_BR_LOCALE).replace(".", "").uppercase(PT_BR_LOCALE)
    Column(horizontalAlignment = Alignment.End) {
        Box(contentAlignment = Alignment.CenterEnd) {
            // halo em camadas (do mais largo ao mais fino) + o número aceso por cima
            for ((blur, alpha) in listOf(64f to 0.75f, 32f to 0.9f, 14f to 1f)) {
                Text(
                    time,
                    fontFamily = MontserratLight,
                    fontSize = 100.sp,
                    lineHeight = 104.sp,
                    letterSpacing = 2.sp,
                    // a cor fica escondida embaixo do número aceso; só o halo aparece
                    color = accent,
                    style = androidx.compose.ui.text.TextStyle(
                        shadow = androidx.compose.ui.graphics.Shadow(accent.copy(alpha = alpha), Offset.Zero, blur)
                    ),
                )
            }
            Text(
                time,
                fontFamily = MontserratLight,
                fontSize = 100.sp,
                lineHeight = 104.sp,
                letterSpacing = 2.sp,
                color = Color(0xFFFFF4DC),
                style = androidx.compose.ui.text.TextStyle(
                    shadow = androidx.compose.ui.graphics.Shadow(Color(0xFFFFF1C8), Offset.Zero, 6f)
                ),
            )
        }
        Text(
            "$dow · ${now.dayOfMonth} $mon",
            fontFamily = MontserratMedium,
            fontSize = 14.sp,
            letterSpacing = 3.sp,
            color = warm,
            style = androidx.compose.ui.text.TextStyle(
                shadow = androidx.compose.ui.graphics.Shadow(accent.copy(alpha = 0.8f), Offset.Zero, 12f)
            ),
            modifier = Modifier.padding(end = 4.dp),
        )
    }
}

// ------------------------------------------------------------------ relógio "Flip" (cartões que viram)

private val InterDisplaySemiBold = androidx.compose.ui.text.font.FontFamily(
    androidx.compose.ui.text.font.Font(R.font.inter_display_semibold, FontWeight.SemiBold)
)

/** Relógio de cartões (hora e minuto) que viram com animação quando o número muda. */
@Composable
fun FlipClock(accent: Color) {
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = LocalDateTime.now()
            delay(1000L - System.currentTimeMillis() % 1000L)
        }
    }
    val blink by animateFloatAsState(if (now.second % 2 == 0) 1f else 0.35f, tween(400), label = "dots")
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(11.dp)) {
        FlipCard("%02d".format(now.hour))
        Column(verticalArrangement = Arrangement.spacedBy(15.dp)) {
            repeat(2) {
                Box(
                    Modifier
                        .size(8.dp)
                        .graphicsLayer { alpha = blink }
                        .softGlow(accent, 4.dp, spread = 5.dp) { 1f }
                        .clip(CircleShape)
                        .background(accent)
                )
            }
        }
        FlipCard("%02d".format(now.minute))
    }
}

private val CARD_W = 100.dp
private val CARD_H = 115.dp

/** Um cartão: a metade de cima do número antigo cai e a de baixo do novo aparece. */
@Composable
private fun FlipCard(value: String) {
    var shown by remember { mutableStateOf(value) }      // número que já está parado no cartão
    var previous by remember { mutableStateOf(value) }
    val flip = remember { androidx.compose.animation.core.Animatable(1f) }
    LaunchedEffect(value) {
        if (value != shown) {
            previous = shown
            shown = value
            flip.snapTo(0f)
            flip.animateTo(1f, tween(600, easing = androidx.compose.animation.core.FastOutSlowInEasing))
        }
    }
    val shape = RoundedCornerShape(14.dp)
    Box(
        Modifier
            .size(CARD_W, CARD_H)
            .softGlow(Color.Black, 14.dp, spread = 10.dp) { 0.9f }
            .softGlow(Color(0xFFFFB45A), 14.dp, spread = 6.dp) { 0.35f }
    ) {
        // metade de cima: número novo (atrás)
        CardHalf(shown, top = true)
        // metade de baixo: número antigo até a segunda parte da virada
        CardHalf(if (flip.value < 0.5f) previous else shown, top = false)
        // folha caindo: metade de cima do antigo (0 → -90°), depois metade de baixo do novo (90° → 0)
        if (flip.value < 1f) {
            if (flip.value < 0.5f) {
                CardHalf(
                    previous, top = true,
                    modifier = Modifier.graphicsLayer {
                        transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 0.5f)
                        rotationX = -180f * flip.value
                        cameraDistance = 12f * density
                    },
                )
            } else {
                CardHalf(
                    shown, top = false,
                    modifier = Modifier.graphicsLayer {
                        transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 0.5f)
                        rotationX = 180f * (1f - flip.value)
                        cameraDistance = 12f * density
                    },
                )
            }
        }
        // dobra no meio + dobradiças
        Box(Modifier.align(Alignment.Center).fillMaxWidth().height(1.5.dp).background(Color(0x8C000000)))
        Box(Modifier.align(Alignment.CenterStart).size(width = 4.dp, height = 8.dp).background(Color(0xFFC88A3A)))
        Box(Modifier.align(Alignment.CenterEnd).size(width = 4.dp, height = 8.dp).background(Color(0xFFC88A3A)))
        Box(Modifier.fillMaxSize().border(1.dp, Color(0x59FFD6A0), shape))
    }
}

/** Metade (de cima ou de baixo) de um cartão, recortada do cartão inteiro. */
@Composable
private fun CardHalf(value: String, top: Boolean, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier
            .size(CARD_W, CARD_H)
            .drawWithContent {
                val h = size.height / 2f
                clipRect(top = if (top) 0f else h, bottom = if (top) h else size.height) {
                    this@drawWithContent.drawContent()
                }
            }
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    0f to Color(0xFF3A2618),
                    0.497f to Color(0xFF2A1A10),
                    0.503f to Color(0xFF1B110A),
                    1f to Color(0xFF24170E),
                )
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            value,
            color = Color(0xFFFFF3E0),
            fontFamily = InterDisplaySemiBold,
            fontSize = 74.sp,
            lineHeight = 76.sp,
            letterSpacing = (-2).sp,
        )
        // reflexo suave em cima
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.07f), Color.Transparent), endY = 120f)
            )
        )
    }
}

// ------------------------------------------------------------------ data

@Composable
fun DateBlock() {
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000)
            now = LocalDateTime.now()
        }
    }
    val weekday = now.dayOfWeek.getDisplayName(java.time.format.TextStyle.FULL, PT_BR_LOCALE)
        .replaceFirstChar { it.titlecase(PT_BR_LOCALE) }
    val month = now.month.getDisplayName(java.time.format.TextStyle.FULL, PT_BR_LOCALE)
        .replaceFirstChar { it.titlecase(PT_BR_LOCALE) }
    Column(horizontalAlignment = Alignment.End) {
        T(weekday, 15, Color(0xFFFFD9A3), FontWeight.Medium)
        T("${now.dayOfMonth} de $month de ${now.year}", 23, maxLines = 1)
    }
}

// ------------------------------------------------------------------ favoritos

/**
 * Bloco de vidro tingido com a cor do app. OK rápido abre; segurar OK 2 s abre "editar favorito".
 * O tamanho no layout é fixo: o foco só aumenta o zoom do desenho (sem recalcular a tela).
 */
@Composable
fun GlassFavoriteTile(
    app: AppEntry,
    accent: Color,
    modifier: Modifier,
    onLongPress: () -> Unit,
    small: Boolean = false,
    onClick: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    var holding by remember { mutableStateOf(false) }
    var ready by remember { mutableStateOf(false) }
    val focusAnim = animateFloatAsState(
        if (focused) 1f else 0f,
        spring(dampingRatio = 0.78f, stiffness = 420f),
        label = "focus",
    )
    val holdProgress by animateFloatAsState(
        if (holding) 1f else 0f,
        if (holding) tween(2000, easing = LinearEasing) else tween(150),
        label = "hold",
    )
    val w = if (small) 94.dp else 125.dp
    val h = if (small) 68.dp else 91.dp
    val zoom = if (small) 0.1f else 0.12f
    val corner = if (small) 12.dp else 15.dp
    val shape = RoundedCornerShape(corner)
    val top = app.tint.copy(alpha = 0.72f)
    val bottom = lerp(app.tint, Color.Black, 0.6f).copy(alpha = 0.5f)
    val glass = remember(app.tint) { Brush.linearGradient(listOf(top, bottom)) }
    Box(Modifier.zIndex(if (focused) 2f else 0f)) {
        Box(
            modifier
                .size(w, h)
                .graphicsLayer {
                    val f = focusAnim.value
                    scaleX = 1f + zoom * f
                    scaleY = 1f + zoom * f
                }
                .softGlow(accent, corner, spread = 14.dp) { focusAnim.value }
                .clip(shape)
                .background(glass)
                .border(if (focused) 2.dp else 1.dp, if (focused) accent else Color.White.copy(alpha = 0.28f), shape)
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
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            val banner = app.banner
            if (!small && banner != null) {
                // arte de TV do app (logo) ocupando o bloco todo
                Image(bitmap = banner, contentDescription = app.label, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            } else if (!small) {
                Image(
                    bitmap = app.icon, contentDescription = app.label,
                    modifier = Modifier.fillMaxSize().padding(12.dp), contentScale = ContentScale.Fit,
                )
            } else {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Image(bitmap = app.icon, contentDescription = null, modifier = Modifier.size(28.dp))
                    T(app.label, 11, weight = FontWeight.Medium, maxLines = 1, modifier = Modifier.padding(horizontal = 6.dp))
                }
            }
            if (holdProgress > 0.15f || ready) {
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f)), contentAlignment = Alignment.Center) {
                    T(if (ready) "Solte para editar" else "Editar favorito…", if (small) 10 else 13, weight = FontWeight.SemiBold)
                }
                Box(Modifier.align(Alignment.BottomStart).fillMaxWidth(holdProgress).height(4.dp).background(accent))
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
            ) { T(app.label, 15, weight = FontWeight.SemiBold, maxLines = 1) }
        }
    }
}

// ------------------------------------------------------------------ bandeja

/** Ícone da bandeja: tamanho fixo; o nome aparece num balão acima quando focado. */
@Composable
fun TrayItem(
    label: String,
    tint: Color,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: @Composable () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val focusAnim = animateFloatAsState(if (focused) 1f else 0f, spring(dampingRatio = 0.7f, stiffness = 480f), label = "tray")
    val shape = RoundedCornerShape(12.dp)
    Box(Modifier.zIndex(if (focused) 2f else 0f), contentAlignment = Alignment.Center) {
        Box(
            modifier
                .size(44.dp)
                .onFocusChanged { focused = it.isFocused }
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)
                .graphicsLayer {
                    val f = focusAnim.value
                    scaleX = 1f + 0.14f * f
                    scaleY = 1f + 0.14f * f
                }
                .softGlow(accent, 12.dp, spread = 10.dp) { focusAnim.value }
                .clip(shape)
                .background(if (focused) accent.copy(alpha = 0.32f) else Color.Transparent)
                .border(1.dp, if (focused) accent else Color.Transparent, shape)
                .padding(4.dp),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(10.dp))
                    .background(Brush.linearGradient(listOf(tint.copy(alpha = 0.65f), Color(0x66281408))))
                    .border(0.5.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center,
            ) { icon() }
        }
        if (focused) {
            val balloon = RoundedCornerShape(9.dp)
            Box(
                Modifier
                    .align(Alignment.TopCenter)
                    .floatingAbove(12.dp)
                    .clip(balloon)
                    .background(Color(0xE628160A))
                    .border(1.dp, accent.copy(alpha = 0.85f), balloon)
                    .padding(horizontal = 12.dp, vertical = 5.dp)
            ) { T(label, 15, weight = FontWeight.SemiBold, maxLines = 1) }
        }
    }
}

@Composable
fun GlassTray(content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(17.dp)
    Row(
        Modifier
            .background(Brush.linearGradient(listOf(Color(0x29FFECD2), Color(0x593C220F))), shape)
            .border(1.dp, Color(0x66FFD6A0), shape)
            .padding(horizontal = 9.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) { content() }
}

/**
 * Brilho suave em volta do elemento, desenhado com algumas bordas translúcidas.
 * Bem mais leve para a GPU da Mi Box do que sombras coloridas. strength é lida só no desenho.
 */
fun Modifier.softGlow(color: Color, corner: Dp, spread: Dp = 12.dp, strength: () -> Float = { 1f }): Modifier =
    this.drawBehind {
        val k = strength()
        if (k <= 0.01f) return@drawBehind
        val sp = spread.toPx()
        val cr = corner.toPx()
        for (i in 1..4) {
            val inflate = sp * i / 4f
            drawRoundRect(
                color = color.copy(alpha = (0.2f * k * (1f - i / 5f)).coerceIn(0f, 1f)),
                topLeft = Offset(-inflate, -inflate),
                size = Size(size.width + inflate * 2, size.height + inflate * 2),
                cornerRadius = CornerRadius(cr + inflate),
                style = Stroke(width = sp / 4f + 1f),
            )
        }
    }

/**
 * Desenha o elemento acima do seu lugar, centralizado, sem ocupar espaço no layout
 * (assim os vizinhos não se mexem).
 */
fun Modifier.floatingAbove(gap: Dp): Modifier = this.layout { measurable, _ ->
    val p = measurable.measure(Constraints())
    val g = gap.roundToPx()
    layout(0, 0) { p.place(-p.width / 2, -p.height - g) }
}

/** Igual ao floatingAbove, mas abaixo do elemento. */
fun Modifier.floatingBelow(gap: Dp): Modifier = this.layout { measurable, _ ->
    val p = measurable.measure(Constraints())
    val g = gap.roundToPx()
    layout(0, 0) { p.place(-p.width / 2, g) }
}

// ------------------------------------------------------------------ barra lateral

@Composable
fun SideItem(
    label: String,
    accent: Color,
    active: Boolean = false,
    badge: Boolean = false,
    rightTarget: FocusRequester? = null,
    onClick: () -> Unit,
    icon: @Composable (Color) -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val focusAnim = animateFloatAsState(if (focused) 1f else 0f, spring(dampingRatio = 0.8f, stiffness = 520f), label = "side")
    val shape = RoundedCornerShape(11.dp)
    Box(Modifier.zIndex(if (focused) 2f else 0f)) {
        Box(
            Modifier
                .size(34.dp)
                // seta ▶ vai direto para o conteúdo, de qualquer ícone
                .focusProperties { if (rightTarget != null) right = rightTarget }
                .onFocusChanged { focused = it.isFocused }
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)
                .graphicsLayer {
                    val f = focusAnim.value
                    scaleX = 1f + 0.08f * f
                    scaleY = 1f + 0.08f * f
                }
                .softGlow(accent, 11.dp, spread = 9.dp) { focusAnim.value }
                .clip(shape)
                .background(
                    when {
                        focused -> accent.copy(alpha = 0.45f)
                        active -> Color(0x2EFFECD2)
                        else -> Color.Transparent
                    }
                )
                .border(
                    1.dp,
                    when {
                        focused -> accent
                        active -> Color(0x73FFD6A0)
                        else -> Color.Transparent
                    },
                    shape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            icon(Color.White)
            if (badge) {
                Box(
                    Modifier.align(Alignment.TopEnd).padding(4.dp).size(7.dp).clip(CircleShape)
                        .background(Color(0xFFFF8A65))
                )
            }
        }
        if (focused) {
            val balloon = RoundedCornerShape(8.dp)
            Box(
                Modifier
                    .align(Alignment.CenterStart)
                    .offset(x = 44.dp)
                    .wrapContentWidth(align = Alignment.Start, unbounded = true)
                    .clip(balloon)
                    .background(Color(0xE628160A))
                    .border(1.dp, accent.copy(alpha = 0.8f), balloon)
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            ) { T(label, 12, weight = FontWeight.Medium, maxLines = 1) }
        }
    }
}

@Composable
fun GlassSideBar(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier
            .fillMaxHeight()
            .width(52.dp)
            .background(Brush.verticalGradient(listOf(Color(0x29FFECD2), Color(0x47462812))))
            .drawBehind {
                drawLine(Color(0x73FFD6A0), Offset(size.width, 0f), Offset(size.width, size.height), strokeWidth = 1.dp.toPx())
            }
            .padding(vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(11.dp),
    ) { content() }
}

// ------------------------------------------------------------------ ícones

@Composable
fun HomeGlyph(c: Color) {
    Canvas(Modifier.size(18.dp)) {
        val s = size.width
        val p = Path().apply {
            moveTo(s * 0.12f, s * 0.46f)
            lineTo(s * 0.5f, s * 0.14f)
            lineTo(s * 0.88f, s * 0.46f)
            lineTo(s * 0.88f, s * 0.88f)
            lineTo(s * 0.62f, s * 0.88f)
            lineTo(s * 0.62f, s * 0.62f)
            lineTo(s * 0.38f, s * 0.62f)
            lineTo(s * 0.38f, s * 0.88f)
            lineTo(s * 0.12f, s * 0.88f)
            close()
        }
        drawPath(p, c, style = Stroke(width = s * 0.08f, join = StrokeJoin.Round))
    }
}

@Composable
fun WifiGlyph(c: Color, bars: Int) {
    Canvas(Modifier.size(18.dp)) {
        val s = size.width
        val shown = if (bars < 0) 4 else bars
        val center = Offset(s * 0.5f, s * 0.86f)
        listOf(0.28f, 0.52f, 0.76f).forEachIndexed { i, rr ->
            val radius = s * rr
            drawArc(
                color = if (shown >= i + 2) c else c.copy(alpha = 0.3f),
                startAngle = 225f,
                sweepAngle = 90f,
                useCenter = false,
                topLeft = Offset(center.x - radius, center.y - radius),
                size = Size(radius * 2, radius * 2),
                style = Stroke(width = s * 0.08f, cap = StrokeCap.Round),
            )
        }
        drawCircle(if (shown >= 1) c else c.copy(alpha = 0.3f), radius = s * 0.07f, center = center)
    }
}

@Composable
fun StarGlyph(c: Color) {
    Canvas(Modifier.size(18.dp)) {
        val s = size.width
        val cx = s / 2f
        val cy = s * 0.53f
        val p = Path()
        for (i in 0 until 10) {
            val r = if (i % 2 == 0) s * 0.46f else s * 0.2f
            val a = (-90f + i * 36f) * PI.toFloat() / 180f
            val x = cx + r * cos(a)
            val y = cy + r * sin(a)
            if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
        }
        p.close()
        drawPath(p, c, style = Stroke(width = s * 0.08f, join = StrokeJoin.Round))
    }
}

@Composable
fun AllAppsGlyph(c: Color) {
    Canvas(Modifier.size(18.dp)) {
        val s = size.width
        val q = s * 0.22f
        for (row in 0..2) for (col in 0..2) {
            drawRoundRect(c, Offset(s * (0.04f + col * 0.35f), s * (0.04f + row * 0.35f)), Size(q, q), CornerRadius(s * 0.05f))
        }
    }
}
