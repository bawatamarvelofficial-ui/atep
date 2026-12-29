package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.*
import com.example.ui.components.AdminLiveRoomBoard
import com.example.ui.components.PrimaryNavyButton
import com.example.ui.components.SectionCard
import com.example.ui.components.StatusBadge
import com.example.ui.components.UserAvatarCircle
import com.example.ui.theme.*

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun IntakeRegistryScreen(
    state: CampusSyncUiState,
    showStandaloneBackBar: Boolean,
    onBack: () -> Unit,
    onAddOrUpdateYear: (year: Int, status: IntakeStatus, label: String) -> Unit,
    onUpdateYearStatus: (year: Int, status: IntakeStatus) -> Unit,
    onUpsertStudent: (RegisteredStudent) -> Unit,
    onUpdateStudentYear: (nim: String, newYear: Int) -> Unit,
    onDeleteStudent: (nim: String) -> Unit,
    onImportBulk: (String) -> Int,
    onAdminUpdateRoom: (String, RoomStatus, String?, String?, Long?, Long?, String, Boolean) -> Unit,
    onAdminForceRelease: (String) -> Unit,
    onAdminResetAllLocks: () -> Unit,
    onResolveFlag: (String, Boolean) -> Unit,
    onToast: (String) -> Unit
) {
    val clipboard = LocalClipboardManager.current
    var activeTab by remember { mutableStateOf("Years") }
    var showBulkImportDialog by remember { mutableStateOf(false) }

    // Pressing hardware/system Back locks the Admin Portal and returns to Student Login
    BackHandler(onBack = onBack)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AppBackground)
    ) {
        // Standalone Third-Party / Admin Portal Header
        Surface(color = NavyPrimary, modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("intake_standalone_back")
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Log Out / Back to Student Login",
                            tint = Color.White
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Third-Party / Admin Intake Dashboard",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Portal Administrasi Angkatan · ${state.syncMode.badgeText}",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (state.syncMode == SyncMode.LIVE_SUPABASE) Color(0xFF6EE7B7) else Color(0xFFFCD34D),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                OutlinedButton(
                    onClick = onBack,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.45f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp)
                        .heightIn(min = 48.dp)
                        .testTag("admin_portal_logout_button")
                ) {
                    Icon(
                        Icons.AutoMirrored.Outlined.Logout,
                        contentDescription = null,
                        tint = CyanAccent,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Log Out / Back to Student Login",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        maxLines = 1
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(CardWhite)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Changes immediately sync to Student Login & Sign Up intake selectors (${state.intakeYears.sortedBy { it.year }.joinToString(", ") { it.year.toString() }}).",
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    "Years" to "A. Intake Years (${state.intakeYears.size})",
                    "Directory" to "B. Directory (${state.registeredStudents.size})",
                    "Verifier" to "C. Batch Verifier",
                    "Rooms" to if (state.unreadRoomFlagsCount > 0) "D. Room Board (${state.unreadRoomFlagsCount}!)" else "D. Room Board"
                ).forEach { (key, label) ->
                    FilterChip(
                        selected = activeTab == key,
                        onClick = { activeTab = key },
                        label = {
                            Text(
                                text = label,
                                color = if (activeTab == key) Color.White else if (key == "Rooms" && state.unreadRoomFlagsCount > 0) StatusError else NavyPrimary
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = NavyPrimary,
                            selectedLabelColor = Color.White,
                            containerColor = if (key == "Rooms" && state.unreadRoomFlagsCount > 0) StatusErrorBg else SurfaceMuted
                        ),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("intake_tab_${key.lowercase()}")
                    )
                }
            }
        }
        HorizontalDivider(color = BorderLight)

        Box(modifier = Modifier.weight(1f).windowInsetsPadding(WindowInsets.navigationBars)) {
            when (activeTab) {
                "Years" -> IntakeYearsManagerTab(
                    state = state,
                    onAddOrUpdateYear = onAddOrUpdateYear,
                    onUpdateYearStatus = onUpdateYearStatus
                )
                "Directory" -> StudentDirectoryTab(
                    state = state,
                    onUpsertStudent = onUpsertStudent,
                    onUpdateStudentYear = onUpdateStudentYear,
                    onDeleteStudent = onDeleteStudent,
                    onOpenBulkImport = { showBulkImportDialog = true },
                    onExportCsv = {
                        val csv = JiuIntakeRegistry.exportStudentsCsv(state.registeredStudents)
                        clipboard.setText(AnnotatedString(csv))
                        onToast("Copied CSV (${state.registeredStudents.size} students) to clipboard")
                    }
                )
                "Rooms" -> AdminLiveRoomBoard(
                    state = state,
                    onAdminUpdateRoom = onAdminUpdateRoom,
                    onAdminForceRelease = onAdminForceRelease,
                    onAdminResetAllLocks = onAdminResetAllLocks,
                    onResolveFlag = onResolveFlag,
                    onToast = onToast
                )
                else -> BatchVerifierTab(state = state)
            }
        }
    }

    if (showBulkImportDialog) {
        BulkImportStudentsDialog(
            onDismiss = { showBulkImportDialog = false },
            onImport = { raw ->
                val count = onImportBulk(raw)
                if (count > 0) showBulkImportDialog = false
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BatchVerifierTab(state: CampusSyncUiState) {
    var query by remember { mutableStateOf("052024003") }
    val trimmed = query.trim()

    val matchedStudents = remember(trimmed, state.registeredStudents) {
        if (trimmed.isEmpty()) state.registeredStudents.sortedBy { it.nim }
        else state.registeredStudents.filter {
            it.nim.contains(trimmed, ignoreCase = true) ||
                it.fullName.contains(trimmed, ignoreCase = true) ||
                it.intakeYear.toString() == trimmed
        }.sortedBy { it.nim }
    }
    val autoParsed = remember(trimmed, state.intakeYears) {
        if (trimmed.all { it.isDigit() } && trimmed.length >= 6) {
            JiuIntakeRegistry.parseNim(trimmed, state.intakeYears)
        } else null
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionCard {
                Text("Instant Student Batch Verifier", style = MaterialTheme.typography.titleLarge, color = NavyPrimary)
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    "Cek Angkatan Mahasiswa — Search any NIM ([MM][YYYY][NNN]) or student name. Academic standing is auto-calculated for ${JiuIntakeRegistry.CURRENT_REFERENCE_YEAR}.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text("Search NIM or Student Name") },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { query = "" }) {
                                Icon(Icons.Outlined.Close, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("batch_verifier_search_input")
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text("Quick Verify Samples", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                Spacer(modifier = Modifier.height(4.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf("052024003", "052025001", "052026012", "062025014").forEach { sampleNim ->
                        SuggestionChip(
                            onClick = { query = sampleNim },
                            label = { Text(sampleNim) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }
            }
        }

        if (matchedStudents.isEmpty() && autoParsed != null && (autoParsed.major != null || autoParsed.intakeYear != null)) {
            item {
                val yr = autoParsed.intakeYear
                SectionCard(borderColor = ElectricBlue.copy(alpha = 0.5f), containerColor = ElectricBlueSoft) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        StatusBadge("Auto-Parsed NIM (Not in Directory)", CardWhite, ElectricBlue, icon = Icons.Outlined.AutoAwesome)
                        if (yr != null) {
                            StatusBadge(
                                text = if (autoParsed.isYearRegistered) "Registered Batch" else "Unregistered Year",
                                backgroundColor = if (autoParsed.isYearRegistered) StatusSuccessBg else StatusWarningBg,
                                textColor = if (autoParsed.isYearRegistered) StatusSuccess else StatusWarning
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("NIM $trimmed", style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold), color = NavyPrimary)
                    Spacer(modifier = Modifier.height(4.dp))
                    if (autoParsed.major != null) {
                        Text("Major: ${autoParsed.major.displayLabel}", style = MaterialTheme.typography.bodyMedium, color = NavyPrimary)
                    }
                    if (yr != null) {
                        Text("Intake Year: Angkatan $yr", style = MaterialTheme.typography.bodyMedium, color = NavyPrimary)
                        Spacer(modifier = Modifier.height(6.dp))
                        StatusBadge(
                            text = "Standing: ${JiuIntakeRegistry.academicStanding(yr)}",
                            backgroundColor = NavyPrimary,
                            textColor = CyanAccent,
                            icon = Icons.Outlined.School
                        )
                    }
                }
            }
        } else if (matchedStudents.isEmpty()) {
            item {
                SectionCard {
                    Text("No matching student found for \"$trimmed\".", style = MaterialTheme.typography.titleSmall, color = NavyPrimary)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        "Enter a valid JIU NIM format like 052026012 to auto-parse, or register the student in the Directory tab.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }
        } else {
            items(matchedStudents, key = { it.nim }) { student ->
                val standing = JiuIntakeRegistry.academicStanding(student.intakeYear)
                val intakeRecord = state.intakeYears.firstOrNull { it.year == student.intakeYear }
                VerifiedStudentCard(student = student, standing = standing, intakeStatus = intakeRecord?.status)
            }
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun VerifiedStudentCard(
    student: RegisteredStudent,
    standing: String,
    intakeStatus: IntakeStatus?
) {
    SectionCard(borderColor = StatusSuccess.copy(alpha = 0.45f)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            UserAvatarCircle(name = student.fullName, size = 44.dp)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(student.fullName, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = NavyPrimary)
                Text("NIM ${student.nim}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }
            StatusBadge("Verified", StatusSuccessBg, StatusSuccess, icon = Icons.Outlined.Verified)
        }
        Spacer(modifier = Modifier.height(10.dp))
        HorizontalDivider(color = SurfaceMuted)
        Spacer(modifier = Modifier.height(10.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            StatusBadge(student.major.displayLabel, ElectricBlueSoft, ElectricBlue, icon = Icons.Outlined.School)
            StatusBadge("Angkatan ${student.intakeYear}", CyanSoft, CyanDeepText, icon = Icons.Outlined.CalendarToday)
            StatusBadge(standing, NavyPrimary, CyanAccent)
            if (intakeStatus != null) {
                val (sBg, sFg) = intakeStatusColors(intakeStatus)
                StatusBadge(intakeStatus.label, sBg, sFg)
            }
        }
        if (student.notes.isNotBlank()) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(student.notes, style = MaterialTheme.typography.labelSmall, color = TextMuted)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun IntakeYearsManagerTab(
    state: CampusSyncUiState,
    onAddOrUpdateYear: (year: Int, status: IntakeStatus, label: String) -> Unit,
    onUpdateYearStatus: (year: Int, status: IntakeStatus) -> Unit
) {
    var yearText by remember { mutableStateOf("2027") }
    var labelText by remember { mutableStateOf("") }
    var selectedStatus by remember { mutableStateOf(IntakeStatus.UPCOMING) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionCard {
                Text("Add / Update Intake Year", style = MaterialTheme.typography.titleLarge, color = NavyPrimary)
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    "Newly registered years immediately appear in Sign Up, Profile settings, and live NIM auto-detection.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = yearText,
                    onValueChange = { yearText = it.filter { ch -> ch.isDigit() }.take(4); errorMsg = null },
                    label = { Text("Intake Year (e.g., 2027) *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("intake_year_input")
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = labelText,
                    onValueChange = { labelText = it },
                    label = { Text("Optional Label (e.g., Incoming 2027)") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text("Batch Status", style = MaterialTheme.typography.labelMedium, color = NavyPrimary)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    IntakeStatus.entries.forEach { status ->
                        FilterChip(
                            selected = selectedStatus == status,
                            onClick = { selectedStatus = status },
                            label = { Text(status.label) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }
                if (errorMsg != null) {
                    Text(errorMsg!!, style = MaterialTheme.typography.bodySmall, color = StatusError)
                }
                Spacer(modifier = Modifier.height(8.dp))
                PrimaryNavyButton(
                    text = "Save Intake Year",
                    icon = Icons.Outlined.AddCircleOutline,
                    onClick = {
                        val yr = yearText.toIntOrNull()
                        if (yr == null || yr !in 2000..2099) {
                            errorMsg = "Enter a valid 4-digit year (e.g., 2027)."
                        } else {
                            onAddOrUpdateYear(yr, selectedStatus, labelText)
                            labelText = ""
                            yearText = (yr + 1).toString()
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "add_intake_year_button"
                )
            }
        }

        item {
            Text(
                text = "Registered Intake Years (${state.intakeYears.size})",
                style = MaterialTheme.typography.titleMedium,
                color = NavyPrimary
            )
        }

        items(state.intakeYears.sortedBy { it.year }, key = { it.year }) { rec ->
            val studentCount = state.registeredStudents.count { it.intakeYear == rec.year }
            val (sBg, sFg) = intakeStatusColors(rec.status)
            SectionCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = rec.displayLabel,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = NavyPrimary
                        )
                        Text(
                            text = "${JiuIntakeRegistry.academicStanding(rec.year)} · $studentCount student(s)",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                    StatusBadge(rec.status.label, sBg, sFg)
                }
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    IntakeStatus.entries.forEach { status ->
                        FilterChip(
                            selected = rec.status == status,
                            onClick = { onUpdateYearStatus(rec.year, status) },
                            label = { Text(status.label) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StudentDirectoryTab(
    state: CampusSyncUiState,
    onUpsertStudent: (RegisteredStudent) -> Unit,
    onUpdateStudentYear: (nim: String, newYear: Int) -> Unit,
    onDeleteStudent: (nim: String) -> Unit,
    onOpenBulkImport: () -> Unit,
    onExportCsv: () -> Unit
) {
    var studentName by remember { mutableStateOf("") }
    var studentNim by remember { mutableStateOf("") }
    var selectedMajorCode by remember { mutableStateOf("05") }
    var selectedYear by remember(state.intakeYears) {
        mutableStateOf(state.intakeYears.firstOrNull { it.year == 2025 }?.year ?: state.intakeYears.first().year)
    }
    var notes by remember { mutableStateOf("") }
    var formError by remember { mutableStateOf<String?>(null) }

    val parsed = remember(studentNim, state.intakeYears) {
        JiuIntakeRegistry.parseNim(studentNim, state.intakeYears)
    }
    LaunchedEffect(parsed) {
        if (parsed.major != null) selectedMajorCode = parsed.major.code
        if (parsed.intakeYear != null && state.intakeYears.any { it.year == parsed.intakeYear }) {
            selectedYear = parsed.intakeYear
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionCard {
                Text("Register / Update Student", style = MaterialTheme.typography.titleLarge, color = NavyPrimary)
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = studentName,
                    onValueChange = { studentName = it; formError = null },
                    label = { Text("Student Full Name *") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("register_student_name_input")
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = studentNim,
                    onValueChange = { studentNim = it.filter { ch -> ch.isDigit() }; formError = null },
                    label = { Text("JIU NIM [MM][YYYY][NNN] *") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("register_student_nim_input")
                )
                parsed.summaryLabel?.let { summary ->
                    Spacer(modifier = Modifier.height(6.dp))
                    StatusBadge(summary, StatusSuccessBg, StatusSuccess, icon = Icons.Outlined.Verified)
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text("Major (01–07)", style = MaterialTheme.typography.labelMedium, color = NavyPrimary)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    JiuMajorRegistry.allMajors.forEach { m ->
                        FilterChip(
                            selected = selectedMajorCode == m.code,
                            onClick = { selectedMajorCode = m.code },
                            label = { Text("${m.code} ${m.shortCode}") },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text("Intake Year (Angkatan)", style = MaterialTheme.typography.labelMedium, color = NavyPrimary)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    state.intakeYears.sortedBy { it.year }.forEach { yr ->
                        FilterChip(
                            selected = selectedYear == yr.year,
                            onClick = { selectedYear = yr.year },
                            label = { Text(yr.year.toString()) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes (optional)") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                if (formError != null) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(formError!!, style = MaterialTheme.typography.bodySmall, color = StatusError)
                }
                Spacer(modifier = Modifier.height(10.dp))
                PrimaryNavyButton(
                    text = "Register Student",
                    icon = Icons.Outlined.PersonAdd,
                    onClick = {
                        when {
                            studentName.isBlank() -> formError = "Enter the student's full name."
                            studentNim.length < 4 -> formError = "Enter a valid NIM (e.g., 052026015)."
                            else -> {
                                onUpsertStudent(
                                    RegisteredStudent(
                                        nim = studentNim.trim(),
                                        fullName = studentName.trim(),
                                        majorCode = selectedMajorCode,
                                        intakeYear = selectedYear,
                                        notes = notes.trim()
                                    )
                                )
                                studentName = ""
                                studentNim = ""
                                notes = ""
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "register_student_submit_button"
                )
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onOpenBulkImport,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, ElectricBlue),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("bulk_import_students_button")
                ) {
                    Icon(Icons.Outlined.UploadFile, contentDescription = null, tint = ElectricBlue, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Import CSV/JSON", color = ElectricBlue, maxLines = 1)
                }
                OutlinedButton(
                    onClick = onExportCsv,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, NavyPrimary),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("export_csv_students_button")
                ) {
                    Icon(Icons.Outlined.ContentCopy, contentDescription = null, tint = NavyPrimary, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Copy CSV", color = NavyPrimary, maxLines = 1)
                }
            }
        }

        items(state.registeredStudents.sortedBy { it.nim }, key = { it.nim }) { student ->
            var yearMenuExpanded by remember { mutableStateOf(false) }
            SectionCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    UserAvatarCircle(name = student.fullName, size = 38.dp)
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(student.fullName, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = NavyPrimary)
                        Text("NIM ${student.nim} · ${student.major.displayLabel}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    }
                    IconButton(onClick = { onDeleteStudent(student.nim) }) {
                        Icon(Icons.Outlined.DeleteOutline, contentDescription = "Remove ${student.fullName}", tint = StatusError)
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = JiuIntakeRegistry.academicStanding(student.intakeYear),
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                    Box {
                        OutlinedButton(
                            onClick = { yearMenuExpanded = true },
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, ElectricBlue.copy(alpha = 0.5f)),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("Angkatan ${student.intakeYear}", color = ElectricBlue)
                            Icon(Icons.Outlined.ArrowDropDown, contentDescription = "Change intake year", tint = ElectricBlue)
                        }
                        DropdownMenu(
                            expanded = yearMenuExpanded,
                            onDismissRequest = { yearMenuExpanded = false }
                        ) {
                            state.intakeYears.sortedBy { it.year }.forEach { yr ->
                                DropdownMenuItem(
                                    text = { Text("${yr.year} · ${yr.status.label}") },
                                    onClick = {
                                        onUpdateStudentYear(student.nim, yr.year)
                                        yearMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }
    }
}

@Composable
private fun BulkImportStudentsDialog(
    onDismiss: () -> Unit,
    onImport: (String) -> Unit
) {
    var rawText by remember {
        mutableStateOf("052026015,Dina Pratiwi,05,2026\n042024008,Bima Santoso,04,2024")
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Bulk Import Students (CSV / JSON)", color = NavyPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Paste CSV rows (nim,fullName,majorCode,intakeYear) or a JSON array.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                OutlinedTextField(
                    value = rawText,
                    onValueChange = { rawText = it },
                    minLines = 5,
                    modifier = Modifier.fillMaxWidth().testTag("bulk_import_textarea")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onImport(rawText) },
                colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary)
            ) {
                Text("Import")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

private fun intakeStatusColors(status: IntakeStatus): Pair<Color, Color> {
    return when (status) {
        IntakeStatus.ACTIVE -> StatusSuccessBg to StatusSuccess
        IntakeStatus.UPCOMING -> ElectricBlueSoft to ElectricBlue
        IntakeStatus.GRADUATED -> SurfaceMuted to TextSecondary
    }
}
