package com.nasa.resetwidget

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/** One routine item (taken from the reminder list the web app syncs down). */
data class RoutineItem(
    val id: String,
    val title: String,
    val body: String,
    val hour: Int,
    val minute: Int
) {
    val minutes: Int get() = hour * 60 + minute

    fun timeLabel(): String {
        val h12 = if (hour % 12 == 0) 12 else hour % 12
        val ampm = if (hour < 12) "AM" else "PM"
        return String.format(Locale.US, "%d:%02d %s", h12, minute, ampm)
    }
}

/** Shared state between the web app (via NativeBridge), alarms and the home-screen widget. */
object WidgetStore {
    const val PREFS_NAME = "reset_native_prefs"
    const val WATER_GOAL = 3500

    fun prefs(c: Context): SharedPreferences =
        c.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun todayKey(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    fun nowMinutes(): Int {
        val cal = Calendar.getInstance()
        return cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
    }

    // ---------- Routine ----------
    fun routine(c: Context): List<RoutineItem> {
        val out = ArrayList<RoutineItem>()
        try {
            val arr = JSONArray(prefs(c).getString("alarms_json", "[]"))
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                if (!o.optBoolean("routine", false)) continue
                out.add(
                    RoutineItem(
                        o.optString("id"),
                        o.optString("title"),
                        o.optString("body"),
                        o.optInt("h"),
                        o.optInt("m")
                    )
                )
            }
        } catch (e: Exception) {
            // ignore bad data
        }
        return out.sortedBy { it.minutes }
    }

    // ---------- Water ----------
    fun getWater(c: Context): Int = prefs(c).getInt("water_${todayKey()}", 0)

    fun setWater(c: Context, date: String, ml: Int) {
        prefs(c).edit().putInt("water_$date", ml.coerceAtLeast(0)).apply()
    }

    /** Called by the widget: updates the display value AND queues the delta for the web app. */
    fun addWaterFromWidget(c: Context, delta: Int) {
        val p = prefs(c)
        val d = todayKey()
        val now = p.getInt("water_$d", 0)
        val pending = p.getInt("pending_water_$d", 0)
        p.edit()
            .putInt("water_$d", (now + delta).coerceAtLeast(0))
            .putInt("pending_water_$d", pending + delta)
            .apply()
    }

    // ---------- Done ids ----------
    private fun csvToSet(s: String?): MutableSet<String> =
        (s ?: "").split(",").filter { it.isNotBlank() }.toMutableSet()

    fun doneSet(c: Context, date: String = todayKey()): Set<String> =
        csvToSet(prefs(c).getString("done_$date", ""))

    fun setDoneFromWeb(c: Context, date: String, csv: String) {
        // keep ids the widget marked that the web app has not consumed yet
        val pending = csvToSet(prefs(c).getString("pending_done_$date", ""))
        val merged = csvToSet(csv)
        merged.addAll(pending)
        prefs(c).edit().putString("done_$date", merged.joinToString(",")).apply()
    }

    fun markDoneFromWidget(c: Context, id: String) {
        val p = prefs(c)
        val d = todayKey()
        val done = csvToSet(p.getString("done_$d", ""))
        done.add(id)
        val pending = csvToSet(p.getString("pending_done_$d", ""))
        pending.add(id)
        p.edit()
            .putString("done_$d", done.joinToString(","))
            .putString("pending_done_$d", pending.joinToString(","))
            .apply()
    }

    /** Returns JSON array [{date, water, done:[...]}] of widget changes and clears them. */
    fun consumePending(c: Context): String {
        val p = prefs(c)
        val dates = java.util.TreeSet<String>()
        for (k in p.all.keys) {
            if (k.startsWith("pending_water_")) dates.add(k.removePrefix("pending_water_"))
            else if (k.startsWith("pending_done_")) dates.add(k.removePrefix("pending_done_"))
        }
        val arr = JSONArray()
        val ed = p.edit()
        for (d in dates) {
            val o = JSONObject()
            o.put("date", d)
            o.put("water", p.getInt("pending_water_$d", 0))
            val da = JSONArray()
            csvToSet(p.getString("pending_done_$d", "")).forEach { da.put(it) }
            o.put("done", da)
            arr.put(o)
            ed.remove("pending_water_$d")
            ed.remove("pending_done_$d")
        }
        ed.apply()
        return arr.toString()
    }

    /**
     * Current = most recent due item not yet done; Next = first item after now.
     */
    fun currentAndNext(c: Context): Pair<RoutineItem?, RoutineItem?> {
        val items = routine(c)
        val now = nowMinutes()
        val done = doneSet(c)
        val current = items.lastOrNull { it.minutes <= now && it.id !in done }
        val next = items.firstOrNull { it.minutes > now && it.id !in done }
        return Pair(current, next)
    }
}
