package ru.purpletimetable.app

import android.content.Context
import org.json.JSONObject
import org.jsoup.Jsoup
import java.net.HttpURLConnection
import java.net.URL

 data class Lesson(val slot: Int, val subject: String, val room: String)
 data class DaySchedule(val title: String, val lessons: List<Lesson>, val sourceUrl: String)

object TimetableData {
    private val dayNames = listOf("", "ПОНЕДЕЛЬНИК", "ВТОРНИК", "СРЕДА", "ЧЕТВЕРГ", "ПЯТНИЦА", "СУББОТА")
    fun all(context: Context): Map<Int, DaySchedule> {
        val prefs = context.getSharedPreferences("timetable", Context.MODE_PRIVATE)
        val raw = prefs.getString("data", null) ?: context.assets.open("timetable.json").bufferedReader(Charsets.UTF_8).use { it.readText() }
        return parseJson(raw)
    }
    private fun parseJson(raw: String): Map<Int, DaySchedule> {
        val root = JSONObject(raw).getJSONObject("days")
        val result = mutableMapOf<Int, DaySchedule>()
        for (day in 1..6) {
            val d = root.getJSONObject(day.toString())
            val arr = d.getJSONArray("lessons")
            val lessons = (0 until arr.length()).map { i ->
                val x = arr.getJSONObject(i)
                Lesson(x.getInt("slot"), x.optString("subject"), x.optString("room"))
            }
            result[day] = DaySchedule(dayNames[day], lessons, d.optString("source_url"))
        }
        return result
    }
    fun refresh(context: Context): Boolean {
        return try {
            val old = all(context).toMutableMap()
            for (day in 1..6) {
                val url = "https://xn----1-iddzneycrmpn.xn--p1ai/lesson_table_show/?day=$day&group_id=63"
                val connection = (URL(url).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 12000; readTimeout = 12000
                    setRequestProperty("User-Agent", "Mozilla/5.0 PurpleTimetable/1.0")
                }
                val html = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                connection.disconnect()
                val doc = Jsoup.parse(html)
                val lessons = (1..9).map { slot ->
                    val text = doc.selectFirst("#g63_$slot")?.text()?.trim().orEmpty()
                    val roomMatch = Regex("\\(([^()]*)\\)\\s*$").find(text)
                    val room = roomMatch?.groupValues?.get(1).orEmpty()
                    val subject = if (roomMatch != null) text.substring(0, roomMatch.range.first).trim() else text
                    Lesson(slot, if (subject == "-" || subject.isBlank()) "" else subject, room)
                }
                old[day] = DaySchedule(dayNames[day], lessons, url)
            }
            val json = JSONObject().put("group", "СТГ-УП 11-26").put("group_id", 63).put("days", JSONObject().apply {
                old.forEach { (key, value) ->
                    put(key.toString(), JSONObject().put("day", value.title).put("source_url", value.sourceUrl).put("lessons", org.json.JSONArray().apply {
                        value.lessons.forEach { l -> put(JSONObject().put("slot", l.slot).put("subject", l.subject).put("room", l.room)) }
                    }))
                }
            })
            context.getSharedPreferences("timetable", Context.MODE_PRIVATE).edit().putString("data", json.toString()).putLong("updated", System.currentTimeMillis()).apply()
            true
        } catch (_: Exception) { false }
    }
}

object BellTimes {
    private val normal = listOf("08:20" to "09:50", "10:00" to "11:30", "11:35" to "12:20", "12:25" to "13:10", "13:15" to "14:45", "14:50" to "15:35")
    private val short = listOf("08:20" to "09:20", "09:30" to "10:30", "10:35" to "11:05", "11:10" to "11:40", "11:45" to "12:45", "" to "")
    fun blocks(context: Context): List<Pair<String, String>> = if (context.getSharedPreferences("timetable", 0).getBoolean("short", false)) short else normal
    fun status(context: Context, index: Int): String {
        val pair = blocks(context).getOrNull(index) ?: return ""
        if (pair.first.isBlank()) return ""
        val now = java.text.SimpleDateFormat("HH:mm", java.util.Locale.ROOT).format(java.util.Date())
        return when { now < pair.first -> "Следующая"; now <= pair.second -> "Сейчас"; else -> "" }
    }
}
