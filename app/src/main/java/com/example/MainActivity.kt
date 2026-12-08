package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.Assignment
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.firebase.JeeRepository
import com.example.firebase.PaperAiRepository
import com.example.firebase.configureAppCheck
import com.example.firebase.signOut
import com.example.model.ThemeMode
import com.example.ui.components.AuthorCreditBadge
import com.example.ui.components.OfflineBanner
import com.example.ui.screens.AnalyticsScreen
import com.example.ui.screens.AppDestination
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CalendarScreen
import com.example.ui.screens.ChapterPerformanceScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.McqRoundsScreen
import com.example.ui.screens.MockTestsScreen
import com.example.ui.screens.PaperAnalyserScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StudyTimerScreen
import com.example.ui.screens.TheoryTestsScreen
import com.example.ui.theme.BlueSoft
import com.example.ui.theme.JeeTrackerTheme
import com.example.ui.theme.LavenderSoft
import com.example.viewmodel.JeeTrackerViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure App Check with launch intent before any UI or Firebase operations
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        setContent {
            AppRoot()
        }
    }
}

private fun iconForDestination(dest: AppDestination): ImageVector = when (dest) {
    AppDestination.DASHBOARD -> Icons.Rounded.Dashboard
    AppDestination.MOCK_TESTS -> Icons.Rounded.Assignment
    AppDestination.MCQ_ROUNDS -> Icons.Rounded.Quiz
    AppDestination.THEORY_TESTS -> Icons.Rounded.EditNote
    AppDestination.PAPER_ANALYSER -> Icons.Rounded.Description
    AppDestination.CHAPTER_PERFORMANCE -> Icons.Rounded.MenuBook
    AppDestination.STUDY_TIMER -> Icons.Rounded.Timer
    AppDestination.ANALYTICS -> Icons.Rounded.Analytics
    AppDestination.CALENDAR -> Icons.Rounded.CalendarMonth
    AppDestination.SETTINGS -> Icons.Rounded.Settings
}

@Composable
fun AppRoot() {
    val auth = Firebase.auth
    var currentUser by remember { mutableStateOf(auth.currentUser) }

    DisposableEffect(auth) {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            currentUser = firebaseAuth.currentUser
        }
        auth.addAuthStateListener(listener)
        onDispose { auth.removeAuthStateListener(listener) }
    }

    val user = currentUser

    if (user == null) {
        JeeTrackerTheme(themeMode = ThemeMode.SYSTEM) {
            AuthScreen(onAuthSuccess = { currentUser = auth.currentUser })
        }
    } else {
        val uid = user.uid
        key(uid) {
            val viewModel: JeeTrackerViewModel = viewModel(
                key = uid,
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY]) {
                            "APPLICATION_KEY missing from CreationExtras"
                        }
                        val databaseId = app.getString(R.string.firestore_database_id)
                        val db = FirebaseFirestore.getInstance(databaseId)
                        JeeTrackerViewModel(
                            repository = JeeRepository(db, auth),
                            aiRepository = PaperAiRepository(),
                            currentUserId = uid
                        )
                    }
                }
            )
            val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
            JeeTrackerTheme(themeMode = themeMode) {
                JeeTrackerAppShell(
                    viewModel = viewModel,
                    userName = user.displayName.orEmpty(),
                    userEmail = user.email.orEmpty(),
                    onAuthStateChanged = { currentUser = auth.currentUser }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JeeTrackerAppShell(
    viewModel: JeeTrackerViewModel,
    userName: String,
    userEmail: String,
    onAuthStateChanged: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val snackbarHostState = remember { SnackbarHostState() }
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)

    var currentDestination by rememberSaveable { mutableStateOf(AppDestination.DASHBOARD) }

    val preferencesState by viewModel.preferencesState.collectAsStateWithLifecycle()
    val mockTestsState by viewModel.mockTestsState.collectAsStateWithLifecycle()
    val mcqRoundsState by viewModel.mcqRoundsState.collectAsStateWithLifecycle()
    val theoryTestsState by viewModel.theoryTestsState.collectAsStateWithLifecycle()
    val chapterRecordsState by viewModel.chapterRecordsState.collectAsStateWithLifecycle()
    val studySessionsState by viewModel.studySessionsState.collectAsStateWithLifecycle()
    val analysedPapersState by viewModel.analysedPapersState.collectAsStateWithLifecycle()
    val studyGoalsState by viewModel.studyGoalsState.collectAsStateWithLifecycle()
    val selectedPaperId by viewModel.selectedPaperId.collectAsStateWithLifecycle()
    val selectedPaperQuestionsState by viewModel.selectedPaperQuestionsState.collectAsStateWithLifecycle()
    val timerState by viewModel.timerState.collectAsStateWithLifecycle()
    val paperAnalyserState by viewModel.paperAnalyserState.collectAsStateWithLifecycle()
    val analyticsRange by viewModel.analyticsRange.collectAsStateWithLifecycle()
    val dashboardMetrics by viewModel.dashboardMetrics.collectAsStateWithLifecycle()
    val isOffline by viewModel.isOffline.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.monitorConnectivity(context)
        viewModel.events.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    BackHandler(enabled = currentDestination != AppDestination.DASHBOARD) {
        currentDestination = AppDestination.DASHBOARD
    }

    val navigateTo: (AppDestination) -> Unit = { dest ->
        currentDestination = dest
        scope.launch { drawerState.close() }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isExpanded = maxWidth >= 840.dp

        val mainScaffold: @Composable () -> Unit = {
            Scaffold(
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                topBar = {
                    TopAppBar(
                        title = {
                            Column {
                                Text(
                                    text = currentDestination.label,
                                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                                )
                                Text(
                                    text = "JEE Tracker • By Dhruvit Chauhan",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        },
                        navigationIcon = {
                            if (!isExpanded) {
                                IconButton(
                                    onClick = { scope.launch { drawerState.open() } },
                                    modifier = Modifier.testTag("open_drawer_button")
                                ) {
                                    Icon(Icons.Rounded.Menu, contentDescription = "Open navigation menu")
                                }
                            }
                        },
                        actions = {
                            IconButton(
                                onClick = { navigateTo(AppDestination.SETTINGS) },
                                modifier = Modifier.testTag("top_settings_button")
                            ) {
                                Icon(Icons.Rounded.Settings, contentDescription = "Settings")
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.background
                        )
                    )
                },
                bottomBar = {
                    if (!isExpanded) {
                        val bottomItems = listOf(
                            AppDestination.DASHBOARD,
                            AppDestination.MOCK_TESTS,
                            AppDestination.PAPER_ANALYSER,
                            AppDestination.STUDY_TIMER,
                            AppDestination.ANALYTICS
                        )
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface
                        ) {
                            bottomItems.forEach { dest ->
                                NavigationBarItem(
                                    selected = currentDestination == dest,
                                    onClick = { navigateTo(dest) },
                                    icon = { Icon(iconForDestination(dest), contentDescription = dest.label) },
                                    label = {
                                        Text(
                                            text = when (dest) {
                                                AppDestination.MOCK_TESTS -> "Mocks"
                                                AppDestination.PAPER_ANALYSER -> "Paper AI"
                                                AppDestination.STUDY_TIMER -> "Timer"
                                                else -> dest.label
                                            },
                                            maxLines = 1
                                        )
                                    },
                                    modifier = Modifier.testTag("nav_${dest.route}")
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    MaterialTheme.colorScheme.background,
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.14f),
                                    MaterialTheme.colorScheme.background
                                )
                            )
                        )
                        .padding(innerPadding)
                ) {
                    OfflineBanner(isOffline = isOffline)
                    AnimatedContent(
                        targetState = currentDestination,
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "screen_transition"
                    ) { dest ->
                        when (dest) {
                            AppDestination.DASHBOARD -> DashboardScreen(
                                userName = userName,
                                metrics = dashboardMetrics,
                                preferencesState = preferencesState,
                                onNavigate = navigateTo
                            )
                            AppDestination.MOCK_TESTS -> MockTestsScreen(
                                state = mockTestsState,
                                onSave = viewModel::saveMockTest,
                                onDelete = { id -> viewModel.deleteItem("mock_tests", id) }
                            )
                            AppDestination.MCQ_ROUNDS -> McqRoundsScreen(
                                state = mcqRoundsState,
                                onSave = viewModel::saveMcqRound,
                                onDelete = { id -> viewModel.deleteItem("mcq_rounds", id) }
                            )
                            AppDestination.THEORY_TESTS -> TheoryTestsScreen(
                                state = theoryTestsState,
                                onSave = viewModel::saveTheoryTest,
                                onDelete = { id -> viewModel.deleteItem("theory_tests", id) }
                            )
                            AppDestination.PAPER_ANALYSER -> PaperAnalyserScreen(
                                analyserState = paperAnalyserState,
                                papersState = analysedPapersState,
                                selectedPaperId = selectedPaperId,
                                selectedPaperQuestionsState = selectedPaperQuestionsState,
                                onAnalysePdf = { uri, title -> viewModel.analysePdfPaper(context, uri, title) },
                                onAnalyseImages = { uris, title -> viewModel.analyseImagePages(context, uris, title) },
                                onUpdateDraftQuestion = viewModel::updateDraftQuestion,
                                onSaveDraft = viewModel::saveReviewedPaperDraft,
                                onDiscardDraft = viewModel::discardPaperDraft,
                                onSelectPaper = viewModel::selectPaper,
                                onUpdateSavedQuestion = viewModel::updateSavedPaperQuestion,
                                onDeletePaper = { id -> viewModel.deleteItem("analysed_papers", id) }
                            )
                            AppDestination.CHAPTER_PERFORMANCE -> ChapterPerformanceScreen(
                                state = chapterRecordsState,
                                onSave = viewModel::saveChapterRecord,
                                onDelete = { id -> viewModel.deleteItem("chapter_records", id) }
                            )
                            AppDestination.STUDY_TIMER -> StudyTimerScreen(
                                timerState = timerState,
                                metrics = dashboardMetrics,
                                sessionsState = studySessionsState,
                                onSelectSubject = viewModel::setTimerSubject,
                                onSelectChapter = viewModel::setTimerChapter,
                                onNotesChange = viewModel::setTimerNotes,
                                onStart = viewModel::startTimer,
                                onPause = viewModel::pauseTimer,
                                onResume = viewModel::resumeTimer,
                                onStopAndSave = viewModel::stopAndSaveTimer,
                                onDiscard = viewModel::discardTimer,
                                onDeleteSession = { id -> viewModel.deleteItem("study_sessions", id) }
                            )
                            AppDestination.ANALYTICS -> AnalyticsScreen(
                                range = analyticsRange,
                                onRangeChange = viewModel::setAnalyticsRange,
                                metrics = dashboardMetrics,
                                mockTestsState = mockTestsState,
                                mcqRoundsState = mcqRoundsState,
                                theoryTestsState = theoryTestsState,
                                chapterRecordsState = chapterRecordsState,
                                studySessionsState = studySessionsState
                            )
                            AppDestination.CALENDAR -> CalendarScreen(
                                studySessionsState = studySessionsState,
                                mockTestsState = mockTestsState,
                                mcqRoundsState = mcqRoundsState,
                                theoryTestsState = theoryTestsState,
                                studyGoalsState = studyGoalsState,
                                onSaveGoal = viewModel::saveStudyGoal,
                                onDeleteGoal = { id -> viewModel.deleteItem("study_goals", id) }
                            )
                            AppDestination.SETTINGS -> SettingsScreen(
                                userEmail = userEmail,
                                userName = userName,
                                isOffline = isOffline,
                                preferencesState = preferencesState,
                                onSavePreferences = viewModel::savePreferences,
                                onExportPdf = { uri -> viewModel.exportPdfReport(context, uri) },
                                onExportCsv = { uri -> viewModel.exportCsv(context, uri) },
                                onExportBackup = { uri -> viewModel.exportJsonBackup(context, uri) },
                                onRestoreBackup = { uri -> viewModel.restoreJsonBackup(context, uri) },
                                onSignOut = {
                                    signOut(
                                        credentialManager = credentialManager,
                                        scope = scope,
                                        onSignOutComplete = onAuthStateChanged
                                    )
                                }
                            )
                        }
                    }
                }
            }
        }

        if (isExpanded) {
            Row(modifier = Modifier.fillMaxSize()) {
                SidebarContent(
                    currentDestination = currentDestination,
                    onSelect = navigateTo,
                    modifier = Modifier
                        .width(260.dp)
                        .fillMaxHeight()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    BlueSoft.copy(alpha = 0.25f),
                                    MaterialTheme.colorScheme.surface,
                                    LavenderSoft.copy(alpha = 0.2f)
                                )
                            )
                        )
                        .padding(vertical = 16.dp)
                )
                Box(modifier = Modifier.weight(1f)) {
                    mainScaffold()
                }
            }
        } else {
            ModalNavigationDrawer(
                drawerState = drawerState,
                drawerContent = {
                    ModalDrawerSheet(modifier = Modifier.width(290.dp)) {
                        SidebarContent(
                            currentDestination = currentDestination,
                            onSelect = navigateTo,
                            modifier = Modifier.fillMaxHeight().padding(vertical = 12.dp)
                        )
                    }
                }
            ) {
                mainScaffold()
            }
        }
    }
}

@Composable
private fun SidebarContent(
    currentDestination: AppDestination,
    onSelect: (AppDestination) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
            Text(
                text = "JEE Tracker",
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = "Preparation Command Center",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp))
        AppDestination.entries.forEach { dest ->
            NavigationDrawerItem(
                label = { Text(dest.label) },
                selected = currentDestination == dest,
                onClick = { onSelect(dest) },
                icon = { Icon(iconForDestination(dest), contentDescription = dest.label) },
                shape = RoundedCornerShape(14.dp),
                colors = NavigationDrawerItemDefaults.colors(
                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    selectedIconColor = MaterialTheme.colorScheme.primary,
                    selectedTextColor = MaterialTheme.colorScheme.primary,
                    unselectedContainerColor = Color.Transparent
                ),
                modifier = Modifier.padding(horizontal = 12.dp).testTag("drawer_${dest.route}")
            )
        }
        Spacer(Modifier.height(16.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            AuthorCreditBadge()
        }
    }
}
