package com.nasa.resetwidget

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Re-arms all alarms after reboot, app update, or clock/timezone change. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        AlarmScheduler.rescheduleAll(context)
        ResetWidgetProvider.updateAllWidgets(context)
    }
}
