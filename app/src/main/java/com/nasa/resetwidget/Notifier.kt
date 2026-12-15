package com.nasa.resetwidget

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

object Notifier {
    const val CHANNEL_ID = "reminders"

    fun ensureChannel(c: Context) {
        if (Build.VERSION.SDK_INT >= 26) {
            val nm = c.getSystemService(NotificationManager::class.java)
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                val ch = NotificationChannel(
                    CHANNEL_ID, "Routine reminders", NotificationManager.IMPORTANCE_HIGH
                )
                ch.description = "Medicine, meal, water and walk reminders"
                ch.enableVibration(true)
                nm.createNotificationChannel(ch)
            }
        }
    }

    fun canPost(c: Context): Boolean {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(c, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) return false
        return NotificationManagerCompat.from(c).areNotificationsEnabled()
    }

    const val ACTION_DONE = "com.nasa.resetwidget.NOTIF_DONE"
    const val ACTION_WATER = "com.nasa.resetwidget.NOTIF_WATER"
    const val ACTION_SNOOZE = "com.nasa.resetwidget.NOTIF_SNOOZE"

    private fun actionIntent(
        c: Context, action: String, code: Int, notifId: Int,
        itemId: String, title: String, body: String, water: Boolean
    ): PendingIntent {
        val i = Intent(c, ActionReceiver::class.java).apply {
            this.action = action
            putExtra("notifId", notifId)
            putExtra("id", itemId)
            putExtra("title", title)
            putExtra("body", body)
            putExtra("water", water)
        }
        return PendingIntent.getBroadcast(
            c, code, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun show(
        c: Context, id: Int, title: String, body: String,
        itemId: String = "", isWater: Boolean = false
    ) {
        ensureChannel(c)
        if (!canPost(c)) return
        val open = Intent(c, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pi = PendingIntent.getActivity(
            c, 7, open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val builder = NotificationCompat.Builder(c, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notif)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setAutoCancel(true)
            .setContentIntent(pi)

        // Quick-reply buttons so you do not have to open the app
        if (itemId.isNotEmpty()) {
            if (isWater) {
                builder.addAction(0, "+250 ml", actionIntent(c, ACTION_WATER, id * 10 + 1, id, itemId, title, body, true))
            } else if (itemId != "glp") {
                builder.addAction(0, "Done", actionIntent(c, ACTION_DONE, id * 10 + 2, id, itemId, title, body, false))
            }
            builder.addAction(0, "Snooze 10 min", actionIntent(c, ACTION_SNOOZE, id * 10 + 3, id, itemId, title, body, isWater))
        }

        try {
            NotificationManagerCompat.from(c).notify(id, builder.build())
        } catch (e: SecurityException) {
            // permission revoked meanwhile
        }
    }
}
