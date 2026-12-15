package com.nasa.resetwidget

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationManagerCompat

/** Handles the Done / +250 ml / Snooze buttons on reminder notifications. */
class ActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val notifId = intent.getIntExtra("notifId", 0)
        val itemId = intent.getStringExtra("id") ?: ""
        val title = intent.getStringExtra("title") ?: ""
        val body = intent.getStringExtra("body") ?: ""
        val isWater = intent.getBooleanExtra("water", false)

        when (intent.action) {
            Notifier.ACTION_DONE -> {
                if (itemId.isNotEmpty()) WidgetStore.markDoneFromWidget(context, itemId)
            }
            Notifier.ACTION_WATER -> WidgetStore.addWaterFromWidget(context, 250)
            Notifier.ACTION_SNOOZE -> {
                AlarmScheduler.scheduleSnooze(context, notifId, itemId, title, body, isWater, 10)
            }
        }
        NotificationManagerCompat.from(context).cancel(notifId)
        ResetWidgetProvider.updateAllWidgets(context)
    }
}
