package com.googlewidget.calendar.ui

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.updateAll
import androidx.glance.appwidget.state.getAppWidgetState
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.lifecycle.lifecycleScope
import com.googlewidget.calendar.R
import com.googlewidget.calendar.data.TaskRepository
import com.googlewidget.calendar.data.ThemePreferences
import com.googlewidget.calendar.data.WidgetConfigKeys
import com.googlewidget.calendar.ui.theme.CalendarThemes
import com.googlewidget.calendar.ui.theme.GoogleWidgetTheme
import com.googlewidget.calendar.widget.TaskListGlanceWidget
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/** Only the settings that change what the Tasks widget reads and how it looks. */
class TaskWidgetConfigActivity : ComponentActivity() {

    private var appWidgetId: Int = AppWidgetManager.INVALID_APPWIDGET_ID

    @OptIn(ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setResult(RESULT_CANCELED)
        appWidgetId = intent?.extras?.getInt(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID

        setContent {
            GoogleWidgetTheme {
                Scaffold(
                    topBar = {
                        TopAppBar(
                            title = { Text(getString(R.string.task_widget_config_title)) },
                            navigationIcon = {
                                IconButton(onClick = { finish() }) {
                                    Icon(
                                        Icons.AutoMirrored.Filled.ArrowBack,
                                        contentDescription = "Cancel"
                                    )
                                }
                            }
                        )
                    }
                ) { padding ->
                    TaskWidgetConfigContent(
                        appWidgetId = appWidgetId,
                        modifier = Modifier.padding(padding),
                        onSave = { opacity, fontScale, listName ->
                            saveConfiguration(opacity, fontScale, listName)
                        }
                    )
                }
            }
        }
    }

    private fun saveConfiguration(opacity: Float, fontScale: String, listName: String) {
        lifecycleScope.launch(Dispatchers.IO) {
            try {
                if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                    val glanceId = GlanceAppWidgetManager(this@TaskWidgetConfigActivity)
                        .getGlanceIdBy(appWidgetId)
                    updateAppWidgetState(
                        this@TaskWidgetConfigActivity,
                        PreferencesGlanceStateDefinition,
                        glanceId
                    ) { prefs ->
                        prefs.toMutablePreferences().apply {
                            this[WidgetConfigKeys.BG_OPACITY] = opacity
                            this[WidgetConfigKeys.FONT_SCALE] = fontScale
                            if (listName.isBlank()) {
                                remove(WidgetConfigKeys.KEY_TASK_LIST)
                            } else {
                                this[WidgetConfigKeys.KEY_TASK_LIST] = listName
                            }
                        }
                    }
                    TaskListGlanceWidget().updateAll(this@TaskWidgetConfigActivity)
                }
                finishWithResult(RESULT_OK)
            } catch (e: Exception) {
                e.printStackTrace()
                withContext(Dispatchers.Main) {
                    Toast.makeText(
                        this@TaskWidgetConfigActivity,
                        "Failed to save widget settings",
                        Toast.LENGTH_SHORT
                    ).show()
                }
                finishWithResult(RESULT_OK)
            }
        }
    }

    private suspend fun finishWithResult(resultCode: Int) {
        withContext(Dispatchers.Main) {
            val result = Intent().apply {
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            }
            setResult(resultCode, result)
            finish()
        }
    }
}

@Composable
private fun TaskWidgetConfigContent(
    appWidgetId: Int,
    modifier: Modifier = Modifier,
    onSave: (Float, String, String) -> Unit
) {
    val context = LocalContext.current
    var opacity by remember { mutableFloatStateOf(WidgetConfigKeys.DEFAULT_OPACITY) }
    var fontScale by remember { mutableStateOf(WidgetConfigKeys.FONT_SCALE_NORMAL) }
    var listFilter by remember { mutableStateOf("") }
    var listNames by remember { mutableStateOf<List<String>>(emptyList()) }

    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            listNames = TaskRepository(context).tasks.first()
                .map { it.listName }
                .filter { it.isNotBlank() }
                .distinct()
                .sorted()
            if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                val glanceId = runCatching {
                    GlanceAppWidgetManager(context).getGlanceIdBy(appWidgetId)
                }.getOrNull()
                if (glanceId != null) {
                    val prefs = getAppWidgetState(context, PreferencesGlanceStateDefinition, glanceId)
                    opacity = prefs[WidgetConfigKeys.BG_OPACITY] ?: WidgetConfigKeys.DEFAULT_OPACITY
                    fontScale = prefs[WidgetConfigKeys.FONT_SCALE]
                        ?: WidgetConfigKeys.FONT_SCALE_NORMAL
                    listFilter = prefs[WidgetConfigKeys.KEY_TASK_LIST].orEmpty()
                }
            }
        }
    }

    Column(modifier.fillMaxSize().padding(16.dp)) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Column(Modifier.padding(16.dp)) {
                Text("Theme & Appearance", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                val selection by ThemePreferences.selection.collectAsState()
                LaunchedEffect(Unit) { ThemePreferences.ensureLoaded(context) }
                val label = when {
                    CalendarThemes.isAuto(selection.themeId) -> "Auto"
                    else -> CalendarThemes.byId(selection.themeId)?.label ?: "Auto"
                }
                Text(
                    text = "Current: $label. The app-wide theme colors every widget.",
                    style = MaterialTheme.typography.bodySmall
                )
                Spacer(Modifier.height(8.dp))
                Button(onClick = { context.startActivity(Intent(context, ThemeActivity::class.java)) }) {
                    Text("Choose theme")
                }
                Spacer(Modifier.height(16.dp))
                Text("Background opacity: ${(opacity * 100).roundToInt()}%")
                Slider(value = opacity, onValueChange = { opacity = it }, valueRange = 0f..1f, steps = 19)
                Spacer(Modifier.height(8.dp))
                Text("Font scale", style = MaterialTheme.typography.bodyMedium)
                Row {
                    listOf(
                        WidgetConfigKeys.FONT_SCALE_NORMAL to "Normal",
                        WidgetConfigKeys.FONT_SCALE_COMPACT to "Compact"
                    ).forEach { (value, text) ->
                        FilterChip(
                            selected = fontScale == value,
                            onClick = { fontScale = value },
                            label = { Text(text) }
                        )
                        Spacer(Modifier.padding(end = 8.dp))
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Column(Modifier.padding(16.dp)) {
                Text("Which tasks", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Blank shows all tasks due today or earlier. Pick a list to narrow it.",
                    style = MaterialTheme.typography.bodySmall
                )
                Spacer(Modifier.height(10.dp))
                Row {
                    (listOf("") + listNames).forEach { name ->
                        FilterChip(
                            selected = listFilter == name,
                            onClick = { listFilter = name },
                            label = { Text(if (name.isBlank()) "All lists" else name) }
                        )
                        Spacer(Modifier.padding(end = 8.dp))
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        Button(
            onClick = { onSave(opacity, fontScale, listFilter) },
            modifier = Modifier.fillMaxWidth().height(52.dp)
        ) { Text("Save Widget Configuration") }
    }
}

