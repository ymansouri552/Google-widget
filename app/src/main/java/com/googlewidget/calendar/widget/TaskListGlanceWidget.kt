package com.googlewidget.calendar.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.state.getAppWidgetState
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextDecoration
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.googlewidget.calendar.R
import com.googlewidget.calendar.data.TaskItem
import com.googlewidget.calendar.data.TaskLogic
import com.googlewidget.calendar.data.TaskRepository
import com.googlewidget.calendar.data.TaskSort
import com.googlewidget.calendar.data.WidgetConfigKeys
import com.googlewidget.calendar.ui.MainActivity
import com.googlewidget.calendar.ui.theme.CalendarTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.time.LocalDate
import kotlin.math.roundToInt

/**
 * A home-screen checklist for the day. It reads the same DataStore as Notes and
 * uses the shared widget theme resolver, so every app-wide theme colors it too.
 * Only actionable tasks are shown first: a widget answers "what now", not
 * "what exists".
 */
class TaskListGlanceWidget : GlanceAppWidget() {

    override val sizeMode = SizeMode.Exact
    override val stateDefinition = PreferencesGlanceStateDefinition

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val prefs = getAppWidgetState(context, PreferencesGlanceStateDefinition, id)
        val opacity = prefs[WidgetConfigKeys.BG_OPACITY] ?: WidgetConfigKeys.DEFAULT_OPACITY
        val fontScale = prefs[WidgetConfigKeys.FONT_SCALE] ?: WidgetConfigKeys.FONT_SCALE_NORMAL
        val listFilter = prefs[WidgetConfigKeys.KEY_TASK_LIST].orEmpty()

        // The previous frame stays on screen while the local read runs, but a
        // cold placement has no previous frame. Say what is happening instead
        // of flashing an empty list that looks like "no tasks".
        provideContent {
            TaskWidgetShell(context, opacity, fontScale) { theme, typography, _ ->
                StatusView("Loading tasks", theme, typography)
            }
        }

        val result = withContext(Dispatchers.IO) {
            runCatching { TaskRepository(context).tasks.first() }
        }
        provideContent {
            TaskWidgetShell(context, opacity, fontScale) { theme, typography, surface ->
                when {
                    result.isFailure -> StatusView(
                        message = "Could not load tasks",
                        theme = theme,
                        typography = typography,
                        action = "Refresh"
                    )
                    else -> TaskContent(
                        context = context,
                        tasks = result.getOrDefault(emptyList()),
                        listFilter = listFilter,
                        theme = theme,
                        typography = typography,
                        surface = surface,
                        opacity = opacity
                    )
                }
            }
        }
    }
}

@Composable
private fun TaskWidgetShell(
    context: Context,
    opacity: Float,
    fontScale: String,
    content: @Composable (CalendarTheme, WidgetTypography, Color) -> Unit
) {
    val theme = WidgetThemeHelper.currentCalendarTheme(context)
    val typography = WidgetThemeHelper.getTypography(fontScale)
    val surface = WidgetThemeHelper.getSurfaceColor(theme, opacity)
    Box(
        modifier = GlanceModifier
            .fillMaxSize()
            .appWidgetBackground()
            .background(surface)
            .cornerRadius(16.dp)
            .padding(10.dp)
    ) {
        content(theme, typography, surface)
    }
}

@Composable
private fun StatusView(
    message: String,
    theme: CalendarTheme,
    typography: WidgetTypography,
    action: String? = null
) {
    Column(
        modifier = GlanceModifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = message,
            style = TextStyle(
                color = WidgetThemeHelper.getPrimaryTextColor(theme),
                fontWeight = FontWeight.Medium,
                fontSize = typography.titleSize
            ),
            maxLines = 2
        )
        if (action != null) {
            Spacer(GlanceModifier.height(8.dp))
            Text(
                text = action,
                style = TextStyle(
                    color = WidgetThemeHelper.getAccentColor(theme),
                    fontSize = typography.subtitleSize
                ),
                modifier = GlanceModifier.clickable(actionRunCallback<RefreshActionCallback>())
            )
        }
    }
}

@Composable
private fun TaskContent(
    context: Context,
    tasks: List<TaskItem>,
    listFilter: String,
    theme: CalendarTheme,
    typography: WidgetTypography,
    surface: Color,
    opacity: Float
) {
    val today = LocalDate.now().toString()
    val widthDp = LocalSize.current.width.value
    val heightDp = LocalSize.current.height.value
    val compact = heightDp < 110f
    val showDetail = widthDp >= 200f && !compact

    val scoped = if (listFilter.isBlank()) tasks else tasks.filter { it.listName == listFilter }
    val relevant = scoped.filterNot { it.archived }
        .filter { it.dueDate == null || it.dueDate <= today }
    val active = TaskLogic.sort(relevant.filterNot { it.done }, LocalDate.now(), TaskSort.PRIORITY)
    val done = TaskLogic.sort(relevant.filter { it.done }, LocalDate.now(), TaskSort.PRIORITY)
    val total = active.size + done.size

    if (compact) {
        CompactStrip(
            context = context,
            active = active,
            theme = theme,
            typography = typography,
            surface = surface,
            opacity = opacity
        )
        return
    }

    val maxRows = ((heightDp - 104f) / 46f).toInt().coerceIn(1, 8)
    val rows = (active + done).take(maxRows)
    val hidden = total - rows.size

    Column(modifier = GlanceModifier.fillMaxSize()) {
        WidgetHeader(
            context = context,
            remaining = active.size,
            theme = theme,
            typography = typography,
            opacity = opacity
        )
        Spacer(GlanceModifier.height(8.dp))
        ProgressTrack(done = done.size, total = total, theme = theme)

        if (total == 0) {
            Box(modifier = GlanceModifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "Nothing due today",
                        style = TextStyle(
                            color = WidgetThemeHelper.getPrimaryTextColor(theme),
                            fontWeight = FontWeight.Bold,
                            fontSize = typography.titleSize
                        )
                    )
                    Spacer(GlanceModifier.height(3.dp))
                    Text(
                        text = "Tap + to add a task",
                        style = TextStyle(
                            color = WidgetThemeHelper.getSecondaryTextColor(theme),
                            fontSize = typography.subtitleSize
                        )
                    )
                }
            }
        } else {
            Spacer(GlanceModifier.height(6.dp))
            Column(modifier = GlanceModifier.defaultWeight()) {
                rows.forEach { task ->
                    TaskWidgetRow(
                        context = context,
                        task = task,
                        theme = theme,
                        typography = typography,
                        surface = surface,
                        opacity = opacity,
                        showDetail = showDetail
                    )
                }
            }
            if (hidden > 0) {
                Text(
                    text = "+$hidden more",
                    style = TextStyle(
                        color = WidgetThemeHelper.getAccentColor(theme),
                        fontWeight = FontWeight.Medium,
                        fontSize = typography.subtitleSize
                    ),
                    modifier = GlanceModifier.clickable(actionStartActivity(openNotesIntent(context)))
                )
            }
        }
    }
}

@Composable
private fun WidgetHeader(
    context: Context,
    remaining: Int,
    theme: CalendarTheme,
    typography: WidgetTypography,
    opacity: Float
) {
    Row(
        modifier = GlanceModifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "TODAY",
            style = TextStyle(
                color = WidgetThemeHelper.getSecondaryTextColor(theme),
                fontWeight = FontWeight.Bold,
                fontSize = typography.headerSize
            )
        )
        Spacer(GlanceModifier.defaultWeight())
        Text(
            text = if (remaining == 0) "All done" else "$remaining left",
            style = TextStyle(
                color = WidgetThemeHelper.getPrimaryTextColor(theme),
                fontWeight = FontWeight.Bold,
                fontSize = typography.subtitleSize
            ),
            maxLines = 1
        )
        Spacer(GlanceModifier.width(6.dp))
        WidgetIconButton(
            icon = R.drawable.ic_refresh,
            description = "Refresh",
            theme = theme,
            opacity = opacity,
            action = actionRunCallback<RefreshActionCallback>()
        )
        Spacer(GlanceModifier.width(4.dp))
        WidgetIconButton(
            icon = R.drawable.ic_add,
            description = "Add task",
            theme = theme,
            opacity = opacity,
            action = actionStartActivity(addTaskIntent(context))
        )
    }
}

@Composable
private fun WidgetIconButton(
    icon: Int,
    description: String,
    theme: CalendarTheme,
    opacity: Float,
    action: androidx.glance.action.Action
) {
    Box(
        modifier = GlanceModifier
            .size(30.dp)
            .cornerRadius(9.dp)
            .background(WidgetThemeHelper.getCardBackgroundColor(theme, opacity))
            .clickable(action),
        contentAlignment = Alignment.Center
    ) {
        Image(
            provider = ImageProvider(icon),
            contentDescription = description,
            modifier = GlanceModifier.size(16.dp),
            colorFilter = ColorFilter.tint(WidgetThemeHelper.getPrimaryTextColor(theme))
        )
    }
}

/** Ten equal segments keep the fill exact without a percentage-width modifier. */
@Composable
private fun ProgressTrack(done: Int, total: Int, theme: CalendarTheme) {
    if (total == 0) return
    val filled = ((done.toFloat() / total) * 10).roundToInt()
    Row(modifier = GlanceModifier.fillMaxWidth().height(4.dp).cornerRadius(2.dp)) {
        repeat(10) { index ->
            Box(
                modifier = GlanceModifier
                    .defaultWeight()
                    .height(4.dp)
                    .background(
                        if (index < filled) {
                            WidgetThemeHelper.getAccentColor(theme)
                        } else {
                            ColorProvider(theme.grid)
                        }
                    )
            ) {}
        }
    }
}

@Composable
private fun TaskWidgetRow(
    context: Context,
    task: TaskItem,
    theme: CalendarTheme,
    typography: WidgetTypography,
    surface: Color,
    opacity: Float,
    showDetail: Boolean
) {
    Row(
        modifier = GlanceModifier.fillMaxWidth().padding(vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TaskCheckBox(task, theme, surface)
        Spacer(GlanceModifier.width(8.dp))
        Column(modifier = GlanceModifier.defaultWeight().clickable(actionStartActivity(openTaskIntent(context, task.id)))) {
            Text(
                text = task.title,
                style = TextStyle(
                    color = if (task.done) {
                        WidgetThemeHelper.getSecondaryTextColor(theme)
                    } else {
                        WidgetThemeHelper.getPrimaryTextColor(theme)
                    },
                    fontWeight = if (task.done) FontWeight.Normal else FontWeight.Bold,
                    fontSize = typography.titleSize,
                    textDecoration = if (task.done) TextDecoration.LineThrough else null
                ),
                maxLines = 1
            )
            if (showDetail) {
                val detail = listOfNotNull(
                    task.note.ifBlank { null },
                    task.dueDate,
                    task.listName.ifBlank { null },
                    if (task.priority == com.googlewidget.calendar.data.TaskPriority.HIGH) "High" else null
                ).joinToString("  ·  ")
                if (detail.isNotBlank()) {
                    Text(
                        text = detail,
                        style = TextStyle(
                            color = WidgetThemeHelper.getSecondaryTextColor(theme),
                            fontSize = typography.badgeSize
                        ),
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun TaskCheckBox(task: TaskItem, theme: CalendarTheme, surface: Color) {
    val accent = WidgetThemeHelper.getAccentColor(theme)
    Box(
        modifier = GlanceModifier
            .size(26.dp)
            .cornerRadius(7.dp)
            .background(if (task.done) accent else ColorProvider(theme.grid))
            .clickable(
                actionRunCallback<TaskWidgetToggleAction>(
                    actionParametersOf(TaskWidgetToggleAction.KEY_TASK_ID to task.id)
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = GlanceModifier
                .size(24.dp)
                .cornerRadius(6.dp)
                .background(if (task.done) accent else ColorProvider(surface)),
            contentAlignment = Alignment.Center
        ) {
            if (task.done) {
                Image(
                    provider = ImageProvider(R.drawable.ic_task_check),
                    contentDescription = "Done",
                    modifier = GlanceModifier.size(14.dp),
                    colorFilter = ColorFilter.tint(
                        WidgetThemeHelper.getAccentTextColor(theme)
                    )
                )
            }
        }
    }
}

@Composable
private fun CompactStrip(
    context: Context,
    active: List<TaskItem>,
    theme: CalendarTheme,
    typography: WidgetTypography,
    surface: Color,
    opacity: Float
) {
    val next = active.firstOrNull()
    Row(
        modifier = GlanceModifier.fillMaxSize(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (next != null) {
            TaskCheckBox(next, theme, surface)
            Spacer(GlanceModifier.width(8.dp))
            Column(
                modifier = GlanceModifier.defaultWeight()
                    .clickable(actionStartActivity(openTaskIntent(context, next.id)))
            ) {
                Text(
                    text = next.title,
                    style = TextStyle(
                        color = WidgetThemeHelper.getPrimaryTextColor(theme),
                        fontWeight = FontWeight.Bold,
                        fontSize = typography.titleSize
                    ),
                    maxLines = 1
                )
                Text(
                    text = if (active.size == 1) "1 task left" else "${active.size} tasks left",
                    style = TextStyle(
                        color = WidgetThemeHelper.getSecondaryTextColor(theme),
                        fontSize = typography.badgeSize
                    ),
                    maxLines = 1
                )
            }
        } else {
            Text(
                text = "All done for today",
                style = TextStyle(
                    color = WidgetThemeHelper.getPrimaryTextColor(theme),
                    fontWeight = FontWeight.Bold,
                    fontSize = typography.titleSize
                ),
                modifier = GlanceModifier.defaultWeight()
            )
        }
        Spacer(GlanceModifier.width(4.dp))
        WidgetIconButton(
            icon = R.drawable.ic_add,
            description = "Add task",
            theme = theme,
            opacity = opacity,
            action = actionStartActivity(addTaskIntent(context))
        )
    }
}

private fun openTaskIntent(context: Context, taskId: String) =
    Intent(context, MainActivity::class.java).apply {
        putExtra(MainActivity.EXTRA_TASK_ID, taskId)
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
    }

private fun addTaskIntent(context: Context) =
    Intent(context, MainActivity::class.java).apply {
        putExtra(MainActivity.EXTRA_ADD_TASK, true)
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
    }

private fun openNotesIntent(context: Context) =
    Intent(context, MainActivity::class.java).apply {
        putExtra(MainActivity.EXTRA_NOTES, true)
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
    }
