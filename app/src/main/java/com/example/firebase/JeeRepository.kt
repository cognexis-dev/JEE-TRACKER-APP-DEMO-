package com.example.firebase

import android.content.Context
import com.example.R
import com.example.model.AnalysedPaper
import com.example.model.ChapterRecord
import com.example.model.ExtractedQuestion
import com.example.model.McqRound
import com.example.model.MockTest
import com.example.model.StudyGoal
import com.example.model.StudySession
import com.example.model.TheoryTest
import com.example.model.UserPreferences
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class JeeRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    private fun userRoot(uid: String) = db.collection("users").document(uid)

    private fun <T> observeCollection(
        uid: String,
        collectionName: String,
        clazz: Class<T>
    ): Flow<List<T>> = flow {
        val currentUid = requireUserId()
        check(currentUid == uid) { "Signed-in user mismatch." }
        val path = "users/$uid/$collectionName"
        emitAll(
            userRoot(uid).collection(collectionName)
                .snapshots()
                .map { snap ->
                    snap.toObjects(clazz, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observePreferences(uid: String): Flow<UserPreferences> = flow {
        val currentUid = requireUserId()
        check(currentUid == uid)
        val path = "users/$uid/settings/preferences"
        emitAll(
            userRoot(uid).collection("settings").document("preferences")
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(
                            UserPreferences::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        ) ?: UserPreferences(userId = uid)
                    } else {
                        UserPreferences(userId = uid)
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeMockTests(uid: String): Flow<List<MockTest>> =
        observeCollection(uid, "mock_tests", MockTest::class.java)

    fun observeMcqRounds(uid: String): Flow<List<McqRound>> =
        observeCollection(uid, "mcq_rounds", McqRound::class.java)

    fun observeTheoryTests(uid: String): Flow<List<TheoryTest>> =
        observeCollection(uid, "theory_tests", TheoryTest::class.java)

    fun observeChapterRecords(uid: String): Flow<List<ChapterRecord>> =
        observeCollection(uid, "chapter_records", ChapterRecord::class.java)

    fun observeStudySessions(uid: String): Flow<List<StudySession>> =
        observeCollection(uid, "study_sessions", StudySession::class.java)

    fun observeAnalysedPapers(uid: String): Flow<List<AnalysedPaper>> =
        observeCollection(uid, "analysed_papers", AnalysedPaper::class.java)

    fun observeStudyGoals(uid: String): Flow<List<StudyGoal>> =
        observeCollection(uid, "study_goals", StudyGoal::class.java)

    fun observePaperQuestions(uid: String, paperId: String): Flow<List<ExtractedQuestion>> = flow {
        val currentUid = requireUserId()
        check(currentUid == uid)
        require(paperId.isNotBlank())
        val path = "users/$uid/analysed_papers/$paperId/questions"
        emitAll(
            userRoot(uid).collection("analysed_papers").document(paperId)
                .collection("questions")
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        ExtractedQuestion::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun getAllPaperQuestionsOnce(uid: String, paperId: String): List<ExtractedQuestion> {
        val currentUid = requireUserId()
        check(currentUid == uid)
        val snap = userRoot(uid).collection("analysed_papers").document(paperId)
            .collection("questions")
            .get()
            .await()
        return snap.toObjects(
            ExtractedQuestion::class.java,
            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
        )
    }

    suspend fun savePreferences(prefs: UserPreferences): Result<Unit> {
        var path = "users/unauthenticated/settings/preferences"
        return try {
            val uid = requireUserId()
            val docRef = userRoot(uid).collection("settings").document("preferences")
            path = docRef.path
            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "dailyStudyGoalHours" to prefs.dailyStudyGoalHours.coerceIn(0.5, 24.0),
                        "weeklyMockGoal" to prefs.weeklyMockGoal.coerceIn(0, 50),
                        "targetJeeScore" to prefs.targetJeeScore.coerceIn(0, 300),
                        "examDateIso" to prefs.examDateIso.take(20),
                        "themeMode" to prefs.themeMode,
                        "reminderEnabled" to prefs.reminderEnabled,
                        "reminderHour" to prefs.reminderHour.coerceIn(0, 23),
                        "reminderMinute" to prefs.reminderMinute.coerceIn(0, 59),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "dailyStudyGoalHours" to prefs.dailyStudyGoalHours.coerceIn(0.5, 24.0),
                        "weeklyMockGoal" to prefs.weeklyMockGoal.coerceIn(0, 50),
                        "targetJeeScore" to prefs.targetJeeScore.coerceIn(0, 300),
                        "examDateIso" to prefs.examDateIso.take(20),
                        "themeMode" to prefs.themeMode,
                        "reminderEnabled" to prefs.reminderEnabled,
                        "reminderHour" to prefs.reminderHour.coerceIn(0, 23),
                        "reminderMinute" to prefs.reminderMinute.coerceIn(0, 59),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun saveMockTest(test: MockTest): Result<Unit> {
        var path = "users/unauthenticated/mock_tests"
        return try {
            val uid = requireUserId()
            require(test.name.trim().isNotEmpty()) { "Test name is required." }
            require(test.maxMarks > 0.0) { "Max marks must be greater than 0." }
            val col = userRoot(uid).collection("mock_tests")
            val isUpdate = test.id.isNotBlank()
            val docRef = if (isUpdate) col.document(test.id) else col.document()
            path = docRef.path

            val cleanNotes = test.notes?.trim()?.take(1000)?.takeIf { it.isNotEmpty() }
            if (isUpdate) {
                val payload = mutableMapOf<String, Any>(
                    "name" to test.name.trim().take(120),
                    "dateIso" to test.dateIso.take(20),
                    "physicsMarks" to test.physicsMarks,
                    "chemistryMarks" to test.chemistryMarks,
                    "mathsMarks" to test.mathsMarks,
                    "maxMarks" to test.maxMarks.coerceIn(1.0, 1000.0),
                    "correctCount" to test.correctCount.coerceIn(0, 500),
                    "wrongCount" to test.wrongCount.coerceIn(0, 500),
                    "unattemptedCount" to test.unattemptedCount.coerceIn(0, 500),
                    "negativeMarks" to test.negativeMarks.coerceIn(0.0, 1000.0),
                    "timeTakenMinutes" to test.timeTakenMinutes.coerceIn(0, 600),
                    "correctMarkScheme" to test.correctMarkScheme.coerceIn(0.5, 20.0),
                    "wrongPenaltyScheme" to test.wrongPenaltyScheme.coerceIn(0.0, 20.0),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (cleanNotes != null) payload["notes"] = cleanNotes
                docRef.update(payload).await()
            } else {
                val payload = mapOf(
                    "userId" to uid,
                    "name" to test.name.trim().take(120),
                    "dateIso" to test.dateIso.take(20),
                    "physicsMarks" to test.physicsMarks,
                    "chemistryMarks" to test.chemistryMarks,
                    "mathsMarks" to test.mathsMarks,
                    "maxMarks" to test.maxMarks.coerceIn(1.0, 1000.0),
                    "correctCount" to test.correctCount.coerceIn(0, 500),
                    "wrongCount" to test.wrongCount.coerceIn(0, 500),
                    "unattemptedCount" to test.unattemptedCount.coerceIn(0, 500),
                    "negativeMarks" to test.negativeMarks.coerceIn(0.0, 1000.0),
                    "timeTakenMinutes" to test.timeTakenMinutes.coerceIn(0, 600),
                    "correctMarkScheme" to test.correctMarkScheme.coerceIn(0.5, 20.0),
                    "wrongPenaltyScheme" to test.wrongPenaltyScheme.coerceIn(0.0, 20.0),
                    "notes" to cleanNotes,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun saveMcqRound(round: McqRound): Result<Unit> {
        var path = "users/unauthenticated/mcq_rounds"
        return try {
            val uid = requireUserId()
            require(round.title.trim().isNotEmpty()) { "Title is required." }
            val col = userRoot(uid).collection("mcq_rounds")
            val isUpdate = round.id.isNotBlank()
            val docRef = if (isUpdate) col.document(round.id) else col.document()
            path = docRef.path
            val cleanNotes = round.notes?.trim()?.take(1000)?.takeIf { it.isNotEmpty() }

            val base = mutableMapOf<String, Any>(
                "title" to round.title.trim().take(120),
                "dateIso" to round.dateIso.take(20),
                "physicsScore" to round.physicsScore.coerceIn(-120.0, 120.0),
                "chemistryScore" to round.chemistryScore.coerceIn(-120.0, 120.0),
                "mathsScore" to round.mathsScore.coerceIn(-120.0, 120.0),
                "physicsCorrect" to round.physicsCorrect.coerceIn(0, 120),
                "physicsWrong" to round.physicsWrong.coerceIn(0, 120),
                "physicsUnattempted" to round.physicsUnattempted.coerceIn(0, 120),
                "chemistryCorrect" to round.chemistryCorrect.coerceIn(0, 120),
                "chemistryWrong" to round.chemistryWrong.coerceIn(0, 120),
                "chemistryUnattempted" to round.chemistryUnattempted.coerceIn(0, 120),
                "mathsCorrect" to round.mathsCorrect.coerceIn(0, 120),
                "mathsWrong" to round.mathsWrong.coerceIn(0, 120),
                "mathsUnattempted" to round.mathsUnattempted.coerceIn(0, 120),
                "timeTakenMinutes" to round.timeTakenMinutes.coerceIn(0, 600),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (cleanNotes != null) base["notes"] = cleanNotes

            if (isUpdate) {
                docRef.update(base).await()
            } else {
                base["userId"] = uid
                base["createdAt"] = FieldValue.serverTimestamp()
                docRef.set(base).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun saveTheoryTest(test: TheoryTest): Result<Unit> {
        var path = "users/unauthenticated/theory_tests"
        return try {
            val uid = requireUserId()
            require(test.title.trim().isNotEmpty()) { "Title is required." }
            val col = userRoot(uid).collection("theory_tests")
            val isUpdate = test.id.isNotBlank()
            val docRef = if (isUpdate) col.document(test.id) else col.document()
            path = docRef.path
            val cleanNotes = test.notes?.trim()?.take(1000)?.takeIf { it.isNotEmpty() }

            val base = mutableMapOf<String, Any>(
                "title" to test.title.trim().take(120),
                "dateIso" to test.dateIso.take(20),
                "physicsScore" to test.physicsScore.coerceIn(0.0, 30.0),
                "chemistryScore" to test.chemistryScore.coerceIn(0.0, 30.0),
                "mathsScore" to test.mathsScore.coerceIn(0.0, 30.0),
                "timeTakenMinutes" to test.timeTakenMinutes.coerceIn(0, 600),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (cleanNotes != null) base["notes"] = cleanNotes

            if (isUpdate) {
                docRef.update(base).await()
            } else {
                base["userId"] = uid
                base["createdAt"] = FieldValue.serverTimestamp()
                docRef.set(base).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun saveChapterRecord(record: ChapterRecord): Result<Unit> {
        var path = "users/unauthenticated/chapter_records"
        return try {
            val uid = requireUserId()
            require(record.chapterName.trim().isNotEmpty()) { "Chapter name is required." }
            val col = userRoot(uid).collection("chapter_records")
            val isUpdate = record.id.isNotBlank()
            val docRef = if (isUpdate) col.document(record.id) else col.document()
            path = docRef.path

            val base = mutableMapOf<String, Any>(
                "subject" to record.subject,
                "chapterName" to record.chapterName.trim().take(120),
                "attemptedCount" to record.attemptedCount.coerceAtLeast(0),
                "correctCount" to record.correctCount.coerceAtLeast(0),
                "wrongCount" to record.wrongCount.coerceAtLeast(0),
                "unattemptedCount" to record.unattemptedCount.coerceAtLeast(0),
                "marksObtained" to record.marksObtained,
                "maxMarks" to record.maxMarks.coerceAtLeast(0.0),
                "avgTimePerQuestionSec" to record.avgTimePerQuestionSec.coerceIn(0, 3600),
                "testAppearances" to record.testAppearances.coerceIn(0, 10000),
                "lastTestDateIso" to record.lastTestDateIso.take(20),
                "recentAccuracyHistory" to record.recentAccuracyHistory.takeLast(30),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            if (isUpdate) {
                docRef.update(base).await()
            } else {
                base["userId"] = uid
                base["createdAt"] = FieldValue.serverTimestamp()
                docRef.set(base).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun saveStudySession(session: StudySession): Result<Unit> {
        var path = "users/unauthenticated/study_sessions"
        return try {
            val uid = requireUserId()
            require(session.durationSeconds > 0) { "Session duration must be positive." }
            val col = userRoot(uid).collection("study_sessions")
            val isUpdate = session.id.isNotBlank()
            val docRef = if (isUpdate) col.document(session.id) else col.document()
            path = docRef.path
            val cleanNotes = session.notes?.trim()?.take(1000)?.takeIf { it.isNotEmpty() }

            val base = mutableMapOf<String, Any>(
                "subject" to session.subject,
                "chapterName" to session.chapterName.trim().ifEmpty { "General Revision" }.take(120),
                "durationSeconds" to session.durationSeconds.coerceIn(1, 86400),
                "dateIso" to session.dateIso.take(20),
                "startedAtMillis" to session.startedAtMillis.coerceAtLeast(0L),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (cleanNotes != null) base["notes"] = cleanNotes

            if (isUpdate) {
                docRef.update(base).await()
            } else {
                base["userId"] = uid
                base["createdAt"] = FieldValue.serverTimestamp()
                docRef.set(base).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun saveAnalysedPaperWithQuestions(
        paper: AnalysedPaper,
        questions: List<ExtractedQuestion>
    ): Result<String> {
        var path = "users/unauthenticated/analysed_papers"
        return try {
            val uid = requireUserId()
            require(paper.title.trim().isNotEmpty()) { "Paper title is required." }
            val paperCol = userRoot(uid).collection("analysed_papers")
            val paperRef = if (paper.id.isNotBlank()) paperCol.document(paper.id) else paperCol.document()
            val paperId = paperRef.id
            path = paperRef.path

            val needsReviewCount = questions.count { it.needsReview }
            val cleanSummary = paper.summaryNote?.trim()?.take(2000)?.takeIf { it.isNotEmpty() }

            val batch = db.batch()
            val paperPayload = mutableMapOf<String, Any>(
                "userId" to uid,
                "title" to paper.title.trim().take(160),
                "sourceType" to paper.sourceType,
                "pageCount" to paper.pageCount.coerceIn(1, 100),
                "totalQuestions" to questions.size.coerceIn(0, 300),
                "needsReviewCount" to needsReviewCount.coerceIn(0, 300),
                "dateIso" to paper.dateIso.take(20),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (cleanSummary != null) paperPayload["summaryNote"] = cleanSummary
            batch.set(paperRef, paperPayload)

            questions.take(300).forEach { q ->
                val qRef = paperRef.collection("questions").document()
                val validSubject = when (q.subject) {
                    "Physics", "Chemistry", "Mathematics", "Needs Review" -> q.subject
                    else -> "Needs Review"
                }
                batch.set(
                    qRef,
                    mapOf(
                        "userId" to uid,
                        "paperId" to paperId,
                        "questionNumber" to q.questionNumber.ifBlank { "Q?" }.take(30),
                        "subject" to validSubject,
                        "chapter" to q.chapter.ifBlank { "Needs Review" }.take(120),
                        "topic" to q.topic.take(160),
                        "questionType" to q.questionType.ifBlank { "MCQ Single" }.take(60),
                        "marks" to q.marks.coerceIn(0.0, 100.0),
                        "needsReview" to q.needsReview,
                        "questionPreview" to q.questionPreview.take(500),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(paperId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateExtractedQuestion(
        paperId: String,
        question: ExtractedQuestion,
        updatedNeedsReviewCount: Int
    ): Result<Unit> {
        var path = "users/unauthenticated/analysed_papers/$paperId/questions/${question.id}"
        return try {
            val uid = requireUserId()
            val paperRef = userRoot(uid).collection("analysed_papers").document(paperId)
            val qRef = paperRef.collection("questions").document(question.id)
            path = qRef.path
            val validSubject = when (question.subject) {
                "Physics", "Chemistry", "Mathematics", "Needs Review" -> question.subject
                else -> "Needs Review"
            }

            val batch = db.batch()
            batch.update(
                qRef,
                mapOf(
                    "questionNumber" to question.questionNumber.ifBlank { "Q?" }.take(30),
                    "subject" to validSubject,
                    "chapter" to question.chapter.ifBlank { "Needs Review" }.take(120),
                    "topic" to question.topic.take(160),
                    "questionType" to question.questionType.ifBlank { "MCQ Single" }.take(60),
                    "marks" to question.marks.coerceIn(0.0, 100.0),
                    "needsReview" to question.needsReview,
                    "questionPreview" to question.questionPreview.take(500),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                paperRef,
                mapOf(
                    "needsReviewCount" to updatedNeedsReviewCount.coerceIn(0, 300),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun saveStudyGoal(goal: StudyGoal): Result<Unit> {
        var path = "users/unauthenticated/study_goals"
        return try {
            val uid = requireUserId()
            require(goal.title.trim().isNotEmpty()) { "Goal title is required." }
            val col = userRoot(uid).collection("study_goals")
            val isUpdate = goal.id.isNotBlank()
            val docRef = if (isUpdate) col.document(goal.id) else col.document()
            path = docRef.path
            val validSubject = when (goal.subject) {
                "Physics", "Chemistry", "Mathematics", "General" -> goal.subject
                else -> "General"
            }

            val base = mutableMapOf<String, Any>(
                "title" to goal.title.trim().take(140),
                "dateIso" to goal.dateIso.take(20),
                "subject" to validSubject,
                "targetMinutes" to goal.targetMinutes.coerceIn(0, 1440),
                "completed" to goal.completed,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (isUpdate) {
                docRef.update(base).await()
            } else {
                base["userId"] = uid
                base["createdAt"] = FieldValue.serverTimestamp()
                docRef.set(base).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteDocument(collectionName: String, docId: String): Result<Unit> {
        var path = "users/unauthenticated/$collectionName/$docId"
        return try {
            val uid = requireUserId()
            require(docId.isNotBlank())
            if (collectionName == "analysed_papers") {
                val paperRef = userRoot(uid).collection("analysed_papers").document(docId)
                path = paperRef.path
                val qSnap = paperRef.collection("questions").get().await()
                val batch = db.batch()
                qSnap.documents.forEach { batch.delete(it.reference) }
                batch.delete(paperRef)
                batch.commit().await()
            } else {
                val docRef = userRoot(uid).collection(collectionName).document(docId)
                path = docRef.path
                docRef.delete().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
