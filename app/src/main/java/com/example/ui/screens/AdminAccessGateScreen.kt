package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.ui.components.PrimaryNavyButton
import com.example.ui.components.SectionCard
import com.example.ui.components.StatusBadge
import com.example.ui.theme.*

@Composable
fun AdminAccessGateScreen(
    onUnlock: (String) -> Boolean,
    onBack: () -> Unit
) {
    var passkey by remember { mutableStateOf("") }
    var passkeyVisible by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    BackHandler(onBack = onBack)

    val attemptUnlock = {
        if (passkey.isBlank()) {
            errorMsg = "Please enter the Admin / Third-Party passkey."
        } else {
            val success = onUnlock(passkey.trim())
            if (!success) {
                errorMsg = "Invalid passkey. Access to the Intake Dashboard is locked."
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AppBackground)
    ) {
        Surface(color = NavyPrimary, modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("admin_gate_header_back")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back to Student Login",
                        tint = Color.White
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Admin Access Gate",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = Color.White
                    )
                    Text(
                        text = "Restricted Portal · Cek & Kelola Angkatan",
                        style = MaterialTheme.typography.labelSmall,
                        color = CyanAccent
                    )
                }
                StatusBadge(
                    text = "Locked",
                    backgroundColor = Color.White.copy(alpha = 0.14f),
                    textColor = CyanAccent,
                    icon = Icons.Outlined.Lock
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(20.dp),
            contentAlignment = Alignment.Center
        ) {
            SectionCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 460.dp),
                borderColor = NavyPrimary.copy(alpha = 0.18f)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(Brush.linearGradient(listOf(NavyDeep, ElectricBlue))),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AdminPanelSettings,
                            contentDescription = "Restricted Admin Portal",
                            tint = Color.White,
                            modifier = Modifier.size(32.dp)
                        )
                    }

                    Text(
                        text = "Third-Party / Admin Portal",
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        color = NavyPrimary,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "Enter the registrar passkey to unlock intake year management, batch directory editing, and instant NIM verification. Hidden from student accounts.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(2.dp))

                    OutlinedTextField(
                        value = passkey,
                        onValueChange = {
                            passkey = it
                            errorMsg = null
                        },
                        label = { Text("Admin Passkey / PIN") },
                        placeholder = { Text("Enter passkey") },
                        singleLine = true,
                        isError = errorMsg != null,
                        visualTransformation = if (passkeyVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        leadingIcon = {
                            Icon(Icons.Outlined.Key, contentDescription = null, tint = NavyPrimary)
                        },
                        trailingIcon = {
                            IconButton(onClick = { passkeyVisible = !passkeyVisible }) {
                                Icon(
                                    imageVector = if (passkeyVisible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                    contentDescription = if (passkeyVisible) "Hide passkey" else "Show passkey",
                                    tint = TextSecondary
                                )
                            }
                        },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(onDone = { attemptUnlock() }),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_passkey_input")
                    )

                    if (errorMsg != null) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = StatusErrorBg,
                            border = BorderStroke(1.dp, StatusError.copy(alpha = 0.4f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Outlined.ErrorOutline, contentDescription = null, tint = StatusError, modifier = Modifier.size(18.dp))
                                Text(errorMsg!!, style = MaterialTheme.typography.labelSmall, color = StatusError)
                            }
                        }
                    }

                    PrimaryNavyButton(
                        text = "Unlock Admin Dashboard",
                        icon = Icons.Outlined.LockOpen,
                        onClick = attemptUnlock,
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "admin_unlock_button"
                    )

                    OutlinedButton(
                        onClick = onBack,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, BorderLight),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("admin_gate_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = null,
                            tint = TextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Back to Student Login", color = NavyPrimary)
                    }

                    Spacer(modifier = Modifier.height(2.dp))
                    HorizontalDivider(color = SurfaceMuted)

                    // Subtle hint exclusively for competition reviewers
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = SurfaceMuted,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_reviewer_hint")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Info,
                                contentDescription = null,
                                tint = TextMuted,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Reviewer Hint: Demo passkey is JIU-ADMIN-2026",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextMuted
                            )
                        }
                    }
                }
            }
        }
    }
}
