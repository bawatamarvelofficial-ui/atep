package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.*
import com.example.ui.components.SectionCard
import com.example.ui.components.StatusBadge
import com.example.ui.components.TimetableInputDialog
import com.example.ui.components.UserAvatarCircle
import com.example.ui.components.WhatsAppShareDialog
import com.example.ui.theme.*

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TimetableMatcherScreen(
    state: CampusSyncUiState,
    bestOverlaps: List<OverlapSlot>,
    isMemberBusy: (String, String, Int, Int) -> Boolean,
    busyLabelForSlot: (String, CampusTimeBlock) -> List<String>,
    onToggleMember: (String) -> Unit,
    onToggleExcludeSoftBlocks: (Boolean) -> Unit,
    onSyncCalendarDemo: () -> Unit,
    onFindRoomForSlot: (String) -> Unit,
    onAddBlock: (member: String, day: String, start: Int, end: Int, title: String, isSelfStudy: Boolean) -> Unit,
    onAddException: (member: String, day: String, start: Int, end: Int, title: String, type: ExceptionType) -> Unit,
    onRemoveException: (String) -> Unit,
    onScheduleMeeting: (day: String, timeRange: String) -> Unit,
    onEndSessionAndLog: (roomId: String?, summary: String, platform: String, link: String, status: VersionStatus) -> Unit,
    onToggleManualSlot: (day: String, startHour: Int, endHour: Int) -> Unit,
    onApplyPreset: (SchedulePreset) -> Unit,
    onImportIcs: (fileName: String, rawIcs: String) -> Unit,
    onConfirmScheduleCurrent: () -> Unit,
    onOpenHelpGuide: () -> Unit = {},
    onToast: (String, Boolean) -> Unit
) {
    var manualViewOverride by remember { mutableStateOf<String?>(null) }
    var selectedDay by remember { mutableStateOf("Wed") }
    var showAddBlockModal by remember { mutableStateOf(false) }
    var showAddSoloStudyModal by remember { mutableStateOf(false) }
    var showExceptionModal by remember { mutableStateOf(false) }
    var exceptionDefaultType by remember { mutableStateOf(ExceptionType.CANCELLED) }
    var showInputOptionsModal by remember { mutableStateOf(false) }
    var waShareDraft by remember { mutableStateOf<String?>(null) }
    var meetingToEnd by remember { mutableStateOf<Meeting?>(null) }

    val topSlot = bestOverlaps.firstOrNull()
    val hasFullOverlap = bestOverlaps.any { it.availabilityPercent == 100 }
    val bestFitSlots = remember(bestOverlaps, hasFullOverlap) {
        if (!hasFullOverlap) bestOverlaps.filter { it.isBestFit }.take(4) else emptyList()
    }
    val members = state.teamMembers.map { it.name }.ifEmpty { listOf(state.user.fullName) }
    val personalBlocks = remember(state.schedules, state.user.fullName) {
        state.schedules.filter { it.memberName.equals(state.user.fullName, ignoreCase = true) }
    }
    val visibleBlocks = remember(state.excludeSoftBlocks) {
        if (state.excludeSoftBlocks) {
            SeedData.campusTimeBlocks.filterNot { it.isSoftBlock && !it.isLunchBreak }
        } else SeedData.campusTimeBlocks
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isCompactWidth = maxWidth < 600.dp
        val effectiveViewMode = manualViewOverride ?: if (isCompactWidth) "Daily" else "Weekly"

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(AppBackground),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (state.isPersonalMode) "Personal Study Timetable" else "Timetable Matcher",
                            style = MaterialTheme.typography.headlineMedium,
                            color = NavyPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        StatusBadge(
                            text = if (state.isPersonalMode) "Solo Mode" else "Team Mode",
                            backgroundColor = if (state.isPersonalMode) CyanSoft else ElectricBlueSoft,
                            textColor = if (state.isPersonalMode) CyanDeepText else ElectricBlue
                        )
                        IconButton(
                            onClick = onOpenHelpGuide,
                            modifier = Modifier.testTag("help_button_timetable")
                        ) {
                            Icon(
                                Icons.Outlined.HelpOutline,
                                contentDescription = "Help guide for Timetable Matcher",
                                tint = ElectricBlue
                            )
                        }
                    }
                    Text(
                        text = if (state.isPersonalMode) {
                            "Your own JIU classes & self-study blocks (${state.user.fullName} · ${state.user.majorBadge})."
                        } else {
                            "Best-fit fallback, protected break/evening blocks & reactive this-week updates."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                    // Differentiation Context Banner
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = ElectricBlueSoft,
                        border = BorderStroke(1.dp, ElectricBlue.copy(alpha = 0.25f)),
                        modifier = Modifier.fillMaxWidth().testTag("timetable_context_banner")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = ElectricBlue, modifier = Modifier.size(16.dp))
                            Text(
                                text = "Complements Google Calendar: finds overlapping team free slots, Best-Fit times, and links straight to available Union 201–205 & Main 211 rooms.",
                                style = MaterialTheme.typography.labelSmall,
                                color = NavyPrimary
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { showInputOptionsModal = true },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("open_timetable_input_modal"),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ElectricBlue,
                                contentColor = Color.White
                            )
                        ) {
                            Icon(Icons.Outlined.Tune, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Input / Import (3 Options)", maxLines = 1)
                        }
                        if (state.isPersonalMode) {
                            OutlinedButton(
                                onClick = { showAddSoloStudyModal = true },
                                modifier = Modifier.heightIn(min = 48.dp).testTag("add_solo_study_button"),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, NavyPrimary)
                            ) {
                                Icon(Icons.Outlined.Add, contentDescription = "Add solo study block", tint = NavyPrimary, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Solo Study", color = NavyPrimary)
                            }
                        } else {
                            OutlinedButton(
                                onClick = onSyncCalendarDemo,
                                enabled = !state.isSyncingCalendar,
                                modifier = Modifier.heightIn(min = 48.dp).testTag("sync_gcal_krs_button"),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, NavyPrimary)
                            ) {
                                if (state.isSyncingCalendar) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), color = NavyPrimary, strokeWidth = 2.dp)
                                } else {
                                    Icon(Icons.Outlined.Sync, contentDescription = "Demo Sync GCal / KRS", tint = NavyPrimary, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Demo Sync", color = NavyPrimary, maxLines = 1)
                                }
                            }
                        }
                    }

                    // 1-Tap Sudden Change Controls ("Mark Slot Free Today" / "Add Makeup Class")
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                exceptionDefaultType = ExceptionType.CANCELLED
                                showExceptionModal = true
                            },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("mark_slot_free_today_button"),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, StatusSuccess)
                        ) {
                            Icon(Icons.Outlined.EventAvailable, contentDescription = null, tint = StatusSuccess, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Mark Slot Free", color = NavyPrimary, maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = {
                                exceptionDefaultType = ExceptionType.EXTRA_BUSY
                                showExceptionModal = true
                            },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("add_makeup_class_button"),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, StatusWarning)
                        ) {
                            Icon(Icons.Outlined.EventBusy, contentDescription = null, tint = StatusWarning, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Makeup Class", color = NavyPrimary, maxLines = 1)
                        }
                    }
                    Text(
                        text = "Update After Announcement (This Week Only): Received a cancellation or makeup-class notice? Adjust just this week without changing your regular semester schedule.",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )

                    if (state.isPersonalMode) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { showAddBlockModal = true },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("add_personal_class_button"),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, BorderLight)
                            ) {
                                Icon(Icons.Outlined.School, contentDescription = null, tint = NavyPrimary, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Add JIU Class", color = NavyPrimary, maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = { onFindRoomForSlot(SeedData.OPTIMAL_SLOT_KEY) },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("find_solo_room_button"),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, ElectricBlue)
                            ) {
                                Icon(Icons.Outlined.MeetingRoom, contentDescription = null, tint = ElectricBlue, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Find Study Room", color = ElectricBlue, maxLines = 1)
                            }
                        }
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (state.lastIcsImportLabel != null) {
                            StatusBadge(
                                text = "Last imported: ${state.lastIcsImportLabel} (${state.lastIcsImportFileName ?: "schedule.ics"})",
                                backgroundColor = StatusSuccessBg,
                                textColor = StatusSuccess,
                                icon = Icons.Outlined.History
                            )
                        }
                        if (state.lastCalendarSyncLabel != null) {
                            StatusBadge(
                                text = "Demo Synced · ${state.lastCalendarSyncLabel}",
                                backgroundColor = ElectricBlueSoft,
                                textColor = ElectricBlue,
                                icon = Icons.Outlined.CloudDone
                            )
                        }
                    }
                }
            }

            if (state.isPersonalMode) {
                item {
                    SectionCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("My Weekly Classes & Self-Study", style = MaterialTheme.typography.titleMedium, color = NavyPrimary)
                            StatusBadge("${personalBlocks.size} blocks", CyanSoft, CyanDeepText)
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            SeedData.daysOfWeek.forEach { d ->
                                FilterChip(
                                    selected = selectedDay == d,
                                    onClick = { selectedDay = d },
                                    label = { Text(d) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = NavyPrimary,
                                        selectedLabelColor = Color.White
                                    ),
                                    modifier = Modifier.heightIn(min = 48.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        val dayBlocks = personalBlocks.filter { it.day == selectedDay }.sortedBy { it.startHour }
                        if (dayBlocks.isEmpty()) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = SurfaceMuted,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "No classes or self-study blocks on $selectedDay yet. Tap \"+ Solo Study\" to reserve quiet study time.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                dayBlocks.forEach { block ->
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (block.isSelfStudy) CyanSoft else ElectricBlueSoft,
                                        border = BorderStroke(
                                            1.dp,
                                            if (block.isSelfStudy) CyanAccent else ElectricBlue.copy(alpha = 0.25f)
                                        ),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(12.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(block.title, style = MaterialTheme.typography.titleSmall, color = NavyPrimary)
                                                Text(
                                                    "%02d:00 – %02d:00 WIB".format(block.startHour, block.endHour),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = TextSecondary
                                                )
                                            }
                                            StatusBadge(
                                                text = if (block.isSelfStudy) "Self-Study" else "JIU Class",
                                                backgroundColor = if (block.isSelfStudy) NavyPrimary else CardWhite,
                                                textColor = if (block.isSelfStudy) CyanAccent else ElectricBlue
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                // Protected / Soft-Block Hours Toggle & Members Filter (Team Mode)
                item {
                    SectionCard {
                        Text(
                            text = "Group Members (${state.activeMemberFilter.size} active)",
                            style = MaterialTheme.typography.titleMedium,
                            color = NavyPrimary
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            members.forEach { member ->
                                val active = member in state.activeMemberFilter
                                Surface(
                                    onClick = { onToggleMember(member) },
                                    modifier = Modifier.heightIn(min = 48.dp).testTag("member_toggle_${member.lowercase()}"),
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (active) NavyPrimary else SurfaceMuted,
                                    border = BorderStroke(1.dp, if (active) NavyPrimary else BorderLight)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        UserAvatarCircle(name = member, size = 24.dp)
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = member,
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                            color = if (active) Color.White else TextSecondary,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    Spacer(modifier = Modifier.height(10.dp))
                    // Schedule Freshness & Last-Minute Honesty Check
                    val staleMembers = members.filter { m ->
                        TimetableBridgeService.isStale(state.memberScheduleConfirmedAt[m], state.nowEpochMs)
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Schedule Freshness",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = NavyPrimary
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            members.forEach { member ->
                                val confirmedMs = state.memberScheduleConfirmedAt[member]
                                val isStale = TimetableBridgeService.isStale(confirmedMs, state.nowEpochMs)
                                val freshnessText = TimetableBridgeService.formatFreshnessLabel(confirmedMs, state.nowEpochMs)
                                StatusBadge(
                                    text = "$member · $freshnessText",
                                    backgroundColor = if (isStale) StatusWarningBg else StatusSuccessBg,
                                    textColor = if (isStale) StatusWarning else StatusSuccess,
                                    icon = if (isStale) Icons.Outlined.WarningAmber else Icons.Outlined.CheckCircle
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = onConfirmScheduleCurrent,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, StatusSuccess),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("confirm_schedule_current_button")
                            ) {
                                Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = StatusSuccess, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Confirm My Schedule Is Current", color = NavyPrimary, maxLines = 1)
                            }
                        }
                        if (staleMembers.isNotEmpty() || !hasFullOverlap) {
                            OutlinedButton(
                                onClick = {
                                    val recTime = topSlot?.let { "${it.day} ${it.formattedRange}" } ?: "Wed 13:00–14:40 WIB"
                                    waShareDraft = ShareService.timetableCheckMessage(
                                        projectName = state.activeProject.name,
                                        timeWindow = recTime,
                                        staleMembers = staleMembers
                                    )
                                },
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, StatusSuccess.copy(alpha = 0.7f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("wa_share_timetable_button")
                            ) {
                                Icon(Icons.Outlined.Share, contentDescription = null, tint = StatusSuccess, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Ask Team to Confirm on WhatsApp", color = StatusSuccess, maxLines = 1)
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    HorizontalDivider(color = SurfaceMuted)
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Exclude Break & Evening Hours",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = NavyPrimary
                            )
                            Text(
                                text = "Soft-blocks 12:00–13:00 (Lunch/Prayer) & after 18:00 WIB",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextMuted
                            )
                        }
                        Switch(
                            checked = state.excludeSoftBlocks,
                            onCheckedChange = onToggleExcludeSoftBlocks,
                            modifier = Modifier.testTag("exclude_soft_blocks_switch")
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StatusBadge("JIU Class Blocks", ElectricBlueSoft, ElectricBlue)
                        Row(
                            modifier = Modifier.background(SurfaceMuted, RoundedCornerShape(10.dp)).padding(3.dp)
                        ) {
                            listOf("Daily", "Weekly").forEach { mode ->
                                val selected = effectiveViewMode == mode
                                Surface(
                                    onClick = { manualViewOverride = mode },
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (selected) CardWhite else Color.Transparent,
                                    modifier = Modifier.heightIn(min = 48.dp).testTag("timetable_view_${mode.lowercase()}")
                                ) {
                                    Box(modifier = Modifier.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                                        Text(
                                            text = mode,
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = if (selected) NavyPrimary else TextSecondary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            }

            // Active One-Time Exceptions Banner
            if (!state.isPersonalMode && state.scheduleExceptions.isNotEmpty()) {
                item {
                    SectionCard(
                        containerColor = StatusWarningBg,
                        borderColor = StatusWarning.copy(alpha = 0.4f)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Outlined.EventNote, contentDescription = null, tint = StatusWarning, modifier = Modifier.size(18.dp))
                            Text(
                                text = "This Week's Exceptions (${state.scheduleExceptions.size})",
                                style = MaterialTheme.typography.titleSmall,
                                color = NavyPrimary
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            state.scheduleExceptions.forEach { ex ->
                                val isCancel = ex.type == ExceptionType.CANCELLED
                                InputChip(
                                    selected = false,
                                    onClick = { onRemoveException(ex.id) },
                                    label = {
                                        Text(
                                            text = "${ex.memberName} ${ex.day} ${"%02d".format(ex.startHour)}–${"%02d".format(ex.endHour)}: ${if (isCancel) "Cancelled" else "Extra"}",
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    },
                                    trailingIcon = {
                                        Icon(Icons.Outlined.Close, contentDescription = "Remove exception", modifier = Modifier.size(14.dp))
                                    },
                                    colors = InputChipDefaults.inputChipColors(containerColor = CardWhite),
                                    modifier = Modifier.heightIn(min = 48.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Optimal Recommended OR Best-Fit (Amber Fallback) Banner (Team Mode only)
            if (!state.isPersonalMode) {
            item {
                val recDay = topSlot?.day ?: "Wed"
                val recTime = topSlot?.formattedRange ?: "13:00–14:40 WIB"
                val recSlotKey = "$recDay $recTime"
                val recCount = topSlot?.freeMembers?.size ?: 0
                val totalSel = state.activeMemberFilter.size
                val isFallback = !hasFullOverlap
                val fullDay = when (recDay) {
                    "Mon" -> "Monday"
                    "Tue" -> "Tuesday"
                    "Wed" -> "Wednesday"
                    "Thu" -> "Thursday"
                    "Fri" -> "Friday"
                    else -> recDay
                }

                SectionCard(
                    containerColor = if (isFallback) Color(0xFFFFFBEB) else NavyPrimary,
                    borderColor = if (isFallback) StatusWarning else CyanAccent.copy(alpha = 0.55f),
                    modifier = Modifier.testTag(if (isFallback) "best_fit_banner" else "optimal_slot_banner")
                ) {
                    StatusBadge(
                        text = if (isFallback) {
                            "Best-Fit ($recCount/$totalSel Available)"
                        } else {
                            "Optimal JIU Session · 100% Free"
                        },
                        backgroundColor = if (isFallback) StatusWarning else CyanAccent.copy(alpha = 0.22f),
                        textColor = if (isFallback) Color.White else CyanAccent,
                        icon = if (isFallback) Icons.Outlined.Groups else Icons.Outlined.AutoAwesome
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "$fullDay, $recTime",
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (isFallback) NavyPrimary else Color.White
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    val detailText = if (isFallback && topSlot != null) {
                        val freeNames = topSlot.freeMembers.joinToString(" & ")
                        val busyNames = topSlot.busyMembers.joinToString(", ")
                        "$freeNames free; $busyNames has a class. Pick a Best-Fit slot so your team keeps moving!"
                    } else {
                        "All $recCount selected members are free (${state.activeMemberFilter.joinToString(", ")})."
                    }
                    Text(
                        text = detailText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (isFallback) TextSecondary else Color.White.copy(alpha = 0.85f)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    StatusBadge(
                        text = "Floor 2 Suggestion: Union 202 (204 busy)",
                        backgroundColor = if (isFallback) ElectricBlueSoft else ElectricBlue.copy(alpha = 0.35f),
                        textColor = if (isFallback) ElectricBlue else Color.White,
                        icon = Icons.Outlined.MeetingRoom
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Button(
                        onClick = { onFindRoomForSlot(recSlotKey) },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("find_room_for_slot_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isFallback) StatusWarning else CyanAccent,
                            contentColor = if (isFallback) Color.White else NavyPrimary
                        )
                    ) {
                        Icon(Icons.Outlined.MeetingRoom, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Find Room for This Slot", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = { onScheduleMeeting(recDay, recTime) },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("schedule_recommended_button"),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, if (isFallback) StatusWarning else CyanAccent.copy(alpha = 0.55f))
                    ) {
                        Icon(
                            Icons.Outlined.EventAvailable,
                            contentDescription = null,
                            tint = if (isFallback) StatusWarning else CyanAccent,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            "Schedule This Session",
                            color = if (isFallback) NavyPrimary else Color.White
                        )
                    }
                }
            }

            // Extra Best-Fit list when no 100% overlap exists
            if (bestFitSlots.isNotEmpty()) {
                item {
                    SectionCard {
                        Text(
                            text = "Alternative Best-Fit Slots",
                            style = MaterialTheme.typography.titleMedium,
                            color = NavyPrimary
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            bestFitSlots.forEach { slot ->
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = StatusWarningBg,
                                    border = BorderStroke(1.dp, StatusWarning.copy(alpha = 0.35f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onScheduleMeeting(slot.day, slot.formattedRange) }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "${slot.day} · ${slot.formattedRange}",
                                                style = MaterialTheme.typography.titleSmall,
                                                color = NavyPrimary
                                            )
                                            Text(
                                                text = "${slot.freeMembers.joinToString(" & ")} free; ${slot.busyMembers.joinToString(", ")} busy",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = TextSecondary
                                            )
                                        }
                                        StatusBadge(
                                            text = "${slot.freeMembers.size}/${slot.totalSelected}",
                                            backgroundColor = StatusWarning,
                                            textColor = Color.White
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // JIU Session Blocks Calendar
            item {
                SectionCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (effectiveViewMode == "Weekly") "Mon–Fri JIU Session Grid" else "$selectedDay Session List",
                            style = MaterialTheme.typography.titleMedium,
                            color = NavyPrimary
                        )
                        StatusBadge(
                            text = if (isCompactWidth && manualViewOverride == null) "Auto Mobile View" else "Free = Cyan",
                            backgroundColor = CyanSoft,
                            textColor = CyanDeepText
                        )
                    }

                    if (effectiveViewMode == "Daily") {
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            SeedData.daysOfWeek.forEach { d ->
                                FilterChip(
                                    selected = selectedDay == d,
                                    onClick = { selectedDay = d },
                                    label = { Text(d) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = NavyPrimary,
                                        selectedLabelColor = Color.White
                                    ),
                                    modifier = Modifier.heightIn(min = 48.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            visibleBlocks.forEach { blk ->
                                if (blk.isSoftBlock) {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = SurfaceMuted,
                                        border = BorderStroke(1.dp, BorderLight),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(blk.label, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = TextMuted)
                                            StatusBadge(
                                                text = blk.softBlockReason ?: "Soft Block",
                                                backgroundColor = CardWhite,
                                                textColor = TextMuted,
                                                icon = if (blk.isLunchBreak) Icons.Outlined.Restaurant else Icons.Outlined.NightsStay
                                            )
                                        }
                                    }
                                } else {
                                    val activeMembers = state.activeMemberFilter.toList()
                                    val busyCount = activeMembers.count { m ->
                                        isMemberBusy(m, selectedDay, blk.startMinutes, blk.endMinutes)
                                    }
                                    val freeCount = activeMembers.size - busyCount
                                    val pct = if (activeMembers.isEmpty()) 0 else (freeCount * 100) / activeMembers.size
                                    val busyDescriptions = busyLabelForSlot(selectedDay, blk)
                                    val rowColor = when {
                                        pct == 100 -> CyanAccent.copy(alpha = 0.45f)
                                        pct >= 50 && !hasFullOverlap -> StatusWarningBg
                                        pct >= 50 -> CyanSoft
                                        else -> SurfaceMuted
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = rowColor,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                if (pct >= 50) onScheduleMeeting(selectedDay, "${blk.label} WIB")
                                            }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column {
                                                Text(blk.label, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = NavyPrimary)
                                                if (pct == 100) Text("Tap to schedule", style = MaterialTheme.typography.labelSmall, color = CyanDeepText)
                                                else if (pct >= 50 && !hasFullOverlap) Text("Best-Fit", style = MaterialTheme.typography.labelSmall, color = StatusWarning)
                                            }
                                            Text(
                                                text = if (busyDescriptions.isEmpty()) "All free"
                                                else busyDescriptions.joinToString(" · "),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = if (busyDescriptions.isEmpty()) NavyPrimary else TextSecondary,
                                                modifier = Modifier.weight(1f).padding(horizontal = 10.dp)
                                            )
                                            StatusBadge(
                                                text = "$freeCount/${activeMembers.size}",
                                                backgroundColor = if (pct == 100) NavyPrimary else CardWhite,
                                                textColor = if (pct == 100) CyanAccent else if (pct >= 50 && !hasFullOverlap) StatusWarning else TextSecondary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
                            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Box(modifier = Modifier.width(86.dp))
                                    SeedData.daysOfWeek.forEach { day ->
                                        Box(modifier = Modifier.width(64.dp), contentAlignment = Alignment.Center) {
                                            Text(
                                                text = day,
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                color = if (day == "Wed") ElectricBlue else NavyPrimary
                                            )
                                        }
                                    }
                                }
                                visibleBlocks.forEach { blk ->
                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = blk.label,
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = if (blk.isSoftBlock) TextMuted else TextSecondary,
                                            modifier = Modifier.width(86.dp)
                                        )
                                        if (blk.isSoftBlock) {
                                            Box(
                                                modifier = Modifier
                                                    .width(336.dp)
                                                    .height(30.dp)
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .background(SurfaceMuted),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = "${blk.softBlockReason ?: "Soft Block"} — Not Recommended",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = TextMuted
                                                )
                                            }
                                        } else {
                                            SeedData.daysOfWeek.forEach { day ->
                                                val activeMembers = state.activeMemberFilter.toList()
                                                val freeCount = activeMembers.count { m ->
                                                    !isMemberBusy(m, day, blk.startMinutes, blk.endMinutes)
                                                }
                                                val pct = if (activeMembers.isEmpty()) 0 else (freeCount * 100) / activeMembers.size
                                                val cellColor = when {
                                                    pct == 100 -> CyanAccent
                                                    pct >= 50 && !hasFullOverlap -> StatusWarningBg
                                                    pct >= 50 -> CyanSoft
                                                    else -> SurfaceMuted
                                                }
                                                Box(
                                                    modifier = Modifier
                                                        .width(64.dp)
                                                        .height(34.dp)
                                                        .clip(RoundedCornerShape(6.dp))
                                                        .background(cellColor)
                                                        .clickable {
                                                            if (pct >= 50) onScheduleMeeting(day, "${blk.label} WIB")
                                                        },
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Text(
                                                        text = if (pct == 100) "100%" else if (pct > 0) "$freeCount/${activeMembers.size}" else "Busy",
                                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                                        color = when {
                                                            pct == 100 -> NavyPrimary
                                                            pct >= 50 && !hasFullOverlap -> StatusWarning
                                                            pct >= 50 -> CyanDeepText
                                                            else -> TextMuted
                                                        },
                                                        textAlign = TextAlign.Center
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        LegendDot(CyanAccent, "100% Free")
                        LegendDot(StatusWarningBg, "Best-Fit")
                        LegendDot(CyanSoft, "Partial")
                        LegendDot(SurfaceMuted, "Soft Block / Busy")
                    }
                }
            }
            } // end if (!state.isPersonalMode)

            // Scheduled Meetings scoped to active project
            item {
                SectionCard {
                    Text(
                        text = "${state.activeProject.name} Meetings (${state.activeMeetings.size})",
                        style = MaterialTheme.typography.titleMedium,
                        color = NavyPrimary
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    if (state.activeMeetings.isEmpty()) {
                        Text(
                            text = "No meetings scheduled for this project yet. Tap any green or best-fit slot above.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMuted
                        )
                    }
                    state.activeMeetings.forEachIndexed { idx, meeting ->
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(meeting.title, style = MaterialTheme.typography.titleSmall, color = NavyPrimary)
                                    Text("${meeting.dayLabel}, ${meeting.timeLabel}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                    Text(meeting.location, style = MaterialTheme.typography.labelSmall, color = if (meeting.boundRoomName != null) StatusSuccess else TextMuted)
                                }
                                StatusBadge(
                                    text = if (meeting.boundRoomName != null) "Room Bound" else "${meeting.attendees.size} ppl",
                                    backgroundColor = if (meeting.boundRoomName != null) StatusSuccessBg else ElectricBlueSoft,
                                    textColor = if (meeting.boundRoomName != null) StatusSuccess else ElectricBlue
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { meetingToEnd = meeting },
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, ElectricBlue),
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                ) {
                                    Icon(Icons.Outlined.Logout, contentDescription = null, modifier = Modifier.size(16.dp), tint = ElectricBlue)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("End & Log V${state.nextVersionNumber}", color = ElectricBlue, maxLines = 1)
                                }
                                OutlinedButton(
                                    onClick = {
                                        val roomText = meeting.boundRoomName ?: meeting.location
                                        waShareDraft = ShareService.roomCheckInMessage(
                                            projectName = state.activeProject.name,
                                            timeWindow = "${meeting.dayLabel}, ${meeting.timeLabel}",
                                            roomName = roomText
                                        )
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, StatusSuccess),
                                    modifier = Modifier.heightIn(min = 48.dp).testTag("wa_share_meeting_${meeting.id}")
                                ) {
                                    Icon(Icons.Outlined.Share, contentDescription = "Share meeting on WhatsApp", modifier = Modifier.size(16.dp), tint = StatusSuccess)
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("WhatsApp", color = StatusSuccess, maxLines = 1)
                                }
                            }
                        }
                        if (idx < state.activeMeetings.lastIndex) HorizontalDivider(color = SurfaceMuted)
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }

    if (showAddBlockModal) {
        AddScheduleBlockDialog(
            members = if (state.isPersonalMode) listOf(state.user.fullName) else members,
            defaultMember = state.user.fullName,
            dialogTitle = "Add Recurring Class Block",
            titleLabel = "Class / Event Title *",
            onDismiss = { showAddBlockModal = false },
            onSave = { m, d, s, e, t ->
                onAddBlock(m, d, s, e, t, false)
                showAddBlockModal = false
            }
        )
    }

    if (showAddSoloStudyModal) {
        AddScheduleBlockDialog(
            members = listOf(state.user.fullName),
            defaultMember = state.user.fullName,
            dialogTitle = "Add Solo Study Block",
            titleLabel = "Study Focus (e.g., ERD Revision) *",
            onDismiss = { showAddSoloStudyModal = false },
            onSave = { m, d, s, e, t ->
                onAddBlock(m, d, s, e, t, true)
                showAddSoloStudyModal = false
            }
        )
    }

    if (showExceptionModal) {
        AddExceptionDialog(
            members = members,
            defaultMember = state.user.fullName,
            initialType = exceptionDefaultType,
            onDismiss = { showExceptionModal = false },
            onSave = { m, d, s, e, t, type ->
                onAddException(m, d, s, e, t, type)
                showExceptionModal = false
            }
        )
    }

    if (showInputOptionsModal) {
        TimetableInputDialog(
            state = state,
            onToggleManualSlot = onToggleManualSlot,
            onApplyPreset = onApplyPreset,
            onImportIcs = onImportIcs,
            onToast = onToast,
            onDismiss = { showInputOptionsModal = false }
        )
    }

    waShareDraft?.let { draft ->
        WhatsAppShareDialog(
            initialMessage = draft,
            contextTitle = "Share to WhatsApp",
            onDismiss = { waShareDraft = null },
            onToast = { msg -> onToast(msg, false) }
        )
    }

    if (meetingToEnd != null) {
        val boundRoom = state.rooms.find { it.id == meetingToEnd!!.boundRoomId }
        EndSessionDialog(
            room = boundRoom,
            nextVersionNumber = state.nextVersionNumber,
            isPersonalMode = state.isPersonalMode,
            onDismiss = { meetingToEnd = null },
            onConfirm = { summary, platform, link, status ->
                onEndSessionAndLog(boundRoom?.id, summary, platform, link, status)
                meetingToEnd = null
            }
        )
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Box(modifier = Modifier.size(12.dp).clip(RoundedCornerShape(3.dp)).background(color))
        Text(label, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddScheduleBlockDialog(
    members: List<String>,
    defaultMember: String,
    dialogTitle: String,
    titleLabel: String,
    onDismiss: () -> Unit,
    onSave: (String, String, Int, Int, String) -> Unit
) {
    var member by remember { mutableStateOf(defaultMember) }
    var day by remember { mutableStateOf("Wed") }
    var startHour by remember { mutableStateOf(13) }
    var endHour by remember { mutableStateOf(15) }
    var title by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(dialogTitle, color = NavyPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (members.size > 1) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        members.forEach { m ->
                            FilterChip(selected = member == m, onClick = { member = m }, label = { Text(m) })
                        }
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SeedData.daysOfWeek.forEach { d ->
                        FilterChip(selected = day == d, onClick = { day = d }, label = { Text(d) })
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Start: %02d:00".format(startHour), style = MaterialTheme.typography.labelSmall)
                        Slider(
                            value = startHour.toFloat(),
                            onValueChange = {
                                startHour = it.toInt()
                                if (endHour <= startHour) endHour = (startHour + 1).coerceAtMost(20)
                            },
                            valueRange = 8f..19f,
                            steps = 10
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("End: %02d:00".format(endHour), style = MaterialTheme.typography.labelSmall)
                        Slider(
                            value = endHour.toFloat(),
                            onValueChange = { endHour = it.toInt().coerceAtLeast(startHour + 1) },
                            valueRange = 9f..20f,
                            steps = 10
                        )
                    }
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it; errorMsg = null },
                    label = { Text(titleLabel) },
                    isError = errorMsg != null,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (errorMsg != null) {
                    Text(errorMsg!!, style = MaterialTheme.typography.bodySmall, color = StatusError)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.isBlank()) errorMsg = "Please enter a class or event title."
                    else onSave(member, day, startHour, endHour, title)
                },
                colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary)
            ) { Text("Add Block") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddExceptionDialog(
    members: List<String>,
    defaultMember: String = members.firstOrNull() ?: "Laura",
    initialType: ExceptionType = ExceptionType.CANCELLED,
    onDismiss: () -> Unit,
    onSave: (String, String, Int, Int, String, ExceptionType) -> Unit
) {
    var member by remember { mutableStateOf(defaultMember) }
    var day by remember { mutableStateOf("Wed") }
    var type by remember(initialType) { mutableStateOf(initialType) }
    var startHour by remember { mutableStateOf(13) }
    var endHour by remember { mutableStateOf(15) }
    var title by remember(initialType) {
        mutableStateOf(
            if (initialType == ExceptionType.CANCELLED) "Class cancelled today (lecturer notice)"
            else "Makeup Class Session"
        )
    }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Update After Announcement (This Week Only)", color = NavyPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Received a cancellation or makeup-class notice from a lecturer? Adjust just this week without changing your regular semester schedule.",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ExceptionType.entries.forEach { t ->
                        FilterChip(
                            selected = type == t,
                            onClick = {
                                type = t
                                title = if (t == ExceptionType.CANCELLED) "Class cancelled today (lecturer notice)" else "Makeup Class Session"
                            },
                            label = {
                                Text(if (t == ExceptionType.CANCELLED) "Mark Free Today" else "Makeup Class")
                            },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    members.forEach { m ->
                        FilterChip(selected = member == m, onClick = { member = m }, label = { Text(m) })
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SeedData.daysOfWeek.forEach { d ->
                        FilterChip(selected = day == d, onClick = { day = d }, label = { Text(d) })
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Start: %02d:00".format(startHour), style = MaterialTheme.typography.labelSmall)
                        Slider(
                            value = startHour.toFloat(),
                            onValueChange = {
                                startHour = it.toInt()
                                if (endHour <= startHour) endHour = (startHour + 1).coerceAtMost(20)
                            },
                            valueRange = 8f..19f,
                            steps = 10
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("End: %02d:00".format(endHour), style = MaterialTheme.typography.labelSmall)
                        Slider(
                            value = endHour.toFloat(),
                            onValueChange = { endHour = it.toInt().coerceAtLeast(startHour + 1) },
                            valueRange = 9f..20f,
                            steps = 10
                        )
                    }
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it; errorMsg = null },
                    label = { Text("Reason *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (errorMsg != null) Text(errorMsg!!, style = MaterialTheme.typography.bodySmall, color = StatusError)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.isBlank()) errorMsg = "Please enter a brief reason."
                    else onSave(member, day, startHour, endHour, title, type)
                },
                colors = ButtonDefaults.buttonColors(containerColor = StatusWarning)
            ) { Text("Apply This Week") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
