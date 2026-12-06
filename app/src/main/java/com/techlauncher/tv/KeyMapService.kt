package com.techlauncher.tv

import android.accessibilityservice.AccessibilityService
import android.content.ComponentName
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent
import android.widget.Toast

/**
 * Captura os botões do controle antes do sistema (Netflix, YouTube etc.)
 * e executa a ação escolhida na tela "Controle remoto".
 * Botões sem mapeamento passam normalmente.
 */
class KeyMapService : AccessibilityService() {
    private val handler = Handler(Looper.getMainLooper())
    private var pendingId: String? = null
    private var longFired = false
    private var longRunnable: Runnable? = null
    private var learnedId: String? = null

    private val sleepRunnable = Runnable { sleepNow() }
    private val warnRunnable = Runnable {
        Toast.makeText(this, "A Mi Box vai desligar em 1 minuto (timer)", Toast.LENGTH_LONG).show()
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        PhoneRemote.start(this)
        // Retoma um timer que estava ligado
        val at = Prefs(this).sleepAt
        if (at > System.currentTimeMillis()) scheduleSleep(at) else Prefs(this).sleepAt = 0L
    }

    fun scheduleSleep(at: Long) {
        handler.removeCallbacks(sleepRunnable)
        handler.removeCallbacks(warnRunnable)
        Prefs(this).sleepAt = at
        val delay = at - System.currentTimeMillis()
        if (delay > 60_000) handler.postDelayed(warnRunnable, delay - 60_000)
        handler.postDelayed(sleepRunnable, delay.coerceAtLeast(0))
    }

    fun cancelSleep() {
        handler.removeCallbacks(sleepRunnable)
        handler.removeCallbacks(warnRunnable)
        Prefs(this).sleepAt = 0L
    }

    /** Coloca a Mi Box para dormir (como apertar o botão de ligar). */
    fun sleepNow() {
        cancelSleep()
        performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}
    override fun onInterrupt() {}

    override fun onKeyEvent(event: KeyEvent): Boolean {
        val code = event.keyCode
        val id = KeyMapStore.idFor(event)

        // Modo "aprender": entrega o botão para a tela de mapeamento
        val learn = KeyMapStore.learning
        if (learn != null && !KeyMapStore.isProtected(code)) {
            if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
                KeyMapStore.learning = null
                learnedId = id
                learn(id, KeyMapStore.nameFor(event))
            }
            return true
        }
        // Engole o "soltar" do botão que acabou de ser aprendido
        if (learnedId == id) {
            if (event.action == KeyEvent.ACTION_UP) learnedId = null
            return true
        }

        if (KeyMapStore.isProtected(code)) return false
        val m = KeyMapStore.all(this)[id] ?: return false

        when (event.action) {
            KeyEvent.ACTION_DOWN -> if (event.repeatCount == 0) {
                cancelLong()
                pendingId = id
                longFired = false
                if (m.long.isNotEmpty()) {
                    val r = Runnable {
                        longFired = true
                        KeyMapStore.perform(this, m.long)
                    }
                    longRunnable = r
                    handler.postDelayed(r, LONG_MS)
                }
            }
            KeyEvent.ACTION_UP -> {
                cancelLong()
                if (pendingId == id && !longFired) KeyMapStore.perform(this, m.short)
                pendingId = null
                longFired = false
            }
        }
        return true
    }

    private fun cancelLong() {
        longRunnable?.let { handler.removeCallbacks(it) }
        longRunnable = null
    }

    override fun onDestroy() {
        cancelLong()
        handler.removeCallbacks(sleepRunnable)
        handler.removeCallbacks(warnRunnable)
        if (instance === this) instance = null
        PhoneRemote.stop()
        super.onDestroy()
    }

    companion object {
        const val LONG_MS = 700L

        /** Serviço em execução (null se a acessibilidade estiver desligada). */
        @Volatile
        var instance: KeyMapService? = null

        fun isEnabled(ctx: Context): Boolean {
            val enabled = Settings.Secure.getString(
                ctx.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            ) ?: return false
            val cn = ComponentName(ctx, KeyMapService::class.java)
            return enabled.split(':').any {
                it.equals(cn.flattenToString(), ignoreCase = true) ||
                    it.equals(cn.flattenToShortString(), ignoreCase = true)
            }
        }
    }
}
