package com.techlauncher.tv

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.media.AudioManager
import android.net.ConnectivityManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.KeyEvent
import androidx.core.graphics.drawable.toBitmap
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.net.Inet4Address
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/**
 * Controle pelo celular: um servidor pequeno na TV que entrega uma página de controle
 * para o navegador do celular (mesma rede Wi-Fi). Roda dentro do serviço do controle.
 * O endereço tem um código de 4 dígitos para ninguém de fora usar sem saber.
 */
object PhoneRemote {
    const val PORT = 8765
    @Volatile private var server: ServerSocket? = null
    @Volatile private var pool: ExecutorService? = null
    private val main = Handler(Looper.getMainLooper())

    val running: Boolean get() = server?.isClosed == false

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(Backup.PREFS_NAME, Context.MODE_PRIVATE)

    fun isEnabled(ctx: Context) = prefs(ctx).getBoolean("phone_remote", true)
    fun setEnabled(ctx: Context, on: Boolean) {
        prefs(ctx).edit().putBoolean("phone_remote", on).apply()
        val svc = KeyMapService.instance
        if (on && svc != null) start(svc) else if (!on) stop()
    }

    fun token(ctx: Context): String {
        val p = prefs(ctx)
        p.getString("phone_token", null)?.let { return it }
        return newToken(ctx)
    }

    fun newToken(ctx: Context): String {
        val t = (1000..9999).random().toString()
        prefs(ctx).edit().putString("phone_token", t).apply()
        return t
    }

    fun ipAddress(ctx: Context): String? = try {
        val cm = ctx.getSystemService(ConnectivityManager::class.java)
        cm.getLinkProperties(cm.activeNetwork)?.linkAddresses
            ?.firstOrNull { it.address is Inet4Address }?.address?.hostAddress
    } catch (e: Exception) {
        null
    }

    fun url(ctx: Context): String? = ipAddress(ctx)?.let { "http://$it:$PORT/${token(ctx)}" }

    fun start(svc: KeyMapService) {
        if (running || !isEnabled(svc)) return
        try {
            val ss = ServerSocket()
            ss.reuseAddress = true
            ss.bind(InetSocketAddress(PORT))
            server = ss
            val p = Executors.newFixedThreadPool(4)
            pool = p
            Thread {
                while (!ss.isClosed) {
                    try {
                        val s = ss.accept()
                        p.execute { handle(svc, s) }
                    } catch (e: Exception) {
                        // servidor fechado
                    }
                }
            }.apply { isDaemon = true }.start()
        } catch (e: Exception) {
            stop()
        }
    }

    fun stop() {
        try { server?.close() } catch (e: Exception) {}
        server = null
        pool?.shutdownNow()
        pool = null
    }

    // ---------------------------------------------------------------- HTTP mínimo

    private fun readLine(input: InputStream): String? {
        val buf = ByteArrayOutputStream()
        while (true) {
            val b = input.read()
            if (b < 0) return if (buf.size() == 0) null else buf.toString("ISO-8859-1")
            if (b == '\n'.code) break
            if (b != '\r'.code) buf.write(b)
            if (buf.size() > 8192) return null
        }
        return buf.toString("ISO-8859-1")
    }

    private fun send(out: OutputStream, code: Int, type: String, bytes: ByteArray) {
        val status = if (code == 200) "OK" else "Not Found"
        val head = "HTTP/1.1 $code $status\r\nContent-Type: $type\r\nContent-Length: ${bytes.size}\r\n" +
            "Cache-Control: no-store\r\nConnection: close\r\n\r\n"
        out.write(head.toByteArray(Charsets.ISO_8859_1))
        out.write(bytes)
        out.flush()
    }

    private fun handle(svc: KeyMapService, sock: Socket) {
        try {
            sock.use { s ->
                s.soTimeout = 6000
                val input = BufferedInputStream(s.getInputStream())
                val requestLine = readLine(input) ?: return
                val parts = requestLine.split(" ")
                if (parts.size < 2) return
                val target = parts[1]
                var len = 0
                while (true) {
                    val l = readLine(input) ?: break
                    if (l.isEmpty()) break
                    if (l.lowercase().startsWith("content-length:")) len = l.substringAfter(":").trim().toIntOrNull() ?: 0
                }
                val path0 = target.substringBefore('?')
                // envio de arquivo (APK ou foto): grava direto num arquivo, sem guardar na memória
                if (path0.endsWith("/api/install") || path0.endsWith("/api/wallpaper")) {
                    val out = s.getOutputStream()
                    if (!path0.startsWith("/" + token(svc) + "/")) {
                        send(out, 404, "text/plain", ByteArray(0)); return
                    }
                    val result = receiveFile(svc, input, len, path0.endsWith("/api/install"))
                    send(out, 200, "application/json; charset=utf-8", result.toByteArray(Charsets.UTF_8))
                    return
                }
                val body = if (len in 1..100_000) {
                    val b = ByteArray(len)
                    var r = 0
                    while (r < len) {
                        val n = input.read(b, r, len - r)
                        if (n < 0) break
                        r += n
                    }
                    String(b, 0, r, Charsets.UTF_8)
                } else ""
                val path = target.substringBefore('?')
                val query = target.substringAfter('?', "").split('&').filter { it.contains('=') }
                    .associate { URLDecoder.decode(it.substringBefore('='), "UTF-8") to URLDecoder.decode(it.substringAfter('='), "UTF-8") }
                val out = s.getOutputStream()
                val tok = token(svc)
                when {
                    path == "/$tok" || path == "/$tok/" ->
                        send(out, 200, "text/html; charset=utf-8", PhoneRemotePage.HTML.toByteArray(Charsets.UTF_8))
                    path.startsWith("/$tok/api/") ->
                        send(out, 200, "application/json; charset=utf-8", api(svc, path.removePrefix("/$tok/api/"), query, body).toByteArray(Charsets.UTF_8))
                    path.startsWith("/$tok/icon/") -> {
                        val png = icon(svc, path.removePrefix("/$tok/icon/"))
                        if (png != null) send(out, 200, "image/png", png) else send(out, 404, "text/plain", ByteArray(0))
                    }
                    else -> send(
                        out, 404, "text/plain; charset=utf-8",
                        "Codigo invalido. Veja o endereco certo na TV em Ajustes > Celular.".toByteArray(),
                    )
                }
            }
        } catch (e: Exception) {
        }
    }

    // ---------------------------------------------------------------- arquivos enviados

    private fun receiveFile(svc: KeyMapService, input: InputStream, len: Int, isApk: Boolean): String {
        if (len <= 0 || len > 400_000_000) return JSONObject().put("ok", false).put("msg", "Arquivo vazio ou grande demais.").toString()
        val dir = java.io.File(svc.cacheDir, if (isApk) "updates" else "incoming").apply { mkdirs() }
        val file = java.io.File(dir, if (isApk) "celular-${System.currentTimeMillis()}.apk" else "foto-${System.currentTimeMillis()}")
        try {
            file.outputStream().use { out ->
                val buf = ByteArray(64 * 1024)
                var left = len
                while (left > 0) {
                    val n = input.read(buf, 0, minOf(buf.size, left))
                    if (n < 0) break
                    out.write(buf, 0, n)
                    left -= n
                }
            }
        } catch (e: Exception) {
            file.delete()
            return JSONObject().put("ok", false).put("msg", "O envio foi interrompido. Tente de novo.").toString()
        }
        return if (isApk) {
            onMain { Updater.install(svc, file, self = false) }
            JSONObject().put("ok", true).put("msg", "Recebido! Confirme a instalação na TV.").toString()
        } else {
            val name = WallpaperStore.add(svc, android.net.Uri.fromFile(file))
            file.delete()
            if (name == null) {
                JSONObject().put("ok", false).put("msg", "Não consegui abrir essa foto.").toString()
            } else {
                onMain { RemoteEvents.wallpaper.value = "photo:$name" }
                JSONObject().put("ok", true).put("msg", "Pronto! A foto já é o papel de parede.").toString()
            }
        }
    }

    // ---------------------------------------------------------------- ações

    private fun onMain(block: () -> Unit) {
        main.post { try { block() } catch (e: Exception) {} }
    }

    private fun mediaKey(ctx: Context, code: Int) {
        val am = ctx.getSystemService(AudioManager::class.java)
        am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, code))
        am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, code))
    }

    private fun api(svc: KeyMapService, name: String, q: Map<String, String>, body: String): String {
        val ok = JSONObject().put("ok", true)
        when (name) {
            "key" -> {
                val k = q["k"] ?: ""
                onMain {
                    val am = svc.getSystemService(AudioManager::class.java)
                    when (k) {
                        "up" -> dpad(svc, 16)
                        "down" -> dpad(svc, 17)
                        "left" -> dpad(svc, 18)
                        "right" -> dpad(svc, 19)
                        "ok" -> dpad(svc, 20)
                        "back" -> svc.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK)
                        "home" -> svc.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME)
                        "playpause" -> mediaKey(svc, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
                        "rewind" -> mediaKey(svc, KeyEvent.KEYCODE_MEDIA_REWIND)
                        "forward" -> mediaKey(svc, KeyEvent.KEYCODE_MEDIA_FAST_FORWARD)
                        // mesmo caminho dos botões físicos de volume (inclui mandar para a TV pelo HDMI)
                        "volup" -> am.adjustSuggestedStreamVolume(AudioManager.ADJUST_RAISE, AudioManager.USE_DEFAULT_STREAM_TYPE, AudioManager.FLAG_SHOW_UI)
                        "voldown" -> am.adjustSuggestedStreamVolume(AudioManager.ADJUST_LOWER, AudioManager.USE_DEFAULT_STREAM_TYPE, AudioManager.FLAG_SHOW_UI)
                        "mute" -> am.adjustSuggestedStreamVolume(AudioManager.ADJUST_TOGGLE_MUTE, AudioManager.USE_DEFAULT_STREAM_TYPE, AudioManager.FLAG_SHOW_UI)
                        "sleep" -> svc.sleepNow()
                        "power" -> togglePower(svc)
                    }
                }
                return ok.toString()
            }
            "text", "backspace", "enter", "clear" -> {
                val kb = TvKeyboardService.instance
                val typing = kb?.canType() == true
                if (typing) onMain {
                    when (name) {
                        "text" -> kb?.commitFromPhone(body)
                        "backspace" -> kb?.deleteOne()
                        "enter" -> kb?.enter(false)
                        "clear" -> kb?.clearAll()
                    }
                    kb?.refreshView()
                }
                return JSONObject().put("ok", typing)
                    .put("msg", if (typing) "" else "Abra um campo de texto na TV (com o teclado do Saquá Launcher ativo).")
                    .toString()
            }
            "apps" -> {
                val arr = JSONArray()
                for ((pkg, label) in launchableApps(svc)) arr.put(JSONObject().put("pkg", pkg).put("label", label))
                return JSONObject().put("apps", arr).toString()
            }
            "launch" -> {
                val pkg = q["pkg"] ?: return JSONObject().put("ok", false).toString()
                onMain { AppRepository.launch(svc, pkg) }
                return ok.toString()
            }
            "appinfo" -> {
                val pkg = q["pkg"] ?: return JSONObject().put("ok", false).toString()
                return appInfo(svc, pkg).toString()
            }
            "appaction" -> {
                val pkg = q["pkg"] ?: return JSONObject().put("ok", false).toString()
                return appAction(svc, pkg, q["a"] ?: "").toString()
            }
            "status" -> {
                val kb = TvKeyboardService.instance
                return JSONObject().put("ok", true).put("typing", kb?.canType() == true)
                    .put("text", kb?.currentText() ?: "").toString()
            }
        }
        return JSONObject().put("ok", false).toString()
    }

    /** Liga/desliga: se a tela está ligada, coloca a Mi Box para dormir; se está dormindo, acorda. */
    @Suppress("DEPRECATION")
    private fun togglePower(svc: KeyMapService) {
        val pm = svc.getSystemService(android.os.PowerManager::class.java)
        if (pm.isInteractive) {
            svc.sleepNow()
        } else {
            val wl = pm.newWakeLock(
                android.os.PowerManager.SCREEN_BRIGHT_WAKE_LOCK or android.os.PowerManager.ACQUIRE_CAUSES_WAKEUP,
                "techlauncher:wake",
            )
            wl.acquire(3000)
        }
    }

    // ---------------------------------------------------------------- menu de um app (segurar no celular)

    private fun mb(bytes: Long): String = when {
        bytes >= 1_073_741_824L -> String.format(java.util.Locale("pt", "BR"), "%.1f GB", bytes / 1_073_741_824.0)
        bytes >= 1_048_576L -> String.format(java.util.Locale("pt", "BR"), "%.0f MB", bytes / 1_048_576.0)
        else -> String.format(java.util.Locale("pt", "BR"), "%.0f KB", bytes / 1024.0)
    }

    private fun appInfo(svc: KeyMapService, pkg: String): JSONObject {
        val pm = svc.packageManager
        val o = JSONObject().put("ok", true).put("pkg", pkg)
        try {
            val ai = pm.getApplicationInfo(pkg, 0)
            val pi = pm.getPackageInfo(pkg, 0)
            o.put("label", pm.getApplicationLabel(ai).toString())
            o.put("version", pi.versionName ?: "")
            val system = (ai.flags and android.content.pm.ApplicationInfo.FLAG_SYSTEM) != 0 &&
                (ai.flags and android.content.pm.ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) == 0
            o.put("system", system)
            o.put("fav", pkg in Prefs(svc).favorites)
            try {
                val ssm = svc.getSystemService(android.app.usage.StorageStatsManager::class.java)
                val st = ssm.queryStatsForPackage(android.os.storage.StorageManager.UUID_DEFAULT, pkg, android.os.Process.myUserHandle())
                o.put("sizes", "App ${mb(st.appBytes)} · Dados ${mb((st.dataBytes - st.cacheBytes).coerceAtLeast(0))} · Cache ${mb(st.cacheBytes)}")
            } catch (e: Exception) {
                o.put("sizes", "")
            }
        } catch (e: Exception) {
            o.put("ok", false)
        }
        return o
    }

    private fun appAction(svc: KeyMapService, pkg: String, action: String): JSONObject {
        val res = JSONObject().put("ok", true)
        when (action) {
            "open" -> onMain { AppRepository.launch(svc, pkg) }
            "close" -> {
                onMain {
                    svc.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME)
                    main.postDelayed({
                        try { svc.getSystemService(android.app.ActivityManager::class.java).killBackgroundProcesses(pkg) } catch (e: Exception) {}
                    }, 700)
                }
                res.put("msg", "App fechado.")
            }
            "details", "cache", "data" -> {
                onMain {
                    svc.startActivity(
                        Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.parse("package:$pkg"))
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                }
                res.put(
                    "msg",
                    when (action) {
                        "cache" -> "Abri o app na TV: escolha \"Limpar cache\" com o controle."
                        "data" -> "Abri o app na TV: escolha \"Limpar dados\" e confirme com o controle."
                        else -> "Abri os detalhes do app na TV."
                    },
                )
            }
            "uninstall" -> {
                onMain {
                    svc.startActivity(
                        Intent(Intent.ACTION_DELETE, android.net.Uri.parse("package:$pkg")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                }
                res.put("msg", "Confirme a desinstalação na TV.")
            }
            "fav" -> {
                val p = Prefs(svc)
                val list = p.favorites
                if (pkg in list) {
                    p.favorites = list - pkg
                    res.put("msg", "Removido dos favoritos.").put("fav", false)
                } else if (list.size >= MAX_FAVORITES) {
                    res.put("ok", false).put("msg", "Limite de $MAX_FAVORITES favoritos.")
                } else {
                    p.favorites = list + pkg
                    res.put("msg", "Adicionado aos favoritos.").put("fav", true)
                }
                onMain { RemoteEvents.favoritesTick.intValue++ }
            }
            else -> res.put("ok", false)
        }
        return res
    }

    /** Setas e OK do celular viram as setas da TV (Android 13+). */
    private fun dpad(svc: KeyMapService, action: Int) {
        if (Build.VERSION.SDK_INT >= 33) svc.performGlobalAction(action)
    }

    private fun launchableApps(ctx: Context): List<Pair<String, String>> {
        val pm = ctx.packageManager
        val out = LinkedHashMap<String, String>()
        for (cat in listOf(Intent.CATEGORY_LEANBACK_LAUNCHER, Intent.CATEGORY_LAUNCHER)) {
            for (ri in pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(cat), 0)) {
                val pkg = ri.activityInfo.packageName
                if (pkg == ctx.packageName || out.containsKey(pkg)) continue
                out[pkg] = ri.loadLabel(pm).toString()
            }
        }
        return out.entries.map { it.key to it.value }.sortedBy { it.second.lowercase() }
    }

    private val iconCache = HashMap<String, ByteArray>()

    private fun icon(ctx: Context, pkg: String): ByteArray? = synchronized(iconCache) {
        iconCache[pkg]?.let { return it }
        try {
            val bmp = ctx.packageManager.getApplicationIcon(pkg).toBitmap(96, 96)
            val bos = ByteArrayOutputStream()
            bmp.compress(Bitmap.CompressFormat.PNG, 100, bos)
            val bytes = bos.toByteArray()
            iconCache[pkg] = bytes
            bytes
        } catch (e: Exception) {
            null
        }
    }
}
