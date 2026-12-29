package com.example.data

enum class AppScreen(val label: String) {
    LANDING("Home"),
    AUTH("Sign In"),
    DASHBOARD("Dashboard"),
    FAQ_HUB("FAQ Hub"),
    TIMETABLE("Timetable Matcher"),
    CLASSROOM_FINDER("Classroom Finder"),
    VERSION_TRACKER("Version Tracker"),
    WORKSPACE("Project Workspace"),
    SETTINGS("Profile & Settings"),
    ADMIN_PORTAL_GATE("Admin Access Gate"),
    INTAKE_REGISTRY("Third-Party / Admin Intake Dashboard"),
    HELP_GUIDE("Panduan / Help")
}

enum class AuthMode(val title: String) {
    LOGIN("Welcome back"),
    SIGN_UP("Create your account"),
    FORGOT_PASSWORD("Reset your password")
}

enum class UserRole(val displayName: String) {
    STUDENT("Student"),
    TEAM_LEADER("Team Leader"),
    LECTURER("Lecturer"),
    ADMINISTRATOR("Administrator");

    val canVerifyOfficialDocs: Boolean
        get() = this == LECTURER || this == ADMINISTRATOR
}

enum class WorkspaceMode(val label: String) {
    PERSONAL("Personal"),
    TEAM("Team Workspace")
}

enum class SyncMode(val badgeText: String) {
    LIVE_SUPABASE("● Live Sync Active"),
    LOCAL_DEMO("● Local Demo Sync")
}

enum class NotificationPermissionStatus(val badgeLabel: String) {
    ACTIVE("Phone Alerts: Active"),
    OFF("Alerts: Off"),
    BLOCKED("Blocked in Device Settings")
}

enum class AlertScope(val label: String, val description: String) {
    ALL_ROOMS("All JIU Rooms", "Notify for any change in Union 201–205 & Main 211"),
    WATCHED_ONLY("Watched Rooms Only", "Only notify for rooms you pin with Notify When Free"),
    MUTED("Muted", "Silence room pop-up alerts (still visible in Notification Center)")
}

enum class NotificationCategory(val badgeLabel: String) {
    ROOM_LOCK("Room Lock"),
    ROOM_OPENED("Room Opened"),
    BOOKING_REPORT("Booking Report"),
    SESSION_ENDING("Session Ending"),
    TEAM_VERSION("Team / Version")
}

data class SystemAlertBanner(
    val id: Long,
    val title: String,
    val body: String,
    val roomId: String? = null,
    val isAvailableAlert: Boolean = false
)

enum class FaqTrustLevel(val badgeLabel: String) {
    OFFICIAL_VERIFIED("Official Course Doc (Verified)"),
    STUDENT_NOTE("Student Note (Community)")
}

enum class TaskPriority(val label: String) {
    HIGH("High"),
    MEDIUM("Medium"),
    LOW("Low")
}

enum class ExceptionType(val label: String) {
    CANCELLED("Class Cancelled"),
    EXTRA_BUSY("Extra Lab / Session")
}

data class ItemComment(
    val id: String,
    val author: String,
    val timestamp: String,
    val text: String
)

data class TeamMember(
    val name: String,
    val role: String,
    val email: String,
    val initials: String,
    val studentId: String = "",
    val majorCode: String = "05",
    val majorName: String = "Information Systems",
    val isLeader: Boolean = false,
    val intakeYear: Int = 2025
) {
    val majorBadge: String
        get() = "${JiuMajorRegistry.findByCode(majorCode)?.shortCode ?: "IS"} – $majorCode"

    val shortBatchBadge: String
        get() = JiuIntakeRegistry.shortBadge(intakeYear)

    val majorAndBatchBadge: String
        get() = "$majorBadge · $shortBatchBadge"

    val fullBatchLabel: String
        get() = "$name · ${JiuMajorRegistry.findByCode(majorCode)?.shortCode ?: "IS"} ($majorCode) · $shortBatchBadge"
}

data class CampusProject(
    val id: String,
    val name: String,
    val courseOrEvent: String,
    val description: String,
    val members: List<TeamMember>,
    val createdAt: String,
    val mode: WorkspaceMode = WorkspaceMode.TEAM,
    val inviteCode: String? = null
) {
    val isPersonal: Boolean get() = mode == WorkspaceMode.PERSONAL
}

data class CampusTimeBlock(
    val id: String,
    val label: String,
    val startMinutes: Int,
    val endMinutes: Int,
    val isLunchBreak: Boolean = false,
    val isSoftBlock: Boolean = false,
    val softBlockReason: String? = null
) {
    val startHour: Int get() = startMinutes / 60
    val endHour: Int get() = (endMinutes + 59) / 60
}

data class ScheduleException(
    val id: String,
    val memberName: String,
    val day: String,
    val startHour: Int,
    val endHour: Int,
    val title: String,
    val type: ExceptionType,
    val expiresDateIso: String? = null
)

data class UserProfile(
    val fullName: String,
    val studentId: String,
    val university: String,
    val major: String,
    val majorCode: String = "05",
    val academicYear: String,
    val email: String,
    val role: UserRole,
    val intakeYear: Int = 2025
) {
    val majorBadge: String
        get() = "${JiuMajorRegistry.findByCode(majorCode)?.shortCode ?: "IS"} – $majorCode"

    val batchBadge: String
        get() = "Angkatan $intakeYear"

    val shortBatchBadge: String
        get() = JiuIntakeRegistry.shortBadge(intakeYear)

    val majorAndBatchBadge: String
        get() = "$majorBadge · $shortBatchBadge"
}

data class FaqItem(
    val id: String,
    val category: String,
    val question: String,
    val answer: String,
    val source: String,
    val confidence: String,
    val keywords: List<String>,
    val trustLevel: FaqTrustLevel = FaqTrustLevel.OFFICIAL_VERIFIED,
    val authorName: String = "JIU Academic Office",
    val majorTags: List<String> = emptyList() // empty = General JIU guideline
)

data class UnansweredQuestion(
    val id: String,
    val question: String,
    val submittedBy: String,
    val timestamp: String,
    val status: String, // "Pending" or "Answered"
    val answeredBy: String? = null,
    val answerText: String? = null,
    val promotedFaqId: String? = null
)

data class ScheduleBlock(
    val id: String,
    val memberName: String,
    val day: String, // Mon, Tue, Wed, Thu, Fri
    val startHour: Int,
    val endHour: Int,
    val title: String,
    val isSelfStudy: Boolean = false
)

data class OverlapSlot(
    val day: String,
    val timeBlock: CampusTimeBlock,
    val freeMembers: List<String>,
    val busyMembers: List<String> = emptyList(),
    val totalSelected: Int,
    val isBestFit: Boolean = false
) {
    val availabilityPercent: Int
        get() = if (totalSelected == 0) 0 else (freeMembers.size * 100) / totalSelected

    val formattedRange: String
        get() = "${timeBlock.label} WIB"

    val slotKey: String
        get() = "$day ${timeBlock.label} WIB"
}

data class Meeting(
    val id: String,
    val projectId: String = SeedData.PERSONAL_WORKSPACE_ID,
    val title: String,
    val dayLabel: String,
    val timeLabel: String,
    val location: String,
    val attendees: List<String>,
    val slotKey: String = SeedData.OPTIMAL_SLOT_KEY,
    val boundRoomId: String? = null,
    val boundRoomName: String? = null,
    val isSoloStudy: Boolean = false
)

enum class RoomStatus(val label: String) {
    AVAILABLE("Available"),
    RESERVED("Reserved"),
    OCCUPIED("Occupied"),
    MAINTENANCE("Maintenance / Closed")
}

data class RoomHistoryItem(
    val id: String,
    val timestampLabel: String,
    val actorLabel: String,
    val statusLabel: String,
    val summary: String,
    val isAdminAction: Boolean = false
)

data class RoomFlagAlert(
    val id: String,
    val roomId: String,
    val roomName: String,
    val reporterLabel: String,
    val timestampLabel: String,
    val timestampEpochMs: Long,
    val note: String,
    val isAdminLockedRoom: Boolean,
    val resolved: Boolean = false
)

data class CampusRoom(
    val id: String,
    val building: String,
    val name: String,
    val capacity: Int,
    val facilities: List<String>,
    val status: RoomStatus,
    val availableUntil: String,
    val isFeatured: Boolean = false,
    val reservedBy: String? = null,
    val availableSlots: List<String> = emptyList(),
    val boundSlotLabel: String? = null,
    val floor: String = "Floor 2",
    val capacityLabel: String = "$capacity Students",
    val statusNote: String? = null,
    val checkedInGroup: String? = null,
    val checkedInUntilLabel: String? = null,
    val checkedInUntilEpochMs: Long? = null,
    val lastReportedBy: String? = null,
    val lastReportedEpochMs: Long? = null,
    val checkInMode: String = "TEAM", // "SOLO" or "TEAM"
    val openToShare: Boolean = false,
    val verifiedByAdmin: Boolean = false,
    val statusSource: String = "UNVERIFIED", // "ADMIN", "STUDENT", "UNVERIFIED"
    val checkedInOwnerName: String? = null,
    val checkedInBatchBadge: String? = null,
    val startTimeLabel: String? = null,
    val startEpochMs: Long? = null,
    val endTimeLabel: String? = null,
    val reasonLabel: String? = null,
    val reportedEmptyBy: String? = null,
    val reportedEmptyAtEpochMs: Long? = null,
    val recentHistory: List<RoomHistoryItem> = emptyList()
)

enum class VersionStatus(val label: String) {
    DRAFT("Draft"),
    IN_REVIEW("In Review"),
    READY_FOR_REVIEW("Ready for Review"),
    FINAL("Final (Approved)")
}

data class VersionEntry(
    val id: String,
    val projectId: String = SeedData.TEAM_PROJECT_ID,
    val versionNumber: Int,
    val contributor: String,
    val timestamp: String,
    val status: VersionStatus,
    val description: String,
    val platform: String,
    val link: String,
    val projectName: String = SeedData.ACTIVE_TEAM_PROJECT_NAME,
    val originLabel: String? = null,
    val approvals: List<String> = emptyList(),
    val comments: List<ItemComment> = emptyList(),
    val preCheckScore: Int? = null
) {
    val versionCode: String get() = "V$versionNumber"

    companion object {
        const val REQUIRED_APPROVALS = 2
    }
}

data class VersionOutcomeDraft(
    val projectName: String,
    val contributor: String,
    val defaultStatus: VersionStatus,
    val defaultDescription: String,
    val defaultPlatform: String,
    val originLabel: String,
    val releaseRoomId: String? = null
)

data class ProjectTask(
    val id: String,
    val projectId: String = SeedData.TEAM_PROJECT_ID,
    val title: String,
    val assignee: String,
    val dueLabel: String,
    val completed: Boolean,
    val originLabel: String? = null,
    val sourceRefId: String? = null,
    val priority: TaskPriority = TaskPriority.MEDIUM,
    val dueDateIso: String = "2027-01-20",
    val comments: List<ItemComment> = emptyList()
) {
    fun isOverdue(todayIso: String): Boolean {
        return !completed && dueDateIso.isNotBlank() && dueDateIso < todayIso
    }
}

data class ProjectAnnouncement(
    val id: String,
    val projectId: String = SeedData.TEAM_PROJECT_ID,
    val author: String,
    val timestamp: String,
    val message: String
)

data class ProjectDocument(
    val id: String,
    val projectId: String = SeedData.TEAM_PROJECT_ID,
    val title: String,
    val platform: String,
    val owner: String,
    val updatedAt: String,
    val link: String
)

data class AppNotification(
    val id: String,
    val title: String,
    val body: String,
    val timeLabel: String,
    val unread: Boolean,
    val category: NotificationCategory = NotificationCategory.TEAM_VERSION,
    val roomId: String? = null
)

data class DailyActivity(
    val day: String,
    val score: Int
)

data class ToastMessage(
    val id: Long,
    val text: String,
    val isError: Boolean = false
)

data class CampusSyncUiState(
    val schemaVersion: Int = CampusDataService.CURRENT_SCHEMA_VERSION,
    val syncMode: SyncMode = SyncMode.LOCAL_DEMO,
    val nowEpochMs: Long = System.currentTimeMillis(),
    val todayIso: String = SeedData.DEFAULT_TODAY_ISO,
    val currentScreen: AppScreen = AppScreen.LANDING,
    val isAuthenticated: Boolean = false,
    val isAdminPortalUnlocked: Boolean = false,
    val authMode: AuthMode = AuthMode.LOGIN,
    val user: UserProfile = SeedData.defaultUser,
    val projects: List<CampusProject> = SeedData.defaultProjects,
    val selectedProjectId: String = SeedData.PERSONAL_WORKSPACE_ID,
    val faqs: List<FaqItem> = SeedData.defaultFaqs,
    val unansweredQuestions: List<UnansweredQuestion> = SeedData.defaultUnansweredQuestions,
    val schedules: List<ScheduleBlock> = SeedData.defaultSchedules,
    val scheduleExceptions: List<ScheduleException> = SeedData.defaultScheduleExceptions,
    val excludeSoftBlocks: Boolean = true,
    val activeMemberFilter: Set<String> = setOf("Laura", "Nata", "Marvel"),
    val meetingDurationHours: Int = 2,
    val isSyncingCalendar: Boolean = false,
    val lastCalendarSyncLabel: String? = null,
    val lastIcsImportLabel: String? = null,
    val lastIcsImportFileName: String? = null,
    val memberScheduleConfirmedAt: Map<String, Long> = TimetableBridgeService.defaultConfirmedMap(),
    val meetings: List<Meeting> = SeedData.defaultMeetings,
    val rooms: List<CampusRoom> = SeedData.defaultRooms,
    val versions: List<VersionEntry> = SeedData.defaultVersions,
    val tasks: List<ProjectTask> = SeedData.defaultTasks,
    val announcements: List<ProjectAnnouncement> = SeedData.defaultAnnouncements,
    val documents: List<ProjectDocument> = SeedData.defaultDocuments,
    val notifications: List<AppNotification> = SeedData.defaultNotifications,
    val weeklyActivity: List<DailyActivity> = SeedData.defaultWeeklyActivity,
    val globalSearchQuery: String = "",
    val activeRoomSlotFilter: String? = null,
    val highlightedRoomId: String? = null,
    val pendingVersionOutcomeDraft: VersionOutcomeDraft? = null,
    val showDashboardResetBanner: Boolean = true,
    val phoneAlertsEnabled: Boolean = false,
    val hasRequestedAlertPermission: Boolean = false,
    val alertScope: AlertScope = AlertScope.ALL_ROOMS,
    val watchedRoomIds: Set<String> = emptySet(),
    val alertPermissionStatus: NotificationPermissionStatus = NotificationPermissionStatus.OFF,
    val systemBannerAlert: SystemAlertBanner? = null,
    val intakeYears: List<IntakeYearRecord> = SeedData.defaultIntakeYears,
    val registeredStudents: List<RegisteredStudent> = SeedData.defaultRegisteredStudents,
    val assignmentBriefs: List<AssignmentBrief> = emptyList(),
    val lastPreCheckAudit: PreSubmissionAuditReport? = null,
    val roomFlags: List<RoomFlagAlert> = emptyList(),
    val roomReportCooldowns: Map<String, Long> = emptyMap(),
    val roomActivityLog: List<RoomHistoryItem> = SeedData.defaultRoomActivityLog,
    val remindedRoomIds: Set<String> = emptySet(),
    val hasCompletedOnboarding: Boolean = false,
    val completedGuideSections: Set<String> = emptySet(),
    val activeGuideSectionId: String? = null,
    val toast: ToastMessage? = null
) {
    val activeProject: CampusProject
        get() = projects.firstOrNull { it.id == selectedProjectId }
            ?: projects.firstOrNull()
            ?: SeedData.defaultProjects.first()

    val activeBrief: AssignmentBrief?
        get() = assignmentBriefs.firstOrNull { it.projectId == activeProject.id }

    val isPersonalMode: Boolean
        get() = activeProject.isPersonal

    val teamMembers: List<TeamMember>
        get() = activeProject.members

    val teamProjectsCount: Int
        get() = projects.count { !it.isPersonal }

    val activeProjectCount: Int
        get() = projects.size

    val activeTasks: List<ProjectTask>
        get() = tasks.filter { it.projectId == activeProject.id }

    val activeVersions: List<VersionEntry>
        get() = versions.filter { it.projectId == activeProject.id }

    val activeMeetings: List<Meeting>
        get() = meetings.filter { it.projectId == activeProject.id }

    val activeAnnouncements: List<ProjectAnnouncement>
        get() = announcements.filter { it.projectId == activeProject.id }

    val activeDocuments: List<ProjectDocument>
        get() = documents.filter { it.projectId == activeProject.id }

    val pendingTasksCount: Int get() = activeTasks.count { !it.completed }
    val completedTasksCount: Int get() = activeTasks.count { it.completed }
    val overdueTasksCount: Int get() = activeTasks.count { it.isOverdue(todayIso) }
    val pendingUnansweredCount: Int get() = unansweredQuestions.count { it.status == "Pending" }

    val projectProgress: Float
        get() = if (activeTasks.isEmpty()) 0f else activeTasks.count { it.completed }.toFloat() / activeTasks.size.toFloat()

    val latestVersion: VersionEntry?
        get() = activeVersions.maxByOrNull { it.versionNumber }

    val nextVersionNumber: Int
        get() = (activeVersions.maxOfOrNull { it.versionNumber } ?: 0) + 1

    val upcomingMeeting: Meeting?
        get() = activeMeetings.firstOrNull()

    val unreadNotificationsCount: Int
        get() = notifications.count { it.unread }

    val unreadRoomFlagsCount: Int
        get() = roomFlags.count { !it.resolved }
}
