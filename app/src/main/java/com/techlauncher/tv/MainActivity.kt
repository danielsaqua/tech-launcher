package com.techlauncher.tv

import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.tween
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
    companion object {
        const val EXTRA_SCREEN = "screen"
    }

    private val resumeTick = mutableIntStateOf(0)
    private lateinit var state: UiState
    private val backupHandler = android.os.Handler(android.os.Looper.getMainLooper())
    private val backupRunnable = Runnable {
        val app = applicationContext
        Thread { if (Backup.isChecked(app)) Backup.save(app) }.start()
    }
    // Backup automático: grava 3 s depois de qualquer mudança nos ajustes
    private val prefsListener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
        backupHandler.removeCallbacks(backupRunnable)
        backupHandler.postDelayed(backupRunnable, 3000)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = Prefs(this)
        state = UiState(prefs)
        intent?.getStringExtra(EXTRA_SCREEN)?.let { w ->
            Screen.values().firstOrNull { it.name == w }?.let { state.screen = it }
        }
        if (prefs.dimLevel > 0 || prefs.warmLevel > 0) FilterService.apply(this)
        getSharedPreferences(Backup.PREFS_NAME, MODE_PRIVATE).registerOnSharedPreferenceChangeListener(prefsListener)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                LauncherApp(state, resumeTick.intValue)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Liga o mapeamento dos botões sozinho e restaura o backup após uma reinstalação
        val appCtx = applicationContext
        Thread { AutoSetup.ensureAccessibility(appCtx) }.start()
        if (Backup.autoRestoreIfFresh(this)) {
            recreate()
            return
        }
        state.resumed = true
        state.lastInput = SystemClock.uptimeMillis()
        state.refreshSleepAt()
        resumeTick.intValue++
    }

    override fun onDestroy() {
        getSharedPreferences(Backup.PREFS_NAME, MODE_PRIVATE).unregisterOnSharedPreferenceChangeListener(prefsListener)
        super.onDestroy()
    }

    override fun onPause() {
        state.resumed = false
        state.saverActive = false
        super.onPause()
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (::state.isInitialized) {
            state.lastInput = SystemClock.uptimeMillis()
            if (state.saverActive) {
                // Qualquer botão só fecha o modo relógio
                if (event.action == KeyEvent.ACTION_UP) state.saverActive = false
                return true
            }
        }
        return super.dispatchKeyEvent(event)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        // Botão Home pressionado com o launcher aberto: volta para a tela inicial
        if (::state.isInitialized) {
            state.saverActive = false
            val wanted = intent.getStringExtra(EXTRA_SCREEN)
            state.screen = Screen.values().firstOrNull { it.name == wanted } ?: Screen.HOME
        }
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
            if (w != null) {
                weather = w
                state.prefs.sunriseMin = w.sunriseMin
                state.prefs.sunsetMin = w.sunsetMin
            }
            delay(if (w != null) 30 * 60 * 1000L else 60 * 1000L)
        }
    }

    // Procura atualização no GitHub ao abrir e a cada 12 horas
    LaunchedEffect(state.repo) {
        while (true) {
            val r = withContext(Dispatchers.IO) { Updater.check(ctx, state.repo) }
            if (r is UpdateResult.Available) state.update = r.info
            delay(12 * 60 * 60 * 1000L)
        }
    }

    // Logo depois do comando de configuração: liga o controle e restaura o backup, sem precisar reabrir
    LaunchedEffect(Unit) {
        while (true) {
            delay(5000)
            withContext(Dispatchers.IO) { AutoSetup.ensureAccessibility(ctx) }
            val restored = withContext(Dispatchers.IO) { Backup.autoRestoreIfFresh(ctx) }
            if (restored) (ctx as? android.app.Activity)?.recreate()
        }
    }

    // Favoritos mudados pelo celular
    val favTick = RemoteEvents.favoritesTick.intValue
    LaunchedEffect(favTick) { if (favTick > 0) state.reloadFavorites() }

    // Foto enviada pelo celular vira o papel de parede
    val sentWallpaper = RemoteEvents.wallpaper.value
    LaunchedEffect(sentWallpaper) {
        if (sentWallpaper != null) {
            state.updateWallMode(sentWallpaper)
            state.wallVersion++
            RemoteEvents.wallpaper.value = null
        }
    }

    // Modo relógio: liga depois de X minutos sem usar o controle
    LaunchedEffect(state.saverMinutes) {
        while (true) {
            delay(5000)
            val min = state.saverMinutes
            if (min > 0 && state.resumed && !state.saverActive &&
                SystemClock.uptimeMillis() - state.lastInput > min * 60_000L
            ) {
                state.saverActive = true
            }
        }
    }

    // No launcher o "voltar" nunca fecha o app: só volta para a tela inicial
    BackHandler(enabled = true) { state.screen = Screen.HOME }

    Box(Modifier.fillMaxSize().background(Color(0xFF04060C))) {
        WallpaperLayer(state)
        when (state.screen) {
            Screen.HOME -> HomeScreen(state, weather)
            Screen.ALL_APPS -> AllAppsScreen(state)
            Screen.OPTIMIZE -> OptimizePanel(state)
            Screen.DISPLAY -> DisplayPanel(state)
            Screen.SETTINGS -> SettingsPanel(state)
            Screen.REPLACE_FAVORITE -> ReplaceFavoriteScreen(state)
            Screen.REMOTE -> RemotePanel(state)
            Screen.WALLPAPER -> WallpaperPanel(state)
            Screen.QUICK -> QuickPanel(state)
            Screen.SETUP -> SetupPanel(state)
            Screen.WEATHER -> WeatherScreen(state, weather)
            Screen.FOLDER -> FolderScreen(state)
            Screen.FOLDER_EDIT -> FolderEditScreen(state)
        }
        AnimatedVisibility(
            visible = state.saverActive,
            enter = fadeIn(tween(1200)),
            exit = fadeOut(tween(300)),
        ) {
            ClockSaver(state, weather)
        }
    }
}
