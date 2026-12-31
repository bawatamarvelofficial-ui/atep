package com.example.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.data.CampusyncRepository
import com.example.data.RoomRow


class CampusSyncViewModel(application: Application) : AndroidViewModel(application) {
    private val dataService: DataService = CampusDataService(application.applicationContext)
    private val supabaseRepo = CampusyncRepository()

    var supabaseRooms by mutableStateOf<List<RoomRow>>(emptyList())
        private set
    var supabaseStatus by mutableStateOf("Belum terhubung ke Supabase")
        private set
    var isSupabaseLoading by mutableStateOf(false)
        private set
    var currentSupabaseRole by mutableStateOf<String?>(null)
        private set

    fun testLoginAndLoadRooms(email: String, password: String) {
        viewModelScope.launch {
            isSupabaseLoading = true
            supabaseStatus = "Menghubungkan..."
            try {
                val profile = supabaseRepo.signIn(email.trim(), password)
                currentSupabaseRole = profile.role
                supabaseRooms = supabaseRepo.fetchRooms()
                supabaseStatus = "Login sukses (${profile.role}), ${supabaseRooms.size} ruang terbaca."
            } catch (e: Exception) {
                supabaseStatus = friendlyError(e)
            } finally {
                isSupabaseLoading = false
            }
        }
    }
    private fun friendlyError(e: Exception): String {
        val raw = e.message.orEmpty()
        return when {
            raw.contains("invalid_credentials", ignoreCase = true) ||
                    raw.contains("Invalid login credentials", ignoreCase = true) ->
                "Email atau kata sandi tidak cocok."
            raw.contains("Unable to resolve host", ignoreCase = true) ||
                    raw.contains("ConnectException", ignoreCase = true) ||
                    raw.contains("timeout", ignoreCase = true) ->
                "Koneksi internet bermasalah. Coba lagi."
            raw.contains("row-level security", ignoreCase = true) ||
                    raw.contains("permission denied", ignoreCase = true) ->
                "Akun ini tidak memiliki izin untuk aksi tersebut."
            else -> "Permintaan gagal. Periksa koneksi atau coba ulang."
        }
    }

    fun refreshRooms() {
        viewModelScope.launch {
            isSupabaseLoading = true
            try {
                supabaseRooms = supabaseRepo.fetchRooms()
                supabaseStatus = "${supabaseRooms.size} ruang diperbarui."
            } catch (e: Exception) {
                android.util.Log.e("Supabase", "Aksi ruang gagal", e)
                supabaseStatus = friendlyError(e)
            } finally {
                isSupabaseLoading = false
            }
        }
    }

    fun signOutSupabase() {
        viewModelScope.launch {
            try {
                supabaseRepo.signOut()
            } finally {
                currentSupabaseRole = null
                supabaseRooms = emptyList()
                supabaseStatus = "Berhasil keluar."
            }
        }
    }


    fun onCheckInRoom(roomId: String, durationMinutes: Int = 60, note: String? = null) {
        viewModelScope.launch {
            try {
                supabaseRepo.checkInRoom(roomId, durationMinutes, note)
                supabaseRooms = supabaseRepo.fetchRooms()
                supabaseStatus = "Check-In tersimpan di Supabase."
            } catch (e: Exception) {
                supabaseStatus = "Check-In gagal: ${e.message}"
            }
        }
    }

    fun onEndRoomSession(roomId: String) {
        viewModelScope.launch {
            try {
                supabaseRepo.endRoomSession(roomId)
                supabaseRooms = supabaseRepo.fetchRooms()
                supabaseStatus = "Sesi ruang diakhiri."
            } catch (e: Exception) {
                supabaseStatus = "Gagal mengakhiri sesi: ${e.message}"
            }
        }
    }

    fun onSubmitRoomReport(roomId: String, message: String) {
        viewModelScope.launch {
            try {
                supabaseRepo.submitRoomReport(roomId, message)
                supabaseStatus = "Laporan terkirim ke Admin."
            } catch (e: Exception) {
                supabaseStatus = "Gagal kirim laporan: ${e.message}"
            }
        }
    }
    private val notificationService = CampusNotificationService(application.applicationContext)

    private val _uiState = MutableStateFlow(
        (dataService.loadState() ?: CampusSyncUiState(syncMode = dataService.syncMode)).let { loaded ->
            loaded.copy(
                alertPermissionStatus = notificationService.getPermissionStatus(
                    userEnabledPref = loaded.phoneAlertsEnabled,
                    hasRequestedBefore = loaded.hasRequestedAlertPermission
                )
            )
        }
    )
    val uiState: StateFlow<CampusSyncUiState> = _uiState.asStateFlow()

    init {
        startRoomExpiryTicker()
    }

    /**
     * Live background ticker every 5s:
     * 1) Refreshes countdown badges on checked-in JIU rooms.
     * 2) Automatically reverts rooms back to AVAILABLE once end time passes.
     */
    private fun startRoomExpiryTicker() {
        viewModelScope.launch {
            while (true) {
                delay(5000)
                val now = System.currentTimeMillis()
                val snapshot = _uiState.value
                val currentRooms = snapshot.rooms
                val expiredRooms = currentRooms.filter {
                    it.status != RoomStatus.AVAILABLE &&
                        it.checkedInUntilEpochMs != null &&
                        it.checkedInUntilEpochMs <= now
                }
                // Fire ~10-minute session expiry reminder once per active booking/lock
                val endingSoonRooms = currentRooms.filter { r ->
                    r.status != RoomStatus.AVAILABLE &&
                        r.id !in snapshot.remindedRoomIds &&
                        r.checkedInUntilEpochMs != null &&
                        (r.checkedInUntilEpochMs - now) in 1L..(10L * 60L * 1000L)
                }

                if (expiredRooms.isNotEmpty()) {
                    val wibNow = currentWibLabel(now)
                    val names = expiredRooms.joinToString(", ") { it.name.substringAfter("– ").trim() }
                    val expiredIds = expiredRooms.map { it.id }.toSet()
                    updateAndPersist("$names released back to Available (auto-expired)") { state ->
                        val logEntries = expiredRooms.map { r ->
                            RoomHistoryItem(
                                id = "rh-exp-${r.id}-$now",
                                timestampLabel = wibNow,
                                actorLabel = "Auto-Expiry",
                                statusLabel = "Available",
                                summary = "${r.name.substringAfter("– ").trim()} auto-released after scheduled end time"
                            )
                        }
                        val updatedRooms = state.rooms.map { r ->
                            if (r.id in expiredIds) {
                                val h = RoomHistoryItem(
                                    id = "h-exp-${r.id}-$now",
                                    timestampLabel = wibNow,
                                    actorLabel = "Auto-Expiry",
                                    statusLabel = "Available",
                                    summary = "Session/lock expired automatically at $wibNow"
                                )
                                r.copy(
                                    status = RoomStatus.AVAILABLE,
                                    reservedBy = null,
                                    checkedInGroup = null,
                                    checkedInOwnerName = null,
                                    checkedInBatchBadge = null,
                                    checkedInUntilLabel = null,
                                    checkedInUntilEpochMs = null,
                                    startTimeLabel = null,
                                    startEpochMs = null,
                                    endTimeLabel = null,
                                    reasonLabel = null,
                                    boundSlotLabel = null,
                                    statusNote = null,
                                    verifiedByAdmin = false,
                                    statusSource = "UNVERIFIED",
                                    reportedEmptyBy = null,
                                    reportedEmptyAtEpochMs = null,
                                    lastReportedBy = "Auto-Expiry",
                                    lastReportedEpochMs = now,
                                    recentHistory = (listOf(h) + r.recentHistory).take(5)
                                )
                            } else r
                        }
                        val newNotifs = expiredRooms.map { r ->
                            AppNotification(
                                id = "n-exp-${r.id}-$now",
                                title = "${r.name.substringAfter("– ").trim()} is now Available",
                                body = "${r.name} automatically reverted to Available after its scheduled window ended.",
                                timeLabel = wibNow,
                                unread = true,
                                category = NotificationCategory.ROOM_OPENED,
                                roomId = r.id
                            )
                        }
                        state.copy(
                            nowEpochMs = now,
                            rooms = updatedRooms,
                            roomActivityLog = (logEntries + state.roomActivityLog).take(30),
                            remindedRoomIds = state.remindedRoomIds - expiredIds,
                            notifications = newNotifs + state.notifications
                        )
                    }
                    expiredRooms.forEach { r ->
                        val shortName = r.name.substringAfter("– ").trim()
                        dispatchRoomAlert(
                            roomId = r.id,
                            title = "$shortName is now Available!",
                            body = "Just released on ${r.building} ${r.floor}. Tap to check in now.",
                            isAvailableAlert = true
                        )
                    }
                } else if (endingSoonRooms.isNotEmpty()) {
                    val wibNow = currentWibLabel(now)
                    val newIds = endingSoonRooms.map { it.id }.toSet()
                    updateAndPersist(null) { state ->
                        val reminderNotifs = endingSoonRooms.map { r ->
                            val shortName = r.name.substringAfter("– ").trim()
                            val minsLeft = (((r.checkedInUntilEpochMs ?: now) - now) / 60_000L).coerceAtLeast(1L)
                            AppNotification(
                                id = "n-soon-${r.id}-$now",
                                title = "$shortName ends in $minsLeft min",
                                body = "Reminder: scheduled session ends at ${r.endTimeLabel ?: r.checkedInUntilLabel ?: wibNow}. Wrap up or extend soon.",
                                timeLabel = wibNow,
                                unread = true,
                                category = NotificationCategory.SESSION_ENDING,
                                roomId = r.id
                            )
                        }
                        state.copy(
                            nowEpochMs = now,
                            remindedRoomIds = state.remindedRoomIds + newIds,
                            notifications = reminderNotifs + state.notifications
                        )
                    }
                    endingSoonRooms.forEach { r ->
                        val shortName = r.name.substringAfter("– ").trim()
                        val minsLeft = (((r.checkedInUntilEpochMs ?: now) - now) / 60_000L).coerceAtLeast(1L)
                        dispatchRoomAlert(
                            roomId = r.id,
                            title = "$shortName ending in $minsLeft min",
                            body = "Session ends at ${r.endTimeLabel ?: r.checkedInUntilLabel ?: "soon"}.",
                            isAvailableAlert = false
                        )
                    }
                } else {
                    _uiState.update { it.copy(nowEpochMs = now) }
                }
            }
        }
    }

    // ---------------------------------------------------------
    // Native Notification Engine & Smart Watch Room Subscriptions
    // ---------------------------------------------------------
    fun refreshNotificationPermissionStatus() {
        _uiState.update { current ->
            current.copy(
                alertPermissionStatus = notificationService.getPermissionStatus(
                    userEnabledPref = current.phoneAlertsEnabled,
                    hasRequestedBefore = current.hasRequestedAlertPermission
                )
            )
        }
    }

    fun onNotificationPermissionResult(granted: Boolean) {
        updateAndPersist(
            toastText = if (granted) "Phone alerts active for JIU classrooms" else "Permission denied — using in-app alert banners"
        ) { state ->
            val enabled = granted
            state.copy(
                phoneAlertsEnabled = enabled,
                hasRequestedAlertPermission = true,
                alertPermissionStatus = notificationService.getPermissionStatus(
                    userEnabledPref = enabled,
                    hasRequestedBefore = true
                )
            )
        }
    }

    fun setPhoneAlertsEnabled(enabled: Boolean) {
        updateAndPersist(
            toastText = if (enabled) "Phone alerts active" else "Phone alerts paused"
        ) { state ->
            state.copy(
                phoneAlertsEnabled = enabled,
                alertPermissionStatus = notificationService.getPermissionStatus(
                    userEnabledPref = enabled,
                    hasRequestedBefore = state.hasRequestedAlertPermission
                )
            )
        }
    }

    fun setAlertScope(scope: AlertScope) {
        updateAndPersist("Alert filter: ${scope.label}") { state ->
            state.copy(alertScope = scope)
        }
    }

    fun toggleWatchRoom(roomId: String) {
        val roomName = _uiState.value.rooms.firstOrNull { it.id == roomId }?.name?.substringAfter("– ")?.trim() ?: "Room"
        val willWatch = roomId !in _uiState.value.watchedRoomIds
        updateAndPersist(
            if (willWatch) "Watching $roomName — you'll be notified on changes" else "Stopped watching $roomName"
        ) { state ->
            val updated = if (willWatch) state.watchedRoomIds + roomId else state.watchedRoomIds - roomId
            state.copy(watchedRoomIds = updated)
        }
    }

    fun openDeviceNotificationSettings() {
        notificationService.openAppNotificationSettings()
    }

    fun sendTestNotification() {
        val title = "Union 204 is now Available!"
        val body = "Test alert from CAMPUSYNC · Tap to open JIU Classroom Finder."
        val deliveredToOs = notificationService.sendNotification(
            title = title,
            body = body,
            roomId = "r-u204"
        )
        _uiState.update { state ->
            state.copy(
                systemBannerAlert = SystemAlertBanner(
                    id = System.currentTimeMillis(),
                    title = title,
                    body = if (deliveredToOs) "Delivered to your Android notification bar!" else "$body (in-app fallback)",
                    roomId = "r-u204",
                    isAvailableAlert = true
                ),
                notifications = listOf(
                    AppNotification(
                        id = "n-test-${System.currentTimeMillis()}",
                        title = "Test Alert Sent",
                        body = if (deliveredToOs) "Check your Android notification shade." else "In-app banner shown (OS permission blocked/off).",
                        timeLabel = "Just now",
                        unread = true
                    )
                ) + state.notifications
            )
        }
        showToast(
            if (deliveredToOs) "Test notification sent to notification bar!"
            else "Alerts blocked/off — showing in-app alert banner"
        )
    }

    fun dismissSystemBanner() {
        _uiState.update { it.copy(systemBannerAlert = null) }
    }

    fun openRoomFromNotification(roomId: String?) {
        _uiState.update { state ->
            state.copy(
                isAuthenticated = true,
                currentScreen = AppScreen.CLASSROOM_FINDER,
                highlightedRoomId = roomId ?: state.highlightedRoomId,
                systemBannerAlert = null
            )
        }
    }

    private fun dispatchRoomAlert(
        roomId: String,
        title: String,
        body: String,
        isAvailableAlert: Boolean
    ) {
        val state = _uiState.value
        if (state.alertScope == AlertScope.MUTED) return
        val matchesScope = state.alertScope == AlertScope.ALL_ROOMS || roomId in state.watchedRoomIds
        if (!matchesScope) return

        val shouldSendOs = state.phoneAlertsEnabled && notificationService.hasSystemPermission()
        if (shouldSendOs) {
            notificationService.sendNotification(title = title, body = body, roomId = roomId)
        }
        // Always surface non-intrusive mobile-style in-app banner fallback if alerts are enabled or room is watched
        if (state.phoneAlertsEnabled || roomId in state.watchedRoomIds) {
            _uiState.update { current ->
                current.copy(
                    systemBannerAlert = SystemAlertBanner(
                        id = System.currentTimeMillis(),
                        title = title,
                        body = body,
                        roomId = roomId,
                        isAvailableAlert = isAvailableAlert
                    )
                )
            }
        }
    }

    fun clearAllNotifications() {
        updateAndPersist("Notification Center cleared") { state ->
            state.copy(notifications = emptyList())
        }
    }

    fun simulateTenMinWarning() {
        val now = System.currentTimeMillis()
        val wibNow = currentWibLabel(now)
        val activeRoom = _uiState.value.rooms.firstOrNull { it.status == RoomStatus.OCCUPIED }
            ?: _uiState.value.rooms.firstOrNull { it.status != RoomStatus.AVAILABLE }
            ?: _uiState.value.rooms.firstOrNull()
        val shortName = activeRoom?.name?.substringAfter("– ")?.trim() ?: "Union 204"
        val roomId = activeRoom?.id ?: "r-u204"
        val title = "$shortName ends in 10 min (Demo Reminder)"
        val body = "Your scheduled room window ends in ~10 minutes. Finish up or release early so peers can use it."
        updateAndPersist("Simulated 10-minute session reminder for $shortName") { state ->
            state.copy(
                notifications = listOf(
                    AppNotification(
                        id = "n-sim10-$now",
                        title = title,
                        body = body,
                        timeLabel = wibNow,
                        unread = true,
                        category = NotificationCategory.SESSION_ENDING,
                        roomId = roomId
                    )
                ) + state.notifications,
                systemBannerAlert = SystemAlertBanner(
                    id = now,
                    title = title,
                    body = body,
                    roomId = roomId,
                    isAvailableAlert = false
                )
            )
        }
        if (_uiState.value.phoneAlertsEnabled && notificationService.hasSystemPermission()) {
            notificationService.sendNotification(title = title, body = body, roomId = roomId)
        }
    }

    fun completeOnboarding() {
        updateAndPersist(null) { state ->
            state.copy(hasCompletedOnboarding = true)
        }
    }

    fun replayOnboarding() {
        _uiState.update { it.copy(hasCompletedOnboarding = false) }
    }

    fun openHelpGuide(sectionId: String? = null) {
        _uiState.update {
            it.copy(
                currentScreen = AppScreen.HELP_GUIDE,
                activeGuideSectionId = sectionId
            )
        }
    }

    fun toggleGuideSectionDone(sectionId: String) {
        updateAndPersist(null) { state ->
            val updated = if (sectionId in state.completedGuideSections) {
                state.completedGuideSections - sectionId
            } else {
                state.completedGuideSections + sectionId
            }
            state.copy(completedGuideSections = updated)
        }
    }

    private fun updateAndPersist(
        toastText: String? = null,
        isError: Boolean = false,
        transform: (CampusSyncUiState) -> CampusSyncUiState
    ) {
        _uiState.update { current ->
            val updated = transform(current).copy(
                syncMode = dataService.syncMode,
                nowEpochMs = System.currentTimeMillis()
            )
            dataService.saveState(updated, broadcastEvent = toastText)
            if (toastText != null) {
                updated.copy(toast = ToastMessage(System.currentTimeMillis(), toastText, isError))
            } else updated
        }
    }

    fun clearToast() {
        _uiState.update { it.copy(toast = null) }
    }

    fun showToast(message: String, isError: Boolean = false) {
        _uiState.update {
            it.copy(toast = ToastMessage(System.currentTimeMillis(), message, isError))
        }
    }

    fun navigateTo(screen: AppScreen) {
        _uiState.update { state ->
            // Strict RBAC: students can never jump straight into Intake Registry without unlocking Admin Gate
            if (screen == AppScreen.INTAKE_REGISTRY && !state.isAdminPortalUnlocked) {
                return@update state.copy(currentScreen = AppScreen.ADMIN_PORTAL_GATE)
            }
            val authRequired = screen in setOf(
                AppScreen.DASHBOARD,
                AppScreen.FAQ_HUB,
                AppScreen.TIMETABLE,
                AppScreen.CLASSROOM_FINDER,
                AppScreen.VERSION_TRACKER,
                AppScreen.WORKSPACE,
                AppScreen.SETTINGS
            )
            state.copy(
                currentScreen = screen,
                isAuthenticated = if (authRequired) true else state.isAuthenticated
            )
        }
    }

    fun openAdminPortalGate() {
        _uiState.update { state ->
            state.copy(
                currentScreen = if (state.isAdminPortalUnlocked) AppScreen.INTAKE_REGISTRY else AppScreen.ADMIN_PORTAL_GATE
            )
        }
    }

    fun unlockAdminPortal(passkey: String): Boolean {
        val valid = passkey.trim().equals(DEMO_ADMIN_PASSKEY, ignoreCase = false)
        return if (valid) {
            _uiState.update { state ->
                state.copy(
                    isAdminPortalUnlocked = true,
                    currentScreen = AppScreen.INTAKE_REGISTRY,
                    toast = ToastMessage(System.currentTimeMillis(), "Third-Party / Admin Portal unlocked")
                )
            }
            true
        } else {
            showToast("Invalid admin passkey", isError = true)
            false
        }
    }

    fun lockAndExitAdminPortal() {
        _uiState.update { state ->
            state.copy(
                isAdminPortalUnlocked = false,
                currentScreen = AppScreen.AUTH,
                authMode = AuthMode.LOGIN,
                toast = ToastMessage(System.currentTimeMillis(), "Admin Portal locked · Back to Student Login")
            )
        }
    }

    fun navigateBack(): Boolean {
        val state = _uiState.value
        val current = state.currentScreen
        return when (current) {
            AppScreen.LANDING -> false
            AppScreen.ADMIN_PORTAL_GATE -> {
                _uiState.update { it.copy(currentScreen = AppScreen.AUTH, authMode = AuthMode.LOGIN) }
                true
            }
            AppScreen.INTAKE_REGISTRY -> {
                _uiState.update {
                    it.copy(
                        isAdminPortalUnlocked = false,
                        currentScreen = AppScreen.AUTH,
                        authMode = AuthMode.LOGIN
                    )
                }
                true
            }
            AppScreen.AUTH, AppScreen.DASHBOARD -> {
                _uiState.update { it.copy(currentScreen = AppScreen.LANDING) }
                true
            }
            else -> {
                _uiState.update { it.copy(currentScreen = AppScreen.DASHBOARD) }
                true
            }
        }
    }

    fun setAuthMode(mode: AuthMode) {
        _uiState.update { it.copy(authMode = mode) }
    }

    fun signInDemoLaura() {
        updateAndPersist("Entered as Laura (Demo)") { state ->
            state.copy(
                isAuthenticated = true,
                user = SeedData.defaultUser,
                currentScreen = AppScreen.DASHBOARD
            )
        }
    }

    fun switchDemoPersona(name: String, role: UserRole) {
        val email = "${name.lowercase(Locale.getDefault())}.is@jiu.ac.id"
        updateAndPersist("Active profile: $name (${role.displayName})") { state ->
            state.copy(
                user = state.user.copy(
                    fullName = name,
                    email = email,
                    role = role
                )
            )
        }
    }

    fun login(identifier: String, fallbackIntakeYear: Int = 2025) {
        val trimmed = identifier.trim()
        val currentState = _uiState.value
        val matchedStudent = currentState.registeredStudents.firstOrNull {
            it.nim.equals(trimmed, ignoreCase = true) ||
                (it.email.isNotBlank() && it.email.equals(trimmed, ignoreCase = true))
        }
        val matchedDemo = SeedData.defaultTeamMembers.firstOrNull {
            it.studentId.equals(trimmed, ignoreCase = true) ||
                it.email.equals(trimmed, ignoreCase = true)
        }
        val parsedNim = JiuIntakeRegistry.parseNim(trimmed, currentState.intakeYears)
        val newUser = if (matchedStudent != null) {
            val major = matchedStudent.major
            UserProfile(
                fullName = matchedStudent.fullName,
                studentId = matchedStudent.nim,
                university = SeedData.UNIVERSITY_NAME,
                major = major.name,
                majorCode = major.code,
                academicYear = "${matchedStudent.intakeYear}/${matchedStudent.intakeYear + 1}",
                email = matchedStudent.email.ifBlank {
                    "${matchedStudent.fullName.lowercase(Locale.getDefault())}.${major.shortCode.lowercase(Locale.getDefault())}@jiu.ac.id"
                },
                role = if (matchedDemo?.isLeader == true) UserRole.TEAM_LEADER else UserRole.STUDENT,
                intakeYear = matchedStudent.intakeYear
            )
        } else if (matchedDemo != null) {
            UserProfile(
                fullName = matchedDemo.name,
                studentId = matchedDemo.studentId,
                university = SeedData.UNIVERSITY_NAME,
                major = matchedDemo.majorName,
                majorCode = matchedDemo.majorCode,
                academicYear = "${matchedDemo.intakeYear}/${matchedDemo.intakeYear + 1}",
                email = matchedDemo.email,
                role = if (matchedDemo.isLeader) UserRole.TEAM_LEADER else UserRole.STUDENT,
                intakeYear = matchedDemo.intakeYear
            )
        } else if (parsedNim.major != null) {
            val detectedMajor = parsedNim.major
            val resolvedYear = parsedNim.intakeYear ?: fallbackIntakeYear
            val existingName = currentState.user.fullName.ifBlank { "Student" }
            UserProfile(
                fullName = existingName,
                studentId = trimmed,
                university = SeedData.UNIVERSITY_NAME,
                major = detectedMajor.name,
                majorCode = detectedMajor.code,
                academicYear = "$resolvedYear/${resolvedYear + 1}",
                email = "${existingName.lowercase(Locale.getDefault())}.${detectedMajor.shortCode.lowercase(Locale.getDefault())}@jiu.ac.id",
                role = UserRole.STUDENT,
                intakeYear = resolvedYear
            )
        } else {
            val cleanName = trimmed.substringBefore("@")
                .replace(".", " ")
                .replaceFirstChar { it.uppercase() }
                .ifBlank { "Laura" }
            currentState.user.copy(fullName = cleanName, email = trimmed, intakeYear = fallbackIntakeYear)
        }
        updateAndPersist("Signed in as ${newUser.fullName} (${newUser.majorBadge} · ${newUser.batchBadge})") { state ->
            state.copy(
                isAuthenticated = true,
                user = newUser,
                selectedProjectId = SeedData.PERSONAL_WORKSPACE_ID,
                currentScreen = AppScreen.DASHBOARD
            )
        }
    }

    fun signUp(
        fullName: String,
        studentId: String,
        email: String,
        majorCode: String,
        role: UserRole,
        intakeYear: Int = 2025
    ) {
        val currentYears = _uiState.value.intakeYears
        val parsed = JiuIntakeRegistry.parseNim(studentId, currentYears)
        val major = parsed.major
            ?: JiuMajorRegistry.findByCode(majorCode)
            ?: JiuMajorRegistry.defaultIsMajor
        val resolvedYear = parsed.intakeYear ?: intakeYear
        val cleanName = fullName.trim().ifBlank { "Student" }
        val cleanNim = studentId.trim().ifBlank { "${major.code}${resolvedYear}099" }
        val cleanEmail = email.trim().ifBlank {
            "${cleanName.lowercase(Locale.getDefault()).replace(" ", ".")}@jiu.ac.id"
        }
        val newProfile = UserProfile(
            fullName = cleanName,
            studentId = cleanNim,
            university = SeedData.UNIVERSITY_NAME,
            major = major.name,
            majorCode = major.code,
            academicYear = "$resolvedYear/${resolvedYear + 1}",
            email = cleanEmail,
            role = role,
            intakeYear = resolvedYear
        )
        val registryEntry = RegisteredStudent(
            nim = cleanNim,
            fullName = cleanName,
            majorCode = major.code,
            intakeYear = resolvedYear,
            email = cleanEmail,
            notes = "Registered via Sign Up"
        )
        updateAndPersist("Account created: $cleanName (${major.badgeLabel} · Angkatan $resolvedYear)") { state ->
            val updatedRegistry = (state.registeredStudents.filterNot { it.nim == cleanNim } + registryEntry)
                .sortedBy { it.nim }
            state.copy(
                isAuthenticated = true,
                user = newProfile,
                registeredStudents = updatedRegistry,
                selectedProjectId = SeedData.PERSONAL_WORKSPACE_ID,
                projects = state.projects.map { p ->
                    if (p.isPersonal) {
                        p.copy(
                            courseOrEvent = "Personal · ${major.name} (${major.code}) · Angkatan $resolvedYear",
                            members = listOf(
                                TeamMember(
                                    name = cleanName,
                                    role = role.displayName,
                                    email = cleanEmail,
                                    initials = cleanName.first().uppercase(),
                                    studentId = cleanNim,
                                    majorCode = major.code,
                                    majorName = major.name,
                                    isLeader = true,
                                    intakeYear = resolvedYear
                                )
                            )
                        )
                    } else p
                },
                currentScreen = AppScreen.DASHBOARD
            )
        }
    }

    fun sendResetLink(email: String) {
        _uiState.update {
            it.copy(
                authMode = AuthMode.LOGIN,
                toast = ToastMessage(System.currentTimeMillis(), "Reset link sent to ${email.ifBlank { "your email" }}")
            )
        }
    }

    fun logout() {
        updateAndPersist("Signed out safely") { state ->
            state.copy(
                isAuthenticated = false,
                isAdminPortalUnlocked = false,
                currentScreen = AppScreen.LANDING,
                authMode = AuthMode.LOGIN
            )
        }
    }

    fun updateGlobalSearch(query: String) {
        _uiState.update { it.copy(globalSearchQuery = query) }
    }

    fun markAllNotificationsRead() {
        updateAndPersist("All notifications marked as read") { state ->
            state.copy(notifications = state.notifications.map { it.copy(unread = false) })
        }
    }

    fun dismissDashboardResetBanner() {
        updateAndPersist { state -> state.copy(showDashboardResetBanner = false) }
    }

    // ---------------------------------------------------------
    // Dual-Mode Switcher & Dynamic Team Workspaces
    // ---------------------------------------------------------
    fun selectProject(projectId: String) {
        val project = _uiState.value.projects.firstOrNull { it.id == projectId } ?: return
        val modeTag = if (project.isPersonal) "Personal Mode" else "Team Mode"
        updateAndPersist("Switched to ${project.name} ($modeTag)") { state ->
            state.copy(
                selectedProjectId = projectId,
                activeMemberFilter = if (project.isPersonal) {
                    setOf(state.user.fullName)
                } else {
                    project.members.map { it.name }.toSet().ifEmpty { setOf(state.user.fullName) }
                }
            )
        }
    }

    fun createProject(name: String, courseOrEvent: String, description: String) {
        val id = "proj-${UUID.randomUUID().toString().take(6)}"
        val user = _uiState.value.user
        val inviteCode = JiuMajorRegistry.generateInviteCode(user.majorCode)
        val founderMember = TeamMember(
            name = user.fullName,
            role = "Team Leader",
            email = user.email,
            initials = user.fullName.firstOrNull()?.uppercase() ?: "L",
            studentId = user.studentId,
            majorCode = user.majorCode,
            majorName = user.major,
            isLeader = true,
            intakeYear = user.intakeYear
        )
        val newProj = CampusProject(
            id = id,
            name = name.trim(),
            courseOrEvent = courseOrEvent.trim().ifBlank { "${user.major} (${user.majorCode}) · Team" },
            description = description.trim().ifBlank { "Dynamic team workspace for JIU group collaboration." },
            members = listOf(founderMember),
            createdAt = currentDateShort(),
            mode = WorkspaceMode.TEAM,
            inviteCode = inviteCode
        )
        val starterVersion = VersionEntry(
            id = "v-init-$id",
            projectId = id,
            versionNumber = 1,
            contributor = user.fullName,
            timestamp = currentTimestamp(),
            status = VersionStatus.DRAFT,
            description = "Initial team workspace created (Invite Code: $inviteCode).",
            platform = "Google Docs",
            link = "https://docs.google.com/document/d/${id}-v1",
            projectName = newProj.name
        )
        val starterTask = ProjectTask(
            id = "t-init-$id",
            projectId = id,
            title = "Add teammates using NIM & share invite code $inviteCode",
            assignee = user.fullName,
            dueLabel = "30 Dec",
            completed = false,
            priority = TaskPriority.MEDIUM,
            dueDateIso = "2026-12-30"
        )
        updateAndPersist("Created Team Workspace ${newProj.name} ($inviteCode)") { state ->
            state.copy(
                projects = state.projects + newProj,
                selectedProjectId = id,
                activeMemberFilter = setOf(user.fullName),
                versions = listOf(starterVersion) + state.versions,
                tasks = listOf(starterTask) + state.tasks,
                notifications = listOf(
                    AppNotification(
                        id = "n-proj-${System.currentTimeMillis()}",
                        title = "New Team Workspace Created",
                        body = "${newProj.name} · Invite Code: $inviteCode",
                        timeLabel = "Just now",
                        unread = true
                    )
                ) + state.notifications
            )
        }
    }

    fun addTeammateByNim(
        name: String,
        studentId: String,
        isLeader: Boolean,
        fallbackIntakeYear: Int = 2025
    ) {
        val activeProj = _uiState.value.activeProject
        if (activeProj.isPersonal) return
        val cleanName = name.trim()
        val cleanNim = studentId.trim()
        val currentState = _uiState.value
        val matchedStudent = currentState.registeredStudents.firstOrNull { it.nim == cleanNim }
        val parsed = JiuIntakeRegistry.parseNim(cleanNim, currentState.intakeYears)
        val major = parsed.major
            ?: matchedStudent?.major
            ?: JiuMajorRegistry.defaultIsMajor
        val resolvedYear = matchedStudent?.intakeYear ?: parsed.intakeYear ?: fallbackIntakeYear
        val email = matchedStudent?.email?.ifBlank { null }
            ?: "${cleanName.lowercase(Locale.getDefault()).replace(" ", ".")}.${major.shortCode.lowercase(Locale.getDefault())}@jiu.ac.id"
        val newMember = TeamMember(
            name = cleanName,
            role = if (isLeader) "Team Leader · ${major.shortCode}" else "Member · ${major.shortCode}",
            email = email,
            initials = cleanName.firstOrNull()?.uppercase() ?: "M",
            studentId = cleanNim,
            majorCode = major.code,
            majorName = major.name,
            isLeader = isLeader,
            intakeYear = resolvedYear
        )
        updateAndPersist("Added $cleanName (${major.badgeLabel} · '${resolvedYear.toString().takeLast(2)}) to ${activeProj.name}") { state ->
            val updatedProjects = state.projects.map { p ->
                if (p.id == activeProj.id) {
                    val exists = p.members.any { it.studentId.isNotBlank() && it.studentId == cleanNim }
                    if (exists) p else p.copy(members = p.members + newMember)
                } else p
            }
            state.copy(
                projects = updatedProjects,
                activeMemberFilter = state.activeMemberFilter + cleanName,
                notifications = listOf(
                    AppNotification(
                        id = "n-mem-${System.currentTimeMillis()}",
                        title = "Teammate Added",
                        body = "$cleanName ($cleanNim · ${major.name} · Angkatan $resolvedYear) joined ${activeProj.name}.",
                        timeLabel = "Just now",
                        unread = true
                    )
                ) + state.notifications
            )
        }
    }

    fun removeTeammate(member: TeamMember) {
        val activeProj = _uiState.value.activeProject
        if (activeProj.isPersonal || activeProj.members.size <= 1) {
            showToast("At least 1 member must remain in the team", isError = true)
            return
        }
        updateAndPersist("Removed ${member.name} from ${activeProj.name}") { state ->
            state.copy(
                projects = state.projects.map { p ->
                    if (p.id == activeProj.id) {
                        p.copy(members = p.members.filterNot { it.email == member.email && it.name == member.name })
                    } else p
                },
                activeMemberFilter = state.activeMemberFilter - member.name
            )
        }
    }

    fun toggleTeammateRole(member: TeamMember) {
        val activeProj = _uiState.value.activeProject
        if (activeProj.isPersonal) return
        val nextLeader = !member.isLeader
        updateAndPersist("${member.name} is now ${if (nextLeader) "Team Leader" else "Member"}") { state ->
            state.copy(
                projects = state.projects.map { p ->
                    if (p.id == activeProj.id) {
                        p.copy(members = p.members.map { m ->
                            if (m.email == member.email && m.name == member.name) {
                                val short = JiuMajorRegistry.findByCode(m.majorCode)?.shortCode ?: "IS"
                                m.copy(
                                    isLeader = nextLeader,
                                    role = if (nextLeader) "Team Leader · $short" else "Member · $short"
                                )
                            } else m
                        })
                    } else p
                }
            )
        }
    }

    // ---------------------------------------------------------
    // Connected Workflow 1: Bilingual Fuzzy FAQ Hub -> Workspace Tasks
    // ---------------------------------------------------------
    fun matchVerifiedFaq(query: String): FaqItem? {
        return FaqSearchEngine.findBestMatch(_uiState.value.faqs, query)
    }

    fun addTaskFromFaq(faq: FaqItem) {
        val activeProjId = _uiState.value.activeProject.id
        val alreadyExists = _uiState.value.activeTasks.any { it.sourceRefId == faq.id }
        if (alreadyExists) {
            showToast("Already added to ${_uiState.value.activeProject.name} checklist")
            return
        }
        val shortSummary = if (faq.answer.length > 64) {
            faq.answer.take(61).trimEnd() + "…"
        } else faq.answer
        val task = ProjectTask(
            id = "t-faq-${UUID.randomUUID().toString().take(6)}",
            projectId = activeProjId,
            title = "Verify [${faq.category}]: $shortSummary",
            assignee = _uiState.value.user.fullName,
            dueLabel = "29 Dec",
            completed = false,
            originLabel = "From FAQ",
            sourceRefId = faq.id,
            priority = TaskPriority.MEDIUM,
            dueDateIso = "2026-12-29"
        )
        updateAndPersist("Added to ${_uiState.value.activeProject.name} checklist") { state ->
            state.copy(
                tasks = listOf(task) + state.tasks,
                notifications = listOf(
                    AppNotification(
                        id = "n-${System.currentTimeMillis()}",
                        title = "FAQ Added to Checklist",
                        body = "${faq.category} rule linked into ${state.activeProject.name}.",
                        timeLabel = "Just now",
                        unread = true
                    )
                ) + state.notifications
            )
        }
    }

    fun addGuideline(category: String, question: String, answer: String, source: String) {
        val user = _uiState.value.user
        // Strict trust guard: only Lecturer/Admin roles can create Official Course Doc (Verified)
        val trustLevel = if (user.role.canVerifyOfficialDocs) {
            FaqTrustLevel.OFFICIAL_VERIFIED
        } else {
            FaqTrustLevel.STUDENT_NOTE
        }
        val keywords = (question + " " + category + " " + answer)
            .lowercase(Locale.getDefault())
            .split(Regex("[^a-z0-9]+"))
            .filter { it.length >= 2 }
            .distinct()
            .take(16)
        val item = FaqItem(
            id = "faq-${UUID.randomUUID().toString().take(6)}",
            category = category,
            question = question.trim(),
            answer = answer.trim(),
            source = source.trim().ifBlank {
                if (trustLevel == FaqTrustLevel.OFFICIAL_VERIFIED) "JIU IS Course Project Guidelines" else "Student Study Notes"
            },
            confidence = trustLevel.badgeLabel,
            keywords = keywords,
            trustLevel = trustLevel,
            authorName = user.fullName
        )
        val toastMsg = if (trustLevel == FaqTrustLevel.OFFICIAL_VERIFIED) {
            "Added as Official Course Doc (Verified)"
        } else {
            "Added as Student Note (Community)"
        }
        updateAndPersist(toastMsg) { state ->
            state.copy(
                faqs = listOf(item) + state.faqs,
                notifications = listOf(
                    AppNotification(
                        id = "n-${System.currentTimeMillis()}",
                        title = if (trustLevel == FaqTrustLevel.OFFICIAL_VERIFIED) {
                            "Official Course Doc Added"
                        } else {
                            "New Student Note Added"
                        },
                        body = "${user.fullName}: ${item.question}",
                        timeLabel = "Just now",
                        unread = true
                    )
                ) + state.notifications
            )
        }
    }

    fun submitUnansweredQuestion(question: String) {
        val entry = UnansweredQuestion(
            id = "uq-${UUID.randomUUID().toString().take(6)}",
            question = question.trim(),
            submittedBy = _uiState.value.user.fullName,
            timestamp = currentTimestamp(),
            status = "Pending"
        )
        updateAndPersist("Added to Unanswered Questions queue") { state ->
            state.copy(
                unansweredQuestions = listOf(entry) + state.unansweredQuestions,
                notifications = listOf(
                    AppNotification(
                        id = "n-uq-${System.currentTimeMillis()}",
                        title = "New Unanswered Question",
                        body = "${entry.submittedBy} asked: ${entry.question}",
                        timeLabel = "Just now",
                        unread = true
                    )
                ) + state.notifications
            )
        }
    }

    fun answerUnansweredQuestion(
        questionId: String,
        category: String,
        answer: String,
        source: String
    ) {
        val uq = _uiState.value.unansweredQuestions.firstOrNull { it.id == questionId } ?: return
        val user = _uiState.value.user
        val trustLevel = if (user.role.canVerifyOfficialDocs) {
            FaqTrustLevel.OFFICIAL_VERIFIED
        } else {
            FaqTrustLevel.STUDENT_NOTE
        }
        val faqId = "faq-ans-${UUID.randomUUID().toString().take(6)}"
        val keywords = (uq.question + " " + category + " " + answer)
            .lowercase(Locale.getDefault())
            .split(Regex("[^a-z0-9]+"))
            .filter { it.length >= 2 }
            .distinct()
            .take(16)

        val promotedFaq = FaqItem(
            id = faqId,
            category = category,
            question = uq.question,
            answer = answer.trim(),
            source = source.trim().ifBlank {
                if (trustLevel == FaqTrustLevel.OFFICIAL_VERIFIED) "Lecturer Q&A Clarification" else "Community Peer Answer"
            },
            confidence = trustLevel.badgeLabel,
            keywords = keywords,
            trustLevel = trustLevel,
            authorName = user.fullName
        )

        updateAndPersist("Answered & promoted to FAQ (${trustLevel.badgeLabel})") { state ->
            state.copy(
                faqs = listOf(promotedFaq) + state.faqs,
                unansweredQuestions = state.unansweredQuestions.map {
                    if (it.id == questionId) {
                        it.copy(
                            status = "Answered",
                            answeredBy = user.fullName,
                            answerText = answer.trim(),
                            promotedFaqId = faqId
                        )
                    } else it
                },
                notifications = listOf(
                    AppNotification(
                        id = "n-qans-${System.currentTimeMillis()}",
                        title = "Question Answered & Promoted",
                        body = "${user.fullName} answered: ${uq.question}",
                        timeLabel = "Just now",
                        unread = true
                    )
                ) + state.notifications
            )
        }
    }

    // ---------------------------------------------------------
    // Connected Workflow 2: JIU Session Timetable, Best-Fit & Exceptions
    // ---------------------------------------------------------
    fun syncGoogleCalendarDemo() {
        if (_uiState.value.isSyncingCalendar) return
        _uiState.update { it.copy(isSyncingCalendar = true) }
        viewModelScope.launch {
            delay(1050)
            val syncTime = SimpleDateFormat("HH:mm 'WIB'", Locale.getDefault()).format(Date())
            updateAndPersist("Google Calendar & KRS synced (demo)") { state ->
                val existingIds = state.schedules.map { it.id }.toSet()
                val newBlocks = SeedData.syncedKrsExtraBlocks.filterNot { it.id in existingIds }
                state.copy(
                    isSyncingCalendar = false,
                    lastCalendarSyncLabel = "Synced $syncTime",
                    schedules = state.schedules + newBlocks,
                    notifications = listOf(
                        AppNotification(
                            id = "n-${System.currentTimeMillis()}",
                            title = "Calendars & KRS Synced",
                            body = "Schedule updated with JIU session blocks and soft-block protection.",
                            timeLabel = "Just now",
                            unread = true
                        )
                    ) + state.notifications
                )
            }
        }
    }

    fun toggleMemberFilter(memberName: String) {
        _uiState.update { state ->
            val next = state.activeMemberFilter.toMutableSet()
            if (memberName in next && next.size > 1) {
                next.remove(memberName)
            } else {
                next.add(memberName)
            }
            state.copy(activeMemberFilter = next)
        }
    }

    fun setMeetingDuration(hours: Int) {
        _uiState.update { it.copy(meetingDurationHours = hours) }
    }

    fun setExcludeSoftBlocks(exclude: Boolean) {
        updateAndPersist(if (exclude) "Break & evening hours excluded" else "Showing all hours including soft blocks") { state ->
            state.copy(excludeSoftBlocks = exclude)
        }
    }

    fun addScheduleBlock(
        memberName: String,
        day: String,
        startHour: Int,
        endHour: Int,
        title: String,
        isSelfStudy: Boolean = false
    ) {
        val safeEnd = maxOf(startHour + 1, endHour)
        val block = ScheduleBlock(
            id = "s-${UUID.randomUUID().toString().take(6)}",
            memberName = memberName,
            day = day,
            startHour = startHour.coerceIn(8, 19),
            endHour = safeEnd.coerceIn(9, 20),
            title = title.trim(),
            isSelfStudy = isSelfStudy
        )
        val now = System.currentTimeMillis()
        val label = if (isSelfStudy) "Self-study block added" else "Class block added for $memberName"
        updateAndPersist(label) { state ->
            state.copy(
                schedules = state.schedules + block,
                memberScheduleConfirmedAt = state.memberScheduleConfirmedAt + (memberName to now)
            )
        }
    }

    fun toggleManualSlot(day: String, startHour: Int, endHour: Int) {
        val member = _uiState.value.user.fullName
        val now = System.currentTimeMillis()
        val existing = _uiState.value.schedules.firstOrNull { s ->
            s.memberName.equals(member, ignoreCase = true) &&
                !s.isSelfStudy &&
                s.day == day &&
                (s.startHour * 60) < (endHour * 60) &&
                (s.endHour * 60) > (startHour * 60)
        }
        val msg = if (existing != null) "Marked $day %02d:00–%02d:00 available".format(startHour, endHour)
        else "Marked $day %02d:00–%02d:00 busy".format(startHour, endHour)
        updateAndPersist(msg) { state ->
            val updated = if (existing != null) {
                state.schedules.filterNot { it.id == existing.id }
            } else {
                state.schedules + ScheduleBlock(
                    id = "s-man-${UUID.randomUUID().toString().take(6)}",
                    memberName = member,
                    day = day,
                    startHour = startHour.coerceIn(8, 19),
                    endHour = maxOf(startHour + 1, endHour).coerceIn(9, 20),
                    title = "Class Block",
                    isSelfStudy = false
                )
            }
            state.copy(
                schedules = updated,
                memberScheduleConfirmedAt = state.memberScheduleConfirmedAt + (member to now)
            )
        }
    }

    fun applySchedulePreset(preset: SchedulePreset) {
        val member = _uiState.value.user.fullName
        val now = System.currentTimeMillis()
        val newBlocks = preset.blocks.map { pb ->
            ScheduleBlock(
                id = "s-pre-${UUID.randomUUID().toString().take(6)}",
                memberName = member,
                day = pb.day,
                startHour = pb.startHour,
                endHour = pb.endHour,
                title = pb.title,
                isSelfStudy = false
            )
        }
        updateAndPersist("Applied preset: ${preset.label} (${newBlocks.size} classes)") { state ->
            val retained = state.schedules.filterNot {
                it.memberName.equals(member, ignoreCase = true) && !it.isSelfStudy
            }
            state.copy(
                schedules = retained + newBlocks,
                memberScheduleConfirmedAt = state.memberScheduleConfirmedAt + (member to now)
            )
        }
    }

    fun importIcsSchedule(fileName: String, rawIcs: String): Boolean {
        val member = _uiState.value.user.fullName
        val parsed = TimetableBridgeService.parseIcs(fileName, rawIcs, member)
        if (parsed.blocks.isEmpty()) {
            showToast(parsed.warning ?: "No valid classes found in $fileName", isError = true)
            return false
        }
        val now = System.currentTimeMillis()
        val stamp = TimetableBridgeService.formatImportTimestamp(now)
        updateAndPersist("Imported ${parsed.blocks.size} classes from $fileName (one-way snapshot)") { state ->
            val retained = state.schedules.filterNot {
                it.memberName.equals(member, ignoreCase = true) && !it.isSelfStudy
            }
            state.copy(
                schedules = retained + parsed.blocks,
                lastIcsImportLabel = stamp,
                lastIcsImportFileName = fileName,
                memberScheduleConfirmedAt = state.memberScheduleConfirmedAt + (member to now)
            )
        }
        return true
    }

    fun confirmMyScheduleCurrent() {
        val member = _uiState.value.user.fullName
        val now = System.currentTimeMillis()
        updateAndPersist("Confirmed $member's schedule is current") { state ->
            state.copy(
                memberScheduleConfirmedAt = state.memberScheduleConfirmedAt + (member to now)
            )
        }
    }

    fun addScheduleException(
        memberName: String,
        day: String,
        startHour: Int,
        endHour: Int,
        title: String,
        type: ExceptionType
    ) {
        val ex = ScheduleException(
            id = "ex-${UUID.randomUUID().toString().take(6)}",
            memberName = memberName,
            day = day,
            startHour = startHour.coerceIn(8, 19),
            endHour = maxOf(startHour + 1, endHour).coerceIn(9, 20),
            title = title.trim(),
            type = type,
            expiresDateIso = _uiState.value.todayIso
        )
        val toastLabel = if (type == ExceptionType.CANCELLED) {
            "Marked $day %02d:00–%02d:00 free (this week only)".format(ex.startHour, ex.endHour)
        } else {
            "Makeup class added (this week only)"
        }
        val now = System.currentTimeMillis()
        updateAndPersist(toastLabel) { state ->
            val activeExceptions = state.scheduleExceptions.filter {
                it.expiresDateIso.isNullOrBlank() || it.expiresDateIso >= state.todayIso
            }
            state.copy(
                scheduleExceptions = listOf(ex) + activeExceptions,
                memberScheduleConfirmedAt = state.memberScheduleConfirmedAt + (memberName to now),
                notifications = listOf(
                    AppNotification(
                        id = "n-ex-${System.currentTimeMillis()}",
                        title = "Schedule Updated (This Week Only)",
                        body = "$memberName · $day ${"%02d:00".format(ex.startHour)}–${"%02d:00".format(ex.endHour)}: ${ex.title}",
                        timeLabel = "Just now",
                        unread = true
                    )
                ) + state.notifications
            )
        }
    }

    fun removeScheduleException(exceptionId: String) {
        updateAndPersist("Temporary override removed · back to regular schedule") { state ->
            state.copy(scheduleExceptions = state.scheduleExceptions.filterNot { it.id == exceptionId })
        }
    }

    private fun isActiveException(ex: ScheduleException, todayIso: String): Boolean {
        return ex.expiresDateIso.isNullOrBlank() || ex.expiresDateIso >= todayIso
    }

    /**
     * Evaluates whether a member is busy during [startMinutes, endMinutes) on [day],
     * honoring active this-week-only CANCELLED and EXTRA_BUSY overrides without altering base classes.
     */
    fun isMemberBusy(
        state: CampusSyncUiState,
        member: String,
        day: String,
        startMinutes: Int,
        endMinutes: Int
    ): Boolean {
        val hasExtraBusy = state.scheduleExceptions.any { ex ->
            isActiveException(ex, state.todayIso) &&
                ex.type == ExceptionType.EXTRA_BUSY &&
                ex.memberName == member &&
                ex.day == day &&
                (ex.startHour * 60) < endMinutes &&
                (ex.endHour * 60) > startMinutes
        }
        if (hasExtraBusy) return true

        val isCancelled = state.scheduleExceptions.any { ex ->
            isActiveException(ex, state.todayIso) &&
                ex.type == ExceptionType.CANCELLED &&
                ex.memberName == member &&
                ex.day == day &&
                (ex.startHour * 60) < endMinutes &&
                (ex.endHour * 60) > startMinutes
        }
        if (isCancelled) return false

        return state.schedules.any { s ->
            s.memberName == member &&
                s.day == day &&
                (s.startHour * 60) < endMinutes &&
                (s.endHour * 60) > startMinutes
        }
    }

    fun busyLabelForSlot(
        state: CampusSyncUiState,
        day: String,
        block: CampusTimeBlock
    ): List<String> {
        val activeMembers = state.activeMemberFilter.toList()
        val lines = mutableListOf<String>()
        activeMembers.forEach { member ->
            val extra = state.scheduleExceptions.firstOrNull { ex ->
                isActiveException(ex, state.todayIso) &&
                    ex.type == ExceptionType.EXTRA_BUSY &&
                    ex.memberName == member &&
                    ex.day == day &&
                    (ex.startHour * 60) < block.endMinutes &&
                    (ex.endHour * 60) > block.startMinutes
            }
            if (extra != null) {
                lines.add("$member: ${extra.title} (This Week)")
                return@forEach
            }
            val cancelled = state.scheduleExceptions.any { ex ->
                isActiveException(ex, state.todayIso) &&
                    ex.type == ExceptionType.CANCELLED &&
                    ex.memberName == member &&
                    ex.day == day &&
                    (ex.startHour * 60) < block.endMinutes &&
                    (ex.endHour * 60) > block.startMinutes
            }
            if (cancelled) return@forEach

            val base = state.schedules.firstOrNull { s ->
                s.memberName == member &&
                    s.day == day &&
                    (s.startHour * 60) < block.endMinutes &&
                    (s.endHour * 60) > block.startMinutes
            }
            if (base != null) {
                lines.add("$member: ${base.title}")
            }
        }
        return lines
    }

    fun computeBestOverlaps(state: CampusSyncUiState): List<OverlapSlot> {
        val selected = state.activeMemberFilter.toList()
        if (selected.isEmpty()) return emptyList()
        val raw = mutableListOf<OverlapSlot>()

        for (day in SeedData.daysOfWeek) {
            for (block in SeedData.campusTimeBlocks) {
                if (state.excludeSoftBlocks && block.isSoftBlock) continue
                val freeMembers = selected.filter { member ->
                    !isMemberBusy(state, member, day, block.startMinutes, block.endMinutes)
                }
                val busyMembers = selected - freeMembers.toSet()
                if (freeMembers.isNotEmpty()) {
                    raw.add(
                        OverlapSlot(
                            day = day,
                            timeBlock = block,
                            freeMembers = freeMembers,
                            busyMembers = busyMembers,
                            totalSelected = selected.size,
                            isBestFit = false
                        )
                    )
                }
            }
        }

        val hasFullOverlap = raw.any { it.freeMembers.size == selected.size && !it.timeBlock.isSoftBlock }
        val sorted = raw.sortedWith(
            compareByDescending<OverlapSlot> { it.availabilityPercent }
                .thenBy { it.timeBlock.isSoftBlock }
                .thenByDescending { it.day == "Wed" && it.timeBlock.id == "blk-3" }
                .thenBy { SeedData.daysOfWeek.indexOf(it.day) }
                .thenBy { it.timeBlock.startMinutes }
        )

        if (!hasFullOverlap) {
            val maxFree = sorted.maxOfOrNull { it.freeMembers.size } ?: 0
            return sorted.map { slot ->
                slot.copy(isBestFit = slot.freeMembers.size == maxFree && maxFree > 0)
            }
        }
        return sorted
    }

    fun findRoomForSlot(slotKey: String) {
        val matchingRoom = _uiState.value.rooms.firstOrNull {
            it.id == "r-u202" && it.status == RoomStatus.AVAILABLE
        } ?: _uiState.value.rooms.firstOrNull {
            it.id == "r-u204"
        } ?: _uiState.value.rooms.firstOrNull {
            it.status == RoomStatus.AVAILABLE
        }

        updateAndPersist("Showing JIU rooms for $slotKey") { state ->
            state.copy(
                activeRoomSlotFilter = slotKey,
                highlightedRoomId = matchingRoom?.id ?: "r-u202",
                currentScreen = AppScreen.CLASSROOM_FINDER
            )
        }
    }

    fun clearRoomSlotFilter() {
        _uiState.update { it.copy(activeRoomSlotFilter = null, highlightedRoomId = null) }
    }

    fun scheduleMeeting(day: String, timeRange: String) {
        val activeProjId = _uiState.value.activeProject.id
        val dayFull = when (day) {
            "Mon" -> "Monday"
            "Tue" -> "Tuesday"
            "Wed" -> "Wednesday"
            "Thu" -> "Thursday"
            "Fri" -> "Friday"
            else -> day
        }
        val slotKey = "${dayFull.take(3)} $timeRange"
        val existingMeeting = _uiState.value.activeMeetings.firstOrNull { it.slotKey == slotKey }
        val location = existingMeeting?.boundRoomName ?: "Select a JIU Floor 2 room"

        val meeting = Meeting(
            id = existingMeeting?.id ?: "m-${UUID.randomUUID().toString().take(6)}",
            projectId = activeProjId,
            title = "${_uiState.value.activeProject.name} Sync",
            dayLabel = dayFull,
            timeLabel = timeRange,
            location = location,
            attendees = _uiState.value.activeMemberFilter.toList(),
            slotKey = slotKey,
            boundRoomId = existingMeeting?.boundRoomId,
            boundRoomName = existingMeeting?.boundRoomName
        )
        updateAndPersist("Meeting scheduled for $dayFull, $timeRange") { state ->
            state.copy(
                meetings = listOf(meeting) + state.meetings.filterNot { it.projectId == activeProjId && it.slotKey == slotKey },
                notifications = listOf(
                    AppNotification(
                        id = "n-${System.currentTimeMillis()}",
                        title = "Meeting Scheduled",
                        body = "$dayFull, $timeRange · $location (${state.activeProject.name})",
                        timeLabel = "Just now",
                        unread = true
                    )
                ) + state.notifications
            )
        }
    }

    // ---------------------------------------------------------
    // Connected Workflow 3: Live Check-In, Crowdsourced Reports & Conflict Resolution
    // ---------------------------------------------------------
    fun findSameFloorAlternative(room: CampusRoom): CampusRoom? {
        return _uiState.value.rooms.firstOrNull {
            it.id == "r-u202" && it.building == room.building && it.floor == room.floor && it.status == RoomStatus.AVAILABLE
        } ?: _uiState.value.rooms.firstOrNull {
            it.id != room.id &&
                it.building == room.building &&
                it.floor == room.floor &&
                it.status == RoomStatus.AVAILABLE
        } ?: _uiState.value.rooms.firstOrNull {
            it.id != room.id && it.status == RoomStatus.AVAILABLE
        }
    }

    fun checkInRoom(
        roomId: String,
        groupName: String,
        endTimeLabel: String,
        durationMinutes: Int,
        slotLabel: String?,
        checkInMode: String = "TEAM",
        openToShare: Boolean = false,
        startTimeLabel: String? = null,
        startEpochMs: Long? = null,
        endEpochMs: Long? = null,
        reasonLabel: String? = null
    ) {
        val targetRoom = _uiState.value.rooms.firstOrNull { it.id == roomId }
        if (targetRoom == null) return
        if (targetRoom.status != RoomStatus.AVAILABLE) {
            val alt = findSameFloorAlternative(targetRoom)?.name?.substringAfter("– ")?.trim()
            val hint = if (alt != null) " Try $alt nearby." else ""
            showToast("${targetRoom.name.substringAfter("– ").trim()} is currently ${targetRoom.status.label}.$hint", isError = true)
            return
        }

        val now = System.currentTimeMillis()
        val effectiveStartMs = startEpochMs ?: now
        val effectiveEndMs = endEpochMs ?: (effectiveStartMs + durationMinutes.toLong().coerceAtLeast(15L) * 60L * 1000L)
        if (effectiveEndMs <= effectiveStartMs) {
            showToast("End time must be after start time.", isError = true)
            return
        }
        val effectiveStartLabel = startTimeLabel ?: currentWibLabel(effectiveStartMs)
        val effectiveEndLabel = endTimeLabel.ifBlank { currentWibLabel(effectiveEndMs) }
        val wibNow = currentWibLabel(now)
        val targetSlot = slotLabel ?: _uiState.value.activeRoomSlotFilter ?: SeedData.OPTIMAL_SLOT_KEY
        val activeProjId = _uiState.value.activeProject.id
        val user = _uiState.value.user
        val firstName = user.fullName.substringBefore(" ").ifBlank { user.fullName }
        val batchBadge = "$firstName · ${user.shortBatchBadge}"
        val cleanGroup = if (checkInMode == "SOLO") {
            "Solo Study${if (openToShare) " · Open to Share" else ""}"
        } else {
            groupName.ifBlank { _uiState.value.activeProject.name }
        }
        val displayLabel = "$cleanGroup · $batchBadge"
        val shortRoomName = targetRoom.name.substringAfter("– ").trim()
        val roomName = targetRoom.name
        val cleanReason = reasonLabel?.trim()?.takeIf { it.isNotBlank() }

        val histEntry = RoomHistoryItem(
            id = "h-ci-$roomId-$now",
            timestampLabel = wibNow,
            actorLabel = batchBadge,
            statusLabel = "Occupied · Student Check-In",
            summary = "$cleanGroup (${effectiveStartLabel.removeSuffix(" WIB")}–$effectiveEndLabel)"
        )
        val globalLogEntry = histEntry.copy(
            id = "rh-ci-$roomId-$now",
            summary = "$shortRoomName: $cleanGroup (${effectiveStartLabel.removeSuffix(" WIB")}–$effectiveEndLabel)"
        )

        updateAndPersist(
            if (checkInMode == "SOLO") "Checked in for Solo Study ($effectiveStartLabel–$effectiveEndLabel)"
            else "Checked into $shortRoomName ($effectiveStartLabel–$effectiveEndLabel)"
        ) { state ->
            val updatedRooms = state.rooms.map { r ->
                if (r.id == roomId) {
                    r.copy(
                        status = RoomStatus.OCCUPIED,
                        reservedBy = displayLabel,
                        checkedInGroup = cleanGroup,
                        checkedInOwnerName = user.fullName,
                        checkedInBatchBadge = batchBadge,
                        startTimeLabel = effectiveStartLabel,
                        startEpochMs = effectiveStartMs,
                        endTimeLabel = effectiveEndLabel,
                        checkedInUntilLabel = effectiveEndLabel,
                        checkedInUntilEpochMs = effectiveEndMs,
                        boundSlotLabel = targetSlot,
                        reasonLabel = cleanReason,
                        lastReportedBy = batchBadge,
                        lastReportedEpochMs = now,
                        checkInMode = checkInMode,
                        openToShare = openToShare,
                        verifiedByAdmin = false,
                        statusSource = "STUDENT",
                        reportedEmptyBy = null,
                        reportedEmptyAtEpochMs = null,
                        recentHistory = (listOf(histEntry) + r.recentHistory).take(5)
                    )
                } else r
            }

            val hasMatching = state.meetings.any { it.projectId == activeProjId && it.slotKey == targetSlot }
            val updatedMeetings = if (hasMatching) {
                state.meetings.map { m ->
                    if (m.projectId == activeProjId && m.slotKey == targetSlot) {
                        m.copy(
                            location = if (openToShare) "$roomName (Open to Share)" else roomName,
                            boundRoomId = roomId,
                            boundRoomName = roomName
                        )
                    } else m
                }
            } else {
                val dayPart = targetSlot.substringBefore(" ")
                val timePart = targetSlot.substringAfter(" ")
                val fullDay = when (dayPart) {
                    "Mon" -> "Monday"
                    "Tue" -> "Tuesday"
                    "Wed" -> "Wednesday"
                    "Thu" -> "Thursday"
                    "Fri" -> "Friday"
                    else -> "Wednesday"
                }
                listOf(
                    Meeting(
                        id = "m-${UUID.randomUUID().toString().take(6)}",
                        projectId = activeProjId,
                        title = if (checkInMode == "SOLO") "Solo Study: $firstName" else cleanGroup,
                        dayLabel = fullDay,
                        timeLabel = timePart,
                        location = if (openToShare) "$roomName (Open to Share)" else roomName,
                        attendees = if (checkInMode == "SOLO") listOf(user.fullName) else state.activeMemberFilter.toList(),
                        slotKey = targetSlot,
                        boundRoomId = roomId,
                        boundRoomName = roomName,
                        isSoloStudy = checkInMode == "SOLO"
                    )
                ) + state.meetings
            }

            state.copy(
                rooms = updatedRooms,
                meetings = updatedMeetings,
                remindedRoomIds = state.remindedRoomIds - roomId,
                roomActivityLog = (listOf(globalLogEntry) + state.roomActivityLog).take(30),
                notifications = listOf(
                    AppNotification(
                        id = "n-ci-$now",
                        title = "$batchBadge checked into $shortRoomName",
                        body = "$cleanGroup · ${effectiveStartLabel.removeSuffix(" WIB")}–$effectiveEndLabel.",
                        timeLabel = wibNow,
                        unread = true,
                        category = NotificationCategory.ROOM_LOCK,
                        roomId = roomId
                    )
                ) + state.notifications
            )
        }
        val nearbyAlt = findSameFloorAlternative(targetRoom)?.name?.substringAfter("– ")?.trim()
        val nearbySuffix = if (nearbyAlt != null) " $nearbyAlt is still available nearby." else ""
        dispatchRoomAlert(
            roomId = roomId,
            title = "$shortRoomName is now Occupied",
            body = "Checked in by $batchBadge (${effectiveStartLabel.removeSuffix(" WIB")}–$effectiveEndLabel).$nearbySuffix",
            isAvailableAlert = false
        )
    }

    fun endSessionEarly(roomId: String) {
        val room = _uiState.value.rooms.firstOrNull { it.id == roomId } ?: return
        val user = _uiState.value.user
        if (room.checkedInOwnerName != null && room.checkedInOwnerName != user.fullName) {
            showToast("Only the student who checked in (${room.checkedInBatchBadge ?: "owner"}) can release this room early.", isError = true)
            return
        }
        val now = System.currentTimeMillis()
        val wibNow = currentWibLabel(now)
        val firstName = user.fullName.substringBefore(" ").ifBlank { user.fullName }
        val actorBadge = "$firstName · ${user.shortBatchBadge}"
        val shortName = room.name.substringAfter("– ").trim()
        val h = RoomHistoryItem(
            id = "h-rel-$roomId-$now",
            timestampLabel = wibNow,
            actorLabel = actorBadge,
            statusLabel = "Available",
            summary = "Ended session early and released room"
        )
        val log = h.copy(id = "rh-rel-$roomId-$now", summary = "$shortName released early by $actorBadge")
        updateAndPersist("$shortName released back to Available") { state ->
            state.copy(
                rooms = state.rooms.map { r ->
                    if (r.id == roomId) {
                        r.copy(
                            status = RoomStatus.AVAILABLE,
                            reservedBy = null,
                            checkedInGroup = null,
                            checkedInOwnerName = null,
                            checkedInBatchBadge = null,
                            startTimeLabel = null,
                            startEpochMs = null,
                            endTimeLabel = null,
                            checkedInUntilLabel = null,
                            checkedInUntilEpochMs = null,
                            reasonLabel = null,
                            boundSlotLabel = null,
                            statusNote = null,
                            verifiedByAdmin = false,
                            statusSource = "UNVERIFIED",
                            reportedEmptyBy = null,
                            reportedEmptyAtEpochMs = null,
                            lastReportedBy = actorBadge,
                            lastReportedEpochMs = now,
                            checkInMode = "TEAM",
                            openToShare = false,
                            recentHistory = (listOf(h) + r.recentHistory).take(5)
                        )
                    } else r
                },
                remindedRoomIds = state.remindedRoomIds - roomId,
                roomActivityLog = (listOf(log) + state.roomActivityLog).take(30),
                notifications = listOf(
                    AppNotification(
                        id = "n-rel-$now",
                        title = "$shortName is now Available!",
                        body = "$actorBadge ended their session early and released the room.",
                        timeLabel = wibNow,
                        unread = true,
                        category = NotificationCategory.ROOM_OPENED,
                        roomId = roomId
                    )
                ) + state.notifications
            )
        }
        dispatchRoomAlert(
            roomId = roomId,
            title = "$shortName is now Available!",
            body = "Released early by $actorBadge. Tap to check in.",
            isAvailableAlert = true
        )
    }

    /**
     * Anti-spam reporting & Admin discrepancy flagging:
     * - 5-minute per-room cooldown (tracked in roomReportCooldowns)
     * - Admin-locked rooms: alerts Admin ONLY, never alters lock
     * - Student-occupied rooms: tags "Reported seems empty" & notifies booker + Admin without wiping active booking
     */
    fun reportRoomOrFlagAdmin(roomId: String, note: String = "") {
        val now = System.currentTimeMillis()
        val room = _uiState.value.rooms.firstOrNull { it.id == roomId } ?: return
        val lastCooldown = _uiState.value.roomReportCooldowns[roomId] ?: 0L
        val remainingMs = COOLDOWN_MS - (now - lastCooldown)
        if (remainingMs > 0L) {
            val mins = (remainingMs / 1000L) / 60L
            val secs = (remainingMs / 1000L) % 60L
            showToast(String.format(Locale.US, "Please wait %02d:%02d before reporting this room again.", mins, secs), isError = true)
            return
        }

        val user = _uiState.value.user
        val firstName = user.fullName.substringBefore(" ").ifBlank { user.fullName }
        val reporterBadge = "$firstName · ${user.shortBatchBadge}"
        val wibNow = currentWibLabel(now)
        val shortName = room.name.substringAfter("– ").trim()
        val isAdminLocked = room.statusSource == "ADMIN" && (room.status == RoomStatus.RESERVED || room.status == RoomStatus.MAINTENANCE || room.status == RoomStatus.OCCUPIED)
        val cleanNote = note.trim().ifBlank {
            if (isAdminLocked) "Flagged as seems empty / mismatched schedule"
            else "Reported seems empty during active student booking"
        }

        val flag = RoomFlagAlert(
            id = "flg-$roomId-$now",
            roomId = roomId,
            roomName = room.name,
            reporterLabel = reporterBadge,
            timestampLabel = wibNow,
            timestampEpochMs = now,
            note = cleanNote,
            isAdminLockedRoom = isAdminLocked,
            resolved = false
        )
        val hist = RoomHistoryItem(
            id = "h-flg-$roomId-$now",
            timestampLabel = wibNow,
            actorLabel = reporterBadge,
            statusLabel = if (isAdminLocked) "Flagged to Admin" else "Reported Empty",
            summary = cleanNote
        )
        val log = hist.copy(id = "rh-flg-$roomId-$now", summary = "$shortName: $cleanNote")

        val toastMsg = if (isAdminLocked) {
            "Flag sent to Campus Admin for $shortName (official lock kept until reviewed)."
        } else {
            "Status report added to $shortName. Booker & Admin notified without wiping active booking."
        }

        updateAndPersist(toastMsg) { state ->
            state.copy(
                rooms = state.rooms.map { r ->
                    if (r.id == roomId) {
                        r.copy(
                            reportedEmptyBy = if (!isAdminLocked) reporterBadge else r.reportedEmptyBy,
                            reportedEmptyAtEpochMs = if (!isAdminLocked) now else r.reportedEmptyAtEpochMs,
                            recentHistory = (listOf(hist) + r.recentHistory).take(5)
                        )
                    } else r
                },
                roomFlags = listOf(flag) + state.roomFlags,
                roomReportCooldowns = state.roomReportCooldowns + (roomId to now),
                roomActivityLog = (listOf(log) + state.roomActivityLog).take(30),
                notifications = listOf(
                    AppNotification(
                        id = "n-flg-$now",
                        title = if (isAdminLocked) "$shortName flagged to Admin" else "$shortName reported seems empty",
                        body = "$reporterBadge ($wibNow): $cleanNote",
                        timeLabel = wibNow,
                        unread = true,
                        category = NotificationCategory.BOOKING_REPORT,
                        roomId = roomId
                    )
                ) + state.notifications
            )
        }
    }

    fun reportRoomStatus(roomId: String, actuallyEmpty: Boolean) {
        val room = _uiState.value.rooms.firstOrNull { it.id == roomId } ?: return
        if (actuallyEmpty && room.status != RoomStatus.AVAILABLE) {
            reportRoomOrFlagAdmin(roomId, "Reported seems empty")
            return
        }
        val now = System.currentTimeMillis()
        val lastCooldown = _uiState.value.roomReportCooldowns[roomId] ?: 0L
        val remainingMs = COOLDOWN_MS - (now - lastCooldown)
        if (remainingMs > 0L) {
            val mins = (remainingMs / 1000L) / 60L
            val secs = (remainingMs / 1000L) % 60L
            showToast(String.format(Locale.US, "Please wait %02d:%02d before updating this room again.", mins, secs), isError = true)
            return
        }
        val user = _uiState.value.user
        val firstName = user.fullName.substringBefore(" ").ifBlank { user.fullName }
        val reporterBadge = "$firstName · ${user.shortBatchBadge}"
        val wibNow = currentWibLabel(now)
        val shortName = room.name.substringAfter("– ").trim()
        val statusText = if (actuallyEmpty) "Available" else "Occupied"
        val h = RoomHistoryItem(
            id = "h-rep-$roomId-$now",
            timestampLabel = wibNow,
            actorLabel = reporterBadge,
            statusLabel = statusText,
            summary = "Student report: marked $statusText"
        )
        updateAndPersist("Reported $shortName as $statusText") { state ->
            val updatedRooms = state.rooms.map { r ->
                if (r.id == roomId) {
                    if (actuallyEmpty) {
                        r.copy(
                            status = RoomStatus.AVAILABLE,
                            reservedBy = null,
                            checkedInGroup = null,
                            checkedInOwnerName = null,
                            checkedInBatchBadge = null,
                            checkedInUntilLabel = null,
                            checkedInUntilEpochMs = null,
                            startTimeLabel = null,
                            startEpochMs = null,
                            endTimeLabel = null,
                            reasonLabel = null,
                            verifiedByAdmin = false,
                            statusSource = "UNVERIFIED",
                            reportedEmptyBy = null,
                            reportedEmptyAtEpochMs = null,
                            lastReportedBy = reporterBadge,
                            lastReportedEpochMs = now,
                            recentHistory = (listOf(h) + r.recentHistory).take(5)
                        )
                    } else {
                        val endMs = r.checkedInUntilEpochMs ?: (now + 60L * 60L * 1000L)
                        r.copy(
                            status = RoomStatus.OCCUPIED,
                            checkedInGroup = r.checkedInGroup ?: "Walk-in Occupied (Reported)",
                            checkedInOwnerName = r.checkedInOwnerName ?: user.fullName,
                            checkedInBatchBadge = r.checkedInBatchBadge ?: reporterBadge,
                            startTimeLabel = r.startTimeLabel ?: wibNow,
                            startEpochMs = r.startEpochMs ?: now,
                            endTimeLabel = r.endTimeLabel ?: currentWibLabel(endMs),
                            checkedInUntilLabel = r.checkedInUntilLabel ?: currentWibLabel(endMs),
                            checkedInUntilEpochMs = endMs,
                            verifiedByAdmin = false,
                            statusSource = "STUDENT",
                            lastReportedBy = reporterBadge,
                            lastReportedEpochMs = now,
                            recentHistory = (listOf(h) + r.recentHistory).take(5)
                        )
                    }
                } else r
            }
            state.copy(
                rooms = updatedRooms,
                roomReportCooldowns = state.roomReportCooldowns + (roomId to now),
                roomActivityLog = (listOf(h.copy(id = "rh-rep-$roomId-$now", summary = "$shortName marked $statusText by $reporterBadge")) + state.roomActivityLog).take(30),
                notifications = listOf(
                    AppNotification(
                        id = "n-rep-$now",
                        title = "$reporterBadge reported $shortName ${if (actuallyEmpty) "empty" else "occupied"}",
                        body = "Updated at $wibNow · Now marked $statusText.",
                        timeLabel = wibNow,
                        unread = true,
                        category = if (actuallyEmpty) NotificationCategory.ROOM_OPENED else NotificationCategory.ROOM_LOCK,
                        roomId = roomId
                    )
                ) + state.notifications
            )
        }
        dispatchRoomAlert(
            roomId = roomId,
            title = if (actuallyEmpty) "$shortName reported Empty!" else "$shortName reported Occupied",
            body = "$reporterBadge marked ${room.name} as $statusText. Tap to view live room status.",
            isAvailableAlert = actuallyEmpty
        )
    }

    // ---------------------------------------------------------
    // Third-Party / Admin Live Room Board Actions
    // ---------------------------------------------------------
    fun adminUpdateRoomStatus(
        roomId: String,
        status: RoomStatus,
        startTimeLabel: String?,
        endTimeLabel: String?,
        startEpochMs: Long?,
        endEpochMs: Long?,
        reasonLabel: String,
        notifyStudents: Boolean
    ) {
        val room = _uiState.value.rooms.firstOrNull { it.id == roomId } ?: return
        val now = System.currentTimeMillis()
        val wibNow = currentWibLabel(now)
        val shortName = room.name.substringAfter("– ").trim()
        val cleanReason = reasonLabel.trim()

        if (status != RoomStatus.AVAILABLE && startEpochMs != null && endEpochMs != null && endEpochMs <= startEpochMs) {
            showToast("End time must be after start time.", isError = true)
            return
        }
        if ((status == RoomStatus.RESERVED || status == RoomStatus.MAINTENANCE) && cleanReason.isBlank()) {
            showToast("Short reason / class label is required for ${status.label}.", isError = true)
            return
        }

        val statusSummary = when (status) {
            RoomStatus.AVAILABLE -> "Verified open by Campus Admin"
            RoomStatus.OCCUPIED -> "Occupied (Admin) ${startTimeLabel.orEmpty()}–${endTimeLabel.orEmpty()}${if (cleanReason.isNotBlank()) " · $cleanReason" else ""}"
            RoomStatus.RESERVED -> "Reserved Official: $cleanReason (${startTimeLabel.orEmpty()}–${endTimeLabel.orEmpty()})"
            RoomStatus.MAINTENANCE -> "Closed / Maintenance: $cleanReason (${startTimeLabel.orEmpty()}–${endTimeLabel.orEmpty()})"
        }
        val hist = RoomHistoryItem(
            id = "h-adm-$roomId-$now",
            timestampLabel = wibNow,
            actorLabel = "Campus Admin",
            statusLabel = if (status == RoomStatus.AVAILABLE) "Available (Verified)" else status.label,
            summary = statusSummary,
            isAdminAction = true
        )

        updateAndPersist("Updated $shortName to ${status.label}") { state ->
            val updatedRooms = state.rooms.map { r ->
                if (r.id == roomId) {
                    if (status == RoomStatus.AVAILABLE) {
                        r.copy(
                            status = RoomStatus.AVAILABLE,
                            reservedBy = null,
                            checkedInGroup = null,
                            checkedInOwnerName = null,
                            checkedInBatchBadge = null,
                            startTimeLabel = null,
                            startEpochMs = null,
                            endTimeLabel = null,
                            checkedInUntilLabel = null,
                            checkedInUntilEpochMs = null,
                            reasonLabel = null,
                            statusNote = null,
                            verifiedByAdmin = true,
                            statusSource = "ADMIN",
                            reportedEmptyBy = null,
                            reportedEmptyAtEpochMs = null,
                            lastReportedBy = "Campus Admin",
                            lastReportedEpochMs = now,
                            recentHistory = (listOf(hist) + r.recentHistory).take(5)
                        )
                    } else {
                        r.copy(
                            status = status,
                            reservedBy = "Campus Admin",
                            checkedInGroup = if (status == RoomStatus.OCCUPIED) (cleanReason.ifBlank { "Reported by Admin" }) else null,
                            checkedInOwnerName = null,
                            checkedInBatchBadge = null,
                            startTimeLabel = startTimeLabel ?: wibNow,
                            startEpochMs = startEpochMs ?: now,
                            endTimeLabel = endTimeLabel ?: currentWibLabel(now + 60L * 60L * 1000L),
                            checkedInUntilLabel = endTimeLabel ?: currentWibLabel(now + 60L * 60L * 1000L),
                            checkedInUntilEpochMs = endEpochMs ?: (now + 60L * 60L * 1000L),
                            reasonLabel = cleanReason.ifBlank { null },
                            statusNote = when (status) {
                                RoomStatus.RESERVED -> "Official Class / Event"
                                RoomStatus.MAINTENANCE -> "Maintenance / Closed"
                                else -> "Reported by Admin"
                            },
                            verifiedByAdmin = true,
                            statusSource = "ADMIN",
                            reportedEmptyBy = null,
                            reportedEmptyAtEpochMs = null,
                            lastReportedBy = "Campus Admin",
                            lastReportedEpochMs = now,
                            recentHistory = (listOf(hist) + r.recentHistory).take(5)
                        )
                    }
                } else r
            }
            val newNotifs = if (notifyStudents) {
                listOf(
                    AppNotification(
                        id = "n-adm-$roomId-$now",
                        title = "$shortName: ${if (status == RoomStatus.AVAILABLE) "Verified Open" else status.label}",
                        body = statusSummary,
                        timeLabel = wibNow,
                        unread = true,
                        category = if (status == RoomStatus.AVAILABLE) NotificationCategory.ROOM_OPENED else NotificationCategory.ROOM_LOCK,
                        roomId = roomId
                    )
                ) + state.notifications
            } else state.notifications

            state.copy(
                rooms = updatedRooms,
                remindedRoomIds = state.remindedRoomIds - roomId,
                roomActivityLog = (listOf(hist.copy(id = "rh-adm-$roomId-$now", summary = "$shortName · $statusSummary")) + state.roomActivityLog).take(30),
                notifications = newNotifs
            )
        }

        if (notifyStudents) {
            dispatchRoomAlert(
                roomId = roomId,
                title = "$shortName ${if (status == RoomStatus.AVAILABLE) "is now Available!" else "updated: ${status.label}"}",
                body = statusSummary,
                isAvailableAlert = status == RoomStatus.AVAILABLE
            )
        }
    }

    fun adminForceReleaseRoom(roomId: String) {
        val room = _uiState.value.rooms.firstOrNull { it.id == roomId } ?: return
        adminUpdateRoomStatus(
            roomId = roomId,
            status = RoomStatus.AVAILABLE,
            startTimeLabel = null,
            endTimeLabel = null,
            startEpochMs = null,
            endEpochMs = null,
            reasonLabel = "Force released by Admin (${room.checkedInBatchBadge ?: "student session"})",
            notifyStudents = true
        )
    }

    fun adminResetAllLocks() {
        val now = System.currentTimeMillis()
        val wibNow = currentWibLabel(now)
        updateAndPersist("All Admin locks cleared — rooms reset to Available") { state ->
            val updatedRooms = state.rooms.map { r ->
                if (r.statusSource == "ADMIN" && r.status != RoomStatus.AVAILABLE) {
                    val h = RoomHistoryItem(
                        id = "h-rst-${r.id}-$now",
                        timestampLabel = wibNow,
                        actorLabel = "Campus Admin",
                        statusLabel = "Available (Verified)",
                        summary = "Admin lock cleared via Reset All Locks",
                        isAdminAction = true
                    )
                    r.copy(
                        status = RoomStatus.AVAILABLE,
                        reservedBy = null,
                        checkedInGroup = null,
                        checkedInOwnerName = null,
                        checkedInBatchBadge = null,
                        startTimeLabel = null,
                        startEpochMs = null,
                        endTimeLabel = null,
                        checkedInUntilLabel = null,
                        checkedInUntilEpochMs = null,
                        reasonLabel = null,
                        statusNote = null,
                        verifiedByAdmin = true,
                        statusSource = "ADMIN",
                        reportedEmptyBy = null,
                        reportedEmptyAtEpochMs = null,
                        lastReportedBy = "Campus Admin",
                        lastReportedEpochMs = now,
                        recentHistory = (listOf(h) + r.recentHistory).take(5)
                    )
                } else r
            }
            val log = RoomHistoryItem(
                id = "rh-rst-$now",
                timestampLabel = wibNow,
                actorLabel = "Campus Admin",
                statusLabel = "Reset Locks",
                summary = "All official Admin room locks cleared back to Available (Verified)",
                isAdminAction = true
            )
            state.copy(
                rooms = updatedRooms,
                roomActivityLog = (listOf(log) + state.roomActivityLog).take(30),
                notifications = listOf(
                    AppNotification(
                        id = "n-rst-$now",
                        title = "Admin Locks Reset",
                        body = "Official campus room locks were cleared. Rooms are now Available (Verified).",
                        timeLabel = wibNow,
                        unread = true,
                        category = NotificationCategory.ROOM_OPENED
                    )
                ) + state.notifications
            )
        }
    }

    fun resolveRoomFlag(flagId: String, reopenRoom: Boolean) {
        val flag = _uiState.value.roomFlags.firstOrNull { it.id == flagId } ?: return
        val now = System.currentTimeMillis()
        val wibNow = currentWibLabel(now)
        updateAndPersist(if (reopenRoom) "Flag resolved & room reopened" else "Discrepancy flag marked resolved") { state ->
            val updatedFlags = state.roomFlags.map { f ->
                if (f.id == flagId) f.copy(resolved = true) else f
            }
            val updatedRooms = if (reopenRoom) {
                state.rooms.map { r ->
                    if (r.id == flag.roomId) {
                        val h = RoomHistoryItem(
                            id = "h-res-${r.id}-$now",
                            timestampLabel = wibNow,
                            actorLabel = "Campus Admin",
                            statusLabel = "Available (Verified)",
                            summary = "Re-opened after reviewing student report",
                            isAdminAction = true
                        )
                        r.copy(
                            status = RoomStatus.AVAILABLE,
                            reservedBy = null,
                            checkedInGroup = null,
                            checkedInOwnerName = null,
                            checkedInBatchBadge = null,
                            startTimeLabel = null,
                            startEpochMs = null,
                            endTimeLabel = null,
                            checkedInUntilLabel = null,
                            checkedInUntilEpochMs = null,
                            reasonLabel = null,
                            statusNote = null,
                            verifiedByAdmin = true,
                            statusSource = "ADMIN",
                            reportedEmptyBy = null,
                            reportedEmptyAtEpochMs = null,
                            lastReportedBy = "Campus Admin",
                            lastReportedEpochMs = now,
                            recentHistory = (listOf(h) + r.recentHistory).take(5)
                        )
                    } else r
                }
            } else {
                state.rooms.map { r ->
                    if (r.id == flag.roomId) r.copy(reportedEmptyBy = null, reportedEmptyAtEpochMs = null) else r
                }
            }
            state.copy(
                roomFlags = updatedFlags,
                rooms = updatedRooms,
                roomActivityLog = (listOf(
                    RoomHistoryItem(
                        id = "rh-res-$now",
                        timestampLabel = wibNow,
                        actorLabel = "Campus Admin",
                        statusLabel = if (reopenRoom) "Re-Opened" else "Flag Resolved",
                        summary = "${flag.roomName.substringAfter("– ").trim()}: flag resolved${if (reopenRoom) " & reopened" else ""}",
                        isAdminAction = true
                    )
                ) + state.roomActivityLog).take(30)
            )
        }
        if (reopenRoom) {
            val shortName = flag.roomName.substringAfter("– ").trim()
            dispatchRoomAlert(
                roomId = flag.roomId,
                title = "$shortName is now Available!",
                body = "Re-opened by Campus Admin after checking a student report.",
                isAvailableAlert = true
            )
        }
    }

    // ---------------------------------------------------------
    // Connected Workflow 4: "End Session & Release Room" -> Auto Log V4+ (Peer Approval Required)
    // ---------------------------------------------------------
    fun endSessionAndReleaseRoom(
        roomId: String?,
        summary: String,
        platform: String,
        link: String,
        status: VersionStatus
    ) {
        val now = System.currentTimeMillis()
        val activeProject = _uiState.value.activeProject
        val nextNum = _uiState.value.nextVersionNumber
        val userName = _uiState.value.user.fullName
        val releasedRoomName = _uiState.value.rooms.find { it.id == roomId }?.name

        // Personal drafts allow direct Final; Team snapshots enforce 2 peer approvals
        val safeStatus = if (!activeProject.isPersonal && status == VersionStatus.FINAL) {
            VersionStatus.READY_FOR_REVIEW
        } else status

        val newVersion = VersionEntry(
            id = "v-${activeProject.id}-$nextNum-$now",
            projectId = activeProject.id,
            versionNumber = nextNum,
            contributor = userName,
            timestamp = currentTimestamp(),
            status = safeStatus,
            description = summary.trim(),
            platform = platform.ifBlank { "Google Docs" },
            link = link.trim(),
            projectName = activeProject.name,
            originLabel = "From Session Outcome",
            approvals = emptyList(),
            comments = emptyList()
        )

        val toastLabel = when {
            releasedRoomName != null && activeProject.isPersonal ->
                "Saved personal draft V$nextNum (${safeStatus.label}) & released ${releasedRoomName.substringAfter("– ").trim()}"
            releasedRoomName != null ->
                "Logged V$nextNum (awaiting peer approval) & released ${releasedRoomName.substringAfter("– ").trim()}"
            activeProject.isPersonal ->
                "Session ended · Personal draft V$nextNum saved (${safeStatus.label})"
            else ->
                "Session ended · Version V$nextNum logged for review"
        }

        updateAndPersist(toastLabel) { state ->
            val updatedRooms = if (roomId != null) {
                val wibNow = currentWibLabel(now)
                state.rooms.map { r ->
                    if (r.id == roomId) {
                        val h = RoomHistoryItem(
                            id = "h-end-$roomId-$now",
                            timestampLabel = wibNow,
                            actorLabel = userName,
                            statusLabel = "Available",
                            summary = "Ended session & logged V$nextNum"
                        )
                        r.copy(
                            status = RoomStatus.AVAILABLE,
                            reservedBy = null,
                            checkedInGroup = null,
                            checkedInOwnerName = null,
                            checkedInBatchBadge = null,
                            startTimeLabel = null,
                            startEpochMs = null,
                            endTimeLabel = null,
                            checkedInUntilLabel = null,
                            checkedInUntilEpochMs = null,
                            reasonLabel = null,
                            boundSlotLabel = null,
                            statusNote = null,
                            verifiedByAdmin = false,
                            statusSource = "UNVERIFIED",
                            reportedEmptyBy = null,
                            reportedEmptyAtEpochMs = null,
                            lastReportedBy = userName,
                            lastReportedEpochMs = now,
                            checkInMode = "TEAM",
                            openToShare = false,
                            recentHistory = (listOf(h) + r.recentHistory).take(5)
                        )
                    } else r
                }
            } else state.rooms

            val notifBody = buildString {
                append("$userName logged ${activeProject.name} V$nextNum (${safeStatus.label}).")
                if (releasedRoomName != null) append(" $releasedRoomName released.")
            }

            state.copy(
                rooms = updatedRooms,
                remindedRoomIds = if (roomId != null) state.remindedRoomIds - roomId else state.remindedRoomIds,
                versions = listOf(newVersion) + state.versions,
                documents = listOf(
                    ProjectDocument(
                        id = "doc-$now",
                        projectId = activeProject.id,
                        title = "${activeProject.name} (V$nextNum)",
                        platform = newVersion.platform,
                        owner = userName,
                        updatedAt = newVersion.timestamp,
                        link = newVersion.link
                    )
                ) + state.documents,
                notifications = listOf(
                    AppNotification(
                        id = "n-end-$now",
                        title = if (releasedRoomName != null) {
                            "${releasedRoomName.substringAfter("– ").trim()} Released & V$nextNum Logged"
                        } else "Version V$nextNum Logged",
                        body = notifBody,
                        timeLabel = currentWibLabel(now),
                        unread = true,
                        category = if (releasedRoomName != null) NotificationCategory.ROOM_OPENED else NotificationCategory.TEAM_VERSION,
                        roomId = roomId
                    )
                ) + state.notifications
            )
        }
        if (roomId != null) {
            val releasedRoom = _uiState.value.rooms.firstOrNull { it.id == roomId }
            if (releasedRoom != null) {
                val shortName = releasedRoom.name.substringAfter("– ").trim()
                dispatchRoomAlert(
                    roomId = roomId,
                    title = "$shortName is now Available!",
                    body = "Just released on ${releasedRoom.building} ${releasedRoom.floor}. Tap to check in now.",
                    isAvailableAlert = true
                )
            }
        }
    }

    fun openLogMeetingOutcome(meeting: Meeting) {
        val roomPart = if (meeting.boundRoomName != null) " at ${meeting.boundRoomName}" else ""
        val draft = VersionOutcomeDraft(
            projectName = _uiState.value.activeProject.name,
            contributor = _uiState.value.user.fullName,
            defaultStatus = VersionStatus.READY_FOR_REVIEW,
            defaultDescription = "Outcome from ${meeting.dayLabel} ${meeting.timeLabel} sync$roomPart: finalized edits & action items.",
            defaultPlatform = "Google Docs",
            originLabel = "From Session Outcome",
            releaseRoomId = meeting.boundRoomId
        )
        _uiState.update { state ->
            state.copy(
                pendingVersionOutcomeDraft = draft,
                currentScreen = AppScreen.VERSION_TRACKER
            )
        }
    }

    fun consumePendingOutcomeDraft() {
        _uiState.update { it.copy(pendingVersionOutcomeDraft = null) }
    }

    fun logNewVersion(
        contributor: String,
        platform: String,
        link: String,
        status: VersionStatus,
        description: String,
        originLabel: String? = null
    ) {
        val activeProject = _uiState.value.activeProject
        val nextNum = _uiState.value.nextVersionNumber
        // Personal drafts allow direct Final; Team snapshots enforce 2 peer approvals
        val initialStatus = if (!activeProject.isPersonal && status == VersionStatus.FINAL) {
            VersionStatus.READY_FOR_REVIEW
        } else status

        val entry = VersionEntry(
            id = "v-${activeProject.id}-$nextNum-${System.currentTimeMillis()}",
            projectId = activeProject.id,
            versionNumber = nextNum,
            contributor = contributor.trim().ifBlank { _uiState.value.user.fullName },
            timestamp = currentTimestamp(),
            status = initialStatus,
            description = description.trim(),
            platform = platform.ifBlank { "Google Docs" },
            link = link.trim(),
            projectName = activeProject.name,
            originLabel = originLabel,
            approvals = emptyList(),
            comments = emptyList()
        )
        val toastMsg = if (activeProject.isPersonal) {
            "Personal draft V$nextNum saved (${initialStatus.label})"
        } else {
            "Snapshot V$nextNum logged (${initialStatus.label})"
        }
        updateAndPersist(toastMsg) { state ->
            state.copy(
                versions = listOf(entry) + state.versions,
                pendingVersionOutcomeDraft = null,
                documents = listOf(
                    ProjectDocument(
                        id = "doc-${System.currentTimeMillis()}",
                        projectId = activeProject.id,
                        title = "${activeProject.name} (V$nextNum)",
                        platform = entry.platform,
                        owner = entry.contributor,
                        updatedAt = entry.timestamp,
                        link = entry.link
                    )
                ) + state.documents,
                notifications = listOf(
                    AppNotification(
                        id = "n-${System.currentTimeMillis()}",
                        title = "${entry.contributor} logged V$nextNum",
                        body = if (activeProject.isPersonal) {
                            "Personal draft saved in My Study Space."
                        } else {
                            "${activeProject.name} · ${entry.platform} snapshot ready for 2 peer approvals."
                        },
                        timeLabel = "Just now",
                        unread = true
                    )
                ) + state.notifications
            )
        }
    }

    fun markPersonalVersionFinal(versionId: String) {
        if (!_uiState.value.isPersonalMode) return
        val target = _uiState.value.versions.firstOrNull { it.id == versionId } ?: return
        updateAndPersist("${target.versionCode} marked Final") { state ->
            state.copy(
                versions = state.versions.map { v ->
                    if (v.id == versionId) v.copy(status = VersionStatus.FINAL) else v
                }
            )
        }
    }

    fun approveVersion(versionId: String, approverName: String) {
        val target = _uiState.value.versions.firstOrNull { it.id == versionId } ?: return
        val cleanApprover = approverName.trim().ifBlank { _uiState.value.user.fullName }
        if (target.approvals.any { it.equals(cleanApprover, ignoreCase = true) }) {
            showToast("$cleanApprover already approved ${target.versionCode}")
            return
        }
        val updatedApprovals = target.approvals + cleanApprover
        val promotedToFinal = updatedApprovals.size >= VersionEntry.REQUIRED_APPROVALS
        val newStatus = if (promotedToFinal) VersionStatus.FINAL else VersionStatus.READY_FOR_REVIEW

        val toastText = if (promotedToFinal) {
            "${target.versionCode} reached 2/2 approvals — Final (Approved)!"
        } else {
            "$cleanApprover approved ${target.versionCode} (${updatedApprovals.size}/2)"
        }

        updateAndPersist(toastText) { state ->
            state.copy(
                versions = state.versions.map { v ->
                    if (v.id == versionId) {
                        v.copy(approvals = updatedApprovals, status = newStatus)
                    } else v
                },
                notifications = listOf(
                    AppNotification(
                        id = "n-app-${System.currentTimeMillis()}",
                        title = if (promotedToFinal) {
                            "${target.versionCode} Final (Approved)"
                        } else {
                            "${target.versionCode} Approval (${updatedApprovals.size}/2)"
                        },
                        body = "$cleanApprover approved ${target.projectName} ${target.versionCode}.",
                        timeLabel = "Just now",
                        unread = true
                    )
                ) + state.notifications
            )
        }
    }

    fun addVersionComment(versionId: String, text: String) {
        val comment = ItemComment(
            id = "vc-${UUID.randomUUID().toString().take(6)}",
            author = _uiState.value.user.fullName,
            timestamp = currentTimestamp(),
            text = text.trim()
        )
        updateAndPersist("Revision note added") { state ->
            state.copy(
                versions = state.versions.map { v ->
                    if (v.id == versionId) v.copy(comments = v.comments + comment) else v
                }
            )
        }
    }

    // ---------------------------------------------------------
    // Project Workspace (Scoped by activeProject)
    // ---------------------------------------------------------
    fun toggleTask(taskId: String) {
        updateAndPersist("Task updated") { state ->
            state.copy(tasks = state.tasks.map { t ->
                if (t.id == taskId) t.copy(completed = !t.completed) else t
            })
        }
    }

    fun addTask(
        title: String,
        assignee: String,
        dueLabel: String,
        dueDateIso: String = "2026-12-30",
        priority: TaskPriority = TaskPriority.MEDIUM
    ) {
        val task = ProjectTask(
            id = "t-${UUID.randomUUID().toString().take(6)}",
            projectId = _uiState.value.activeProject.id,
            title = title.trim(),
            assignee = assignee.ifBlank { _uiState.value.user.fullName },
            dueLabel = dueLabel.ifBlank { "30 Dec" },
            completed = false,
            priority = priority,
            dueDateIso = dueDateIso.ifBlank { "2026-12-30" }
        )
        updateAndPersist("Task added to ${_uiState.value.activeProject.name}") { state ->
            state.copy(tasks = listOf(task) + state.tasks)
        }
    }

    fun addTaskComment(taskId: String, text: String) {
        val comment = ItemComment(
            id = "tc-${UUID.randomUUID().toString().take(6)}",
            author = _uiState.value.user.fullName,
            timestamp = currentTimestamp(),
            text = text.trim()
        )
        updateAndPersist("Comment posted on task") { state ->
            state.copy(
                tasks = state.tasks.map { t ->
                    if (t.id == taskId) t.copy(comments = t.comments + comment) else t
                }
            )
        }
    }

    fun postAnnouncement(message: String) {
        val announcement = ProjectAnnouncement(
            id = "an-${UUID.randomUUID().toString().take(6)}",
            projectId = _uiState.value.activeProject.id,
            author = _uiState.value.user.fullName,
            timestamp = currentTimestamp(),
            message = message.trim()
        )
        updateAndPersist("Announcement posted") { state ->
            state.copy(announcements = listOf(announcement) + state.announcements)
        }
    }

    fun inviteMember(name: String, email: String, role: String) {
        val cleanName = name.trim()
        val member = TeamMember(
            name = cleanName,
            role = role.ifBlank { "Student · Collaborator" },
            email = email.trim(),
            initials = cleanName.first().uppercase()
        )
        val activeProjId = _uiState.value.activeProject.id
        updateAndPersist("$cleanName invited to ${_uiState.value.activeProject.name}") { state ->
            state.copy(
                projects = state.projects.map { p ->
                    if (p.id == activeProjId) p.copy(members = p.members + member) else p
                }
            )
        }
    }

    // ---------------------------------------------------------
    // Intake Year (Angkatan) Registry & Student Batch Directory
    // ---------------------------------------------------------
    fun addOrUpdateIntakeYear(year: Int, status: IntakeStatus, label: String) {
        if (year !in 2000..2099) {
            showToast("Enter a valid 4-digit intake year (2000–2099)", isError = true)
            return
        }
        val cleanLabel = label.trim()
        val record = IntakeYearRecord(year = year, status = status, label = cleanLabel)
        val existed = _uiState.value.intakeYears.any { it.year == year }
        updateAndPersist(
            if (existed) "Updated Angkatan $year (${status.label})" else "Added Angkatan $year to JIU Registry"
        ) { state ->
            val updated = (state.intakeYears.filterNot { it.year == year } + record).sortedBy { it.year }
            state.copy(intakeYears = updated)
        }
    }

    fun updateIntakeYearStatus(year: Int, status: IntakeStatus) {
        updateAndPersist("Angkatan $year marked ${status.label}") { state ->
            state.copy(
                intakeYears = state.intakeYears.map { if (it.year == year) it.copy(status = status) else it }
            )
        }
    }

    fun upsertRegisteredStudent(student: RegisteredStudent) {
        val cleanNim = student.nim.trim().filter { it.isDigit() }
        val cleanName = student.fullName.trim()
        if (cleanNim.length < 4 || cleanName.isBlank()) {
            showToast("Please provide a valid NIM and full name", isError = true)
            return
        }
        val major = JiuMajorRegistry.findByCode(student.majorCode) ?: JiuMajorRegistry.defaultIsMajor
        val cleanEmail = student.email.trim().ifBlank {
            "${cleanName.lowercase(Locale.getDefault()).replace(" ", ".")}.${major.shortCode.lowercase(Locale.getDefault())}@jiu.ac.id"
        }
        val normalized = student.copy(
            nim = cleanNim,
            fullName = cleanName,
            majorCode = major.code,
            email = cleanEmail,
            notes = student.notes.trim()
        )
        val existed = _uiState.value.registeredStudents.any { it.nim == cleanNim }
        updateAndPersist(
            if (existed) "Updated $cleanName ($cleanNim · Angkatan ${normalized.intakeYear})"
            else "Registered $cleanName ($cleanNim · Angkatan ${normalized.intakeYear})"
        ) { state ->
            val updatedYears = if (state.intakeYears.none { it.year == normalized.intakeYear }) {
                (state.intakeYears + IntakeYearRecord(normalized.intakeYear, IntakeStatus.ACTIVE, "Batch ${normalized.intakeYear}"))
                    .sortedBy { it.year }
            } else state.intakeYears
            val updatedStudents = (state.registeredStudents.filterNot { it.nim == cleanNim } + normalized)
                .sortedBy { it.nim }
            val updatedProjects = state.projects.map { p ->
                p.copy(members = p.members.map { m ->
                    if (m.studentId == cleanNim) {
                        m.copy(
                            name = cleanName,
                            majorCode = major.code,
                            majorName = major.name,
                            intakeYear = normalized.intakeYear
                        )
                    } else m
                })
            }
            val updatedUser = if (state.user.studentId == cleanNim) {
                state.user.copy(
                    fullName = cleanName,
                    major = major.name,
                    majorCode = major.code,
                    intakeYear = normalized.intakeYear
                )
            } else state.user
            state.copy(
                intakeYears = updatedYears,
                registeredStudents = updatedStudents,
                projects = updatedProjects,
                user = updatedUser
            )
        }
    }

    fun updateStudentIntakeYear(nim: String, newYear: Int) {
        val target = _uiState.value.registeredStudents.firstOrNull { it.nim == nim } ?: return
        upsertRegisteredStudent(target.copy(intakeYear = newYear))
    }

    fun deleteRegisteredStudent(nim: String) {
        val target = _uiState.value.registeredStudents.firstOrNull { it.nim == nim } ?: return
        updateAndPersist("Removed ${target.fullName} ($nim) from directory") { state ->
            state.copy(registeredStudents = state.registeredStudents.filterNot { it.nim == nim })
        }
    }

    fun importStudentsBulk(raw: String): Int {
        val parsed = JiuIntakeRegistry.parseBulkStudents(raw, _uiState.value.intakeYears)
        if (parsed.isEmpty()) {
            showToast("No valid CSV/JSON student rows found", isError = true)
            return 0
        }
        updateAndPersist("Imported ${parsed.size} student record(s) into batch directory") { state ->
            val byNim = state.registeredStudents.associateBy { it.nim }.toMutableMap()
            val yearsMap = state.intakeYears.associateBy { it.year }.toMutableMap()
            parsed.forEach { s ->
                byNim[s.nim] = s
                if (!yearsMap.containsKey(s.intakeYear)) {
                    yearsMap[s.intakeYear] = IntakeYearRecord(s.intakeYear, IntakeStatus.ACTIVE, "Batch ${s.intakeYear}")
                }
            }
            state.copy(
                registeredStudents = byNim.values.sortedBy { it.nim },
                intakeYears = yearsMap.values.sortedBy { it.year }
            )
        }
        return parsed.size
    }

    // ---------------------------------------------------------
    // Assignment Brief Analyzer, Personal Q&A & Pre-Submission Checker
    // ---------------------------------------------------------
    fun saveAssignmentBrief(brief: AssignmentBrief) {
        val activeProj = _uiState.value.activeProject
        val scoped = brief.copy(projectId = activeProj.id)
        updateAndPersist("Analyzed ${scoped.fileName} for ${activeProj.name}") { state ->
            val updated = listOf(scoped) + state.assignmentBriefs.filterNot { it.projectId == activeProj.id }
            state.copy(
                assignmentBriefs = updated,
                lastPreCheckAudit = null,
                notifications = listOf(
                    AppNotification(
                        id = "n-brief-${System.currentTimeMillis()}",
                        title = "Assignment Brief Analyzed",
                        body = "${scoped.fileName} saved to ${activeProj.name}. Ready for Q&A & Pre-Check.",
                        timeLabel = "Just now",
                        unread = true
                    )
                ) + state.notifications
            )
        }
    }

    fun updateActiveBriefCriteria(criteria: AssignmentCriteria) {
        val activeBrief = _uiState.value.activeBrief ?: return
        val updatedBrief = activeBrief.copy(criteria = criteria)
        updateAndPersist("Assignment criteria confirmed & saved") { state ->
            state.copy(
                assignmentBriefs = state.assignmentBriefs.map {
                    if (it.projectId == activeBrief.projectId) updatedBrief else it
                }
            )
        }
    }

    fun clearActiveBrief() {
        val activeProj = _uiState.value.activeProject
        updateAndPersist("Removed assignment brief from ${activeProj.name}") { state ->
            state.copy(
                assignmentBriefs = state.assignmentBriefs.filterNot { it.projectId == activeProj.id },
                lastPreCheckAudit = null
            )
        }
    }

    fun syncBriefCriteriaToTasks(criteria: AssignmentCriteria) {
        val activeProj = _uiState.value.activeProject
        val existingTitles = _uiState.value.activeTasks.map { it.title.lowercase(Locale.ROOT) }.toSet()
        val candidates = buildList {
            if (criteria.requiredFormats.isNotEmpty()) {
                add("Submit in format: ${criteria.requiredFormats.joinToString(", ")}")
            }
            criteria.maxPages?.let { add("Keep report within max $it pages") }
            criteria.minWords?.let { add("Reach minimum $it words") }
            if (!criteria.fileNamingPattern.isNullOrBlank()) {
                add("Rename file to: ${criteria.fileNamingPattern}")
            }
            criteria.requiredSections.forEach { sec ->
                add("Include section: $sec")
            }
            criteria.customRules.forEach { rule ->
                add("Verify rule: $rule")
            }
        }
        val newTasks = candidates
            .filterNot { cand -> existingTitles.any { it.contains(cand.take(24).lowercase(Locale.ROOT)) } }
            .mapIndexed { idx, title ->
                ProjectTask(
                    id = "t-brief-${System.currentTimeMillis()}-$idx",
                    projectId = activeProj.id,
                    title = title,
                    assignee = _uiState.value.user.fullName,
                    dueLabel = criteria.deadline?.take(12) ?: "22 Jan",
                    completed = false,
                    originLabel = "From Brief",
                    sourceRefId = _uiState.value.activeBrief?.id,
                    priority = if (idx < 2) TaskPriority.HIGH else TaskPriority.MEDIUM,
                    dueDateIso = "2027-01-22"
                )
            }
        if (newTasks.isEmpty()) {
            showToast("All brief criteria are already synced to ${activeProj.name} tasks")
            return
        }
        updateAndPersist("Synced ${newTasks.size} criteria to ${activeProj.name} checklist") { state ->
            state.copy(tasks = newTasks + state.tasks)
        }
    }

    fun answerFromActiveBrief(query: String): BriefAnswerResult? {
        val brief = _uiState.value.activeBrief ?: return null
        return AssignmentAnalyzerService.answerFromBrief(brief, query)
    }

    fun setLastPreCheckAudit(report: PreSubmissionAuditReport) {
        _uiState.update { it.copy(lastPreCheckAudit = report) }
    }

    fun logCheckedDraftToVersionTracker(
        report: PreSubmissionAuditReport,
        externalLink: String,
        summaryNote: String
    ) {
        val activeProj = _uiState.value.activeProject
        val nextNum = _uiState.value.nextVersionNumber
        val user = _uiState.value.user
        val cleanNote = summaryNote.trim().ifBlank {
            val missing = if (report.corrections.isEmpty()) "All criteria passed!"
            else "${report.corrections.size} fix(es) remaining."
            "Pre-Check Score: ${report.readinessScore}% (${report.draftFileName}) · $missing"
        }
        val status = when {
            report.readinessScore >= 85 && activeProj.isPersonal -> VersionStatus.FINAL
            report.readinessScore >= 85 -> VersionStatus.READY_FOR_REVIEW
            report.readinessScore >= 60 -> VersionStatus.IN_REVIEW
            else -> VersionStatus.DRAFT
        }
        val platform = when {
            externalLink.contains("github.com", ignoreCase = true) -> "GitHub Commit"
            report.draftExtension == "pdf" -> "PDF Export"
            else -> "Google Docs"
        }
        val entry = VersionEntry(
            id = "v-pre-${activeProj.id}-$nextNum-${System.currentTimeMillis()}",
            projectId = activeProj.id,
            versionNumber = nextNum,
            contributor = user.fullName,
            timestamp = currentTimestamp(),
            status = status,
            description = cleanNote,
            platform = platform,
            link = externalLink.trim().ifBlank { "https://classroom.google.com" },
            projectName = activeProj.name,
            originLabel = "Pre-Check ${report.readinessScore}%",
            preCheckScore = report.readinessScore
        )
        updateAndPersist("Logged V$nextNum · Pre-Check Score: ${report.readinessScore}% to Version Tracker") { state ->
            state.copy(
                versions = listOf(entry) + state.versions,
                documents = listOf(
                    ProjectDocument(
                        id = "doc-pre-${System.currentTimeMillis()}",
                        projectId = activeProj.id,
                        title = "${report.draftFileName} (V$nextNum · ${report.readinessScore}%)",
                        platform = platform,
                        owner = user.fullName,
                        updatedAt = entry.timestamp,
                        link = entry.link
                    )
                ) + state.documents,
                notifications = listOf(
                    AppNotification(
                        id = "n-pre-${System.currentTimeMillis()}",
                        title = "Checked Draft Logged (V$nextNum)",
                        body = "${report.draftFileName} scored ${report.readinessScore}% (${report.readinessLabel}).",
                        timeLabel = "Just now",
                        unread = true
                    )
                ) + state.notifications
            )
        }
    }

    // ---------------------------------------------------------
    // Profile & Settings
    // ---------------------------------------------------------
    fun updateProfile(profile: UserProfile) {
        updateAndPersist("Profile saved (${profile.majorBadge} · ${profile.batchBadge})") { state ->
            val updatedStudents = if (profile.studentId.isNotBlank()) {
                val entry = RegisteredStudent(
                    nim = profile.studentId,
                    fullName = profile.fullName,
                    majorCode = profile.majorCode,
                    intakeYear = profile.intakeYear,
                    email = profile.email,
                    notes = "Updated via Profile"
                )
                (state.registeredStudents.filterNot { it.nim == profile.studentId } + entry).sortedBy { it.nim }
            } else state.registeredStudents
            val updatedProjects = state.projects.map { p ->
                p.copy(members = p.members.map { m ->
                    if (m.studentId.isNotBlank() && m.studentId == profile.studentId) {
                        m.copy(
                            name = profile.fullName,
                            majorCode = profile.majorCode,
                            majorName = profile.major,
                            intakeYear = profile.intakeYear
                        )
                    } else m
                })
            }
            state.copy(
                user = profile,
                registeredStudents = updatedStudents,
                projects = updatedProjects
            )
        }
    }

    fun resetDemoData() {
        dataService.resetAll()
        val fresh = CampusSyncUiState(
            syncMode = dataService.syncMode,
            currentScreen = AppScreen.DASHBOARD,
            isAuthenticated = true,
            showDashboardResetBanner = true,
            toast = ToastMessage(System.currentTimeMillis(), "JIU demo data restored")
        )
        dataService.saveState(fresh)
        _uiState.value = fresh
    }

    private fun currentTimestamp(): String {
        val sdf = SimpleDateFormat("dd MMMM, HH:mm", Locale.getDefault())
        return sdf.format(Date())
    }

    private fun currentDateShort(): String {
        return SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date())
    }

    private fun currentWibLabel(epochMs: Long = System.currentTimeMillis()): String {
        val sdf = SimpleDateFormat("HH:mm", Locale.US).apply {
            timeZone = java.util.TimeZone.getTimeZone("Asia/Jakarta")
        }
        return "${sdf.format(Date(epochMs))} WIB"
    }

    companion object {
        const val DEMO_ADMIN_PASSKEY = "JIU-ADMIN-2026"
        const val COOLDOWN_MS = 5L * 60L * 1000L
    }
}
