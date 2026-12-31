package com.brighton.dlsbooster

import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import java.util.Locale
import java.util.concurrent.Executors

class MainActivity : AppCompatActivity() {
    private val worker = Executors.newSingleThreadExecutor()
    private lateinit var monitor: NetworkMonitor
    private lateinit var settings: AppSettings
    private lateinit var start: Button
    private lateinit var launch: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        monitor = NetworkMonitor(this)
        settings = AppSettings(this)
        start = findViewById(R.id.start)
        launch = findViewById(R.id.launch)

        start.setOnClickListener { runTest {} }
        findViewById<Button>(R.id.settings).setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }
        findViewById<Button>(R.id.history).setOnClickListener {
            startActivity(Intent(this, HistoryActivity::class.java))
        }
    }

    override fun onResume() {
        super.onResume()
        val dls = findDls()
        findViewById<TextView>(R.id.status).text =
            if (dls != null) "DLS found: $dls" else "DLS is not installed"
        launch.isEnabled = dls != null && start.isEnabled
        launch.setOnClickListener {
            if (dls == null) return@setOnClickListener
            if (!settings.isOn("prepare")) openGame(dls)
            else runTest { report ->
                AlertDialog.Builder(this)
                    .setTitle("Connection: ${report.quality}")
                    .setMessage(describe(report))
                    .setPositiveButton("Open DLS") { _, _ -> openGame(dls) }
                    .setNegativeButton("Cancel", null)
                    .show()
            }
        }
    }

    override fun onDestroy() {
        worker.shutdownNow()
        super.onDestroy()
    }

    private fun runTest(done: (NetworkReport) -> Unit) {
        val quality = findViewById<TextView>(R.id.quality)
        val details = findViewById<TextView>(R.id.details)
        start.isEnabled = false
        launch.isEnabled = false
        quality.text = "Testing..."
        details.text = "Please wait."
        val host = settings.choice("host", "1.1.1.1")
        val count = settings.choice("count", "5").toInt()

        worker.execute {
            val result = runCatching { monitor.check(host, count) }
            runOnUiThread {
                if (isDestroyed) return@runOnUiThread
                start.isEnabled = true
                launch.isEnabled = findDls() != null
                result.onSuccess {
                    History.add(this, it)
                    quality.text = it.quality
                    details.text = describe(it)
                    if (!isFinishing) done(it)
                }.onFailure {
                    quality.text = "Test failed"
                    details.text = it.message ?: "Please try again."
                }
            }
        }
    }

    private fun openGame(name: String) {
        packageManager.getLaunchIntentForPackage(name)?.let { startActivity(it) }
    }

    private fun describe(r: NetworkReport): String {
        fun ms(v: Double?) = v?.let { String.format(Locale.US, "%.0f ms", it) } ?: "n/a"
        val lines = mutableListOf("WiFi: ${if (r.onWifi) "Connected" else "Not connected"}")
        if (settings.isOn("signal"))
            lines.add("Signal: ${r.signalDbm?.let { "$it dBm" } ?: "n/a"}")
        if (settings.isOn("ping")) {
            lines.add("Ping: ${ms(r.pingMs)}")
            lines.add("Jitter: ${ms(r.jitterMs)}")
        }
        if (settings.isOn("loss"))
            lines.add("Packet loss: ${r.lossPercent?.let { "${it.toInt()}%" } ?: "n/a"}")
        if (settings.isOn("dns"))
            lines.add("DNS lookup: ${r.dnsMs?.let { "$it ms" } ?: "failed"}")

        lines.add("")
        lines.add(
            when {
                !r.onWifi -> "Connect to WiFi before playing."
                !r.internet -> "WiFi has no internet. Check the router or your data bundle."
                (r.signalDbm ?: 0) < -70 -> "Weak signal. Move closer to the router."
                r.quality == "Unstable" || r.quality == "Poor" ->
                    "Stop downloads and video streaming, then test again."
                r.quality == "Ping unavailable" -> "This network may block ping."
                else -> "Your connection looks ready for a match."
            }
        )
        return lines.joinToString("\n")
    }

    private fun findDls(): String? {
        val apps = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return packageManager.queryIntentActivities(apps, 0)
            .map { it.activityInfo.packageName }
            .firstOrNull { it.startsWith("com.firsttouchgames.dls") }
    }
                      }
