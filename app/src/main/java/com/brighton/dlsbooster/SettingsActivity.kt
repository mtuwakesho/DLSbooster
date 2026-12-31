package com.brighton.dlsbooster

import android.content.Context
import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.SwitchCompat

class AppSettings(context: Context) {
    val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    fun isOn(key: String) =
        prefs.getBoolean(key, key !in setOf("auto", "battery", "background"))

    fun choice(key: String, default: String) = prefs.getString(key, default) ?: default
}

class SettingsActivity : AppCompatActivity() {
    private lateinit var settings: AppSettings
    private lateinit var list: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        settings = AppSettings(this)
        list = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 48, 48, 48)
        }
        setContentView(ScrollView(this).apply {
            setBackgroundColor(Color.parseColor("#05070D"))
            fitsSystemWindows = true
            addView(list)
        })

        title("ADVANCED SETTINGS")
        toggle("auto", "Automatic connection monitoring")
        toggle("prepare", "Check network before opening DLS")
        toggle("ping", "Live ping monitoring")
        toggle("loss", "Packet loss monitoring")
        toggle("alerts", "Connection stability alerts")
        toggle("signal", "WiFi signal monitoring")
        toggle("dns", "DNS diagnostics")
        toggle("battery", "Battery-saving mode")
        toggle("background", "Background monitoring")
        toggle("notify", "Notifications")

        title("NETWORK")
        picker("interval", "Check every (seconds)", listOf("15", "30", "60"), "30")
        picker("count", "Pings per test", listOf("5", "10", "20"), "5")
        picker("host", "Ping server", listOf("1.1.1.1", "8.8.8.8"), "1.1.1.1")
        picker("sensitivity", "Alert sensitivity", listOf("Low", "Medium", "High"), "Medium")
    }

    private fun title(text: String) {
        list.addView(TextView(this).apply {
            this.text = text
            textSize = 20f
            setTextColor(Color.parseColor("#39FF88"))
            setPadding(0, 32, 0, 24)
        })
    }

    private fun toggle(key: String, label: String) {
        list.addView(SwitchCompat(this).apply {
            text = label
            textSize = 16f
            setTextColor(Color.WHITE)
            minHeight = 130
            isChecked = settings.isOn(key)
            setOnCheckedChangeListener { _, on ->
                settings.prefs.edit().putBoolean(key, on).apply()
            }
        })
    }

    private fun picker(key: String, label: String, options: List<String>, default: String) {
        list.addView(TextView(this).apply {
            text = label
            setTextColor(Color.parseColor("#33C3FF"))
            setPadding(0, 24, 0, 0)
        })
        val spinner = Spinner(this)
        spinner.adapter =
            ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, options)
        spinner.setSelection(options.indexOf(settings.choice(key, default)).coerceAtLeast(0))
        spinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(p: AdapterView<*>?, v: View?, pos: Int, id: Long) {
                settings.prefs.edit().putString(key, options[pos]).apply()
            }
            override fun onNothingSelected(p: AdapterView<*>?) {}
        }
        list.addView(spinner)
    }
}
