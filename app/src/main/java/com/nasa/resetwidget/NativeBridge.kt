package com.nasa.resetwidget

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.webkit.JavascriptInterface
import android.widget.Toast
import androidx.core.content.FileProvider
import java.io.File
import java.util.concurrent.Executors

/** Functions the web app can call through `window.Android`. */
class NativeBridge(private val activity: MainActivity) {

    private val ctx: Context get() = activity.applicationContext

    // Heavy work (alarms, widget redraw) runs off the bridge thread so taps in the app never wait for it.
    private val bg = Executors.newSingleThreadExecutor()

    @JavascriptInterface
    fun setAlarms(json: String) {
        WidgetStore.prefs(ctx).edit().putString("alarms_json", json).apply()
        bg.execute {
            AlarmScheduler.rescheduleAll(ctx)
            ResetWidgetProvider.updateAllWidgets(ctx)
        }
    }

    @JavascriptInterface
    fun syncState(date: String, water: Int, doneCsv: String) {
        WidgetStore.setWater(ctx, date, water)
        WidgetStore.setDoneFromWeb(ctx, date, doneCsv)
        bg.execute { ResetWidgetProvider.updateAllWidgets(ctx) }
    }

    @JavascriptInterface
    fun consumeWidgetChanges(): String = WidgetStore.consumePending(ctx)

    @JavascriptInterface
    fun notificationsEnabled(): Boolean = Notifier.canPost(ctx)

    @JavascriptInterface
    fun requestNotifPermission() {
        activity.runOnUiThread { activity.requestNotificationPermission() }
    }

    @JavascriptInterface
    fun notifyNow(title: String, body: String) {
        Notifier.show(ctx, (System.currentTimeMillis() % 100000).toInt() + 20000, title, body)
    }

    @JavascriptInterface
    fun scheduleOneShot(atMillis: Double, title: String, body: String) {
        AlarmScheduler.scheduleOneShot(ctx, atMillis.toLong(), title, body)
    }

    @JavascriptInterface
    fun cancelOneShot() {
        AlarmScheduler.cancelOneShot(ctx)
    }

    @JavascriptInterface
    fun copyText(text: String) {
        activity.runOnUiThread {
            val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("60-Day Reset", text))
            Toast.makeText(activity, "Copied to clipboard", Toast.LENGTH_SHORT).show()
        }
    }

    /** Writes a text file and opens the Android share sheet (Save to Drive / Files / WhatsApp...). */
    @JavascriptInterface
    fun saveFile(name: String, mime: String, content: String) {
        activity.runOnUiThread {
            try {
                val dir = File(activity.cacheDir, "exports")
                dir.mkdirs()
                val safe = name.replace(Regex("[^A-Za-z0-9._-]"), "_")
                val f = File(dir, safe)
                f.writeText(content, Charsets.UTF_8)
                val uri = FileProvider.getUriForFile(activity, activity.packageName + ".fileprovider", f)
                val send = Intent(Intent.ACTION_SEND).apply {
                    type = mime.substringBefore(';')
                    putExtra(Intent.EXTRA_STREAM, uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                activity.startActivity(Intent.createChooser(send, "Save / share $safe"))
            } catch (e: Exception) {
                Toast.makeText(activity, "Could not export file: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }
}
