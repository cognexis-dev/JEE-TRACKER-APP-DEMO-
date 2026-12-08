package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

enum class Subject(val label: String) {
    PHYSICS("Physics"),
    CHEMISTRY("Chemistry"),
    MATHEMATICS("Mathematics");

    companion object {
        fun fromLabel(raw: String): Subject =
            entries.firstOrNull { it.label.equals(raw, ignoreCase = true) || it.name.equals(raw, ignoreCase = true) }
                ?: PHYSICS
    }
}

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK;

    companion object {
        fun fromString(raw: String): ThemeMode =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: SYSTEM
    }
}

enum class ChapterStrength(val label: String) {
    STRONG("Strong"),
    AVERAGE("Average"),
    WEAK("Weak"),
    UNRATED("No Data")
}

fun calculateAccuracy(correct: Int, wrong: Int): Double {
    val attempted = correct + wrong
    return if (attempted > 0) (correct.toDouble() / attempted.toDouble()) * 100.0 else 0.0
}

fun classifyStrength(correct: Int, wrong: Int): ChapterStrength {
    val attempted = correct + wrong
    if (attempted == 0) return ChapterStrength.UNRATED
    val acc = calculateAccuracy(correct, wrong)
    return when {
        acc >= 75.0 -> ChapterStrength.STRONG
        acc >= 50.0 -> ChapterStrength.AVERAGE
        else -> ChapterStrength.WEAK
    }
}

fun formatNumber(value: Double): String {
    return if (value % 1.0 == 0.0) value.roundToInt().toString()
    else String.format(Locale.US, "%.1f", value)
}

fun formatAccuracy(value: Double): String = String.format(Locale.US, "%.1f%%", value)

fun formatDurationHms(totalSeconds: Int): String {
    val safe = totalSeconds.coerceAtLeast(0)
    val h = safe / 3600
    val m = (safe % 3600) / 60
    val s = safe % 60
    return String.format(Locale.US, "%02d:%02d:%02d", h, m, s)
}

fun formatHoursCompact(totalSeconds: Long): String {
    val hours = totalSeconds / 3600.0
    return String.format(Locale.US, "%.1fh", hours)
}

fun todayIsoDate(): String {
    val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    return sdf.format(Date())
}

fun daysAgoIsoDate(daysAgo: Int): String {
    val cal = Calendar.getInstance()
    cal.add(Calendar.DAY_OF_YEAR, -daysAgo)
    return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)
}

fun currentMonthPrefix(): String = todayIsoDate().take(7)

@Keep
@IgnoreExtraProperties
data class UserPreferences(
    @DocumentId val id: String = "preferences",
    val userId: String = "",
    val dailyStudyGoalHours: Double = 8.0,
    val weeklyMockGoal: Int = 2,
    val targetJeeScore: Int = 240,
    val examDateIso: String = "2027-01-22",
    val themeMode: String = ThemeMode.SYSTEM.name,
    val reminderEnabled: Boolean = false,
    val reminderHour: Int = 20,
    val reminderMinute: Int = 0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MockTest(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val dateIso: String = todayIsoDate(),
    val physicsMarks: Double = 0.0,
    val chemistryMarks: Double = 0.0,
    val mathsMarks: Double = 0.0,
    val maxMarks: Double = 300.0,
    val correctCount: Int = 0,
    val wrongCount: Int = 0,
    val unattemptedCount: Int = 0,
    val negativeMarks: Double = 0.0,
    val timeTakenMinutes: Int = 180,
    val correctMarkScheme: Double = 4.0,
    val wrongPenaltyScheme: Double = 1.0,
    val notes: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val totalMarks: Double get() = physicsMarks + chemistryMarks + mathsMarks
    val attemptedCount: Int get() = correctCount + wrongCount
    val accuracyPercent: Double get() = calculateAccuracy(correctCount, wrongCount)
    val scorePercent: Double get() = if (maxMarks > 0) (totalMarks / maxMarks) * 100.0 else 0.0
}

@Keep
@IgnoreExtraProperties
data class McqRound(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val dateIso: String = todayIsoDate(),
    val physicsScore: Double = 0.0,
    val chemistryScore: Double = 0.0,
    val mathsScore: Double = 0.0,
    val physicsCorrect: Int = 0,
    val physicsWrong: Int = 0,
    val physicsUnattempted: Int = 0,
    val chemistryCorrect: Int = 0,
    val chemistryWrong: Int = 0,
    val chemistryUnattempted: Int = 0,
    val mathsCorrect: Int = 0,
    val mathsWrong: Int = 0,
    val mathsUnattempted: Int = 0,
    val timeTakenMinutes: Int = 120,
    val notes: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val totalScore: Double get() = physicsScore + chemistryScore + mathsScore
    val maxTotalScore: Double get() = 360.0
    val totalCorrect: Int get() = physicsCorrect + chemistryCorrect + mathsCorrect
    val totalWrong: Int get() = physicsWrong + chemistryWrong + mathsWrong
    val totalUnattempted: Int get() = physicsUnattempted + chemistryUnattempted + mathsUnattempted
    val overallAccuracy: Double get() = calculateAccuracy(totalCorrect, totalWrong)
    val physicsAccuracy: Double get() = calculateAccuracy(physicsCorrect, physicsWrong)
    val chemistryAccuracy: Double get() = calculateAccuracy(chemistryCorrect, chemistryWrong)
    val mathsAccuracy: Double get() = calculateAccuracy(mathsCorrect, mathsWrong)
}

@Keep
@IgnoreExtraProperties
data class TheoryTest(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val dateIso: String = todayIsoDate(),
    val physicsScore: Double = 0.0,
    val chemistryScore: Double = 0.0,
    val mathsScore: Double = 0.0,
    val timeTakenMinutes: Int = 90,
    val notes: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val combinedScore: Double get() = physicsScore + chemistryScore + mathsScore
    val maxCombinedScore: Double get() = 90.0
    val combinedPercent: Double get() = (combinedScore / maxCombinedScore) * 100.0
}

@Keep
@IgnoreExtraProperties
data class ChapterRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val subject: String = Subject.PHYSICS.label,
    val chapterName: String = "",
    val attemptedCount: Int = 0,
    val correctCount: Int = 0,
    val wrongCount: Int = 0,
    val unattemptedCount: Int = 0,
    val marksObtained: Double = 0.0,
    val maxMarks: Double = 0.0,
    val avgTimePerQuestionSec: Int = 90,
    val testAppearances: Int = 1,
    val lastTestDateIso: String = todayIsoDate(),
    val recentAccuracyHistory: List<Double> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val accuracyPercent: Double get() = calculateAccuracy(correctCount, wrongCount)
    val strength: ChapterStrength get() = classifyStrength(correctCount, wrongCount)
}

@Keep
@IgnoreExtraProperties
data class StudySession(
    @DocumentId val id: String = "",
    val userId: String = "",
    val subject: String = Subject.PHYSICS.label,
    val chapterName: String = "",
    val durationSeconds: Int = 0,
    val dateIso: String = todayIsoDate(),
    val startedAtMillis: Long = System.currentTimeMillis(),
    val notes: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AnalysedPaper(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val sourceType: String = "PDF",
    val pageCount: Int = 1,
    val totalQuestions: Int = 0,
    val needsReviewCount: Int = 0,
    val dateIso: String = todayIsoDate(),
    val summaryNote: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ExtractedQuestion(
    @DocumentId val id: String = "",
    val userId: String = "",
    val paperId: String = "",
    val questionNumber: String = "",
    val subject: String = "Needs Review",
    val chapter: String = "Needs Review",
    val topic: String = "",
    val questionType: String = "MCQ Single",
    val marks: Double = 4.0,
    val needsReview: Boolean = false,
    val questionPreview: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StudyGoal(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val dateIso: String = todayIsoDate(),
    val subject: String = "General",
    val targetMinutes: Int = 60,
    val completed: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)
