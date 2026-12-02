// SPDX-License-Identifier: AGPL-3.0-only
package io.github.mbnalll.tarjuman

import android.app.Activity
import android.app.Application
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.io.File

/** Saves any crash so the next launch can show it (testers have no logcat on a TV). */
class TarjumanApp : Application() {
    override fun onCreate() {
        super.onCreate()
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, e ->
            try {
                crashFile(this).writeText(
                    "Tarjuman TV crash\n" +
                    "Android ${android.os.Build.VERSION.RELEASE} (SDK ${android.os.Build.VERSION.SDK_INT}), " +
                    "${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}\n\n" +
                    android.util.Log.getStackTraceString(e))
            } catch (_: Throwable) {}
            previous?.uncaughtException(thread, e)
        }
    }

    companion object {
        fun crashFile(app: android.content.Context) = File(app.filesDir, "last_crash.txt")
    }
}

/** Entry point: shows the last crash if there is one, otherwise opens the app. */
class LaunchActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val file = TarjumanApp.crashFile(this)
        if (!file.exists()) {
            startActivity(Intent(this, com.metallic.chiaki.main.MainActivity::class.java))
            finish()
            return
        }
        val text = file.readText()
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.rgb(14, 15, 19))
            setPadding(48, 32, 48, 32)
        }
        root.addView(TextView(this).apply {
            setText("صار خطأ في ترجمان. صوّر هالشاشة وأرسلها.")
            setTextColor(Color.rgb(242, 181, 68))
            textSize = 22f
            gravity = Gravity.START
        })
        root.addView(ScrollView(this).apply {
            addView(TextView(this@LaunchActivity).apply {
                setText(text)
                setTextColor(Color.WHITE)
                textSize = 13f
                typeface = android.graphics.Typeface.MONOSPACE
            })
        }, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
        root.addView(Button(this).apply {
            setText("حذف الخطأ وفتح التطبيق")
            setOnClickListener {
                file.delete()
                startActivity(Intent(this@LaunchActivity, com.metallic.chiaki.main.MainActivity::class.java))
                finish()
            }
            requestFocus()
        })
        setContentView(root)
    }
}
