package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.model.McqRound
import com.example.model.MockTest
import com.example.model.StudyGoal
import com.example.model.StudySession
import com.example.model.TheoryTest
import com.example.model.formatDurationHms
import com.example.model.formatNumber
import com.example.model.todayIsoDate
import com.example.ui.components.PastelSurfaceCard
import com.example.ui.components.SubjectBadge
import com.example.ui.theme.IndigoPrimary
import com.example.ui.theme.SuccessEmerald
import com.example.viewmodel.UiState
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@Composable
fun CalendarScreen(
    studySessionsState: UiState<List<StudySession>>,
    mockTestsState: UiState<List<MockTest>>,
    mcqRoundsState: UiState<List<McqRound>>,
    theoryTestsState: UiState<List<TheoryTest>>,
    studyGoalsState: UiState<List<StudyGoal>>,
    onSaveGoal: (StudyGoal) -> Unit,
    onDeleteGoal: (String) -> Unit
) {
    val calInit = remember { Calendar.getInstance() }
    var displayYear by remember { mutableIntStateOf(calInit.get(Calendar.YEAR)) }
    var displayMonth by remember { mutableIntStateOf(calInit.get(Calendar.MONTH)) } // 0-indexed
    var selectedDateIso by remember { mutableStateOf(todayIsoDate()) }
    var showAddGoal by remember { mutableStateOf(false) }

    val sessions = (studySessionsState as? UiState.Success)?.data.orEmpty()
    val mocks = (mockTestsState as? UiState.Success)?.data.orEmpty()
    val mcqs = (mcqRoundsState as? UiState.Success)?.data.orEmpty()
    val theories = (theoryTestsState as? UiState.Success)?.data.orEmpty()
    val goals = (studyGoalsState as? UiState.Success)?.data.orEmpty()

    val monthCal = remember(displayYear, displayMonth) {
        Calendar.getInstance().apply {
            set(Calendar.YEAR, displayYear)
            set(Calendar.MONTH, displayMonth)
            set(Calendar.DAY_OF_MONTH, 1)
        }
    }
    val monthTitle = remember(displayYear, displayMonth) {
        SimpleDateFormat("MMMM yyyy", Locale.US).format(monthCal.time)
    }
    val firstDayOfWeekOffset = monthCal.get(Calendar.DAY_OF_WEEK) - 1
    val daysInMonth = monthCal.getActualMaximum(Calendar.DAY_OF_MONTH)

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(onClick = { showAddGoal = true }) {
                Icon(Icons.Rounded.Add, contentDescription = "Add Study Goal")
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                PastelSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = {
                            if (displayMonth == 0) { displayMonth = 11; displayYear-- } else displayMonth--
                        }) {
                            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Previous month")
                        }
                        Text(monthTitle, style = MaterialTheme.typography.titleLarge)
                        IconButton(onClick = {
                            if (displayMonth == 11) { displayMonth = 0; displayYear++ } else displayMonth++
                        }) {
                            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Next month")
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(modifier = Modifier.fillMaxWidth()) {
                        listOf("S", "M", "T", "W", "T", "F", "S").forEach { d ->
                            Text(
                                text = d,
                                modifier = Modifier.weight(1f),
                                textAlign = TextAlign.Center,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    val totalCells = firstDayOfWeekOffset + daysInMonth
                    val rows = (totalCells + 6) / 7
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        for (r in 0 until rows) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                for (c in 0..6) {
                                    val dayNum = r * 7 + c - firstDayOfWeekOffset + 1
                                    if (dayNum in 1..daysInMonth) {
                                        val iso = String.format(Locale.US, "%04d-%02d-%02d", displayYear, displayMonth + 1, dayNum)
                                        val isSelected = iso == selectedDateIso
                                        val hasStudy = sessions.any { it.dateIso == iso }
                                        val hasTest = mocks.any { it.dateIso == iso } || mcqs.any { it.dateIso == iso } || theories.any { it.dateIso == iso }
                                        val hasGoal = goals.any { it.dateIso == iso }
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(42.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(
                                                    if (isSelected) IndigoPrimary
                                                    else if (hasStudy || hasTest) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                                    else Color.Transparent
                                                )
                                                .border(
                                                    width = if (iso == todayIsoDate() && !isSelected) 1.5.dp else 0.dp,
                                                    color = if (iso == todayIsoDate() && !isSelected) IndigoPrimary else Color.Transparent,
                                                    shape = RoundedCornerShape(10.dp)
                                                )
                                                .clickable { selectedDateIso = iso },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                Text(
                                                    text = dayNum.toString(),
                                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                                    color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface
                                                )
                                                if (hasStudy || hasTest || hasGoal) {
                                                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                                        if (hasStudy) Box(Modifier.size(4.dp).clip(CircleShape).background(if (isSelected) Color.White else IndigoPrimary))
                                                        if (hasTest) Box(Modifier.size(4.dp).clip(CircleShape).background(if (isSelected) Color.White else SuccessEmerald))
                                                    }
                                                }
                                            }
                                        }
                                    } else {
                                        Spacer(Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                val daySessions = sessions.filter { it.dateIso == selectedDateIso }
                val dayMocks = mocks.filter { it.dateIso == selectedDateIso }
                val dayMcqs = mcqs.filter { it.dateIso == selectedDateIso }
                val dayTheories = theories.filter { it.dateIso == selectedDateIso }
                val dayGoals = goals.filter { it.dateIso == selectedDateIso }

                PastelSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                    Text("Activity on $selectedDateIso", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    val daySecs = daySessions.sumOf { it.durationSeconds }
                    Text(
                        text = "Study Time: ${formatDurationHms(daySecs)} (${daySessions.size} sessions)",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    dayMocks.forEach {
                        Text("• Mock: ${it.name} (${formatNumber(it.totalMarks)}/${formatNumber(it.maxMarks)})", style = MaterialTheme.typography.bodySmall)
                    }
                    dayMcqs.forEach {
                        Text("• MCQ Round: ${it.title} (${formatNumber(it.totalScore)}/360)", style = MaterialTheme.typography.bodySmall)
                    }
                    dayTheories.forEach {
                        Text("• Theory: ${it.title} (${formatNumber(it.combinedScore)}/90)", style = MaterialTheme.typography.bodySmall)
                    }

                    Spacer(Modifier.height(12.dp))
                    Text("Goals & Milestones (${dayGoals.size})", style = MaterialTheme.typography.titleSmall)
                    if (dayGoals.isEmpty()) {
                        Text("Tap + to schedule a study goal for $selectedDateIso.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        dayGoals.forEach { g ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                    Checkbox(
                                        checked = g.completed,
                                        onCheckedChange = { checked -> onSaveGoal(g.copy(completed = checked)) }
                                    )
                                    Column {
                                        Text(g.title, style = MaterialTheme.typography.bodyMedium)
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            SubjectBadge(g.subject)
                                            Text("${g.targetMinutes} mins", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                }
                                IconButton(onClick = { onDeleteGoal(g.id) }) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "Delete goal")
                                }
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(76.dp)) }
        }
    }

    if (showAddGoal) {
        AddGoalDialog(
            defaultDateIso = selectedDateIso,
            onDismiss = { showAddGoal = false },
            onSave = { onSaveGoal(it); showAddGoal = false }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddGoalDialog(
    defaultDateIso: String,
    onDismiss: () -> Unit,
    onSave: (StudyGoal) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var subject by remember { mutableStateOf("Physics") }
    var mins by remember { mutableStateOf("90") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Study Goal ($defaultDateIso)") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Goal Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Physics", "Chemistry", "Mathematics", "General").forEach { s ->
                        FilterChip(selected = subject == s, onClick = { subject = s }, label = { Text(s) })
                    }
                }
                OutlinedTextField(
                    value = mins,
                    onValueChange = { mins = it },
                    label = { Text("Target Minutes") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.isNotBlank()) {
                        onSave(
                            StudyGoal(
                                title = title.trim(),
                                dateIso = defaultDateIso,
                                subject = subject,
                                targetMinutes = (mins.toIntOrNull() ?: 60).coerceIn(0, 1440),
                                completed = false
                            )
                        )
                    }
                }
            ) { Text("Save Goal") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
