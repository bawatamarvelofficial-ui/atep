package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.AlertScope
import com.example.data.CampusSyncUiState
import com.example.data.JiuIntakeRegistry
import com.example.data.JiuMajorRegistry
import com.example.data.UserProfile
import com.example.data.UserRole
import com.example.ui.components.ClassroomAlertsControlCard
import com.example.ui.components.PrimaryNavyButton
import com.example.ui.components.SectionCard
import com.example.ui.components.StatusBadge
import com.example.ui.components.UserAvatarCircle
import com.example.ui.components.rememberNotificationPermissionRequester
import com.example.ui.theme.*

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileSettingsScreen(
    state: CampusSyncUiState,
    onSaveProfile: (UserProfile) -> Unit,
    onResetDemoData: () -> Unit,
    onLogout: () -> Unit,
    onNotificationPermissionResult: (Boolean) -> Unit,
    onTogglePhoneAlerts: (Boolean) -> Unit,
    onAlertScopeChange: (AlertScope) -> Unit,
    onSendTestNotification: () -> Unit,
    onOpenDeviceNotificationSettings: () -> Unit
) {
    val user = state.user
    val requestNotificationPermission = rememberNotificationPermissionRequester(onNotificationPermissionResult)
    var fullName by remember(user) { mutableStateOf(user.fullName) }
    var studentId by remember(user) { mutableStateOf(user.studentId) }
    var university by remember(user) { mutableStateOf(user.university) }
    var selectedMajorCode by remember(user) { mutableStateOf(user.majorCode) }
    var selectedIntakeYear by remember(user) { mutableStateOf(user.intakeYear) }
    var academicYear by remember(user) { mutableStateOf(user.academicYear) }
    var email by remember(user) { mutableStateOf(user.email) }
    var selectedRole by remember(user) { mutableStateOf(user.role) }
    var showResetConfirm by remember { mutableStateOf(false) }

    val selectedMajor = JiuMajorRegistry.findByCode(selectedMajorCode) ?: JiuMajorRegistry.defaultIsMajor
    val parsedFromNim = remember(studentId, state.intakeYears) { JiuIntakeRegistry.parseNim(studentId, state.intakeYears) }

    LaunchedEffect(parsedFromNim) {
        if (parsedFromNim.major != null) selectedMajorCode = parsedFromNim.major.code
        if (parsedFromNim.intakeYear != null && state.intakeYears.any { it.year == parsedFromNim.intakeYear }) {
            selectedIntakeYear = parsedFromNim.intakeYear
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(AppBackground),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Profile & Settings", style = MaterialTheme.typography.headlineMedium, color = NavyPrimary)
                Text("Supports all 7 JIU SIAKAD major prefixes (01–07) with NIM auto-detection.", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
            }
        }

        item {
            SectionCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    UserAvatarCircle(name = fullName.ifBlank { "L" }, size = 56.dp)
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(fullName.ifBlank { "Laura" }, style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold), color = NavyPrimary)
                        Text("${selectedRole.displayName} · $studentId", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            StatusBadge(selectedMajor.displayLabel, ElectricBlueSoft, ElectricBlue, icon = Icons.Outlined.School)
                            StatusBadge("Angkatan $selectedIntakeYear", NavyPrimary, CyanAccent)
                        }
                    }
                }
            }
        }

        item {
            SectionCard {
                Text("Academic Profile", style = MaterialTheme.typography.titleLarge, color = NavyPrimary)
                Spacer(modifier = Modifier.height(12.dp))
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = fullName,
                        onValueChange = { fullName = it },
                        label = { Text("Full Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("profile_name_input"),
                        shape = RoundedCornerShape(12.dp)
                    )
                    OutlinedTextField(
                        value = studentId,
                        onValueChange = { studentId = it },
                        label = { Text("JIU Student ID / NIM (01–07 prefix)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    )
                    parsedFromNim.summaryLabel?.let { summary ->
                        StatusBadge(
                            text = summary,
                            backgroundColor = StatusSuccessBg,
                            textColor = StatusSuccess,
                            icon = Icons.Outlined.Verified
                        )
                    }
                    Text("JIU Major Registry (01–07)", style = MaterialTheme.typography.titleSmall, color = NavyPrimary)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        JiuMajorRegistry.allMajors.forEach { m ->
                            FilterChip(
                                selected = selectedMajorCode == m.code,
                                onClick = { selectedMajorCode = m.code },
                                label = { Text(m.displayLabel) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = NavyPrimary,
                                    selectedLabelColor = Color.White
                                ),
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }
                    Text("Intake Year (Angkatan)", style = MaterialTheme.typography.titleSmall, color = NavyPrimary)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        state.intakeYears.sortedBy { it.year }.forEach { rec ->
                            FilterChip(
                                selected = selectedIntakeYear == rec.year,
                                onClick = { selectedIntakeYear = rec.year },
                                label = { Text("${rec.year} · ${rec.status.label}") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ElectricBlue,
                                    selectedLabelColor = Color.White
                                ),
                                modifier = Modifier.heightIn(min = 48.dp).testTag("profile_intake_chip_${rec.year}")
                            )
                        }
                    }
                    OutlinedTextField(
                        value = university,
                        onValueChange = { university = it },
                        label = { Text("University") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    )
                    OutlinedTextField(
                        value = academicYear,
                        onValueChange = { academicYear = it },
                        label = { Text("Academic Year") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    )
                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it },
                        label = { Text("Email") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    )

                    Text("Campus Role", style = MaterialTheme.typography.titleSmall, color = NavyPrimary)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        UserRole.entries.forEach { role ->
                            FilterChip(
                                selected = selectedRole == role,
                                onClick = { selectedRole = role },
                                label = { Text(role.displayName) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = NavyPrimary,
                                    selectedLabelColor = Color.White
                                ),
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }

                    var profileError by remember { mutableStateOf<String?>(null) }
                    if (profileError != null) {
                        Text(profileError!!, style = MaterialTheme.typography.bodySmall, color = StatusError)
                    }
                    PrimaryNavyButton(
                        text = "Save Profile Changes",
                        icon = Icons.Outlined.Save,
                        onClick = {
                            when {
                                fullName.isBlank() -> profileError = "Full name cannot be empty."
                                email.isBlank() || !email.contains("@") -> profileError = "Please enter a valid email address."
                                else -> {
                                    profileError = null
                                    onSaveProfile(
                                        UserProfile(
                                            fullName = fullName.trim(),
                                            studentId = studentId.trim(),
                                            university = university.trim(),
                                            major = selectedMajor.name,
                                            majorCode = selectedMajor.code,
                                            academicYear = academicYear.trim(),
                                            email = email.trim(),
                                            role = selectedRole,
                                            intakeYear = selectedIntakeYear
                                        )
                                    )
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "save_profile_button"
                    )
                }
            }
        }

        item {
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
                showScopeInline = true,
                modifier = Modifier.testTag("settings_alerts_card")
            )
        }

        item {
            SectionCard(borderColor = StatusError.copy(alpha = 0.35f)) {
                Text("Demo Controls", style = MaterialTheme.typography.titleMedium, color = NavyPrimary)
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    "Restore all FAQs, rooms, Personal Study Space, and IS (05) Group Assignment demo records.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = { showResetConfirm = true },
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, StatusError),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("reset_demo_data_button")
                    ) {
                        Icon(Icons.Outlined.RestartAlt, contentDescription = null, tint = StatusError, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Reset Demo Data", color = StatusError, maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = onLogout,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, BorderLight),
                        modifier = Modifier.heightIn(min = 48.dp).testTag("settings_logout_button")
                    ) {
                        Icon(Icons.Outlined.Logout, contentDescription = null, tint = NavyPrimary, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Logout", color = NavyPrimary)
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
    }

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            title = { Text("Reset Demo Data?", color = NavyPrimary) },
            text = { Text("This clears locally saved edits and restores the initial Laura (052025001 · '25), Nata (052025002 · '25), and Marvel (052024003 · '24) sample data.") },
            confirmButton = {
                Button(
                    onClick = { onResetDemoData(); showResetConfirm = false },
                    colors = ButtonDefaults.buttonColors(containerColor = StatusError)
                ) { Text("Reset") }
            },
            dismissButton = { TextButton(onClick = { showResetConfirm = false }) { Text("Cancel") } }
        )
    }
}
