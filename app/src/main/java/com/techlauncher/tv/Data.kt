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

enum class Screen { HOME, ALL_APPS, OPTIMIZE, DISPLAY, SETTINGS, REPLACE_FAVORITE, REMOTE, WALLPAPER, QUICK, SETUP, WEATHER, FOLDER, FOLDER_EDIT }

/** Favoritos: linha principal (grandes) + segunda linha (menores). */
const val FAV_MAIN_ROW = 6
const val FAV_SECOND_ROW = 8
const val MAX_FAVORITES = FAV_MAIN_ROW + FAV_SECOND_ROW

/** Cor de destaque "Automática": tirada do papel de parede. */
const val ACCENT_AUTO = -1

/** Avisos vindos do controle pelo celular (servidor roda fora da tela). */
object RemoteEvents {
    val wallpaper = androidx.compose.runtime.mutableStateOf<String?>(null)
    /** aumenta quando o celular muda os favoritos */
    val favoritesTick = androidx.compose.runtime.mutableIntStateOf(0)
}

val ACCENTS = listOf(
    Color(0xFFFFC46B), // âmbar (combina com o design de vidro)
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
    var foldersJson: String
        get() = sp.getString("folders", "[]")!!
        set(v) = sp.edit().putString("folders", v).apply()
    var repo: String
        get() = sp.getString("repo", "danielsaqua/tech-launcher")!!
        set(v) = sp.edit().putString("repo", v).apply()

    /** Papel de parede por horário: o de dia e o de noite ("beach", "beach_night", "tech" ou "photo:<arquivo>"). */
    var wallDay: String
        get() = sp.getString("wall_day", "beach")!!
        set(v) = sp.edit().putString("wall_day", v).apply()
    var wallNight: String
        get() = sp.getString("wall_night", "beach_night")!!
        set(v) = sp.edit().putString("wall_night", v).apply()
    /** nascer e pôr do sol (minutos desde a meia-noite), vindos do clima */
    var sunriseMin: Int
        get() = sp.getInt("sunrise_min", 360)
        set(v) = sp.edit().putInt("sunrise_min", v).apply()
    var sunsetMin: Int
        get() = sp.getInt("sunset_min", 1080)
        set(v) = sp.edit().putInt("sunset_min", v).apply()

    /** Quantas vezes cada app foi aberto pelo launcher (para a bandeja de mais usados). */
    fun launchCounts(): Map<String, Int> = try {
        val o = org.json.JSONObject(sp.getString("launch_counts", "{}")!!)
        val out = HashMap<String, Int>()
        val keys = o.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            out[k] = o.optInt(k)
        }
        out
    } catch (e: Exception) {
        emptyMap()
    }

    fun bumpLaunch(pkg: String) {
        try {
            val o = org.json.JSONObject(sp.getString("launch_counts", "{}")!!)
            o.put(pkg, o.optInt(pkg) + 1)
            sp.edit().putString("launch_counts", o.toString()).apply()
        } catch (e: Exception) {
        }
    }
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

    /** Cor calculada do papel de parede (usada quando a cor de destaque é "Automática"). */
    var autoAccent by mutableStateOf(Color(0xFFFFC46B))

    val accent: Color
        get() = if (accentIndex == ACCENT_AUTO) autoAccent else ACCENTS[accentIndex.coerceIn(0, ACCENTS.lastIndex)]

    // ---- pastas
    var folders by mutableStateOf(FolderStore.load(prefs))
        private set
    fun updateFolders(v: List<Folder>) {
        folders = v
        FolderStore.save(prefs, v)
        // pasta apagada sai dos favoritos
        val ids = v.map { "folder:" + it.id }.toSet()
        val cleaned = favorites.filter { !it.startsWith("folder:") || it in ids }
        if (cleaned.size != favorites.size) updateFavorites(cleaned)
    }
    var openFolder by mutableStateOf<String?>(null)
    var editFolder by mutableStateOf<String?>(null)

    fun updateFavorites(v: List<String>) { favorites = v; prefs.favorites = v }
    fun reloadFavorites() { favorites = prefs.favorites }
    /** Tira se já for favorito; senão adiciona no fim (primeira linha até 6, depois a segunda linha, até 8). */
    fun toggleFavorite(pkg: String): Boolean {
        if (pkg in favorites) {
            updateFavorites(favorites - pkg)
            return true
        }
        if (favorites.size >= MAX_FAVORITES) return false
        updateFavorites(favorites + pkg)
        return true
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
    /** "Todos os apps" aberto pela aba Favoritos: clicar só marca/desmarca, não abre o app. */
    var allAppsPickFavorites by mutableStateOf(false)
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
    /** cor principal do ícone, para tingir o bloco de vidro */
    val tint: Color = Color(0xFF8A7A6A),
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
                    val iconBmp = ri.loadIcon(pm).toBitmap(144, 144).also { it.prepareToDraw() }
                    val icon = iconBmp.asImageBitmap()
                    val tint = Color(dominantColor(iconBmp))
                    val bannerDrawable = ri.activityInfo.loadBanner(pm)
                        ?: ri.activityInfo.applicationInfo.loadBanner(pm)
                    val banner = bannerDrawable?.toBitmap(320, 180)?.also { it.prepareToDraw() }?.asImageBitmap()
                    result[pkg] = AppEntry(pkg, label, icon, banner, tint)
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

    /** Média das cores vivas do ícone (ignora transparente, branco, preto e cinza). */
    private fun dominantColor(src: android.graphics.Bitmap): Int = try {
        val bmp = if (android.os.Build.VERSION.SDK_INT >= 26 && src.config == android.graphics.Bitmap.Config.HARDWARE)
            src.copy(android.graphics.Bitmap.Config.ARGB_8888, false) else src
        var r = 0L
        var g = 0L
        var b = 0L
        var n = 0
        val step = maxOf(1, bmp.width / 16)
        var y = 0
        while (y < bmp.height) {
            var x = 0
            while (x < bmp.width) {
                val p = bmp.getPixel(x, y)
                val a = p ushr 24
                val pr = (p shr 16) and 255
                val pg = (p shr 8) and 255
                val pb = p and 255
                val mx = maxOf(pr, pg, pb)
                val mn = minOf(pr, pg, pb)
                if (a >= 200 && mx - mn >= 40 && mx >= 50) {
                    r += pr; g += pg; b += pb; n++
                }
                x += step
            }
            y += step
        }
        if (n == 0) 0xFF8A7A6A.toInt()
        else (0xFF shl 24) or ((r / n).toInt() shl 16) or ((g / n).toInt() shl 8) or (b / n).toInt()
    } catch (e: Throwable) {
        0xFF8A7A6A.toInt()
    }

    fun launch(ctx: Context, pkg: String) {
        Prefs(ctx).bumpLaunch(pkg)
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
