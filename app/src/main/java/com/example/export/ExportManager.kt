package com.example.export

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.net.Uri
import com.example.model.ChapterRecord
import com.example.model.McqRound
import com.example.model.MockTest
import com.example.model.StudyGoal
import com.example.model.StudySession
import com.example.model.TheoryTest
import com.example.model.UserPreferences
import com.example.model.calculateAccuracy
import com.example.model.formatAccuracy
import com.example.model.formatNumber
import com.example.model.todayIsoDate
import org.json.JSONArray
import org.json.JSONObject
import java.io.OutputStream

data class BackupPayload(
    val mockTests: List<MockTest>,
    val mcqRounds: List<McqRound>,
    val theoryTests: List<TheoryTest>,
    val chapterRecords: List<ChapterRecord>,
    val studySessions: List<StudySession>,
    val studyGoals: List<StudyGoal>,
    val preferences: UserPreferences?
)

object ExportManager {

    fun writePdfReportToUri(
        context: Context,
        uri: Uri,
        mockTests: List<MockTest>,
        mcqRounds: List<McqRound>,
        theoryTests: List<TheoryTest>,
        chapterRecords: List<ChapterRecord>,
        studySessions: List<StudySession>
    ) {
        context.contentResolver.openOutputStream(uri)?.use { out ->
            generatePdfReport(out, mockTests, mcqRounds, theoryTests, chapterRecords, studySessions)
        } ?: throw IllegalStateException("Could not open destination for PDF report.")
    }

    private fun generatePdfReport(
        outputStream: OutputStream,
        mockTests: List<MockTest>,
        mcqRounds: List<McqRound>,
        theoryTests: List<TheoryTest>,
        chapterRecords: List<ChapterRecord>,
        studySessions: List<StudySession>
    ) {
        val doc = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
        val page = doc.startPage(pageInfo)
        val canvas = page.canvas

        val titlePaint = Paint().apply {
            color = Color.parseColor("#3730A3")
            textSize = 20f
            isFakeBoldText = true
        }
        val subtitlePaint = Paint().apply {
            color = Color.parseColor("#5A627D")
            textSize = 11f
        }
        val sectionPaint = Paint().apply {
            color = Color.parseColor("#4F46E5")
            textSize = 14f
            isFakeBoldText = true
        }
        val bodyPaint = Paint().apply {
            color = Color.parseColor("#13172B")
            textSize = 11f
        }

        var y = 48f
        canvas.drawText("JEE Preparation Progress Report", 40f, y, titlePaint)
        y += 18f
        canvas.drawText("Generated on ${todayIsoDate()}  •  JEE Tracker By Dhruvit Chauhan", 40f, y, subtitlePaint)
        y += 28f

        val totalStudyHours = studySessions.sumOf { it.durationSeconds } / 3600.0
        val totalCorrect = mockTests.sumOf { it.correctCount } +
            mcqRounds.sumOf { it.totalCorrect } +
            chapterRecords.sumOf { it.correctCount }
        val totalWrong = mockTests.sumOf { it.wrongCount } +
            mcqRounds.sumOf { it.totalWrong } +
            chapterRecords.sumOf { it.wrongCount }
        val overallAcc = calculateAccuracy(totalCorrect, totalWrong)

        canvas.drawText("Executive Summary", 40f, y, sectionPaint)
        y += 18f
        canvas.drawText("• Total Study Hours: ${formatNumber(totalStudyHours)} hrs (${studySessions.size} sessions)", 48f, y, bodyPaint); y += 16f
        canvas.drawText("• Mock Tests Completed: ${mockTests.size}", 48f, y, bodyPaint); y += 16f
        canvas.drawText("• MCQ Rounds Completed: ${mcqRounds.size}", 48f, y, bodyPaint); y += 16f
        canvas.drawText("• Theory Tests Completed: ${theoryTests.size}", 48f, y, bodyPaint); y += 16f
        canvas.drawText("• Overall Accuracy (Correct / Attempted): ${formatAccuracy(overallAcc)}", 48f, y, bodyPaint); y += 26f

        canvas.drawText("Recent Mock Tests", 40f, y, sectionPaint)
        y += 18f
        if (mockTests.isEmpty()) {
            canvas.drawText("No mock tests recorded yet.", 48f, y, subtitlePaint); y += 18f
        } else {
            mockTests.sortedByDescending { it.dateIso }.take(8).forEach { test ->
                val line = "${test.dateIso} | ${test.name.take(28)} | ${formatNumber(test.totalMarks)}/${formatNumber(test.maxMarks)} | Acc: ${formatAccuracy(test.accuracyPercent)}"
                canvas.drawText(line, 48f, y, bodyPaint)
                y += 15f
            }
            y += 12f
        }

        canvas.drawText("Chapter Accuracy Highlights", 40f, y, sectionPaint)
        y += 18f
        if (chapterRecords.isEmpty()) {
            canvas.drawText("No chapter records saved yet.", 48f, y, subtitlePaint); y += 18f
        } else {
            chapterRecords.sortedByDescending { it.accuracyPercent }.take(12).forEach { ch ->
                if (y < 800f) {
                    val line = "${ch.subject.take(4)} | ${ch.chapterName.take(30)} | Acc: ${formatAccuracy(ch.accuracyPercent)} (${ch.strength.label})"
                    canvas.drawText(line, 48f, y, bodyPaint)
                    y += 15f
                }
            }
        }

        doc.finishPage(page)
        doc.writeTo(outputStream)
        doc.close()
    }

    fun writeCsvToUri(
        context: Context,
        uri: Uri,
        mockTests: List<MockTest>,
        mcqRounds: List<McqRound>,
        theoryTests: List<TheoryTest>,
        chapterRecords: List<ChapterRecord>,
        studySessions: List<StudySession>
    ) {
        context.contentResolver.openOutputStream(uri)?.use { out ->
            val sb = StringBuilder()
            sb.appendLine("Category,Date,Title_or_Chapter,Subject,Score_or_Duration,Max_or_Accuracy,Correct,Wrong,Unattempted")
            mockTests.forEach {
                sb.appendLine("MockTest,${it.dateIso},\"${it.name.replace("\"", "'")}\",All,${it.totalMarks},${it.maxMarks},${it.correctCount},${it.wrongCount},${it.unattemptedCount}")
            }
            mcqRounds.forEach {
                sb.appendLine("McqRound,${it.dateIso},\"${it.title.replace("\"", "'")}\",PCM,${it.totalScore},360,${it.totalCorrect},${it.totalWrong},${it.totalUnattempted}")
            }
            theoryTests.forEach {
                sb.appendLine("TheoryTest,${it.dateIso},\"${it.title.replace("\"", "'")}\",PCM,${it.combinedScore},90,0,0,0")
            }
            chapterRecords.forEach {
                sb.appendLine("Chapter,${it.lastTestDateIso},\"${it.chapterName.replace("\"", "'")}\",${it.subject},${it.marksObtained},${formatAccuracy(it.accuracyPercent)},${it.correctCount},${it.wrongCount},${it.unattemptedCount}")
            }
            studySessions.forEach {
                sb.appendLine("StudySession,${it.dateIso},\"${it.chapterName.replace("\"", "'")}\",${it.subject},${it.durationSeconds}s,Session,0,0,0")
            }
            out.write(sb.toString().toByteArray(Charsets.UTF_8))
        } ?: throw IllegalStateException("Could not open destination for CSV export.")
    }

    fun writeJsonBackupToUri(
        context: Context,
        uri: Uri,
        payload: BackupPayload
    ) {
        val root = JSONObject().apply {
            put("version", 1)
            put("exportedAt", todayIsoDate())
            put("app", "JEE Tracker By Dhruvit Chauhan")

            payload.preferences?.let { p ->
                put("preferences", JSONObject().apply {
                    put("dailyStudyGoalHours", p.dailyStudyGoalHours)
                    put("weeklyMockGoal", p.weeklyMockGoal)
                    put("targetJeeScore", p.targetJeeScore)
                    put("examDateIso", p.examDateIso)
                    put("themeMode", p.themeMode)
                    put("reminderEnabled", p.reminderEnabled)
                    put("reminderHour", p.reminderHour)
                    put("reminderMinute", p.reminderMinute)
                })
            }

            put("mockTests", JSONArray().apply {
                payload.mockTests.forEach { t ->
                    put(JSONObject().apply {
                        put("name", t.name); put("dateIso", t.dateIso)
                        put("physicsMarks", t.physicsMarks); put("chemistryMarks", t.chemistryMarks)
                        put("mathsMarks", t.mathsMarks); put("maxMarks", t.maxMarks)
                        put("correctCount", t.correctCount); put("wrongCount", t.wrongCount)
                        put("unattemptedCount", t.unattemptedCount); put("negativeMarks", t.negativeMarks)
                        put("timeTakenMinutes", t.timeTakenMinutes)
                        put("correctMarkScheme", t.correctMarkScheme); put("wrongPenaltyScheme", t.wrongPenaltyScheme)
                        put("notes", t.notes ?: "")
                    })
                }
            })

            put("mcqRounds", JSONArray().apply {
                payload.mcqRounds.forEach { r ->
                    put(JSONObject().apply {
                        put("title", r.title); put("dateIso", r.dateIso)
                        put("physicsScore", r.physicsScore); put("chemistryScore", r.chemistryScore); put("mathsScore", r.mathsScore)
                        put("physicsCorrect", r.physicsCorrect); put("physicsWrong", r.physicsWrong); put("physicsUnattempted", r.physicsUnattempted)
                        put("chemistryCorrect", r.chemistryCorrect); put("chemistryWrong", r.chemistryWrong); put("chemistryUnattempted", r.chemistryUnattempted)
                        put("mathsCorrect", r.mathsCorrect); put("mathsWrong", r.mathsWrong); put("mathsUnattempted", r.mathsUnattempted)
                        put("timeTakenMinutes", r.timeTakenMinutes); put("notes", r.notes ?: "")
                    })
                }
            })

            put("theoryTests", JSONArray().apply {
                payload.theoryTests.forEach { t ->
                    put(JSONObject().apply {
                        put("title", t.title); put("dateIso", t.dateIso)
                        put("physicsScore", t.physicsScore); put("chemistryScore", t.chemistryScore); put("mathsScore", t.mathsScore)
                        put("timeTakenMinutes", t.timeTakenMinutes); put("notes", t.notes ?: "")
                    })
                }
            })

            put("chapterRecords", JSONArray().apply {
                payload.chapterRecords.forEach { c ->
                    put(JSONObject().apply {
                        put("subject", c.subject); put("chapterName", c.chapterName)
                        put("attemptedCount", c.attemptedCount); put("correctCount", c.correctCount)
                        put("wrongCount", c.wrongCount); put("unattemptedCount", c.unattemptedCount)
                        put("marksObtained", c.marksObtained); put("maxMarks", c.maxMarks)
                        put("avgTimePerQuestionSec", c.avgTimePerQuestionSec); put("testAppearances", c.testAppearances)
                        put("lastTestDateIso", c.lastTestDateIso)
                        put("recentAccuracyHistory", JSONArray(c.recentAccuracyHistory))
                    })
                }
            })

            put("studySessions", JSONArray().apply {
                payload.studySessions.forEach { s ->
                    put(JSONObject().apply {
                        put("subject", s.subject); put("chapterName", s.chapterName)
                        put("durationSeconds", s.durationSeconds); put("dateIso", s.dateIso)
                        put("startedAtMillis", s.startedAtMillis); put("notes", s.notes ?: "")
                    })
                }
            })

            put("studyGoals", JSONArray().apply {
                payload.studyGoals.forEach { g ->
                    put(JSONObject().apply {
                        put("title", g.title); put("dateIso", g.dateIso)
                        put("subject", g.subject); put("targetMinutes", g.targetMinutes)
                        put("completed", g.completed)
                    })
                }
            })
        }

        context.contentResolver.openOutputStream(uri)?.use { out ->
            out.write(root.toString(2).toByteArray(Charsets.UTF_8))
        } ?: throw IllegalStateException("Could not open destination for JSON backup.")
    }

    fun readJsonBackupFromUri(context: Context, uri: Uri): BackupPayload {
        val text = context.contentResolver.openInputStream(uri)?.use {
            it.bufferedReader(Charsets.UTF_8).readText()
        } ?: throw IllegalStateException("Unable to read backup file.")

        val root = JSONObject(text)
        val prefs = root.optJSONObject("preferences")?.let { p ->
            UserPreferences(
                dailyStudyGoalHours = p.optDouble("dailyStudyGoalHours", 8.0),
                weeklyMockGoal = p.optInt("weeklyMockGoal", 2),
                targetJeeScore = p.optInt("targetJeeScore", 240),
                examDateIso = p.optString("examDateIso", "2027-01-22"),
                themeMode = p.optString("themeMode", "SYSTEM"),
                reminderEnabled = p.optBoolean("reminderEnabled", false),
                reminderHour = p.optInt("reminderHour", 20),
                reminderMinute = p.optInt("reminderMinute", 0)
            )
        }

        val mocks = mutableListOf<MockTest>()
        root.optJSONArray("mockTests")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                mocks.add(
                    MockTest(
                        name = o.optString("name", "Restored Mock"),
                        dateIso = o.optString("dateIso", todayIsoDate()),
                        physicsMarks = o.optDouble("physicsMarks", 0.0),
                        chemistryMarks = o.optDouble("chemistryMarks", 0.0),
                        mathsMarks = o.optDouble("mathsMarks", 0.0),
                        maxMarks = o.optDouble("maxMarks", 300.0),
                        correctCount = o.optInt("correctCount", 0),
                        wrongCount = o.optInt("wrongCount", 0),
                        unattemptedCount = o.optInt("unattemptedCount", 0),
                        negativeMarks = o.optDouble("negativeMarks", 0.0),
                        timeTakenMinutes = o.optInt("timeTakenMinutes", 180),
                        correctMarkScheme = o.optDouble("correctMarkScheme", 4.0),
                        wrongPenaltyScheme = o.optDouble("wrongPenaltyScheme", 1.0),
                        notes = o.optString("notes", "").takeIf { it.isNotBlank() }
                    )
                )
            }
        }

        val mcqs = mutableListOf<McqRound>()
        root.optJSONArray("mcqRounds")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                mcqs.add(
                    McqRound(
                        title = o.optString("title", "Restored MCQ"),
                        dateIso = o.optString("dateIso", todayIsoDate()),
                        physicsScore = o.optDouble("physicsScore", 0.0),
                        chemistryScore = o.optDouble("chemistryScore", 0.0),
                        mathsScore = o.optDouble("mathsScore", 0.0),
                        physicsCorrect = o.optInt("physicsCorrect", 0),
                        physicsWrong = o.optInt("physicsWrong", 0),
                        physicsUnattempted = o.optInt("physicsUnattempted", 0),
                        chemistryCorrect = o.optInt("chemistryCorrect", 0),
                        chemistryWrong = o.optInt("chemistryWrong", 0),
                        chemistryUnattempted = o.optInt("chemistryUnattempted", 0),
                        mathsCorrect = o.optInt("mathsCorrect", 0),
                        mathsWrong = o.optInt("mathsWrong", 0),
                        mathsUnattempted = o.optInt("mathsUnattempted", 0),
                        timeTakenMinutes = o.optInt("timeTakenMinutes", 120),
                        notes = o.optString("notes", "").takeIf { it.isNotBlank() }
                    )
                )
            }
        }

        val theories = mutableListOf<TheoryTest>()
        root.optJSONArray("theoryTests")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                theories.add(
                    TheoryTest(
                        title = o.optString("title", "Restored Theory"),
                        dateIso = o.optString("dateIso", todayIsoDate()),
                        physicsScore = o.optDouble("physicsScore", 0.0),
                        chemistryScore = o.optDouble("chemistryScore", 0.0),
                        mathsScore = o.optDouble("mathsScore", 0.0),
                        timeTakenMinutes = o.optInt("timeTakenMinutes", 90),
                        notes = o.optString("notes", "").takeIf { it.isNotBlank() }
                    )
                )
            }
        }

        val chapters = mutableListOf<ChapterRecord>()
        root.optJSONArray("chapterRecords")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val histArr = o.optJSONArray("recentAccuracyHistory")
                val hist = buildList {
                    if (histArr != null) {
                        for (j in 0 until histArr.length()) add(histArr.optDouble(j, 0.0))
                    }
                }
                chapters.add(
                    ChapterRecord(
                        subject = o.optString("subject", "Physics"),
                        chapterName = o.optString("chapterName", "Kinematics"),
                        attemptedCount = o.optInt("attemptedCount", 0),
                        correctCount = o.optInt("correctCount", 0),
                        wrongCount = o.optInt("wrongCount", 0),
                        unattemptedCount = o.optInt("unattemptedCount", 0),
                        marksObtained = o.optDouble("marksObtained", 0.0),
                        maxMarks = o.optDouble("maxMarks", 0.0),
                        avgTimePerQuestionSec = o.optInt("avgTimePerQuestionSec", 90),
                        testAppearances = o.optInt("testAppearances", 1),
                        lastTestDateIso = o.optString("lastTestDateIso", todayIsoDate()),
                        recentAccuracyHistory = hist
                    )
                )
            }
        }

        val sessions = mutableListOf<StudySession>()
        root.optJSONArray("studySessions")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                sessions.add(
                    StudySession(
                        subject = o.optString("subject", "Physics"),
                        chapterName = o.optString("chapterName", "Kinematics"),
                        durationSeconds = o.optInt("durationSeconds", 60).coerceAtLeast(1),
                        dateIso = o.optString("dateIso", todayIsoDate()),
                        startedAtMillis = o.optLong("startedAtMillis", System.currentTimeMillis()),
                        notes = o.optString("notes", "").takeIf { it.isNotBlank() }
                    )
                )
            }
        }

        val goals = mutableListOf<StudyGoal>()
        root.optJSONArray("studyGoals")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                goals.add(
                    StudyGoal(
                        title = o.optString("title", "Study Goal"),
                        dateIso = o.optString("dateIso", todayIsoDate()),
                        subject = o.optString("subject", "General"),
                        targetMinutes = o.optInt("targetMinutes", 60),
                        completed = o.optBoolean("completed", false)
                    )
                )
            }
        }

        return BackupPayload(mocks, mcqs, theories, chapters, sessions, goals, prefs)
    }
}
