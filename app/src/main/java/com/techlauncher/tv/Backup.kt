package com.techlauncher.tv

import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.Settings
import org.json.JSONObject
import java.io.File

/**
 * Backup de todos os ajustes numa pasta da TV (/sdcard/TechLauncher) que sobrevive
 * à desinstalação do app. Precisa da permissão "acesso a todos os arquivos",
 * dada uma vez pelo comando de configuração.
 */
object Backup {
    const val PREFS_NAME = "tech_launcher"
    private const val CHECKED_KEY = "backup_checked"

    private fun dir(): File = File(Environment.getExternalStorageDirectory(), "TechLauncher")
    private fun file(): File = File(dir(), "backup.json")
    private fun wallDir(ctx: Context) = File(ctx.filesDir, "wallpapers")

    fun canUse(): Boolean = Build.VERSION.SDK_INT < 30 || Environment.isExternalStorageManager()
    fun exists(): Boolean = canUse() && file().exists()
    fun lastBackup(): Long = if (exists()) file().lastModified() else 0L

    /** Já conferimos se havia backup para restaurar (depois disso o backup automático pode gravar). */
    fun isChecked(ctx: Context) = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getBoolean(CHECKED_KEY, false)

    private fun markChecked(ctx: Context) {
        ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().putBoolean(CHECKED_KEY, true).commit()
    }

    fun save(ctx: Context): Boolean {
        if (!canUse()) return false
        return try {
            val sp = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val o = JSONObject()
            for ((k, v) in sp.all) {
                val t = when (v) {
                    is String -> "s"
                    is Boolean -> "b"
                    is Int -> "i"
                    is Long -> "l"
                    is Float -> "f"
                    else -> null
                } ?: continue
                o.put(k, JSONObject().put("t", t).put("v", v))
            }
            dir().mkdirs()
            val tmp = File(dir(), "backup.tmp")
            tmp.writeText(o.toString(2))
            tmp.renameTo(file())
            // fotos do papel de parede
            val outWalls = File(dir(), "wallpapers").apply { mkdirs() }
            val local = wallDir(ctx).listFiles()?.filter { it.isFile } ?: emptyList()
            outWalls.listFiles()?.forEach { f -> if (local.none { it.name == f.name }) f.delete() }
            for (f in local) {
                val dest = File(outWalls, f.name)
                if (!dest.exists() || dest.length() != f.length()) f.copyTo(dest, overwrite = true)
            }
            true
        } catch (e: Exception) {
            false
        }
    }

    fun restore(ctx: Context): Boolean {
        if (!exists()) return false
        return try {
            val o = JSONObject(file().readText())
            val ed = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            ed.clear()
            val keys = o.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val j = o.getJSONObject(k)
                when (j.getString("t")) {
                    "s" -> ed.putString(k, j.getString("v"))
                    "b" -> ed.putBoolean(k, j.getBoolean("v"))
                    "i" -> ed.putInt(k, j.getInt("v"))
                    "l" -> ed.putLong(k, j.getLong("v"))
                    "f" -> ed.putFloat(k, j.getDouble("v").toFloat())
                }
            }
            ed.putBoolean(CHECKED_KEY, true)
            ed.commit()
            KeyMapStore.invalidate()
            val inWalls = File(dir(), "wallpapers")
            val local = wallDir(ctx).apply { mkdirs() }
            inWalls.listFiles()?.filter { it.isFile }?.forEach { it.copyTo(File(local, it.name), overwrite = true) }
            true
        } catch (e: Exception) {
            false
        }
    }

    /**
     * Na primeira vez que a permissão de arquivos existe: se houver backup, restaura (retorna true
     * para a tela ser recriada). Se não houver, só marca como conferido.
     */
    fun autoRestoreIfFresh(ctx: Context): Boolean {
        if (isChecked(ctx) || !canUse()) return false
        val restored = if (file().exists()) restore(ctx) else false
        markChecked(ctx)
        return restored
    }
}

/** Liga o serviço do controle sozinho, se o app tiver a permissão de configurações seguras. */
object AutoSetup {
    @Volatile private var lastRebind = 0L
    @Volatile private var rebinds = 0

    /** Já tentou religar e o sistema não conectou: provavelmente a "configuração restrita" voltou. */
    fun looksBlocked(ctx: Context): Boolean =
        KeyMapService.instance == null && rebinds >= MAX_REBINDS && KeyMapService.isEnabled(ctx)

    private const val MAX_REBINDS = 2

    /**
     * Garante que o serviço do controle está ligado e conectado.
     * Pode esperar alguns instantes: chame fora da thread principal.
     */
    fun ensureAccessibility(ctx: Context): Boolean {
        if (!Optimizer.canWriteSecure(ctx)) return false
        if (KeyMapService.instance != null) return true
        return try {
            val cr = ctx.contentResolver
            val cn = android.content.ComponentName(ctx, KeyMapService::class.java)
            val me = cn.flattenToString()
            val short = cn.flattenToShortString()
            val current = Settings.Secure.getString(cr, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
                ?.split(':')?.filter { it.isNotBlank() } ?: emptyList()
            val others = current.filterNot { it.equals(me, true) || it.equals(short, true) }
            val listed = others.size != current.size
            val now = android.os.SystemClock.elapsedRealtime()
            val processAge = now - android.os.Process.getStartElapsedRealtime()
            if (listed) {
                // Está na lista mas não conectou: dá um tempo logo após abrir o app,
                // depois desliga e liga de novo para o sistema reconectar.
                if (processAge < 8000 || now - lastRebind < 20_000 || rebinds >= MAX_REBINDS) return true
                lastRebind = now
                rebinds++
                Settings.Secure.putString(cr, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES, others.joinToString(":"))
                Thread.sleep(800)
            }
            Settings.Secure.putString(cr, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES, (others + me).joinToString(":"))
            Settings.Secure.putInt(cr, Settings.Secure.ACCESSIBILITY_ENABLED, 1)
            true
        } catch (e: Exception) {
            false
        }
    }

    /** Religar pedido pelo usuário: zera o limite de tentativas. */
    fun forceRebind(ctx: Context): Boolean {
        rebinds = 0
        lastRebind = 0L
        return ensureAccessibility(ctx)
    }

    /** Comando único (para colar no app de ADB) que libera tudo de uma vez. */
    const val SETUP_COMMAND =
        "pm grant com.techlauncher.tv android.permission.WRITE_SECURE_SETTINGS; " +
            "appops set com.techlauncher.tv ACCESS_RESTRICTED_SETTINGS allow; " +
            "appops set com.techlauncher.tv SYSTEM_ALERT_WINDOW allow; " +
            "appops set com.techlauncher.tv REQUEST_INSTALL_PACKAGES allow; " +
            "appops set com.techlauncher.tv MANAGE_EXTERNAL_STORAGE allow; " +
            "appops set com.techlauncher.tv GET_USAGE_STATS allow; " +
            "pm grant com.techlauncher.tv android.permission.READ_MEDIA_IMAGES"

    data class Check(val label: String, val ok: Boolean)

    fun checks(ctx: Context): List<Check> = listOf(
        Check("Mapear botões do controle", KeyMapService.instance != null || KeyMapService.isEnabled(ctx)),
        Check("Velocidade das animações", Optimizer.canWriteSecure(ctx)),
        Check("Filtros de tela", Settings.canDrawOverlays(ctx)),
        Check("Backup automático", Backup.canUse()),
        Check("Atualização automática", Updater.canInstall(ctx)),
        Check("Fotos para o papel de parede", WallpaperStore.hasPermission(ctx)),
    )

    fun allOk(ctx: Context) = checks(ctx).all { it.ok }
}
