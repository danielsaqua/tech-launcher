package com.techlauncher.tv

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Logo depois de uma atualização do app (ou quando a TV liga), religa o serviço do controle. */
class UpdateReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        val app = context.applicationContext
        Thread {
            try {
                Thread.sleep(3000)
                AutoSetup.ensureAccessibility(app)
                Thread.sleep(9000)
                // segunda tentativa, caso o sistema ainda não tenha conectado
                AutoSetup.ensureAccessibility(app)
            } catch (e: Exception) {
            } finally {
                pending.finish()
            }
        }.start()
    }
}
