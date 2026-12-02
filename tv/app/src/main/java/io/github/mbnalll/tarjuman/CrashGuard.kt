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
        // A start "breadcrumb" is cleared once the main screen stays up for a few
        // seconds. If it survives, the last start died (often a native crash that
        // the Java handler below cannot see).
        registerActivityLifecycleCallbacks(object : ActivityLifecycleCallbacks {
            override fun onActivityResumed(a: Activity) {
                if (a is com.metallic.chiaki.main.MainActivity) {
                    android.os.Handler(mainLooper).postDelayed({ startFile(this@TarjumanApp).delete() }, 5000)
                }
            }
            override fun onActivityCreated(a: Activity, b: Bundle?) {}
            override fun onActivityStarted(a: Activity) {}
            override fun onActivityPaused(a: Activity) {}
            override fun onActivityStopped(a: Activity) {}
            override fun onActivitySaveInstanceState(a: Activity, b: Bundle) {}
            override fun onActivityDestroyed(a: Activity) {}
        })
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
        fun startFile(app: android.content.Context) = File(app.filesDir, "starting.txt")

        /** This app's own recent log lines (includes native crash messages). */
        fun recentLog(): String = try {
            val p = Runtime.getRuntime().exec(arrayOf("logcat", "-d", "-v", "brief", "-t", "400"))
            val lines = p.inputStream.bufferedReader().readLines()
            lines.filter { l ->
                l.startsWith("E/") || l.startsWith("F/") || l.contains("Chiaki", true) ||
                l.contains("libc", true) || l.contains("DEBUG") || l.contains("AndroidRuntime")
            }.takeLast(150).joinToString("\n")
        } catch (e: Throwable) { "logcat unavailable: $e" }
    }
}

/** Entry point: shows the last crash if there is one, otherwise opens the app. */
class LaunchActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val file = TarjumanApp.crashFile(this)
        val start = TarjumanApp.startFile(this)
        if (!file.exists() && !start.exists()) {
            start.writeText("starting")
            startActivity(Intent(this, com.metallic.chiaki.main.MainActivity::class.java))
            finish()
            return
        }
        val version = try { packageManager.getPackageInfo(packageName, 0).versionName } catch (_: Throwable) { "?" }
        val text = "ترجمان $version — " + android.os.Build.MANUFACTURER + " " + android.os.Build.MODEL +
            ", Android " + android.os.Build.VERSION.RELEASE + " (SDK " + android.os.Build.VERSION.SDK_INT + ")\n" +
            "ABIs: " + android.os.Build.SUPPORTED_ABIS.joinToString() + "\n\n" +
            (if (file.exists()) file.readText() + "\n\n" else "التشغيل اللي قبل انقفل وهو يفتح (بدون خطأ Java).\n\n") +
            "---- log ----\n" + TarjumanApp.recentLog()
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
                start.writeText("starting")
                startActivity(Intent(this@LaunchActivity, com.metallic.chiaki.main.MainActivity::class.java))
                finish()
            }
            requestFocus()
        })
        setContentView(root)
    }
}
