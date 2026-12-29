package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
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
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AppScreen
import com.example.data.CampusSyncUiState
import com.example.data.ExceptionType
import com.example.data.Meeting
import com.example.data.SeedData
import com.example.data.ShareService
import com.example.data.VersionStatus
import com.example.ui.components.SectionCard
import com.example.ui.components.StatusBadge
import com.example.ui.components.UserAvatarCircle
import com.example.ui.components.WhatsAppShareDialog
import com.example.ui.theme.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DashboardScreen(
    state: CampusSyncUiState,
    onNavigate: (AppScreen) -> Unit,
    onToggleTask: (String) -> Unit,
    onEndSessionAndLog: (roomId: String?, summary: String, platform: String, link: String, status: VersionStatus) -> Unit,
    onResetDemoData: () -> Unit,
    onDismissResetBanner: () -> Unit,
    onAddException: (member: String, day: String, start: Int, end: Int, title: String, type: ExceptionType) -> Unit,
    onToast: (String) -> Unit
) {
    val todayLabel = remember {
        SimpleDateFormat("EEEE, dd MMMM yyyy", Locale.getDefault()).format(Date())
    }
    val todayShort = remember {
        when (SimpleDateFormat("EEE", Locale.US).format(Date())) {
            "Mon", "Tue", "Wed", "Thu", "Fri" -> SimpleDateFormat("EEE", Locale.US).format(Date())
            else -> "Wed"
        }
    }
    val progressAnim by animateFloatAsState(
        targetValue = state.projectProgress,
        label = "project_progress"
    )
    val query = state.globalSearchQuery.trim().lowercase(Locale.getDefault())
    var showResetConfirmDialog by remember { mutableStateOf(false) }
    var meetingToEnd by remember { mutableStateOf<Meeting?>(null) }
    var waShareDraft by remember { mutableStateOf<String?>(null) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(AppBackground),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Greeting Header
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 960.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Good morning, ${state.user.fullName}!",
                        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                        color = NavyPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    StatusBadge(
                        text = if (state.isPersonalMode) "Personal Space" else "Team Mode",
                        backgroundColor = if (state.isPersonalMode) CyanSoft else ElectricBlueSoft,
                        textColor = if (state.isPersonalMode) CyanDeepText else ElectricBlue,
                        icon = if (state.isPersonalMode) Icons.Outlined.Person else Icons.Outlined.Groups
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    itemVerticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "$todayLabel · ${state.user.major} (${state.user.majorBadge})",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                    StatusBadge(
                        text = state.user.batchBadge,
                        backgroundColor = NavyPrimary,
                        textColor = CyanAccent,
                        icon = Icons.Outlined.School
                    )
                }
            }
        }

        // Dashboard Reset Demo Data Confirmation Banner
        item {
            AnimatedVisibility(visible = state.showDashboardResetBanner) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = ElectricBlueSoft,
                    border = BorderStroke(1.dp, ElectricBlue.copy(alpha = 0.28f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dashboard_reset_banner")
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.RestartAlt,
                                contentDescription = null,
                                tint = ElectricBlue,
                                modifier = Modifier.size(18.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Demo Workspace Active (Schema v${state.schemaVersion})",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = NavyPrimary
                                )
                                Text(
                                    text = "Connected edits persist locally. Reset anytime to restore defaults.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary
                                )
                            }
                            IconButton(
                                onClick = onDismissResetBanner,
                                modifier = Modifier.testTag("dismiss_reset_banner")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Close,
                                    contentDescription = "Dismiss banner",
                                    tint = TextMuted,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { showResetConfirmDialog = true },
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, ElectricBlue),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("dashboard_reset_demo_button")
                            ) {
                                Text("Reset Demo Data", color = ElectricBlue)
                            }
                        }
                    }
                }
            }
        }

        // 4 Dynamic KPI Stat Cards (2x2 grid)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    DashboardStatCard(
                        title = if (state.isPersonalMode) "Team Workspaces" else "Active Workspaces",
                        value = if (state.isPersonalMode) state.teamProjectsCount.toString() else state.activeProjectCount.toString(),
                        icon = if (state.isPersonalMode) Icons.Outlined.Groups else Icons.Outlined.FolderOpen,
                        accent = NavyPrimary,
                        accentBg = SurfaceMuted,
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigate(AppScreen.WORKSPACE) }
                    )
                    DashboardStatCard(
                        title = if (state.isPersonalMode) "Study Sessions" else "Upcoming Meetings",
                        value = state.activeMeetings.size.toString(),
                        icon = Icons.Outlined.Event,
                        accent = ElectricBlue,
                        accentBg = ElectricBlueSoft,
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigate(AppScreen.TIMETABLE) }
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    DashboardStatCard(
                        title = if (state.overdueTasksCount > 0) "Pending (${state.overdueTasksCount} overdue)" else "Pending Tasks",
                        value = state.pendingTasksCount.toString(),
                        icon = Icons.Outlined.PendingActions,
                        accent = if (state.overdueTasksCount > 0) StatusError else StatusWarning,
                        accentBg = if (state.overdueTasksCount > 0) StatusErrorBg else StatusWarningBg,
                        modifier = Modifier.weight(1f).testTag("kpi_pending_tasks"),
                        onClick = { onNavigate(AppScreen.WORKSPACE) }
                    )
                    DashboardStatCard(
                        title = "Completed Tasks",
                        value = state.completedTasksCount.toString(),
                        icon = Icons.Outlined.TaskAlt,
                        accent = StatusSuccess,
                        accentBg = StatusSuccessBg,
                        modifier = Modifier.weight(1f).testTag("kpi_completed_tasks"),
                        onClick = { onNavigate(AppScreen.WORKSPACE) }
                    )
                }
            }
        }

        // Quick search feedback banner
        if (query.isNotEmpty()) {
            item {
                val matchingFaqs = state.faqs.count {
                    it.question.lowercase().contains(query) || it.answer.lowercase().contains(query)
                }
                val matchingRooms = state.rooms.count {
                    it.name.lowercase().contains(query) || it.building.lowercase().contains(query)
                }
                val matchingTasks = state.activeTasks.count { it.title.lowercase().contains(query) }
                SectionCard(
                    containerColor = ElectricBlueSoft,
                    borderColor = ElectricBlue.copy(alpha = 0.35f)
                ) {
                    Text(
                        text = "Quick Search: \"${state.globalSearchQuery}\"",
                        style = MaterialTheme.typography.titleSmall,
                        color = NavyPrimary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatusBadge("$matchingFaqs FAQs", CardWhite, ElectricBlue)
                        StatusBadge("$matchingRooms Rooms", CardWhite, StatusSuccess)
                        StatusBadge("$matchingTasks Tasks", CardWhite, NavyPrimary)
                    }
                }
            }
        }

        // Connected Workflow Quick Access Grid
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Connected Modules",
                    style = MaterialTheme.typography.titleLarge,
                    color = NavyPrimary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    QuickAccessTile(
                        title = "FAQ Hub",
                        cta = "Find Your Answers",
                        icon = Icons.Outlined.QuestionAnswer,
                        iconTint = ElectricBlue,
                        iconBg = ElectricBlueSoft,
                        modifier = Modifier.weight(1f).testTag("quick_faq"),
                        onClick = { onNavigate(AppScreen.FAQ_HUB) }
                    )
                    QuickAccessTile(
                        title = "Timetable Matcher",
                        cta = "Sync Your Schedule",
                        icon = Icons.Outlined.CalendarMonth,
                        iconTint = CyanDeepText,
                        iconBg = CyanSoft,
                        modifier = Modifier.weight(1f).testTag("quick_timetable"),
                        onClick = { onNavigate(AppScreen.TIMETABLE) }
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    QuickAccessTile(
                        title = "Classroom Finder",
                        cta = "Find Your Space",
                        icon = Icons.Outlined.MeetingRoom,
                        iconTint = StatusSuccess,
                        iconBg = StatusSuccessBg,
                        modifier = Modifier.weight(1f).testTag("quick_rooms"),
                        onClick = { onNavigate(AppScreen.CLASSROOM_FINDER) }
                    )
                    QuickAccessTile(
                        title = "Version Tracker",
                        cta = "Track Every Progress",
                        icon = Icons.Outlined.History,
                        iconTint = NavyPrimary,
                        iconBg = SurfaceMuted,
                        modifier = Modifier.weight(1f).testTag("quick_versions"),
                        onClick = { onNavigate(AppScreen.VERSION_TRACKER) }
                    )
                }
            }
        }

        // Active Group Project Card
        item {
            SectionCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("dashboard_project_card"),
                onClick = { onNavigate(AppScreen.WORKSPACE) }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        StatusBadge(
                            text = if (state.isPersonalMode) "My Study Space" else "Active Team Project",
                            backgroundColor = if (state.isPersonalMode) CyanSoft else ElectricBlueSoft,
                            textColor = if (state.isPersonalMode) CyanDeepText else ElectricBlue
                        )
                        if (!state.isPersonalMode && !state.activeProject.inviteCode.isNullOrBlank()) {
                            StatusBadge(
                                text = state.activeProject.inviteCode!!,
                                backgroundColor = SurfaceMuted,
                                textColor = NavyPrimary,
                                icon = Icons.Outlined.Key
                            )
                        }
                    }
                    Text(
                        text = "${(progressAnim * 100).toInt()}%",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = NavyPrimary
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = state.activeProject.name,
                    style = MaterialTheme.typography.headlineSmall,
                    color = NavyPrimary
                )
                Text(
                    text = state.activeProject.courseOrEvent,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted
                )
                Spacer(modifier = Modifier.height(10.dp))
                LinearProgressIndicator(
                    progress = { progressAnim },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(50)),
                    color = ElectricBlue,
                    trackColor = SurfaceMuted
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy((-8).dp)) {
                        state.teamMembers.take(4).forEach { m ->
                            UserAvatarCircle(name = m.name, size = 30.dp)
                        }
                    }
                    Text(
                        text = "${state.completedTasksCount} of ${state.activeTasks.size} tasks done",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }
        }

        // Upcoming Meeting Card with Room Bound badge + Log Meeting Outcome (V4+) shortcut
        item {
            val meeting = state.upcomingMeeting
            SectionCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("dashboard_upcoming_meeting_card"),
                containerColor = NavyPrimary,
                borderColor = NavySurface
            ) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    StatusBadge(
                        text = if (state.isPersonalMode) "Next Solo Study Session" else "Upcoming Meeting",
                        backgroundColor = CyanAccent.copy(alpha = 0.2f),
                        textColor = CyanAccent,
                        icon = Icons.Outlined.Schedule
                    )
                    if (meeting?.boundRoomName != null) {
                        StatusBadge(
                            text = "Room Bound",
                            backgroundColor = StatusSuccess.copy(alpha = 0.26f),
                            textColor = Color(0xFF6EE7B7),
                            icon = Icons.Outlined.MeetingRoom
                        )
                    } else {
                        StatusBadge(
                            text = "Room Unbooked",
                            backgroundColor = StatusWarning.copy(alpha = 0.25f),
                            textColor = Color(0xFFFCD34D)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = meeting?.title ?: if (state.isPersonalMode) "No solo study session yet" else "No meetings scheduled",
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CalendarToday,
                        contentDescription = null,
                        tint = CyanAccent,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = if (meeting != null) "${meeting.dayLabel}, ${meeting.timeLabel}" else "Tap to sync schedule",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.90f)
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.LocationOn,
                        contentDescription = null,
                        tint = if (meeting?.boundRoomName != null) Color(0xFF6EE7B7) else CyanAccent,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = meeting?.location ?: "Room not booked yet",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontWeight = if (meeting?.boundRoomName != null) FontWeight.SemiBold else FontWeight.Normal
                        ),
                        color = Color.White.copy(alpha = 0.86f)
                    )
                }

                if (meeting != null) {
                    Spacer(modifier = Modifier.height(14.dp))
                    Button(
                        onClick = { meetingToEnd = meeting },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("log_meeting_outcome_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CyanAccent,
                            contentColor = NavyPrimary
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.PostAdd,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (meeting.boundRoomId != null) {
                                "End Session & Release Room (V${state.nextVersionNumber})"
                            } else {
                                "Log Meeting Outcome (V${state.nextVersionNumber})"
                            },
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                    if (meeting.boundRoomName != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = {
                                waShareDraft = ShareService.roomCheckInMessage(
                                    projectName = state.activeProject.name,
                                    timeWindow = "${meeting.dayLabel}, ${meeting.timeLabel}",
                                    roomName = meeting.boundRoomName
                                )
                            },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, CyanAccent.copy(alpha = 0.55f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("dashboard_wa_share_room_button")
                        ) {
                            Icon(Icons.Outlined.Share, contentDescription = null, tint = CyanAccent, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Share Room to WhatsApp", color = Color.White)
                        }
                    } else {
                        Spacer(modifier = Modifier.height(6.dp))
                        TextButton(
                            onClick = { onNavigate(AppScreen.TIMETABLE) },
                            modifier = Modifier
                                .align(Alignment.CenterHorizontally)
                                .heightIn(min = 48.dp)
                        ) {
                            Text("Book a Room via Timetable", color = CyanAccent)
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = null,
                                tint = CyanAccent,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }

        // Today's Schedule — Reactive Update After Announcement
        item {
            SectionCard(modifier = Modifier.fillMaxWidth().testTag("dashboard_reactive_schedule_card")) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Today's Schedule", style = MaterialTheme.typography.titleMedium, color = NavyPrimary)
                    StatusBadge("This Week Only", StatusWarningBg, StatusWarning)
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Received a cancellation or makeup-class notice? Adjust $todayShort without changing your regular semester schedule.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            onAddException(
                                state.user.fullName,
                                todayShort,
                                13,
                                15,
                                "Class cancelled / free earlier today",
                                ExceptionType.CANCELLED
                            )
                        },
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, StatusSuccess),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("dashboard_mark_free_today")
                    ) {
                        Icon(Icons.Outlined.EventAvailable, contentDescription = null, tint = StatusSuccess, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Mark Free Today", color = NavyPrimary, maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = {
                            onAddException(
                                state.user.fullName,
                                todayShort,
                                15,
                                17,
                                "Makeup class (announcement)",
                                ExceptionType.EXTRA_BUSY
                            )
                        },
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, StatusWarning),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("dashboard_add_makeup_class")
                    ) {
                        Icon(Icons.Outlined.EventBusy, contentDescription = null, tint = StatusWarning, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Makeup Class", color = NavyPrimary, maxLines = 1)
                    }
                }
            }
        }

        // Weekly Academic Activity Overview Bar Chart
        item {
            SectionCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Weekly Academic Activity",
                            style = MaterialTheme.typography.titleLarge,
                            color = NavyPrimary
                        )
                        Text(
                            text = "Collaboration score · Mon–Sun",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMuted
                        )
                    }
                    StatusBadge(
                        text = "Peak: Wed",
                        backgroundColor = CyanSoft,
                        textColor = CyanDeepText
                    )
                }
                Spacer(modifier = Modifier.height(18.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(132.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.Bottom
                ) {
                    state.weeklyActivity.forEach { dayItem ->
                        val isPeak = dayItem.day == "Wed"
                        val barFraction = (dayItem.score / 100f).coerceIn(0.15f, 1f)
                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Bottom
                        ) {
                            Text(
                                text = "${dayItem.score}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isPeak) ElectricBlue else TextMuted,
                                fontWeight = if (isPeak) FontWeight.Bold else FontWeight.Normal
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Box(
                                modifier = Modifier
                                    .width(24.dp)
                                    .height((92 * barFraction).dp)
                                    .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp))
                                    .background(if (isPeak) CyanAccent else ElectricBlue.copy(alpha = 0.85f))
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = dayItem.day,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = if (isPeak) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (isPeak) NavyPrimary else TextSecondary
                            )
                        }
                    }
                }
            }
        }

        // Pending Tasks Preview with origin badges (From FAQ)
        item {
            SectionCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Pending Tasks",
                        style = MaterialTheme.typography.titleLarge,
                        color = NavyPrimary
                    )
                    TextButton(
                        onClick = { onNavigate(AppScreen.WORKSPACE) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("Open Workspace", color = ElectricBlue)
                    }
                }
                val previewTasks = state.activeTasks.take(5)
                previewTasks.forEachIndexed { idx, task ->
                    val isOverdue = task.isOverdue(state.todayIso)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onToggleTask(task.id) }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = task.completed,
                            onCheckedChange = { onToggleTask(task.id) },
                            colors = CheckboxDefaults.colors(
                                checkedColor = StatusSuccess,
                                uncheckedColor = if (isOverdue) StatusError else TextMuted
                            )
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = task.title,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    textDecoration = if (task.completed) TextDecoration.LineThrough else TextDecoration.None
                                ),
                                color = if (task.completed) TextMuted else NavyPrimary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "${task.assignee} · Due ${task.dueLabel}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isOverdue) StatusError else TextMuted
                                )
                                if (isOverdue) {
                                    StatusBadge(
                                        text = "Overdue",
                                        backgroundColor = StatusError,
                                        textColor = Color.White,
                                        icon = Icons.Outlined.WarningAmber
                                    )
                                }
                                if (task.originLabel != null) {
                                    StatusBadge(
                                        text = task.originLabel,
                                        backgroundColor = ElectricBlueSoft,
                                        textColor = ElectricBlue,
                                        icon = Icons.Outlined.Link
                                    )
                                }
                            }
                        }
                    }
                    if (idx < previewTasks.lastIndex) {
                        HorizontalDivider(color = SurfaceMuted)
                    }
                }
            }
        }

        // Recent Document Updates (synced with Version Tracker)
        item {
            val latest = state.latestVersion
            SectionCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("dashboard_latest_version_card"),
                onClick = { onNavigate(AppScreen.VERSION_TRACKER) }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (state.isPersonalMode) "Latest Personal Draft" else "Latest Document Version",
                        style = MaterialTheme.typography.titleLarge,
                        color = NavyPrimary
                    )
                    if (latest != null) {
                        val (bg, fg) = when (latest.status) {
                            VersionStatus.FINAL -> StatusSuccessBg to StatusSuccess
                            VersionStatus.READY_FOR_REVIEW -> ElectricBlueSoft to ElectricBlue
                            VersionStatus.IN_REVIEW -> StatusWarningBg to StatusWarning
                            VersionStatus.DRAFT -> SurfaceMuted to TextSecondary
                        }
                        StatusBadge(
                            text = "${latest.versionCode} · ${latest.status.label}",
                            backgroundColor = bg,
                            textColor = fg
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                if (latest != null) {
                    Text(
                        text = "${latest.contributor} · ${latest.timestamp}",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = ElectricBlue
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = latest.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        StatusBadge(
                            text = "Platform: ${latest.platform}",
                            backgroundColor = SurfaceMuted,
                            textColor = NavyPrimary,
                            icon = Icons.Outlined.Link
                        )
                        if (latest.originLabel != null) {
                            StatusBadge(
                                text = latest.originLabel,
                                backgroundColor = CyanSoft,
                                textColor = CyanDeepText,
                                icon = Icons.Outlined.AutoAwesome
                            )
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
    }

    if (showResetConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showResetConfirmDialog = false },
            title = { Text("Reset Demo Data?", color = NavyPrimary) },
            text = {
                Text("This clears locally saved tasks, room bookings, synced calendar blocks, and V4+ logs, restoring the default demo state.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onResetDemoData()
                        showResetConfirmDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = StatusError)
                ) { Text("Reset") }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirmDialog = false }) { Text("Cancel") }
            }
        )
    }

    meetingToEnd?.let { meeting ->
        val boundRoom = state.rooms.firstOrNull { it.id == meeting.boundRoomId }
        EndSessionDialog(
            room = boundRoom,
            nextVersionNumber = state.nextVersionNumber,
            isPersonalMode = state.isPersonalMode,
            onDismiss = { meetingToEnd = null },
            onConfirm = { summary, platform, link, status ->
                onEndSessionAndLog(meeting.boundRoomId, summary, platform, link, status)
                meetingToEnd = null
            }
        )
    }

    waShareDraft?.let { draft ->
        WhatsAppShareDialog(
            initialMessage = draft,
            contextTitle = "Share Room to WhatsApp",
            onDismiss = { waShareDraft = null },
            onToast = onToast
        )
    }
}

@Composable
private fun DashboardStatCard(
    title: String,
    value: String,
    icon: ImageVector,
    accent: Color,
    accentBg: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    SectionCard(
        modifier = modifier,
        onClick = onClick,
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(accentBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = accent,
                    modifier = Modifier.size(19.dp)
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 24.sp
                ),
                color = NavyPrimary
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium,
            color = TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun QuickAccessTile(
    title: String,
    cta: String,
    icon: ImageVector,
    iconTint: Color,
    iconBg: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    SectionCard(
        modifier = modifier,
        onClick = onClick,
        contentPadding = PaddingValues(14.dp)
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(iconBg),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = iconTint,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = NavyPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = cta,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = ElectricBlue,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
