package ru.purpletimetable.app

import android.content.Context
import org.json.JSONObject

data class Note(val day: Int, val slot: Int, val subject: String, val text: String, val updated: Long)
data class PickableLesson(val day: Int, val dayTitle: String, val slot: Int, val subject: String, val room: String)

object NotesData {
    private const val PREFS = "notes"
    private const val KEY = "items"

    private fun key(day: Int, slot: Int) = "$day:$slot"

    fun all(context: Context): Map<String, Note> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null) ?: return emptyMap()
        return try {
            val obj = JSONObject(raw)
            val result = mutableMapOf<String, Note>()
            obj.keys().forEach { k ->
                val n = obj.getJSONObject(k)
                result[k] = Note(n.optInt("day"), n.optInt("slot"), n.optString("subject"), n.optString("text"), n.optLong("updated"))
            }
            result
        } catch (_: Exception) { emptyMap() }
    }

    fun get(context: Context, day: Int, slot: Int): Note? = all(context)[key(day, slot)]

    /** Saves a note for (day, slot). An empty/blank text removes the note instead. */
    fun set(context: Context, day: Int, slot: Int, subject: String, text: String) {
        val map = all(context).toMutableMap()
        val k = key(day, slot)
        if (text.isBlank()) map.remove(k)
        else map[k] = Note(day, slot, subject, text.trim(), System.currentTimeMillis())
        save(context, map)
    }

    private fun save(context: Context, map: Map<String, Note>) {
        val obj = JSONObject()
        map.forEach { (k, n) ->
            obj.put(k, JSONObject().put("day", n.day).put("slot", n.slot).put("subject", n.subject).put("text", n.text).put("updated", n.updated))
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, obj.toString()).apply()
    }

    /**
     * Flat list of the week's lessons for the "pick a lesson" list, one entry per
     * consecutive block of identical subject+room (so a 3-hour block of the same
     * subject appears once, keyed by its first slot).
     */
    fun pickableLessons(context: Context): List<PickableLesson> {
        val days = TimetableData.all(context)
        val result = mutableListOf<PickableLesson>()
        for (day in 1..6) {
            val schedule = days[day] ?: continue
            val lessons = schedule.lessons
            var i = 0
            while (i < lessons.size) {
                val lesson = lessons[i]
                if (lesson.subject.isBlank() || lesson.subject == "ОБЕД") { i++; continue }
                var j = i
                while (j + 1 < lessons.size && lessons[j + 1].subject == lesson.subject && lessons[j + 1].room == lesson.room) j++
                result.add(PickableLesson(day, schedule.title, lesson.slot, lesson.subject, lesson.room))
                i = j + 1
            }
        }
        return result
    }
}
