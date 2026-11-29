package com.techlauncher.tv

import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.KeyEvent
import android.widget.Toast
import org.json.JSONObject

/**
 * Um botão mapeado.
 * Ações: "app:<pacote>", "home", "ram", "filter", "settings", "none".
 * long vazio = sem ação ao segurar (o toque rápido vale para qualquer duração).
 */
data class KeyMapping(
    val id: String,
    val name: String,
    val short: String,
    val long: String,
)

object KeyMapStore {
    private var cache: Map<String, KeyMapping>? = null

    /** Quando não é nulo, o serviço está no modo "aprender": o próximo botão é entregue aqui (id, nome). */
    @Volatile
    var learning: ((String, String) -> Unit)? = null

    private val PROTECTED = setOf(
        KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN,
        KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT,
        KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER,
        KeyEvent.KEYCODE_BACK, KeyEvent.KEYCODE_HOME, KeyEvent.KEYCODE_POWER,
        KeyEvent.KEYCODE_VOLUME_UP, KeyEvent.KEYCODE_VOLUME_DOWN,
    )

    private val FRIENDLY = mapOf(
        KeyEvent.KEYCODE_TV to "Botão TV",
        KeyEvent.KEYCODE_GUIDE to "Guia",
        KeyEvent.KEYCODE_SETTINGS to "Configurações",
        KeyEvent.KEYCODE_TV_INPUT to "Entrada",
        KeyEvent.KEYCODE_ALL_APPS to "Apps",
        KeyEvent.KEYCODE_MENU to "Menu",
        KeyEvent.KEYCODE_VOLUME_MUTE to "Mudo",
        KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE to "Play/Pause",
        KeyEvent.KEYCODE_MEDIA_PLAY to "Play",
        KeyEvent.KEYCODE_MEDIA_PAUSE to "Pause",
        KeyEvent.KEYCODE_MEDIA_NEXT to "Próximo",
        KeyEvent.KEYCODE_MEDIA_PREVIOUS to "Anterior",
        KeyEvent.KEYCODE_MEDIA_FAST_FORWARD to "Avançar",
        KeyEvent.KEYCODE_MEDIA_REWIND to "Voltar mídia",
        KeyEvent.KEYCODE_PROG_RED to "Botão vermelho",
        KeyEvent.KEYCODE_PROG_GREEN to "Botão verde",
        KeyEvent.KEYCODE_PROG_YELLOW to "Botão amarelo",
        KeyEvent.KEYCODE_PROG_BLUE to "Botão azul",
        KeyEvent.KEYCODE_BOOKMARK to "Favorito",
        KeyEvent.KEYCODE_SEARCH to "Busca",
        KeyEvent.KEYCODE_ASSIST to "Assistente",
        KeyEvent.KEYCODE_EXPLORER to "Explorar",
        KeyEvent.KEYCODE_TV_TELETEXT to "Teletexto",
        KeyEvent.KEYCODE_CAPTIONS to "Legendas",
    )

    fun isProtected(keyCode: Int) = keyCode in PROTECTED

    /** Esquece a cópia em memória (depois de restaurar um backup). */
    fun invalidate() { cache = null }

    fun idFor(e: KeyEvent): String =
        if (e.keyCode != KeyEvent.KEYCODE_UNKNOWN) "k${e.keyCode}" else "s${e.scanCode}"

    fun nameFor(e: KeyEvent): String {
        if (e.keyCode == KeyEvent.KEYCODE_UNKNOWN) return "Botão especial (${e.scanCode})"
        FRIENDLY[e.keyCode]?.let { return it }
        val raw = KeyEvent.keyCodeToString(e.keyCode).removePrefix("KEYCODE_")
        return raw.replace('_', ' ').lowercase().replaceFirstChar { it.uppercase() }
    }

    fun all(ctx: Context): Map<String, KeyMapping> {
        cache?.let { return it }
        val m = parse(Prefs(ctx).keyMaps)
        cache = m
        return m
    }

    fun save(ctx: Context, m: KeyMapping) {
        val map = all(ctx).toMutableMap()
        map[m.id] = m
        write(ctx, map)
    }

    fun remove(ctx: Context, id: String) {
        val map = all(ctx).toMutableMap()
        map.remove(id)
        write(ctx, map)
    }

    private fun write(ctx: Context, map: Map<String, KeyMapping>) {
        val o = JSONObject()
        for (m in map.values) {
            o.put(m.id, JSONObject().put("name", m.name).put("short", m.short).put("long", m.long))
        }
        Prefs(ctx).keyMaps = o.toString()
        cache = map.toMap()
    }

    private fun parse(s: String): Map<String, KeyMapping> = try {
        val o = JSONObject(s)
        val out = LinkedHashMap<String, KeyMapping>()
        val keys = o.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            val j = o.getJSONObject(k)
            out[k] = KeyMapping(k, j.optString("name"), j.optString("short", "none"), j.optString("long"))
        }
        out
    } catch (e: Exception) {
        emptyMap()
    }

    fun actionLabel(ctx: Context, action: String): String = when {
        action.startsWith("app:") -> "Abrir " + appLabel(ctx, action.removePrefix("app:"))
        action == "home" -> "Tela inicial"
        action == "ram" -> "Limpar RAM"
        action == "filter" -> "Ligar/desligar filtro de tela"
        action == "settings" -> "Configurações do Android"
        action == "sleep" -> "Desligar (dormir)"
        action == "quick" -> "Painel rápido"
        action == "none" -> "Não fazer nada"
        action.isEmpty() -> "Sem ação extra"
        else -> "—"
    }

    private fun appLabel(ctx: Context, pkg: String): String = try {
        val pm = ctx.packageManager
        pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
    } catch (e: Exception) {
        pkg
    }

    fun perform(ctx: Context, action: String) {
        when {
            action.startsWith("app:") -> AppRepository.launch(ctx, action.removePrefix("app:"))
            action == "home" -> ctx.startActivity(
                Intent(ctx, MainActivity::class.java).addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                )
            )
            action == "ram" -> {
                val app = ctx.applicationContext
                Thread {
                    val mb = Optimizer.cleanRam(app)
                    Handler(Looper.getMainLooper()).post {
                        Toast.makeText(app, if (mb > 0) "RAM: $mb MB liberados" else "RAM já otimizada", Toast.LENGTH_SHORT).show()
                    }
                }.start()
            }
            action == "filter" -> toggleFilter(ctx)
            action == "settings" -> Optimizer.openSettings(ctx, Settings.ACTION_SETTINGS)
            action == "sleep" -> {
                val svc = KeyMapService.instance
                if (svc != null) svc.sleepNow()
                else Toast.makeText(ctx, "Ative o serviço do controle para usar esta ação", Toast.LENGTH_SHORT).show()
            }
            action == "quick" -> ctx.startActivity(
                Intent(ctx, MainActivity::class.java)
                    .putExtra(MainActivity.EXTRA_SCREEN, Screen.QUICK.name)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            )
            else -> Unit // "none": o botão fica bloqueado
        }
    }

    private fun toggleFilter(ctx: Context) {
        val p = Prefs(ctx)
        if (p.dimLevel > 0 || p.warmLevel > 0) {
            p.lastDim = p.dimLevel
            p.lastWarm = p.warmLevel
            p.dimLevel = 0
            p.warmLevel = 0
        } else {
            val restoreDim = p.lastDim
            val restoreWarm = p.lastWarm
            p.dimLevel = if (restoreDim + restoreWarm == 0) 40 else restoreDim
            p.warmLevel = restoreWarm
        }
        try {
            FilterService.apply(ctx)
        } catch (e: Exception) {
            Toast.makeText(ctx, "Abra a tela Tela do launcher para usar o filtro", Toast.LENGTH_SHORT).show()
        }
    }
}
