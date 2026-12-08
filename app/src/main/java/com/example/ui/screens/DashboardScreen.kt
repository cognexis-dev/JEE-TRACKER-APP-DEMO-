package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Assignment
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.TrendingDown
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.UserPreferences
import com.example.model.formatAccuracy
import com.example.model.formatHoursCompact
import com.example.model.formatNumber
import com.example.ui.components.AnimatedCircularRing
import com.example.ui.components.AnimatedNumericCounter
import com.example.ui.components.AuthorCreditBadge
import com.example.ui.components.GradientHeroCard
import com.example.ui.components.PastelSurfaceCard
import com.example.ui.components.SkeletonLoadingCards
import com.example.ui.components.SubjectBadge
import com.example.ui.components.subjectColor
import com.example.ui.theme.ChemistryTeal
import com.example.ui.theme.ErrorCoral
import com.example.ui.theme.ErrorCoralSoft
import com.example.ui.theme.IndigoPrimary
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LavenderAccent
import com.example.ui.theme.PhysicsBlue
import com.example.ui.theme.SuccessEmerald
import com.example.ui.theme.SuccessEmeraldSoft
import com.example.viewmodel.DashboardMetrics
import com.example.viewmodel.UiState

enum class AppDestination(val route: String, val label: String) {
    DASHBOARD("dashboard", "Dashboard"),
    MOCK_TESTS("mock_tests", "Mock Tests"),
    MCQ_ROUNDS("mcq_rounds", "MCQ Rounds"),
    THEORY_TESTS("theory_tests", "Theory Tests"),
    PAPER_ANALYSER("paper_analyser", "Paper Analyser"),
    CHAPTER_PERFORMANCE("chapters", "Chapter Performance"),
    STUDY_TIMER("timer", "Study Timer"),
    ANALYTICS("analytics", "Analytics"),
    CALENDAR("calendar", "Calendar"),
    SETTINGS("settings", "Settings")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DashboardScreen(
    userName: String,
    metrics: DashboardMetrics,
    preferencesState: UiState<UserPreferences>,
    onNavigate: (AppDestination) -> Unit
) {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }

    val prefs = (preferencesState as? UiState.Success)?.data ?: UserPreferences()
    val dailyGoalProgress = (metrics.todayStudySeconds / (prefs.dailyStudyGoalHours.coerceAtLeast(0.5) * 3600.0))
        .toFloat().coerceIn(0f, 1f)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn() + slideInVertically { it / 8 }
        ) {
            GradientHeroCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Welcome back, ${userName.ifBlank { "Aspirant" }}",
                            style = MaterialTheme.typography.headlineSmall,
                            color = Color.White
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Target: ${prefs.targetJeeScore}/300  •  Exam: ${prefs.examDateIso}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.85f)
                        )
                        Spacer(Modifier.height(12.dp))
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = Color.White.copy(alpha = 0.18f)
                        ) {
                            Text(
                                text = "Today: ${formatHoursCompact(metrics.todayStudySeconds)} / ${formatNumber(prefs.dailyStudyGoalHours)}h goal",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    AnimatedCircularRing(
                        progress = metrics.prepProgressFraction,
                        centerLabel = "${(metrics.prepProgressFraction * 100).toInt()}%",
                        subtitle = "Prep Ready",
                        color = Color.White,
                        trackColor = Color.White.copy(alpha = 0.25f),
                        size = 108.dp,
                        strokeWidth = 10.dp
                    )
                }
            }
        }

        if (preferencesState is UiState.Loading) {
            SkeletonLoadingCards(count = 2)
        }

        // KPI Bento Grid
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            KpiStatCard(
                title = "Total Study",
                value = metrics.totalStudySeconds / 3600f,
                formatter = { String.format("%.1fh", it) },
                subtitle = "Week: ${formatHoursCompact(metrics.weekStudySeconds)}",
                icon = Icons.Rounded.Schedule,
                accent = PhysicsBlue,
                modifier = Modifier.weight(1f),
                onClick = { onNavigate(AppDestination.STUDY_TIMER) }
            )
            KpiStatCard(
                title = "Overall Accuracy",
                value = metrics.overallAccuracy.toFloat(),
                formatter = { String.format("%.1f%%", it) },
                subtitle = "Correct / Attempted",
                icon = Icons.Rounded.CheckCircle,
                accent = SuccessEmerald,
                modifier = Modifier.weight(1f),
                onClick = { onNavigate(AppDestination.ANALYTICS) }
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            KpiStatCard(
                title = "Mock Tests",
                value = metrics.mockTestCount.toFloat(),
                formatter = { it.toInt().toString() },
                subtitle = "Avg: ${formatNumber(metrics.avgMockScore)} (${formatAccuracy(metrics.avgMockPercent)})",
                icon = Icons.Rounded.Assignment,
                accent = IndigoPrimary,
                modifier = Modifier.weight(1f),
                onClick = { onNavigate(AppDestination.MOCK_TESTS) }
            )
            KpiStatCard(
                title = "MCQ & Theory",
                value = (metrics.mcqRoundCount + metrics.theoryTestCount).toFloat(),
                formatter = { it.toInt().toString() },
                subtitle = "${metrics.mcqRoundCount} MCQ • ${metrics.theoryTestCount} Theory",
                icon = Icons.Rounded.Quiz,
                accent = LavenderAccent,
                modifier = Modifier.weight(1f),
                onClick = { onNavigate(AppDestination.MCQ_ROUNDS) }
            )
        }

        // Today's Summary Card
        PastelSurfaceCard(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Today's Summary", style = MaterialTheme.typography.titleMedium)
                Text(
                    text = "${(dailyGoalProgress * 100).toInt()}% of daily goal",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Spacer(Modifier.height(10.dp))
            LinearProgressIndicator(
                progress = { dailyGoalProgress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(RoundedCornerShape(50)),
                color = IndigoPrimary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant
            )
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Logged: ${metrics.todayGoalMinutesCompleted} mins",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "Goals done: ${metrics.todayGoalsDone}/${metrics.todayGoalsTotal}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Strongest & Weakest Insights
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            PastelSurfaceCard(
                modifier = Modifier.weight(1f),
                onClick = { onNavigate(AppDestination.CHAPTER_PERFORMANCE) }
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Rounded.TrendingUp, contentDescription = null, tint = SuccessEmerald, modifier = Modifier.size(18.dp))
                    Text("Strongest", style = MaterialTheme.typography.labelLarge, color = SuccessEmerald)
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = metrics.strongestSubject?.label ?: "No Subject Data",
                    style = MaterialTheme.typography.titleSmall
                )
                Text(
                    text = metrics.strongestChapter?.let {
                        "${it.chapterName} (${formatAccuracy(it.accuracyPercent)})"
                    } ?: "Log chapters to unlock",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            PastelSurfaceCard(
                modifier = Modifier.weight(1f),
                onClick = { onNavigate(AppDestination.CHAPTER_PERFORMANCE) }
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Rounded.TrendingDown, contentDescription = null, tint = ErrorCoral, modifier = Modifier.size(18.dp))
                    Text("Needs Focus", style = MaterialTheme.typography.labelLarge, color = ErrorCoral)
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = metrics.weakestSubject?.label ?: "Balanced / Pending",
                    style = MaterialTheme.typography.titleSmall
                )
                Text(
                    text = metrics.weakestChapter?.let {
                        "${it.chapterName} (${formatAccuracy(it.accuracyPercent)})"
                    } ?: "Add more chapters",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Subject Accuracy & Score Breakdown
        PastelSurfaceCard(modifier = Modifier.fillMaxWidth()) {
            Text("Subject Breakdown", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(12.dp))
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                metrics.subjectSummaries.forEach { summary ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        SubjectBadge(summary.subject.label)
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 12.dp)
                        ) {
                            LinearProgressIndicator(
                                progress = { (summary.accuracyPercent / 100.0).toFloat().coerceIn(0f, 1f) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(50)),
                                color = subjectColor(summary.subject.label),
                                trackColor = MaterialTheme.colorScheme.surfaceVariant
                            )
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = "Study: ${formatHoursCompact(summary.studySeconds)} • Avg Score: ${formatAccuracy(summary.avgScorePercent)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = formatAccuracy(summary.accuracyPercent),
                            style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFontFamily)
                        )
                    }
                }
            }
        }

        // Quick Actions
        PastelSurfaceCard(modifier = Modifier.fillMaxWidth()) {
            Text("Quick Actions", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(10.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AssistChip(
                    onClick = { onNavigate(AppDestination.STUDY_TIMER) },
                    label = { Text("Start Timer") },
                    leadingIcon = { Icon(Icons.Rounded.Bolt, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    modifier = Modifier.testTag("quick_start_timer")
                )
                AssistChip(
                    onClick = { onNavigate(AppDestination.MOCK_TESTS) },
                    label = { Text("Log Mock Test") },
                    leadingIcon = { Icon(Icons.Rounded.Assignment, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    modifier = Modifier.testTag("quick_log_mock")
                )
                AssistChip(
                    onClick = { onNavigate(AppDestination.PAPER_ANALYSER) },
                    label = { Text("Analyse Paper") },
                    leadingIcon = { Icon(Icons.Rounded.Description, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    modifier = Modifier.testTag("quick_analyse_paper")
                )
                AssistChip(
                    onClick = { onNavigate(AppDestination.THEORY_TESTS) },
                    label = { Text("Log Theory") },
                    leadingIcon = { Icon(Icons.Rounded.EditNote, contentDescription = null, modifier = Modifier.size(18.dp)) }
                )
            }
        }

        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            AuthorCreditBadge()
        }
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun KpiStatCard(
    title: String,
    value: Float,
    formatter: (Float) -> String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    PastelSurfaceCard(modifier = modifier, onClick = onClick) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
            }
        }
        Spacer(Modifier.height(8.dp))
        AnimatedNumericCounter(targetValue = value, formatter = formatter)
        Spacer(Modifier.height(4.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
