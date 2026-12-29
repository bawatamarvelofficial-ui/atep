package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import com.example.data.AlertScope
import com.example.data.AppScreen
import com.example.data.CampusSyncUiState
import com.example.data.NotificationCategory
import com.example.data.SyncMode
import com.example.ui.components.CampusSyncLogo
import com.example.ui.components.OnboardingTourDialog
import com.example.ui.components.StatusBadge
import com.example.ui.components.UserAvatarCircle
import com.example.ui.screens.*
import com.example.ui.theme.*
import com.example.viewmodel.CampusSyncViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun CampusSyncApp(
    vm: CampusSyncViewModel = viewModel(),
    pendingNotificationRoom: Pair<Long, String?>? = null,
    onConsumeNotificationRoute: () -> Unit = {}
) {
    val state by vm.uiState.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current

    // Refresh OS notification permission status when returning from Android Settings
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                vm.refreshNotificationPermissionStatus()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Deep-link directly into Classroom Finder when tapping an OS notification
    LaunchedEffect(pendingNotificationRoom?.first) {
        if (pendingNotificationRoom != null) {
            vm.openRoomFromNotification(pendingNotificationRoom.second)
            onConsumeNotificationRoute()
        }
    }

    // Auto-dismiss subtle toast pill after 2.6s
    LaunchedEffect(state.toast?.id) {
        if (state.toast != null) {
            delay(2600)
            vm.clearToast()
        }
    }

    // Auto-dismiss floating mobile alert banner fallback after 4.8s
    LaunchedEffect(state.systemBannerAlert?.id) {
        if (state.systemBannerAlert != null) {
            delay(4800)
            vm.dismissSystemBanner()
        }
    }

    // Handle system back navigation across secondary screens
    BackHandler(enabled = state.currentScreen != AppScreen.LANDING) {
        vm.navigateBack()
    }

    Box(modifier = Modifier.fillMaxSize()) {
        when (state.currentScreen) {
            AppScreen.LANDING -> {
                LandingScreen(
                    onExplore = { vm.navigateTo(AppScreen.DASHBOARD) },
                    onSignIn = { vm.navigateTo(AppScreen.AUTH) },
                    onNavigateFeature = { screen -> vm.navigateTo(screen) }
                )
            }
            AppScreen.AUTH -> {
                AuthScreen(
                    authMode = state.authMode,
                    intakeYears = state.intakeYears,
                    onModeChange = vm::setAuthMode,
                    onBack = { vm.navigateBack() },
                    onOpenIntakeTool = { vm.openAdminPortalGate() },
                    onDemoLaura = vm::signInDemoLaura,
                    onLogin = vm::login,
                    onSignUp = vm::signUp,
                    onForgotPassword = vm::sendResetLink
                )
            }
            AppScreen.ADMIN_PORTAL_GATE -> {
                AdminAccessGateScreen(
                    onUnlock = vm::unlockAdminPortal,
                    onBack = vm::lockAndExitAdminPortal
                )
            }
            AppScreen.INTAKE_REGISTRY -> {
                if (state.isAdminPortalUnlocked) {
                    IntakeRegistryScreen(
                        state = state,
                        showStandaloneBackBar = true,
                        onBack = vm::lockAndExitAdminPortal,
                        onAddOrUpdateYear = vm::addOrUpdateIntakeYear,
                        onUpdateYearStatus = vm::updateIntakeYearStatus,
                        onUpsertStudent = vm::upsertRegisteredStudent,
                        onUpdateStudentYear = vm::updateStudentIntakeYear,
                        onDeleteStudent = vm::deleteRegisteredStudent,
                        onImportBulk = vm::importStudentsBulk,
                        onAdminUpdateRoom = vm::adminUpdateRoomStatus,
                        onAdminForceRelease = vm::adminForceReleaseRoom,
                        onAdminResetAllLocks = vm::adminResetAllLocks,
                        onResolveFlag = vm::resolveRoomFlag,
                        onToast = vm::showToast
                    )
                } else {
                    AdminAccessGateScreen(
                        onUnlock = vm::unlockAdminPortal,
                        onBack = vm::lockAndExitAdminPortal
                    )
                }
            }
            else -> {
                AuthenticatedShell(state = state, vm = vm)
            }
        }

        // Subtle toast notification pill
        AnimatedVisibility(
            visible = state.toast != null,
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(bottom = 84.dp, start = 20.dp, end = 20.dp)
        ) {
            state.toast?.let { toast ->
                Surface(
                    shape = RoundedCornerShape(50),
                    color = NavyPrimary,
                    shadowElevation = 6.dp
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(if (toast.isError) StatusError else CyanAccent)
                        )
                        Text(
                            text = toast.text,
                            color = Color.White,
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
        }
        // Heads-up mobile alert banner (in-app fallback / instant confirmation, tappable -> Classroom Finder)
        AnimatedVisibility(
            visible = state.systemBannerAlert != null,
            enter = slideInVertically { -it } + fadeIn(),
            exit = slideOutVertically { -it } + fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            state.systemBannerAlert?.let { alert ->
                Surface(
                    onClick = { vm.openRoomFromNotification(alert.roomId) },
                    shape = RoundedCornerShape(16.dp),
                    color = NavyPrimary,
                    shadowElevation = 10.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 520.dp)
                        .testTag("in_app_room_alert_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(
                                    if (alert.isAvailableAlert) StatusSuccess.copy(alpha = 0.25f)
                                    else CyanAccent.copy(alpha = 0.22f)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (alert.isAvailableAlert) Icons.Outlined.CheckCircle else Icons.Outlined.NotificationsActive,
                                contentDescription = null,
                                tint = if (alert.isAvailableAlert) Color(0xFF6EE7B7) else CyanAccent,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = alert.title,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = alert.body,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.85f),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(onClick = vm::dismissSystemBanner) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = "Dismiss alert",
                                tint = Color.White.copy(alpha = 0.72f),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

private data class SidebarLink(
    val screen: AppScreen,
    val label: String,
    val icon: ImageVector
)

private val sidebarLinks = listOf(
    SidebarLink(AppScreen.DASHBOARD, "Dashboard", Icons.Outlined.Dashboard),
    SidebarLink(AppScreen.FAQ_HUB, "FAQ Hub", Icons.Outlined.QuestionAnswer),
    SidebarLink(AppScreen.TIMETABLE, "Timetable Matcher", Icons.Outlined.CalendarMonth),
    SidebarLink(AppScreen.CLASSROOM_FINDER, "Classroom Finder", Icons.Outlined.MeetingRoom),
    SidebarLink(AppScreen.VERSION_TRACKER, "Version Tracker", Icons.Outlined.History),
    SidebarLink(AppScreen.WORKSPACE, "Project Workspace", Icons.Outlined.FolderShared),
    SidebarLink(AppScreen.SETTINGS, "Profile & Settings", Icons.Outlined.Settings)
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AuthenticatedShell(
    state: CampusSyncUiState,
    vm: CampusSyncViewModel
) {
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    var showNotifications by remember { mutableStateOf(false) }
    var searchExpanded by remember { mutableStateOf(false) }
    var showSidebarCreateProject by remember { mutableStateOf(false) }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWide = maxWidth >= 840.dp

        val mainContent: @Composable (showMenuIcon: Boolean) -> Unit = { showMenuIcon ->
            Scaffold(
                containerColor = AppBackground,
                topBar = {
                    TopAppBar(
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = CardWhite,
                            titleContentColor = NavyPrimary
                        ),
                        navigationIcon = {
                            if (showMenuIcon) {
                                IconButton(
                                    onClick = { scope.launch { drawerState.open() } },
                                    modifier = Modifier.testTag("drawer_menu_button")
                                ) {
                                    Icon(Icons.Outlined.Menu, contentDescription = "Open navigation menu", tint = NavyPrimary)
                                }
                            }
                        },
                        title = {
                            if (searchExpanded) {
                                OutlinedTextField(
                                    value = state.globalSearchQuery,
                                    onValueChange = vm::updateGlobalSearch,
                                    placeholder = { Text("Quick search...", style = MaterialTheme.typography.bodySmall) },
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 44.dp)
                                        .testTag("global_search_input"),
                                    shape = RoundedCornerShape(10.dp),
                                    trailingIcon = {
                                        IconButton(onClick = {
                                            vm.updateGlobalSearch("")
                                            searchExpanded = false
                                        }) {
                                            Icon(Icons.Outlined.Close, contentDescription = "Close search")
                                        }
                                    }
                                )
                            } else {
                                val isLive = state.syncMode == SyncMode.LIVE_SUPABASE
                                val syncColor = if (isLive) StatusSuccess else StatusWarning
                                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                    Text(
                                        text = state.currentScreen.label,
                                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                        color = NavyPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        modifier = Modifier.testTag("topbar_sync_status")
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(7.dp)
                                                .clip(CircleShape)
                                                .background(syncColor)
                                        )
                                        Text(
                                            text = state.syncMode.badgeText.removePrefix("● ").trim(),
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                            color = syncColor,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        },
                        actions = {
                            if (!searchExpanded) {
                                IconButton(
                                    onClick = { vm.openHelpGuide() },
                                    modifier = Modifier.testTag("topbar_guide_button")
                                ) {
                                    Icon(Icons.Outlined.MenuBook, contentDescription = "Guide / Panduan", tint = NavyPrimary)
                                }
                                IconButton(
                                    onClick = { searchExpanded = true },
                                    modifier = Modifier.testTag("topbar_search_button")
                                ) {
                                    Icon(Icons.Outlined.Search, contentDescription = "Quick search", tint = NavyPrimary)
                                }
                            }
                            BadgedBox(
                                badge = {
                                    if (state.unreadNotificationsCount > 0) {
                                        Badge(containerColor = ElectricBlue) {
                                            Text("${state.unreadNotificationsCount}", color = Color.White)
                                        }
                                    }
                                }
                            ) {
                                IconButton(
                                    onClick = { showNotifications = true },
                                    modifier = Modifier.testTag("topbar_notifications_button")
                                ) {
                                    Icon(Icons.Outlined.Notifications, contentDescription = "Notifications", tint = NavyPrimary)
                                }
                            }
                            Spacer(modifier = Modifier.width(4.dp))
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .padding(end = 12.dp)
                                    .clip(CircleShape)
                                    .clickable { vm.navigateTo(AppScreen.SETTINGS) }
                                    .testTag("topbar_avatar_button"),
                                contentAlignment = Alignment.Center
                            ) {
                                UserAvatarCircle(name = state.user.fullName, size = 34.dp)
                            }
                        }
                    )
                },
                bottomBar = {
                    if (!isWide) {
                        NavigationBar(
                            containerColor = CardWhite,
                            tonalElevation = 0.dp
                        ) {
                            val bottomItems = listOf(
                                Triple(AppScreen.DASHBOARD, "Home", Icons.Outlined.Dashboard),
                                Triple(AppScreen.FAQ_HUB, "FAQ", Icons.Outlined.QuestionAnswer),
                                Triple(AppScreen.TIMETABLE, "Sync", Icons.Outlined.CalendarMonth),
                                Triple(AppScreen.CLASSROOM_FINDER, "Rooms", Icons.Outlined.MeetingRoom),
                                Triple(AppScreen.VERSION_TRACKER, "Logs", Icons.Outlined.History)
                            )
                            bottomItems.forEach { (screen, label, icon) ->
                                val selected = state.currentScreen == screen
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { vm.navigateTo(screen) },
                                    icon = { Icon(icon, contentDescription = label) },
                                    label = {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelSmall,
                                            maxLines = 1
                                        )
                                    },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = ElectricBlue,
                                        selectedTextColor = NavyPrimary,
                                        indicatorColor = ElectricBlueSoft,
                                        unselectedIconColor = TextMuted,
                                        unselectedTextColor = TextMuted
                                    ),
                                    modifier = Modifier.testTag("bottom_nav_${label.lowercase()}")
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    val bestOverlaps = remember(
                        state.schedules,
                        state.scheduleExceptions,
                        state.excludeSoftBlocks,
                        state.activeMemberFilter,
                        state.meetingDurationHours
                    ) {
                        vm.computeBestOverlaps(state)
                    }
                    when (state.currentScreen) {
                        AppScreen.DASHBOARD -> DashboardScreen(
                            state = state,
                            onNavigate = vm::navigateTo,
                            onToggleTask = vm::toggleTask,
                            onEndSessionAndLog = vm::endSessionAndReleaseRoom,
                            onResetDemoData = vm::resetDemoData,
                            onDismissResetBanner = vm::dismissDashboardResetBanner,
                            onAddException = vm::addScheduleException,
                            onToast = { msg -> vm.showToast(msg) }
                        )
                        AppScreen.FAQ_HUB -> FaqHubScreen(
                            state = state,
                            onMatchQuery = vm::matchVerifiedFaq,
                            onAddTaskFromFaq = vm::addTaskFromFaq,
                            onAddGuideline = vm::addGuideline,
                            onSubmitUnanswered = vm::submitUnansweredQuestion,
                            onAnswerUnanswered = vm::answerUnansweredQuestion,
                            onSwitchPersona = vm::switchDemoPersona,
                            onAnswerFromBrief = vm::answerFromActiveBrief,
                            onSaveBrief = vm::saveAssignmentBrief,
                            onUpdateBriefCriteria = vm::updateActiveBriefCriteria,
                            onClearBrief = vm::clearActiveBrief,
                            onSyncCriteriaToTasks = vm::syncBriefCriteriaToTasks,
                            onAuditComputed = vm::setLastPreCheckAudit,
                            onLogDraftToVersionTracker = vm::logCheckedDraftToVersionTracker,
                            onOpenVersionTracker = { vm.navigateTo(AppScreen.VERSION_TRACKER) },
                            onOpenHelpGuide = { vm.openHelpGuide("faq_analyzer") }
                        )
                        AppScreen.TIMETABLE -> TimetableMatcherScreen(
                            state = state,
                            bestOverlaps = bestOverlaps,
                            isMemberBusy = { m, d, s, e -> vm.isMemberBusy(state, m, d, s, e) },
                            busyLabelForSlot = { d, blk -> vm.busyLabelForSlot(state, d, blk) },
                            onToggleMember = vm::toggleMemberFilter,
                            onToggleExcludeSoftBlocks = vm::setExcludeSoftBlocks,
                            onSyncCalendarDemo = vm::syncGoogleCalendarDemo,
                            onFindRoomForSlot = vm::findRoomForSlot,
                            onAddBlock = vm::addScheduleBlock,
                            onAddException = vm::addScheduleException,
                            onRemoveException = vm::removeScheduleException,
                            onScheduleMeeting = { day, range -> vm.scheduleMeeting(day, range) },
                            onEndSessionAndLog = vm::endSessionAndReleaseRoom,
                            onToggleManualSlot = vm::toggleManualSlot,
                            onApplyPreset = vm::applySchedulePreset,
                            onImportIcs = { name, raw -> vm.importIcsSchedule(name, raw) },
                            onConfirmScheduleCurrent = vm::confirmMyScheduleCurrent,
                            onOpenHelpGuide = { vm.openHelpGuide("timetable") },
                            onToast = vm::showToast
                        )
                        AppScreen.CLASSROOM_FINDER -> ClassroomFinderScreen(
                            state = state,
                            onCheckInRoom = vm::checkInRoom,
                            onReportStatus = vm::reportRoomStatus,
                            onReportOrFlag = vm::reportRoomOrFlagAdmin,
                            onEndSessionEarly = vm::endSessionEarly,
                            onEndSession = vm::endSessionAndReleaseRoom,
                            onFindAlternative = vm::findSameFloorAlternative,
                            onClearSlotFilter = vm::clearRoomSlotFilter,
                            onNotificationPermissionResult = vm::onNotificationPermissionResult,
                            onTogglePhoneAlerts = vm::setPhoneAlertsEnabled,
                            onAlertScopeChange = vm::setAlertScope,
                            onToggleWatchRoom = vm::toggleWatchRoom,
                            onSendTestNotification = vm::sendTestNotification,
                            onOpenDeviceNotificationSettings = vm::openDeviceNotificationSettings,
                            onOpenHelpGuide = { vm.openHelpGuide("rooms") },
                            onToast = { msg -> vm.showToast(msg) }
                        )
                        AppScreen.VERSION_TRACKER -> VersionTrackerScreen(
                            state = state,
                            onLogVersion = vm::logNewVersion,
                            onApproveVersion = vm::approveVersion,
                            onMarkPersonalFinal = vm::markPersonalVersionFinal,
                            onAddVersionComment = vm::addVersionComment,
                            onConsumeOutcomeDraft = vm::consumePendingOutcomeDraft,
                            onOpenHelpGuide = { vm.openHelpGuide("tasks_versions") },
                            onLinkFallback = vm::showToast
                        )
                        AppScreen.HELP_GUIDE -> HelpGuideScreen(
                            state = state,
                            onNavigate = vm::navigateTo,
                            onToggleSectionDone = vm::toggleGuideSectionDone,
                            onReplayTour = vm::replayOnboarding,
                            onBack = { vm.navigateTo(AppScreen.DASHBOARD) }
                        )
                        AppScreen.WORKSPACE -> ProjectWorkspaceScreen(
                            state = state,
                            onSelectProject = vm::selectProject,
                            onCreateProject = vm::createProject,
                            onToggleTask = vm::toggleTask,
                            onAddTask = vm::addTask,
                            onAddTaskComment = vm::addTaskComment,
                            onPostAnnouncement = vm::postAnnouncement,
                            onAddTeammateByNim = vm::addTeammateByNim,
                            onRemoveTeammate = vm::removeTeammate,
                            onToggleTeammateRole = vm::toggleTeammateRole,
                            onEndSessionAndLog = vm::endSessionAndReleaseRoom,
                            onNavigate = vm::navigateTo,
                            onLinkFallback = vm::showToast
                        )
                        AppScreen.SETTINGS -> ProfileSettingsScreen(
                            state = state,
                            onSaveProfile = vm::updateProfile,
                            onResetDemoData = vm::resetDemoData,
                            onLogout = vm::logout,
                            onNotificationPermissionResult = vm::onNotificationPermissionResult,
                            onTogglePhoneAlerts = vm::setPhoneAlertsEnabled,
                            onAlertScopeChange = vm::setAlertScope,
                            onSendTestNotification = vm::sendTestNotification,
                            onOpenDeviceNotificationSettings = vm::openDeviceNotificationSettings
                        )
                        else -> DashboardScreen(
                            state = state,
                            onNavigate = vm::navigateTo,
                            onToggleTask = vm::toggleTask,
                            onEndSessionAndLog = vm::endSessionAndReleaseRoom,
                            onResetDemoData = vm::resetDemoData,
                            onDismissResetBanner = vm::dismissDashboardResetBanner,
                            onAddException = vm::addScheduleException,
                            onToast = { msg -> vm.showToast(msg) }
                        )
                    }
                }
            }
        }

        if (isWide) {
            Row(modifier = Modifier.fillMaxSize()) {
                NavySidebarContent(
                    state = state,
                    onSelectProject = vm::selectProject,
                    onOpenCreateProject = { showSidebarCreateProject = true },
                    onSelect = vm::navigateTo,
                    onLogout = vm::logout,
                    modifier = Modifier
                        .width(256.dp)
                        .fillMaxHeight()
                )
                Box(modifier = Modifier.weight(1f)) {
                    mainContent(false)
                }
            }
        } else {
            ModalNavigationDrawer(
                drawerState = drawerState,
                drawerContent = {
                    ModalDrawerSheet(
                        drawerContainerColor = NavyPrimary,
                        drawerContentColor = Color.White,
                        modifier = Modifier.width(280.dp)
                    ) {
                        NavySidebarContent(
                            state = state,
                            onSelectProject = { pid ->
                                vm.selectProject(pid)
                                scope.launch { drawerState.close() }
                            },
                            onOpenCreateProject = {
                                scope.launch { drawerState.close() }
                                showSidebarCreateProject = true
                            },
                            onSelect = { screen ->
                                vm.navigateTo(screen)
                                scope.launch { drawerState.close() }
                            },
                            onLogout = {
                                scope.launch { drawerState.close() }
                                vm.logout()
                            },
                            modifier = Modifier.fillMaxHeight()
                        )
                    }
                }
            ) {
                mainContent(true)
            }
        }
    }

    if (showSidebarCreateProject) {
        CreateProjectDialog(
            onDismiss = { showSidebarCreateProject = false },
            onCreate = { name, course, desc ->
                vm.createProject(name, course, desc)
                showSidebarCreateProject = false
            }
        )
    }

    if (showNotifications) {
        AlertDialog(
            onDismissRequest = { showNotifications = false },
            containerColor = CardWhite,
            title = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Pemberitahuan (Alerts)", color = NavyPrimary, fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            if (state.unreadNotificationsCount > 0) {
                                TextButton(onClick = vm::markAllNotificationsRead) {
                                    Text("Mark All Read", color = ElectricBlue, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                            if (state.notifications.isNotEmpty()) {
                                TextButton(onClick = vm::clearAllNotifications) {
                                    Text("Clear All", color = StatusError, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                    Text(
                        text = "Phone Alerts: ${state.alertPermissionStatus.badgeLabel}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }
            },
            text = {
                Column(
                    modifier = Modifier
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Alert Scope Filter Chips (All JIU Rooms / Watched Rooms Only / Muted)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        AlertScope.entries.forEach { scopeOpt ->
                            FilterChip(
                                selected = state.alertScope == scopeOpt,
                                onClick = { vm.setAlertScope(scopeOpt) },
                                label = { Text(scopeOpt.label, style = MaterialTheme.typography.labelSmall) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = NavyPrimary,
                                    selectedLabelColor = Color.White
                                ),
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }

                    // Demo 10-min reminder button
                    OutlinedButton(
                        onClick = vm::simulateTenMinWarning,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, StatusWarning.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("simulate_10m_warning_button")
                    ) {
                        Icon(Icons.Outlined.Alarm, contentDescription = null, tint = StatusWarning, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Simulate 10m Warning", color = StatusWarning, style = MaterialTheme.typography.labelMedium)
                    }

                    if (state.notifications.isEmpty()) {
                        Text("No notifications yet.", style = MaterialTheme.typography.bodySmall, color = TextMuted)
                    }
                    state.notifications.take(15).forEach { notif ->
                        val (catBg, catFg) = when (notif.category) {
                            NotificationCategory.ROOM_LOCK -> StatusErrorBg to StatusError
                            NotificationCategory.ROOM_OPENED -> StatusSuccessBg to StatusSuccess
                            NotificationCategory.BOOKING_REPORT -> StatusWarningBg to StatusWarning
                            NotificationCategory.SESSION_ENDING -> StatusWarningBg to StatusWarning
                            NotificationCategory.TEAM_VERSION -> ElectricBlueSoft to ElectricBlue
                        }
                        Surface(
                            onClick = {
                                if (notif.roomId != null) {
                                    showNotifications = false
                                    vm.openRoomFromNotification(notif.roomId)
                                }
                            },
                            shape = RoundedCornerShape(10.dp),
                            color = if (notif.unread) ElectricBlueSoft else SurfaceMuted,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    StatusBadge(
                                        text = notif.category.badgeLabel,
                                        backgroundColor = catBg,
                                        textColor = catFg
                                    )
                                    if (notif.unread) StatusBadge("New", ElectricBlue, Color.White)
                                }
                                Text(notif.title, style = MaterialTheme.typography.titleSmall, color = NavyPrimary)
                                Text(notif.body, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                Text(notif.timeLabel, style = MaterialTheme.typography.labelSmall, color = TextMuted)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showNotifications = false
                        vm.navigateTo(AppScreen.CLASSROOM_FINDER)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary),
                    modifier = Modifier.testTag("notif_open_rooms_button")
                ) {
                    Text("Open Classroom Finder")
                }
            },
            dismissButton = {
                TextButton(onClick = { showNotifications = false }) { Text("Close") }
            }
        )
    }

    if (state.isAuthenticated && !state.hasCompletedOnboarding) {
        OnboardingTourDialog(
            onFinish = vm::completeOnboarding,
            onOpenFullGuide = {
                vm.completeOnboarding()
                vm.openHelpGuide("digital_id")
            }
        )
    }
}

@Composable
private fun NavySidebarContent(
    state: CampusSyncUiState,
    onSelectProject: (String) -> Unit,
    onOpenCreateProject: () -> Unit,
    onSelect: (AppScreen) -> Unit,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier
) {
    var projectMenuExpanded by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .background(NavyPrimary)
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 14.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)) {
                CampusSyncLogo(darkBackground = true, iconSize = 34.dp, showTagline = true)
            }

            // Sidebar Dual-Mode Workspace Switcher (Personal Space vs Team Workspaces)
            Box(modifier = Modifier.padding(vertical = 4.dp)) {
                Surface(
                    onClick = { projectMenuExpanded = true },
                    shape = RoundedCornerShape(10.dp),
                    color = NavySurface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .testTag("sidebar_project_switcher")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (state.isPersonalMode) "PERSONAL SPACE" else "TEAM WORKSPACE",
                                style = MaterialTheme.typography.labelSmall,
                                color = CyanAccent
                            )
                            Text(
                                text = state.activeProject.name,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(Icons.Outlined.UnfoldMore, contentDescription = "Switch workspace", tint = Color.White.copy(alpha = 0.8f), modifier = Modifier.size(18.dp))
                    }
                }
                DropdownMenu(
                    expanded = projectMenuExpanded,
                    onDismissRequest = { projectMenuExpanded = false }
                ) {
                    val personalList = state.projects.filter { it.isPersonal }
                    val teamList = state.projects.filter { !it.isPersonal }
                    if (personalList.isNotEmpty()) {
                        Text(
                            "PERSONAL SPACE",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = TextMuted,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                        )
                        personalList.forEach { proj ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = proj.name,
                                        fontWeight = if (proj.id == state.activeProject.id) FontWeight.Bold else FontWeight.Normal,
                                        color = NavyPrimary
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        if (proj.id == state.activeProject.id) Icons.Outlined.CheckCircle else Icons.Outlined.Person,
                                        contentDescription = null,
                                        tint = if (proj.id == state.activeProject.id) ElectricBlue else TextMuted
                                    )
                                },
                                onClick = {
                                    onSelectProject(proj.id)
                                    projectMenuExpanded = false
                                }
                            )
                        }
                        HorizontalDivider()
                    }
                    Text(
                        "TEAM WORKSPACES",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = TextMuted,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                    )
                    teamList.forEach { proj ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = proj.name,
                                    fontWeight = if (proj.id == state.activeProject.id) FontWeight.Bold else FontWeight.Normal,
                                    color = NavyPrimary
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    if (proj.id == state.activeProject.id) Icons.Outlined.CheckCircle else Icons.Outlined.Groups,
                                    contentDescription = null,
                                    tint = if (proj.id == state.activeProject.id) ElectricBlue else TextMuted
                                )
                            },
                            onClick = {
                                onSelectProject(proj.id)
                                projectMenuExpanded = false
                            }
                        )
                    }
                    HorizontalDivider()
                    DropdownMenuItem(
                        text = { Text("+ Create Team / Group Project", color = ElectricBlue, fontWeight = FontWeight.Bold) },
                        leadingIcon = { Icon(Icons.Outlined.GroupAdd, contentDescription = null, tint = ElectricBlue) },
                        onClick = {
                            projectMenuExpanded = false
                            onOpenCreateProject()
                        }
                    )
                }
            }

            // Prominent quick button to create a new team workspace
            Surface(
                onClick = onOpenCreateProject,
                shape = RoundedCornerShape(10.dp),
                color = CyanAccent.copy(alpha = 0.16f),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("sidebar_create_team_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Outlined.GroupAdd, contentDescription = "Create team", tint = CyanAccent, modifier = Modifier.size(18.dp))
                    Text(
                        text = "+ Create Team",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = CyanAccent,
                        maxLines = 1
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))
            sidebarLinks.forEach { link ->
                val selected = state.currentScreen == link.screen
                Surface(
                    onClick = { onSelect(link.screen) },
                    shape = RoundedCornerShape(10.dp),
                    color = if (selected) ElectricBlue else Color.Transparent,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("sidebar_${link.screen.name.lowercase()}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = link.icon,
                            contentDescription = link.label,
                            tint = if (selected) Color.White else Color.White.copy(alpha = 0.72f),
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = link.label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) Color.White else Color.White.copy(alpha = 0.85f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            HorizontalDivider(color = Color.White.copy(alpha = 0.14f))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { onSelect(AppScreen.SETTINGS) }
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                UserAvatarCircle(name = state.user.fullName, size = 34.dp)
                Column(modifier = Modifier.weight(1f)) {
                    Text(state.user.fullName, style = MaterialTheme.typography.labelLarge, color = Color.White)
                    Text(state.user.role.displayName, style = MaterialTheme.typography.labelSmall, color = CyanAccent)
                }
            }
            // Panduan / Help button above Log Out (no admin passkey/tools exposed)
            val helpSelected = state.currentScreen == AppScreen.HELP_GUIDE
            Surface(
                onClick = { onSelect(AppScreen.HELP_GUIDE) },
                shape = RoundedCornerShape(10.dp),
                color = if (helpSelected) ElectricBlue else NavySurface,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("sidebar_help_guide")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.MenuBook,
                        contentDescription = "Panduan / Help",
                        tint = if (helpSelected) Color.White else CyanAccent,
                        modifier = Modifier.size(18.dp)
                    )
                    Text("Panduan / Help", style = MaterialTheme.typography.labelLarge, color = Color.White)
                }
            }
            Surface(
                onClick = onLogout,
                shape = RoundedCornerShape(10.dp),
                color = NavySurface,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("sidebar_logout")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Logout,
                        contentDescription = "Logout",
                        tint = Color.White.copy(alpha = 0.8f),
                        modifier = Modifier.size(18.dp)
                    )
                    Text("Logout", style = MaterialTheme.typography.labelLarge, color = Color.White)
                }
            }
        }
    }
}
