package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.*
import com.example.ui.components.PrimaryNavyButton
import com.example.ui.components.SectionCard
import com.example.ui.components.StatusBadge
import com.example.ui.components.UserAvatarCircle
import com.example.ui.components.WhatsAppShareDialog
import com.example.ui.components.safeOpenLink
import com.example.ui.theme.*

private val snapshotSourceTypes = listOf("Google Docs", "GitHub Commit", "Google Slides", "PDF Export")

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VersionTrackerScreen(
    state: CampusSyncUiState,
    onLogVersion: (contributor: String, platform: String, link: String, status: VersionStatus, description: String, originLabel: String?) -> Unit,
    onApproveVersion: (versionId: String, approverName: String) -> Unit,
    onMarkPersonalFinal: (versionId: String) -> Unit,
    onAddVersionComment: (versionId: String, text: String) -> Unit,
    onConsumeOutcomeDraft: () -> Unit,
    onOpenHelpGuide: () -> Unit = {},
    onLinkFallback: (String) -> Unit
) {
    val context = LocalContext.current
    var showLogModal by remember { mutableStateOf(false) }
    var activeOutcomeDraft by remember { mutableStateOf<VersionOutcomeDraft?>(null) }
    var versionToApprove by remember { mutableStateOf<VersionEntry?>(null) }
    var waShareDraft by remember { mutableStateOf<String?>(null) }
    val expandedComments = remember { mutableStateMapOf<String, Boolean>() }

    LaunchedEffect(state.pendingVersionOutcomeDraft) {
        if (state.pendingVersionOutcomeDraft != null) {
            activeOutcomeDraft = state.pendingVersionOutcomeDraft
            showLogModal = true
            onConsumeOutcomeDraft()
        }
    }

    val sortedVersions = remember(state.activeVersions) {
        state.activeVersions.sortedByDescending { it.versionNumber }
    }
    val latest = sortedVersions.firstOrNull()
    val nextVersionNum = state.nextVersionNumber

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
                        text = if (state.isPersonalMode) "Personal Drafts & Study Notes" else "Milestone Snapshots & Approvals",
                        style = MaterialTheme.typography.headlineMedium,
                        color = NavyPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = onOpenHelpGuide,
                        modifier = Modifier.testTag("help_button_versions")
                    ) {
                        Icon(
                            Icons.Outlined.HelpOutline,
                            contentDescription = "Help guide for Version Tracker",
                            tint = ElectricBlue
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (state.isPersonalMode) CyanSoft else ElectricBlueSoft,
                    border = BorderStroke(1.dp, if (state.isPersonalMode) CyanAccent else ElectricBlue.copy(alpha = 0.35f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            if (state.isPersonalMode) Icons.Outlined.Person else Icons.Outlined.VerifiedUser,
                            contentDescription = null,
                            tint = if (state.isPersonalMode) CyanDeepText else ElectricBlue,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = if (state.isPersonalMode) {
                                "Solo Mode — you can mark your own drafts Final directly without peer approvals."
                            } else {
                                "Every team snapshot requires 2 peer approvals before upgrading to Final (Approved)."
                            },
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = NavyPrimary
                        )
                    }
                }
            }
        }

        // Active Project Banner
        item {
            SectionCard(
                containerColor = NavyPrimary,
                borderColor = NavySurface
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StatusBadge(
                        text = if (latest != null) "Latest: ${latest.versionCode}" else "No snapshots",
                        backgroundColor = CyanAccent.copy(alpha = 0.22f),
                        textColor = CyanAccent
                    )
                    if (latest != null) {
                        StatusBadge(
                            text = latest.status.label,
                            backgroundColor = if (latest.status == VersionStatus.FINAL) StatusSuccessBg else StatusWarningBg,
                            textColor = if (latest.status == VersionStatus.FINAL) StatusSuccess else StatusWarning,
                            icon = if (latest.status == VersionStatus.FINAL) Icons.Outlined.CheckCircle else Icons.Outlined.Pending
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = state.activeProject.name,
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = Color.White
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (latest != null) {
                        "Last snapshot by ${latest.contributor} · ${latest.platform} · ${latest.timestamp}"
                    } else "Start by logging Milestone Snapshot V1.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.82f)
                )
                Spacer(modifier = Modifier.height(14.dp))
                Button(
                    onClick = {
                        activeOutcomeDraft = null
                        showLogModal = true
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("log_new_version_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CyanAccent,
                        contentColor = NavyPrimary
                    )
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (state.isPersonalMode) "Save Personal Draft V$nextVersionNum" else "Log Snapshot V$nextVersionNum",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                    )
                }
            }
        }

        item {
            Text(
                text = "Snapshot Timeline (${sortedVersions.size})",
                style = MaterialTheme.typography.titleLarge,
                color = NavyPrimary
            )
        }

        itemsIndexed(sortedVersions, key = { _, v -> v.id }) { index, entry ->
            val isLatest = index == 0
            val isFinal = entry.status == VersionStatus.FINAL
            val isExpanded = expandedComments[entry.id] == true
            var commentDraft by remember(entry.id) { mutableStateOf("") }

            val (statusBg, statusFg) = when (entry.status) {
                VersionStatus.FINAL -> StatusSuccessBg to StatusSuccess
                VersionStatus.READY_FOR_REVIEW -> ElectricBlueSoft to ElectricBlue
                VersionStatus.IN_REVIEW -> StatusWarningBg to StatusWarning
                VersionStatus.DRAFT -> SurfaceMuted to TextSecondary
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        modifier = Modifier
                            .size(14.dp)
                            .clip(CircleShape)
                            .background(if (isFinal) StatusSuccess else if (isLatest) ElectricBlue else BorderLight)
                    )
                    if (index < sortedVersions.lastIndex) {
                        Box(
                            modifier = Modifier
                                .width(2.dp)
                                .height(180.dp)
                                .background(BorderLight)
                        )
                    }
                }

                SectionCard(
                    modifier = Modifier.weight(1f),
                    containerColor = CardWhite,
                    borderColor = if (isFinal) StatusSuccess.copy(alpha = 0.55f) else if (isLatest) ElectricBlue else BorderLight
                ) {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = entry.versionCode,
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                            color = if (isFinal) StatusSuccess else if (isLatest) ElectricBlue else NavyPrimary
                        )
                        StatusBadge(
                            text = entry.status.label,
                            backgroundColor = statusBg,
                            textColor = statusFg,
                            icon = if (isFinal) Icons.Outlined.CheckCircle else null
                        )
                        SourceTypeBadge(entry.platform)
                        if (entry.originLabel != null) {
                            StatusBadge(
                                text = entry.originLabel,
                                backgroundColor = CyanSoft,
                                textColor = CyanDeepText,
                                icon = Icons.Outlined.AutoAwesome
                            )
                        }
                        if (entry.preCheckScore != null) {
                            val (pBg, pFg) = when {
                                entry.preCheckScore >= 85 -> StatusSuccessBg to StatusSuccess
                                entry.preCheckScore >= 60 -> StatusWarningBg to StatusWarning
                                else -> StatusErrorBg to StatusError
                            }
                            StatusBadge(
                                text = "Pre-Check: ${entry.preCheckScore}%",
                                backgroundColor = pBg,
                                textColor = pFg,
                                icon = Icons.Outlined.FactCheck
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        UserAvatarCircle(name = entry.contributor, size = 24.dp)
                        Text(
                            text = "${entry.contributor} · ${entry.timestamp}",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextSecondary
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = entry.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = NavyPrimary
                    )

                    Spacer(modifier = Modifier.height(10.dp))
                    // Personal Mode: direct "Mark as Final" | Team Mode: 2-peer approval consensus
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (isFinal) StatusSuccessBg else SurfaceMuted,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (state.isPersonalMode) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (isFinal) "Personal Final" else "Personal Draft",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = if (isFinal) StatusSuccess else NavyPrimary
                                    )
                                    Text(
                                        text = if (isFinal) "Completed and locked by you" else "Ready to finalize anytime",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextSecondary
                                    )
                                }
                                if (!isFinal) {
                                    Button(
                                        onClick = { onMarkPersonalFinal(entry.id) },
                                        shape = RoundedCornerShape(10.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = StatusSuccess),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("mark_final_${entry.id}")
                                    ) {
                                        Icon(Icons.Outlined.CheckCircle, contentDescription = null, modifier = Modifier.size(15.dp))
                                        Spacer(modifier = Modifier.width(5.dp))
                                        Text("Mark as Final", style = MaterialTheme.typography.labelMedium)
                                    }
                                } else {
                                    Icon(Icons.Outlined.Verified, contentDescription = "Final", tint = StatusSuccess)
                                }
                            } else {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${entry.approvals.size}/${VersionEntry.REQUIRED_APPROVALS} Approvals",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = if (isFinal) StatusSuccess else NavyPrimary
                                    )
                                    Text(
                                        text = if (entry.approvals.isEmpty()) "Waiting for teammate review"
                                        else "Approved by: ${entry.approvals.joinToString(", ")}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextSecondary
                                    )
                                }
                                if (!isFinal) {
                                    Button(
                                        onClick = { versionToApprove = entry },
                                        shape = RoundedCornerShape(10.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("approve_version_${entry.id}")
                                    ) {
                                        Icon(Icons.Outlined.ThumbUp, contentDescription = null, modifier = Modifier.size(15.dp))
                                        Spacer(modifier = Modifier.width(5.dp))
                                        Text("Approve", style = MaterialTheme.typography.labelMedium)
                                    }
                                } else {
                                    Icon(Icons.Outlined.Verified, contentDescription = "Approved Final", tint = StatusSuccess)
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                safeOpenLink(context, entry.link) {
                                    onLinkFallback("Snapshot link: ${entry.link}")
                                }
                            },
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, BorderLight),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp), tint = ElectricBlue)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Open Link", color = ElectricBlue)
                        }
                        OutlinedButton(
                            onClick = { expandedComments[entry.id] = !isExpanded },
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, BorderLight),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("version_comments_toggle_${entry.id}")
                        ) {
                            Icon(Icons.Outlined.ChatBubbleOutline, contentDescription = null, modifier = Modifier.size(16.dp), tint = NavyPrimary)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Notes (${entry.comments.size})", color = NavyPrimary)
                        }
                        OutlinedButton(
                            onClick = {
                                waShareDraft = ShareService.versionUpdateMessage(
                                    versionCode = entry.versionCode,
                                    statusLabel = entry.status.label,
                                    projectName = entry.projectName
                                )
                            },
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, StatusSuccess),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("wa_share_version_${entry.id}")
                        ) {
                            Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(16.dp), tint = StatusSuccess)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Share", color = StatusSuccess)
                        }
                    }

                    // Collapsible Contextual Comment Thread
                    AnimatedVisibility(visible = isExpanded) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            HorizontalDivider(color = SurfaceMuted)
                            if (entry.comments.isEmpty()) {
                                Text(
                                    text = "No revision notes yet. Leave a note like \"Update Slide 6 chart\".",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextMuted
                                )
                            }
                            entry.comments.forEach { comment ->
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = SurfaceMuted,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(comment.author, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = NavyPrimary)
                                            Text(comment.timestamp, style = MaterialTheme.typography.labelSmall, color = TextMuted)
                                        }
                                        Text(comment.text, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                    }
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = commentDraft,
                                    onValueChange = { commentDraft = it },
                                    placeholder = { Text("Add revision note...") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = {
                                        if (commentDraft.isNotBlank()) {
                                            onAddVersionComment(entry.id, commentDraft)
                                            commentDraft = ""
                                        }
                                    },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(Icons.Outlined.Send, contentDescription = "Send revision note", tint = ElectricBlue)
                                }
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
    }

    if (showLogModal) {
        LogVersionDialog(
            nextVersionNumber = nextVersionNum,
            isPersonalMode = state.isPersonalMode,
            defaultContributor = activeOutcomeDraft?.contributor ?: state.user.fullName,
            initialStatus = activeOutcomeDraft?.defaultStatus ?: if (state.isPersonalMode) VersionStatus.DRAFT else VersionStatus.READY_FOR_REVIEW,
            initialDescription = activeOutcomeDraft?.defaultDescription ?: "",
            initialPlatform = activeOutcomeDraft?.defaultPlatform ?: "Google Docs",
            originLabel = activeOutcomeDraft?.originLabel,
            projectName = activeOutcomeDraft?.projectName ?: state.activeProject.name,
            onDismiss = {
                showLogModal = false
                activeOutcomeDraft = null
            },
            onSave = { contributor, platform, link, status, desc, origin ->
                onLogVersion(contributor, platform, link, status, desc, origin)
                showLogModal = false
                activeOutcomeDraft = null
            }
        )
    }

    versionToApprove?.let { entry ->
        ApproveAsMemberDialog(
            entry = entry,
            defaultApprover = state.user.fullName,
            members = state.teamMembers.map { it.name }.take(3).ifEmpty { listOf("Laura", "Nata", "Marvel") },
            onDismiss = { versionToApprove = null },
            onConfirm = { approver ->
                onApproveVersion(entry.id, approver)
                versionToApprove = null
            }
        )
    }

    waShareDraft?.let { draft ->
        WhatsAppShareDialog(
            initialMessage = draft,
            contextTitle = "Share Draft Status to WhatsApp",
            onDismiss = { waShareDraft = null },
            onToast = onLinkFallback
        )
    }
}

@Composable
private fun SourceTypeBadge(platform: String) {
    val (bg, fg, icon) = when {
        platform.contains("GitHub", ignoreCase = true) -> Triple(Color(0xFFEEF2FF), Color(0xFF3730A3), Icons.Outlined.Code)
        platform.contains("Slides", ignoreCase = true) -> Triple(StatusWarningBg, StatusWarning, Icons.Outlined.Slideshow)
        platform.contains("PDF", ignoreCase = true) -> Triple(StatusErrorBg, StatusError, Icons.Outlined.PictureAsPdf)
        else -> Triple(ElectricBlueSoft, ElectricBlue, Icons.Outlined.Description)
    }
    StatusBadge(text = platform, backgroundColor = bg, textColor = fg, icon = icon)
}

@Composable
private fun ApproveAsMemberDialog(
    entry: VersionEntry,
    defaultApprover: String,
    members: List<String>,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var selected by remember {
        mutableStateOf(
            members.firstOrNull { m -> entry.approvals.none { it.equals(m, ignoreCase = true) } } ?: defaultApprover
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Approve Snapshot ${entry.versionCode}", color = NavyPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Requires ${VersionEntry.REQUIRED_APPROVALS} distinct team members. Current consensus: ${entry.approvals.size}/${VersionEntry.REQUIRED_APPROVALS}" +
                        if (entry.approvals.isNotEmpty()) " (${entry.approvals.joinToString(", ")})" else ".",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                Text("Approve as:", style = MaterialTheme.typography.labelMedium, color = NavyPrimary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    members.forEach { member ->
                        val alreadyApproved = entry.approvals.any { it.equals(member, ignoreCase = true) }
                        FilterChip(
                            selected = selected == member,
                            onClick = { if (!alreadyApproved) selected = member },
                            enabled = !alreadyApproved,
                            label = { Text(if (alreadyApproved) "$member ✓" else member) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(selected) },
                colors = ButtonDefaults.buttonColors(containerColor = StatusSuccess)
            ) {
                Text("Confirm Approval")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LogVersionDialog(
    nextVersionNumber: Int,
    isPersonalMode: Boolean,
    defaultContributor: String,
    initialStatus: VersionStatus,
    initialDescription: String,
    initialPlatform: String,
    originLabel: String?,
    projectName: String,
    onDismiss: () -> Unit,
    onSave: (String, String, String, VersionStatus, String, String?) -> Unit
) {
    var contributor by remember { mutableStateOf(defaultContributor) }
    var platform by remember { mutableStateOf(initialPlatform.takeIf { it in snapshotSourceTypes } ?: "Google Docs") }
    var link by remember { mutableStateOf("https://docs.google.com/document/d/campusync-v$nextVersionNumber") }
    var status by remember {
        mutableStateOf(
            if (!isPersonalMode && initialStatus == VersionStatus.FINAL) VersionStatus.READY_FOR_REVIEW else initialStatus
        )
    }
    var description by remember { mutableStateOf(initialDescription) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val availableStatuses = if (isPersonalMode) {
        listOf(VersionStatus.DRAFT, VersionStatus.READY_FOR_REVIEW, VersionStatus.FINAL)
    } else {
        listOf(VersionStatus.DRAFT, VersionStatus.READY_FOR_REVIEW)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(if (isPersonalMode) "Save Draft V$nextVersionNumber" else "Log Snapshot V$nextVersionNumber", color = NavyPrimary)
                if (originLabel != null) {
                    StatusBadge(originLabel, CyanSoft, CyanDeepText, icon = Icons.Outlined.AutoAwesome)
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    if (isPersonalMode) "Personal Space: $projectName · You can mark Final directly"
                    else "Team: $projectName · Final requires 2 peer approvals",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted
                )
                OutlinedTextField(
                    value = contributor,
                    onValueChange = { contributor = it; errorMsg = null },
                    label = { Text("Contributor *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Source Type", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    snapshotSourceTypes.forEach { plat ->
                        FilterChip(selected = platform == plat, onClick = { platform = plat }, label = { Text(plat) })
                    }
                }
                OutlinedTextField(
                    value = link,
                    onValueChange = { link = it; errorMsg = null },
                    label = { Text("Snapshot Link *") },
                    isError = errorMsg != null && link.isBlank(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Initial Status", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    availableStatuses.forEach { st ->
                        FilterChip(selected = status == st, onClick = { status = st }, label = { Text(st.label) })
                    }
                }
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it; errorMsg = null },
                    label = { Text("Change Summary (What changed?) *") },
                    isError = errorMsg != null && description.isBlank(),
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                if (errorMsg != null) {
                    Text(errorMsg!!, style = MaterialTheme.typography.bodySmall, color = StatusError)
                }
            }
        },
        confirmButton = {
            PrimaryNavyButton(
                text = "Log V$nextVersionNumber",
                onClick = {
                    when {
                        contributor.isBlank() -> errorMsg = "Please enter the contributor name."
                        link.isBlank() || !link.startsWith("http") -> errorMsg = "Please enter a valid http(s) link."
                        description.isBlank() -> errorMsg = "Please describe what changed in this snapshot."
                        else -> onSave(contributor, platform, link, status, description, originLabel)
                    }
                }
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
