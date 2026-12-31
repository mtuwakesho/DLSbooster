package com.brighton.dlsbooster

import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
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

    private fun findDls(): String? {
        val apps = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return packageManager.queryIntentActivities(apps, 0)
            .map { it.activityInfo.packageName }
            .firstOrNull { it.startsWith("com.firsttouchgames.dls") }
    }
}
