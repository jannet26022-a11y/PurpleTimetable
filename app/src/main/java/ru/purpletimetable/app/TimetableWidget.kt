package ru.purpletimetable.app

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.widget.RemoteViews
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors

class TimetableWidget : AppWidgetProvider() {
    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val prefs = context.getSharedPreferences("timetable", 0)
        when (intent.action) {
            ACTION_DAY -> prefs.edit().putInt("day", intent.getIntExtra("day", 1).coerceIn(1, 6)).apply()
            ACTION_REFRESH -> {
                Executors.newSingleThreadExecutor().execute {
                    TimetableData.refresh(context)
                    updateAll(context)
                }
                return
            }
        }
        updateAll(context)
    }
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) { ids.forEach { render(context, manager, it) } }
    companion object {
        const val ACTION_DAY = "ru.purpletimetable.app.DAY"
        const val ACTION_REFRESH = "ru.purpletimetable.app.REFRESH"
        fun updateAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, TimetableWidget::class.java))
            ids.forEach { render(context, manager, it) }
        }
        private fun pending(context: Context, action: String, request: Int, day: Int? = null): PendingIntent {
            val i = Intent(context, TimetableWidget::class.java).setAction(action)
            if (day != null) i.putExtra("day", day)
            return PendingIntent.getBroadcast(context, request, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        }
        private fun render(context: Context, manager: AppWidgetManager, id: Int) {
            val prefs = context.getSharedPreferences("timetable", 0)
            val day = prefs.getInt("day", Calendar.getInstance().get(Calendar.DAY_OF_WEEK).let { if (it in 2..7) it - 1 else 1 }).coerceIn(1, 6)
            val data = TimetableData.all(context)[day] ?: return
            val views = RemoteViews(context.packageName, R.layout.widget_timetable)
            views.setTextViewText(R.id.day_title, data.title)
            views.setOnClickPendingIntent(R.id.refresh_button, pending(context, ACTION_REFRESH, 100))
            val labels = listOf("ПН", "ВТ", "СР", "ЧТ", "ПТ", "СБ")
            views.removeAllViews(R.id.day_buttons)
            labels.forEachIndexed { index, label ->
                val button = RemoteViews(context.packageName, R.layout.widget_day_button)
                button.setTextViewText(R.id.day_text, label)
                button.setTextColor(R.id.day_text, if (index + 1 == day) Color.WHITE else Color.rgb(207, 176, 222))
                button.setInt(R.id.day_text, "setBackgroundColor", if (index + 1 == day) Color.rgb(112, 64, 135) else Color.TRANSPARENT)
                button.setOnClickPendingIntent(R.id.day_text, pending(context, ACTION_DAY, 200 + index, index + 1))
                views.addView(R.id.day_buttons, button)
            }
            views.removeAllViews(R.id.lessons_container)
            val slots = data.lessons.groupBy { it.slot }.toSortedMap()
            val groups = mutableListOf<List<Lesson>>()
            data.lessons.forEach { lesson ->
                val last = groups.lastOrNull()
                if (last != null && last.last().subject == lesson.subject && last.last().room == lesson.room && lesson.subject.isNotBlank() && lesson.subject != "ОБЕД") groups[groups.lastIndex] = last + lesson
                else groups.add(listOf(lesson))
            }
            val timeIndexBySlot = mapOf(1 to 0, 3 to 1, 5 to 2, 6 to 3, 7 to 4, 9 to 5)
            val now = SimpleDateFormat("HH:mm", Locale.ROOT).format(Date())
            val displayGroups = groups.filter { it.first().subject.isNotBlank() || it.first().slot == 5 }.take(5)
            val activeIndex = displayGroups.indexOfFirst { g ->
                val t = BellTimes.blocks(context).getOrNull(timeIndexBySlot[g.first().slot] ?: 0) ?: ("" to "")
                t.first.isNotBlank() && now >= t.first && now <= t.second
            }
            val nextIndex = if (activeIndex >= 0) -1 else displayGroups.indexOfFirst { g ->
                val t = BellTimes.blocks(context).getOrNull(timeIndexBySlot[g.first().slot] ?: 0) ?: ("" to "")
                t.first.isNotBlank() && now < t.first
            }
            displayGroups.forEachIndexed { groupIndex, group ->
                val first = group.first()
                val ti = timeIndexBySlot[first.slot] ?: 0
                val times = BellTimes.blocks(context).getOrNull(ti) ?: ("" to "")
                val state = if (groupIndex == activeIndex) "СЕЙЧАС" else if (groupIndex == nextIndex) "ДАЛЕЕ" else ""
                val row = RemoteViews(context.packageName, android.R.layout.simple_list_item_2)
                val title = if (first.subject == "ОБЕД") "ОБЕД" else first.subject
                val time = if (times.first.isBlank()) "" else "${times.first}–${times.second}"
                val room = if (first.room.isBlank()) "" else " · ${first.room}"
                val note = NotesData.get(context, day, first.slot)
                val noteSuffix = note?.let { " · 📝 " + (if (it.text.length > 28) it.text.take(27) + "…" else it.text) } ?: ""
                row.setTextViewText(android.R.id.text1, "$title$room$noteSuffix")
                row.setTextViewText(android.R.id.text2, "$time  $state")
                row.setTextColor(android.R.id.text1, Color.rgb(244, 228, 250))
                row.setTextColor(android.R.id.text2, if (state.isNotBlank()) Color.rgb(221, 168, 245) else Color.rgb(190, 160, 205))
                views.addView(R.id.lessons_container, row)
            }
            val updated = prefs.getLong("updated", 0L)
            views.setTextViewText(R.id.footer_label, if (updated == 0L) "Нажми ↻ для обновления · офлайн-копия" else "Обновлено: ${SimpleDateFormat("dd.MM HH:mm", Locale.getDefault()).format(Date(updated))}")
            manager.updateAppWidget(id, views)
        }
    }
}
