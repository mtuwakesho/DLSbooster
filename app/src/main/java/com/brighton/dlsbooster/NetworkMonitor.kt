package com.brighton.dlsbooster

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import java.net.InetAddress
import kotlin.math.abs

data class NetworkReport(
    val onWifi: Boolean,
    val internet: Boolean,
    val signalDbm: Int?,
    val pingMs: Double?,
    val jitterMs: Double?,
    val lossPercent: Double?,
    val dnsMs: Long?
) {
    val quality: String
        get() {
            if (!internet) return "No internet"
            val ping = pingMs ?: return "Ping unavailable"
            val loss = lossPercent ?: return "Ping unavailable"
            val jitter = jitterMs ?: 0.0
            return when {
                loss == 0.0 && ping < 60 && jitter < 15 -> "Excellent"
                loss == 0.0 && ping < 120 -> "Good"
                loss <= 20 && ping < 200 -> "Unstable"
                else -> "Poor"
            }
        }
}

class NetworkMonitor(context: Context) {
    private val app = context.applicationContext
    private val cm = app.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    private val wifi = app.getSystemService(Context.WIFI_SERVICE) as WifiManager

    // Takes several seconds: call from a background thread
    @Suppress("DEPRECATION")
    fun check(host: String = "1.1.1.1", count: Int = 5): NetworkReport {
        val caps = cm.getNetworkCapabilities(cm.activeNetwork)
        val onWifi = caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
        val internet = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true
        val signal = if (onWifi) wifi.connectionInfo.rssi.takeIf { it > -127 } else null

        val output = try {
            val process = ProcessBuilder(
                "/system/bin/ping", "-c", "$count", "-W", "2", "-w", "${count + 5}", host
            ).redirectErrorStream(true).start()
            val text = process.inputStream.bufferedReader().readText()
            process.waitFor()
            text
        } catch (e: Exception) {
            ""
        }

        val times = Regex("time=([0-9.]+)").findAll(output)
            .map { it.groupValues[1].toDouble() }.toList()
        val loss = Regex("([0-9.]+)% packet loss").find(output)
            ?.groupValues?.get(1)?.toDouble()
        val ping = if (times.isEmpty()) null else times.average()
        val jitter = if (times.size < 2) null
            else times.zipWithNext { a, b -> abs(a - b) }.average()

        val dns = try {
            val start = System.nanoTime()
            InetAddress.getByName("google.com")
            (System.nanoTime() - start) / 1_000_000
        } catch (e: Exception) {
            null
        }

        return NetworkReport(onWifi, internet, signal, ping, jitter, loss, dns)
    }
}
