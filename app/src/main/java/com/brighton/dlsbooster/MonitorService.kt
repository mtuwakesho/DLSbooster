package com.brighton.dlsbooster

import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.ConnectivityManager
import android.net.Network
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

class MonitorService : Service() {
    companion object {
        var running = false
            private set
    }

    private val worker = Executors.newSingleThreadScheduledExecutor()
    private lateinit var cm: ConnectivityManager
    private var lastProblem: String? = null

    private val callback = object : ConnectivityManager.NetworkCallback() {
        override fun onLost(network: Network) {
            runCatching { worker.execute { report("Connection lost") } }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == "stop") {
            stopSelf()
            return START_NOT_STICKY
        }
        if (running) return START_NOT_STICKY
        running = true
        createChannels()

        val stop = PendingIntent.getService(
            this, 1, Intent(this, MonitorService::class.java).setAction("stop"),
            PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(this, "monitor")
            .setSmallIcon(android.R.drawable.stat_notify_sync)
            .setContentTitle("DLS connection monitor is on")
            .setContentIntent(openApp())
            .addAction(0, "STOP", stop)
            .setOngoing(true)
            .build()
        val type = if (Build.VERSION.SDK_INT >= 34)
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE else 0
        ServiceCompat.startForeground(this, 1, notification, type)

        cm = getSystemService(CONNECTIVITY_SERVICE) as ConnectivityManager
        cm.registerDefaultNetworkCallback(callback)

        val settings = AppSettings(this)
        var seconds = settings.choice("interval", "30").toLong()
        if (settings.isOn("battery")) seconds = maxOf(seconds, 60L)
        val monitor = NetworkMonitor(this)

        worker.scheduleWithFixedDelay({
            runCatching {
                val r = monitor.check(settings.choice("host", "1.1.1.1"), 5)
                val level = settings.choice("sensitivity", "Medium")
                val problem = when {
                    !r.onWifi -> "WiFi disconnected"
                    !r.internet -> "No internet"
                    r.quality == "Poor" -> "Poor connection"
                    level != "Low" && r.quality == "Unstable" -> "Unstable connection"
                    level == "High" && (r.pingMs ?: 0.0) > 100 -> "High ping"
                    else -> null
                }
                if (problem != lastProblem) History.add(this, r)
                report(problem)
            }
        }, 0, seconds, TimeUnit.SECONDS)

        return START_NOT_STICKY
    }

    // Alerts only when the connection state changes
    private fun report(problem: String?) {
        if (problem == lastProblem) return
        lastProblem = problem
        val settings = AppSettings(this)
        if (!settings.isOn("alerts") || !settings.isOn("notify")) return
        val alert = NotificationCompat.Builder(this, "alerts")
            .setSmallIcon(android.R.drawable.stat_sys_warning)
            .setContentTitle(problem ?: "Connection recovered")
            .setContentIntent(openApp())
            .setAutoCancel(true)
            .build()
        runCatching { NotificationManagerCompat.from(this).notify(2, alert) }
    }

    private fun openApp() = PendingIntent.getActivity(
        this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE
    )

    private fun createChannels() {
        val manager = NotificationManagerCompat.from(this)
        manager.createNotificationChannel(
            NotificationChannelCompat.Builder("monitor", NotificationManagerCompat.IMPORTANCE_LOW)
                .setName("Monitoring").build()
        )
        manager.createNotificationChannel(
            NotificationChannelCompat.Builder("alerts", NotificationManagerCompat.IMPORTANCE_HIGH)
                .setName("Connection alerts").build()
        )
    }

    override fun onDestroy() {
        if (running) cm.unregisterNetworkCallback(callback)
        running = false
        worker.shutdownNow()
        super.onDestroy()
    }
}
