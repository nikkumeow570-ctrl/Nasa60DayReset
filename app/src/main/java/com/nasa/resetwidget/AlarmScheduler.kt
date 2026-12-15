package com.nasa.resetwidget

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import org.json.JSONArray
import java.util.Calendar

/** Schedules real system alarms so reminders fire even when the app is closed. */
object AlarmScheduler {
    private const val BASE_CODE = 1000
    private const val ONESHOT_CODE = 9001

    private fun alarmManager(c: Context) = c.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    private fun nextTrigger(hour: Int, minute: Int, dow: Int): Long {
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (cal.timeInMillis <= System.currentTimeMillis() + 1000) cal.add(Calendar.DAY_OF_YEAR, 1)
        if (dow in 0..6) {
            var guard = 0
            while (cal.get(Calendar.DAY_OF_WEEK) - 1 != dow && guard < 8) {
                cal.add(Calendar.DAY_OF_YEAR, 1)
                guard++
            }
        }
        return cal.timeInMillis
    }

    private fun schedule(am: AlarmManager, at: Long, pi: PendingIntent) {
        var exact = true
        if (Build.VERSION.SDK_INT >= 31) {
            exact = am.canScheduleExactAlarms()
        }
        try {
            if (exact) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            } else {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            }
        } catch (e: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        }
    }

    fun rescheduleAll(c: Context) {
        val p = WidgetStore.prefs(c)
        val am = alarmManager(c)
        val immutable = PendingIntent.FLAG_IMMUTABLE

        // cancel previously scheduled alarms
        val oldCount = p.getInt("alarm_count", 0)
        for (i in 0 until oldCount) {
            val old = PendingIntent.getBroadcast(
                c, BASE_CODE + i, Intent(c, AlarmReceiver::class.java),
                PendingIntent.FLAG_NO_CREATE or immutable
            )
            if (old != null) {
                am.cancel(old)
                old.cancel()
            }
        }

        val arr = try {
            JSONArray(p.getString("alarms_json", "[]"))
        } catch (e: Exception) {
            JSONArray()
        }

        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            val intent = Intent(c, AlarmReceiver::class.java).apply {
                putExtra("id", o.optString("id"))
                putExtra("title", o.optString("title"))
                putExtra("body", o.optString("body"))
                putExtra("water", o.optBoolean("water", false))
                putExtra("notifId", BASE_CODE + i)
            }
            val pi = PendingIntent.getBroadcast(
                c, BASE_CODE + i, intent, PendingIntent.FLAG_UPDATE_CURRENT or immutable
            )
            schedule(am, nextTrigger(o.optInt("h"), o.optInt("m"), o.optInt("dow", -1)), pi)
        }
        p.edit().putInt("alarm_count", arr.length()).apply()
    }

    fun scheduleOneShot(c: Context, atMillis: Long, title: String, body: String) {
        val intent = Intent(c, AlarmReceiver::class.java).apply {
            putExtra("title", title)
            putExtra("body", body)
            putExtra("oneshot", true)
            putExtra("notifId", ONESHOT_CODE)
        }
        val pi = PendingIntent.getBroadcast(
            c, ONESHOT_CODE, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        schedule(alarmManager(c), atMillis, pi)
    }

    /** Re-shows the same reminder (with its buttons) after [minutes]. */
    fun scheduleSnooze(
        c: Context, notifId: Int, itemId: String, title: String, body: String,
        isWater: Boolean, minutes: Int
    ) {
        val intent = Intent(c, AlarmReceiver::class.java).apply {
            putExtra("id", itemId)
            putExtra("title", title)
            putExtra("body", body)
            putExtra("water", isWater)
            putExtra("oneshot", true)
            putExtra("notifId", notifId)
        }
        val pi = PendingIntent.getBroadcast(
            c, 9100 + (notifId % 50), intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        schedule(alarmManager(c), System.currentTimeMillis() + minutes * 60_000L, pi)
    }

    fun cancelOneShot(c: Context) {
        val pi = PendingIntent.getBroadcast(
            c, ONESHOT_CODE, Intent(c, AlarmReceiver::class.java),
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pi != null) {
            alarmManager(c).cancel(pi)
            pi.cancel()
        }
    }
}
