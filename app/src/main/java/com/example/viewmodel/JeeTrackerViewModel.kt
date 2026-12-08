package com.example.viewmodel

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.export.BackupPayload
import com.example.export.ExportManager
import com.example.firebase.JeeRepository
import com.example.firebase.PaperAiRepository
import com.example.model.AnalysedPaper
import com.example.model.ChapterRecord
import com.example.model.ChapterStrength
import com.example.model.ExtractedQuestion
import com.example.model.JeeSyllabus
import com.example.model.McqRound
import com.example.model.MockTest
import com.example.model.StudyGoal
import com.example.model.StudySession
import com.example.model.Subject
import com.example.model.TheoryTest
import com.example.model.ThemeMode
import com.example.model.UserPreferences
import com.example.model.calculateAccuracy
import com.example.model.currentMonthPrefix
import com.example.model.daysAgoIsoDate
import com.example.model.todayIsoDate
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class AnalyticsRange(val label: String, val days: Int?) {
    DAYS_7("7D", 7),
    DAYS_30("30D", 30),
    DAYS_90("90D", 90),
    ALL("All", null)
}

data class TimerState(
    val running: Boolean = false,
    val paused: Boolean = false,
    val elapsedSeconds: Int = 0,
    val startedAtMillis: Long = 0L,
    val subject: Subject = Subject.PHYSICS,
    val chapter: String = JeeSyllabus.physicsChapters.first(),
    val notes: String = ""
)

sealed interface PaperAnalyserUiState {
    data object Idle : PaperAnalyserUiState
    data class Loading(val statusMessage: String) : PaperAnalyserUiState
    data class ReviewDraft(
        val title: String,
        val sourceType: String,
        val pageCount: Int,
        val summaryNote: String,
        val questions: List<ExtractedQuestion>
    ) : PaperAnalyserUiState
    data class Error(val message: String) : PaperAnalyserUiState
}

data class SubjectSummary(
    val subject: Subject,
    val studySeconds: Long,
    val accuracyPercent: Double,
    val avgScorePercent: Double,
    val chapterCount: Int
)

data class DashboardMetrics(
    val totalStudySeconds: Long = 0L,
    val todayStudySeconds: Long = 0L,
    val weekStudySeconds: Long = 0L,
    val monthStudySeconds: Long = 0L,
    val mockTestCount: Int = 0,
    val avgMockScore: Double = 0.0,
    val avgMockPercent: Double = 0.0,
    val mcqRoundCount: Int = 0,
    val theoryTestCount: Int = 0,
    val overallAccuracy: Double = 0.0,
    val prepProgressFraction: Float = 0f,
    val strongestSubject: Subject? = null,
    val weakestSubject: Subject? = null,
    val strongestChapter: ChapterRecord? = null,
    val weakestChapter: ChapterRecord? = null,
    val subjectSummaries: List<SubjectSummary> = emptyList(),
    val todayGoalMinutesCompleted: Int = 0,
    val todayGoalsTotal: Int = 0,
    val todayGoalsDone: Int = 0
)

class JeeTrackerViewModel(
    private val repository: JeeRepository,
    private val aiRepository: PaperAiRepository,
    val currentUserId: String
) : ViewModel() {

    private companion object {
        const val TAG = "JeeTrackerVM"
        const val STOP_TIMEOUT_MS = 5000L
    }

    private fun <T> Flow<T>.toUiStateFlow(label: String): StateFlow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing $label", rootError)
                emit(UiState.Error(rootError.message ?: "Failed to load $label"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading
            )

    val preferencesState: StateFlow<UiState<UserPreferences>> =
        repository.observePreferences(currentUserId).toUiStateFlow("preferences")

    val mockTestsState: StateFlow<UiState<List<MockTest>>> =
        repository.observeMockTests(currentUserId).toUiStateFlow("mock tests")

    val mcqRoundsState: StateFlow<UiState<List<McqRound>>> =
        repository.observeMcqRounds(currentUserId).toUiStateFlow("MCQ rounds")

    val theoryTestsState: StateFlow<UiState<List<TheoryTest>>> =
        repository.observeTheoryTests(currentUserId).toUiStateFlow("theory tests")

    val chapterRecordsState: StateFlow<UiState<List<ChapterRecord>>> =
        repository.observeChapterRecords(currentUserId).toUiStateFlow("chapters")

    val studySessionsState: StateFlow<UiState<List<StudySession>>> =
        repository.observeStudySessions(currentUserId).toUiStateFlow("study sessions")

    val analysedPapersState: StateFlow<UiState<List<AnalysedPaper>>> =
        repository.observeAnalysedPapers(currentUserId).toUiStateFlow("analysed papers")

    val studyGoalsState: StateFlow<UiState<List<StudyGoal>>> =
        repository.observeStudyGoals(currentUserId).toUiStateFlow("study goals")

    private val _selectedPaperId = MutableStateFlow<String?>(null)
    val selectedPaperId: StateFlow<String?> = _selectedPaperId.asStateFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val selectedPaperQuestionsState: StateFlow<UiState<List<ExtractedQuestion>>> =
        _selectedPaperId.flatMapLatest { paperId ->
            if (paperId.isNullOrBlank()) {
                flowOf(UiState.Success(emptyList()))
            } else {
                repository.observePaperQuestions(currentUserId, paperId)
                    .map<List<ExtractedQuestion>, UiState<List<ExtractedQuestion>>> { UiState.Success(it) }
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        val rootError = firestoreError ?: error
                        Log.w(TAG, "Error observing paper questions", rootError)
                        emit(UiState.Error(rootError.message ?: "Failed to load paper questions"))
                    }
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = UiState.Success(emptyList())
        )

    private val _timerState = MutableStateFlow(TimerState())
    val timerState: StateFlow<TimerState> = _timerState.asStateFlow()
    private var timerJob: Job? = null

    private val _paperAnalyserState = MutableStateFlow<PaperAnalyserUiState>(PaperAnalyserUiState.Idle)
    val paperAnalyserState: StateFlow<PaperAnalyserUiState> = _paperAnalyserState.asStateFlow()

    private val _analyticsRange = MutableStateFlow(AnalyticsRange.DAYS_30)
    val analyticsRange: StateFlow<AnalyticsRange> = _analyticsRange.asStateFlow()

    private val _isOffline = MutableStateFlow(false)
    val isOffline: StateFlow<Boolean> = _isOffline.asStateFlow()

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events: SharedFlow<String> = _events.asSharedFlow()

    val themeMode: StateFlow<ThemeMode> = preferencesState.map { state ->
        if (state is UiState.Success) ThemeMode.fromString(state.data.themeMode) else ThemeMode.SYSTEM
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), ThemeMode.SYSTEM)

    val dashboardMetrics: StateFlow<DashboardMetrics> = combine(
        preferencesState,
        mockTestsState,
        mcqRoundsState,
        theoryTestsState,
        chapterRecordsState,
        studySessionsState,
        studyGoalsState
    ) { states ->
        val prefs = (states[0] as? UiState.Success<*>)?.data as? UserPreferences ?: UserPreferences(userId = currentUserId)
        @Suppress("UNCHECKED_CAST")
        val mocks = (states[1] as? UiState.Success)?.data as? List<MockTest> ?: emptyList()
        @Suppress("UNCHECKED_CAST")
        val mcqs = (states[2] as? UiState.Success)?.data as? List<McqRound> ?: emptyList()
        @Suppress("UNCHECKED_CAST")
        val theories = (states[3] as? UiState.Success)?.data as? List<TheoryTest> ?: emptyList()
        @Suppress("UNCHECKED_CAST")
        val chapters = (states[4] as? UiState.Success)?.data as? List<ChapterRecord> ?: emptyList()
        @Suppress("UNCHECKED_CAST")
        val sessions = (states[5] as? UiState.Success)?.data as? List<StudySession> ?: emptyList()
        @Suppress("UNCHECKED_CAST")
        val goals = (states[6] as? UiState.Success)?.data as? List<StudyGoal> ?: emptyList()

        computeDashboardMetrics(prefs, mocks, mcqs, theories, chapters, sessions, goals)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), DashboardMetrics())

    fun monitorConnectivity(context: Context) {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
        val active = cm.activeNetwork
        val caps = active?.let { cm.getNetworkCapabilities(it) }
        _isOffline.value = caps == null || !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        cm.registerDefaultNetworkCallback(object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                _isOffline.value = false
            }

            override fun onLost(network: Network) {
                _isOffline.value = true
            }
        })
    }

    private fun computeDashboardMetrics(
        prefs: UserPreferences,
        mocks: List<MockTest>,
        mcqs: List<McqRound>,
        theories: List<TheoryTest>,
        chapters: List<ChapterRecord>,
        sessions: List<StudySession>,
        goals: List<StudyGoal>
    ): DashboardMetrics {
        val today = todayIsoDate()
        val weekStart = daysAgoIsoDate(6)
        val monthPrefix = currentMonthPrefix()

        val totalStudy = sessions.sumOf { it.durationSeconds.toLong() }
        val todayStudy = sessions.filter { it.dateIso == today }.sumOf { it.durationSeconds.toLong() }
        val weekStudy = sessions.filter { it.dateIso >= weekStart }.sumOf { it.durationSeconds.toLong() }
        val monthStudy = sessions.filter { it.dateIso.startsWith(monthPrefix) }.sumOf { it.durationSeconds.toLong() }

        val avgMockScore = if (mocks.isNotEmpty()) mocks.map { it.totalMarks }.average() else 0.0
        val avgMockPercent = if (mocks.isNotEmpty()) mocks.map { it.scorePercent }.average() else 0.0

        val totalCorrect = mocks.sumOf { it.correctCount } +
            mcqs.sumOf { it.totalCorrect } +
            chapters.sumOf { it.correctCount }
        val totalWrong = mocks.sumOf { it.wrongCount } +
            mcqs.sumOf { it.totalWrong } +
            chapters.sumOf { it.wrongCount }
        val overallAcc = calculateAccuracy(totalCorrect, totalWrong)

        val subjectSummaries = Subject.entries.map { subj ->
            val subjSessions = sessions.filter { it.subject.equals(subj.label, ignoreCase = true) }
                .sumOf { it.durationSeconds.toLong() }
            val subjChapters = chapters.filter { it.subject.equals(subj.label, ignoreCase = true) }

            val subjCorrect = subjChapters.sumOf { it.correctCount } + when (subj) {
                Subject.PHYSICS -> mcqs.sumOf { it.physicsCorrect }
                Subject.CHEMISTRY -> mcqs.sumOf { it.chemistryCorrect }
                Subject.MATHEMATICS -> mcqs.sumOf { it.mathsCorrect }
            }
            val subjWrong = subjChapters.sumOf { it.wrongCount } + when (subj) {
                Subject.PHYSICS -> mcqs.sumOf { it.physicsWrong }
                Subject.CHEMISTRY -> mcqs.sumOf { it.chemistryWrong }
                Subject.MATHEMATICS -> mcqs.sumOf { it.mathsWrong }
            }
            val subjAcc = calculateAccuracy(subjCorrect, subjWrong)

            val scoreSamples = buildList {
                mocks.forEach { m ->
                    val perSubjMax = (m.maxMarks / 3.0).coerceAtLeast(1.0)
                    val marks = when (subj) {
                        Subject.PHYSICS -> m.physicsMarks
                        Subject.CHEMISTRY -> m.chemistryMarks
                        Subject.MATHEMATICS -> m.mathsMarks
                    }
                    add(((marks / perSubjMax) * 100.0).coerceIn(0.0, 100.0))
                }
                mcqs.forEach { r ->
                    val marks = when (subj) {
                        Subject.PHYSICS -> r.physicsScore
                        Subject.CHEMISTRY -> r.chemistryScore
                        Subject.MATHEMATICS -> r.mathsScore
                    }
                    add(((marks / 120.0) * 100.0).coerceIn(0.0, 100.0))
                }
                theories.forEach { t ->
                    val marks = when (subj) {
                        Subject.PHYSICS -> t.physicsScore
                        Subject.CHEMISTRY -> t.chemistryScore
                        Subject.MATHEMATICS -> t.mathsScore
                    }
                    add(((marks / 30.0) * 100.0).coerceIn(0.0, 100.0))
                }
            }
            val avgSubjScore = if (scoreSamples.isNotEmpty()) scoreSamples.average() else 0.0

            SubjectSummary(
                subject = subj,
                studySeconds = subjSessions,
                accuracyPercent = subjAcc,
                avgScorePercent = avgSubjScore,
                chapterCount = subjChapters.size
            )
        }

        val activeSubjects = subjectSummaries.filter { it.accuracyPercent > 0.0 || it.avgScorePercent > 0.0 }
        val strongestSubj = activeSubjects.maxByOrNull { (it.accuracyPercent + it.avgScorePercent) / 2.0 }?.subject
        val weakestSubj = if (activeSubjects.size > 1) {
            activeSubjects.minByOrNull { (it.accuracyPercent + it.avgScorePercent) / 2.0 }?.subject
        } else null

        val ratedChapters = chapters.filter { it.attemptedCount > 0 || (it.correctCount + it.wrongCount) > 0 }
        val strongestCh = ratedChapters.maxByOrNull { it.accuracyPercent }
        val weakestCh = if (ratedChapters.size > 1) ratedChapters.minByOrNull { it.accuracyPercent } else null

        val targetGoalFraction = (todayStudy / (prefs.dailyStudyGoalHours.coerceAtLeast(0.5) * 3600.0)).toFloat().coerceIn(0f, 1f)
        val strongChapterRatio = if (ratedChapters.isNotEmpty()) {
            ratedChapters.count { it.strength == ChapterStrength.STRONG }.toFloat() / ratedChapters.size
        } else 0f
        val scoreGoalRatio = if (prefs.targetJeeScore > 0 && mocks.isNotEmpty()) {
            (avgMockScore / prefs.targetJeeScore).toFloat().coerceIn(0f, 1f)
        } else 0f
        val prepProgress = ((targetGoalFraction * 0.35f) + (strongChapterRatio * 0.35f) + (scoreGoalRatio * 0.30f))
            .coerceIn(0f, 1f)

        val todayGoals = goals.filter { it.dateIso == today }

        return DashboardMetrics(
            totalStudySeconds = totalStudy,
            todayStudySeconds = todayStudy,
            weekStudySeconds = weekStudy,
            monthStudySeconds = monthStudy,
            mockTestCount = mocks.size,
            avgMockScore = avgMockScore,
            avgMockPercent = avgMockPercent,
            mcqRoundCount = mcqs.size,
            theoryTestCount = theories.size,
            overallAccuracy = overallAcc,
            prepProgressFraction = prepProgress,
            strongestSubject = strongestSubj,
            weakestSubject = weakestSubj,
            strongestChapter = strongestCh,
            weakestChapter = weakestCh,
            subjectSummaries = subjectSummaries,
            todayGoalMinutesCompleted = (todayStudy / 60L).toInt(),
            todayGoalsTotal = todayGoals.size,
            todayGoalsDone = todayGoals.count { it.completed }
        )
    }

    fun setAnalyticsRange(range: AnalyticsRange) {
        _analyticsRange.value = range
    }

    fun selectPaper(paperId: String?) {
        _selectedPaperId.value = paperId
    }

    // --- Timer actions ---
    fun setTimerSubject(subject: Subject) {
        val defaultChapter = JeeSyllabus.chaptersFor(subject).firstOrNull() ?: "General"
        _timerState.value = _timerState.value.copy(subject = subject, chapter = defaultChapter)
    }

    fun setTimerChapter(chapter: String) {
        _timerState.value = _timerState.value.copy(chapter = chapter)
    }

    fun setTimerNotes(notes: String) {
        _timerState.value = _timerState.value.copy(notes = notes)
    }

    fun startTimer() {
        val current = _timerState.value
        if (current.running && !current.paused) return
        val startedAt = if (current.startedAtMillis == 0L) System.currentTimeMillis() else current.startedAtMillis
        _timerState.value = current.copy(running = true, paused = false, startedAtMillis = startedAt)
        startTicker()
    }

    fun pauseTimer() {
        timerJob?.cancel()
        _timerState.value = _timerState.value.copy(paused = true)
    }

    fun resumeTimer() {
        if (!_timerState.value.running) return
        _timerState.value = _timerState.value.copy(paused = false)
        startTicker()
    }

    fun discardTimer() {
        timerJob?.cancel()
        _timerState.value = TimerState(
            subject = _timerState.value.subject,
            chapter = _timerState.value.chapter
        )
    }

    fun stopAndSaveTimer() {
        timerJob?.cancel()
        val state = _timerState.value
        val seconds = state.elapsedSeconds
        if (seconds < 10) {
            viewModelScope.launch { _events.emit("Record at least 10 seconds before saving a study session.") }
            return
        }
        viewModelScope.launch {
            val session = StudySession(
                userId = currentUserId,
                subject = state.subject.label,
                chapterName = state.chapter.ifBlank { "General Revision" },
                durationSeconds = seconds,
                dateIso = todayIsoDate(),
                startedAtMillis = if (state.startedAtMillis > 0L) state.startedAtMillis else System.currentTimeMillis(),
                notes = state.notes.takeIf { it.isNotBlank() }
            )
            repository.saveStudySession(session)
                .onSuccess {
                    _timerState.value = TimerState(subject = state.subject, chapter = state.chapter)
                    _events.emit("Study session saved to cloud.")
                }
                .onFailure { err ->
                    _events.emit(err.localizedMessage ?: "Failed to save study session.")
                }
        }
    }

    private fun startTicker() {
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (true) {
                delay(1000L)
                val curr = _timerState.value
                if (curr.running && !curr.paused) {
                    _timerState.value = curr.copy(elapsedSeconds = curr.elapsedSeconds + 1)
                }
            }
        }
    }

    // --- CRUD Operations ---
    fun saveMockTest(test: MockTest) {
        viewModelScope.launch {
            repository.saveMockTest(test.copy(userId = currentUserId))
                .onSuccess { _events.emit("Mock test saved.") }
                .onFailure { _events.emit(it.localizedMessage ?: "Failed to save mock test.") }
        }
    }

    fun saveMcqRound(round: McqRound) {
        viewModelScope.launch {
            repository.saveMcqRound(round.copy(userId = currentUserId))
                .onSuccess { _events.emit("MCQ round saved.") }
                .onFailure { _events.emit(it.localizedMessage ?: "Failed to save MCQ round.") }
        }
    }

    fun saveTheoryTest(test: TheoryTest) {
        viewModelScope.launch {
            repository.saveTheoryTest(test.copy(userId = currentUserId))
                .onSuccess { _events.emit("Theory test saved.") }
                .onFailure { _events.emit(it.localizedMessage ?: "Failed to save theory test.") }
        }
    }

    fun saveChapterRecord(record: ChapterRecord) {
        viewModelScope.launch {
            repository.saveChapterRecord(record.copy(userId = currentUserId))
                .onSuccess { _events.emit("Chapter performance saved.") }
                .onFailure { _events.emit(it.localizedMessage ?: "Failed to save chapter record.") }
        }
    }

    fun saveStudySessionManual(session: StudySession) {
        viewModelScope.launch {
            repository.saveStudySession(session.copy(userId = currentUserId))
                .onSuccess { _events.emit("Study session saved.") }
                .onFailure { _events.emit(it.localizedMessage ?: "Failed to save study session.") }
        }
    }

    fun saveStudyGoal(goal: StudyGoal) {
        viewModelScope.launch {
            repository.saveStudyGoal(goal.copy(userId = currentUserId))
                .onSuccess { _events.emit("Goal updated.") }
                .onFailure { _events.emit(it.localizedMessage ?: "Failed to save goal.") }
        }
    }

    fun savePreferences(prefs: UserPreferences) {
        viewModelScope.launch {
            repository.savePreferences(prefs.copy(userId = currentUserId))
                .onSuccess { _events.emit("Settings synced to cloud.") }
                .onFailure { _events.emit(it.localizedMessage ?: "Failed to save settings.") }
        }
    }

    fun deleteItem(collectionName: String, docId: String) {
        viewModelScope.launch {
            repository.deleteDocument(collectionName, docId)
                .onSuccess {
                    if (collectionName == "analysed_papers" && _selectedPaperId.value == docId) {
                        _selectedPaperId.value = null
                    }
                    _events.emit("Item deleted.")
                }
                .onFailure { _events.emit(it.localizedMessage ?: "Failed to delete item.") }
        }
    }

    // --- AI Paper Analyser ---
    fun analysePdfPaper(context: Context, pdfUri: Uri, title: String) {
        viewModelScope.launch {
            _paperAnalyserState.value = PaperAnalyserUiState.Loading("Rendering PDF pages...")
            try {
                val pages = aiRepository.loadPdfPages(context, pdfUri)
                if (pages.isEmpty()) {
                    _paperAnalyserState.value = PaperAnalyserUiState.Error("No readable pages found in PDF.")
                    return@launch
                }
                val result = aiRepository.analysePaperPages(pages, title.ifBlank { "JEE PDF Paper" }) { status ->
                    _paperAnalyserState.value = PaperAnalyserUiState.Loading(status)
                }
                _paperAnalyserState.value = PaperAnalyserUiState.ReviewDraft(
                    title = title.ifBlank { "JEE PDF Paper" },
                    sourceType = "PDF",
                    pageCount = result.pageCount,
                    summaryNote = result.summaryNote,
                    questions = result.questions
                )
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "PDF paper analysis timed out", e)
                _paperAnalyserState.value = PaperAnalyserUiState.Error("Analysis timed out. Try fewer pages or retry.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "PDF paper analysis failed", e)
                _paperAnalyserState.value = PaperAnalyserUiState.Error(e.localizedMessage ?: "AI paper analysis failed.")
            }
        }
    }

    fun analyseImagePages(context: Context, uris: List<Uri>, title: String) {
        viewModelScope.launch {
            _paperAnalyserState.value = PaperAnalyserUiState.Loading("Preparing ${uris.size} image(s)...")
            try {
                val pages = aiRepository.loadImageUris(context, uris)
                if (pages.isEmpty()) {
                    _paperAnalyserState.value = PaperAnalyserUiState.Error("Could not decode selected images.")
                    return@launch
                }
                val result = aiRepository.analysePaperPages(pages, title.ifBlank { "JEE Paper Images" }) { status ->
                    _paperAnalyserState.value = PaperAnalyserUiState.Loading(status)
                }
                _paperAnalyserState.value = PaperAnalyserUiState.ReviewDraft(
                    title = title.ifBlank { "JEE Paper Images" },
                    sourceType = "IMAGE",
                    pageCount = result.pageCount,
                    summaryNote = result.summaryNote,
                    questions = result.questions
                )
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Image paper analysis timed out", e)
                _paperAnalyserState.value = PaperAnalyserUiState.Error("Analysis timed out. Try fewer images or retry.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Image paper analysis failed", e)
                _paperAnalyserState.value = PaperAnalyserUiState.Error(e.localizedMessage ?: "AI paper analysis failed.")
            }
        }
    }

    fun updateDraftQuestion(index: Int, updated: ExtractedQuestion) {
        val current = _paperAnalyserState.value as? PaperAnalyserUiState.ReviewDraft ?: return
        val mutable = current.questions.toMutableList()
        if (index in mutable.indices) {
            mutable[index] = updated
            _paperAnalyserState.value = current.copy(questions = mutable)
        }
    }

    fun discardPaperDraft() {
        _paperAnalyserState.value = PaperAnalyserUiState.Idle
    }

    fun saveReviewedPaperDraft() {
        val draft = _paperAnalyserState.value as? PaperAnalyserUiState.ReviewDraft ?: return
        viewModelScope.launch {
            val paper = AnalysedPaper(
                userId = currentUserId,
                title = draft.title,
                sourceType = draft.sourceType,
                pageCount = draft.pageCount,
                totalQuestions = draft.questions.size,
                needsReviewCount = draft.questions.count { it.needsReview },
                dateIso = todayIsoDate(),
                summaryNote = draft.summaryNote
            )
            repository.saveAnalysedPaperWithQuestions(paper, draft.questions)
                .onSuccess { paperId ->
                    _paperAnalyserState.value = PaperAnalyserUiState.Idle
                    _selectedPaperId.value = paperId
                    _events.emit("Paper & ${draft.questions.size} questions saved.")
                }
                .onFailure { err ->
                    _events.emit(err.localizedMessage ?: "Failed to save analysed paper.")
                }
        }
    }

    fun updateSavedPaperQuestion(
        paperId: String,
        question: ExtractedQuestion,
        allQuestions: List<ExtractedQuestion>
    ) {
        viewModelScope.launch {
            val updatedReviewCount = allQuestions.count {
                if (it.id == question.id) question.needsReview else it.needsReview
            }
            repository.updateExtractedQuestion(paperId, question, updatedReviewCount)
                .onSuccess { _events.emit("Question classification updated.") }
                .onFailure { _events.emit(it.localizedMessage ?: "Failed to update question.") }
        }
    }

    // --- Export & Backup / Restore ---
    fun exportPdfReport(context: Context, uri: Uri) {
        viewModelScope.launch {
            try {
                val mocks = (mockTestsState.value as? UiState.Success)?.data ?: emptyList()
                val mcqs = (mcqRoundsState.value as? UiState.Success)?.data ?: emptyList()
                val theories = (theoryTestsState.value as? UiState.Success)?.data ?: emptyList()
                val chapters = (chapterRecordsState.value as? UiState.Success)?.data ?: emptyList()
                val sessions = (studySessionsState.value as? UiState.Success)?.data ?: emptyList()
                ExportManager.writePdfReportToUri(context, uri, mocks, mcqs, theories, chapters, sessions)
                _events.emit("PDF report exported successfully.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _events.emit(e.localizedMessage ?: "PDF export failed.")
            }
        }
    }

    fun exportCsv(context: Context, uri: Uri) {
        viewModelScope.launch {
            try {
                val mocks = (mockTestsState.value as? UiState.Success)?.data ?: emptyList()
                val mcqs = (mcqRoundsState.value as? UiState.Success)?.data ?: emptyList()
                val theories = (theoryTestsState.value as? UiState.Success)?.data ?: emptyList()
                val chapters = (chapterRecordsState.value as? UiState.Success)?.data ?: emptyList()
                val sessions = (studySessionsState.value as? UiState.Success)?.data ?: emptyList()
                ExportManager.writeCsvToUri(context, uri, mocks, mcqs, theories, chapters, sessions)
                _events.emit("CSV exported successfully.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _events.emit(e.localizedMessage ?: "CSV export failed.")
            }
        }
    }

    fun exportJsonBackup(context: Context, uri: Uri) {
        viewModelScope.launch {
            try {
                val payload = BackupPayload(
                    mockTests = (mockTestsState.value as? UiState.Success)?.data ?: emptyList(),
                    mcqRounds = (mcqRoundsState.value as? UiState.Success)?.data ?: emptyList(),
                    theoryTests = (theoryTestsState.value as? UiState.Success)?.data ?: emptyList(),
                    chapterRecords = (chapterRecordsState.value as? UiState.Success)?.data ?: emptyList(),
                    studySessions = (studySessionsState.value as? UiState.Success)?.data ?: emptyList(),
                    studyGoals = (studyGoalsState.value as? UiState.Success)?.data ?: emptyList(),
                    preferences = (preferencesState.value as? UiState.Success)?.data
                )
                ExportManager.writeJsonBackupToUri(context, uri, payload)
                _events.emit("Full JSON backup exported.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _events.emit(e.localizedMessage ?: "Backup export failed.")
            }
        }
    }

    fun restoreJsonBackup(context: Context, uri: Uri) {
        viewModelScope.launch {
            try {
                val payload = ExportManager.readJsonBackupFromUri(context, uri)
                payload.preferences?.let { repository.savePreferences(it.copy(userId = currentUserId)) }
                payload.mockTests.forEach { repository.saveMockTest(it.copy(id = "", userId = currentUserId)) }
                payload.mcqRounds.forEach { repository.saveMcqRound(it.copy(id = "", userId = currentUserId)) }
                payload.theoryTests.forEach { repository.saveTheoryTest(it.copy(id = "", userId = currentUserId)) }
                payload.chapterRecords.forEach { repository.saveChapterRecord(it.copy(id = "", userId = currentUserId)) }
                payload.studySessions.forEach { repository.saveStudySession(it.copy(id = "", userId = currentUserId)) }
                payload.studyGoals.forEach { repository.saveStudyGoal(it.copy(id = "", userId = currentUserId)) }
                _events.emit("Backup restored to Firestore.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _events.emit(e.localizedMessage ?: "Backup restore failed.")
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        timerJob?.cancel()
    }
}
