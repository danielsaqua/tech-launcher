package com.techlauncher.tv

import android.Manifest
import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import android.widget.Toast

object Optimizer {
    /** (memória livre, memória total) em bytes */
    fun memInfo(ctx: Context): Pair<Long, Long> {
        val am = ctx.getSystemService(ActivityManager::class.java)
        val mi = ActivityManager.MemoryInfo()
        am.getMemoryInfo(mi)
        return mi.availMem to mi.totalMem
    }

    /**
     * Encerra processos de apps que estão em segundo plano.
     * O Android só deixa encerrar o que é seguro (o app em uso e serviços do sistema ficam).
     * Retorna quantos MB foram liberados.
     */
    fun cleanRam(ctx: Context): Long {
        val am = ctx.getSystemService(ActivityManager::class.java)
        val before = memInfo(ctx).first
        val keyboard = Settings.Secure.getString(ctx.contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)
            ?.substringBefore('/')
        val skip = setOf(
            ctx.packageName,
            "android",
            "com.android.systemui",
            "com.google.android.gms",
            "com.google.android.gsf",
            "com.android.providers.media",
        )
        @Suppress("DEPRECATION")
        val installed = ctx.packageManager.getInstalledApplications(0)
        for (ai in installed) {
            val pkg = ai.packageName
            if (pkg in skip || pkg == keyboard) continue
            try {
                am.killBackgroundProcesses(pkg)
            } catch (e: Exception) {
                // sem permissão para este app: segue
            }
        }
        Runtime.getRuntime().gc()
        Thread.sleep(1200)
        val after = memInfo(ctx).first
        return ((after - before) / (1024 * 1024)).coerceAtLeast(0)
    }

    /** Limpa o cache do próprio launcher. Retorna MB apagados. */
    fun clearOwnCache(ctx: Context): Long {
        val dir = ctx.cacheDir
        val size = dir.walkBottomUp().filter { it.isFile }.sumOf { it.length() }
        dir.listFiles()?.forEach { it.deleteRecursively() }
        return size / (1024 * 1024)
    }

    fun canWriteSecure(ctx: Context): Boolean =
        ctx.checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) == PackageManager.PERMISSION_GRANTED

    fun animScale(ctx: Context): Float =
        Settings.Global.getFloat(ctx.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)

    fun setAnimScale(ctx: Context, value: Float) {
        try {
            val cr = ctx.contentResolver
            Settings.Global.putFloat(cr, Settings.Global.WINDOW_ANIMATION_SCALE, value)
            Settings.Global.putFloat(cr, Settings.Global.TRANSITION_ANIMATION_SCALE, value)
            Settings.Global.putFloat(cr, Settings.Global.ANIMATOR_DURATION_SCALE, value)
        } catch (e: SecurityException) {
            Toast.makeText(ctx, "Permissão não concedida (veja o comando ADB)", Toast.LENGTH_LONG).show()
        }
    }

    fun openSettings(ctx: Context, action: String) {
        try {
            ctx.startActivity(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: Exception) {
            try {
                ctx.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            } catch (e2: Exception) {
                Toast.makeText(ctx, "Este atalho não existe nesta TV", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun formatGb(bytes: Long): String =
        String.format(java.util.Locale("pt", "BR"), "%.1f GB", bytes / 1_073_741_824.0)
}
