package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.model.StudySession
import com.example.model.Subject
import com.example.model.formatDurationHms
import com.example.model.formatHoursCompact
import com.example.ui.components.AnimatedCircularRing
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.PastelSurfaceCard
import com.example.ui.components.SkeletonLoadingCards
import com.example.ui.components.SubjectBadge
import com.example.ui.components.SubjectChapterPicker
import com.example.ui.components.subjectColor
import com.example.ui.theme.IndigoPrimary
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SuccessEmerald
import com.example.viewmodel.DashboardMetrics
import com.example.viewmodel.TimerState
import com.example.viewmodel.UiState

@Composable
fun StudyTimerScreen(
    timerState: TimerState,
    metrics: DashboardMetrics,
    sessionsState: UiState<List<StudySession>>,
    onSelectSubject: (Subject) -> Unit,
    onSelectChapter: (String) -> Unit,
    onNotesChange: (String) -> Unit,
    onStart: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onStopAndSave: () -> Unit,
    onDiscard: () -> Unit,
    onDeleteSession: (String) -> Unit
) {
    val sessions = (sessionsState as? UiState.Success)?.data.orEmpty()
        .sortedByDescending { it.startedAtMillis }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SummaryMiniCard("Today", formatHoursCompact(metrics.todayStudySeconds), Modifier.weight(1f))
                SummaryMiniCard("This Week", formatHoursCompact(metrics.weekStudySeconds), Modifier.weight(1f))
                SummaryMiniCard("This Month", formatHoursCompact(metrics.monthStudySeconds), Modifier.weight(1f))
            }
        }

        item {
            PastelSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    val ringProgress = ((timerState.elapsedSeconds % 3600) / 3600f).coerceIn(0.02f, 1f)
                    AnimatedCircularRing(
                        progress = if (timerState.elapsedSeconds == 0) 0f else ringProgress,
                        centerLabel = formatDurationHms(timerState.elapsedSeconds),
                        subtitle = if (!timerState.running) "Ready" else if (timerState.paused) "Paused" else "Focusing",
                        color = subjectColor(timerState.subject.label),
                        size = 188.dp,
                        strokeWidth = 14.dp
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (!timerState.running) {
                            Button(
                                onClick = onStart,
                                modifier = Modifier.weight(1f).height(50.dp).testTag("timer_start_button"),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                                Spacer(Modifier.size(6.dp))
                                Text("Start Focus")
                            }
                        } else {
                            if (timerState.paused) {
                                Button(
                                    onClick = onResume,
                                    modifier = Modifier.weight(1f).height(50.dp).testTag("timer_resume_button"),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                                    Spacer(Modifier.size(4.dp))
                                    Text("Resume")
                                }
                            } else {
                                OutlinedButton(
                                    onClick = onPause,
                                    modifier = Modifier.weight(1f).height(50.dp).testTag("timer_pause_button"),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Icon(Icons.Rounded.Pause, contentDescription = null)
                                    Spacer(Modifier.size(4.dp))
                                    Text("Pause")
                                }
                            }

                            Button(
                                onClick = onStopAndSave,
                                colors = ButtonDefaults.buttonColors(containerColor = SuccessEmerald),
                                modifier = Modifier.weight(1f).height(50.dp).testTag("timer_stop_save_button"),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(Icons.Rounded.Stop, contentDescription = null)
                                Spacer(Modifier.size(4.dp))
                                Text("Stop & Save")
                            }

                            IconButton(
                                onClick = onDiscard,
                                modifier = Modifier.size(50.dp)
                            ) {
                                Icon(Icons.Rounded.RestartAlt, contentDescription = "Reset timer")
                            }
                        }
                    }

                    SubjectChapterPicker(
                        selectedSubject = timerState.subject,
                        selectedChapter = timerState.chapter,
                        onSubjectSelected = onSelectSubject,
                        onChapterSelected = onSelectChapter,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = timerState.notes,
                        onValueChange = onNotesChange,
                        label = { Text("Session Notes (problems solved, concepts...)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        item {
            Text("Saved Study Sessions (${sessions.size})", style = MaterialTheme.typography.titleMedium)
        }

        when (sessionsState) {
            is UiState.Loading -> item { SkeletonLoadingCards(count = 3) }
            is UiState.Error -> item {
                PastelSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                    Text(sessionsState.message, color = MaterialTheme.colorScheme.error)
                }
            }
            is UiState.Success -> {
                if (sessions.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Rounded.Timer,
                            title = "No Study Sessions Yet",
                            subtitle = "Start the timer above, select a subject & chapter, and save your study log."
                        )
                    }
                } else {
                    items(sessions, key = { it.id }) { s ->
                        PastelSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        SubjectBadge(s.subject)
                                        Text(
                                            text = formatDurationHms(s.durationSeconds),
                                            style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                            color = IndigoPrimary
                                        )
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    Text(s.chapterName, style = MaterialTheme.typography.titleSmall)
                                    Text(s.dateIso, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    if (!s.notes.isNullOrBlank()) {
                                        Text(s.notes, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                IconButton(onClick = { onDeleteSession(s.id) }) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "Delete session")
                                }
                            }
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
private fun SummaryMiniCard(label: String, value: String, modifier: Modifier = Modifier) {
    PastelSurfaceCard(modifier = modifier) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(4.dp))
        Text(value, style = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMonoFontFamily))
    }
}
