package com.example.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.ChapterRecord
import com.example.model.ChapterStrength
import com.example.model.JeeSyllabus
import com.example.model.Subject
import com.example.model.calculateAccuracy
import com.example.model.formatAccuracy
import com.example.model.formatNumber
import com.example.model.todayIsoDate
import com.example.ui.components.BarTrendChartCard
import com.example.ui.components.ChartBarPoint
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.PastelSurfaceCard
import com.example.ui.components.SearchBarField
import com.example.ui.components.SkeletonLoadingCards
import com.example.ui.components.StrengthPill
import com.example.ui.components.SubjectBadge
import com.example.ui.components.SubjectChapterPicker
import com.example.ui.theme.ErrorCoral
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SuccessEmerald
import com.example.ui.theme.WarningAmber
import com.example.viewmodel.UiState

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ChapterPerformanceScreen(
    state: UiState<List<ChapterRecord>>,
    onSave: (ChapterRecord) -> Unit,
    onDelete: (String) -> Unit
) {
    var search by remember { mutableStateOf("") }
    var subjectFilter by remember { mutableStateOf<String>("All") }
    var strengthFilter by remember { mutableStateOf<ChapterStrength?>(null) }
    var editing by remember { mutableStateOf<ChapterRecord?>(null) }
    var showForm by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<ChapterRecord?>(null) }

    val records = (state as? UiState.Success)?.data.orEmpty()
    val filtered = remember(records, search, subjectFilter, strengthFilter) {
        records.filter { r ->
            val matchSubject = subjectFilter == "All" || r.subject.equals(subjectFilter, ignoreCase = true)
            val matchStrength = strengthFilter == null || r.strength == strengthFilter
            val matchSearch = search.isBlank() || r.chapterName.contains(search, ignoreCase = true)
            matchSubject && matchStrength && matchSearch
        }.sortedByDescending { it.accuracyPercent }
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = { editing = null; showForm = true },
                modifier = Modifier.testTag("add_chapter_record_fab")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Add Chapter Performance")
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
                SearchBarField(
                    query = search,
                    onQueryChange = { search = it },
                    placeholder = "Search chapters..."
                )
            }
            item {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("All", "Physics", "Chemistry", "Mathematics").forEach { subj ->
                        FilterChip(
                            selected = subjectFilter == subj,
                            onClick = { subjectFilter = subj },
                            label = { Text(subj) }
                        )
                    }
                    listOf(ChapterStrength.STRONG, ChapterStrength.AVERAGE, ChapterStrength.WEAK).forEach { st ->
                        FilterChip(
                            selected = strengthFilter == st,
                            onClick = { strengthFilter = if (strengthFilter == st) null else st },
                            label = { Text(st.label) }
                        )
                    }
                }
            }

            if (filtered.isNotEmpty()) {
                item {
                    BarTrendChartCard(
                        title = "Chapter Accuracy Comparison (%)",
                        points = filtered.take(8).map {
                            ChartBarPoint(it.chapterName.take(8), it.accuracyPercent.toFloat(), "Acc")
                        },
                        valueFormatter = { "${it.toInt()}%" }
                    )
                }
                item {
                    ChapterMasteryHeatmap(records = filtered)
                }
            }

            when (state) {
                is UiState.Loading -> item { SkeletonLoadingCards(count = 4) }
                is UiState.Error -> item {
                    PastelSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                        Text(state.message, color = MaterialTheme.colorScheme.error)
                    }
                }
                is UiState.Success -> {
                    if (filtered.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Rounded.MenuBook,
                                title = "No Chapter Records Yet",
                                subtitle = "Log chapter-wise attempted, correct, wrong, unattempted, marks, and average solving time.",
                                actionLabel = "Log Chapter Stats",
                                onAction = { editing = null; showForm = true }
                            )
                        }
                    } else {
                        items(filtered, key = { it.id }) { ch ->
                            ChapterRecordCard(
                                record = ch,
                                onEdit = { editing = ch; showForm = true },
                                onDelete = { deleteTarget = ch }
                            )
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(76.dp)) }
        }
    }

    if (showForm) {
        ModalBottomSheet(onDismissRequest = { showForm = false }) {
            ChapterRecordFormSheet(
                initial = editing,
                onDismiss = { showForm = false },
                onSave = { onSave(it); showForm = false }
            )
        }
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Delete Chapter Record?") },
            text = { Text("Remove '${target.chapterName}' stats permanently?") },
            confirmButton = {
                TextButton(onClick = { onDelete(target.id); deleteTarget = null }) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun ChapterMasteryHeatmap(records: List<ChapterRecord>) {
    var tapped by remember { mutableStateOf<ChapterRecord?>(null) }
    PastelSurfaceCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Chapter Accuracy Heatmap", style = MaterialTheme.typography.titleMedium)
            tapped?.let {
                Text(
                    text = "${it.chapterName.take(18)}: ${formatAccuracy(it.accuracyPercent)}",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        val rows = records.take(24).chunked(6)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            rows.forEach { row ->
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    row.forEach { item ->
                        val bg = when (item.strength) {
                            ChapterStrength.STRONG -> SuccessEmerald.copy(alpha = 0.78f)
                            ChapterStrength.AVERAGE -> WarningAmber.copy(alpha = 0.78f)
                            ChapterStrength.WEAK -> ErrorCoral.copy(alpha = 0.78f)
                            ChapterStrength.UNRATED -> MaterialTheme.colorScheme.surfaceVariant
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(30.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(bg)
                                .clickable { tapped = item },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "${item.accuracyPercent.toInt()}%",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = Color.White,
                                maxLines = 1
                            )
                        }
                    }
                    repeat(6 - row.size) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun ChapterRecordCard(
    record: ChapterRecord,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    PastelSurfaceCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                SubjectBadge(record.subject)
                StrengthPill(record.strength)
            }
            Row {
                IconButton(onClick = onEdit) { Icon(Icons.Rounded.Edit, contentDescription = "Edit") }
                IconButton(onClick = onDelete) { Icon(Icons.Rounded.Delete, contentDescription = "Delete") }
            }
        }
        Text(
            text = record.chapterName,
            style = MaterialTheme.typography.titleMedium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Accuracy: ${formatAccuracy(record.accuracyPercent)}",
                style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = "Marks: ${formatNumber(record.marksObtained)}/${formatNumber(record.maxMarks)}",
                style = MaterialTheme.typography.bodySmall
            )
        }
        Spacer(Modifier.height(6.dp))
        LinearProgressIndicator(
            progress = { (record.accuracyPercent / 100.0).toFloat().coerceIn(0f, 1f) },
            modifier = Modifier
                .fillMaxWidth()
                .height(7.dp)
                .clip(RoundedCornerShape(50)),
            color = when (record.strength) {
                ChapterStrength.STRONG -> SuccessEmerald
                ChapterStrength.AVERAGE -> WarningAmber
                ChapterStrength.WEAK -> ErrorCoral
                ChapterStrength.UNRATED -> MaterialTheme.colorScheme.primary
            },
            trackColor = MaterialTheme.colorScheme.surfaceVariant
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "Attempted: ${record.attemptedCount} (C:${record.correctCount} W:${record.wrongCount}) • Unattempted: ${record.unattemptedCount} • Avg Time: ${record.avgTimePerQuestionSec}s • Tests: ${record.testAppearances}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun ChapterRecordFormSheet(
    initial: ChapterRecord?,
    onDismiss: () -> Unit,
    onSave: (ChapterRecord) -> Unit
) {
    var subject by remember { mutableStateOf(Subject.fromLabel(initial?.subject ?: "Physics")) }
    var chapter by remember { mutableStateOf(initial?.chapterName ?: JeeSyllabus.physicsChapters.first()) }
    var correct by remember { mutableStateOf(initial?.correctCount?.toString() ?: "") }
    var wrong by remember { mutableStateOf(initial?.wrongCount?.toString() ?: "") }
    var unattempted by remember { mutableStateOf(initial?.unattemptedCount?.toString() ?: "") }
    var marksObtained by remember { mutableStateOf(initial?.marksObtained?.let { formatNumber(it) } ?: "") }
    var maxMarks by remember { mutableStateOf(initial?.maxMarks?.let { formatNumber(it) } ?: "100") }
    var avgSec by remember { mutableStateOf(initial?.avgTimePerQuestionSec?.toString() ?: "90") }
    var appearances by remember { mutableStateOf(initial?.testAppearances?.toString() ?: "1") }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(if (initial == null) "Log Chapter Performance" else "Update Chapter Performance", style = MaterialTheme.typography.headlineSmall)
        SubjectChapterPicker(
            selectedSubject = subject,
            selectedChapter = chapter,
            onSubjectSelected = {
                subject = it
                chapter = JeeSyllabus.chaptersFor(it).firstOrNull() ?: chapter
            },
            onChapterSelected = { chapter = it }
        )
        OutlinedTextField(
            value = chapter,
            onValueChange = { chapter = it },
            label = { Text("Chapter Name") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = correct, onValueChange = { correct = it }, label = { Text("Correct") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f), singleLine = true)
            OutlinedTextField(value = wrong, onValueChange = { wrong = it }, label = { Text("Wrong") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f), singleLine = true)
            OutlinedTextField(value = unattempted, onValueChange = { unattempted = it }, label = { Text("Skipped") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f), singleLine = true)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = marksObtained, onValueChange = { marksObtained = it }, label = { Text("Marks") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f), singleLine = true)
            OutlinedTextField(value = maxMarks, onValueChange = { maxMarks = it }, label = { Text("Max Marks") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f), singleLine = true)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = avgSec, onValueChange = { avgSec = it }, label = { Text("Avg Time/Q (s)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f), singleLine = true)
            OutlinedTextField(value = appearances, onValueChange = { appearances = it }, label = { Text("Test Appearances") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f), singleLine = true)
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = onDismiss) { Text("Cancel") }
            Button(onClick = {
                val c = correct.toIntOrNull() ?: 0
                val w = wrong.toIntOrNull() ?: 0
                val u = unattempted.toIntOrNull() ?: 0
                val attempted = c + w
                val acc = calculateAccuracy(c, w)
                val prevHist = initial?.recentAccuracyHistory.orEmpty()
                val nextHist = (prevHist + acc).takeLast(12)
                onSave(
                    ChapterRecord(
                        id = initial?.id ?: "",
                        subject = subject.label,
                        chapterName = chapter.trim().ifBlank { "General" },
                        attemptedCount = attempted,
                        correctCount = c,
                        wrongCount = w,
                        unattemptedCount = u,
                        marksObtained = marksObtained.toDoubleOrNull() ?: (c * 4.0 - w),
                        maxMarks = (maxMarks.toDoubleOrNull() ?: (attempted * 4.0)).coerceAtLeast(0.0),
                        avgTimePerQuestionSec = (avgSec.toIntOrNull() ?: 90).coerceIn(0, 3600),
                        testAppearances = (appearances.toIntOrNull() ?: 1).coerceAtLeast(0),
                        lastTestDateIso = todayIsoDate(),
                        recentAccuracyHistory = nextHist
                    )
                )
            }) { Text("Save Chapter") }
        }
        Spacer(Modifier.height(16.dp))
    }
}
