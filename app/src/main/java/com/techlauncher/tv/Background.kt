package com.techlauncher.tv

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

// Coordenadas desenhadas numa tela de referência 1920x1080 e escaladas
private val TRACES = listOf(
    floatArrayOf(1920f, 120f, 1660f, 120f, 1620f, 160f, 1380f, 160f, 1340f, 200f, 1180f, 200f),
    floatArrayOf(1920f, 210f, 1720f, 210f, 1680f, 250f, 1500f, 250f, 1460f, 290f, 1300f, 290f, 1270f, 320f),
    floatArrayOf(1920f, 330f, 1780f, 330f, 1740f, 370f, 1560f, 370f),
    floatArrayOf(0f, 420f, 180f, 420f, 220f, 460f, 420f, 460f, 460f, 500f, 600f, 500f),
    floatArrayOf(0f, 520f, 120f, 520f, 160f, 560f, 340f, 560f),
    floatArrayOf(760f, 0f, 760f, 60f, 800f, 100f, 800f, 170f),
)
private val NODES = listOf(1180f to 200f, 1270f to 320f, 1560f to 370f, 600f to 500f, 340f to 560f, 800f to 170f)
private val FLOOR_X = listOf(-1200f, -600f, -120f, 300f, 660f, 960f, 1260f, 1620f, 2040f, 2520f, 3120f)
private val FLOOR_Y = listOf(712f, 742f, 784f, 842f, 924f, 1040f)
private val PURPLE = Color(0xFF7A3CFF)

@Composable
fun TechBackground(accent: Color, animate: Boolean) {
    if (animate) {
        val t = rememberInfiniteTransition(label = "bg")
        val flow = t.animateFloat(
            0f, 1f, infiniteRepeatable(tween(7000, easing = LinearEasing)), label = "flow"
        )
        val breathe = t.animateFloat(
            0.55f, 1f, infiniteRepeatable(tween(4000, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "breathe"
        )
        val drift = t.animateFloat(
            -1f, 1f, infiniteRepeatable(tween(7000, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "drift"
        )
        BackgroundCanvas(accent, { flow.value }, { breathe.value }, { drift.value })
    } else {
        BackgroundCanvas(accent, { 0.3f }, { 0.8f }, { 0f })
    }
}

@Composable
private fun BackgroundCanvas(
    accent: Color,
    flow: () -> Float,
    breathe: () -> Float,
    drift: () -> Float,
) {
    Spacer(
        Modifier
            .fillMaxSize()
            .drawWithCache {
                val sx = size.width / 1920f
                val sy = size.height / 1080f
                fun p(x: Float, y: Float) = Offset(x * sx, y * sy)

                val traces = TRACES.map { pts ->
                    Path().apply {
                        moveTo(pts[0] * sx, pts[1] * sy)
                        var i = 2
                        while (i < pts.size) {
                            lineTo(pts[i] * sx, pts[i + 1] * sy)
                            i += 2
                        }
                    }
                }
                val measures = traces.map { path -> PathMeasure().apply { setPath(path, false) } }
                val segment = Path()

                val dots = ArrayList<Offset>()
                val step = 36f * sx
                var y = 2f * sx
                while (y < size.height) {
                    var x = 2f * sx
                    while (x < size.width) {
                        dots += Offset(x, y)
                        x += step
                    }
                    y += step
                }

                val horizon = 690f * sy
                val vanishing = p(960f, 690f)
                val floorBrush = Brush.verticalGradient(
                    listOf(accent.copy(alpha = 0f), accent.copy(alpha = 0.35f)),
                    startY = horizon, endY = size.height,
                )
                val shade = Brush.verticalGradient(
                    0f to Color(0x3304060C),
                    0.45f to Color.Transparent,
                    1f to Color(0xCC04060C),
                )
                val bright = lerp(accent, Color.White, 0.5f)
                val pulseLen = 60f * sx

                onDrawBehind {
                    drawRect(Color(0xFF04060C))
                    drawPoints(dots, PointMode.Points, accent.copy(alpha = 0.13f), strokeWidth = 2.6f * sx, cap = StrokeCap.Round)

                    // brilhos suaves
                    val b = breathe()
                    val c1 = p(1500f, 260f)
                    drawCircle(
                        Brush.radialGradient(listOf(accent.copy(alpha = 0.42f * b), Color.Transparent), center = c1, radius = 620f * sx),
                        radius = 620f * sx, center = c1,
                    )
                    val c2 = p(300f, 820f + drift() * 14f)
                    drawCircle(
                        Brush.radialGradient(listOf(PURPLE.copy(alpha = 0.38f), Color.Transparent), center = c2, radius = 560f * sx),
                        radius = 560f * sx, center = c2,
                    )

                    // piso em perspectiva
                    for (x in FLOOR_X) drawLine(floorBrush, vanishing, Offset(x * sx, size.height), strokeWidth = 1.2f * sx)
                    for (yy in FLOOR_Y) drawLine(floorBrush, Offset(0f, yy * sy), Offset(size.width, yy * sy), strokeWidth = 1.2f * sx)
                    drawLine(accent.copy(alpha = 0.5f), Offset(0f, horizon), Offset(size.width, horizon), strokeWidth = 1.5f * sx)

                    // trilhas de circuito + pulsos de luz
                    for (path in traces) {
                        drawPath(path, accent.copy(alpha = 0.22f), style = Stroke(width = 2f * sx, join = StrokeJoin.Round))
                    }
                    val f = flow()
                    measures.forEachIndexed { i, m ->
                        val len = m.length
                        val pos = ((f + i * 0.37f) % 1f) * (len + pulseLen) - pulseLen
                        segment.reset()
                        if (m.getSegment(max(0f, pos), min(len, pos + pulseLen), segment, true)) {
                            drawPath(segment, bright, style = Stroke(width = 2.4f * sx, cap = StrokeCap.Round))
                        }
                    }
                    NODES.forEachIndexed { i, (x, yy) ->
                        val a = 0.25f + 0.75f * (0.5f + 0.5f * sin(f * 2f * PI.toFloat() * 2f + i))
                        drawCircle(bright.copy(alpha = a), radius = 5f * sx, center = p(x, yy))
                    }

                    drawRect(shade)
                }
            }
    )
}
