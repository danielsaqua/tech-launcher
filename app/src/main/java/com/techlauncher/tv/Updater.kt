package com.techlauncher.tv

import android.content.Context
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.PackageInstaller
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

data class UpdateInfo(val versionCode: Long, val name: String, val url: String)

sealed interface UpdateResult {
    data class Available(val info: UpdateInfo) : UpdateResult
    data object UpToDate : UpdateResult
    data class Error(val message: String) : UpdateResult
}

/**
 * Procura a release mais nova do repositório no GitHub.
 * O workflow publica cada APK como release com a tag "v<versionCode>".
 */
object Updater {
    fun installedVersion(ctx: Context): Long = try {
        val info = ctx.packageManager.getPackageInfo(ctx.packageName, 0)
        info.longVersionCode
    } catch (e: Exception) {
        0L
    }

    fun installedName(ctx: Context): String = try {
        ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName ?: "?"
    } catch (e: Exception) {
        "?"
    }

    /**
     * Procura a versão mais nova. Primeiro pelo link público "releases/latest" do site
     * (não tem o limite de 60 consultas por hora da API); se não der, tenta a API.
     */
    fun check(ctx: Context, repo: String): UpdateResult {
        val r = repo.trim()
        checkViaRedirect(ctx, r)?.let { return it }
        return checkViaApi(ctx, r)
    }

    private fun checkViaRedirect(ctx: Context, repo: String): UpdateResult? = try {
        val c = URL("https://github.com/$repo/releases/latest").openConnection() as HttpURLConnection
        c.instanceFollowRedirects = false
        c.connectTimeout = 8000
        c.readTimeout = 8000
        c.setRequestProperty("User-Agent", "TechLauncher")
        val code = c.responseCode
        val location = c.getHeaderField("Location") ?: ""
        c.disconnect()
        val tag = location.substringAfter("/releases/tag/", "").substringBefore("?").substringBefore("#")
        if (code !in 300..399 || tag.isEmpty()) {
            null
        } else {
            val remote = tag.removePrefix("v").toLongOrNull()
            if (remote == null) {
                null
            } else if (remote > installedVersion(ctx)) {
                UpdateResult.Available(
                    UpdateInfo(remote, "Saquá Launcher build $remote", "https://github.com/$repo/releases/download/$tag/app-release.apk")
                )
            } else {
                UpdateResult.UpToDate
            }
        }
    } catch (e: Exception) {
        null
    }

    private fun checkViaApi(ctx: Context, repo: String): UpdateResult {
        return try {
            val c = URL("https://api.github.com/repos/$repo/releases/latest").openConnection() as HttpURLConnection
            c.connectTimeout = 8000
            c.readTimeout = 8000
            c.setRequestProperty("Accept", "application/vnd.github+json")
            c.setRequestProperty("User-Agent", "TechLauncher")
            val code = c.responseCode
            if (code == 404) {
                c.disconnect()
                return UpdateResult.Error("Nenhuma versão publicada encontrada. O repositório precisa ser público e ter pelo menos uma release.")
            }
            if (code == 403 || code == 429) {
                c.disconnect()
                return UpdateResult.Error("O GitHub limitou as consultas por agora. Tente de novo daqui a uma hora.")
            }
            if (code != 200) {
                c.disconnect()
                return UpdateResult.Error("GitHub respondeu $code. Tente mais tarde.")
            }
            val json = JSONObject(c.inputStream.bufferedReader().use { it.readText() })
            c.disconnect()
            val tag = json.optString("tag_name")
            val remote = tag.removePrefix("v").toLongOrNull() ?: return UpdateResult.Error("Release sem número de versão ($tag).")
            val assets = json.optJSONArray("assets")
            var url: String? = null
            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val a = assets.getJSONObject(i)
                    if (a.optString("name").endsWith(".apk")) {
                        url = a.optString("browser_download_url")
                        break
                    }
                }
            }
            if (url.isNullOrEmpty()) return UpdateResult.Error("A release não tem APK.")
            if (remote > installedVersion(ctx)) {
                UpdateResult.Available(UpdateInfo(remote, json.optString("name", tag), url))
            } else {
                UpdateResult.UpToDate
            }
        } catch (e: Exception) {
            UpdateResult.Error("Sem conexão com o GitHub.")
        }
    }

    /** Baixa o APK. progress recebe 0..100. Retorna o arquivo ou null. */
    fun download(ctx: Context, info: UpdateInfo, progress: (Int) -> Unit): File? = try {
        val dir = File(ctx.cacheDir, "updates").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val out = File(dir, "tech-launcher-${info.versionCode}.apk")
        val c = URL(info.url).openConnection() as HttpURLConnection
        c.instanceFollowRedirects = true
        c.connectTimeout = 10000
        c.readTimeout = 20000
        c.setRequestProperty("User-Agent", "TechLauncher")
        val total = c.contentLengthLong
        var done = 0L
        c.inputStream.use { input ->
            FileOutputStream(out).use { output ->
                val buf = ByteArray(64 * 1024)
                while (true) {
                    val n = input.read(buf)
                    if (n < 0) break
                    output.write(buf, 0, n)
                    done += n
                    if (total > 0) progress((done * 100 / total).toInt())
                }
            }
        }
        c.disconnect()
        out
    } catch (e: Exception) {
        null
    }

    fun canInstall(ctx: Context): Boolean = ctx.packageManager.canRequestPackageInstalls()

    fun openInstallPermission(ctx: Context) {
        try {
            ctx.startActivity(
                Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + ctx.packageName))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        } catch (e: Exception) {
        }
    }

    /**
     * Instala pelo mesmo método que as lojas de apps usam (sessão do PackageInstaller).
     * Assim o Android não volta a bloquear a acessibilidade ("configuração restrita") depois da atualização.
     * Se falhar, cai no instalador comum.
     */
    fun install(ctx: Context, apk: File, self: Boolean = true) {
        try {
            val pi = ctx.packageManager.packageInstaller
            val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
            if (self) params.setAppPackageName(ctx.packageName)
            if (self && android.os.Build.VERSION.SDK_INT >= 31) {
                params.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
            }
            val id = pi.createSession(params)
            pi.openSession(id).use { session ->
                session.openWrite("tech-launcher.apk", 0, apk.length()).use { out ->
                    apk.inputStream().use { it.copyTo(out) }
                    session.fsync(out)
                }
                val result = Intent(ctx, InstallResultReceiver::class.java)
                val flags = PendingIntent.FLAG_UPDATE_CURRENT or
                    (if (android.os.Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0)
                val pending = PendingIntent.getBroadcast(ctx, id, result, flags)
                session.commit(pending.intentSender)
            }
        } catch (e: Exception) {
            installWithViewer(ctx, apk)
        }
    }

    /** Instalador comum do Android (reserva). */
    private fun installWithViewer(ctx: Context, apk: File) {
        val uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".files", apk)
        ctx.startActivity(
            Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }
}
