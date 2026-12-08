package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.model.ThemeMode
import com.example.model.UserPreferences
import com.example.model.formatNumber
import com.example.model.todayIsoDate
import com.example.notifications.StudyReminderReceiver
import com.example.ui.components.AuthorCreditBadge
import com.example.ui.components.PastelSurfaceCard
import com.example.ui.theme.SuccessEmerald
import com.example.ui.theme.WarningAmber
import com.example.viewmodel.UiState

@Composable
fun SettingsScreen(
    userEmail: String,
    userName: String,
    isOffline: Boolean,
    preferencesState: UiState<UserPreferences>,
    onSavePreferences: (UserPreferences) -> Unit,
    onExportPdf: (android.net.Uri) -> Unit,
    onExportCsv: (android.net.Uri) -> Unit,
    onExportBackup: (android.net.Uri) -> Unit,
    onRestoreBackup: (android.net.Uri) -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val prefs = (preferencesState as? UiState.Success)?.data ?: UserPreferences()

    var dailyGoal by remember(prefs) { mutableStateOf(formatNumber(prefs.dailyStudyGoalHours)) }
    var weeklyMockGoal by remember(prefs) { mutableStateOf(prefs.weeklyMockGoal.toString()) }
    var targetScore by remember(prefs) { mutableStateOf(prefs.targetJeeScore.toString()) }
    var examDate by remember(prefs) { mutableStateOf(prefs.examDateIso) }
    var themeMode by remember(prefs) { mutableStateOf(ThemeMode.fromString(prefs.themeMode)) }
    var reminderEnabled by remember(prefs) { mutableStateOf(prefs.reminderEnabled) }
    var reminderHour by remember(prefs) { mutableStateOf(prefs.reminderHour.toString()) }
    var reminderMinute by remember(prefs) { mutableStateOf(prefs.reminderMinute.toString()) }
    var notificationStatus by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(prefs.reminderEnabled, prefs.reminderHour, prefs.reminderMinute) {
        StudyReminderReceiver.scheduleDailyReminder(context, prefs.reminderEnabled, prefs.reminderHour, prefs.reminderMinute)
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            reminderEnabled = true
            notificationStatus = "Daily reminder enabled."
        } else {
            reminderEnabled = false
            notificationStatus = "Notification permission denied; reminder disabled."
        }
    }

    val pdfLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        if (uri != null) onExportPdf(uri)
    }
    val csvLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) onExportCsv(uri)
    }
    val backupLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) onExportBackup(uri)
    }
    val restoreLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) onRestoreBackup(uri)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Account & Sync Card
        PastelSurfaceCard(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(userName.ifBlank { "JEE Aspirant" }, style = MaterialTheme.typography.titleMedium)
                    Text(userEmail.ifBlank { "Google Account" }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Icon(
                    imageVector = if (isOffline) Icons.Rounded.CloudOff else Icons.Rounded.CloudDone,
                    contentDescription = if (isOffline) "Offline" else "Synced",
                    tint = if (isOffline) WarningAmber else SuccessEmerald
                )
            }
            Spacer(Modifier.height(10.dp))
            OutlinedButton(
                onClick = onSignOut,
                modifier = Modifier.fillMaxWidth().testTag("sign_out_button"),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.size(8.dp))
                Text("Sign Out")
            }
        }

        // Theme Mode
        PastelSurfaceCard(modifier = Modifier.fillMaxWidth()) {
            Text("Appearance & Theme", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ThemeMode.entries.forEach { mode ->
                    FilterChip(
                        selected = themeMode == mode,
                        onClick = {
                            themeMode = mode
                            onSavePreferences(prefs.copy(themeMode = mode.name))
                        },
                        label = { Text(mode.name.lowercase().replaceFirstChar { it.uppercase() }) }
                    )
                }
            }
        }

        // Study Goals & Reminders
        PastelSurfaceCard(modifier = Modifier.fillMaxWidth()) {
            Text("Targets & Daily Study Reminder", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = dailyGoal,
                    onValueChange = { dailyGoal = it },
                    label = { Text("Daily Goal (hrs)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f),
                    singleLine = true
                )
                OutlinedTextField(
                    value = weeklyMockGoal,
                    onValueChange = { weeklyMockGoal = it },
                    label = { Text("Weekly Mocks") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f),
                    singleLine = true
                )
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = targetScore,
                    onValueChange = { targetScore = it },
                    label = { Text("Target Score (/300)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f),
                    singleLine = true
                )
                OutlinedTextField(
                    value = examDate,
                    onValueChange = { examDate = it },
                    label = { Text("Exam Date") },
                    modifier = Modifier.weight(1f),
                    singleLine = true
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Daily Study Reminder", style = MaterialTheme.typography.bodyLarge)
                Switch(
                    checked = reminderEnabled,
                    onCheckedChange = { checked ->
                        if (checked && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            val granted = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.POST_NOTIFICATIONS
                            ) == PackageManager.PERMISSION_GRANTED
                            if (!granted) {
                                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                return@Switch
                            }
                        }
                        reminderEnabled = checked
                    }
                )
            }
            if (reminderEnabled) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = reminderHour,
                        onValueChange = { reminderHour = it },
                        label = { Text("Hour (0-23)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = reminderMinute,
                        onValueChange = { reminderMinute = it },
                        label = { Text("Minute (0-59)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                }
            }
            notificationStatus?.let {
                Spacer(Modifier.height(6.dp))
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.height(10.dp))
            Button(
                onClick = {
                    val h = (reminderHour.toIntOrNull() ?: 20).coerceIn(0, 23)
                    val m = (reminderMinute.toIntOrNull() ?: 0).coerceIn(0, 59)
                    val updated = prefs.copy(
                        dailyStudyGoalHours = (dailyGoal.toDoubleOrNull() ?: 8.0).coerceIn(0.5, 24.0),
                        weeklyMockGoal = (weeklyMockGoal.toIntOrNull() ?: 2).coerceIn(0, 50),
                        targetJeeScore = (targetScore.toIntOrNull() ?: 240).coerceIn(0, 300),
                        examDateIso = examDate.ifBlank { "2027-01-22" }.take(20),
                        themeMode = themeMode.name,
                        reminderEnabled = reminderEnabled,
                        reminderHour = h,
                        reminderMinute = m
                    )
                    onSavePreferences(updated)
                    StudyReminderReceiver.scheduleDailyReminder(context, reminderEnabled, h, m)
                },
                modifier = Modifier.fillMaxWidth().testTag("save_preferences_button"),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text("Save Preferences")
            }
        }

        // Reports, CSV Export & Backup / Restore
        PastelSurfaceCard(modifier = Modifier.fillMaxWidth()) {
            Text("Reports, Export & Cloud Backup", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { pdfLauncher.launch("JEE_Progress_Report_${todayIsoDate()}.pdf") },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(6.dp))
                    Text("PDF Report")
                }
                OutlinedButton(
                    onClick = { csvLauncher.launch("JEE_Tracker_Data_${todayIsoDate()}.csv") },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(6.dp))
                    Text("CSV Export")
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { backupLauncher.launch("JEE_Tracker_Backup_${todayIsoDate()}.json") },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Rounded.Backup, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(6.dp))
                    Text("Backup JSON")
                }
                OutlinedButton(
                    onClick = { restoreLauncher.launch(arrayOf("application/json")) },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Rounded.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(6.dp))
                    Text("Restore JSON")
                }
            }
        }

        PastelSurfaceCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AuthorCreditBadge()
                Text(
                    text = "JEE Preparation Study Tracker",
                    style = MaterialTheme.typography.titleSmall
                )
                Text(
                    text = "Cloud-synced study metrics, accuracy analytics, and AI paper analysis.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(Modifier.height(20.dp))
    }
}
