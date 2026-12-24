# Purple Timetable — Android project

A native Android app + home-screen AppWidget for group СТГ-УП 11-26.

## Included
- Six weekdays from the supplied college timetable pages (group_id=63).
- Two home-screen widgets, addable separately from the system widget picker: **Purple Timetable** (schedule, day selectors, manual refresh) and **Purple Timetable — Заметки** (homework notes).
- Normal / shortened bell schedule selector in the app.
- Local JSON snapshot bundled for first launch and offline fallback.
- Manual online refresh from the college's six day URLs.
- Current/next lesson status in the widget based on device local time.
- Homework notes: pick a lesson from the week's list and attach a note to it. The note shows under that lesson in the app's schedule view, as a 📝 marker in the schedule widget, and listed in the notes widget.

## Build
Open this folder in Android Studio (Hedgehog or newer), allow Gradle sync, then choose **Build > Build Bundle(s) / APK(s) > Build APK(s)**.

The project uses Android Gradle Plugin 8.9.2, Kotlin 2.1.20, compile/target SDK 35 and minimum SDK 26. Android Studio must have Android SDK Platform 35 installed.

## Install and add widgets
1. Install the generated APK on the phone.
2. Long-press an empty area of the home screen.
3. Open Widgets, find **Purple Timetable** (schedule) and/or **Purple Timetable — Заметки** (notes), and add either or both.
4. Resize the schedule widget to approximately 4×3 cells if the launcher permits.
5. Tap a weekday to switch; tap ↻ to fetch fresh timetable data.
6. In the app, use **+ Заметка к паре** to pick a lesson and write a homework note for it.

## Important notes
- This is a source project, not a prebuilt APK. It has not been compiled or device-tested in this environment.
- Website parsing uses the observed `#g63_1` … `#g63_9` element IDs. If the college changes its page markup, refresh may fail and the last saved timetable remains available.
- The source pages supplied by the user are snapshots. The bundled JSON is the initial offline data.
- The bell schedule shown in the photo is used as provided. The shortened mode can be switched manually in the app.
