package com.brighton.dlsbooster

import android.content.Context
import android.graphics.Color
import android.os.Bundle
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object History {
    private fun prefs(context: Context) =
        context.getSharedPreferences("history", Context.MODE_PRIVATE)

    fun read(context: Context): String = prefs(context).getString("items", "") ?: ""

    fun add(context: Context, r: NetworkReport) {
        val time = SimpleDateFormat("dd MMM HH:mm:ss", Locale.US).format(Date())
        val ping = r.pingMs?.let { "${it.toInt()} ms" } ?: "n/a"
        val loss = r.lossPercent?.let { "${it.toInt()}%" } ?: "n/a"
        val entry = "$time  ${r.quality}  |  ping $ping  |  loss $loss"
        val items = (listOf(entry) + read(context).lines())
            .filter { it.isNotBlank() }
            .take(50)
        prefs(context).edit().putString("items", items.joinToString("\n")).apply()
    }

    fun clear(context: Context) {
        prefs(context).edit().clear().apply()
    }
}

class HistoryActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val items = TextView(this).apply {
            textSize = 15f
            setTextColor(Color.WHITE)
            setLineSpacing(16f, 1f)
            text = History.read(this@HistoryActivity).ifBlank { "No tests yet." }
        }

        val clear = Button(this).apply {
            text = "CLEAR HISTORY"
            setOnClickListener {
                History.clear(this@HistoryActivity)
                items.text = "No tests yet."
            }
        }

        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 48, 48, 48)
            addView(TextView(this@HistoryActivity).apply {
                text = "CONNECTION HISTORY"
                textSize = 20f
                setTextColor(Color.parseColor("#39FF88"))
                setPadding(0, 0, 0, 32)
            })
            addView(clear)
            addView(items)
        }

        setContentView(ScrollView(this).apply {
            setBackgroundColor(Color.parseColor("#05070D"))
            fitsSystemWindows = true
            addView(page)
        })
    }
}
