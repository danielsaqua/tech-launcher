package com.techlauncher.tv

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

private val WS_SOFT = Color.White.copy(alpha = 0.72f)
private val WS_LOCALE: Locale = Locale("pt", "BR")

/** Clima expandido: agora, próximas 12 horas e próximos 7 dias. */
@Composable
fun WeatherScreen(state: UiState, w: Weather?) {
    val accent = state.accent
    val back = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        delay(120)
        runCatching { back.requestFocus() }
    }
    val shape = RoundedCornerShape(22.dp)
    Box(
        Modifier.fillMaxSize().background(Color(0x99140A04)).padding(horizontal = 48.dp, vertical = 28.dp)
    ) {
        Column(
            Modifier.fillMaxSize().clip(shape).background(Color(0xEB24140A)).border(1.dp, GLASS_BORDER, shape).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column {
                    T("Clima", 26, weight = FontWeight.SemiBold)
                    T(w?.city ?: "Carregando…", 13, WS_SOFT)
                }
                TvButton("Voltar", accent, Modifier.focusRequester(back)) { state.screen = Screen.HOME }
            }
            if (w == null) {
                T("Ainda carregando o clima…", 15, WS_SOFT)
                return@Column
            }
            Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                // ------------------------------------------------ agora
                Column(Modifier.width(260.dp).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    WeatherGlyph(w.code, Modifier.size(width = 150.dp, height = 110.dp))
                    Text("${w.temp}°", color = Color.White, fontSize = 64.sp, lineHeight = 66.sp)
                    T(WeatherApi.describe(w.code), 16, weight = FontWeight.Medium)
                    Box(Modifier.height(4.dp))
                    T("Sensação de ${w.feels}°", 13, WS_SOFT)
                    T("Umidade ${w.humidity}%", 13, WS_SOFT)
                    T("Vento ${w.wind} km/h", 13, WS_SOFT)
                    T("Nascer do sol ${hm(w.sunriseMin)} · Pôr do sol ${hm(w.sunsetMin)}", 13, Color(0xFFFFD9A3))
                }
                Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    // ------------------------------------------------ próximas horas
                    T("Próximas horas", 15, Color(0xFFFFD9A3), FontWeight.SemiBold)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        w.hours.take(12).forEachIndexed { i, h ->
                            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                T(if (i == 0) "Agora" else h.hour, 11, WS_SOFT)
                                WeatherGlyph(h.code, Modifier.size(28.dp))
                                T("${h.temp}°", 14, weight = FontWeight.Medium)
                                T(if (h.rain > 0) "${h.rain}%" else " ", 10, Color(0xFF7FD8FF))
                            }
                        }
                    }
                    Line()
                    // ------------------------------------------------ próximos dias
                    T("Próximos dias", 15, Color(0xFFFFD9A3), FontWeight.SemiBold)
                    val lo = w.days.take(5).minOfOrNull { it.min } ?: 0
                    val hi = w.days.take(5).maxOfOrNull { it.max } ?: 1
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        w.days.take(5).forEachIndexed { i, d -> DayRow(d, i, lo, hi, accent) }
                    }
                }
            }
        }
    }
}

@Composable
private fun DayRow(d: DayForecast, index: Int, lo: Int, hi: Int, accent: Color) {
    val name = when (index) {
        0 -> "Hoje"
        1 -> "Amanhã"
        else -> d.date.dayOfWeek.getDisplayName(TextStyle.SHORT, WS_LOCALE).replace(".", "")
            .replaceFirstChar { it.titlecase(WS_LOCALE) }
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        T(name, 14, weight = FontWeight.Medium, modifier = Modifier.width(70.dp), maxLines = 1)
        WeatherGlyph(d.code, Modifier.size(26.dp))
        T(if (d.rain > 0) "${d.rain}%" else "", 11, Color(0xFF7FD8FF), modifier = Modifier.width(36.dp))
        T("${d.min}°", 13, WS_SOFT, modifier = Modifier.width(34.dp))
        // barra mínima–máxima da semana
        val span = (hi - lo).coerceAtLeast(1).toFloat()
        Box(Modifier.weight(1f).height(8.dp).clip(RoundedCornerShape(4.dp)).background(Color.White.copy(alpha = 0.1f))) {
            Row(Modifier.fillMaxSize()) {
                val start = ((d.min - lo) / span).coerceIn(0f, 1f)
                val end = ((d.max - lo) / span).coerceIn(start + 0.02f, 1f)
                if (start > 0f) Box(Modifier.weight(start).fillMaxHeight())
                Box(
                    Modifier.weight(end - start).fillMaxHeight().clip(RoundedCornerShape(4.dp))
                        .background(Brush.horizontalGradient(listOf(Color(0xFF7FD8FF), accent, Color(0xFFFF8A4C))))
                )
                if (end < 1f) Box(Modifier.weight(1f - end).fillMaxHeight())
            }
        }
        T("${d.max}°", 13, weight = FontWeight.SemiBold, modifier = Modifier.width(34.dp))
    }
}

private fun hm(min: Int) = String.format(WS_LOCALE, "%02d:%02d", min / 60, min % 60)

@Suppress("unused")
private fun today() = LocalDate.now()
