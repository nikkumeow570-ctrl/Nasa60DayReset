package com.nasa.resetwidget

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val title = intent.getStringExtra("title") ?: return
        val body = intent.getStringExtra("body") ?: ""
        val isWater = intent.getBooleanExtra("water", false)
        val oneShot = intent.getBooleanExtra("oneshot", false)
        val notifId = intent.getIntExtra("notifId", 1)
        val itemId = intent.getStringExtra("id") ?: ""

        val skip = isWater && WidgetStore.getWater(context) >= WidgetStore.WATER_GOAL
        if (!skip) Notifier.show(context, notifId, title, body, itemId, isWater)

        // set up tomorrow's (or next week's) occurrence
        if (!oneShot) AlarmScheduler.rescheduleAll(context)
        ResetWidgetProvider.updateAllWidgets(context)
    }
}
