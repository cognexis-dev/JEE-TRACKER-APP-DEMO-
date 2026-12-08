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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.model.TheoryTest
import com.example.model.formatAccuracy
import com.example.model.formatNumber
import com.example.model.todayIsoDate
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.PastelSurfaceCard
import com.example.ui.components.SearchBarField
import com.example.ui.components.SkeletonLoadingCards
import com.example.ui.theme.ChemistryTeal
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.MathsIndigo
import com.example.ui.theme.PhysicsBlue
import com.example.viewmodel.UiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TheoryTestsScreen(
    state: UiState<List<TheoryTest>>,
    onSave: (TheoryTest) -> Unit,
    onDelete: (String) -> Unit
) {
    var search by remember { mutableStateOf("") }
    var editing by remember { mutableStateOf<TheoryTest?>(null) }
    var showForm by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<TheoryTest?>(null) }

    val tests = (state as? UiState.Success)?.data.orEmpty().sortedByDescending { it.dateIso }
    val filtered = remember(tests, search) {
        if (search.isBlank()) tests
        else tests.filter { it.title.contains(search, ignoreCase = true) || it.dateIso.contains(search, ignoreCase = true) }
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = { editing = null; showForm = true },
                modifier = Modifier.testTag("add_theory_test_fab")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Add Theory Test")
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
                text = "${tests.size} Theory Tests (Each Subject /30 • Combined /90)",
                style = MaterialTheme.typography.titleMedium
            )
            SearchBarField(
                query = search,
                onQueryChange = { search = it },
                placeholder = "Search theory tests..."
            )
            when (state) {
                is UiState.Loading -> SkeletonLoadingCards(count = 3)
                is UiState.Error -> PastelSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                    Text(state.message, color = MaterialTheme.colorScheme.error)
                }
                is UiState.Success -> {
                    if (filtered.isEmpty()) {
                        EmptyStateCard(
                            icon = Icons.Rounded.EditNote,
                            title = "No Theory Tests Recorded",
                            subtitle = "Track Physics, Chemistry, and Mathematics descriptive/theory scores out of 30 each.",
                            actionLabel = "Log Theory Test",
                            onAction = { editing = null; showForm = true }
                        )
                    } else {
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            items(filtered, key = { it.id }) { item ->
                                TheoryTestCard(
                                    test = item,
                                    onEdit = { editing = item; showForm = true },
                                    onDelete = { deleteTarget = item }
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
            TheoryTestFormSheet(
                initial = editing,
                onDismiss = { showForm = false },
                onSave = { onSave(it); showForm = false }
            )
        }
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Delete Theory Test?") },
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
private fun TheoryTestCard(test: TheoryTest, onEdit: () -> Unit, onDelete: () -> Unit) {
    PastelSurfaceCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(test.title, style = MaterialTheme.typography.titleMedium)
                Text(
                    "${test.dateIso} • ${test.timeTakenMinutes} mins",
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
                text = "Combined: ${formatNumber(test.combinedScore)} / 90",
                style = MaterialTheme.typography.headlineSmall.copy(fontFamily = JetBrainsMonoFontFamily)
            )
            Text(
                text = formatAccuracy(test.combinedPercent),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Spacer(Modifier.height(10.dp))
        TheoryBar("Physics", test.physicsScore, PhysicsBlue)
        Spacer(Modifier.height(6.dp))
        TheoryBar("Chemistry", test.chemistryScore, ChemistryTeal)
        Spacer(Modifier.height(6.dp))
        TheoryBar("Mathematics", test.mathsScore, MathsIndigo)
    }
}

@Composable
private fun TheoryBar(label: String, score: Double, color: androidx.compose.ui.graphics.Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(label, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(0.32f))
        LinearProgressIndicator(
            progress = { (score / 30.0).toFloat().coerceIn(0f, 1f) },
            modifier = Modifier
                .weight(0.48f)
                .height(8.dp)
                .clip(RoundedCornerShape(50)),
            color = color,
            trackColor = MaterialTheme.colorScheme.surfaceVariant
        )
        Text(
            text = "${formatNumber(score)}/30",
            style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
            modifier = Modifier.weight(0.20f)
        )
    }
}

@Composable
private fun TheoryTestFormSheet(
    initial: TheoryTest?,
    onDismiss: () -> Unit,
    onSave: (TheoryTest) -> Unit
) {
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var dateIso by remember { mutableStateOf(initial?.dateIso ?: todayIsoDate()) }
    var phy by remember { mutableStateOf(initial?.physicsScore?.let { formatNumber(it) } ?: "") }
    var chem by remember { mutableStateOf(initial?.chemistryScore?.let { formatNumber(it) } ?: "") }
    var math by remember { mutableStateOf(initial?.mathsScore?.let { formatNumber(it) } ?: "") }
    var mins by remember { mutableStateOf(initial?.timeTakenMinutes?.toString() ?: "90") }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(if (initial == null) "Log Theory Test" else "Edit Theory Test", style = MaterialTheme.typography.headlineSmall)
        OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Test Title") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(value = dateIso, onValueChange = { dateIso = it }, label = { Text("Date") }, modifier = Modifier.weight(1f), singleLine = true)
            OutlinedTextField(value = mins, onValueChange = { mins = it }, label = { Text("Time (mins)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f), singleLine = true)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = phy, onValueChange = { phy = it }, label = { Text("Physics (/30)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f), singleLine = true)
            OutlinedTextField(value = chem, onValueChange = { chem = it }, label = { Text("Chem (/30)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f), singleLine = true)
            OutlinedTextField(value = math, onValueChange = { math = it }, label = { Text("Maths (/30)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f), singleLine = true)
        }
        OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes (optional)") }, modifier = Modifier.fillMaxWidth())

        if (errorMsg != null) {
            Text(errorMsg!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = onDismiss) { Text("Cancel") }
            Button(onClick = {
                if (title.isBlank()) { errorMsg = "Enter a test title."; return@Button }
                val p = phy.toDoubleOrNull() ?: 0.0
                val c = chem.toDoubleOrNull() ?: 0.0
                val m = math.toDoubleOrNull() ?: 0.0
                if (p !in 0.0..30.0 || c !in 0.0..30.0 || m !in 0.0..30.0) {
                    errorMsg = "Each subject theory score must be between 0 and 30."
                    return@Button
                }
                onSave(
                    TheoryTest(
                        id = initial?.id ?: "",
                        title = title.trim(),
                        dateIso = dateIso.trim().ifBlank { todayIsoDate() },
                        physicsScore = p,
                        chemistryScore = c,
                        mathsScore = m,
                        timeTakenMinutes = mins.toIntOrNull() ?: 90,
                        notes = notes.takeIf { it.isNotBlank() }
                    )
                )
            }) { Text("Save Theory Test") }
        }
        Spacer(Modifier.height(16.dp))
    }
}
