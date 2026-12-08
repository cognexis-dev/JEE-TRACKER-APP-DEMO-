package com.example.ui.screens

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.model.ChapterRecord
import com.example.model.McqRound
import com.example.model.MockTest
import com.example.model.StudySession
import com.example.model.Subject
import com.example.model.TheoryTest
import com.example.model.daysAgoIsoDate
import com.example.model.formatAccuracy
import com.example.ui.components.AnimatedCircularRing
import com.example.ui.components.BarTrendChartCard
import com.example.ui.components.ChartBarPoint
import com.example.ui.components.ChartSlice
import com.example.ui.components.DonutChartCard
import com.example.ui.components.LineChartPoint
import com.example.ui.components.LineImprovementChartCard
import com.example.ui.components.PastelSurfaceCard
import com.example.ui.components.StudyCalendarHeatmapCard
import com.example.ui.components.SubjectRadarChartCard
import com.example.ui.components.subjectColor
import com.example.ui.theme.ChemistryTeal
import com.example.ui.theme.IndigoPrimary
import com.example.ui.theme.MathsIndigo
import com.example.ui.theme.PhysicsBlue
import com.example.ui.theme.SuccessEmerald
import com.example.viewmodel.AnalyticsRange
import com.example.viewmodel.DashboardMetrics
import com.example.viewmodel.UiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AnalyticsScreen(
    range: AnalyticsRange,
    onRangeChange: (AnalyticsRange) -> Unit,
    metrics: DashboardMetrics,
    mockTestsState: UiState<List<MockTest>>,
    mcqRoundsState: UiState<List<McqRound>>,
    theoryTestsState: UiState<List<TheoryTest>>,
    chapterRecordsState: UiState<List<ChapterRecord>>,
    studySessionsState: UiState<List<StudySession>>
) {
    val cutoffIso = remember(range) {
        range.days?.let { daysAgoIsoDate(it - 1) } ?: "0000-00-00"
    }

    val mocks = ((mockTestsState as? UiState.Success)?.data.orEmpty())
        .filter { it.dateIso >= cutoffIso }
        .sortedBy { it.dateIso }
    val mcqs = ((mcqRoundsState as? UiState.Success)?.data.orEmpty())
        .filter { it.dateIso >= cutoffIso }
        .sortedBy { it.dateIso }
    val theories = ((theoryTestsState as? UiState.Success)?.data.orEmpty())
        .filter { it.dateIso >= cutoffIso }
        .sortedBy { it.dateIso }
    val chapters = (chapterRecordsState as? UiState.Success)?.data.orEmpty()
    val sessions = ((studySessionsState as? UiState.Success)?.data.orEmpty())
        .filter { it.dateIso >= cutoffIso }

    val subjectSlices = remember(sessions) {
        Subject.entries.map { subj ->
            val hours = sessions.filter { it.subject.equals(subj.label, ignoreCase = true) }
                .sumOf { it.durationSeconds } / 3600f
            ChartSlice(subj.label, hours, subjectColor(subj.label))
        }
    }

    val dailyBars = remember(sessions, range) {
        val daysCount = (range.days ?: 14).coerceAtMost(14)
        (daysCount - 1 downTo 0).map { ago ->
            val iso = daysAgoIsoDate(ago)
            val hrs = sessions.filter { it.dateIso == iso }.sumOf { it.durationSeconds } / 3600f
            ChartBarPoint(iso.takeLast(5), hrs, "hrs")
        }
    }

    val testTrendPoints = remember(mocks, mcqs, theories) {
        val combined = buildList {
            mocks.forEach {
                add(Triple(it.dateIso, it.scorePercent.toFloat(), it.accuracyPercent.toFloat() to it.name))
            }
            mcqs.forEach {
                add(Triple(it.dateIso, ((it.totalScore / it.maxTotalScore) * 100.0).toFloat(), it.overallAccuracy.toFloat() to it.title))
            }
            theories.forEach {
                add(Triple(it.dateIso, it.combinedPercent.toFloat(), null to it.title))
            }
        }.sortedBy { it.first }
        combined.map { (date, scorePct, accPair) ->
            LineChartPoint(
                label = date.takeLast(5),
                value = scorePct.coerceIn(0f, 100f),
                secondaryValue = accPair.first?.coerceIn(0f, 100f),
                detail = accPair.second
            )
        }
    }

    val radarAxes = remember(metrics) {
        metrics.subjectSummaries.map { s ->
            val composite = ((s.accuracyPercent + s.avgScorePercent) / 200.0).toFloat().coerceIn(0f, 1f)
            s.subject.label to composite
        }
    }

    val heatmapDays = remember(studySessionsState) {
        val allSessions = (studySessionsState as? UiState.Success)?.data.orEmpty()
        (83 downTo 0).map { ago ->
            val iso = daysAgoIsoDate(ago)
            val hrs = allSessions.filter { it.dateIso == iso }.sumOf { it.durationSeconds } / 3600f
            iso to hrs
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AnalyticsRange.entries.forEach { r ->
                FilterChip(
                    selected = range == r,
                    onClick = { onRangeChange(r) },
                    label = { Text(r.label) }
                )
            }
        }

        // Circular Accuracy & Progress Gauges
        PastelSurfaceCard(modifier = Modifier.fillMaxWidth()) {
            Text("Subject Accuracy & Prep Rings", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                val phyAcc = metrics.subjectSummaries.firstOrNull { it.subject == Subject.PHYSICS }?.accuracyPercent ?: 0.0
                val chemAcc = metrics.subjectSummaries.firstOrNull { it.subject == Subject.CHEMISTRY }?.accuracyPercent ?: 0.0
                val mathAcc = metrics.subjectSummaries.firstOrNull { it.subject == Subject.MATHEMATICS }?.accuracyPercent ?: 0.0

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    AnimatedCircularRing(
                        progress = (phyAcc / 100.0).toFloat(),
                        centerLabel = formatAccuracy(phyAcc),
                        subtitle = "Physics",
                        color = PhysicsBlue,
                        size = 96.dp,
                        strokeWidth = 9.dp
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    AnimatedCircularRing(
                        progress = (chemAcc / 100.0).toFloat(),
                        centerLabel = formatAccuracy(chemAcc),
                        subtitle = "Chemistry",
                        color = ChemistryTeal,
                        size = 96.dp,
                        strokeWidth = 9.dp
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    AnimatedCircularRing(
                        progress = (mathAcc / 100.0).toFloat(),
                        centerLabel = formatAccuracy(mathAcc),
                        subtitle = "Maths",
                        color = MathsIndigo,
                        size = 96.dp,
                        strokeWidth = 9.dp
                    )
                }
            }
        }

        DonutChartCard(
            title = "Study Hours Distribution (${range.label})",
            slices = subjectSlices,
            centerValue = "${String.format("%.1f", subjectSlices.sumOf { it.value.toDouble() })}h",
            centerSubtitle = "Total"
        )

        BarTrendChartCard(
            title = "Daily Study Hours (${range.label})",
            points = dailyBars,
            barColor = IndigoPrimary,
            valueFormatter = { "${String.format("%.1f", it)}h" }
        )

        LineImprovementChartCard(
            title = "Test Improvement Trend",
            points = testTrendPoints,
            primaryLabel = "Score %",
            secondaryLabel = "Accuracy %",
            primaryColor = IndigoPrimary,
            secondaryColor = SuccessEmerald
        )

        SubjectRadarChartCard(
            title = "Subject Balance Radar",
            axes = radarAxes
        )

        if (chapters.isNotEmpty()) {
            BarTrendChartCard(
                title = "Top Chapter Accuracy (%)",
                points = chapters.sortedByDescending { it.accuracyPercent }.take(8).map {
                    ChartBarPoint(it.chapterName.take(8), it.accuracyPercent.toFloat(), "Acc")
                },
                barColor = ChemistryTeal,
                valueFormatter = { "${it.toInt()}%" }
            )
        }

        StudyCalendarHeatmapCard(
            title = "12-Week Study Consistency Heatmap",
            dailyHoursByDate = heatmapDays
        )

        Spacer(Modifier.height(20.dp))
    }
}
