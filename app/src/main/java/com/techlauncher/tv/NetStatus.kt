package com.techlauncher.tv

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.TrafficStats
import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

data class NetInfo(
    /** "Wi-Fi", "Cabo" ou "Sem conexão" */
    val type: String,
    /** a internet foi validada pelo sistema */
    val online: Boolean,
    /** barras do Wi-Fi 0..4, -1 se não for Wi-Fi */
    val bars: Int,
    /** bytes por segundo recebidos agora */
    val rxRate: Long,
)

object NetStatus {
    fun read(ctx: Context): Pair<String, Pair<Boolean, Int>> {
        val cm = ctx.getSystemService(ConnectivityManager::class.java)
        val caps = cm.activeNetwork?.let { cm.getNetworkCapabilities(it) }
            ?: return "Sem conexão" to (false to -1)
        val online = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        return when {
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Cabo" to (online to -1)
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> {
                val rssi = if (android.os.Build.VERSION.SDK_INT >= 29) caps.signalStrength else Int.MIN_VALUE
                val bars = when {
                    rssi == Int.MIN_VALUE -> 3
                    rssi >= -55 -> 4
                    rssi >= -66 -> 3
                    rssi >= -77 -> 2
                    rssi >= -88 -> 1
                    else -> 0
                }
                "Wi-Fi" to (online to bars)
            }
            else -> "Rede" to (online to -1)
        }
    }

    fun formatRate(bytesPerSec: Long): String {
        val br = Locale("pt", "BR")
        return when {
            bytesPerSec >= 1_000_000 -> String.format(br, "%.1f MB/s", bytesPerSec / 1_000_000.0)
            bytesPerSec >= 1_000 -> String.format(br, "%d KB/s", bytesPerSec / 1_000)
            else -> "0 KB/s"
        }
    }

    /** Teste de velocidade real: baixa por até ~8 s e devolve Mbps (null se falhar). */
    fun speedTest(): Double? = try {
        val c = URL("https://speed.cloudflare.com/__down?bytes=50000000").openConnection() as HttpURLConnection
        c.connectTimeout = 6000
        c.readTimeout = 6000
        val buf = ByteArray(64 * 1024)
        var total = 0L
        val start = SystemClock.elapsedRealtime()
        c.inputStream.use { input ->
            while (true) {
                val n = input.read(buf)
                if (n < 0) break
                total += n
                if (SystemClock.elapsedRealtime() - start > 8000) break
            }
        }
        c.disconnect()
        val secs = (SystemClock.elapsedRealtime() - start) / 1000.0
        if (secs <= 0) null else total * 8 / secs / 1_000_000.0
    } catch (e: Exception) {
        null
    }
}

/** Estado da internet atualizado a cada 2 segundos. */
@Composable
fun rememberNetInfo(): NetInfo {
    val ctx = LocalContext.current
    var info by remember { mutableStateOf(NetInfo("Wi-Fi", true, 3, 0)) }
    LaunchedEffect(Unit) {
        var lastRx = TrafficStats.getTotalRxBytes()
        var lastT = SystemClock.elapsedRealtime()
        while (true) {
            delay(2000)
            val (type, rest) = withContext(Dispatchers.IO) { NetStatus.read(ctx) }
            val rx = TrafficStats.getTotalRxBytes()
            val t = SystemClock.elapsedRealtime()
            val rate = if (rx >= lastRx && t > lastT) (rx - lastRx) * 1000 / (t - lastT) else 0
            lastRx = rx
            lastT = t
            info = NetInfo(type, rest.first, rest.second, rate)
        }
    }
    return info
}
