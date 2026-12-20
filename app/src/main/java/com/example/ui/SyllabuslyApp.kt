package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.EpochDayHelper
import com.example.ui.home.HomeScreen
import com.example.ui.onboarding.OnboardingScreen
import com.example.ui.planner.PlannerScreen
import com.example.ui.settings.SettingsScreen
import com.example.ui.stats.StatisticsScreen
import com.example.ui.study.StudyScreen
import com.example.ui.syllabus.SyllabusScreen
import com.example.ui.theme.SyllabuslyTheme

private data class NavDestination(
    val tab: AppTab,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
)

private val navDestinations = listOf(
    NavDestination(AppTab.HOME, Icons.Rounded.Home, Icons.Outlined.Home, "nav_home"),
    NavDestination(AppTab.SYLLABUS, Icons.Rounded.MenuBook, Icons.Outlined.MenuBook, "nav_syllabus"),
    NavDestination(AppTab.STUDY, Icons.Rounded.Timer, Icons.Outlined.Timer, "nav_study"),
    NavDestination(AppTab.PLANNER, Icons.Rounded.CalendarMonth, Icons.Outlined.CalendarMonth, "nav_planner"),
    NavDestination(AppTab.STATS, Icons.Rounded.BarChart, Icons.Outlined.BarChart, "nav_stats"),
)

@Composable
fun SyllabuslyApp(viewModel: MainViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val showSettings by viewModel.showSettings.collectAsStateWithLifecycle()
    val timerSeconds by viewModel.timerDisplaySeconds.collectAsStateWithLifecycle()
    val pendingSave by viewModel.pendingSessionSave.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(viewModel) {
        viewModel.messages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    // SAF Launchers for PDF Export, JSON Backup & JSON Restore (zero storage permissions)
    val exportPdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri != null) viewModel.exportPdfReportToUri(uri)
    }

    val exportJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) viewModel.exportBackupToUri(uri)
    }

    val restoreJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.restoreBackupFromUri(uri)
    }

    val triggerPdfExport = {
        val dateTag = EpochDayHelper.formatDate(state.todayEpochDay, "yyyyMMdd")
        exportPdfLauncher.launch("Syllabusly_Study_Summary_$dateTag.pdf")
    }

    val triggerJsonExport = {
        val dateTag = EpochDayHelper.formatDate(state.todayEpochDay, "yyyyMMdd")
        exportJsonLauncher.launch("Syllabusly_Backup_$dateTag.json")
    }

    val triggerJsonRestore = {
        restoreJsonLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
    }

    SyllabuslyTheme(darkTheme = state.profile.darkTheme) {
        when {
            state.isLoading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }

            !state.profile.onboardingComplete -> {
                OnboardingScreen(
                    onComplete = { name, cls, session, school, target, h, m, dl, addStarter ->
                        viewModel.completeOnboarding(name, cls, session, school, target, h, m, dl, addStarter)
                    }
                )
            }

            else -> {
                if (!showSettings && selectedTab != AppTab.HOME) {
                    BackHandler { viewModel.selectTab(AppTab.HOME) }
                }

                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val useRail = maxWidth >= 600.dp

                    Scaffold(
                        modifier = Modifier.fillMaxSize(),
                        contentWindowInsets = WindowInsets.safeDrawing,
                        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                        bottomBar = {
                            if (!useRail && !showSettings) {
                                NavigationBar(
                                    containerColor = MaterialTheme.colorScheme.surface,
                                    tonalElevation = 2.dp
                                ) {
                                    navDestinations.forEach { dest ->
                                        val isSelected = selectedTab == dest.tab
                                        NavigationBarItem(
                                            selected = isSelected,
                                            onClick = { viewModel.selectTab(dest.tab) },
                                            icon = {
                                                Icon(
                                                    imageVector = if (isSelected) dest.selectedIcon else dest.unselectedIcon,
                                                    contentDescription = dest.tab.label
                                                )
                                            },
                                            label = { Text(dest.tab.label, maxLines = 1) },
                                            modifier = Modifier.testTag(dest.testTag)
                                        )
                                    }
                                }
                            }
                        }
                    ) { innerPadding ->
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                        ) {
                            if (useRail && !showSettings) {
                                NavigationRail(
                                    containerColor = MaterialTheme.colorScheme.surface,
                                    modifier = Modifier.windowInsetsPadding(WindowInsets(0, 0, 0, 0))
                                ) {
                                    navDestinations.forEach { dest ->
                                        val isSelected = selectedTab == dest.tab
                                        NavigationRailItem(
                                            selected = isSelected,
                                            onClick = { viewModel.selectTab(dest.tab) },
                                            icon = {
                                                Icon(
                                                    imageVector = if (isSelected) dest.selectedIcon else dest.unselectedIcon,
                                                    contentDescription = dest.tab.label
                                                )
                                            },
                                            label = { Text(dest.tab.label) },
                                            modifier = Modifier.testTag(dest.testTag)
                                        )
                                    }
                                }
                            }

                            Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                                if (showSettings) {
                                    SettingsScreen(
                                        state = state,
                                        onBack = viewModel::closeSettings,
                                        onToggleTheme = viewModel::toggleTheme,
                                        onUpdateProfile = viewModel::updateProfile,
                                        onUpdateNotifPrefs = viewModel::updateNotificationPrefs,
                                        onSendTestNotification = viewModel::sendTestNotification,
                                        onExportPdf = triggerPdfExport,
                                        onExportJsonBackup = triggerJsonExport,
                                        onRestoreJsonBackup = triggerJsonRestore,
                                        onClearAllData = viewModel::clearAllData
                                    )
                                } else {
                                    Crossfade(targetState = selectedTab, label = "tabCrossfade") { tab ->
                                        when (tab) {
                                            AppTab.HOME -> HomeScreen(
                                                state = state,
                                                onOpenSettings = viewModel::openSettings,
                                                onToggleTheme = { viewModel.toggleTheme(!state.profile.darkTheme) },
                                                onOpenSyllabus = { viewModel.selectTab(AppTab.SYLLABUS) },
                                                onOpenPlanner = { viewModel.selectTab(AppTab.PLANNER) },
                                                onStartStudyFor = { rec ->
                                                    viewModel.startTimerFor(rec.subjectId, rec.chapterId, rec.topicId)
                                                },
                                                onAddRecommendedToToday = viewModel::addRecommendedToToday,
                                                onOpenStudyTimer = { viewModel.selectTab(AppTab.STUDY) }
                                            )

                                            AppTab.SYLLABUS -> SyllabusScreen(
                                                state = state,
                                                onSaveSubject = viewModel::saveSubject,
                                                onDeleteSubject = viewModel::deleteSubject,
                                                onAddStarterSubjects = viewModel::addCbseStarterSubjects,
                                                onSaveChapter = viewModel::saveChapter,
                                                onBulkImportChapters = viewModel::addChaptersBulk,
                                                onDeleteChapter = viewModel::deleteChapter,
                                                onSaveTopic = viewModel::saveTopic,
                                                onCycleTopicStatus = viewModel::cycleTopicStatus,
                                                onDeleteTopic = viewModel::deleteTopic
                                            )

                                            AppTab.STUDY -> StudyScreen(
                                                state = state,
                                                timerDisplaySeconds = timerSeconds,
                                                pendingSave = pendingSave,
                                                onSelectTarget = viewModel::updateTimerSelection,
                                                onStartOrResume = viewModel::startOrResumeTimer,
                                                onPause = viewModel::pauseTimer,
                                                onStopAndPrepareSave = viewModel::prepareStopAndSaveTimer,
                                                onConfirmSave = viewModel::confirmSaveSession,
                                                onDismissSave = viewModel::dismissPendingSessionSave,
                                                onReset = viewModel::resetTimer,
                                                onDeleteSession = viewModel::deleteSession
                                            )

                                            AppTab.PLANNER -> PlannerScreen(
                                                state = state,
                                                onAddTask = { day, title, subjId, est, notes ->
                                                    viewModel.addTask(day, title, subjId, null, null, est, notes)
                                                },
                                                onAddRecommendedToToday = viewModel::addRecommendedToToday,
                                                onToggleTask = viewModel::toggleTaskCompleted,
                                                onRescheduleTask = viewModel::rescheduleTask,
                                                onDeleteTask = viewModel::deleteTask,
                                                onUpdateMainDeadline = { newDay ->
                                                    viewModel.updateProfile { it.copy(syllabusDeadlineEpochDay = newDay) }
                                                    viewModel.emitMessage("Main deadline updated — plan recalculated!")
                                                },
                                                onExportPdf = triggerPdfExport
                                            )

                                            AppTab.STATS -> StatisticsScreen(
                                                state = state,
                                                onExportPdf = triggerPdfExport
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
