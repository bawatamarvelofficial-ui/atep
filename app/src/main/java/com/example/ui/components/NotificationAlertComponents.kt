package com.example.ui.components

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.AlertScope
import com.example.data.NotificationPermissionStatus
import com.example.ui.theme.*

/**
 * Returns a callback that requests POST_NOTIFICATIONS on Android 13+ (API 33+)
 * using ActivityResultContracts.RequestPermission, or reports true immediately on older OS versions.
 */
@Composable
fun rememberNotificationPermissionRequester(
    onResult: (Boolean) -> Unit
): () -> Unit {
    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = onResult
    )
    return {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            onResult(true)
        }
    }
}

@Composable
fun AlertPermissionBadge(status: NotificationPermissionStatus) {
    val (bg, fg, icon) = when (status) {
        NotificationPermissionStatus.ACTIVE ->
            Triple(StatusSuccessBg, StatusSuccess, Icons.Outlined.NotificationsActive)
        NotificationPermissionStatus.OFF ->
            Triple(SurfaceMuted, TextSecondary, Icons.Outlined.NotificationsOff)
        NotificationPermissionStatus.BLOCKED ->
            Triple(StatusWarningBg, StatusWarning, Icons.Outlined.NotificationsPaused)
    }
    StatusBadge(
        text = status.badgeLabel,
        backgroundColor = bg,
        textColor = fg,
        icon = icon
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ClassroomAlertsControlCard(
    permissionStatus: NotificationPermissionStatus,
    phoneAlertsEnabled: Boolean,
    alertScope: AlertScope,
    watchedCount: Int,
    onRequestPermission: () -> Unit,
    onToggleEnabled: (Boolean) -> Unit,
    onScopeChange: (AlertScope) -> Unit,
    onSendTest: () -> Unit,
    onOpenDeviceSettings: () -> Unit,
    modifier: Modifier = Modifier,
    showScopeInline: Boolean = true,
    onOpenAlertSettings: (() -> Unit)? = null
) {
    SectionCard(
        modifier = modifier.fillMaxWidth(),
        containerColor = CardWhite,
        borderColor = when (permissionStatus) {
            NotificationPermissionStatus.ACTIVE -> StatusSuccess.copy(alpha = 0.45f)
            NotificationPermissionStatus.BLOCKED -> StatusWarning.copy(alpha = 0.5f)
            NotificationPermissionStatus.OFF -> ElectricBlue.copy(alpha = 0.3f)
        }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = when (permissionStatus) {
                        NotificationPermissionStatus.ACTIVE -> Icons.Outlined.NotificationsActive
                        NotificationPermissionStatus.BLOCKED -> Icons.Outlined.NotificationsPaused
                        NotificationPermissionStatus.OFF -> Icons.Outlined.Notifications
                    },
                    contentDescription = null,
                    tint = when (permissionStatus) {
                        NotificationPermissionStatus.ACTIVE -> StatusSuccess
                        NotificationPermissionStatus.BLOCKED -> StatusWarning
                        NotificationPermissionStatus.OFF -> ElectricBlue
                    },
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = "Classroom Push Alerts",
                    style = MaterialTheme.typography.titleMedium,
                    color = NavyPrimary
                )
            }
            if (onOpenAlertSettings != null) {
                IconButton(
                    onClick = onOpenAlertSettings,
                    modifier = Modifier.testTag("open_alert_settings_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Tune,
                        contentDescription = "Alert Settings",
                        tint = ElectricBlue
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
        AlertPermissionBadge(permissionStatus)
        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = when (permissionStatus) {
                NotificationPermissionStatus.ACTIVE ->
                    "Real Android pop-up alerts enabled for Union 201–205 & Main 211. Filter below to prevent spam."
                NotificationPermissionStatus.BLOCKED ->
                    "Notifications are blocked in device settings. Open settings to enable lock-screen alerts, or use in-app banners."
                NotificationPermissionStatus.OFF ->
                    "Get instant phone pop-up alerts when a JIU classroom opens up or someone checks in."
            },
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary
        )

        Spacer(modifier = Modifier.height(10.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            when (permissionStatus) {
                NotificationPermissionStatus.ACTIVE -> {
                    OutlinedButton(
                        onClick = { onToggleEnabled(false) },
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, BorderLight),
                        modifier = Modifier.heightIn(min = 48.dp).testTag("disable_phone_alerts_button")
                    ) {
                        Icon(Icons.Outlined.NotificationsOff, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Pause Alerts", color = NavyPrimary)
                    }
                }
                NotificationPermissionStatus.BLOCKED -> {
                    Button(
                        onClick = onOpenDeviceSettings,
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = StatusWarning),
                        modifier = Modifier.heightIn(min = 48.dp).testTag("open_device_notif_settings_button")
                    ) {
                        Icon(Icons.Outlined.Settings, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Open Settings")
                    }
                }
                NotificationPermissionStatus.OFF -> {
                    Button(
                        onClick = {
                            if (!phoneAlertsEnabled) onRequestPermission()
                            else onToggleEnabled(true)
                        },
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue),
                        modifier = Modifier.heightIn(min = 48.dp).testTag("enable_phone_alerts_button")
                    ) {
                        Icon(Icons.Outlined.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Enable Phone Alerts")
                    }
                }
            }

            OutlinedButton(
                onClick = onSendTest,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, NavyPrimary),
                modifier = Modifier.heightIn(min = 48.dp).testTag("send_test_notification_button")
            ) {
                Icon(Icons.Outlined.Send, contentDescription = null, tint = NavyPrimary, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Send Test Notification", color = NavyPrimary)
            }
        }

        if (showScopeInline) {
            Spacer(modifier = Modifier.height(10.dp))
            Text("Notify Me About", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
            Spacer(modifier = Modifier.height(6.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AlertScope.entries.forEach { scope ->
                    val label = if (scope == AlertScope.WATCHED_ONLY) {
                        "${scope.label} ($watchedCount)"
                    } else scope.label
                    FilterChip(
                        selected = alertScope == scope,
                        onClick = { onScopeChange(scope) },
                        label = { Text(label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = NavyPrimary,
                            selectedLabelColor = Color.White
                        ),
                        modifier = Modifier.heightIn(min = 48.dp).testTag("alert_scope_${scope.name.lowercase()}")
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Tip: Native CAMPUSYNC alerts appear directly in your Android notification shade & lock screen.",
            style = MaterialTheme.typography.labelSmall,
            color = TextMuted
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AlertSettingsDialog(
    permissionStatus: NotificationPermissionStatus,
    alertScope: AlertScope,
    watchedCount: Int,
    onScopeChange: (AlertScope) -> Unit,
    onSendTest: () -> Unit,
    onOpenDeviceSettings: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("JIU Classroom Alert Settings", color = NavyPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                AlertPermissionBadge(permissionStatus)
                Text("Filter Alerts (Prevent Spam)", style = MaterialTheme.typography.titleSmall, color = NavyPrimary)
                AlertScope.entries.forEach { scope ->
                    val selected = alertScope == scope
                    Surface(
                        onClick = { onScopeChange(scope) },
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) ElectricBlueSoft else SurfaceMuted,
                        border = BorderStroke(1.dp, if (selected) ElectricBlue else BorderLight),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            RadioButton(selected = selected, onClick = { onScopeChange(scope) })
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (scope == AlertScope.WATCHED_ONLY) "${scope.label} ($watchedCount)" else scope.label,
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = NavyPrimary
                                )
                                Text(scope.description, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                            }
                        }
                    }
                }
                if (permissionStatus == NotificationPermissionStatus.BLOCKED) {
                    OutlinedButton(
                        onClick = onOpenDeviceSettings,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) {
                        Text("Open Android Notification Settings", color = StatusWarning)
                    }
                }
                OutlinedButton(
                    onClick = onSendTest,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Outlined.Send, contentDescription = null, modifier = Modifier.size(16.dp), tint = NavyPrimary)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Send Test Notification", color = NavyPrimary)
                }
                Text(
                    text = "Tip: Keep CAMPUSYNC notifications enabled on your phone lock screen so you never miss a newly available room.",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary)
            ) { Text("Done") }
        }
    )
}
