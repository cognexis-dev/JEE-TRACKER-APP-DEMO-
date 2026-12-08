package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.model.McqRound
import com.example.model.formatAccuracy
import com.example.model.formatNumber
import com.example.model.todayIsoDate
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.PastelSurfaceCard
import com.example.ui.components.SearchBarField
import com.example.ui.components.SkeletonLoadingCards
import com.example.ui.components.SubjectBadge
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.viewmodel.UiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun McqRoundsScreen(
    state: UiState<List<McqRound>>,
    onSave: (McqRound) -> Unit,
    onDelete: (String) -> Unit
) {
    var search by remember { mutableStateOf("") }
    var editingRound by remember { mutableStateOf<McqRound?>(null) }
    var showForm by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<McqRound?>(null) }

    val rounds = (state as? UiState.Success)?.data.orEmpty().sortedByDescending { it.dateIso }
    val filtered = remember(rounds, search) {
        if (search.isBlank()) rounds
        else rounds.filter { it.title.contains(search, ignoreCase = true) || it.dateIso.contains(search, ignoreCase = true) }
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = { editingRound = null; showForm = true },
                modifier = Modifier.testTag("add_mcq_round_fab")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Add MCQ Round")
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "${rounds.size} MCQ Rounds (Each Subject /120)",
                style = MaterialTheme.typography.titleMedium
            )
            SearchBarField(
                query = search,
                onQueryChange = { search = it },
                placeholder = "Search MCQ rounds..."
            )
            when (state) {
                is UiState.Loading -> SkeletonLoadingCards(count = 3)
                is UiState.Error -> PastelSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                    Text(state.message, color = MaterialTheme.colorScheme.error)
                }
                is UiState.Success -> {
                    if (filtered.isEmpty()) {
                        EmptyStateCard(
                            icon = Icons.Rounded.Quiz,
                            title = "No MCQ Rounds Logged",
                            subtitle = "Save separate Physics, Chemistry, and Mathematics scores (each out of 120) with question counts.",
                            actionLabel = "Log MCQ Round",
                            onAction = { editingRound = null; showForm = true }
                        )
                    } else {
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            items(filtered, key = { it.id }) { round ->
                                McqRoundCard(
                                    round = round,
                                    onEdit = { editingRound = round; showForm = true },
                                    onDelete = { deleteTarget = round }
                                )
                            }
                            item { Spacer(Modifier.height(76.dp)) }
                        }
                    }
                }
            }
        }
    }

    if (showForm) {
        ModalBottomSheet(onDismissRequest = { showForm = false }) {
            McqRoundFormSheet(
                initial = editingRound,
                onDismiss = { showForm = false },
                onSave = { onSave(it); showForm = false }
            )
        }
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Delete MCQ Round?") },
            text = { Text("Delete '${target.title}' permanently?") },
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
private fun McqRoundCard(round: McqRound, onEdit: () -> Unit, onDelete: () -> Unit) {
    PastelSurfaceCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(round.title, style = MaterialTheme.typography.titleMedium)
                Text(
                    "${round.dateIso} • ${round.timeTakenMinutes} mins",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row {
                IconButton(onClick = onEdit) { Icon(Icons.Rounded.Edit, contentDescription = "Edit") }
                IconButton(onClick = onDelete) { Icon(Icons.Rounded.Delete, contentDescription = "Delete") }
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${formatNumber(round.totalScore)} / 360",
                style = MaterialTheme.typography.headlineSmall.copy(fontFamily = JetBrainsMonoFontFamily)
            )
            Text(
                text = "Overall Accuracy: ${formatAccuracy(round.overallAccuracy)}",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Spacer(Modifier.height(10.dp))
        SubjectRowLine("Physics", round.physicsScore, round.physicsCorrect, round.physicsWrong, round.physicsUnattempted, round.physicsAccuracy)
        Spacer(Modifier.height(6.dp))
        SubjectRowLine("Chemistry", round.chemistryScore, round.chemistryCorrect, round.chemistryWrong, round.chemistryUnattempted, round.chemistryAccuracy)
        Spacer(Modifier.height(6.dp))
        SubjectRowLine("Mathematics", round.mathsScore, round.mathsCorrect, round.mathsWrong, round.mathsUnattempted, round.mathsAccuracy)
    }
}

@Composable
private fun SubjectRowLine(
    label: String,
    score: Double,
    c: Int,
    w: Int,
    u: Int,
    acc: Double
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        SubjectBadge(label)
        Text(
            text = "${formatNumber(score)}/120  •  C:$c W:$w U:$u",
            style = MaterialTheme.typography.bodySmall
        )
        Text(
            text = formatAccuracy(acc),
            style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily)
        )
    }
}

@Composable
private fun McqRoundFormSheet(
    initial: McqRound?,
    onDismiss: () -> Unit,
    onSave: (McqRound) -> Unit
) {
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var dateIso by remember { mutableStateOf(initial?.dateIso ?: todayIsoDate()) }
    var timeMins by remember { mutableStateOf(initial?.timeTakenMinutes?.toString() ?: "120") }

    var pScore by remember { mutableStateOf(initial?.physicsScore?.let { formatNumber(it) } ?: "") }
    var pC by remember { mutableStateOf(initial?.physicsCorrect?.toString() ?: "") }
    var pW by remember { mutableStateOf(initial?.physicsWrong?.toString() ?: "") }
    var pU by remember { mutableStateOf(initial?.physicsUnattempted?.toString() ?: "") }

    var cScore by remember { mutableStateOf(initial?.chemistryScore?.let { formatNumber(it) } ?: "") }
    var cC by remember { mutableStateOf(initial?.chemistryCorrect?.toString() ?: "") }
    var cW by remember { mutableStateOf(initial?.chemistryWrong?.toString() ?: "") }
    var cU by remember { mutableStateOf(initial?.chemistryUnattempted?.toString() ?: "") }

    var mScore by remember { mutableStateOf(initial?.mathsScore?.let { formatNumber(it) } ?: "") }
    var mC by remember { mutableStateOf(initial?.mathsCorrect?.toString() ?: "") }
    var mW by remember { mutableStateOf(initial?.mathsWrong?.toString() ?: "") }
    var mU by remember { mutableStateOf(initial?.mathsUnattempted?.toString() ?: "") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(if (initial == null) "Log MCQ Round" else "Edit MCQ Round", style = MaterialTheme.typography.headlineSmall)
        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            label = { Text("Round Title") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(value = dateIso, onValueChange = { dateIso = it }, label = { Text("Date") }, modifier = Modifier.weight(1f), singleLine = true)
            OutlinedTextField(value = timeMins, onValueChange = { timeMins = it }, label = { Text("Time (mins)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f), singleLine = true)
        }

        SubjectInputGroup("Physics (out of 120)", pScore, { pScore = it }, pC, { pC = it }, pW, { pW = it }, pU, { pU = it })
        SubjectInputGroup("Chemistry (out of 120)", cScore, { cScore = it }, cC, { cC = it }, cW, { cW = it }, cU, { cU = it })
        SubjectInputGroup("Mathematics (out of 120)", mScore, { mScore = it }, mC, { mC = it }, mW, { mW = it }, mU, { mU = it })

        if (errorMsg != null) {
            Text(errorMsg!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = onDismiss) { Text("Cancel") }
            Button(onClick = {
                if (title.isBlank()) { errorMsg = "Enter a round title."; return@Button }
                onSave(
                    McqRound(
                        id = initial?.id ?: "",
                        title = title.trim(),
                        dateIso = dateIso.trim().ifBlank { todayIsoDate() },
                        physicsScore = (pScore.toDoubleOrNull() ?: 0.0).coerceIn(-120.0, 120.0),
                        chemistryScore = (cScore.toDoubleOrNull() ?: 0.0).coerceIn(-120.0, 120.0),
                        mathsScore = (mScore.toDoubleOrNull() ?: 0.0).coerceIn(-120.0, 120.0),
                        physicsCorrect = (pC.toIntOrNull() ?: 0).coerceIn(0, 120),
                        physicsWrong = (pW.toIntOrNull() ?: 0).coerceIn(0, 120),
                        physicsUnattempted = (pU.toIntOrNull() ?: 0).coerceIn(0, 120),
                        chemistryCorrect = (cC.toIntOrNull() ?: 0).coerceIn(0, 120),
                        chemistryWrong = (cW.toIntOrNull() ?: 0).coerceIn(0, 120),
                        chemistryUnattempted = (cU.toIntOrNull() ?: 0).coerceIn(0, 120),
                        mathsCorrect = (mC.toIntOrNull() ?: 0).coerceIn(0, 120),
                        mathsWrong = (mW.toIntOrNull() ?: 0).coerceIn(0, 120),
                        mathsUnattempted = (mU.toIntOrNull() ?: 0).coerceIn(0, 120),
                        timeTakenMinutes = timeMins.toIntOrNull() ?: 120
                    )
                )
            }) { Text("Save Round") }
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun SubjectInputGroup(
    heading: String,
    score: String, onScore: (String) -> Unit,
    c: String, onC: (String) -> Unit,
    w: String, onW: (String) -> Unit,
    u: String, onU: (String) -> Unit
) {
    Text(heading, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        OutlinedTextField(value = score, onValueChange = onScore, label = { Text("Score") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1.2f), singleLine = true)
        OutlinedTextField(value = c, onValueChange = onC, label = { Text("C") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f), singleLine = true)
        OutlinedTextField(value = w, onValueChange = onW, label = { Text("W") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f), singleLine = true)
        OutlinedTextField(value = u, onValueChange = onU, label = { Text("U") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f), singleLine = true)
    }
}
