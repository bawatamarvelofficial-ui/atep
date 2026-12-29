package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AlertScope
import com.example.data.CampusRoom
import com.example.data.CampusSyncUiState
import com.example.data.RoomStatus
import com.example.data.SeedData
import com.example.data.ShareService
import com.example.data.VersionStatus
import com.example.ui.components.AlertSettingsDialog
import com.example.ui.components.ClassroomAlertsControlCard
import com.example.ui.components.PrimaryNavyButton
import com.example.ui.components.SectionCard
import com.example.ui.components.StatusBadge
import com.example.ui.components.WhatsAppShareDialog
import com.example.ui.components.rememberNotificationPermissionRequester
import com.example.ui.theme.*
import kotlin.math.max

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ClassroomFinderScreen(
    state: CampusSyncUiState,
    onCheckInRoom: (
        roomId: String,
        groupName: String,
        endTimeLabel: String,
        durationMinutes: Int,
        slotLabel: String?,
        checkInMode: String,
        openToShare: Boolean,
        startTimeLabel: String?,
        startEpochMs: Long?,
        endEpochMs: Long?,
        reasonLabel: String?
    ) -> Unit,
    onReportStatus: (roomId: String, actuallyEmpty: Boolean) -> Unit,
    onReportOrFlag: (roomId: String, note: String) -> Unit,
    onEndSessionEarly: (roomId: String) -> Unit,
    onEndSession: (roomId: String, summary: String, platform: String, link: String, status: VersionStatus) -> Unit,
    onFindAlternative: (CampusRoom) -> CampusRoom?,
    onClearSlotFilter: () -> Unit,
    onNotificationPermissionResult: (Boolean) -> Unit,
    onTogglePhoneAlerts: (Boolean) -> Unit,
    onAlertScopeChange: (AlertScope) -> Unit,
    onToggleWatchRoom: (String) -> Unit,
    onSendTestNotification: () -> Unit,
    onOpenDeviceNotificationSettings: () -> Unit,
    onOpenHelpGuide: () -> Unit = {},
    onToast: (String) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedBuilding by remember { mutableStateOf("All Buildings") }
    var minCapacity by remember { mutableStateOf(0) }
    var selectedFacilities by remember { mutableStateOf(setOf<String>()) }

    var roomToCheckIn by remember { mutableStateOf<CampusRoom?>(null) }
    var roomToReport by remember { mutableStateOf<CampusRoom?>(null) }
    var waShareDraft by remember { mutableStateOf<String?>(null) }
    var roomToEndSession by remember { mutableStateOf<CampusRoom?>(null) }
    var conflictRoom by remember { mutableStateOf<CampusRoom?>(null) }
    var showAlertSettings by remember { mutableStateOf(false) }

    val requestNotificationPermission = rememberNotificationPermissionRequester(onNotificationPermissionResult)

    val activeSlot = state.activeRoomSlotFilter
    val featuredRoom = remember(state.rooms, state.highlightedRoomId) {
        state.rooms.firstOrNull { it.id == state.highlightedRoomId }
            ?: state.rooms.firstOrNull { it.isFeatured }
            ?: state.rooms.firstOrNull()
    }

    val filteredRooms = remember(state.rooms, searchQuery, selectedBuilding, minCapacity, selectedFacilities, activeSlot) {
        state.rooms.filter { room ->
            val q = searchQuery.trim().lowercase()
            val qOk = q.isEmpty() || room.name.lowercase().contains(q) || room.building.lowercase().contains(q) || room.floor.lowercase().contains(q)
            val bOk = selectedBuilding == "All Buildings" || room.building == selectedBuilding
            val cOk = room.capacity >= minCapacity
            val fOk = selectedFacilities.all { it in room.facilities }
            val slotOk = activeSlot == null || room.availableSlots.contains(activeSlot) || room.boundSlotLabel == activeSlot
            qOk && bOk && cOk && fOk && slotOk
        }
    }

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
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Smart Classroom Finder",
                        style = MaterialTheme.typography.headlineMedium,
                        color = NavyPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = onOpenHelpGuide,
                        modifier = Modifier.testTag("help_button_rooms")
                    ) {
                        Icon(
                            Icons.Outlined.HelpOutline,
                            contentDescription = "Help guide for Classroom Finder",
                            tint = ElectricBlue
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = StatusWarningBg,
                    border = BorderStroke(1.dp, StatusWarning.copy(alpha = 0.4f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Outlined.Info, contentDescription = null, tint = StatusWarning, modifier = Modifier.size(18.dp))
                        Text(
                            text = "Simulated Availability Data (Prototype) · Live Check-In & Auto-Expiry active",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = NavyPrimary
                        )
                    }
                }

                if (activeSlot != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = CyanSoft,
                        border = BorderStroke(1.5.dp, ElectricBlue),
                        modifier = Modifier.fillMaxWidth().testTag("active_slot_filter_banner")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Outlined.EventAvailable, contentDescription = null, tint = ElectricBlue, modifier = Modifier.size(18.dp))
                                Column {
                                    Text("Filtered from JIU Timetable", style = MaterialTheme.typography.labelSmall, color = CyanDeepText)
                                    Text(activeSlot, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = NavyPrimary)
                                }
                            }
                            TextButton(onClick = onClearSlotFilter, modifier = Modifier.heightIn(min = 48.dp)) {
                                Text("Clear", color = ElectricBlue)
                            }
                        }
                    }
                }
                ClassroomAlertsControlCard(
                    permissionStatus = state.alertPermissionStatus,
                    phoneAlertsEnabled = state.phoneAlertsEnabled,
                    alertScope = state.alertScope,
                    watchedCount = state.watchedRoomIds.size,
                    onRequestPermission = requestNotificationPermission,
                    onToggleEnabled = onTogglePhoneAlerts,
                    onScopeChange = onAlertScopeChange,
                    onSendTest = onSendTestNotification,
                    onOpenDeviceSettings = onOpenDeviceNotificationSettings,
                    showScopeInline = false,
                    onOpenAlertSettings = { showAlertSettings = true },
                    modifier = Modifier.testTag("classroom_alerts_banner")
                )
            }
        }

        // Featured Recommended Room Card (with Smart Conflict Resolution if occupied!)
        if (featuredRoom != null) {
            item {
                val alt = if (featuredRoom.status != RoomStatus.AVAILABLE) onFindAlternative(featuredRoom) else null
                SectionCard(
                    containerColor = CardWhite,
                    borderColor = if (featuredRoom.status == RoomStatus.AVAILABLE) CyanAccent else StatusWarning.copy(alpha = 0.65f),
                    contentPadding = PaddingValues(0.dp)
                ) {
                    Box(modifier = Modifier.fillMaxWidth().height(148.dp)) {
                        Image(
                            painter = painterResource(id = R.drawable.img_study_room_b204_1797944427977),
                            contentDescription = "JIU ${featuredRoom.name}",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(modifier = Modifier.align(Alignment.TopStart).padding(12.dp)) {
                            StatusBadge(
                                text = "Featured JIU Room",
                                backgroundColor = NavyPrimary,
                                textColor = CyanAccent,
                                icon = Icons.Outlined.Star
                            )
                        }
                        Box(modifier = Modifier.align(Alignment.TopEnd).padding(12.dp)) {
                            RoomStatusBadge(featuredRoom.status, featuredRoom.statusSource, featuredRoom.verifiedByAdmin)
                        }
                    }

                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = featuredRoom.name,
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                            color = NavyPrimary
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            InfoIconText(Icons.Outlined.Layers, featuredRoom.floor)
                            InfoIconText(Icons.Outlined.Groups, featuredRoom.capacityLabel)
                            InfoIconText(Icons.Outlined.Schedule, "Until ${featuredRoom.availableUntil}")
                        }
                        LiveRoomMetaRow(featuredRoom, state.nowEpochMs)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            featuredRoom.facilities.forEach { fac ->
                                StatusBadge(fac, SurfaceMuted, TextSecondary)
                            }
                        }

                        // Smart Conflict Resolution Inline Alert when occupied
                        if (featuredRoom.status != RoomStatus.AVAILABLE && alt != null) {
                            ConflictResolutionBanner(
                                occupiedRoom = featuredRoom,
                                alternativeRoom = alt,
                                onSwitch = { roomToCheckIn = alt }
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            val isFeaturedOwner = featuredRoom.checkedInOwnerName != null &&
                                featuredRoom.checkedInOwnerName == state.user.fullName
                            if (featuredRoom.status == RoomStatus.AVAILABLE) {
                                PrimaryNavyButton(
                                    text = "Check In",
                                    icon = Icons.Outlined.Login,
                                    onClick = { roomToCheckIn = featuredRoom },
                                    modifier = Modifier.weight(1f),
                                    testTag = "checkin_featured_room"
                                )
                            } else if (isFeaturedOwner) {
                                Button(
                                    onClick = { roomToEndSession = featuredRoom },
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("end_session_featured_room"),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = ElectricBlue,
                                        contentColor = Color.White
                                    )
                                ) {
                                    Icon(Icons.Outlined.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("End & Log V${state.nextVersionNumber}", maxLines = 1)
                                }
                            } else {
                                OutlinedButton(
                                    onClick = { conflictRoom = featuredRoom },
                                    enabled = false,
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("locked_featured_room"),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(Icons.Outlined.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Check In Locked", maxLines = 1)
                                }
                            }
                            OutlinedButton(
                                onClick = { onToggleWatchRoom(featuredRoom.id) },
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(
                                    1.dp,
                                    if (featuredRoom.id in state.watchedRoomIds) ElectricBlue else BorderLight
                                ),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = if (featuredRoom.id in state.watchedRoomIds) ElectricBlueSoft else CardWhite
                                ),
                                modifier = Modifier.heightIn(min = 48.dp).testTag("watch_featured_room")
                            ) {
                                Icon(
                                    if (featuredRoom.id in state.watchedRoomIds) Icons.Outlined.NotificationsActive else Icons.Outlined.NotificationsNone,
                                    contentDescription = if (featuredRoom.id in state.watchedRoomIds) "Watching room" else "Notify me",
                                    tint = if (featuredRoom.id in state.watchedRoomIds) ElectricBlue else NavyPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            OutlinedButton(
                                onClick = { roomToReport = featuredRoom },
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, BorderLight),
                                modifier = Modifier.heightIn(min = 48.dp).testTag("report_featured_room")
                            ) {
                                Icon(Icons.Outlined.Flag, contentDescription = "Report Status", tint = NavyPrimary, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }

        // Filters
        item {
            SectionCard {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search Union 201–205 or Main 211...") },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("room_search_input")
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text("Building", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("All Buildings", "Union Building", "Main Building").forEach { bldg ->
                        FilterChip(
                            selected = selectedBuilding == bldg,
                            onClick = { selectedBuilding = bldg },
                            label = { Text(bldg) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = NavyPrimary,
                                selectedLabelColor = Color.White
                            ),
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text("Minimum Capacity", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(0 to "Any", 8 to "8+", 10 to "10+", 15 to "15+").forEach { (cap, label) ->
                        FilterChip(
                            selected = minCapacity == cap,
                            onClick = { minCapacity = cap },
                            label = { Text(label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ElectricBlue,
                                selectedLabelColor = Color.White
                            ),
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text("Facilities", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SeedData.allFacilities.forEach { fac ->
                        val selected = fac in selectedFacilities
                        FilterChip(
                            selected = selected,
                            onClick = {
                                selectedFacilities = if (selected) selectedFacilities - fac else selectedFacilities + fac
                            },
                            label = { Text(fac) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }
            }
        }

        // All Real JIU Classrooms
        item {
            Text(
                text = "JIU Classrooms (${filteredRooms.size})",
                style = MaterialTheme.typography.titleLarge,
                color = NavyPrimary
            )
        }

        items(filteredRooms, key = { it.id }) { room ->
            val alt = if (room.status != RoomStatus.AVAILABLE) onFindAlternative(room) else null
            val lastReportAt = state.roomReportCooldowns[room.id] ?: 0L
            val cooldownLeftMs = (5L * 60L * 1000L - (state.nowEpochMs - lastReportAt)).coerceAtLeast(0L)
            val isOwner = room.checkedInOwnerName != null && room.checkedInOwnerName == state.user.fullName
            RoomCardItem(
                room = room,
                nowEpochMs = state.nowEpochMs,
                nextVersionNumber = state.nextVersionNumber,
                alternativeRoom = alt,
                isHighlighted = activeSlot != null && state.highlightedRoomId == room.id,
                isWatched = room.id in state.watchedRoomIds,
                isSessionOwner = isOwner,
                cooldownLeftMs = cooldownLeftMs,
                onToggleWatch = { onToggleWatchRoom(room.id) },
                onCheckInClick = {
                    if (room.status == RoomStatus.AVAILABLE) roomToCheckIn = room
                    else conflictRoom = room
                },
                onSwitchAlternative = { target -> roomToCheckIn = target },
                onEndSessionEarly = { onEndSessionEarly(room.id) },
                onEndSessionClick = { roomToEndSession = room },
                onReportClick = { roomToReport = room },
                onShareWhatsApp = {
                    val rangeText = listOfNotNull(
                        room.startTimeLabel?.removeSuffix(" WIB"),
                        room.endTimeLabel ?: room.checkedInUntilLabel
                    ).joinToString("–").ifBlank { activeSlot ?: SeedData.OPTIMAL_SLOT_KEY }
                    waShareDraft = ShareService.roomCheckInMessage(
                        projectName = room.checkedInGroup ?: state.activeProject.name,
                        timeWindow = rangeText,
                        roomName = room.name
                    )
                }
            )
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
    }

    if (roomToCheckIn != null) {
        CheckInRoomDialog(
            room = roomToCheckIn!!,
            state = state,
            slotLabel = activeSlot ?: SeedData.OPTIMAL_SLOT_KEY,
            onDismiss = { roomToCheckIn = null },
            onToast = onToast,
            onConfirm = { groupName, startLabel, endLabel, startMs, endMs, durationMins, slot, mode, openToShare, reason ->
                val checkedRoom = roomToCheckIn!!
                onCheckInRoom(
                    checkedRoom.id, groupName, endLabel, durationMins, slot, mode, openToShare,
                    startLabel, startMs, endMs, reason
                )
                waShareDraft = ShareService.roomCheckInMessage(
                    projectName = groupName.ifBlank { state.activeProject.name },
                    timeWindow = "${startLabel.removeSuffix(" WIB")}–$endLabel",
                    roomName = checkedRoom.name
                )
                roomToCheckIn = null
            }
        )
    }

    if (roomToReport != null) {
        val target = roomToReport!!
        val isAdminLocked = target.statusSource == "ADMIN" && target.status != RoomStatus.AVAILABLE
        val lastAt = state.roomReportCooldowns[target.id] ?: 0L
        val cooldownLeftMs = (5L * 60L * 1000L - (state.nowEpochMs - lastAt)).coerceAtLeast(0L)
        ReportStatusDialog(
            room = target,
            isAdminLocked = isAdminLocked,
            cooldownLeftMs = cooldownLeftMs,
            onDismiss = { roomToReport = null },
            onReportAvailableOrOccupied = { actuallyEmpty ->
                onReportStatus(target.id, actuallyEmpty)
                roomToReport = null
            },
            onFlagWithNote = { note ->
                onReportOrFlag(target.id, note)
                roomToReport = null
            }
        )
    }

    if (roomToEndSession != null) {
        EndSessionDialog(
            room = roomToEndSession!!,
            nextVersionNumber = state.nextVersionNumber,
            isPersonalMode = state.isPersonalMode,
            onDismiss = { roomToEndSession = null },
            onConfirm = { summary, platform, link, status ->
                onEndSession(roomToEndSession!!.id, summary, platform, link, status)
                roomToEndSession = null
            }
        )
    }

    if (conflictRoom != null) {
        val alt = onFindAlternative(conflictRoom!!)
        AlertDialog(
            onDismissRequest = { conflictRoom = null },
            title = { Text("Room Currently Occupied", color = NavyPrimary) },
            text = {
                Text(
                    if (alt != null) {
                        "${conflictRoom!!.name} is currently occupied. ${alt.name} (same floor, ${alt.floor}) is available until ${alt.availableUntil}. Switch to ${alt.name.substringAfter("– ").trim()}?"
                    } else {
                        "${conflictRoom!!.name} is currently occupied and no other rooms are free right now."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            },
            confirmButton = {
                if (alt != null) {
                    Button(
                        onClick = {
                            conflictRoom = null
                            roomToCheckIn = alt
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue)
                    ) {
                        Text("Switch to ${alt.name.substringAfter("– ").trim()}")
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { conflictRoom = null }) { Text("Close") }
            }
        )
    }

    if (showAlertSettings) {
        AlertSettingsDialog(
            permissionStatus = state.alertPermissionStatus,
            alertScope = state.alertScope,
            watchedCount = state.watchedRoomIds.size,
            onScopeChange = onAlertScopeChange,
            onSendTest = onSendTestNotification,
            onOpenDeviceSettings = onOpenDeviceNotificationSettings,
            onDismiss = { showAlertSettings = false }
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ConflictResolutionBanner(
    occupiedRoom: CampusRoom,
    alternativeRoom: CampusRoom,
    onSwitch: () -> Unit
) {
    val shortOcc = occupiedRoom.name.substringAfter("– ").trim()
    val shortAlt = alternativeRoom.name.substringAfter("– ").trim()
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = StatusWarningBg,
        border = BorderStroke(1.dp, StatusWarning.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth().testTag("conflict_banner_${occupiedRoom.id}")
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Outlined.WarningAmber, contentDescription = null, tint = StatusWarning, modifier = Modifier.size(18.dp))
                Text("Smart Conflict Suggestion", style = MaterialTheme.typography.labelLarge, color = NavyPrimary)
            }
            Text(
                text = "$shortOcc is currently occupied. $shortAlt (same floor, ${alternativeRoom.floor}) is available until ${alternativeRoom.availableUntil}.",
                style = MaterialTheme.typography.bodySmall,
                color = NavyPrimary
            )
            OutlinedButton(
                onClick = onSwitch,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, ElectricBlue),
                colors = ButtonDefaults.outlinedButtonColors(containerColor = CardWhite),
                modifier = Modifier.heightIn(min = 48.dp).testTag("switch_alt_${occupiedRoom.id}")
            ) {
                Icon(Icons.Outlined.SwapHoriz, contentDescription = null, tint = ElectricBlue, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Switch to $shortAlt", color = ElectricBlue)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LiveRoomMetaRow(room: CampusRoom, nowEpochMs: Long) {
    val wibFormat = remember {
        java.text.SimpleDateFormat("HH:mm", java.util.Locale.US).apply {
            timeZone = java.util.TimeZone.getTimeZone("Asia/Jakarta")
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        if (room.status == RoomStatus.AVAILABLE) {
            val verifyText = if (room.verifiedByAdmin) {
                val ts = room.lastReportedEpochMs?.let { " (${wibFormat.format(java.util.Date(it))} WIB)" } ?: ""
                "Available · Verified by Admin$ts"
            } else {
                "Available · No active report (verify on arrival)"
            }
            StatusBadge(
                text = verifyText,
                backgroundColor = if (room.verifiedByAdmin) StatusSuccessBg else SurfaceMuted,
                textColor = if (room.verifiedByAdmin) StatusSuccess else TextSecondary,
                icon = if (room.verifiedByAdmin) Icons.Outlined.Verified else Icons.Outlined.Info
            )
        } else {
            val range = if (!room.startTimeLabel.isNullOrBlank() || !room.endTimeLabel.isNullOrBlank() || !room.checkedInUntilLabel.isNullOrBlank()) {
                "${room.startTimeLabel?.removeSuffix(" WIB") ?: "--:--"}–${room.endTimeLabel ?: room.checkedInUntilLabel ?: "--:--"}"
            } else null
            val timingLabel = when {
                room.startEpochMs != null && room.startEpochMs > nowEpochMs ->
                    "Starts at ${room.startTimeLabel ?: wibFormat.format(java.util.Date(room.startEpochMs)) + " WIB"}"
                room.checkedInUntilEpochMs != null -> {
                    val minsLeft = max(0L, (room.checkedInUntilEpochMs - nowEpochMs) / 60000L)
                    "Ends in $minsLeft min"
                }
                else -> null
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (range != null || timingLabel != null) {
                    StatusBadge(
                        text = listOfNotNull(range, timingLabel).joinToString(" · "),
                        backgroundColor = when (room.status) {
                            RoomStatus.RESERVED -> StatusWarningBg
                            RoomStatus.MAINTENANCE -> Color(0xFFECEFF1)
                            else -> StatusErrorBg
                        },
                        textColor = when (room.status) {
                            RoomStatus.RESERVED -> StatusWarning
                            RoomStatus.MAINTENANCE -> Color(0xFF37474F)
                            else -> StatusError
                        },
                        icon = Icons.Outlined.Timer
                    )
                }
                if (room.checkInMode == "SOLO" && room.status == RoomStatus.OCCUPIED) {
                    StatusBadge(
                        text = "Solo Study",
                        backgroundColor = ElectricBlueSoft,
                        textColor = ElectricBlue,
                        icon = Icons.Outlined.Person
                    )
                }
                if (room.openToShare && room.status == RoomStatus.OCCUPIED) {
                    StatusBadge(
                        text = "Open to Share",
                        backgroundColor = StatusSuccessBg,
                        textColor = StatusSuccess,
                        icon = Icons.Outlined.Diversity3
                    )
                }
                if (!room.reportedEmptyBy.isNullOrBlank()) {
                    StatusBadge(
                        text = "Reported seems empty · ${room.reportedEmptyBy}",
                        backgroundColor = StatusWarningBg,
                        textColor = StatusWarning,
                        icon = Icons.Outlined.ReportProblem
                    )
                }
            }

            val holderLine = when {
                room.status == RoomStatus.RESERVED || room.status == RoomStatus.MAINTENANCE ->
                    "Official · ${room.reasonLabel ?: room.statusNote ?: "Campus Staff"}"
                room.statusSource == "ADMIN" ->
                    "Reported by Admin${room.reasonLabel?.let { " · $it" } ?: ""}"
                else -> {
                    val who = room.checkedInBatchBadge ?: "Student"
                    val grp = room.checkedInGroup?.takeIf { it.isNotBlank() }?.let { " ($it)" } ?: ""
                    "$who$grp"
                }
            }
            Text(
                text = holderLine,
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                color = NavyPrimary
            )
            if (!room.reasonLabel.isNullOrBlank() && room.status == RoomStatus.OCCUPIED && room.statusSource == "STUDENT") {
                Text(
                    text = room.reasonLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
            }
        }

        if (room.lastReportedBy != null && room.lastReportedEpochMs != null) {
            val wibTs = "${wibFormat.format(java.util.Date(room.lastReportedEpochMs))} WIB"
            Text(
                text = "Last Updated: $wibTs · ${room.lastReportedBy}",
                style = MaterialTheme.typography.labelSmall,
                color = ElectricBlue
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RoomCardItem(
    room: CampusRoom,
    nowEpochMs: Long,
    nextVersionNumber: Int,
    alternativeRoom: CampusRoom?,
    isHighlighted: Boolean,
    isWatched: Boolean,
    isSessionOwner: Boolean,
    cooldownLeftMs: Long,
    onToggleWatch: () -> Unit,
    onCheckInClick: () -> Unit,
    onSwitchAlternative: (CampusRoom) -> Unit,
    onEndSessionEarly: () -> Unit,
    onEndSessionClick: () -> Unit,
    onReportClick: () -> Unit,
    onShareWhatsApp: () -> Unit
) {
    var historyExpanded by remember { mutableStateOf(false) }
    val isAdminLocked = room.statusSource == "ADMIN" && room.status != RoomStatus.AVAILABLE
    val cooldownSecs = (cooldownLeftMs / 1000L).coerceAtLeast(0L)
    val cooldownLabel = if (cooldownSecs > 0L) {
        String.format(java.util.Locale.US, "Cooldown: %02d:%02d", cooldownSecs / 60L, cooldownSecs % 60L)
    } else null

    SectionCard(
        modifier = Modifier.fillMaxWidth(),
        borderColor = if (isHighlighted) ElectricBlue else BorderLight
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(room.name, style = MaterialTheme.typography.titleMedium, color = NavyPrimary)
                Text(
                    "${room.floor} · ${room.capacityLabel}",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
            RoomStatusBadge(room.status, room.statusSource, room.verifiedByAdmin)
        }
        Spacer(modifier = Modifier.height(6.dp))
        LiveRoomMetaRow(room, nowEpochMs)
        Spacer(modifier = Modifier.height(8.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            room.facilities.forEach { fac ->
                StatusBadge(fac, SurfaceMuted, TextSecondary)
            }
        }

        if (room.status != RoomStatus.AVAILABLE && alternativeRoom != null) {
            Spacer(modifier = Modifier.height(10.dp))
            ConflictResolutionBanner(
                occupiedRoom = room,
                alternativeRoom = alternativeRoom,
                onSwitch = { onSwitchAlternative(alternativeRoom) }
            )
        }

        Spacer(modifier = Modifier.height(12.dp))
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (room.status == RoomStatus.AVAILABLE) {
                Button(
                    onClick = onCheckInClick,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary),
                    modifier = Modifier.heightIn(min = 48.dp).testTag("checkin_room_${room.id}")
                ) {
                    Text("Check In", maxLines = 1)
                }
            } else if (isSessionOwner) {
                Button(
                    onClick = onEndSessionEarly,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = StatusError),
                    modifier = Modifier.heightIn(min = 48.dp).testTag("end_early_${room.id}")
                ) {
                    Text("End Session Early", maxLines = 1)
                }
                OutlinedButton(
                    onClick = onEndSessionClick,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, ElectricBlue),
                    modifier = Modifier.heightIn(min = 48.dp).testTag("end_session_${room.id}")
                ) {
                    Text("End & Log V$nextVersionNumber", color = ElectricBlue, maxLines = 1)
                }
            } else {
                OutlinedButton(
                    onClick = onCheckInClick,
                    enabled = false,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.heightIn(min = 48.dp).testTag("locked_room_${room.id}")
                ) {
                    Icon(Icons.Outlined.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Check In Locked", maxLines = 1)
                }
            }

            if (room.status != RoomStatus.AVAILABLE) {
                OutlinedButton(
                    onClick = onToggleWatch,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, if (isWatched) ElectricBlue else BorderLight),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = if (isWatched) ElectricBlueSoft else CardWhite
                    ),
                    modifier = Modifier.heightIn(min = 48.dp).testTag("watch_room_${room.id}")
                ) {
                    Icon(
                        if (isWatched) Icons.Outlined.NotificationsActive else Icons.Outlined.NotificationsNone,
                        contentDescription = if (isWatched) "Watching ${room.name}" else "Notify when free",
                        tint = if (isWatched) ElectricBlue else TextSecondary,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (isWatched) "Watching" else "Notify When Free",
                        color = if (isWatched) ElectricBlue else TextSecondary,
                        maxLines = 1
                    )
                }
            }

            OutlinedButton(
                onClick = onReportClick,
                enabled = cooldownLabel == null,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, if (cooldownLabel != null) BorderLight else StatusWarning.copy(alpha = 0.6f)),
                modifier = Modifier.heightIn(min = 48.dp).testTag("report_room_${room.id}")
            ) {
                Icon(
                    Icons.Outlined.Flag,
                    contentDescription = "Report ${room.name}",
                    tint = if (cooldownLabel != null) TextMuted else StatusWarning,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = cooldownLabel ?: when {
                        isAdminLocked -> "Flag to Admin"
                        room.status == RoomStatus.OCCUPIED -> "Report Empty"
                        else -> "Report Status"
                    },
                    color = if (cooldownLabel != null) TextMuted else StatusWarning,
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1
                )
            }
        }

        if (room.status != RoomStatus.AVAILABLE) {
            Spacer(modifier = Modifier.height(6.dp))
            OutlinedButton(
                onClick = onShareWhatsApp,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, StatusSuccess),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("wa_share_room_${room.id}")
            ) {
                Icon(Icons.Outlined.Share, contentDescription = null, tint = StatusSuccess, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Share to WhatsApp", color = StatusSuccess, maxLines = 1)
            }
        }

        // Expandable Recent History strip (last 3-5 changes)
        if (room.recentHistory.isNotEmpty()) {
            Spacer(modifier = Modifier.height(6.dp))
            TextButton(
                onClick = { historyExpanded = !historyExpanded },
                modifier = Modifier.heightIn(min = 48.dp).testTag("history_toggle_${room.id}")
            ) {
                Icon(
                    if (historyExpanded) Icons.Outlined.ExpandLess else Icons.Outlined.History,
                    contentDescription = null,
                    tint = TextSecondary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = if (historyExpanded) "Hide Recent History" else "Recent History (${room.recentHistory.size})",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextSecondary
                )
            }
            if (historyExpanded) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = SurfaceMuted,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        room.recentHistory.take(5).forEach { h ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = h.timestampLabel.removeSuffix(" WIB"),
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = if (h.isAdminAction) NavyPrimary else TextSecondary,
                                    modifier = Modifier.width(40.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${h.statusLabel} · ${h.actorLabel}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = NavyPrimary
                                    )
                                    Text(
                                        text = h.summary,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextSecondary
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

@Composable
private fun RoomStatusBadge(
    status: RoomStatus,
    statusSource: String = "UNVERIFIED",
    verifiedByAdmin: Boolean = false
) {
    val (bg, fg, label) = when (status) {
        RoomStatus.AVAILABLE -> if (verifiedByAdmin) {
            Triple(StatusSuccessBg, StatusSuccess, "Available · Verified")
        } else {
            Triple(SurfaceMuted, TextSecondary, "Available · Unverified")
        }
        RoomStatus.RESERVED -> Triple(StatusWarningBg, StatusWarning, "Reserved · Official")
        RoomStatus.MAINTENANCE -> Triple(Color(0xFFECEFF1), Color(0xFF37474F), "Maintenance")
        RoomStatus.OCCUPIED -> if (statusSource == "ADMIN") {
            Triple(StatusErrorBg, StatusError, "Occupied · Admin")
        } else {
            Triple(StatusErrorBg, StatusError, "Occupied · Check-In")
        }
    }
    StatusBadge(text = label, backgroundColor = bg, textColor = fg)
}

@Composable
private fun InfoIconText(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Icon(icon, contentDescription = null, tint = ElectricBlue, modifier = Modifier.size(16.dp))
        Text(text, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CheckInRoomDialog(
    room: CampusRoom,
    state: CampusSyncUiState,
    slotLabel: String,
    onDismiss: () -> Unit,
    onToast: (String) -> Unit,
    onConfirm: (
        groupName: String,
        startLabel: String,
        endTimeLabel: String,
        startMs: Long,
        endMs: Long,
        durationMinutes: Int,
        slotLabel: String,
        checkInMode: String,
        openToShare: Boolean,
        reasonLabel: String?
    ) -> Unit
) {
    val nowMs = remember { System.currentTimeMillis() }
    val wibFmt = remember {
        java.text.SimpleDateFormat("HH:mm", java.util.Locale.US).apply {
            timeZone = java.util.TimeZone.getTimeZone("Asia/Jakarta")
        }
    }
    fun parseToday(hhmm: String): Long? {
        val p = hhmm.trim().removeSuffix("WIB").trim().split(":")
        if (p.size != 2) return null
        val h = p[0].toIntOrNull() ?: return null
        val m = p[1].toIntOrNull() ?: return null
        if (h !in 0..23 || m !in 0..59) return null
        return java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("Asia/Jakarta")).apply {
            set(java.util.Calendar.HOUR_OF_DAY, h)
            set(java.util.Calendar.MINUTE, m)
            set(java.util.Calendar.SECOND, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    var checkInMode by remember { mutableStateOf(if (state.isPersonalMode) "SOLO" else "TEAM") }
    var openToShare by remember { mutableStateOf(false) }
    var groupName by remember {
        mutableStateOf(
            if (state.isPersonalMode) state.user.fullName
            else state.activeProject.name
        )
    }
    var startTimeText by remember { mutableStateOf(wibFmt.format(java.util.Date(nowMs))) }
    var endTimeText by remember { mutableStateOf(wibFmt.format(java.util.Date(nowMs + 60L * 60L * 1000L))) }
    var demoOneMin by remember { mutableStateOf(false) }
    var reasonNote by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Check-In ${room.name.substringAfter("– ").trim()}", color = NavyPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Check-In Mode", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = checkInMode == "SOLO",
                        onClick = { checkInMode = "SOLO"; errorMsg = null },
                        leadingIcon = { Icon(Icons.Outlined.Person, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("Solo Study") },
                        modifier = Modifier.testTag("checkin_mode_solo")
                    )
                    FilterChip(
                        selected = checkInMode == "TEAM",
                        onClick = {
                            checkInMode = "TEAM"
                            openToShare = false
                            if (groupName == state.user.fullName) groupName = state.activeProject.name
                            errorMsg = null
                        },
                        leadingIcon = { Icon(Icons.Outlined.Groups, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("Team Session") },
                        modifier = Modifier.testTag("checkin_mode_team")
                    )
                }

                if (checkInMode == "SOLO") {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = ElectricBlueSoft,
                        border = BorderStroke(1.dp, ElectricBlue.copy(alpha = 0.25f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Public tag: ${state.user.fullName.substringBefore(" ")} · ${state.user.shortBatchBadge} (no NIM/email shown)",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = NavyPrimary
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Open to Share", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = StatusSuccess)
                                    Text("Let peers know seats are open to share quietly.", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                }
                                Switch(
                                    checked = openToShare,
                                    onCheckedChange = { openToShare = it },
                                    modifier = Modifier.testTag("open_to_share_switch")
                                )
                            }
                        }
                    }
                } else {
                    OutlinedTextField(
                        value = groupName,
                        onValueChange = { groupName = it; errorMsg = null },
                        label = { Text("Group / Team Name *") },
                        isError = errorMsg != null,
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Text("Schedule (WIB · Required)", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = startTimeText,
                        onValueChange = { startTimeText = it; demoOneMin = false; errorMsg = null },
                        label = { Text("Start HH:mm") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = endTimeText,
                        onValueChange = { endTimeText = it; demoOneMin = false; errorMsg = null },
                        label = { Text("End HH:mm") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("+1 Hour", "14:00", "16:00", "17:00", "Demo 1m").forEach { preset ->
                        FilterChip(
                            selected = demoOneMin && preset == "Demo 1m",
                            onClick = {
                                errorMsg = null
                                when (preset) {
                                    "+1 Hour" -> {
                                        demoOneMin = false
                                        val s = parseToday(startTimeText) ?: nowMs
                                        endTimeText = wibFmt.format(java.util.Date(s + 60L * 60L * 1000L))
                                    }
                                    "Demo 1m" -> {
                                        demoOneMin = true
                                        startTimeText = wibFmt.format(java.util.Date(nowMs))
                                        endTimeText = wibFmt.format(java.util.Date(nowMs + 60_000L))
                                    }
                                    else -> {
                                        demoOneMin = false
                                        endTimeText = preset
                                    }
                                }
                            },
                            label = { Text(preset, style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }
                OutlinedTextField(
                    value = reasonNote,
                    onValueChange = { reasonNote = it },
                    label = { Text("Short Note (optional)") },
                    placeholder = { Text("e.g., Chapter 3 review") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    "Room auto-releases back to Available when the end time passes.",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted
                )
                if (errorMsg != null) {
                    Text(errorMsg!!, style = MaterialTheme.typography.bodySmall, color = StatusError)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (checkInMode == "TEAM" && groupName.isBlank()) {
                        errorMsg = "Please enter your group name."
                        return@Button
                    }
                    if (ShareService.containsSensitiveData(groupName) || ShareService.containsSensitiveData(reasonNote)) {
                        errorMsg = "Please remove NIM or email from public check-in text."
                        return@Button
                    }
                    val sMs = if (demoOneMin) nowMs else parseToday(startTimeText)
                    val eMs = if (demoOneMin) nowMs + 60_000L else parseToday(endTimeText)
                    if (sMs == null || eMs == null) {
                        errorMsg = "Enter valid HH:mm times (e.g., 13:00 and 14:30)."
                        return@Button
                    }
                    if (eMs <= sMs) {
                        errorMsg = "End time must be after start time."
                        return@Button
                    }
                    val durMins = max(1, ((eMs - sMs) / 60_000L).toInt())
                    val finalLabel = if (checkInMode == "SOLO") "Solo Study" else groupName.trim()
                    onConfirm(
                        finalLabel,
                        "${startTimeText.trim()} WIB",
                        "${endTimeText.trim()} WIB",
                        sMs,
                        eMs,
                        durMins,
                        slotLabel,
                        checkInMode,
                        openToShare,
                        reasonNote.trim().ifBlank { null }
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary)
            ) {
                Text(if (checkInMode == "SOLO") "Start Solo Check-In" else "Confirm Check-In")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun ReportStatusDialog(
    room: CampusRoom,
    isAdminLocked: Boolean,
    cooldownLeftMs: Long,
    onDismiss: () -> Unit,
    onReportAvailableOrOccupied: (actuallyEmpty: Boolean) -> Unit,
    onFlagWithNote: (note: String) -> Unit
) {
    var noteText by remember { mutableStateOf("") }
    val cooldownSecs = (cooldownLeftMs / 1000L).coerceAtLeast(0L)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (isAdminLocked) "Flag to Admin (Seems Empty)" else "Report Live Status",
                color = NavyPrimary
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = when {
                        isAdminLocked ->
                            "${room.name} is locked by Campus Admin. Sending a flag alerts Admin only — it will NOT unlock the room automatically."
                        room.status == RoomStatus.OCCUPIED ->
                            "Submitting adds a 'Reported seems empty' tag and notifies the booker & Admin without wiping their active booking."
                        else ->
                            "Help other JIU students with crowdsourced status for ${room.name}:"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                if (cooldownSecs > 0L) {
                    StatusBadge(
                        text = String.format(java.util.Locale.US, "Cooldown active: %02d:%02d", cooldownSecs / 60L, cooldownSecs % 60L),
                        backgroundColor = StatusWarningBg,
                        textColor = StatusWarning
                    )
                }
                if (room.status != RoomStatus.AVAILABLE) {
                    OutlinedTextField(
                        value = noteText,
                        onValueChange = { noteText = it },
                        label = { Text("Short note (optional)") },
                        placeholder = { Text("e.g., Lights off and room looks empty") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = { onFlagWithNote(noteText) },
                        enabled = cooldownSecs == 0L,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("submit_flag_button"),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = StatusWarning)
                    ) {
                        Icon(Icons.Outlined.Flag, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (isAdminLocked) "Flag to Admin (Alert Only)" else "Report Status (Seems Empty)")
                    }
                } else {
                    OutlinedButton(
                        onClick = { onReportAvailableOrOccupied(false) },
                        enabled = cooldownSecs == 0L,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, StatusError)
                    ) {
                        Icon(Icons.Outlined.People, contentDescription = null, tint = StatusError, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Actually Full (Mark Occupied)", color = StatusError)
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EndSessionDialog(
    room: CampusRoom?,
    nextVersionNumber: Int,
    isPersonalMode: Boolean = false,
    onDismiss: () -> Unit,
    onConfirm: (summary: String, platform: String, link: String, status: VersionStatus) -> Unit
) {
    var summary by remember {
        mutableStateOf(
            if (isPersonalMode) "Finished solo study session and updated notes."
            else "Finished sync session, updated slides & report checklist."
        )
    }
    var platform by remember { mutableStateOf("Google Docs") }
    var link by remember { mutableStateOf("https://docs.google.com/document/d/campusync-jiu-v$nextVersionNumber") }
    var status by remember { mutableStateOf(if (isPersonalMode) VersionStatus.DRAFT else VersionStatus.READY_FOR_REVIEW) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val statusOptions = if (isPersonalMode) {
        listOf(VersionStatus.DRAFT, VersionStatus.READY_FOR_REVIEW, VersionStatus.FINAL)
    } else {
        listOf(VersionStatus.DRAFT, VersionStatus.READY_FOR_REVIEW)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("End Session & Log V$nextVersionNumber", color = NavyPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    if (room != null) "This logs Version V$nextVersionNumber and immediately releases ${room.name} back to Available."
                    else "This logs Version V$nextVersionNumber and syncs directly with the Dashboard.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                OutlinedTextField(
                    value = summary,
                    onValueChange = { summary = it; errorMsg = null },
                    label = { Text("Session Outcome Summary *") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Google Docs", "GitHub Commit", "Google Slides", "PDF Export").forEach { p ->
                        FilterChip(selected = platform == p, onClick = { platform = p }, label = { Text(p) })
                    }
                }
                OutlinedTextField(
                    value = link,
                    onValueChange = { link = it; errorMsg = null },
                    label = { Text("Document / Repo Link *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    statusOptions.forEach { st ->
                        FilterChip(selected = status == st, onClick = { status = st }, label = { Text(st.label) })
                    }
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
                        summary.isBlank() -> errorMsg = "Please summarize the session outcome."
                        link.isBlank() || !link.startsWith("http") -> errorMsg = "Please provide a valid http(s) link."
                        else -> onConfirm(summary.trim(), platform, link.trim(), status)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary)
            ) {
                Text("Log V$nextVersionNumber & Release")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
