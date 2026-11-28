package com.techlauncher.tv

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    private val resumeTick = mutableIntStateOf(0)
    private lateinit var state: UiState

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = Prefs(this)
        state = UiState(prefs)
        if (prefs.dimLevel > 0 || prefs.warmLevel > 0) FilterService.apply(this)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                LauncherApp(state, resumeTick.intValue)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        resumeTick.intValue++
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        // Botão Home pressionado com o launcher aberto: volta para a tela inicial
        if (::state.isInitialized) state.screen = Screen.HOME
    }
}

@Composable
fun LauncherApp(state: UiState, resumeTick: Int) {
    val ctx = LocalContext.current

    // Recarrega a lista de apps sempre que o launcher volta para a frente
    LaunchedEffect(resumeTick) {
        val list = withContext(Dispatchers.IO) { AppRepository.load(ctx.applicationContext) }
        state.apps = list
        if (!state.prefs.favoritesInitialized && list.isNotEmpty()) {
            state.updateFavorites(AppRepository.defaultFavorites(list))
            state.prefs.favoritesInitialized = true
        }
    }

    var weather by remember { mutableStateOf<Weather?>(null) }
    LaunchedEffect(state.city) {
        while (true) {
            val w = withContext(Dispatchers.IO) { WeatherApi.fetch(state.city) }
            if (w != null) weather = w
            delay(if (w != null) 30 * 60 * 1000L else 60 * 1000L)
        }
    }

    // No launcher o "voltar" nunca fecha o app: só volta para a tela inicial
    BackHandler(enabled = true) { state.screen = Screen.HOME }

    Box(Modifier.fillMaxSize().background(Color(0xFF04060C))) {
        TechBackground(state.accent)
        when (state.screen) {
            Screen.REPLACE_FAVORITE -> ReplaceFavoriteScreen(state)
            Screen.REMOTE -> RemotePanel(state)
            Screen.HOME -> HomeScreen(state, weather)
            Screen.ALL_APPS -> AllAppsScreen(state)
            Screen.OPTIMIZE -> OptimizePanel(state)
            Screen.DISPLAY -> DisplayPanel(state)
            Screen.SETTINGS -> SettingsPanel(state)
        }
    }
}
