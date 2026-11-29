package com.techlauncher.tv

import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap

enum class Screen { HOME, ALL_APPS, OPTIMIZE, DISPLAY, SETTINGS, REPLACE_FAVORITE, REMOTE, WALLPAPER, QUICK, SETUP }

val ACCENTS = listOf(
    Color(0xFF4FD1FF), // ciano
    Color(0xFFA98BFF), // roxo
    Color(0xFF5CF2B4), // verde
    Color(0xFFFFC58F), // laranja
)

class Prefs(ctx: Context) {
    private val sp = ctx.getSharedPreferences("tech_launcher", Context.MODE_PRIVATE)

    var favorites: List<String>
        get() = sp.getString("favs", "")!!.split(",").filter { it.isNotBlank() }
        set(v) = sp.edit().putString("favs", v.joinToString(",")).apply()
    var favoritesInitialized: Boolean
        get() = sp.getBoolean("favs_init", false)
        set(v) = sp.edit().putBoolean("favs_init", v).apply()
    var city: String
        get() = sp.getString("city", "São Paulo")!!
        set(v) = sp.edit().putString("city", v).apply()
    var lightMode: Boolean
        get() = sp.getBoolean("light", false)
        set(v) = sp.edit().putBoolean("light", v).apply()
    var accentIndex: Int
        get() = sp.getInt("accent", 0)
        set(v) = sp.edit().putInt("accent", v).apply()
    var dimLevel: Int
        get() = sp.getInt("dim", 0)
        set(v) = sp.edit().putInt("dim", v).apply()
    var warmLevel: Int
        get() = sp.getInt("warm", 0)
        set(v) = sp.edit().putInt("warm", v).apply()
    var lastDim: Int
        get() = sp.getInt("last_dim", 0)
        set(v) = sp.edit().putInt("last_dim", v).apply()
    var lastWarm: Int
        get() = sp.getInt("last_warm", 0)
        set(v) = sp.edit().putInt("last_warm", v).apply()
    var keyMaps: String
        get() = sp.getString("keymaps", "{}")!!
        set(v) = sp.edit().putString("keymaps", v).apply()
    /** "beach", "tech", "daily" ou "photo:<arquivo>" */
    var wallMode: String
        get() = sp.getString("wall", "beach")!!
        set(v) = sp.edit().putString("wall", v).apply()
    /** minutos parado até abrir o modo relógio (0 = desligado) */
    var saverMinutes: Int
        get() = sp.getInt("saver_min", 5)
        set(v) = sp.edit().putInt("saver_min", v).apply()
    /** horário (System.currentTimeMillis) em que a box vai dormir, 0 = sem timer */
    var sleepAt: Long
        get() = sp.getLong("sleep_at", 0L)
        set(v) = sp.edit().putLong("sleep_at", v).apply()
    var repo: String
        get() = sp.getString("repo", "danielsaqua/tech-launcher")!!
        set(v) = sp.edit().putString("repo", v).apply()
}

class UiState(val prefs: Prefs) {
    var screen by mutableStateOf(Screen.HOME)
    var apps by mutableStateOf<List<AppEntry>>(emptyList())

    var favorites by mutableStateOf(prefs.favorites)
        private set
    var city by mutableStateOf(prefs.city)
        private set
    var lightMode by mutableStateOf(prefs.lightMode)
        private set
    var accentIndex by mutableIntStateOf(prefs.accentIndex)
        private set
    var dim by mutableIntStateOf(prefs.dimLevel)
        private set
    var warm by mutableIntStateOf(prefs.warmLevel)
        private set

    val accent: Color get() = ACCENTS[accentIndex.coerceIn(0, ACCENTS.lastIndex)]

    fun updateFavorites(v: List<String>) { favorites = v; prefs.favorites = v }
    fun toggleFavorite(pkg: String) {
        updateFavorites(if (pkg in favorites) favorites - pkg else favorites + pkg)
    }

    /** Favorito que está sendo trocado (segurar OK 2 s no bloco). */
    var replacing by mutableStateOf<String?>(null)

    fun replaceFavorite(old: String, new: String) {
        updateFavorites(favorites.map { if (it == old) new else it }.distinct())
    }
    fun removeFavorite(pkg: String) { updateFavorites(favorites - pkg) }
    fun moveFavorite(pkg: String, delta: Int) {
        val list = favorites.toMutableList()
        val i = list.indexOf(pkg)
        val j = i + delta
        if (i < 0 || j < 0 || j >= list.size) return
        list.removeAt(i)
        list.add(j, pkg)
        updateFavorites(list)
    }

    var wallMode by mutableStateOf(prefs.wallMode)
        private set
    fun updateWallMode(v: String) { wallMode = v; prefs.wallMode = v }
    /** muda quando a lista de fotos salvas muda, para recarregar */
    var wallVersion by mutableIntStateOf(0)

    var saverMinutes by mutableIntStateOf(prefs.saverMinutes)
        private set
    fun updateSaverMinutes(v: Int) { saverMinutes = v; prefs.saverMinutes = v }
    var saverActive by mutableStateOf(false)
    /** último toque no controle (SystemClock.uptimeMillis), atualizado pela Activity */
    @Volatile var lastInput: Long = android.os.SystemClock.uptimeMillis()
    @Volatile var resumed: Boolean = false

    var sleepAt by mutableStateOf(prefs.sleepAt)
        private set
    fun refreshSleepAt() { sleepAt = prefs.sleepAt }

    var repo by mutableStateOf(prefs.repo)
        private set
    fun updateRepo(v: String) { repo = v; prefs.repo = v }
    var update by mutableStateOf<UpdateInfo?>(null)
    var settingsTab by mutableStateOf(SettingsTab.GENERAL)
    fun startReplacing(pkg: String) { replacing = pkg; screen = Screen.REPLACE_FAVORITE }
    fun updateCity(v: String) { city = v; prefs.city = v }
    fun updateLightMode(v: Boolean) { lightMode = v; prefs.lightMode = v }
    fun updateAccent(v: Int) { accentIndex = v; prefs.accentIndex = v }
    fun updateDim(v: Int) { dim = v; prefs.dimLevel = v }
    fun updateWarm(v: Int) { warm = v; prefs.warmLevel = v }
}

data class AppEntry(
    val pkg: String,
    val label: String,
    val icon: ImageBitmap,
    val banner: ImageBitmap?,
)

object AppRepository {
    private val PREFERRED = listOf(
        "com.netflix.ninja",
        "com.google.android.youtube.tv",
        "com.amazon.amazonvideo.livingroom",
        "com.disney.disneyplus",
        "com.globo.globotv",
        "com.spotify.tv.android",
    )

    fun load(ctx: Context): List<AppEntry> {
        val pm = ctx.packageManager
        val result = LinkedHashMap<String, AppEntry>()
        for (category in listOf(Intent.CATEGORY_LEANBACK_LAUNCHER, Intent.CATEGORY_LAUNCHER)) {
            val intent = Intent(Intent.ACTION_MAIN).addCategory(category)
            for (ri in pm.queryIntentActivities(intent, 0)) {
                val pkg = ri.activityInfo.packageName
                if (pkg == ctx.packageName || result.containsKey(pkg)) continue
                try {
                    val label = ri.loadLabel(pm).toString()
                    val icon = ri.loadIcon(pm).toBitmap(144, 144).asImageBitmap()
                    val bannerDrawable = ri.activityInfo.loadBanner(pm)
                        ?: ri.activityInfo.applicationInfo.loadBanner(pm)
                    val banner = bannerDrawable?.toBitmap(320, 180)?.asImageBitmap()
                    result[pkg] = AppEntry(pkg, label, icon, banner)
                } catch (e: Exception) {
                    // ignora apps com ícone quebrado
                }
            }
        }
        return result.values.sortedBy { it.label.lowercase() }
    }

    fun defaultFavorites(apps: List<AppEntry>): List<String> {
        val installed = apps.map { it.pkg }.toSet()
        val picked = PREFERRED.filter { it in installed }.toMutableList()
        for (a in apps) {
            if (picked.size >= 6) break
            if (a.pkg !in picked) picked += a.pkg
        }
        return picked
    }

    fun launch(ctx: Context, pkg: String) {
        val pm = ctx.packageManager
        val intent = pm.getLeanbackLaunchIntentForPackage(pkg) ?: pm.getLaunchIntentForPackage(pkg)
        if (intent == null) {
            Toast.makeText(ctx, "Não foi possível abrir o app", Toast.LENGTH_SHORT).show()
            return
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        ctx.startActivity(intent)
    }
}
