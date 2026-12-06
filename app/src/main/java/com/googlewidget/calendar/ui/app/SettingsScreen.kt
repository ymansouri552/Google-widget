package com.googlewidget.calendar.ui.app

import android.Manifest
import android.app.TimePickerDialog
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.googlewidget.calendar.data.CalendarAccount
import com.googlewidget.calendar.data.TaskReminderSettings
import com.googlewidget.calendar.ui.theme.LocalCalendarTheme
import java.util.Locale

@Composable
fun SettingsScreen(
    modifier: Modifier,
    calendars: List<CalendarAccount>,
    disabledCalendarIds: Set<Long>,
    hasPermission: Boolean,
    displayName: String,
    reminderSettings: TaskReminderSettings,
    onSaveName: (String) -> Unit,
    onReminderToggle: (Boolean) -> Unit,
    onReminderTime: (Int, Int) -> Unit,
    onNotificationPermissionResult: (Boolean) -> Unit,
    onNotificationSettings: () -> Unit,
    onTheme: () -> Unit,
    onGrant: () -> Unit,
    onSettings: () -> Unit,
    onToggleCalendar: (Long) -> Unit,
    onShowAllCalendars: () -> Unit
) {
    val context = LocalContext.current
    val theme = LocalCalendarTheme.current
    val shownCount = calendars.count { it.id !in disabledCalendarIds }
    var nameInput by remember(displayName) { mutableStateOf(displayName) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        onNotificationPermissionResult(granted)
        if (granted) onReminderToggle(true)
    }

    fun setReminder(enabled: Boolean) {
        if (!enabled) {
            onReminderToggle(false)
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                context, Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            onReminderToggle(true)
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = theme.todayCol),
                shape = RoundedCornerShape(18.dp)
            ) {
                Column(Modifier.fillMaxWidth().padding(16.dp)) {
                    Text("Your name", color = theme.text, fontSize = 16.sp,
                        fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
                    Spacer(Modifier.height(6.dp))
                    Text("Shown in the greeting on Today. Leave empty for a generic greeting.",
                        color = theme.sub, fontSize = 12.sp)
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = nameInput, onValueChange = { nameInput = it },
                        label = { Text("Display name") }, singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(onClick = { onSaveName(nameInput) }) { Text("Save name") }
                        if (displayName.isNotBlank()) {
                            TextButton(modifier = Modifier.heightIn(min = 44.dp), onClick = {
                                nameInput = ""
                                onSaveName("")
                            }) { Text("Clear") }
                        }
                    }
                }
            }
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = theme.todayCol),
                shape = RoundedCornerShape(18.dp)
            ) {
                Column(Modifier.fillMaxWidth().padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Daily task reminder", color = theme.text, fontSize = 16.sp,
                                fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
                            Spacer(Modifier.height(4.dp))
                            Text("A morning count of the tasks still open for today.",
                                color = theme.sub, fontSize = 12.sp)
                        }
                        Switch(
                            checked = reminderSettings.enabled,
                            onCheckedChange = { setReminder(it) }
                        )
                    }
                    if (reminderSettings.enabled) {
                        Spacer(Modifier.height(12.dp))
                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Remind at", color = theme.sub, fontSize = 13.sp)
                            Spacer(Modifier.width(10.dp))
                            TextButton(modifier = Modifier.heightIn(min = 44.dp), onClick = {
                                TimePickerDialog(
                                    context,
                                    { _, hour, minute -> onReminderTime(hour, minute) },
                                    reminderSettings.hour, reminderSettings.minute, false
                                ).show()
                            }) {
                                Text(
                                    String.format(
                                        Locale.getDefault(), "%02d:%02d",
                                        reminderSettings.hour, reminderSettings.minute
                                    ),
                                    fontSize = 14.sp
                                )
                            }
                            Spacer(Modifier.weight(1f))
                            TextButton(modifier = Modifier.heightIn(min = 44.dp), onClick = onNotificationSettings) { Text("Notification settings") }
                        }
                    }
                }
            }
        }

        item {
            Card(colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant
            )) {
                Column(Modifier.fillMaxWidth().padding(16.dp)) {
                    Text("Appearance", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    Text("One palette for the app and all five widgets.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(6.dp))
                    Text("Current: ${theme.label}", style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.height(12.dp))
                    Button(onClick = onTheme) { Text("Choose theme") }
                }
            }
        }

        item {
            Card(colors = CardDefaults.cardColors(
                containerColor = if (hasPermission) MaterialTheme.colorScheme.surfaceVariant
                else MaterialTheme.colorScheme.errorContainer
            )) {
                Column(Modifier.fillMaxWidth().padding(16.dp)) {
                    Text("Calendar source", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        if (hasPermission) "Google Calendar is connected. Choose below which calendars feed Today and Calendar."
                        else "Calendar access is off. Grant read access to see your events.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    if (!hasPermission) {
                        Spacer(Modifier.height(12.dp))
                        Button(onClick = onGrant) { Text("Grant permission") }
                        TextButton(modifier = Modifier.heightIn(min = 44.dp), onClick = onSettings) { Text("Open app settings") }
                    }
                }
            }
        }

        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Calendars", style = MaterialTheme.typography.titleMedium)
                    Text("$shownCount of ${calendars.size} shown in the app",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (disabledCalendarIds.isNotEmpty()) {
                    TextButton(modifier = Modifier.heightIn(min = 44.dp), onClick = onShowAllCalendars) { Text("Show all") }
                }
            }
        }
        items(calendars, key = { "${it.id}-${it.accountName}" }) { calendar ->
            val enabled = calendar.id !in disabledCalendarIds
            Row(
                Modifier.fillMaxWidth().background(
                    MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(10.dp)
                ).padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.size(12.dp).background(Color(calendar.color), CircleShape))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(calendar.displayName, style = MaterialTheme.typography.bodyMedium,
                        color = if (enabled) MaterialTheme.colorScheme.onSurface
                        else MaterialTheme.colorScheme.onSurfaceVariant)
                    if (calendar.accountName.isNotBlank()) {
                        Text(calendar.accountName, style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Spacer(Modifier.width(8.dp))
                Switch(
                    checked = enabled,
                    onCheckedChange = { onToggleCalendar(calendar.id) }
                )
            }
        }
        item {
            Text("Widgets keep their own calendar selection in widget settings.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        item {
            Card(colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer
            )) {
                Column(Modifier.fillMaxWidth().padding(16.dp)) {
                    Text("Add the widgets", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    listOf(
                        "Long press an empty spot on the home screen.",
                        "Choose Widgets, then pick Calendar Widget.",
                        "Select the 3-Day Timeline, 7-Day, Agenda or Next Up widget.",
                        "Place it and adjust the size by dragging its edge."
                    ).forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) }
                }
            }
        }
    }
}
