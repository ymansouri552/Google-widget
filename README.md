# Google Calendar Glance Widgets for Android

A production-ready native Android application built with **Kotlin**, **Jetpack Compose (Material 3)**, and **Jetpack Glance 1.2.0**. It seamlessly reads the user's synced Google Calendar schedule via Android's local `CalendarContract.Instances` provider and offers two home screen widgets.

---

## Features

### 1. Agenda Widget (`AgendaGlanceWidget`): 4x3 Scrollable Schedule
* **Date Header & Quick Actions:** Live day/date header with a **"+"** quick-add button launching Google Calendar's event creation activity and an instant refresh button.
* **14-Day Lookahead:** High-performance `LazyColumn` grouping events under **"Today"**, **"Tomorrow"**, and **"EEEE, MMM d"**.
* **Rich Event Cards:** Displays a colored vertical bar matching the calendar/display color, event title, formatted time or "All Day" badge, and location info.
* **Direct Deep Linking:** Tapping an event opens the native calendar event viewer.
* **Permission Fallback:** In-widget prompt to open the companion app when `READ_CALENDAR` permission is needed.

### 2. Next Up Widget (`NextUpGlanceWidget`): 4x1 Compact Summary Strip
* **Glanceable Timeline:** Designed for minimalist home screens, featuring the immediate upcoming event.
* **Dynamic Countdown:** Displays real-time status such as *"Starts in 25 min"*, *"Happening now (ends in 40m)"*, or *"Tomorrow at 2:00 PM"*.
* **Day Context:** Secondary status indicator (e.g., *"3 other events today"* or *"No more events today"*).
* **Direct Interaction:** Tap to view details or quick-refresh.

### 3. Widget Customization Activity (`WidgetConfigActivity`)
* **Per-Widget Preferences:** Configured independently for each placed widget using `PreferencesGlanceStateDefinition`.
* **Multi-Select Calendar Filter:** Choose which device calendars to include or exclude.
* **Theme:** One app-wide choice (Soft pastel, Midnight, Glass, or Auto) colors every widget view. See below.
* **Background Opacity:** Adjustable slider from 0% (fully transparent) to 100% (solid).
* **Lookahead Range & Typography:** Choose 7, 14, or 30 days lookahead and Normal vs. Compact font scaling.

### 3b. Widget Themes (`ThemeActivity`)
* **Five choices:** Soft pastel, Midnight, Neon Purple, Glass, and Auto (Glass in light mode, Midnight in dark mode). All five, including the previous three, color the Tasks widget as well. Neon Purple is the default for a fresh install.
* **Live previews:** Every card renders the sample events (Teen 5, Teen 4, 301, 103) with that theme's colors, and Glass previews sit on a teal wallpaper so the translucency is visible.
* **One-tap apply:** The choice is saved app-wide (SharedPreferences) and every placed widget is refreshed immediately; Auto also refreshes on system light/dark changes. The 3-Day Timeline, Weekly, Agenda and Next Up views all use the same theme tokens.
* **Companion app:** `GoogleWidgetTheme` resolves the same selection into a Material 3 color scheme and exposes it as `LocalCalendarTheme`. The app background, accent, date circle, chips and event colors therefore change with the widget theme; Today and Calendar use the same event families as the widgets.

### 3b-2. Tasks Widget (`TaskListGlanceWidget`)
* **Real checklist:** reads the same DataStore as the Notes tab. Tasks due today or earlier are shown, active items first in priority order, then completed ones dimmed and struck through. No sample or hardcoded tasks.
* **Size-aware layout:** a short widget (under 110dp) shows the next task and the remaining count. Taller widgets show a header with the live count, a ten-segment progress track, a row per task sized to the available height, and a `+N more` link to the app. A `No tasks` state and a load/error state are both real views.
* **Working controls:** the checkboxes call the same repository toggle as the app and reschedule task alarms. The refresh button re-renders, the plus button opens the new-task editor, and tapping a task opens its editor. Deep links work with the app open through a numbered one-shot request.
* **Configurable:** its own config screen sets background opacity, font scale and a list filter. Theme is app-wide, so Soft pastel, Midnight, Neon Purple, Glass and Auto all color this widget through the shared `WidgetThemeHelper` and `CalendarTheme` tokens.
* **Refresh paths:** included in every widget refresh pass (app refresh, config save, calendar broadcasts, WorkManager sync and theme changes).

### 3b-3. 7-Day Widget (`WeeklyCalendarGlanceWidget`)
* **Responsive layouts:** Narrow widgets show a seven-day strip (short weekday, day number, up to four calendar-color dots, `+` for more) above a full-width agenda for the selected day; wide widgets keep the event-chip grid with start times and smaller text.
* **Day selection:** Tapping a strip day saves the date in per-widget Glance state. Selection falls back to today, or the first visible day, whenever it falls outside the shown week; chevrons and midnight clear it.
* **Navigation:** Chevrons move seven days, clamp to -30..+90, and auto-reset to today after ten minutes. This uses the same state/reset rules as the Timeline. Week start is configurable as Saturday, Sunday, Monday or rolling Today.
* **Agenda ordering:** Ended events are dropped, so only all-day, ongoing and upcoming events remain. As the day moves on, finished events leave the list and later ones move into the visible rows. One-line 32dp rows show a color bar, fixed-width tabular time and an ellipsized title; the ongoing/next event is tagged `NOW`/`NEXT` and a "Next: … in Xm" pill sits in the agenda header. Week-strip dots and the daily stats use the same remaining events. Row count is derived from `LocalSize` height; two or more hidden events get a `+N more` row that opens the day in the calendar app.
* **Shared event colors:** `WidgetEventColors` resolves the event display color (falling back to the calendar color) once for both the Timeline and the 7-day widget, deriving the light row tint and readable ink. The strip shows at most three dots plus `+N`.

### 3c. 3-Day Timeline Widget (`ThreeDayTimelineGlanceWidget`)
* **Minute-accurate timeline:** Every event is one continuous rounded box positioned by its start minute; an event that crosses an hour boundary is never split into per-hour rows.
* **Auto-fit hours:** The visible range spans the shown days' earliest start to latest end, rounded to whole hours with an 8-hour minimum, with optional user-set hour bounds.
* **Hour grid:** Hour labels on the left, faint dotted hour lines across the columns, and a tinted today column.
* **Overlap lanes:** Concurrent events split the day column side by side.
* **Theme tokens:** Every color comes from a `CalendarTheme` object, including event families; "Teen…" titles always use the teen family and other titles get a stable A/B color from a title hash.


### 4. Background Sync & Content Observers
* **WorkManager ContentUri Trigger (`CalendarSyncWorker`):** Observes `CalendarContract.CONTENT_URI` changes with a 2-second debounce, triggering immediate widget updates when events are added, edited, or deleted in Google Calendar.
* **System Event Receiver (`CalendarBroadcastReceiver`):** Automatically refreshes widgets upon `TIME_SET`, `TIMEZONE_CHANGED`, `DATE_CHANGED`, `BOOT_COMPLETED`, and `PROVIDER_CHANGED`.

### 5. Companion App (`MainActivity`)
* **Four-tab Material 3 shell:** Today, Calendar, Notes and Profile, with a bottom navigation bar and a quick-add button for tasks. Widget deep links open the right tab or task editor.
* **Today:** the day's Google Calendar events, personal tasks due today, a next-event countdown and a daily stats strip (class count, teaching time, last finish). The greeting uses the name saved in Profile; with no name it falls back to a generic greeting.
* **Calendar:** a week strip built from `WeeklyCalendarLogic` and the selected day's events. Week start follows the widget setting.
* **Notes:** local to-dos stored in Room. The editor sets a due date, priority (Low, Normal, High), a task-level reminder time, a list, a repeat rule and a checklist of steps. Blank lists show as Inbox; existing list names are offered as chips. Search covers the title, note and step titles. A sort control cycles priority, date and manual; in manual mode each row gets up/down controls that reorder inside its own bucket. Status filters cover All, Today, Upcoming, No date, Completed, History and Archived, with a separate list-filter row. History lists completed tasks chronologically by completion time and shows the date each was done. Steps can be ticked off in place from the expanded row. Finished tasks are dimmed and struck through, and can be archived or restored individually; the header also has an **Archive all done** button with a snackbar Undo. Archived tasks leave Today and the active filters. Today and Notes share one checkbox component, so both lists look identical. Pure sorting, filtering, history, list scoping and query matching live in `TaskLogic` and are unit tested.
* **Recurring tasks:** Daily, Weekly and Monthly tasks spawn a fresh next occurrence when completed, with the due date advanced, the reminder moved to the same time on the new date, and steps reset. The completed instance stays in Completed. `TaskLogic` holds the pure date and reminder arithmetic.
* **Undo:** deleting, archiving and restoring a task shows an Undo snackbar. Undo reinserts the exact stored record, including its id, list, priority, reminder and steps, or flips the archived flag back.
* **Per-task reminders:** a saved reminder time creates one alarm for that task and posts a notification titled with the task name. `TaskReminderScheduler` rebuilds all task alarms from storage after every task change, on app start and on boot or time changes. It remembers scheduled ids so alarms for deleted, completed or archived tasks are cancelled. Notification permission is requested when a reminder is first saved.
* **Daily task reminder:** an opt-in alarm, configured in Profile, that posts a morning notification with the number of tasks still open for today. It is off by default, asks for notification permission when switched on, and re-arms itself for the next day after each firing. The count uses the same rule as Today (undated or due today, not done, not archived). `DailyTaskReminderScheduler` holds the pure next-trigger logic and alarm setup; `DailyTaskReminderReceiver` posts the notification and reschedules. Boot and time changes re-arm the alarm.
* **Profile:** display name, daily reminder switch and time, theme launcher with the active palette name, calendar permission status, a switch per connected Google calendar, and the widget placement guide. Disabled calendar ids are stored app-wide in DataStore by `CalendarVisibilityRepository` and filter the Today and Calendar event queries; each widget keeps its own calendar selection. "Show all" clears the disabled set.
* **Storage migration:** tasks used to live in one Preferences DataStore string-set. On first launch the existing records are decoded once by `TaskCodec` and copied into Room (`tasks`, `task_subtasks`), guarded by a SharedPreferences flag so it never runs twice. The legacy store is read-only afterwards. `TaskRepository` keeps the same API, so no screen or widget changed when the backing store moved. Writes are serialized and run in one Room transaction.
* Real task counts drive the completion bars on Today and Notes. The display name comes from `UserPreferences`; no account name is read or invented. Event bars, dots, `NOW`/`NEXT` tags and duration labels come from calendar data and the selected theme, not placeholder content.
* The companion app follows the Neon Purple concept: greeting header, live clock, search, upcoming-event hero card, task list and a five-slot bottom bar on Today; Day/Week/Month switch, Monday-first week strip, month grid and an hour timeline with overlap lanes and a scheduling CTA on Calendar. See `DESIGN-NEON.md` for the concept analysis and design decisions.
* Calendar data is still read from `CalendarRepository`; tasks and calendar visibility are separate local stores, so no `WRITE_CALENDAR` permission is required.

---

## Technical Architecture & Guardrails

* **Instances Provider (Not Events):** Queries `CalendarContract.Instances` using `ContentUris.appendId` with time ranges to correctly capture recurring events.
* **All-Day Event Timezone Integrity:** Correctly handles `ALL_DAY == 1` events (stored in UTC midnight) with `ZoneOffset.UTC`, while timed events use `ZoneId.systemDefault()`, preventing date shift anomalies across timezones.
* **Fast `provideGlance` IO Preloading:** Reads DataStore preferences and queries calendar data on `Dispatchers.IO` *prior* to composing UI within `provideContent`.
* **Strict Glance Scoping:** Widget UI files exclusively utilize Glance layouts, modifiers, and text components without conflicting standard Compose Foundation or Compose Material 3 elements.

---

## Adding a new theme

All widget colors live in `app/src/main/java/com/googlewidget/calendar/ui/theme/CalendarThemes.kt`:

1. Copy one of the existing `CalendarTheme(...)` blocks and give it a new `id` and `label`.
2. Fill in the tokens: `bg`, `text`, `sub`, `grid`, `todayCol`, `todayCircleBg` / `todayCircleText`, `chipBg` / `chipText`, and the `teen`, `a`, `b` event families (each with `fill`, `bar`, `title`, `time`).
3. Append it to `CalendarThemes.selectable`.

That is the whole change. All four widget renderers and the Theme screen read the token object, so the new theme appears as a preview card and applies live everywhere. Widget code must not declare `Color(...)` values of its own: add a token instead. To change how titles map to event families (for example by grade level), edit only `CalendarThemes.familyFor(title)`.

---

## Tech Stack
* **Language:** Kotlin (JVM Target 17)
* **Android SDK:** Min SDK 26 (Android 8.0) | Compile/Target SDK 35
* **Main UI:** Jetpack Compose + Material 3
* **Widget Framework:** Jetpack Glance 1.2.0 (`androidx.glance:glance-appwidget` & `glance-material3`)
* **Persistence:** Room (tasks and subtasks), Jetpack Preferences DataStore (widget config, theme, user settings)
* **Background Jobs:** AndroidX WorkManager 2.10.0
* **Build System:** Gradle 8.12 + Android Gradle Plugin 8.7.3 (Kotlin 2.0.21)

---

## Building and Running

### Prerequisites
* Java Development Kit (JDK 17)
* Android SDK Platform 35 & Build-Tools 35.0.0

### Compile Debug APK
```bash
./gradlew assembleDebug
```
The resulting APK will be located at:
```
app/build/outputs/apk/debug/app-debug.apk
```

### Install Directly to Device or Emulator
```bash
./gradlew installDebug
```

---

## License
MIT License.
