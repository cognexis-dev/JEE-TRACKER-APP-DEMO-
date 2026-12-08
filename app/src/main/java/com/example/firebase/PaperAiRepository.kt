package com.example.firebase

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.util.Log
import com.example.model.ExtractedQuestion
import com.example.model.JeeSyllabus
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "PaperAiRepo"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

data class PaperAnalysisResult(
    val questions: List<ExtractedQuestion>,
    val summaryNote: String,
    val pageCount: Int
)

class PaperAiRepository {

    private val questionSchema = Schema.obj(
        properties = mapOf(
            "questionNumber" to Schema.string(description = "Question label e.g. Q1, 1, 31"),
            "subject" to Schema.enumeration(
                values = listOf("Physics", "Chemistry", "Mathematics", "Needs Review"),
                description = "JEE subject or Needs Review if uncertain"
            ),
            "chapter" to Schema.string(description = "Official JEE chapter name or Needs Review if uncertain"),
            "topic" to Schema.string(description = "Specific topic or concept tested"),
            "questionType" to Schema.enumeration(
                values = listOf("MCQ Single", "MCQ Multiple", "Numerical", "Theory", "Assertion-Reason", "Needs Review"),
                description = "Question format"
            ),
            "marks" to Schema.double(description = "Marks value, e.g. 4.0"),
            "needsReview" to Schema.boolean(description = "True if any classification or text is uncertain"),
            "questionPreview" to Schema.string(description = "Short 1-2 line summary of the question text")
        )
    )

    private val paperSchema = Schema.obj(
        properties = mapOf(
            "summaryNote" to Schema.string(description = "Concise overview of paper structure and difficulty"),
            "questions" to Schema.array(
                items = questionSchema,
                description = "Every question detected across all supplied pages"
            )
        )
    )

    private val systemPrompt = content {
        text(
            """
            You are an expert JEE (Joint Entrance Examination) Physics, Chemistry, and Mathematics paper analyser.
            Extract EVERY question visible across the supplied paper pages.
            Use these official JEE chapter names whenever possible:
            Physics: ${JeeSyllabus.physicsChapters.joinToString(", ")}
            Chemistry: ${JeeSyllabus.chemistryChapters.joinToString(", ")}
            Mathematics: ${JeeSyllabus.mathematicsChapters.joinToString(", ")}
            CRITICAL RULES:
            1. Never invent, guess, or fabricate chapter classifications or questions.
            2. If you are uncertain about the subject, chapter, or text legibility of any question, set subject or chapter to "Needs Review" and set needsReview = true.
            3. Keep questionPreview concise (under 180 characters).
            """.trimIndent()
        )
    }

    private fun buildConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = paperSchema
        maxOutputTokens = 8192
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = buildConfig(ThinkingLevel.LOW),
            systemInstruction = systemPrompt
        )
    }

    private val fallbackModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildConfig(ThinkingLevel.MINIMAL),
            systemInstruction = systemPrompt
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; failing back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    suspend fun loadPdfPages(context: Context, pdfUri: Uri, maxPages: Int = 8): List<Bitmap> =
        withContext(Dispatchers.IO) {
            val pages = mutableListOf<Bitmap>()
            val pfd = context.contentResolver.openFileDescriptor(pdfUri, "r")
                ?: throw IllegalStateException("Unable to open PDF file.")
            pfd.use { descriptor ->
                PdfRenderer(descriptor).use { renderer ->
                    val count = renderer.pageCount.coerceAtMost(maxPages)
                    for (i in 0 until count) {
                        renderer.openPage(i).use { page ->
                            val targetWidth = 1100
                            val scale = targetWidth.toFloat() / page.width.coerceAtLeast(1)
                            val targetHeight = (page.height * scale).toInt().coerceAtLeast(1)
                            val bmp = Bitmap.createBitmap(targetWidth, targetHeight, Bitmap.Config.ARGB_8888)
                            val canvas = Canvas(bmp)
                            canvas.drawColor(Color.WHITE)
                            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            pages.add(bmp)
                        }
                    }
                }
            }
            pages
        }

    suspend fun loadImageUris(context: Context, uris: List<Uri>, maxImages: Int = 8): List<Bitmap> =
        withContext(Dispatchers.IO) {
            uris.take(maxImages).mapNotNull { uri ->
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    val decoded = BitmapFactory.decodeStream(stream) ?: return@use null
                    scaleBitmapDown(decoded, 1200)
                }
            }
        }

    private fun scaleBitmapDown(bitmap: Bitmap, maxDim: Int): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        if (w <= maxDim && h <= maxDim) return bitmap
        val ratio = maxDim.toFloat() / maxOf(w, h)
        return Bitmap.createScaledBitmap(
            bitmap,
            (w * ratio).toInt().coerceAtLeast(1),
            (h * ratio).toInt().coerceAtLeast(1),
            true
        )
    }

    suspend fun analysePaperPages(
        pages: List<Bitmap>,
        paperTitle: String,
        onProgressText: (String) -> Unit
    ): PaperAnalysisResult {
        require(pages.isNotEmpty()) { "Please select at least one PDF page or image." }

        val prompt = content {
            text(
                "Analyse this JEE exam paper titled '$paperTitle' (${pages.size} page(s)). " +
                    "Extract every question with its number, subject, chapter, topic, questionType, marks, needsReview flag, and short preview."
            )
            pages.forEachIndexed { index, bitmap ->
                text("Page ${index + 1}:")
                image(bitmap)
            }
        }

        val jsonString = runWithFallback { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onProgressText("Analysing ${pages.size} page(s)... (${buffer.length} chars)")
                }
            }
            buffer.toString()
        }

        if (jsonString.isBlank()) {
            throw IllegalStateException("AI model returned an empty response.")
        }

        val root = JSONObject(jsonString)
        val summaryNote = root.optString("summaryNote", "Extracted ${pages.size} page(s).")
        val qArray = root.optJSONArray("questions")
        val extracted = mutableListOf<ExtractedQuestion>()
        if (qArray != null) {
            for (i in 0 until qArray.length()) {
                val obj = qArray.optJSONObject(i) ?: continue
                val subjRaw = obj.optString("subject", "Needs Review")
                val chapterRaw = obj.optString("chapter", "Needs Review")
                val needsReview = obj.optBoolean("needsReview", false) ||
                    subjRaw.equals("Needs Review", ignoreCase = true) ||
                    chapterRaw.equals("Needs Review", ignoreCase = true)

                extracted.add(
                    ExtractedQuestion(
                        questionNumber = obj.optString("questionNumber", "Q${i + 1}").take(30),
                        subject = if (subjRaw in listOf("Physics", "Chemistry", "Mathematics", "Needs Review")) subjRaw else "Needs Review",
                        chapter = chapterRaw.ifBlank { "Needs Review" }.take(120),
                        topic = obj.optString("topic", "").take(160),
                        questionType = obj.optString("questionType", "MCQ Single").take(60),
                        marks = obj.optDouble("marks", 4.0).coerceIn(0.0, 100.0),
                        needsReview = needsReview,
                        questionPreview = obj.optString("questionPreview", "").take(500)
                    )
                )
            }
        }
        return PaperAnalysisResult(
            questions = extracted,
            summaryNote = summaryNote.take(2000),
            pageCount = pages.size
        )
    }
}
