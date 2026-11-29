package com.techlauncher.tv

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.random.Random

/** Modo relógio: tela escura com relógio e clima que muda de lugar devagar (protege a tela). */
@Composable
fun ClockSaver(state: UiState, weather: Weather?) {
    val ptBr = Locale("pt", "BR")
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    var target by remember { mutableStateOf(0 to 0) }
    LaunchedEffect(Unit) {
        var ticks = 0
        while (true) {
            now = LocalDateTime.now()
            if (ticks % 60 == 0) target = Random.nextInt(-220, 220) to Random.nextInt(-120, 120)
            ticks++
            delay(1000L - System.currentTimeMillis() % 1000L)
        }
    }
    val ox by animateDpAsState(target.first.dp, tween(4000), label = "ox")
    val oy by animateDpAsState(target.second.dp, tween(4000), label = "oy")

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        WallpaperLayer(state, dimmed = true)
        Column(
            Modifier.align(Alignment.Center).offset(ox, oy),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                now.format(DateTimeFormatter.ofPattern("HH:mm")),
                color = Color.White.copy(alpha = 0.92f),
                fontSize = 120.sp,
                lineHeight = 122.sp,
                fontWeight = FontWeight.ExtraLight,
                letterSpacing = (-4).sp,
            )
            T(
                now.format(DateTimeFormatter.ofPattern("EEEE, d 'de' MMMM", ptBr)).replaceFirstChar { it.titlecase(ptBr) },
                18, Color.White.copy(alpha = 0.75f),
            )
            if (weather != null) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    WeatherGlyph(weather.code, Modifier.size(40.dp))
                    T("${weather.temp}°  ·  ${WeatherApi.describe(weather.code)}", 18, Color.White.copy(alpha = 0.8f))
                }
            }
        }
    }
}
