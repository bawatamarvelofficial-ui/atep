package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.*
import com.example.ui.theme.*
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminLiveRoomBoard(
    state: CampusSyncUiState,
    onAdminUpdateRoom: (
        roomId: String,
        status: RoomStatus,
        startLabel: String?,
        endLabel: String?,
        startEpochMs: Long?,
        endEpochMs: Long?,
        reasonLabel: String,
        notifyStudents: Boolean
    ) -> Unit,
    onAdminForceRelease: (roomId: String) -> Unit,
    onAdminResetAllLocks: () -> Unit,
    onResolveFlag: (flagId: String, reopenRoom: Boolean) -> Unit,
    onToast: (String) -> Unit
) {
    var editingRoom by remember { mutableStateOf<CampusRoom?>(null) }
    var showResetConfirm by remember { mutableStateOf(false) }
    var showFlagsPanel by remember { mutableStateOf(state.unreadRoomFlagsCount > 0) }
    var sharePreviewText by remember { mutableStateOf<String?>(null) }

    val sortedRooms = remember(state.rooms) {
        state.rooms.sortedBy { it.name }
    }
    val openFlags = remember(state.roomFlags) {
        state.roomFlags.filter { !it.resolved }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Admin Utility Bar
        item {
            SectionCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Kelola Status Ruang (Live Room Board)",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = NavyPrimary
                            )
                            Text(
                                text = "Official Admin locks auto-expire at end time and sync live to students.",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }
                        StatusBadge(
                            text = "${sortedRooms.count { it.status == RoomStatus.AVAILABLE }} Open",
                            backgroundColor = StatusSuccessBg,
                            textColor = StatusSuccess
                        )
                    }

                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { showFlagsPanel = !showFlagsPanel },
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, if (openFlags.isNotEmpty()) StatusError else BorderLight),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("admin_flags_toggle_button")
                        ) {
                            Icon(
                                Icons.Outlined.Flag,
                                contentDescription = null,
                                tint = if (openFlags.isNotEmpty()) StatusError else TextSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Discrepancy Flags (${openFlags.size})",
                                color = if (openFlags.isNotEmpty()) StatusError else NavyPrimary,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                sharePreviewText = ShareService.liveRoomsSummaryMessage(sortedRooms)
                            },
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, StatusSuccess.copy(alpha = 0.5f)),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("admin_share_rooms_wa")
                        ) {
                            Icon(
                                Icons.Outlined.Share,
                                contentDescription = null,
                                tint = StatusSuccess,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Share Live Room Status",
                                color = StatusSuccess,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
                            )
                        }

                        OutlinedButton(
                            onClick = { showResetConfirm = true },
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, StatusWarning.copy(alpha = 0.6f)),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("admin_reset_locks_button")
                        ) {
                            Icon(
                                Icons.Outlined.LockOpen,
                                contentDescription = null,
                                tint = StatusWarning,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Reset All Admin Locks",
                                color = StatusWarning,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
                            )
                        }
                    }
                }
            }
        }

        // Student Discrepancy Flags Panel
        if (showFlagsPanel) {
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (openFlags.isNotEmpty()) StatusErrorBg else SurfaceMuted,
                    border = BorderStroke(1.dp, if (openFlags.isNotEmpty()) StatusError.copy(alpha = 0.35f) else BorderLight),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Student Discrepancy Flags (${openFlags.size} unread)",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = if (openFlags.isNotEmpty()) StatusError else NavyPrimary
                        )
                        if (openFlags.isEmpty()) {
                            Text(
                                text = "All clear — no unresolved room reports right now.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        } else {
                            openFlags.forEach { flag ->
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = CardWhite,
                                    border = BorderStroke(1.dp, BorderLight),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = flag.roomName.substringAfter("– ").trim(),
                                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                                color = NavyPrimary
                                            )
                                            Text(
                                                text = flag.timestampLabel,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = TextSecondary
                                            )
                                        }
                                        Text(
                                            text = "${flag.reporterLabel}: ${flag.note}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextPrimary
                                        )
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            OutlinedButton(
                                                onClick = { onResolveFlag(flag.id, false) },
                                                modifier = Modifier
                                                    .heightIn(min = 48.dp)
                                                    .testTag("flag_resolve_${flag.id}"),
                                                shape = RoundedCornerShape(8.dp)
                                            ) {
                                                Text("Mark Resolved", style = MaterialTheme.typography.labelSmall)
                                            }
                                            Button(
                                                onClick = { onResolveFlag(flag.id, true) },
                                                colors = ButtonDefaults.buttonColors(containerColor = StatusSuccess),
                                                modifier = Modifier
                                                    .heightIn(min = 48.dp)
                                                    .testTag("flag_reopen_${flag.id}"),
                                                shape = RoundedCornerShape(8.dp)
                                            ) {
                                                Text("Re-Open Room", style = MaterialTheme.typography.labelSmall)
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

        // 6-room Control Grid (stacked cleanly on mobile for readability)
        items(sortedRooms, key = { it.id }) { room ->
            AdminRoomControlCard(
                room = room,
                nowMs = state.nowEpochMs,
                onEditStatus = { editingRoom = room },
                onForceRelease = { onAdminForceRelease(room.id) }
            )
        }

        // Compact Room Activity Log (latest 10 updates)
        item {
            SectionCard {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Room Activity Log (Latest 10 Updates)",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = NavyPrimary
                    )
                    val latest = state.roomActivityLog.take(10)
                    if (latest.isEmpty()) {
                        Text(
                            text = "No room activity recorded yet.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    } else {
                        latest.forEach { entry ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Text(
                                    text = entry.timestampLabel.removeSuffix(" WIB"),
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = if (entry.isAdminAction) NavyPrimary else TextSecondary,
                                    modifier = Modifier.width(42.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${entry.statusLabel} · ${entry.actorLabel}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = if (entry.isAdminAction) NavyPrimary else TextPrimary
                                    )
                                    Text(
                                        text = entry.summary,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary
                                    )
                                }
                            }
                            HorizontalDivider(color = BorderLight.copy(alpha = 0.6f))
                        }
                    }
                }
            }
        }
    }

    editingRoom?.let { room ->
        AdminEditRoomDialog(
            room = room,
            onDismiss = { editingRoom = null },
            onSave = { status, startLbl, endLbl, startMs, endMs, reason, notify ->
                onAdminUpdateRoom(room.id, status, startLbl, endLbl, startMs, endMs, reason, notify)
                editingRoom = null
            },
            onToast = onToast
        )
    }

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            containerColor = CardWhite,
            title = { Text("Reset All Admin Locks?", fontWeight = FontWeight.Bold, color = NavyPrimary) },
            text = {
                Text(
                    "All rooms currently locked by Campus Admin (Reserved, Occupied, or Maintenance) will be reset to Available (Verified Open).",
                    color = TextSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onAdminResetAllLocks()
                        showResetConfirm = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = StatusWarning),
                    modifier = Modifier.testTag("confirm_reset_locks_button")
                ) {
                    Text("Reset Locks")
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirm = false }) { Text("Cancel") }
            }
        )
    }

    sharePreviewText?.let { draft ->
        WhatsAppShareDialog(
            initialMessage = draft,
            contextTitle = "Share Live Room Status to WhatsApp",
            onDismiss = { sharePreviewText = null },
            onToast = onToast
        )
    }
}

@Composable
private fun AdminRoomControlCard(
    room: CampusRoom,
    nowMs: Long,
    onEditStatus: () -> Unit,
    onForceRelease: () -> Unit
) {
    val (badgeBg, badgeFg, badgeText) = when (room.status) {
        RoomStatus.AVAILABLE -> Triple(
            StatusSuccessBg,
            StatusSuccess,
            if (room.verifiedByAdmin) "Available (Verified Open)" else "Available (Unverified)"
        )
        RoomStatus.OCCUPIED -> Triple(
            StatusErrorBg,
            StatusError,
            if (room.statusSource == "ADMIN") "Occupied (Admin)" else "Occupied (Student)"
        )
        RoomStatus.RESERVED -> Triple(StatusWarningBg, StatusWarning, "Reserved · Official")
        RoomStatus.MAINTENANCE -> Triple(Color(0xFFECEFF1), Color(0xFF37474F), "Maintenance / Closed")
    }

    val lastUpdatedText = room.lastReportedEpochMs?.let {
        formatWib(it)
    } ?: "No recent update"

    val timeRangeText = if (room.status != RoomStatus.AVAILABLE && (!room.startTimeLabel.isNullOrBlank() || !room.endTimeLabel.isNullOrBlank())) {
        "${room.startTimeLabel?.removeSuffix(" WIB") ?: "--:--"}–${room.endTimeLabel ?: room.checkedInUntilLabel ?: "--:--"}"
    } else null

    val remainingLabel = if (room.status != RoomStatus.AVAILABLE && room.checkedInUntilEpochMs != null) {
        val diffMin = ((room.checkedInUntilEpochMs - nowMs) / 60_000L).coerceAtLeast(0L)
        "Auto-expires in ${diffMin}m"
    } else null

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = CardWhite,
        border = BorderStroke(1.dp, BorderLight),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = room.name,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = NavyPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${room.capacityLabel} · Source: ${when (room.statusSource) { "ADMIN" -> "Campus Admin"; "STUDENT" -> "Student Check-In"; else -> "Unverified" }}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }
                StatusBadge(text = badgeText, backgroundColor = badgeBg, textColor = badgeFg)
            }

            if (timeRangeText != null) {
                Text(
                    text = "Schedule: $timeRangeText${if (remainingLabel != null) " · $remainingLabel" else ""}",
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                    color = NavyPrimary
                )
            }
            if (!room.checkedInBatchBadge.isNullOrBlank()) {
                Text(
                    text = "Booker: ${room.checkedInBatchBadge}${if (!room.checkedInGroup.isNullOrBlank()) " · ${room.checkedInGroup}" else ""}",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextPrimary
                )
            }
            if (!room.reasonLabel.isNullOrBlank()) {
                Text(
                    text = "Label: ${room.reasonLabel}",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
            if (!room.reportedEmptyBy.isNullOrBlank()) {
                StatusBadge(
                    text = "Reported seems empty by ${room.reportedEmptyBy}",
                    backgroundColor = StatusErrorBg,
                    textColor = StatusError
                )
            }

            Text(
                text = "Last Updated: $lastUpdatedText",
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onEditStatus,
                    colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("admin_edit_room_${room.id}")
                ) {
                    Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Set Status", style = MaterialTheme.typography.labelMedium)
                }
                if (room.status == RoomStatus.OCCUPIED && room.statusSource == "STUDENT") {
                    OutlinedButton(
                        onClick = onForceRelease,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, StatusError),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("admin_force_release_${room.id}")
                    ) {
                        Text(
                            text = "Force Release",
                            color = StatusError,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AdminEditRoomDialog(
    room: CampusRoom,
    onDismiss: () -> Unit,
    onSave: (
        status: RoomStatus,
        startLabel: String?,
        endLabel: String?,
        startEpochMs: Long?,
        endEpochMs: Long?,
        reasonLabel: String,
        notifyStudents: Boolean
    ) -> Unit,
    onToast: (String) -> Unit
) {
    val nowMs = remember { System.currentTimeMillis() }
    var selectedStatus by remember { mutableStateOf(room.status) }
    var startTimeText by remember { mutableStateOf(room.startTimeLabel?.removeSuffix(" WIB") ?: formatHhMm(nowMs)) }
    var endTimeText by remember { mutableStateOf(room.endTimeLabel?.removeSuffix(" WIB") ?: formatHhMm(nowMs + 60L * 60L * 1000L)) }
    var reasonText by remember { mutableStateOf(room.reasonLabel ?: "") }
    var notifyStudents by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CardWhite,
        title = {
            Column {
                Text(
                    text = "Update ${room.name.substringAfter("– ").trim()}",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = NavyPrimary
                )
                Text(
                    text = "Never enter student NIM or email in room labels.",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Room Status", style = MaterialTheme.typography.labelLarge, color = NavyPrimary)
                listOf(
                    RoomStatus.AVAILABLE to "Available (Verified Open)",
                    RoomStatus.OCCUPIED to "Occupied (Reported by Admin)",
                    RoomStatus.RESERVED to "Reserved (Official Class / Event)",
                    RoomStatus.MAINTENANCE to "Maintenance / Closed"
                ).forEach { (st, lbl) ->
                    Surface(
                        onClick = { selectedStatus = st },
                        shape = RoundedCornerShape(10.dp),
                        color = if (selectedStatus == st) NavyPrimary.copy(alpha = 0.08f) else SurfaceMuted,
                        border = BorderStroke(1.dp, if (selectedStatus == st) NavyPrimary else BorderLight),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            RadioButton(selected = selectedStatus == st, onClick = { selectedStatus = st })
                            Text(lbl, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold), color = NavyPrimary)
                        }
                    }
                }

                if (selectedStatus != RoomStatus.AVAILABLE) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = startTimeText,
                            onValueChange = { startTimeText = it },
                            label = { Text("Start (HH:mm)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = endTimeText,
                            onValueChange = { endTimeText = it },
                            label = { Text("End (HH:mm)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Text("Quick End Presets", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            "+1 Hour" to formatHhMm((parseTodayWib(startTimeText) ?: nowMs) + 60L * 60L * 1000L),
                            "Until 12:00" to "12:00",
                            "Until 14:00" to "14:00",
                            "Until 16:00" to "16:00",
                            "All Day Today" to "21:00"
                        ).forEach { (label, valText) ->
                            AssistChip(
                                onClick = { endTimeText = valText },
                                label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }

                    OutlinedTextField(
                        value = reasonText,
                        onValueChange = { reasonText = it },
                        label = {
                            Text(
                                if (selectedStatus == RoomStatus.RESERVED || selectedStatus == RoomStatus.MAINTENANCE)
                                    "Short Reason / Class Label *"
                                else "Optional Label"
                            )
                        },
                        placeholder = { Text("e.g., IS Lecture – Database Systems") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Checkbox(checked = notifyStudents, onCheckedChange = { notifyStudents = it })
                    Text(
                        text = "Send Notification to Students",
                        style = MaterialTheme.typography.bodySmall,
                        color = NavyPrimary
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (selectedStatus == RoomStatus.AVAILABLE) {
                        onSave(RoomStatus.AVAILABLE, null, null, null, null, "", notifyStudents)
                    } else {
                        val sMs = parseTodayWib(startTimeText)
                        val eMs = parseTodayWib(endTimeText)
                        if (sMs == null || eMs == null) {
                            onToast("Enter valid HH:mm times (e.g., 13:00 and 15:00).")
                            return@Button
                        }
                        if (eMs <= sMs) {
                            onToast("End time must be after start time.")
                            return@Button
                        }
                        if ((selectedStatus == RoomStatus.RESERVED || selectedStatus == RoomStatus.MAINTENANCE) && reasonText.isBlank()) {
                            onToast("Please enter a short reason or class label.")
                            return@Button
                        }
                        if (ShareService.containsSensitiveData(reasonText)) {
                            onToast("Please remove NIM, email, or credentials from the room label.")
                            return@Button
                        }
                        onSave(
                            selectedStatus,
                            "${startTimeText.trim()} WIB",
                            "${endTimeText.trim()} WIB",
                            sMs,
                            eMs,
                            reasonText.trim(),
                            notifyStudents
                        )
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary),
                modifier = Modifier.testTag("admin_save_room_status")
            ) {
                Text("Save Status")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

private fun formatHhMm(epochMs: Long): String {
    return SimpleDateFormat("HH:mm", Locale.US).apply {
        timeZone = TimeZone.getTimeZone("Asia/Jakarta")
    }.format(Date(epochMs))
}

private fun formatWib(epochMs: Long): String = "${formatHhMm(epochMs)} WIB"

private fun parseTodayWib(hhmm: String): Long? {
    val parts = hhmm.trim().removeSuffix("WIB").trim().split(":")
    if (parts.size != 2) return null
    val h = parts[0].toIntOrNull() ?: return null
    val m = parts[1].toIntOrNull() ?: return null
    if (h !in 0..23 || m !in 0..59) return null
    val cal = Calendar.getInstance(TimeZone.getTimeZone("Asia/Jakarta"))
    cal.set(Calendar.HOUR_OF_DAY, h)
    cal.set(Calendar.MINUTE, m)
    cal.set(Calendar.SECOND, 0)
    cal.set(Calendar.MILLISECOND, 0)
    return cal.timeInMillis
}
