package com.nasa.resetwidget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews

class ResetWidgetProvider : AppWidgetProvider() {

    companion object {
        const val ACTION_ADD_WATER = "com.nasa.resetwidget.ACTION_ADD_WATER"
        const val ACTION_MARK_DONE = "com.nasa.resetwidget.ACTION_MARK_DONE"
        const val ACTION_REFRESH = "com.nasa.resetwidget.ACTION_REFRESH"
        const val EXTRA_ITEM_ID = "item_id"

        fun updateAllWidgets(context: Context) {
            val mgr = AppWidgetManager.getInstance(context)
            val ids = mgr.getAppWidgetIds(ComponentName(context, ResetWidgetProvider::class.java))
            for (id in ids) updateAppWidget(context, mgr, id)
        }

        fun updateAppWidget(context: Context, mgr: AppWidgetManager, appWidgetId: Int) {
            val views = RemoteViews(context.packageName, R.layout.widget_reset)
            val items = WidgetStore.routine(context)
            val (current, next) = WidgetStore.currentAndNext(context)
            val water = WidgetStore.getWater(context)
            val doneCount = items.count { it.id in WidgetStore.doneSet(context) }

            val focus = current ?: next
            if (items.isEmpty()) {
                views.setTextViewText(R.id.tvSlotBadge, "Setup needed")
                views.setTextViewText(R.id.tvTaskTitle, "Open the app once")
                views.setTextViewText(R.id.tvTaskDetail, "Reminders will sync to this widget")
                views.setTextViewText(R.id.tvUpNext, "")
            } else if (focus == null) {
                views.setTextViewText(R.id.tvSlotBadge, "$doneCount/${items.size} done")
                views.setTextViewText(R.id.tvTaskTitle, "All done for today ✅")
                views.setTextViewText(R.id.tvTaskDetail, "Great work — log sleep & weight in the app")
                views.setTextViewText(R.id.tvUpNext, "")
            } else {
                views.setTextViewText(
                    R.id.tvSlotBadge,
                    "${focus.timeLabel()} • $doneCount/${items.size}"
                )
                views.setTextViewText(R.id.tvTaskTitle, focus.title)
                views.setTextViewText(R.id.tvTaskDetail, focus.body)
                val upcoming = if (current != null) next else items.firstOrNull {
                    it.minutes > focus.minutes && it.id !in WidgetStore.doneSet(context)
                }
                views.setTextViewText(
                    R.id.tvUpNext,
                    if (upcoming != null) "Next: ${upcoming.timeLabel()} — ${upcoming.title}"
                    else "Last routine item of the day"
                )
            }

            views.setTextViewText(R.id.tvWaterStatus, "💧 $water / ${WidgetStore.WATER_GOAL} ml")
            views.setProgressBar(
                R.id.pbWater, WidgetStore.WATER_GOAL,
                water.coerceAtMost(WidgetStore.WATER_GOAL), false
            )
            views.setTextViewText(R.id.btnDone, "✓ Mark Done")

            val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE

            val waterIntent = Intent(context, ResetWidgetProvider::class.java).apply {
                action = ACTION_ADD_WATER
            }
            views.setOnClickPendingIntent(
                R.id.btnWater250, PendingIntent.getBroadcast(context, 101, waterIntent, flags)
            )

            val doneIntent = Intent(context, ResetWidgetProvider::class.java).apply {
                action = ACTION_MARK_DONE
                if (focus != null) putExtra(EXTRA_ITEM_ID, focus.id)
            }
            views.setOnClickPendingIntent(
                R.id.btnDone, PendingIntent.getBroadcast(context, 102, doneIntent, flags)
            )

            val refreshIntent = Intent(context, ResetWidgetProvider::class.java).apply {
                action = ACTION_REFRESH
            }
            views.setOnClickPendingIntent(
                R.id.btnRefresh, PendingIntent.getBroadcast(context, 103, refreshIntent, flags)
            )

            val openIntent = Intent(context, MainActivity::class.java)
            views.setOnClickPendingIntent(
                R.id.widgetHeader, PendingIntent.getActivity(context, 104, openIntent, flags)
            )

            mgr.updateAppWidget(appWidgetId, views)
        }
    }

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (id in appWidgetIds) updateAppWidget(context, appWidgetManager, id)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            ACTION_ADD_WATER -> {
                WidgetStore.addWaterFromWidget(context, 250)
                updateAllWidgets(context)
            }
            ACTION_MARK_DONE -> {
                val id = intent.getStringExtra(EXTRA_ITEM_ID)
                if (!id.isNullOrEmpty()) WidgetStore.markDoneFromWidget(context, id)
                updateAllWidgets(context)
            }
            ACTION_REFRESH -> updateAllWidgets(context)
        }
    }
}
