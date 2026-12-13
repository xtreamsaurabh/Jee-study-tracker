package com.example

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.local.AppDatabase
import com.example.data.local.PreferencesManager
import com.example.data.remote.AdminRepository
import com.example.data.remote.GroupRepository
import com.example.data.remote.StudyRepository
import com.example.data.remote.signOutUser
import com.example.notifications.StudyReminderScheduler
import com.example.ui.analytics.AnalyticsScreen
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.OnboardingProfileScreen
import com.example.ui.groups.GroupDetailScreen
import com.example.ui.groups.GroupsScreen
import com.example.ui.home.HomeScreen
import com.example.ui.profile.AdminDashboardScreen
import com.example.ui.profile.ProfileScreen
import com.example.ui.tasks.TasksScreen
import com.example.ui.theme.JeeStudyTheme
import com.example.ui.theme.ThemePreference
import com.example.ui.timer.TimerScreen
import com.example.viewmodel.MainViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private enum class MainTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
) {
    HOME("Home", Icons.Rounded.Home, Icons.Outlined.Home),
    TIMER("Timer", Icons.Rounded.Timer, Icons.Outlined.Timer),
    GROUPS("Groups", Icons.Rounded.Groups, Icons.Outlined.Groups),
    TASKS("Tasks", Icons.Rounded.CheckCircle, Icons.Outlined.CheckCircle),
    PROFILE("Profile", Icons.Rounded.Person, Icons.Outlined.Person),
}

private enum class SubScreen {
    NONE, ANALYTICS, GROUP_DETAIL, ADMIN
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        StudyReminderScheduler.ensureChannels(applicationContext)
        setContent {
            JeeStudyAppRoot()
        }
    }
}

@Composable
fun JeeStudyAppRoot() {
    val context = LocalContext.current
    val prefs = remember(context) { PreferencesManager(context.applicationContext) }
    val themePref by prefs.themePreference.collectAsStateWithLifecycle(initialValue = ThemePreference.SYSTEM)

    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    JeeStudyTheme(themePreference = themePref) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background,
        ) {
            val user = currentUser
            if (user == null) {
                AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
            } else {
                key(user.uid) {
                    AuthenticatedAppShell(
                        currentUserId = user.uid,
                        defaultDisplayName = user.displayName ?: "JEE Aspirant",
                        defaultPhotoUrl = user.photoUrl?.toString(),
                    )
                }
            }
        }
    }
}

@Composable
private fun AuthenticatedAppShell(
    currentUserId: String,
    defaultDisplayName: String,
    defaultPhotoUrl: String?,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }

    val viewModel: MainViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                val localDb = AppDatabase.getInstance(app)
                val prefs = PreferencesManager(app)
                MainViewModel(
                    appContext = app,
                    currentUserId = currentUserId,
                    studyRepository = StudyRepository(app, db, localDb),
                    groupRepository = GroupRepository(db),
                    adminRepository = AdminRepository(db),
                    preferencesManager = prefs,
                )
            }
        },
    )

    // Request POST_NOTIFICATIONS permission gracefully on Android 13+
    val notifPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { }
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    val profileLoaded by viewModel.profileLoaded.collectAsStateWithLifecycle()
    val profile by viewModel.userProfile.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val syncState by viewModel.syncState.collectAsStateWithLifecycle()
    val pendingSyncCount by viewModel.pendingSyncCount.collectAsStateWithLifecycle()
    val sessions by viewModel.sessions.collectAsStateWithLifecycle()
    val tasks by viewModel.tasks.collectAsStateWithLifecycle()
    val analytics by viewModel.analytics.collectAsStateWithLifecycle()
    val analyticsRange by viewModel.analyticsRange.collectAsStateWithLifecycle()
    val customStartKey by viewModel.customStartDateKey.collectAsStateWithLifecycle()
    val customEndKey by viewModel.customEndDateKey.collectAsStateWithLifecycle()
    val timerState by viewModel.timerState.collectAsStateWithLifecycle()
    val joinedGroups by viewModel.joinedGroups.collectAsStateWithLifecycle()
    val discoverGroups by viewModel.discoverGroups.collectAsStateWithLifecycle()
    val publicProfiles by viewModel.publicProfiles.collectAsStateWithLifecycle()
    val blockedUsers by viewModel.blockedUsers.collectAsStateWithLifecycle()
    val activeGroup by viewModel.activeGroup.collectAsStateWithLifecycle()
    val activeGroupMessages by viewModel.activeGroupMessages.collectAsStateWithLifecycle()
    val activeGroupTasks by viewModel.activeGroupTasks.collectAsStateWithLifecycle()
    val activeGroupRequests by viewModel.activeGroupRequests.collectAsStateWithLifecycle()
    val themePref by viewModel.themePreference.collectAsStateWithLifecycle()
    val notifPrefs by viewModel.notificationPreferences.collectAsStateWithLifecycle()
    val demoPreview by viewModel.demoPreviewEnabled.collectAsStateWithLifecycle()
    val isAppAdmin by viewModel.isAppAdmin.collectAsStateWithLifecycle()
    val adminSnapshot by viewModel.adminSnapshot.collectAsStateWithLifecycle()
    val adminLoading by viewModel.adminLoading.collectAsStateWithLifecycle()
    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(snackbarMessage) {
        snackbarMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.consumeSnackbar()
        }
    }

    var currentTab by rememberSaveable { mutableStateOf(MainTab.HOME) }
    var subScreen by rememberSaveable { mutableStateOf(SubScreen.NONE) }

    // Wait briefly for initial profile check; show Onboarding if new student
    if (!profileLoaded) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    if (profile == null) {
        OnboardingProfileScreen(
            defaultName = defaultDisplayName,
            defaultPhotoUrl = defaultPhotoUrl,
            onSave = { name, username, cls, target, yr, coaching, dailyHrs ->
                val dailyMin = dailyHrs * 60
                val perSubject = dailyMin / 3
                viewModel.saveProfile(
                    fullName = name,
                    username = username,
                    studentClass = cls,
                    examTarget = target,
                    targetYear = yr,
                    coachingName = coaching,
                    dailyGoalMinutes = dailyMin,
                    weeklyGoalMinutes = dailyMin * 7,
                    monthlyGoalMinutes = dailyMin * 30,
                    physicsGoalMinutes = perSubject,
                    chemistryGoalMinutes = perSubject,
                    mathsGoalMinutes = perSubject,
                    photoUrl = defaultPhotoUrl,
                    showOnLeaderboard = true,
                )
            },
        )
        return
    }

    // Full-screen Sub-Screens with BackHandler
    when (subScreen) {
        SubScreen.ANALYTICS -> {
            AnalyticsScreen(
                analytics = analytics,
                selectedRange = analyticsRange,
                customStartKey = customStartKey,
                customEndKey = customEndKey,
                onSelectRange = viewModel::selectAnalyticsRange,
                onSetCustomRange = viewModel::setCustomDateRange,
                onExportPdf = viewModel::exportPdfReport,
                onBack = { subScreen = SubScreen.NONE },
            )
            return
        }
        SubScreen.GROUP_DETAIL -> {
            val grp = activeGroup
            if (grp != null) {
                GroupDetailScreen(
                    currentUserId = currentUserId,
                    group = grp,
                    messages = activeGroupMessages,
                    sharedTasks = activeGroupTasks,
                    joinRequests = activeGroupRequests,
                    publicProfiles = publicProfiles,
                    blockedUsers = blockedUsers,
                    isOnline = isOnline,
                    onBack = {
                        viewModel.closeGroupDetail()
                        subScreen = SubScreen.NONE
                    },
                    onSendMessage = { text, channel, subj, reply, attType, attName, attData ->
                        viewModel.sendGroupMessage(grp.id, text, channel, subj, reply, attType, attName, attData)
                    },
                    onToggleReaction = { viewModel.toggleReaction(grp.id, it) },
                    onTogglePin = { viewModel.togglePin(grp.id, it) },
                    onDeleteMessage = { viewModel.deleteGroupMessage(grp.id, it) },
                    onAddSharedTask = { title, subj, due -> viewModel.addGroupSharedTask(grp.id, title, subj, due) },
                    onToggleSharedTask = { viewModel.toggleGroupSharedTask(grp.id, it) },
                    onApproveRequest = { viewModel.approveRequest(grp.id, it) },
                    onRejectRequest = { viewModel.rejectRequest(grp.id, it) },
                    onRemoveMember = { viewModel.removeGroupMember(grp.id, it) },
                    onToggleModerator = { viewModel.toggleGroupModerator(grp.id, it) },
                    onUpdateGroup = { name, desc, rules, ann, chall, appr, photo ->
                        viewModel.updateGroupSettings(grp.id, name, desc, rules, ann, chall, appr, photo)
                    },
                    onLeaveGroup = { viewModel.leaveGroup(grp.id) { subScreen = SubScreen.NONE } },
                    onDeleteGroup = { viewModel.deleteGroup(grp.id) { subScreen = SubScreen.NONE } },
                    onReportMessage = { msg, reason ->
                        viewModel.reportContent(msg.senderId, grp.id, msg.id, reason, msg.text)
                    },
                    onBlockUser = viewModel::blockUser,
                )
                return
            } else {
                subScreen = SubScreen.NONE
            }
        }
        SubScreen.ADMIN -> {
            AdminDashboardScreen(
                snapshot = adminSnapshot,
                loading = adminLoading,
                onRefresh = viewModel::loadAdminDashboard,
                onToggleSuspendUser = viewModel::adminToggleSuspendUser,
                onUpdateReportStatus = viewModel::adminUpdateReportStatus,
                onDeleteReportedMessage = viewModel::adminDeleteReportedMessage,
                onDeleteGroup = viewModel::adminDeleteGroup,
                onBack = { subScreen = SubScreen.NONE },
            )
            return
        }
        SubScreen.NONE -> Unit
    }

    val hideChrome = currentTab == MainTab.TIMER && timerState.focusMode

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!useNavRail && !hideChrome) {
                    NavigationBar {
                        MainTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label,
                                    )
                                },
                                label = { Text(tab.label, maxLines = 1) },
                                modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}"),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (useNavRail && !hideChrome) {
                    NavigationRail(
                        modifier = Modifier
                            .fillMaxHeight()
                            .statusBarsPadding(),
                    ) {
                        MainTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label,
                                    )
                                },
                                label = { Text(tab.label) },
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    when (currentTab) {
                        MainTab.HOME -> HomeScreen(
                            profile = profile,
                            analytics = analytics,
                            recentSessions = sessions,
                            tasks = tasks,
                            syncState = syncState,
                            isOnline = isOnline,
                            pendingSyncCount = pendingSyncCount,
                            demoPreviewEnabled = demoPreview,
                            onSyncClick = viewModel::triggerManualSync,
                            onQuickStartSubject = { subj ->
                                viewModel.selectTimerSubject(subj)
                                currentTab = MainTab.TIMER
                            },
                            onOpenAnalytics = { subScreen = SubScreen.ANALYTICS },
                            onOpenTasks = { currentTab = MainTab.TASKS },
                            onOpenTimer = { currentTab = MainTab.TIMER },
                            onToggleTask = viewModel::toggleTask,
                        )
                        MainTab.TIMER -> TimerScreen(
                            timerState = timerState,
                            sessions = sessions,
                            isOnline = isOnline,
                            onSelectMode = viewModel::selectTimerMode,
                            onSelectSubject = viewModel::selectTimerSubject,
                            onSelectChapter = viewModel::selectTimerChapter,
                            onStartOrResume = viewModel::startOrResumeTimer,
                            onPause = viewModel::pauseTimer,
                            onToggleBreak = viewModel::toggleBreakMode,
                            onRequestStopAndSave = viewModel::requestStopAndSave,
                            onDismissSavePrompt = viewModel::dismissSavePrompt,
                            onConfirmSave = viewModel::confirmSaveSession,
                            onReset = viewModel::resetTimer,
                            onToggleFocusMode = viewModel::setFocusMode,
                            onUpdatePomodoro = viewModel::updatePomodoroIntervals,
                            onDeleteSession = viewModel::deleteSession,
                        )
                        MainTab.GROUPS -> GroupsScreen(
                            currentUserId = currentUserId,
                            isOnline = isOnline,
                            joinedGroups = joinedGroups,
                            discoverGroups = discoverGroups,
                            onOpenGroup = { groupId ->
                                viewModel.openGroupDetail(groupId)
                                subScreen = SubScreen.GROUP_DETAIL
                            },
                            onCreateGroup = { name, desc, rules, approval, searchable, photo ->
                                viewModel.createGroup(name, desc, rules, approval, searchable, photo) { createdId ->
                                    viewModel.openGroupDetail(createdId)
                                    subScreen = SubScreen.GROUP_DETAIL
                                }
                            },
                            onJoinGroup = viewModel::joinGroup,
                            onJoinByInviteCode = viewModel::joinByInviteCode,
                        )
                        MainTab.TASKS -> TasksScreen(
                            tasks = tasks,
                            dailyCompletionPercent = analytics.dailyTaskCompletionPercent,
                            onSaveTask = viewModel::saveTask,
                            onToggleTask = viewModel::toggleTask,
                            onDeleteTask = viewModel::deleteTask,
                        )
                        MainTab.PROFILE -> ProfileScreen(
                            profile = profile,
                            analytics = analytics,
                            themePreference = themePref,
                            notificationPrefs = notifPrefs,
                            demoPreviewEnabled = demoPreview,
                            isAppAdmin = isAppAdmin,
                            onUpdateProfile = { name, user, cls, tgt, yr, coach, daily, weekly, monthly, phy, chem, math, photo, showLb ->
                                viewModel.saveProfile(
                                    name, user, cls, tgt, yr, coach,
                                    daily, weekly, monthly, phy, chem, math, photo, showLb,
                                )
                            },
                            onSelectTheme = viewModel::setThemePreference,
                            onSaveNotificationPrefs = viewModel::updateNotificationPreferences,
                            onSendTestNotification = viewModel::sendTestNotification,
                            onToggleDemoPreview = viewModel::setDemoPreviewEnabled,
                            onOpenAnalytics = { subScreen = SubScreen.ANALYTICS },
                            onOpenAdminDashboard = { subScreen = SubScreen.ADMIN },
                            onSignOut = {
                                viewModel.closeGroupDetail()
                                signOutUser(credentialManager, scope)
                            },
                        )
                    }
                }
            }
        }
    }
}
