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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Assignment
import androidx.compose.material.icons.rounded.CompareArrows
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.model.MockTest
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
fun MockTestsScreen(
    state: UiState<List<MockTest>>,
    onSave: (MockTest) -> Unit,
    onDelete: (String) -> Unit
) {
    var search by remember { mutableStateOf("") }
    var editingTest by remember { mutableStateOf<MockTest?>(null) }
    var showForm by remember { mutableStateOf(false) }
    var showCompare by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<MockTest?>(null) }

    val tests = (state as? UiState.Success)?.data.orEmpty()
        .sortedByDescending { it.dateIso }
    val filtered = remember(tests, search) {
        if (search.isBlank()) tests
        else tests.filter { it.name.contains(search, ignoreCase = true) || it.dateIso.contains(search, ignoreCase = true) }
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = { editingTest = null; showForm = true },
                modifier = Modifier.testTag("add_mock_test_fab")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Add Mock Test")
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("${tests.size} Mock Tests", style = MaterialTheme.typography.titleMedium)
                if (tests.size >= 2) {
                    OutlinedButton(
                        onClick = { showCompare = true },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.testTag("compare_mocks_button")
                    ) {
                        Icon(Icons.Rounded.CompareArrows, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.size(6.dp))
                        Text("Compare")
                    }
                }
            }

            SearchBarField(
                query = search,
                onQueryChange = { search = it },
                placeholder = "Search mock tests by name or date..."
            )

            when (state) {
                is UiState.Loading -> SkeletonLoadingCards(count = 4)
                is UiState.Error -> PastelSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                    Text(state.message, color = MaterialTheme.colorScheme.error)
                }
                is UiState.Success -> {
                    if (filtered.isEmpty()) {
                        EmptyStateCard(
                            icon = Icons.Rounded.Assignment,
                            title = "No Mock Tests Recorded",
                            subtitle = "Add your JEE Main or Advanced mock scores with custom marking schemes.",
                            actionLabel = "Add Mock Test",
                            onAction = { editingTest = null; showForm = true }
                        )
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(filtered, key = { it.id }) { test ->
                                MockTestCard(
                                    test = test,
                                    onEdit = { editingTest = test; showForm = true },
                                    onDelete = { deleteTarget = test }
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
            MockTestFormSheet(
                initial = editingTest,
                onDismiss = { showForm = false },
                onSave = {
                    onSave(it)
                    showForm = false
                }
            )
        }
    }

    if (showCompare && tests.size >= 2) {
        MockCompareDialog(tests = tests, onDismiss = { showCompare = false })
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Delete Mock Test?") },
            text = { Text("Remove '${target.name}' permanently from your records?") },
            confirmButton = {
                TextButton(onClick = { onDelete(target.id); deleteTarget = null }) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun MockTestCard(
    test: MockTest,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    PastelSurfaceCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(test.name, style = MaterialTheme.typography.titleMedium)
                Text(
                    text = "${test.dateIso}  •  ${test.timeTakenMinutes} mins  •  Scheme +${formatNumber(test.correctMarkScheme)}/-${formatNumber(test.wrongPenaltyScheme)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row {
                IconButton(onClick = onEdit) { Icon(Icons.Rounded.Edit, contentDescription = "Edit test") }
                IconButton(onClick = onDelete) { Icon(Icons.Rounded.Delete, contentDescription = "Delete test") }
            }
        }

        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${formatNumber(test.totalMarks)} / ${formatNumber(test.maxMarks)}",
                style = MaterialTheme.typography.headlineSmall.copy(fontFamily = JetBrainsMonoFontFamily)
            )
            Text(
                text = "Accuracy ${formatAccuracy(test.accuracyPercent)}",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            SubjectBadge("Physics: ${formatNumber(test.physicsMarks)}")
            SubjectBadge("Chemistry: ${formatNumber(test.chemistryMarks)}")
            SubjectBadge("Maths: ${formatNumber(test.mathsMarks)}")
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = "Correct: ${test.correctCount}  •  Wrong: ${test.wrongCount}  •  Unattempted: ${test.unattemptedCount}  •  Negative: -${formatNumber(test.negativeMarks)}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun MockTestFormSheet(
    initial: MockTest?,
    onDismiss: () -> Unit,
    onSave: (MockTest) -> Unit
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var dateIso by remember { mutableStateOf(initial?.dateIso ?: todayIsoDate()) }
    var phy by remember { mutableStateOf(initial?.physicsMarks?.let { formatNumber(it) } ?: "") }
    var chem by remember { mutableStateOf(initial?.chemistryMarks?.let { formatNumber(it) } ?: "") }
    var math by remember { mutableStateOf(initial?.mathsMarks?.let { formatNumber(it) } ?: "") }
    var maxMarks by remember { mutableStateOf(initial?.maxMarks?.let { formatNumber(it) } ?: "300") }
    var correct by remember { mutableStateOf(initial?.correctCount?.toString() ?: "") }
    var wrong by remember { mutableStateOf(initial?.wrongCount?.toString() ?: "") }
    var unattempted by remember { mutableStateOf(initial?.unattemptedCount?.toString() ?: "") }
    var negMarks by remember { mutableStateOf(initial?.negativeMarks?.let { formatNumber(it) } ?: "") }
    var timeMins by remember { mutableStateOf(initial?.timeTakenMinutes?.toString() ?: "180") }
    var schemeCorrect by remember { mutableStateOf(initial?.correctMarkScheme?.let { formatNumber(it) } ?: "4") }
    var schemeWrong by remember { mutableStateOf(initial?.wrongPenaltyScheme?.let { formatNumber(it) } ?: "1") }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = if (initial == null) "Log Mock Test" else "Edit Mock Test",
            style = MaterialTheme.typography.headlineSmall
        )
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("Test Name (e.g. AITS Paper 4)") },
            modifier = Modifier.fillMaxWidth().testTag("mock_name_input"),
            singleLine = true
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                value = dateIso,
                onValueChange = { dateIso = it },
                label = { Text("Date (YYYY-MM-DD)") },
                modifier = Modifier.weight(1f),
                singleLine = true
            )
            OutlinedTextField(
                value = maxMarks,
                onValueChange = { maxMarks = it },
                label = { Text("Max Marks") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.weight(1f),
                singleLine = true
            )
        }
        Text("Marking Scheme Presets", style = MaterialTheme.typography.labelLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = schemeCorrect == "4" && schemeWrong == "1",
                onClick = { schemeCorrect = "4"; schemeWrong = "1" },
                label = { Text("+4 / -1") }
            )
            FilterChip(
                selected = schemeCorrect == "4" && schemeWrong == "0",
                onClick = { schemeCorrect = "4"; schemeWrong = "0" },
                label = { Text("+4 / 0") }
            )
            FilterChip(
                selected = schemeCorrect == "3" && schemeWrong == "1",
                onClick = { schemeCorrect = "3"; schemeWrong = "1" },
                label = { Text("+3 / -1") }
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                value = schemeCorrect,
                onValueChange = { schemeCorrect = it },
                label = { Text("+ Marks/Q") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.weight(1f),
                singleLine = true
            )
            OutlinedTextField(
                value = schemeWrong,
                onValueChange = { schemeWrong = it },
                label = { Text("- Penalty/Q") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.weight(1f),
                singleLine = true
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = phy,
                onValueChange = { phy = it },
                label = { Text("Physics") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.weight(1f),
                singleLine = true
            )
            OutlinedTextField(
                value = chem,
                onValueChange = { chem = it },
                label = { Text("Chemistry") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.weight(1f),
                singleLine = true
            )
            OutlinedTextField(
                value = math,
                onValueChange = { math = it },
                label = { Text("Maths") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.weight(1f),
                singleLine = true
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = correct,
                onValueChange = {
                    correct = it
                    val w = wrong.toIntOrNull() ?: 0
                    val pen = schemeWrong.toDoubleOrNull() ?: 1.0
                    negMarks = formatNumber(w * pen)
                },
                label = { Text("Correct Qs") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f),
                singleLine = true
            )
            OutlinedTextField(
                value = wrong,
                onValueChange = {
                    wrong = it
                    val w = it.toIntOrNull() ?: 0
                    val pen = schemeWrong.toDoubleOrNull() ?: 1.0
                    negMarks = formatNumber(w * pen)
                },
                label = { Text("Wrong Qs") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f),
                singleLine = true
            )
            OutlinedTextField(
                value = unattempted,
                onValueChange = { unattempted = it },
                label = { Text("Skipped") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f),
                singleLine = true
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                value = negMarks,
                onValueChange = { negMarks = it },
                label = { Text("Negative Marks") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.weight(1f),
                singleLine = true
            )
            OutlinedTextField(
                value = timeMins,
                onValueChange = { timeMins = it },
                label = { Text("Time (mins)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f),
                singleLine = true
            )
        }
        OutlinedTextField(
            value = notes,
            onValueChange = { notes = it },
            label = { Text("Notes / Mistakes (optional)") },
            modifier = Modifier.fillMaxWidth()
        )
        if (errorMsg != null) {
            Text(errorMsg!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
        ) {
            TextButton(onClick = onDismiss) { Text("Cancel") }
            Button(
                onClick = {
                    if (name.isBlank()) {
                        errorMsg = "Please enter a test name."
                        return@Button
                    }
                    val maxM = maxMarks.toDoubleOrNull() ?: 300.0
                    if (maxM <= 0.0) {
                        errorMsg = "Max marks must be greater than 0."
                        return@Button
                    }
                    val wrongCnt = wrong.toIntOrNull() ?: 0
                    val penScheme = schemeWrong.toDoubleOrNull() ?: 1.0
                    val calculatedNeg = negMarks.toDoubleOrNull() ?: (wrongCnt * penScheme)
                    onSave(
                        MockTest(
                            id = initial?.id ?: "",
                            name = name.trim(),
                            dateIso = dateIso.trim().ifBlank { todayIsoDate() },
                            physicsMarks = phy.toDoubleOrNull() ?: 0.0,
                            chemistryMarks = chem.toDoubleOrNull() ?: 0.0,
                            mathsMarks = math.toDoubleOrNull() ?: 0.0,
                            maxMarks = maxM,
                            correctCount = correct.toIntOrNull() ?: 0,
                            wrongCount = wrongCnt,
                            unattemptedCount = unattempted.toIntOrNull() ?: 0,
                            negativeMarks = calculatedNeg.coerceAtLeast(0.0),
                            timeTakenMinutes = timeMins.toIntOrNull() ?: 180,
                            correctMarkScheme = (schemeCorrect.toDoubleOrNull() ?: 4.0).coerceAtLeast(0.5),
                            wrongPenaltyScheme = penScheme.coerceAtLeast(0.0),
                            notes = notes.takeIf { it.isNotBlank() }
                        )
                    )
                },
                modifier = Modifier.testTag("save_mock_test_button")
            ) {
                Text("Save Test")
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun MockCompareDialog(tests: List<MockTest>, onDismiss: () -> Unit) {
    var idxA by remember { mutableStateOf(0) }
    var idxB by remember { mutableStateOf(1.coerceAtMost(tests.lastIndex)) }
    val testA = tests[idxA]
    val testB = tests[idxB]

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Compare Mock Tests") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { idxA = (idxA + 1) % tests.size },
                        modifier = Modifier.weight(1f)
                    ) { Text(testA.name.take(14)) }
                    OutlinedButton(
                        onClick = { idxB = (idxB + 1) % tests.size },
                        modifier = Modifier.weight(1f)
                    ) { Text(testB.name.take(14)) }
                }
                HorizontalDivider()
                CompareRow("Total Score", "${formatNumber(testA.totalMarks)}/${formatNumber(testA.maxMarks)}", "${formatNumber(testB.totalMarks)}/${formatNumber(testB.maxMarks)}")
                CompareRow("Accuracy", formatAccuracy(testA.accuracyPercent), formatAccuracy(testB.accuracyPercent))
                CompareRow("Physics", formatNumber(testA.physicsMarks), formatNumber(testB.physicsMarks))
                CompareRow("Chemistry", formatNumber(testA.chemistryMarks), formatNumber(testB.chemistryMarks))
                CompareRow("Maths", formatNumber(testA.mathsMarks), formatNumber(testB.mathsMarks))
                CompareRow("Negative", "-${formatNumber(testA.negativeMarks)}", "-${formatNumber(testB.negativeMarks)}")
                CompareRow("Time", "${testA.timeTakenMinutes}m", "${testB.timeTakenMinutes}m")
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
private fun CompareRow(label: String, a: String, b: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        Text(a, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold), modifier = Modifier.weight(1f))
        Text(b, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold), modifier = Modifier.weight(1f))
    }
}
