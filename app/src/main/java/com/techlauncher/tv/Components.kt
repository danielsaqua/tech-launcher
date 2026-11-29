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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

val INK = Color(0xFF04121C)

@Composable
fun T(
    text: String,
    size: Int = 13,
    color: Color = Color.White,
    weight: FontWeight = FontWeight.Normal,
    mono: Boolean = false,
    maxLines: Int = Int.MAX_VALUE,
    modifier: Modifier = Modifier,
) {
    Text(
        text,
        modifier = modifier,
        color = color,
        fontSize = size.sp,
        fontWeight = weight,
        fontFamily = if (mono) FontFamily.Monospace else FontFamily.Default,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
fun Line() {
    Box(Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = 0.1f)))
}

/** Botão padrão para controle remoto: acende na cor de destaque quando focado. */
@Composable
fun TvButton(
    text: String,
    accent: Color,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    onClick: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (focused) 1.05f else 1f, tween(180), label = "tvb")
    val shape = RoundedCornerShape(10.dp)
    val bg = when {
        focused -> accent
        selected -> accent.copy(alpha = 0.3f)
        else -> Color.White.copy(alpha = 0.08f)
    }
    Box(
        modifier
            .onFocusChanged { focused = it.isFocused }
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(shape)
            .background(bg)
            .border(1.dp, if (selected) accent else Color.White.copy(alpha = 0.12f), shape)
            .padding(horizontal = 14.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center,
    ) {
        T(text, 13, if (focused) INK else Color.White, FontWeight.Medium, maxLines = 1)
    }
}

@Composable
fun PillButton(label: String, accent: Color, onClick: () -> Unit, icon: @Composable (Color) -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (focused) 1.08f else 1f, spring(dampingRatio = 0.6f, stiffness = 500f), label = "pill")
    val fg = if (focused) INK else Color.White
    val shape = RoundedCornerShape(50)
    Row(
        Modifier
            .onFocusChanged { focused = it.isFocused }
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(shape)
            .background(if (focused) accent else Color.White.copy(alpha = 0.08f))
            .border(1.dp, accent.copy(alpha = 0.3f), shape)
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        icon(fg)
        T(label, 12, fg, FontWeight.Medium, maxLines = 1)
    }
}

/**
 * Bloco grande dos favoritos: cresce e brilha quando focado.
 * OK rápido abre o app; segurar OK por 2 segundos chama onLongPress (trocar favorito).
 */
@Composable
fun FavoriteTile(
    app: AppEntry,
    accent: Color,
    modifier: Modifier,
    onLongPress: () -> Unit,
    onClick: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    var holding by remember { mutableStateOf(false) }
    var ready by remember { mutableStateOf(false) }
    val anim = tween<androidx.compose.ui.unit.Dp>(320, easing = FastOutSlowInEasing)
    val w by animateDpAsState(if (focused) 165.dp else 124.dp, anim, label = "w")
    val h by animateDpAsState(if (focused) 103.dp else 78.dp, anim, label = "h")
    val tileAlpha by animateFloatAsState(if (focused) 1f else 0.82f, tween(320), label = "a")
    // barra que enche durante os 2 segundos segurando OK
    val holdProgress by animateFloatAsState(
        if (holding) 1f else 0f,
        if (holding) tween(LONG_PRESS_MS.toInt(), easing = LinearEasing) else tween(150),
        label = "hold",
    )
    val shape = RoundedCornerShape(15.dp)
    Box(
        modifier
            .size(w, h)
            .shadow(if (focused) 22.dp else 6.dp, shape, ambientColor = accent, spotColor = accent)
            .clip(shape)
            .background(Brush.linearGradient(listOf(Color(0xFF16233D), Color(0xFF0A1020))))
            .border(if (focused) 2.dp else 1.dp, if (focused) Color.White else Color.White.copy(alpha = 0.16f), shape)
            .graphicsLayer { alpha = tileAlpha }
            .onFocusChanged {
                focused = it.isFocused
                if (!it.isFocused) { holding = false; ready = false }
            }
            .onPreviewKeyEvent { ev ->
                if (!isOkKey(ev.key)) return@onPreviewKeyEvent false
                val native = ev.nativeKeyEvent
                val held = native.eventTime - native.downTime
                when (ev.type) {
                    KeyEventType.KeyDown -> {
                        if (native.repeatCount == 0) { holding = true; ready = false }
                        // Passou dos 2 s: só avisa. A troca acontece quando soltar o botão,
                        // para o "soltar" não cair no primeiro app da próxima tela.
                        if (held >= LONG_PRESS_MS) ready = true
                    }
                    KeyEventType.KeyUp -> {
                        val longPress = ready || held >= LONG_PRESS_MS
                        holding = false
                        ready = false
                        if (longPress) onLongPress() else onClick()
                    }
                }
                true
            }
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick),
    ) {
        val banner = app.banner
        if (banner != null) {
            Image(bitmap = banner, contentDescription = app.label, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        } else {
            Column(
                Modifier.fillMaxSize().padding(12.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Image(bitmap = app.icon, contentDescription = null, modifier = Modifier.size(30.dp))
                T(app.label, 15, weight = FontWeight.SemiBold, maxLines = 1)
            }
        }
        if (holdProgress > 0.15f || ready) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.55f)),
                contentAlignment = Alignment.Center,
            ) {
                T(if (ready) "Solte para trocar" else "Trocar favorito…", 13, weight = FontWeight.SemiBold)
            }
            Box(
                Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth(holdProgress)
                    .height(5.dp)
                    .background(accent)
            )
        }
    }
}

private const val LONG_PRESS_MS = 2000L

private fun isOkKey(key: Key): Boolean =
    key == Key.DirectionCenter || key == Key.Enter || key == Key.NumPadEnter

/** Ícone da barra inferior: quando focado vira uma pílula com o nome do app legível. */
@Composable
fun DockItem(label: String, accent: Color, onClick: () -> Unit, icon: @Composable () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(14.dp)
    Row(
        Modifier
            .onFocusChanged { focused = it.isFocused }
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)
            .animateContentSize(spring(dampingRatio = 0.8f, stiffness = 500f))
            .clip(shape)
            .background(if (focused) accent.copy(alpha = 0.28f) else Color.Transparent)
            .border(2.dp, if (focused) Color.White else Color.Transparent, shape)
            .padding(horizontal = 6.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            Modifier
                .size(42.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color.White.copy(alpha = 0.08f)),
            contentAlignment = Alignment.Center,
        ) { icon() }
        if (focused) {
            T(
                label, 16, Color.White, FontWeight.SemiBold, maxLines = 1,
                modifier = Modifier.padding(end = 8.dp).widthIn(max = 200.dp),
            )
        }
    }
}

@Composable
fun Stepper(
    label: String,
    value: Int,
    max: Int,
    step: Int,
    accent: Color,
    minusModifier: Modifier = Modifier,
    onChange: (Int) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            T(label, 14)
            T("$value%", 14, accent, FontWeight.SemiBold)
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            TvButton("−", accent, minusModifier) { onChange((value - step).coerceAtLeast(0)) }
            Box(
                Modifier
                    .weight(1f)
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color.White.copy(alpha = 0.1f))
            ) {
                Box(
                    Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(value.toFloat() / max)
                        .background(accent)
                )
            }
            TvButton("+", accent) { onChange((value + step).coerceAtMost(max)) }
        }
    }
}

@Composable
fun ColorDot(color: Color, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    Box(
        modifier
            .size(38.dp)
            .onFocusChanged { focused = it.isFocused }
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)
            .border(
                if (focused) 3.dp else 2.dp,
                when {
                    focused -> Color.White
                    selected -> color
                    else -> Color.Transparent
                },
                CircleShape,
            )
            .padding(5.dp)
            .clip(CircleShape)
            .background(color)
    )
}

// ---------- ícones desenhados ----------

@Composable
fun BoltGlyph(c: Color) {
    Canvas(Modifier.size(14.dp)) {
        val w = size.width
        val path = Path().apply {
            moveTo(w * 0.6f, 0f)
            lineTo(w * 0.15f, w * 0.58f)
            lineTo(w * 0.48f, w * 0.58f)
            lineTo(w * 0.4f, w)
            lineTo(w * 0.85f, w * 0.4f)
            lineTo(w * 0.52f, w * 0.4f)
            close()
        }
        drawPath(path, c)
    }
}

@Composable
fun SunGlyph(c: Color) {
    Canvas(Modifier.size(14.dp)) {
        val r = size.minDimension / 2f
        drawCircle(c, radius = r * 0.42f)
        for (i in 0 until 8) {
            val a = i * PI.toFloat() / 4f
            val dir = Offset(cos(a), sin(a))
            drawLine(c, center + dir * (r * 0.68f), center + dir * r, strokeWidth = r * 0.18f, cap = StrokeCap.Round)
        }
    }
}

@Composable
fun GearGlyph(c: Color) {
    Canvas(Modifier.size(14.dp)) {
        val r = size.minDimension / 2f
        for (i in 0 until 8) {
            val a = i * PI.toFloat() / 4f
            val dir = Offset(cos(a), sin(a))
            drawLine(c, center + dir * (r * 0.5f), center + dir * r, strokeWidth = r * 0.34f, cap = StrokeCap.Round)
        }
        drawCircle(c, radius = r * 0.62f)
        drawCircle(Color.Black.copy(alpha = 0.55f), radius = r * 0.26f)
    }
}

/** Barras de sinal do Wi-Fi (ou um "cabo" se for rede cabeada). */
@Composable
fun NetGlyph(c: Color, bars: Int, cable: Boolean) {
    Canvas(Modifier.size(14.dp)) {
        val s = size.width
        if (cable) {
            drawRoundRect(c, Offset(s * 0.2f, s * 0.15f), Size(s * 0.6f, s * 0.45f), CornerRadius(s * 0.08f))
            drawLine(c, Offset(s * 0.5f, s * 0.6f), Offset(s * 0.5f, s), strokeWidth = s * 0.14f)
        } else {
            val shown = if (bars < 0) 4 else bars
            for (i in 0 until 4) {
                val h = s * (0.3f + 0.7f * (i + 1) / 4f)
                drawRoundRect(
                    if (i < shown) c else c.copy(alpha = 0.3f),
                    Offset(s * (0.04f + i * 0.25f), s - h),
                    Size(s * 0.18f, h),
                    CornerRadius(s * 0.05f),
                )
            }
        }
    }
}

@Composable
fun GridGlyph(c: Color) {
    Canvas(Modifier.size(18.dp)) {
        val s = size.width
        val q = s * 0.4f
        listOf(0f to 0f, 0.6f to 0f, 0f to 0.6f, 0.6f to 0.6f).forEach { (x, y) ->
            drawRoundRect(c, Offset(x * s, y * s), Size(q, q), CornerRadius(s * 0.1f))
        }
    }
}

@Composable
fun WeatherGlyph(code: Int, modifier: Modifier) {
    Canvas(modifier) {
        val s = size.minDimension
        val cloud = code >= 1
        val rain = code in 51..67 || code in 80..82 || code in 95..99
        if (code <= 2) {
            val sc = if (cloud) Offset(size.width * 0.58f, s * 0.36f) else center
            drawCircle(
                Brush.radialGradient(listOf(Color(0xB3FFCF6A), Color(0x00FFCF6A)), center = sc, radius = s * 0.42f),
                radius = s * 0.42f, center = sc,
            )
            drawCircle(
                Brush.radialGradient(
                    listOf(Color(0xFFFFF3B0), Color(0xFFFFC23D), Color(0xFFE88A12)),
                    center = sc - Offset(s * 0.06f, s * 0.06f), radius = s * 0.3f,
                ),
                radius = s * 0.24f, center = sc,
            )
        }
        if (cloud) {
            val c = Brush.verticalGradient(listOf(Color.White, Color(0xFFD9DDE6)), startY = s * 0.35f, endY = s * 0.9f)
            val ox = size.width * 0.5f - s * 0.5f
            drawCircle(c, s * 0.19f, Offset(ox + s * 0.36f, s * 0.66f))
            drawCircle(c, s * 0.22f, Offset(ox + s * 0.56f, s * 0.58f))
            drawCircle(c, s * 0.16f, Offset(ox + s * 0.76f, s * 0.68f))
            drawRoundRect(c, Offset(ox + s * 0.14f, s * 0.66f), Size(s * 0.78f, s * 0.2f), CornerRadius(s * 0.1f))
        }
        if (rain) {
            for (i in 0..2) {
                drawLine(
                    Color(0xFF7FD8FF),
                    Offset(s * (0.36f + i * 0.14f), s * 0.82f),
                    Offset(s * (0.32f + i * 0.14f), s * 0.95f),
                    strokeWidth = s * 0.035f, cap = StrokeCap.Round,
                )
            }
        }
    }
}
