package com.brighton.dlsbooster

import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import java.util.Locale
import java.util.concurrent.Executors

class MainActivity : AppCompatActivity() {
    private val worker = Executors.newSingleThreadExecutor()
    private lateinit var monitor: NetworkMonitor

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        monitor = NetworkMonitor(this)

        val start = findViewById<Button>(R.id.start)
        val quality = findViewById<TextView>(R.id.quality)
        val details = findViewById<TextView>(R.id.details)

        start.setOnClickListener {
            start.isEnabled = false
            quality.text = "Testing..."
            details.text = "This takes a few seconds."
            worker.execute {
                val result = runCatching { monitor.check() }
                runOnUiThread {
                    start.isEnabled = true
                    result.onSuccess {
                        quality.text = it.quality
                        details.text = describe(it)
                    }.onFailure {
                        quality.text = "Test failed"
                        details.text = it.message ?: "Please try again."
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        val status = findViewById<TextView>(R.id.status)
        val launch = findViewById<Button>(R.id.launch)
        val dls = findDls()
        status.text = if (dls != null) "DLS found: $dls" else "DLS is not installed"
        launch.isEnabled = dls != null
        launch.setOnClickListener {
            dls?.let { name ->
                packageManager.getLaunchIntentForPackage(name)?.let { startActivity(it) }
            }
        }
    }

    override fun onDestroy() {
        worker.shutdownNow()
        super.onDestroy()
    }

    private fun describe(r: NetworkReport): String {
        fun ms(v: Double?) = v?.let { String.format(Locale.US, "%.0f ms", it) } ?: "n/a"
        val advice = when {
            !r.onWifi -> "Connect to WiFi before playing."
            !r.internet -> "WiFi has no internet. Check the router or your data bundle."
            (r.signalDbm ?: 0) < -70 -> "Weak signal. Move closer to the router."
            r.quality == "Unstable" || r.quality == "Poor" ->
                "Stop downloads and video streaming, then test again."
            r.quality == "Ping unavailable" -> "This network may block ping."
            else -> "Your connection looks ready for a match."
        }
        return listOf(
            "WiFi: ${if (r.onWifi) "Connected" else "Not connected"}",
            "Signal: ${r.signalDbm?.let { "$it dBm" } ?: "n/a"}",
            "Ping: ${ms(r.pingMs)}",
            "Jitter: ${ms(r.jitterMs)}",
            "Packet loss: ${r.lossPercent?.let { "${it.toInt()}%" } ?: "n/a"}",
            "DNS lookup: ${r.dnsMs?.let { "$it ms" } ?: "failed"}",
            "",
            advice
        ).joinToString("\n")
    }

    private fun findDls(): String? {
        val apps = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return packageManager.queryIntentActivities(apps, 0)
            .map { it.activityInfo.packageName }
            .firstOrNull { it.startsWith("com.firsttouchgames.dls") }
    }
}
