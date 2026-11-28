package com.techlauncher.tv

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat

/**
 * Filtro por software que vale para todo o sistema:
 * uma camada escura (escurecer) + uma camada laranja (luz azul).
 * O brilho/contraste reais do painel ficam no menu da TV.
 */
class FilterService : Service() {
    private var root: FrameLayout? = null
    private var dimView: View? = null
    private var warmView: View? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startAsForeground()
        val prefs = Prefs(this)
        val dim = prefs.dimLevel.coerceIn(0, 90)
        val warm = prefs.warmLevel.coerceIn(0, 80)
        if ((dim == 0 && warm == 0) || !Settings.canDrawOverlays(this)) {
            stopSelf()
            return START_NOT_STICKY
        }
        ensureOverlay()
        dimView?.setBackgroundColor(Color.argb(dim * 255 / 100, 0, 0, 0))
        warmView?.setBackgroundColor(Color.argb(warm * 255 / 100 / 2, 255, 140, 30))
        return START_STICKY
    }

    private fun ensureOverlay() {
        if (root != null) return
        val wm = getSystemService(WindowManager::class.java)
        val frame = FrameLayout(this)
        val warm = View(this)
        val dim = View(this)
        val mp = ViewGroup.LayoutParams.MATCH_PARENT
        frame.addView(warm, FrameLayout.LayoutParams(mp, mp))
        frame.addView(dim, FrameLayout.LayoutParams(mp, mp))
        val lp = WindowManager.LayoutParams(
            mp, mp,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        )
        wm.addView(frame, lp)
        root = frame
        dimView = dim
        warmView = warm
    }

    private fun startAsForeground() {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, "Filtros de tela", NotificationManager.IMPORTANCE_MIN)
        )
        val notification = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_launcher)
            .setContentTitle("Filtro de tela ativo")
            .setOngoing(true)
            .build()
        val type = if (Build.VERSION.SDK_INT >= 34) ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE else 0
        ServiceCompat.startForeground(this, 1, notification, type)
    }

    override fun onDestroy() {
        root?.let {
            try {
                getSystemService(WindowManager::class.java).removeView(it)
            } catch (e: Exception) {
            }
        }
        root = null
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL = "filters"

        /** Liga, atualiza ou desliga o filtro conforme as preferências salvas. */
        fun apply(ctx: Context) {
            val prefs = Prefs(ctx)
            val intent = Intent(ctx, FilterService::class.java)
            if (prefs.dimLevel == 0 && prefs.warmLevel == 0) {
                ctx.stopService(intent)
            } else if (Settings.canDrawOverlays(ctx)) {
                ContextCompat.startForegroundService(ctx, intent)
            }
        }
    }
}
