package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.data.*
import com.example.ui.components.PrimaryNavyButton
import com.example.ui.components.SectionCard
import com.example.ui.components.StatusBadge
import com.example.ui.components.UserAvatarCircle
import com.example.ui.components.safeOpenLink
import com.example.ui.theme.*

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProjectWorkspaceScreen(
    state: CampusSyncUiState,
    onSelectProject: (String) -> Unit,
    onCreateProject: (name: String, courseOrEvent: String, description: String) -> Unit,
    onToggleTask: (String) -> Unit,
    onAddTask: (title: String, assignee: String, dueLabel: String, dueDateIso: String, priority: TaskPriority) -> Unit,
    onAddTaskComment: (taskId: String, text: String) -> Unit,
    onPostAnnouncement: (String) -> Unit,
    onAddTeammateByNim: (name: String, studentId: String, isLeader: Boolean, fallbackIntakeYear: Int) -> Unit,
    onRemoveTeammate: (TeamMember) -> Unit,
    onToggleTeammateRole: (TeamMember) -> Unit,
    onEndSessionAndLog: (roomId: String?, summary: String, platform: String, link: String, status: VersionStatus) -> Unit,
    onNavigate: (AppScreen) -> Unit,
    onLinkFallback: (String) -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val tabs = listOf("Overview", "Tasks", "Schedule", "Members", "Documents", "Versions")
    var activeTab by remember { mutableStateOf("Overview") }
    var announcementDraft by remember { mutableStateOf("") }
    var announcementError by remember { mutableStateOf<String?>(null) }
    var showInviteDialog by remember { mutableStateOf(false) }
    var showAddTaskDialog by remember { mutableStateOf(false) }
    var showProjectDropdown by remember { mutableStateOf(false) }
    var showCreateProjectDialog by remember { mutableStateOf(false) }
    var meetingToEnd by remember { mutableStateOf<Meeting?>(null) }
    var selectedBatchFilter by remember { mutableStateOf<Int?>(null) }
    val expandedTasks = remember { mutableStateMapOf<String, Boolean>() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AppBackground)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(CardWhite)
                .padding(top = 14.dp, start = 16.dp, end = 16.dp, bottom = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    StatusBadge(
                        text = if (state.isPersonalMode) "Personal Space" else "Team Workspace",
                        backgroundColor = if (state.isPersonalMode) CyanSoft else ElectricBlueSoft,
                        textColor = if (state.isPersonalMode) CyanDeepText else ElectricBlue,
                        icon = if (state.isPersonalMode) Icons.Outlined.Person else Icons.Outlined.Groups
                    )
                    if (!state.isPersonalMode && !state.activeProject.inviteCode.isNullOrBlank()) {
                        val code = state.activeProject.inviteCode!!
                        Surface(
                            onClick = {
                                clipboard.setText(AnnotatedString(code))
                                onLinkFallback("Copied invite code: $code")
                            },
                            shape = RoundedCornerShape(8.dp),
                            color = SurfaceMuted,
                            border = BorderStroke(1.dp, BorderLight),
                            modifier = Modifier.minimumInteractiveComponentSize().testTag("workspace_copy_invite_code")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Outlined.ContentCopy, contentDescription = "Copy invite code", tint = ElectricBlue, modifier = Modifier.size(13.dp))
                                Text(code, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = NavyPrimary)
                            }
                        }
                    }
                }
                if (state.overdueTasksCount > 0) {
                    StatusBadge(
                        text = "${state.overdueTasksCount} Overdue",
                        backgroundColor = StatusErrorBg,
                        textColor = StatusError,
                        icon = Icons.Outlined.WarningAmber
                    )
                }
            }

            // Dual-Mode Workspace Switcher Dropdown (Personal vs Team Workspaces)
            Box {
                Surface(
                    onClick = { showProjectDropdown = true },
                    shape = RoundedCornerShape(12.dp),
                    color = SurfaceMuted,
                    border = BorderStroke(1.dp, BorderLight),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .testTag("workspace_project_switcher")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = state.activeProject.name,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = NavyPrimary
                            )
                            Text(
                                text = state.activeProject.courseOrEvent,
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }
                        Icon(Icons.Outlined.UnfoldMore, contentDescription = "Switch workspace", tint = NavyPrimary)
                    }
                }
                DropdownMenu(
                    expanded = showProjectDropdown,
                    onDismissRequest = { showProjectDropdown = false }
                ) {
                    val personalProjects = state.projects.filter { it.isPersonal }
                    val teamProjects = state.projects.filter { !it.isPersonal }
                    if (personalProjects.isNotEmpty()) {
                        Text(
                            "PERSONAL SPACE",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = TextMuted,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                        )
                        personalProjects.forEach { proj ->
                            DropdownMenuItem(
                                text = {
                                    Column {
                                        Text(
                                            text = proj.name,
                                            fontWeight = if (proj.id == state.activeProject.id) FontWeight.Bold else FontWeight.Normal,
                                            color = NavyPrimary
                                        )
                                        Text("Private solo study", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                                    }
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
                                    showProjectDropdown = false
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
                    teamProjects.forEach { proj ->
                        DropdownMenuItem(
                            text = {
                                Column {
                                    Text(
                                        text = proj.name,
                                        fontWeight = if (proj.id == state.activeProject.id) FontWeight.Bold else FontWeight.Normal,
                                        color = NavyPrimary
                                    )
                                    Text(
                                        "${proj.courseOrEvent} · ${proj.members.size} members",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextMuted
                                    )
                                }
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
                                showProjectDropdown = false
                            }
                        )
                    }
                    HorizontalDivider()
                    DropdownMenuItem(
                        text = { Text("+ Create Team / Group Project", color = ElectricBlue, fontWeight = FontWeight.Bold) },
                        leadingIcon = { Icon(Icons.Outlined.GroupAdd, contentDescription = null, tint = ElectricBlue) },
                        onClick = {
                            showProjectDropdown = false
                            showCreateProjectDialog = true
                        }
                    )
                }
            }

            OutlinedButton(
                onClick = { showCreateProjectDialog = true },
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, ElectricBlue),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("workspace_create_team_button")
            ) {
                Icon(Icons.Outlined.GroupAdd, contentDescription = null, tint = ElectricBlue, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("+ Create Team / Group Project", color = ElectricBlue, fontWeight = FontWeight.SemiBold)
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                tabs.forEach { tab ->
                    val selected = activeTab == tab
                    FilterChip(
                        selected = selected,
                        onClick = { activeTab = tab },
                        label = { Text(tab) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = NavyPrimary,
                            selectedLabelColor = Color.White,
                            containerColor = SurfaceMuted
                        ),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("workspace_tab_${tab.lowercase()}")
                    )
                }
            }
        }
        HorizontalDivider(color = BorderLight)

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (activeTab) {
                "Overview" -> {
                    item {
                        SectionCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Completion Progress", style = MaterialTheme.typography.titleMedium, color = NavyPrimary)
                                Text("${(state.projectProgress * 100).toInt()}%", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = ElectricBlue)
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            LinearProgressIndicator(
                                progress = { state.projectProgress },
                                modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50)),
                                color = ElectricBlue,
                                trackColor = SurfaceMuted
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                "${state.completedTasksCount} done · ${state.pendingTasksCount} pending · ${state.overdueTasksCount} overdue · Latest ${state.latestVersion?.versionCode ?: "V1"}",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }

                    item {
                        SectionCard {
                            Text("Post Announcement", style = MaterialTheme.typography.titleMedium, color = NavyPrimary)
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedTextField(
                                value = announcementDraft,
                                onValueChange = { announcementDraft = it; announcementError = null },
                                placeholder = { Text("Share an update for ${state.activeProject.name}...") },
                                isError = announcementError != null,
                                minLines = 2,
                                modifier = Modifier.fillMaxWidth().testTag("announcement_input"),
                                shape = RoundedCornerShape(12.dp)
                            )
                            if (announcementError != null) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(announcementError!!, style = MaterialTheme.typography.bodySmall, color = StatusError)
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            PrimaryNavyButton(
                                text = "Post Update",
                                icon = Icons.Outlined.Send,
                                onClick = {
                                    if (announcementDraft.isBlank()) announcementError = "Please write an update before posting."
                                    else {
                                        onPostAnnouncement(announcementDraft)
                                        announcementDraft = ""
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                                testTag = "post_announcement_button"
                            )
                        }
                    }

                    items(state.activeAnnouncements, key = { it.id }) { ann ->
                        SectionCard {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                UserAvatarCircle(name = ann.author, size = 30.dp)
                                Column {
                                    Text(ann.author, style = MaterialTheme.typography.titleSmall, color = NavyPrimary)
                                    Text(ann.timestamp, style = MaterialTheme.typography.labelSmall, color = TextMuted)
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(ann.message, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                        }
                    }
                }

                "Tasks" -> {
                    item {
                        PrimaryNavyButton(
                            text = "Add Task",
                            icon = Icons.Outlined.AddTask,
                            onClick = { showAddTaskDialog = true },
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "workspace_add_task_button"
                        )
                    }
                    items(state.activeTasks, key = { it.id }) { task ->
                        val isOverdue = task.isOverdue(state.todayIso)
                        val isExpanded = expandedTasks[task.id] == true
                        var commentDraft by remember(task.id) { mutableStateOf("") }

                        val (prioBg, prioFg) = when (task.priority) {
                            TaskPriority.HIGH -> StatusErrorBg to StatusError
                            TaskPriority.MEDIUM -> StatusWarningBg to StatusWarning
                            TaskPriority.LOW -> ElectricBlueSoft to ElectricBlue
                        }

                        SectionCard(
                            borderColor = if (isOverdue) StatusError.copy(alpha = 0.5f) else BorderLight,
                            contentPadding = PaddingValues(12.dp)
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { expandedTasks[task.id] = !isExpanded },
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(
                                        checked = task.completed,
                                        onCheckedChange = { onToggleTask(task.id) },
                                        colors = CheckboxDefaults.colors(checkedColor = StatusSuccess)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = task.title,
                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                textDecoration = if (task.completed) TextDecoration.LineThrough else TextDecoration.None,
                                                fontWeight = FontWeight.Medium
                                            ),
                                            color = if (task.completed) TextMuted else NavyPrimary
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Text(
                                                text = "${task.assignee} · Due ${task.dueLabel}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (isOverdue) StatusError else TextMuted
                                            )
                                            StatusBadge(task.priority.label, prioBg, prioFg)
                                            if (isOverdue) {
                                                StatusBadge("Overdue", StatusError, Color.White, icon = Icons.Outlined.WarningAmber)
                                            }
                                            if (task.originLabel != null) {
                                                StatusBadge(task.originLabel, ElectricBlueSoft, ElectricBlue, icon = Icons.Outlined.Link)
                                            }
                                        }
                                    }
                                    IconButton(
                                        onClick = { expandedTasks[task.id] = !isExpanded },
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Icon(
                                            if (isExpanded) Icons.Outlined.ExpandLess else Icons.Outlined.ChatBubbleOutline,
                                            contentDescription = "Task comments",
                                            tint = if (task.comments.isNotEmpty()) ElectricBlue else TextMuted,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }

                                AnimatedVisibility(visible = isExpanded) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 12.dp, end = 8.dp, top = 8.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        HorizontalDivider(color = SurfaceMuted)
                                        Text(
                                            text = "Task Discussion (${task.comments.size})",
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                            color = NavyPrimary
                                        )
                                        task.comments.forEach { c ->
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = SurfaceMuted,
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Column(modifier = Modifier.padding(8.dp)) {
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.SpaceBetween
                                                    ) {
                                                        Text(c.author, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = NavyPrimary)
                                                        Text(c.timestamp, style = MaterialTheme.typography.labelSmall, color = TextMuted)
                                                    }
                                                    Text(c.text, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                                }
                                            }
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            OutlinedTextField(
                                                value = commentDraft,
                                                onValueChange = { commentDraft = it },
                                                placeholder = { Text("Quick comment for teammates...") },
                                                singleLine = true,
                                                shape = RoundedCornerShape(10.dp),
                                                modifier = Modifier.weight(1f)
                                            )
                                            IconButton(
                                                onClick = {
                                                    if (commentDraft.isNotBlank()) {
                                                        onAddTaskComment(task.id, commentDraft)
                                                        commentDraft = ""
                                                    }
                                                },
                                                modifier = Modifier.minimumInteractiveComponentSize()
                                            ) {
                                                Icon(Icons.Outlined.Send, contentDescription = "Send task comment", tint = ElectricBlue)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                "Schedule" -> {
                    item {
                        PrimaryNavyButton(
                            text = "Open Timetable Matcher",
                            icon = Icons.Outlined.CalendarMonth,
                            onClick = { onNavigate(AppScreen.TIMETABLE) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    items(state.activeMeetings, key = { it.id }) { m ->
                        SectionCard {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                StatusBadge("${m.dayLabel}, ${m.timeLabel}", CyanSoft, CyanDeepText)
                                if (m.boundRoomName != null) {
                                    StatusBadge("Room Bound", StatusSuccessBg, StatusSuccess, icon = Icons.Outlined.MeetingRoom)
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(m.title, style = MaterialTheme.typography.titleMedium, color = NavyPrimary)
                            Text(m.location, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedButton(
                                onClick = { meetingToEnd = m },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Outlined.PostAdd, contentDescription = null, modifier = Modifier.size(16.dp), tint = ElectricBlue)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("End Session & Release Room (V${state.nextVersionNumber})", color = ElectricBlue)
                            }
                        }
                    }
                }

                "Members" -> {
                    if (state.isPersonalMode) {
                        item {
                            SectionCard(
                                containerColor = CyanSoft,
                                borderColor = CyanAccent
                            ) {
                                Text("Private Personal Space", style = MaterialTheme.typography.titleMedium, color = NavyPrimary)
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    "Only you (${state.user.fullName} · ${state.user.majorBadge}) can see this study space. Create a Team Workspace to collaborate with JIU classmates across any major (01–07).",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = NavyPrimary
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                PrimaryNavyButton(
                                    text = "+ Create Team / Group Project",
                                    icon = Icons.Outlined.GroupAdd,
                                    onClick = { showCreateProjectDialog = true },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    } else {
                        if (!state.activeProject.inviteCode.isNullOrBlank()) {
                            val code = state.activeProject.inviteCode!!
                            item {
                                SectionCard(
                                    containerColor = ElectricBlueSoft,
                                    borderColor = ElectricBlue.copy(alpha = 0.3f)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("Team Invite Code", style = MaterialTheme.typography.labelMedium, color = ElectricBlue)
                                            Text(
                                                text = code,
                                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                                                color = NavyPrimary
                                            )
                                            Text("Share with JIU classmates (simulated)", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                        }
                                        Button(
                                            onClick = {
                                                clipboard.setText(AnnotatedString(code))
                                                onLinkFallback("Copied invite code: $code")
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary),
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        ) {
                                            Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Copy")
                                        }
                                    }
                                }
                            }
                        }
                        item {
                            PrimaryNavyButton(
                                text = "Add / Invite Teammate by NIM",
                                icon = Icons.Outlined.PersonAdd,
                                onClick = { showInviteDialog = true },
                                modifier = Modifier.fillMaxWidth(),
                                testTag = "invite_member_button"
                            )
                        }
                    }
                    val availableBatches = state.teamMembers.map { it.intakeYear }.distinct().sorted()
                    if (!state.isPersonalMode && availableBatches.size > 1) {
                        item {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                FilterChip(
                                    selected = selectedBatchFilter == null,
                                    onClick = { selectedBatchFilter = null },
                                    label = { Text("All (${state.teamMembers.size})") },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                )
                                availableBatches.forEach { yr ->
                                    val count = state.teamMembers.count { it.intakeYear == yr }
                                    FilterChip(
                                        selected = selectedBatchFilter == yr,
                                        onClick = { selectedBatchFilter = if (selectedBatchFilter == yr) null else yr },
                                        label = { Text("${JiuIntakeRegistry.shortBadge(yr)} ($count)") },
                                        modifier = Modifier.heightIn(min = 48.dp).testTag("member_batch_filter_$yr")
                                    )
                                }
                            }
                        }
                    }
                    val displayedMembers = if (selectedBatchFilter == null) state.teamMembers else state.teamMembers.filter { it.intakeYear == selectedBatchFilter }
                    items(displayedMembers, key = { it.studentId.ifBlank { it.email } + it.name }) { member ->
                        SectionCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                UserAvatarCircle(name = member.name, size = 42.dp)
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(member.name, style = MaterialTheme.typography.titleMedium, color = NavyPrimary)
                                        StatusBadge(member.majorAndBatchBadge, ElectricBlueSoft, ElectricBlue)
                                        if (member.isLeader) {
                                            StatusBadge("Leader", NavyPrimary, CyanAccent)
                                        }
                                    }
                                    Text(
                                        text = if (member.studentId.isNotBlank()) "NIM ${member.studentId} · ${member.majorName} · Angkatan ${member.intakeYear}" else member.role,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary
                                    )
                                    Text(member.email, style = MaterialTheme.typography.labelSmall, color = TextMuted)
                                }
                            }
                            if (!state.isPersonalMode) {
                                Spacer(modifier = Modifier.height(8.dp))
                                HorizontalDivider(color = SurfaceMuted)
                                Spacer(modifier = Modifier.height(6.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    OutlinedButton(
                                        onClick = { onToggleTeammateRole(member) },
                                        shape = RoundedCornerShape(8.dp),
                                        border = BorderStroke(1.dp, BorderLight),
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    ) {
                                        Icon(Icons.Outlined.AdminPanelSettings, contentDescription = null, modifier = Modifier.size(16.dp), tint = ElectricBlue)
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(if (member.isLeader) "Set Member" else "Make Leader", color = NavyPrimary)
                                    }
                                    if (state.teamMembers.size > 1) {
                                        IconButton(
                                            onClick = { onRemoveTeammate(member) },
                                            modifier = Modifier.testTag("remove_member_${member.name.lowercase()}")
                                        ) {
                                            Icon(Icons.Outlined.PersonRemove, contentDescription = "Remove ${member.name}", tint = StatusError)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                "Documents" -> {
                    items(state.activeDocuments, key = { it.id }) { doc ->
                        SectionCard(
                            onClick = {
                                safeOpenLink(context, doc.link) {
                                    onLinkFallback("Preview link: ${doc.link}")
                                }
                            }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(doc.title, style = MaterialTheme.typography.titleMedium, color = NavyPrimary)
                                    Text("${doc.platform} · ${doc.owner} · ${doc.updatedAt}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                }
                                Icon(Icons.Outlined.OpenInNew, contentDescription = "Open document", tint = ElectricBlue)
                            }
                        }
                    }
                }

                "Versions" -> {
                    item {
                        PrimaryNavyButton(
                            text = "Open Full Version Tracker",
                            icon = Icons.Outlined.History,
                            onClick = { onNavigate(AppScreen.VERSION_TRACKER) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    items(state.activeVersions.sortedByDescending { it.versionNumber }, key = { it.id }) { v ->
                        SectionCard {
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text("${v.versionCode} · ${v.contributor}", style = MaterialTheme.typography.titleMedium, color = NavyPrimary)
                                StatusBadge(
                                    v.status.label,
                                    if (v.status == VersionStatus.FINAL) StatusSuccessBg else ElectricBlueSoft,
                                    if (v.status == VersionStatus.FINAL) StatusSuccess else ElectricBlue
                                )
                                StatusBadge(
                                    if (state.isPersonalMode) "Personal Draft" else "${v.approvals.size}/2 Approvals",
                                    SurfaceMuted,
                                    NavyPrimary
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(v.description, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                            Text("${v.timestamp} · ${v.platform}", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }

    if (showCreateProjectDialog) {
        CreateProjectDialog(
            onDismiss = { showCreateProjectDialog = false },
            onCreate = { name, course, desc ->
                onCreateProject(name, course, desc)
                showCreateProjectDialog = false
            }
        )
    }

    if (showInviteDialog) {
        AddTeammateByNimDialog(
            teamName = state.activeProject.name,
            intakeYears = state.intakeYears,
            onDismiss = { showInviteDialog = false },
            onAdd = { name, studentId, isLeader, fallbackYear ->
                onAddTeammateByNim(name, studentId, isLeader, fallbackYear)
                showInviteDialog = false
            }
        )
    }

    if (showAddTaskDialog) {
        var title by remember { mutableStateOf("") }
        var assignee by remember { mutableStateOf(state.user.fullName) }
        var dueLabel by remember { mutableStateOf("28 Dec") }
        var dueDateIso by remember { mutableStateOf("2026-12-28") }
        var priority by remember { mutableStateOf(TaskPriority.MEDIUM) }
        var errorMsg by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { showAddTaskDialog = false },
            title = { Text("Add Task (${state.activeProject.name})", color = NavyPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it; errorMsg = null },
                        label = { Text("Task Title *") },
                        isError = errorMsg != null,
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("Priority", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TaskPriority.entries.forEach { p ->
                            FilterChip(selected = priority == p, onClick = { priority = p }, label = { Text(p.label) })
                        }
                    }
                    Text("Assignee", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        state.teamMembers.take(3).forEach { m ->
                            FilterChip(selected = assignee == m.name, onClick = { assignee = m.name }, label = { Text(m.name) })
                        }
                    }
                    Text("Due Date Quick Pick", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(
                            "20 Dec (Overdue)" to ("20 Dec" to "2026-12-20"),
                            "28 Dec" to ("28 Dec" to "2026-12-28"),
                            "05 Jan" to ("05 Jan" to "2027-01-05")
                        ).forEach { (chipLabel, pair) ->
                            FilterChip(
                                selected = dueDateIso == pair.second,
                                onClick = { dueLabel = pair.first; dueDateIso = pair.second },
                                label = { Text(chipLabel) }
                            )
                        }
                    }
                    if (errorMsg != null) Text(errorMsg!!, style = MaterialTheme.typography.bodySmall, color = StatusError)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (title.isBlank()) errorMsg = "Please enter a task title."
                        else {
                            onAddTask(title, assignee, dueLabel, dueDateIso, priority)
                            showAddTaskDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary)
                ) { Text("Add Task") }
            },
            dismissButton = { TextButton(onClick = { showAddTaskDialog = false }) { Text("Cancel") } }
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
}

@Composable
fun CreateProjectDialog(
    onDismiss: () -> Unit,
    onCreate: (name: String, courseOrEvent: String, description: String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var course by remember { mutableStateOf("") }
    var desc by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create New Project", color = NavyPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; errorMsg = null },
                    label = { Text("Project Name *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = course,
                    onValueChange = { course = it },
                    label = { Text("Course or Event (e.g., HCI Lab)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = desc,
                    onValueChange = { desc = it },
                    label = { Text("Short Description") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                if (errorMsg != null) Text(errorMsg!!, style = MaterialTheme.typography.bodySmall, color = StatusError)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isBlank()) errorMsg = "Please enter a team / project name."
                    else onCreate(name, course, desc)
                },
                colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary)
            ) { Text("Create Team") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddTeammateByNimDialog(
    teamName: String,
    intakeYears: List<IntakeYearRecord>,
    onDismiss: () -> Unit,
    onAdd: (name: String, studentId: String, isLeader: Boolean, fallbackIntakeYear: Int) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var studentId by remember { mutableStateOf("") }
    var isLeader by remember { mutableStateOf(false) }
    var fallbackYear by remember(intakeYears) {
        mutableStateOf(intakeYears.firstOrNull { it.year == 2025 }?.year ?: intakeYears.firstOrNull()?.year ?: 2025)
    }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val parsedNim = remember(studentId, intakeYears) { JiuIntakeRegistry.parseNim(studentId, intakeYears) }

    LaunchedEffect(parsedNim.intakeYear) {
        if (parsedNim.intakeYear != null && intakeYears.any { it.year == parsedNim.intakeYear }) {
            fallbackYear = parsedNim.intakeYear
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Teammate by NIM", color = NavyPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Invite any JIU student ([MM][YYYY][NNN]) into $teamName. Both Major (01–07) and Intake Year are auto-detected.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; errorMsg = null },
                    label = { Text("Full Name *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("invite_nim_name_input")
                )
                OutlinedTextField(
                    value = studentId,
                    onValueChange = { studentId = it.filter { ch -> ch.isDigit() }; errorMsg = null },
                    label = { Text("JIU NIM (e.g., 052024003) *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("invite_nim_id_input")
                )
                if (parsedNim.summaryLabel != null) {
                    StatusBadge(
                        text = parsedNim.summaryLabel!!,
                        backgroundColor = StatusSuccessBg,
                        textColor = StatusSuccess,
                        icon = Icons.Outlined.Verified
                    )
                } else if (studentId.length >= 2) {
                    StatusBadge(
                        text = "Unknown prefix (use 01–07)",
                        backgroundColor = StatusWarningBg,
                        textColor = StatusWarning
                    )
                }
                if (parsedNim.intakeYear == null) {
                    Text("Intake Year (Angkatan)", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        intakeYears.sortedBy { it.year }.forEach { yr ->
                            FilterChip(
                                selected = fallbackYear == yr.year,
                                onClick = { fallbackYear = yr.year },
                                label = { Text(yr.year.toString()) },
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Assign as Team Leader", style = MaterialTheme.typography.labelLarge, color = NavyPrimary)
                        Text("Leaders can help manage the group.", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                    }
                    Switch(checked = isLeader, onCheckedChange = { isLeader = it })
                }
                if (errorMsg != null) {
                    Text(errorMsg!!, style = MaterialTheme.typography.bodySmall, color = StatusError)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    when {
                        name.isBlank() -> errorMsg = "Please enter the teammate's name."
                        studentId.length < 2 -> errorMsg = "Please enter a valid JIU NIM starting with 01–07."
                        parsedNim.major == null -> errorMsg = "NIM prefix must match a JIU major (01–07)."
                        else -> onAdd(name.trim(), studentId.trim(), isLeader, parsedNim.intakeYear ?: fallbackYear)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary)
            ) { Text("Add Teammate") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
