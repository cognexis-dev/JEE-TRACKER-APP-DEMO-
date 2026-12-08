package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.model.AnalysedPaper
import com.example.model.ExtractedQuestion
import com.example.model.JeeSyllabus
import com.example.model.formatNumber
import com.example.ui.components.BarTrendChartCard
import com.example.ui.components.ChartBarPoint
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.PastelSurfaceCard
import com.example.ui.components.SkeletonLoadingCards
import com.example.ui.components.SubjectBadge
import com.example.ui.theme.IndigoPrimary
import com.example.ui.theme.SuccessEmerald
import com.example.ui.theme.WarningAmberSoft
import com.example.viewmodel.PaperAnalyserUiState
import com.example.viewmodel.UiState

@Composable
fun PaperAnalyserScreen(
    analyserState: PaperAnalyserUiState,
    papersState: UiState<List<AnalysedPaper>>,
    selectedPaperId: String?,
    selectedPaperQuestionsState: UiState<List<ExtractedQuestion>>,
    onAnalysePdf: (android.net.Uri, String) -> Unit,
    onAnalyseImages: (List<android.net.Uri>, String) -> Unit,
    onUpdateDraftQuestion: (Int, ExtractedQuestion) -> Unit,
    onSaveDraft: () -> Unit,
    onDiscardDraft: () -> Unit,
    onSelectPaper: (String?) -> Unit,
    onUpdateSavedQuestion: (String, ExtractedQuestion, List<ExtractedQuestion>) -> Unit,
    onDeletePaper: (String) -> Unit
) {
    val context = LocalContext.current
    var paperTitle by remember { mutableStateOf("") }
    var editingDraftIndex by remember { mutableIntStateOf(-1) }
    var editingSavedQuestion by remember { mutableStateOf<ExtractedQuestion?>(null) }
    var onlyNeedsReview by remember { mutableStateOf(false) }

    val pdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onAnalysePdf(uri, paperTitle.ifBlank { "JEE PDF Paper" })
        }
    }

    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(8)
    ) { uris ->
        if (uris.isNotEmpty()) {
            onAnalyseImages(uris, paperTitle.ifBlank { "JEE Image Paper (${uris.size}p)" })
        }
    }

    val papers = (papersState as? UiState.Success)?.data.orEmpty().sortedByDescending { it.dateIso }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (analyserState is PaperAnalyserUiState.ReviewDraft) {
            DraftReviewContent(
                draft = analyserState,
                onlyNeedsReview = onlyNeedsReview,
                onToggleNeedsReview = { onlyNeedsReview = !onlyNeedsReview },
                onEditQuestion = { idx -> editingDraftIndex = idx },
                onSaveDraft = onSaveDraft,
                onDiscardDraft = onDiscardDraft
            )
        } else if (selectedPaperId != null) {
            val paper = papers.firstOrNull { it.id == selectedPaperId }
            val questions = (selectedPaperQuestionsState as? UiState.Success)?.data.orEmpty()
            SavedPaperDetailContent(
                paper = paper,
                questionsState = selectedPaperQuestionsState,
                onlyNeedsReview = onlyNeedsReview,
                onToggleNeedsReview = { onlyNeedsReview = !onlyNeedsReview },
                onBack = { onSelectPaper(null) },
                onEditQuestion = { editingSavedQuestion = it }
            )
            editingSavedQuestion?.let { q ->
                EditQuestionDialog(
                    question = q,
                    onDismiss = { editingSavedQuestion = null },
                    onSave = { updated ->
                        onUpdateSavedQuestion(selectedPaperId, updated, questions)
                        editingSavedQuestion = null
                    }
                )
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                item {
                    PastelSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                        Text("AI PDF & Image Paper Analyser", style = MaterialTheme.typography.titleLarge)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Upload a JEE PDF or multi-page images. Gemini extracts every question, subject, chapter, topic, type, and marks—marking uncertain items as Needs Review without inventing classifications.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(12.dp))
                        OutlinedTextField(
                            value = paperTitle,
                            onValueChange = { paperTitle = it },
                            label = { Text("Paper Title (optional)") },
                            modifier = Modifier.fillMaxWidth().testTag("paper_title_input"),
                            singleLine = true
                        )
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = { pdfLauncher.launch(arrayOf("application/pdf")) },
                                enabled = analyserState !is PaperAnalyserUiState.Loading,
                                modifier = Modifier.weight(1f).testTag("upload_pdf_button"),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.size(6.dp))
                                Text("Upload PDF")
                            }
                            OutlinedButton(
                                onClick = {
                                    imagePickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                enabled = analyserState !is PaperAnalyserUiState.Loading,
                                modifier = Modifier.weight(1f).testTag("upload_images_button"),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.size(6.dp))
                                Text("Pick Images")
                            }
                        }

                        if (analyserState is PaperAnalyserUiState.Loading) {
                            Spacer(Modifier.height(14.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp)
                                Text(analyserState.statusMessage, style = MaterialTheme.typography.bodyMedium)
                            }
                        }

                        if (analyserState is PaperAnalyserUiState.Error) {
                            Spacer(Modifier.height(12.dp))
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.errorContainer,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = analyserState.message,
                                    color = MaterialTheme.colorScheme.error,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }
                    }
                }

                item {
                    Text("Saved Analysed Papers (${papers.size})", style = MaterialTheme.typography.titleMedium)
                }

                when (papersState) {
                    is UiState.Loading -> item { SkeletonLoadingCards(count = 2) }
                    is UiState.Error -> item {
                        PastelSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                            Text(papersState.message, color = MaterialTheme.colorScheme.error)
                        }
                    }
                    is UiState.Success -> {
                        if (papers.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    icon = Icons.Rounded.Description,
                                    title = "No Papers Analysed Yet",
                                    subtitle = "Upload a JEE paper PDF or photo set above to extract questions and chapter distribution."
                                )
                            }
                        } else {
                            items(papers, key = { it.id }) { p ->
                                PastelSurfaceCard(
                                    modifier = Modifier.fillMaxWidth(),
                                    onClick = { onSelectPaper(p.id) }
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(p.title, style = MaterialTheme.typography.titleMedium)
                                            Text(
                                                "${p.dateIso} • ${p.sourceType} (${p.pageCount}p) • ${p.totalQuestions} questions",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            if (p.needsReviewCount > 0) {
                                                Spacer(Modifier.height(4.dp))
                                                Text(
                                                    text = "${p.needsReviewCount} question(s) need manual review",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = Color(0xFFB45309)
                                                )
                                            }
                                        }
                                        IconButton(onClick = { onDeletePaper(p.id) }) {
                                            Icon(Icons.Rounded.Delete, contentDescription = "Delete paper")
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
    }

    if (analyserState is PaperAnalyserUiState.ReviewDraft && editingDraftIndex in analyserState.questions.indices) {
        EditQuestionDialog(
            question = analyserState.questions[editingDraftIndex],
            onDismiss = { editingDraftIndex = -1 },
            onSave = { updated ->
                onUpdateDraftQuestion(editingDraftIndex, updated)
                editingDraftIndex = -1
            }
        )
    }
}

@Composable
private fun DraftReviewContent(
    draft: PaperAnalyserUiState.ReviewDraft,
    onlyNeedsReview: Boolean,
    onToggleNeedsReview: () -> Unit,
    onEditQuestion: (Int) -> Unit,
    onSaveDraft: () -> Unit,
    onDiscardDraft: () -> Unit
) {
    val reviewCount = draft.questions.count { it.needsReview }
    val distribution = remember(draft.questions) {
        draft.questions.groupingBy { it.chapter }.eachCount()
            .entries.sortedByDescending { it.value }.take(8)
            .map { ChartBarPoint(it.key, it.value.toFloat(), "Qs") }
    }

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            PastelSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                Text("Review Extracted Paper: ${draft.title}", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(4.dp))
                Text(draft.summaryNote, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("${draft.questions.size} Qs • $reviewCount Needs Review", style = MaterialTheme.typography.labelLarge)
                    FilterChip(
                        selected = onlyNeedsReview,
                        onClick = onToggleNeedsReview,
                        label = { Text("Needs Review Only") }
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(onClick = onDiscardDraft, modifier = Modifier.weight(1f)) { Text("Discard") }
                    Button(
                        onClick = onSaveDraft,
                        modifier = Modifier.weight(1f).testTag("save_analysed_paper_button")
                    ) { Text("Save to Cloud") }
                }
            }
        }
        item {
            BarTrendChartCard(
                title = "Chapter-Wise Question Distribution",
                points = distribution,
                barColor = IndigoPrimary,
                valueFormatter = { "${it.toInt()}" }
            )
        }
        itemsIndexed(draft.questions) { idx, q ->
            if (!onlyNeedsReview || q.needsReview) {
                ExtractedQuestionCard(q = q, onEdit = { onEditQuestion(idx) })
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
private fun SavedPaperDetailContent(
    paper: AnalysedPaper?,
    questionsState: UiState<List<ExtractedQuestion>>,
    onlyNeedsReview: Boolean,
    onToggleNeedsReview: () -> Unit,
    onBack: () -> Unit,
    onEditQuestion: (ExtractedQuestion) -> Unit
) {
    val questions = (questionsState as? UiState.Success)?.data.orEmpty()
    val distribution = remember(questions) {
        questions.groupingBy { it.chapter }.eachCount()
            .entries.sortedByDescending { it.value }.take(8)
            .map { ChartBarPoint(it.key, it.value.toFloat(), "Qs") }
    }

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IconButton(onClick = onBack) { Icon(Icons.Rounded.ArrowBack, contentDescription = "Back") }
                Column(modifier = Modifier.weight(1f)) {
                    Text(paper?.title ?: "Paper Details", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "${questions.size} questions • ${questions.count { it.needsReview }} needs review",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                FilterChip(
                    selected = onlyNeedsReview,
                    onClick = onToggleNeedsReview,
                    label = { Text("Needs Review") }
                )
            }
        }
        if (distribution.isNotEmpty()) {
            item {
                BarTrendChartCard(
                    title = "Chapter-Wise Question Distribution",
                    points = distribution,
                    barColor = IndigoPrimary,
                    valueFormatter = { "${it.toInt()}" }
                )
            }
        }
        when (questionsState) {
            is UiState.Loading -> item { SkeletonLoadingCards(count = 3) }
            is UiState.Error -> item { Text(questionsState.message, color = MaterialTheme.colorScheme.error) }
            is UiState.Success -> {
                val shown = if (onlyNeedsReview) questions.filter { it.needsReview } else questions
                items(shown, key = { it.id }) { q ->
                    ExtractedQuestionCard(q = q, onEdit = { onEditQuestion(q) })
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
private fun ExtractedQuestionCard(q: ExtractedQuestion, onEdit: () -> Unit) {
    PastelSurfaceCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(q.questionNumber, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                SubjectBadge(q.subject)
                if (q.needsReview) {
                    Surface(shape = RoundedCornerShape(50), color = WarningAmberSoft) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Rounded.Warning, contentDescription = null, tint = Color(0xFFB45309), modifier = Modifier.size(13.dp))
                            Text("Needs Review", style = MaterialTheme.typography.labelSmall, color = Color(0xFFB45309))
                        }
                    }
                } else {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = "Verified", tint = SuccessEmerald, modifier = Modifier.size(16.dp))
                }
            }
            IconButton(onClick = onEdit) {
                Icon(Icons.Rounded.Edit, contentDescription = "Correct question classification")
            }
        }
        Text(
            text = "${q.chapter} ${if (q.topic.isNotBlank()) "• ${q.topic}" else ""}",
            style = MaterialTheme.typography.titleSmall
        )
        Text(
            text = "${q.questionType} • ${formatNumber(q.marks)} marks",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary
        )
        if (q.questionPreview.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(q.questionPreview, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditQuestionDialog(
    question: ExtractedQuestion,
    onDismiss: () -> Unit,
    onSave: (ExtractedQuestion) -> Unit
) {
    var subject by remember { mutableStateOf(question.subject) }
    var chapter by remember { mutableStateOf(question.chapter) }
    var topic by remember { mutableStateOf(question.topic) }
    var qType by remember { mutableStateOf(question.questionType) }
    var marks by remember { mutableStateOf(formatNumber(question.marks)) }
    var needsReview by remember { mutableStateOf(question.needsReview) }
    var chapterMenuExpanded by remember { mutableStateOf(false) }

    val chapterOptions = remember(subject) { JeeSyllabus.chaptersForLabel(subject) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit ${question.questionNumber}") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Subject", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Physics", "Chemistry", "Mathematics", "Needs Review").forEach { s ->
                        FilterChip(
                            selected = subject == s,
                            onClick = {
                                subject = s
                                if (s != "Needs Review" && chapter == "Needs Review") {
                                    chapter = JeeSyllabus.chaptersForLabel(s).firstOrNull() ?: "General"
                                }
                                needsReview = (s == "Needs Review" || chapter == "Needs Review")
                            },
                            label = { Text(s) }
                        )
                    }
                }

                OutlinedTextField(
                    value = chapter,
                    onValueChange = { chapter = it; needsReview = it.equals("Needs Review", ignoreCase = true) },
                    label = { Text("Chapter") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                TextButton(onClick = { chapterMenuExpanded = true }) { Text("Pick from JEE Syllabus") }
                DropdownMenu(expanded = chapterMenuExpanded, onDismissRequest = { chapterMenuExpanded = false }) {
                    chapterOptions.forEach { ch ->
                        DropdownMenuItem(
                            text = { Text(ch) },
                            onClick = {
                                chapter = ch
                                needsReview = false
                                chapterMenuExpanded = false
                            }
                        )
                    }
                }

                OutlinedTextField(value = topic, onValueChange = { topic = it }, label = { Text("Topic") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = qType, onValueChange = { qType = it }, label = { Text("Question Type") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    value = marks,
                    onValueChange = { marks = it },
                    label = { Text("Marks") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                FilterChip(
                    selected = needsReview,
                    onClick = { needsReview = !needsReview },
                    label = { Text(if (needsReview) "Flagged: Needs Review" else "Marked: Verified") }
                )
            }
        },
        confirmButton = {
            Button(onClick = {
                onSave(
                    question.copy(
                        subject = subject,
                        chapter = chapter.ifBlank { "Needs Review" },
                        topic = topic,
                        questionType = qType.ifBlank { "MCQ Single" },
                        marks = (marks.toDoubleOrNull() ?: 4.0).coerceIn(0.0, 100.0),
                        needsReview = needsReview
                    )
                )
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
