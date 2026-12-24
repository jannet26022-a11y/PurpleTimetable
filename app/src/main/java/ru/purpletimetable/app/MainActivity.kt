package ru.purpletimetable.app

import android.app.Activity
import android.app.AlertDialog
import android.graphics.Color
import android.os.Bundle
import android.text.InputType
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.util.concurrent.Executors

class MainActivity : Activity() {
    private val bg = Color.rgb(33, 19, 41)
    private val accent = Color.rgb(117, 65, 139)
    private val pale = Color.rgb(243, 228, 250)
    private lateinit var root: LinearLayout
    private var selectedDay = 1
    private val dayShortNames = listOf("", "ПН", "ВТ", "СР", "ЧТ", "ПТ", "СБ")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = getSharedPreferences("timetable", 0)
        selectedDay = prefs.getInt("day", 1)
        root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(22, 28, 22, 24); setBackgroundColor(bg) }
        val scroll = ScrollView(this).apply { addView(root) }
        setContentView(scroll)
        val title = TextView(this).apply { text = "PURPLE TIMETABLE"; textSize = 23f; setTextColor(pale); setTypeface(null, 1) }
        root.addView(title)
        root.addView(TextView(this).apply { text = "СТГ-УП 11-26 · расписание колледжа"; textSize = 13f; setTextColor(Color.rgb(195, 160, 211)) })
        val modeTitle = TextView(this).apply { text = "Режим звонков"; textSize = 16f; setTextColor(pale); setPadding(0, 24, 0, 8) }
        root.addView(modeTitle)
        val modeRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val normal = Button(this).apply { text = "Обычное" }
        val short = Button(this).apply { text = "Сокращённое" }
        modeRow.addView(normal, LinearLayout.LayoutParams(0, -2, 1f)); modeRow.addView(short, LinearLayout.LayoutParams(0, -2, 1f))
        root.addView(modeRow)
        fun setMode(isShort: Boolean) { prefs.edit().putBoolean("short", isShort).apply(); normal.alpha = if (isShort) .55f else 1f; short.alpha = if (isShort) 1f else .55f; TimetableWidget.updateAll(this); renderDay() }
        normal.setOnClickListener { setMode(false) }; short.setOnClickListener { setMode(true) }
        setMode(prefs.getBoolean("short", false))
        val dayHeader = TextView(this).apply { text = "Дни недели"; textSize = 16f; setTextColor(pale); setPadding(0, 20, 0, 8) }
        root.addView(dayHeader)
        val dayRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        listOf("ПН", "ВТ", "СР", "ЧТ", "ПТ", "СБ").forEachIndexed { index, label ->
            val b = Button(this).apply { text = label; textSize = 11f; minWidth = 0; setPadding(2, 0, 2, 0); setOnClickListener { selectedDay = index + 1; prefs.edit().putInt("day", selectedDay).apply(); renderDay() } }
            dayRow.addView(b, LinearLayout.LayoutParams(0, -2, 1f))
        }
        root.addView(dayRow)
        val refresh = Button(this).apply { text = "↻  Обновить с сайта"; setOnClickListener {
            text = "Загружаю…"; isEnabled = false
            Executors.newSingleThreadExecutor().execute {
                val ok = TimetableData.refresh(this@MainActivity)
                runOnUiThread { text = "↻  Обновить с сайта"; isEnabled = true; Toast.makeText(this@MainActivity, if (ok) "Расписание обновлено" else "Не удалось загрузить. Оставлена последняя копия.", Toast.LENGTH_LONG).show(); renderDay(); TimetableWidget.updateAll(this@MainActivity) }
            }
        } }
        root.addView(refresh)
        val content = TextView(this).apply { textSize = 14f; setTextColor(pale); setPadding(0, 14, 0, 0); tag = "content" }
        root.addView(content)

        val notesHeader = TextView(this).apply { text = "Заметки (ДЗ)"; textSize = 16f; setTextColor(pale); setPadding(0, 24, 0, 8) }
        root.addView(notesHeader)
        root.addView(TextView(this).apply { text = "Выбери пару из списка и напиши к ней заметку — она появится и тут, и в расписании, и в виджете «Заметки»."; textSize = 11f; setTextColor(Color.rgb(195, 160, 211)); setPadding(0, 0, 0, 8) })
        val addNoteButton = Button(this).apply { text = "+ Заметка к паре"; setOnClickListener { showLessonPicker() } }
        root.addView(addNoteButton)
        val notesContent = TextView(this).apply { textSize = 13f; setTextColor(pale); setPadding(0, 12, 0, 0); tag = "notesContent" }
        root.addView(notesContent)

        renderDay()
        renderNotes()
    }

    private fun renderDay() {
        val content = root.findViewWithTag<TextView>("content") ?: return
        val data = TimetableData.all(this)[selectedDay] ?: return
        val times = BellTimes.blocks(this)
        val starts = mapOf(1 to 0, 3 to 1, 5 to 2, 6 to 3, 7 to 4, 9 to 5)
        val out = StringBuilder("\n${data.title}\n\n")
        var last = ""
        data.lessons.forEach { lesson ->
            if (lesson.subject.isBlank()) return@forEach
            if (lesson.subject == "ОБЕД") { out.append("☕  ОБЕД\n\n"); last = ""; return@forEach }
            if (lesson.subject == last) return@forEach
            last = lesson.subject
            val time = times.getOrNull(starts[lesson.slot] ?: 0) ?: ("" to "")
            out.append("${time.first}–${time.second}   ${lesson.subject}")
            if (lesson.room.isNotBlank()) out.append(" · каб. ${lesson.room}")
            val note = NotesData.get(this, selectedDay, lesson.slot)
            if (note != null) out.append("\n      📝 ДЗ: ${note.text}")
            out.append("\n\n")
        }
        content.text = out.toString()
    }

    private fun renderNotes() {
        val view = root.findViewWithTag<TextView>("notesContent") ?: return
        val notes = NotesData.all(this).values.sortedWith(compareBy({ it.day }, { it.slot }))
        if (notes.isEmpty()) { view.text = "Пока нет заметок."; return }
        val out = StringBuilder()
        notes.forEach { n -> out.append("${dayShortNames.getOrElse(n.day) { "" }} · ${n.subject}\n${n.text}\n\n") }
        view.text = out.toString()
    }

    private fun showLessonPicker() {
        val lessons = NotesData.pickableLessons(this)
        if (lessons.isEmpty()) { Toast.makeText(this, "Нет пар в расписании", Toast.LENGTH_SHORT).show(); return }
        val labels = lessons.map { l ->
            "${dayShortNames.getOrElse(l.day) { "" }} · ${l.subject}" + (if (l.room.isNotBlank()) " (${l.room})" else "")
        }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle("Выбери пару")
            .setItems(labels) { _, which -> showNoteEditor(lessons[which]) }
            .setNegativeButton("Отмена", null)
            .show()
    }

    private fun showNoteEditor(lesson: PickableLesson) {
        val existing = NotesData.get(this, lesson.day, lesson.slot)
        val input = EditText(this).apply {
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
            setText(existing?.text ?: "")
            setPadding(24, 24, 24, 24)
            minLines = 3
            setHint("Например: решить №5-10, читать §12")
        }
        fun saveAndRefresh(text: String) {
            NotesData.set(this, lesson.day, lesson.slot, lesson.subject, text)
            renderDay(); renderNotes()
            TimetableWidget.updateAll(this); NotesWidget.updateAll(this)
        }
        val builder = AlertDialog.Builder(this)
            .setTitle("${dayShortNames.getOrElse(lesson.day) { "" }} · ${lesson.subject}")
            .setView(input)
            .setPositiveButton("Сохранить") { _, _ -> saveAndRefresh(input.text.toString()) }
            .setNegativeButton("Отмена", null)
        if (existing != null) {
            builder.setNeutralButton("Удалить") { _, _ -> saveAndRefresh("") }
        }
        builder.show()
    }
}
