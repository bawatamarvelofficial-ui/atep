package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.*
import com.example.ui.components.CampusSyncLogo
import com.example.ui.components.PrimaryNavyButton
import com.example.ui.components.SectionCard
import com.example.ui.components.StatusBadge
import com.example.ui.theme.*

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AuthScreen(
    authMode: AuthMode,
    intakeYears: List<IntakeYearRecord>,
    onModeChange: (AuthMode) -> Unit,
    onBack: () -> Unit,
    onOpenIntakeTool: () -> Unit,
    onDemoLaura: () -> Unit,
    onLogin: (identifier: String, fallbackIntakeYear: Int) -> Unit,
    onSignUp: (fullName: String, studentId: String, email: String, majorCode: String, role: UserRole, intakeYear: Int) -> Unit,
    onForgotPassword: (String) -> Unit
) {
    var fullName by remember { mutableStateOf("") }
    var studentId by remember { mutableStateOf("052025001") }
    var identifier by remember { mutableStateOf("052025001") }
    var email by remember { mutableStateOf(SeedData.defaultUser.email) }
    var password by remember { mutableStateOf("••••••••") }
    var passwordVisible by remember { mutableStateOf(false) }
    var selectedMajorCode by remember { mutableStateOf("05") }
    var selectedRole by remember { mutableStateOf(UserRole.STUDENT) }
    var selectedIntakeYear by remember(intakeYears) {
        mutableStateOf(intakeYears.firstOrNull { it.year == 2025 }?.year ?: intakeYears.firstOrNull()?.year ?: 2025)
    }
    var formError by remember { mutableStateOf<String?>(null) }

    val loginParse = remember(identifier, intakeYears) { JiuIntakeRegistry.parseNim(identifier, intakeYears) }
    val signUpParse = remember(studentId, intakeYears) { JiuIntakeRegistry.parseNim(studentId, intakeYears) }

    LaunchedEffect(signUpParse) {
        if (signUpParse.major != null) selectedMajorCode = signUpParse.major.code
        if (signUpParse.intakeYear != null && intakeYears.any { it.year == signUpParse.intakeYear }) {
            selectedIntakeYear = signUpParse.intakeYear
        }
    }

    val submitAction = {
        when (authMode) {
            AuthMode.LOGIN -> {
                if (identifier.isBlank()) formError = "Enter your JIU NIM (e.g., 052025001) or campus email."
                else onLogin(identifier.trim(), selectedIntakeYear)
            }
            AuthMode.SIGN_UP -> {
                if (fullName.isBlank() || studentId.isBlank()) {
                    formError = "Please enter your full name and JIU Student ID (NIM)."
                } else {
                    onSignUp(
                        fullName.trim(),
                        studentId.trim(),
                        email.trim(),
                        selectedMajorCode,
                        selectedRole,
                        signUpParse.intakeYear ?: selectedIntakeYear
                    )
                }
            }
            AuthMode.FORGOT_PASSWORD -> {
                if (email.isBlank()) formError = "Please enter your campus email."
                else onForgotPassword(email.trim())
            }
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(AppBackground)
    ) {
        val isWide = maxWidth >= 700.dp

        if (isWide) {
            Row(modifier = Modifier.fillMaxSize()) {
                BrandingPanel(
                    onBack = onBack,
                    modifier = Modifier.weight(0.92f).fillMaxHeight()
                )
                Box(
                    modifier = Modifier
                        .weight(1.08f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState())
                        .windowInsetsPadding(WindowInsets.statusBars)
                        .windowInsetsPadding(WindowInsets.navigationBars)
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    AuthFormContent(
                        authMode = authMode,
                        fullName = fullName,
                        studentId = studentId,
                        identifier = identifier,
                        email = email,
                        password = password,
                        passwordVisible = passwordVisible,
                        selectedMajorCode = selectedMajorCode,
                        selectedRole = selectedRole,
                        intakeYears = intakeYears,
                        selectedIntakeYear = selectedIntakeYear,
                        loginParse = loginParse,
                        signUpParse = signUpParse,
                        formError = formError,
                        onFullNameChange = { fullName = it; formError = null },
                        onStudentIdChange = { studentId = it; formError = null },
                        onIdentifierChange = { identifier = it; formError = null },
                        onEmailChange = { email = it; formError = null },
                        onPasswordChange = { password = it; formError = null },
                        onTogglePassword = { passwordVisible = !passwordVisible },
                        onMajorChange = { selectedMajorCode = it },
                        onIntakeYearChange = { selectedIntakeYear = it },
                        onRoleChange = { selectedRole = it },
                        onModeChange = { onModeChange(it); formError = null },
                        onDemoLaura = onDemoLaura,
                        onQuickDemoNim = { nim -> identifier = nim; formError = null },
                        onOpenIntakeTool = onOpenIntakeTool,
                        onSubmit = submitAction,
                        modifier = Modifier.widthIn(max = 460.dp)
                    )
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .windowInsetsPadding(WindowInsets.navigationBars)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Brush.linearGradient(listOf(NavyDeep, NavyPrimary, NavySurface)))
                        .windowInsetsPadding(WindowInsets.statusBars)
                        .padding(horizontal = 20.dp, vertical = 18.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            IconButton(onClick = onBack, modifier = Modifier.testTag("auth_back_button")) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                            }
                            CampusSyncLogo(darkBackground = true, iconSize = 30.dp)
                        }
                        Text(
                            text = "Jakarta International University (JIU)",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = CyanAccent
                        )
                        Text(
                            text = "Personal Solo Study or Dynamic Team Workspaces — powered by SIAKAD NIM detection.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.8f)
                        )
                    }
                }
                Box(modifier = Modifier.fillMaxWidth().padding(18.dp), contentAlignment = Alignment.TopCenter) {
                    AuthFormContent(
                        authMode = authMode,
                        fullName = fullName,
                        studentId = studentId,
                        identifier = identifier,
                        email = email,
                        password = password,
                        passwordVisible = passwordVisible,
                        selectedMajorCode = selectedMajorCode,
                        selectedRole = selectedRole,
                        intakeYears = intakeYears,
                        selectedIntakeYear = selectedIntakeYear,
                        loginParse = loginParse,
                        signUpParse = signUpParse,
                        formError = formError,
                        onFullNameChange = { fullName = it; formError = null },
                        onStudentIdChange = { studentId = it; formError = null },
                        onIdentifierChange = { identifier = it; formError = null },
                        onEmailChange = { email = it; formError = null },
                        onPasswordChange = { password = it; formError = null },
                        onTogglePassword = { passwordVisible = !passwordVisible },
                        onMajorChange = { selectedMajorCode = it },
                        onIntakeYearChange = { selectedIntakeYear = it },
                        onRoleChange = { selectedRole = it },
                        onModeChange = { onModeChange(it); formError = null },
                        onDemoLaura = onDemoLaura,
                        onQuickDemoNim = { nim -> identifier = nim; formError = null },
                        onOpenIntakeTool = onOpenIntakeTool,
                        onSubmit = submitAction,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
private fun BrandingPanel(onBack: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .background(Brush.verticalGradient(listOf(NavyDeep, NavyPrimary, NavySurface)))
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(32.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                }
                Spacer(modifier = Modifier.width(6.dp))
                CampusSyncLogo(darkBackground = true, iconSize = 38.dp, showTagline = true)
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "One Campus.\nOne Connected\nExperience.",
                style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.ExtraBold),
                color = Color.White
            )
            Text(
                text = "Supports all 7 JIU SIAKAD Major Prefixes (01–07) for Solo Study Space and Dynamic Team Workspaces.",
                style = MaterialTheme.typography.bodyLarge,
                color = Color.White.copy(alpha = 0.78f)
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("IS (05) DEMO ACCOUNTS", style = MaterialTheme.typography.labelSmall, color = CyanAccent)
            Text("052025001 · Laura (IS – '25)", style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.85f))
            Text("052025002 · Nata (IS – '25)", style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.85f))
            Text("052024003 · Marvel (IS – '24)", style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.85f))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AuthFormContent(
    authMode: AuthMode,
    fullName: String,
    studentId: String,
    identifier: String,
    email: String,
    password: String,
    passwordVisible: Boolean,
    selectedMajorCode: String,
    selectedRole: UserRole,
    intakeYears: List<IntakeYearRecord>,
    selectedIntakeYear: Int,
    loginParse: NimParseResult,
    signUpParse: NimParseResult,
    formError: String?,
    onFullNameChange: (String) -> Unit,
    onStudentIdChange: (String) -> Unit,
    onIdentifierChange: (String) -> Unit,
    onEmailChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onTogglePassword: () -> Unit,
    onMajorChange: (String) -> Unit,
    onIntakeYearChange: (Int) -> Unit,
    onRoleChange: (UserRole) -> Unit,
    onModeChange: (AuthMode) -> Unit,
    onDemoLaura: () -> Unit,
    onQuickDemoNim: (String) -> Unit,
    onOpenIntakeTool: () -> Unit,
    onSubmit: () -> Unit,
    modifier: Modifier = Modifier
) {
    SectionCard(modifier = modifier, contentPadding = PaddingValues(20.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().background(SurfaceMuted, RoundedCornerShape(10.dp)).padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            listOf(AuthMode.LOGIN to "Login", AuthMode.SIGN_UP to "Sign Up").forEach { (mode, label) ->
                val selected = authMode == mode
                Surface(
                    onClick = { onModeChange(mode) },
                    modifier = Modifier.weight(1f).heightIn(min = 42.dp).testTag("auth_mode_${mode.name.lowercase()}"),
                    shape = RoundedCornerShape(8.dp),
                    color = if (selected) CardWhite else Color.Transparent,
                    shadowElevation = if (selected) 1.dp else 0.dp
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(label, style = MaterialTheme.typography.labelLarge, color = if (selected) NavyPrimary else TextSecondary)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))
        Text(authMode.title, style = MaterialTheme.typography.headlineMedium, color = NavyPrimary)
        Text(
            text = when (authMode) {
                AuthMode.LOGIN -> "Sign in with your JIU NIM (01–07 prefix auto-detected) or email."
                AuthMode.SIGN_UP -> "Register using your JIU SIAKAD prefix (01–07)."
                AuthMode.FORGOT_PASSWORD -> "Enter your registered email to receive a reset link."
            },
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary
        )

        Spacer(modifier = Modifier.height(14.dp))
        OutlinedCard(
            onClick = onDemoLaura,
            modifier = Modifier.fillMaxWidth().testTag("demo_laura_button"),
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.outlinedCardColors(containerColor = ElectricBlueSoft),
            border = BorderStroke(1.dp, ElectricBlue.copy(alpha = 0.35f))
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Instant Demo · IS (05)", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = ElectricBlue)
                    Text("Enter as Laura (052025001)", style = MaterialTheme.typography.titleMedium, color = NavyPrimary)
                }
                Icon(Icons.Outlined.Bolt, contentDescription = "Instant login", tint = ElectricBlue)
            }
        }

        if (authMode == AuthMode.LOGIN) {
            Spacer(modifier = Modifier.height(10.dp))
            Text("Quick-fill IS (05) Demo Accounts", style = MaterialTheme.typography.labelSmall, color = TextMuted)
            Spacer(modifier = Modifier.height(6.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("Laura '25" to "052025001", "Nata '25" to "052025002", "Marvel '24" to "052024003").forEach { (n, nim) ->
                    SuggestionChip(
                        onClick = { onQuickDemoNim(nim) },
                        label = { Text("$n ($nim)") },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        if (authMode == AuthMode.LOGIN) {
            OutlinedTextField(
                value = identifier,
                onValueChange = onIdentifierChange,
                label = { Text("JIU NIM or Campus Email") },
                leadingIcon = { Icon(Icons.Outlined.Badge, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("auth_email_input"),
                shape = RoundedCornerShape(12.dp)
            )
            loginParse.summaryLabel?.let { summary ->
                Spacer(modifier = Modifier.height(6.dp))
                StatusBadge(
                    text = summary,
                    backgroundColor = StatusSuccessBg,
                    textColor = StatusSuccess,
                    icon = Icons.Outlined.Verified
                )
            }
            if (loginParse.intakeYear == null) {
                Spacer(modifier = Modifier.height(8.dp))
                Text("Intake Year (Angkatan) Fallback", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    intakeYears.sortedBy { it.year }.forEach { rec ->
                        FilterChip(
                            selected = selectedIntakeYear == rec.year,
                            onClick = { onIntakeYearChange(rec.year) },
                            label = { Text(rec.year.toString()) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }
            }
        } else if (authMode == AuthMode.SIGN_UP) {
            OutlinedTextField(
                value = fullName,
                onValueChange = onFullNameChange,
                label = { Text("Full Name *") },
                leadingIcon = { Icon(Icons.Outlined.Person, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("auth_name_input"),
                shape = RoundedCornerShape(12.dp)
            )
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedTextField(
                value = studentId,
                onValueChange = onStudentIdChange,
                label = { Text("JIU Student ID / NIM (01–07 prefix) *") },
                leadingIcon = { Icon(Icons.Outlined.Badge, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            )
            signUpParse.summaryLabel?.let { summary ->
                Spacer(modifier = Modifier.height(6.dp))
                StatusBadge(
                    text = summary,
                    backgroundColor = StatusSuccessBg,
                    textColor = StatusSuccess,
                    icon = Icons.Outlined.School
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedTextField(
                value = email,
                onValueChange = onEmailChange,
                label = { Text("University Email") },
                leadingIcon = { Icon(Icons.Outlined.Email, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text("JIU Major (SIAKAD Prefix 01–07)", style = MaterialTheme.typography.labelMedium, color = NavyPrimary)
            Spacer(modifier = Modifier.height(6.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                JiuMajorRegistry.allMajors.forEach { major ->
                    FilterChip(
                        selected = selectedMajorCode == major.code,
                        onClick = { onMajorChange(major.code) },
                        label = { Text("${major.code} ${major.shortCode}") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = NavyPrimary,
                            selectedLabelColor = Color.White
                        ),
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text("Intake Year (Angkatan)", style = MaterialTheme.typography.labelMedium, color = NavyPrimary)
            Spacer(modifier = Modifier.height(4.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                intakeYears.sortedBy { it.year }.forEach { rec ->
                    FilterChip(
                        selected = selectedIntakeYear == rec.year,
                        onClick = { onIntakeYearChange(rec.year) },
                        label = { Text(rec.angkatanLabel) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ElectricBlue,
                            selectedLabelColor = Color.White
                        ),
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text("Select Role", style = MaterialTheme.typography.labelMedium, color = NavyPrimary)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                UserRole.entries.forEach { role ->
                    FilterChip(
                        selected = selectedRole == role,
                        onClick = { onRoleChange(role) },
                        label = { Text(role.displayName) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }
        } else {
            OutlinedTextField(
                value = email,
                onValueChange = onEmailChange,
                label = { Text("University Email") },
                leadingIcon = { Icon(Icons.Outlined.Email, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            )
        }

        if (authMode != AuthMode.FORGOT_PASSWORD) {
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedTextField(
                value = password,
                onValueChange = onPasswordChange,
                label = { Text("Password") },
                leadingIcon = { Icon(Icons.Outlined.Lock, contentDescription = null) },
                trailingIcon = {
                    IconButton(onClick = onTogglePassword) {
                        Icon(
                            if (passwordVisible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                            contentDescription = "Toggle password visibility"
                        )
                    }
                },
                visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("auth_password_input"),
                shape = RoundedCornerShape(12.dp)
            )
        }

        if (formError != null) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(formError, style = MaterialTheme.typography.bodySmall, color = StatusError)
        }

        if (authMode == AuthMode.LOGIN) {
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                TextButton(onClick = { onModeChange(AuthMode.FORGOT_PASSWORD) }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text("Forgot password?", color = ElectricBlue, style = MaterialTheme.typography.labelMedium)
                }
            }
        } else {
            Spacer(modifier = Modifier.height(14.dp))
        }

        PrimaryNavyButton(
            text = when (authMode) {
                AuthMode.LOGIN -> "Sign In to CAMPUSYNC"
                AuthMode.SIGN_UP -> "Create Account"
                AuthMode.FORGOT_PASSWORD -> "Send Reset Link"
            },
            onClick = onSubmit,
            modifier = Modifier.fillMaxWidth(),
            testTag = "auth_submit_button"
        )
        if (authMode == AuthMode.FORGOT_PASSWORD) {
            TextButton(onClick = { onModeChange(AuthMode.LOGIN) }, modifier = Modifier.align(Alignment.CenterHorizontally).heightIn(min = 48.dp)) {
                Text("Back to Login", color = ElectricBlue)
            }
        }
        if (authMode == AuthMode.LOGIN) {
            Spacer(modifier = Modifier.height(8.dp))
            HorizontalDivider(color = SurfaceMuted)
            TextButton(
                onClick = onOpenIntakeTool,
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .heightIn(min = 48.dp)
                    .testTag("auth_open_intake_tool")
            ) {
                Icon(Icons.Outlined.Lock, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Third-Party / Admin Portal (Cek & Kelola Angkatan)",
                    color = TextSecondary,
                    style = MaterialTheme.typography.labelMedium
                )
            }
        }
    }
}
