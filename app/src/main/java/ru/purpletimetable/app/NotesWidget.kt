package ru.purpletimetable.app

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.view.View
import android.widget.RemoteViews

class NotesWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) { ids.forEach { render(context, manager, it) } }
    companion object {
        fun updateAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, NotesWidget::class.java))
            ids.forEach { render(context, manager, it) }
        }
        private fun render(context: Context, manager: AppWidgetManager, id: Int) {
            val views = RemoteViews(context.packageName, R.layout.widget_notes)
            val openApp = PendingIntent.getActivity(
                context, 300, Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_notes_root, openApp)
            val dayShort = listOf("", "ПН", "ВТ", "СР", "ЧТ", "ПТ", "СБ")
            val notes = NotesData.all(context).values.sortedWith(compareBy({ it.day }, { it.slot }))
            views.removeAllViews(R.id.notes_container)
            if (notes.isEmpty()) {
                views.setViewVisibility(R.id.notes_empty, View.VISIBLE)
            } else {
                views.setViewVisibility(R.id.notes_empty, View.GONE)
                notes.take(10).forEach { note ->
                    val row = RemoteViews(context.packageName, android.R.layout.simple_list_item_2)
                    row.setTextViewText(android.R.id.text1, "${dayShort.getOrElse(note.day) { "" }} · ${note.subject}")
                    row.setTextViewText(android.R.id.text2, note.text)
                    row.setTextColor(android.R.id.text1, Color.rgb(244, 228, 250))
                    row.setTextColor(android.R.id.text2, Color.rgb(190, 160, 205))
                    views.addView(R.id.notes_container, row)
                }
            }
            manager.updateAppWidget(id, views)
        }
    }
}
