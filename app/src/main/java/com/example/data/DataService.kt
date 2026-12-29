package com.example.data

import android.content.Context
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import org.json.JSONArray
import org.json.JSONObject

// ============================================================================
// SUPABASE REALTIME CONFIGURATION (Leave blank for automatic Local Demo Sync)
// Set these values via Secrets / BuildConfig or here to enable live cloud sync
// across devices (rooms, tasks, meetings, version_logs realtime channels).
// ============================================================================
object SupabaseConfig {
    const val SUPABASE_URL: String = ""
    const val SUPABASE_ANON_KEY: String = ""

    val isConfigured: Boolean
        get() = SUPABASE_URL.isNotBlank() && SUPABASE_ANON_KEY.isNotBlank()
}

/**
 * Centralized real-time DataService contract supporting Supabase Realtime
 * with graceful fallback to local SharedPreferences + in-process BroadcastChannel equivalent.
 */
interface DataService {
    val schemaVersion: Int
    val syncMode: SyncMode
    val realtimeEvents: SharedFlow<String>
    fun loadState(): CampusSyncUiState?
    fun saveState(state: CampusSyncUiState, broadcastEvent: String? = null): Boolean
    fun resetAll(): Boolean
}

class CampusDataService(context: Context) : DataService {
    override val schemaVersion: Int = CURRENT_SCHEMA_VERSION
    override val syncMode: SyncMode = if (SupabaseConfig.isConfigured) {
        SyncMode.LIVE_SUPABASE
    } else {
        SyncMode.LOCAL_DEMO
    }

    // Android equivalent of BroadcastChannel for instant reactive cross-component sync
    private val _realtimeEvents = MutableSharedFlow<String>(extraBufferCapacity = 32)
    override val realtimeEvents: SharedFlow<String> = _realtimeEvents.asSharedFlow()

    private val prefs = try {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    } catch (_: Exception) {
        null
    }

    override fun loadState(): CampusSyncUiState? {
        return try {
            val raw = prefs?.getString(KEY_STATE, null) ?: return null
            val root = JSONObject(raw)
            val savedVersion = root.optInt("schemaVersion", 1)

            // Upgrade smoothly to schema v6 with all-IS (05) demo accounts & Dual Mode
            if (savedVersion < CURRENT_SCHEMA_VERSION) {
                val isAuth = root.optBoolean("isAuthenticated", false)
                val fresh = CampusSyncUiState(
                    syncMode = syncMode,
                    isAuthenticated = isAuth,
                    currentScreen = if (isAuth) AppScreen.DASHBOARD else AppScreen.LANDING
                )
                saveState(fresh)
                return fresh
            }

            val userObj = root.optJSONObject("user")
            val user = if (userObj != null) {
                UserProfile(
                    fullName = userObj.optString("fullName", SeedData.defaultUser.fullName),
                    studentId = userObj.optString("studentId", SeedData.defaultUser.studentId),
                    university = userObj.optString("university", SeedData.UNIVERSITY_NAME),
                    major = userObj.optString("major", SeedData.defaultUser.major),
                    majorCode = userObj.optString("majorCode", "05"),
                    academicYear = userObj.optString("academicYear", SeedData.defaultUser.academicYear),
                    email = userObj.optString("email", SeedData.defaultUser.email),
                    role = runCatching { UserRole.valueOf(userObj.optString("role", "TEAM_LEADER")) }
                        .getOrDefault(UserRole.TEAM_LEADER),
                    intakeYear = userObj.optInt("intakeYear", 2025)
                )
            } else SeedData.defaultUser

            val projects = root.optJSONArray("projects")?.let { arr ->
                List(arr.length()) { i ->
                    val o = arr.getJSONObject(i)
                    val members = o.optJSONArray("members")?.let { mArr ->
                        List(mArr.length()) { j ->
                            val m = mArr.getJSONObject(j)
                            TeamMember(
                                name = m.getString("name"),
                                role = m.getString("role"),
                                email = m.getString("email"),
                                initials = m.getString("initials"),
                                studentId = m.optString("studentId", ""),
                                majorCode = m.optString("majorCode", "05"),
                                majorName = m.optString("majorName", "Information Systems"),
                                isLeader = m.optBoolean("isLeader", false),
                                intakeYear = m.optInt(
                                    "intakeYear",
                                    if (m.optString("studentId", "") == "052024003" || m.optString("name") == "Marvel") 2024 else 2025
                                )
                            )
                        }
                    } ?: SeedData.defaultTeamMembers
                    CampusProject(
                        id = o.getString("id"),
                        name = o.getString("name"),
                        courseOrEvent = o.optString("courseOrEvent", "JIU Coursework"),
                        description = o.optString("description", ""),
                        members = members,
                        createdAt = o.optString("createdAt", "Today"),
                        mode = runCatching { WorkspaceMode.valueOf(o.optString("mode", "TEAM")) }
                            .getOrDefault(WorkspaceMode.TEAM),
                        inviteCode = o.optString("inviteCode", "").ifBlank { null }
                    )
                }
            } ?: SeedData.defaultProjects

            val faqs = root.optJSONArray("faqs")?.let { arr ->
                List(arr.length()) { i ->
                    val o = arr.getJSONObject(i)
                    val kw = o.optJSONArray("keywords")?.let { kArr ->
                        List(kArr.length()) { kArr.getString(it) }
                    } ?: emptyList()
                    val mTags = o.optJSONArray("majorTags")?.let { tArr ->
                        List(tArr.length()) { tArr.getString(it) }
                    } ?: emptyList()
                    FaqItem(
                        id = o.getString("id"),
                        category = o.getString("category"),
                        question = o.getString("question"),
                        answer = o.getString("answer"),
                        source = o.getString("source"),
                        confidence = o.getString("confidence"),
                        keywords = kw,
                        trustLevel = runCatching {
                            FaqTrustLevel.valueOf(o.optString("trustLevel", FaqTrustLevel.OFFICIAL_VERIFIED.name))
                        }.getOrDefault(FaqTrustLevel.OFFICIAL_VERIFIED),
                        authorName = o.optString("authorName", "JIU Academic Office"),
                        majorTags = mTags
                    )
                }
            } ?: SeedData.defaultFaqs

            val unanswered = root.optJSONArray("unansweredQuestions")?.let { arr ->
                List(arr.length()) { i ->
                    val o = arr.getJSONObject(i)
                    UnansweredQuestion(
                        id = o.getString("id"),
                        question = o.getString("question"),
                        submittedBy = o.getString("submittedBy"),
                        timestamp = o.getString("timestamp"),
                        status = o.getString("status"),
                        answeredBy = o.optString("answeredBy", "").ifBlank { null },
                        answerText = o.optString("answerText", "").ifBlank { null },
                        promotedFaqId = o.optString("promotedFaqId", "").ifBlank { null }
                    )
                }
            } ?: SeedData.defaultUnansweredQuestions

            val schedules = root.optJSONArray("schedules")?.let { arr ->
                List(arr.length()) { i ->
                    val o = arr.getJSONObject(i)
                    ScheduleBlock(
                        id = o.getString("id"),
                        memberName = o.getString("memberName"),
                        day = o.getString("day"),
                        startHour = o.getInt("startHour"),
                        endHour = o.getInt("endHour"),
                        title = o.getString("title"),
                        isSelfStudy = o.optBoolean("isSelfStudy", false)
                    )
                }
            } ?: SeedData.defaultSchedules

            val exceptions = root.optJSONArray("scheduleExceptions")?.let { arr ->
                List(arr.length()) { i ->
                    val o = arr.getJSONObject(i)
                    ScheduleException(
                        id = o.getString("id"),
                        memberName = o.getString("memberName"),
                        day = o.getString("day"),
                        startHour = o.getInt("startHour"),
                        endHour = o.getInt("endHour"),
                        title = o.getString("title"),
                        type = runCatching { ExceptionType.valueOf(o.optString("type", "CANCELLED")) }
                            .getOrDefault(ExceptionType.CANCELLED),
                        expiresDateIso = o.optString("expiresDateIso", "").ifBlank { null }
                    )
                }
            } ?: SeedData.defaultScheduleExceptions

            val meetings = root.optJSONArray("meetings")?.let { arr ->
                List(arr.length()) { i ->
                    val o = arr.getJSONObject(i)
                    val attendees = o.optJSONArray("attendees")?.let { a ->
                        List(a.length()) { a.getString(it) }
                    } ?: emptyList()
                    Meeting(
                        id = o.getString("id"),
                        projectId = o.optString("projectId", SeedData.PERSONAL_WORKSPACE_ID),
                        title = o.getString("title"),
                        dayLabel = o.getString("dayLabel"),
                        timeLabel = o.getString("timeLabel"),
                        location = o.getString("location"),
                        attendees = attendees,
                        slotKey = o.optString("slotKey", SeedData.OPTIMAL_SLOT_KEY),
                        boundRoomId = o.optString("boundRoomId", "").ifBlank { null },
                        boundRoomName = o.optString("boundRoomName", "").ifBlank { null },
                        isSoloStudy = o.optBoolean("isSoloStudy", false)
                    )
                }
            } ?: SeedData.defaultMeetings

            val rooms = root.optJSONArray("rooms")?.let { arr ->
                List(arr.length()) { i ->
                    val o = arr.getJSONObject(i)
                    val facilities = o.optJSONArray("facilities")?.let { f ->
                        List(f.length()) { f.getString(it) }
                    } ?: emptyList()
                    val defaultRoom = SeedData.defaultRooms.find { it.id == o.getString("id") }
                    val slots = o.optJSONArray("availableSlots")?.let { s ->
                        List(s.length()) { s.getString(it) }
                    } ?: (defaultRoom?.availableSlots ?: emptyList())
                    val cap = o.getInt("capacity")
                    val checkedInUntil = if (o.has("checkedInUntilEpochMs") && o.optLong("checkedInUntilEpochMs", -1L) > 0L) {
                        o.optLong("checkedInUntilEpochMs")
                    } else null
                    val lastReportedMs = if (o.has("lastReportedEpochMs") && o.optLong("lastReportedEpochMs", -1L) > 0L) {
                        o.optLong("lastReportedEpochMs")
                    } else null
                    val startEpoch = if (o.has("startEpochMs") && o.optLong("startEpochMs", -1L) > 0L) o.optLong("startEpochMs") else null
                    val reportedEmptyMs = if (o.has("reportedEmptyAtEpochMs") && o.optLong("reportedEmptyAtEpochMs", -1L) > 0L) o.optLong("reportedEmptyAtEpochMs") else null
                    CampusRoom(
                        id = o.getString("id"),
                        building = o.getString("building"),
                        name = o.getString("name"),
                        capacity = cap,
                        facilities = facilities,
                        status = runCatching { RoomStatus.valueOf(o.getString("status")) }
                            .getOrDefault(RoomStatus.AVAILABLE),
                        availableUntil = o.getString("availableUntil"),
                        isFeatured = o.optBoolean("isFeatured", false),
                        reservedBy = o.optString("reservedBy", "").ifBlank { null },
                        availableSlots = slots,
                        boundSlotLabel = o.optString("boundSlotLabel", "").ifBlank { null },
                        floor = o.optString("floor", defaultRoom?.floor ?: "Floor 2"),
                        capacityLabel = o.optString("capacityLabel", defaultRoom?.capacityLabel ?: "$cap Students"),
                        statusNote = o.optString("statusNote", "").ifBlank { null },
                        checkedInGroup = o.optString("checkedInGroup", "").ifBlank { null },
                        checkedInUntilLabel = o.optString("checkedInUntilLabel", "").ifBlank { null },
                        checkedInUntilEpochMs = checkedInUntil,
                        lastReportedBy = o.optString("lastReportedBy", "").ifBlank { null },
                        lastReportedEpochMs = lastReportedMs,
                        checkInMode = o.optString("checkInMode", "TEAM"),
                        openToShare = o.optBoolean("openToShare", false),
                        verifiedByAdmin = o.optBoolean("verifiedByAdmin", defaultRoom?.verifiedByAdmin ?: false),
                        statusSource = o.optString("statusSource", defaultRoom?.statusSource ?: "UNVERIFIED"),
                        checkedInOwnerName = o.optString("checkedInOwnerName", "").ifBlank { null },
                        checkedInBatchBadge = o.optString("checkedInBatchBadge", "").ifBlank { null },
                        startTimeLabel = o.optString("startTimeLabel", "").ifBlank { null },
                        startEpochMs = startEpoch,
                        endTimeLabel = o.optString("endTimeLabel", "").ifBlank { null },
                        reasonLabel = o.optString("reasonLabel", "").ifBlank { null },
                        reportedEmptyBy = o.optString("reportedEmptyBy", "").ifBlank { null },
                        reportedEmptyAtEpochMs = reportedEmptyMs,
                        recentHistory = parseRoomHistory(o.optJSONArray("recentHistory"))
                    )
                }
            } ?: SeedData.defaultRooms

            val versions = root.optJSONArray("versions")?.let { arr ->
                List(arr.length()) { i ->
                    val o = arr.getJSONObject(i)
                    val approvals = o.optJSONArray("approvals")?.let { a ->
                        List(a.length()) { a.getString(it) }
                    } ?: emptyList()
                    VersionEntry(
                        id = o.getString("id"),
                        projectId = o.optString("projectId", SeedData.TEAM_PROJECT_ID),
                        versionNumber = o.getInt("versionNumber"),
                        contributor = o.getString("contributor"),
                        timestamp = o.getString("timestamp"),
                        status = runCatching { VersionStatus.valueOf(o.getString("status")) }
                            .getOrDefault(VersionStatus.DRAFT),
                        description = o.getString("description"),
                        platform = o.getString("platform"),
                        link = o.getString("link"),
                        projectName = o.optString("projectName", SeedData.ACTIVE_TEAM_PROJECT_NAME),
                        originLabel = o.optString("originLabel", "").ifBlank { null },
                        approvals = approvals,
                        comments = parseComments(o.optJSONArray("comments")),
                        preCheckScore = if (o.has("preCheckScore") && o.optInt("preCheckScore", -1) >= 0) {
                            o.optInt("preCheckScore")
                        } else null
                    )
                }
            } ?: SeedData.defaultVersions

            val tasks = root.optJSONArray("tasks")?.let { arr ->
                List(arr.length()) { i ->
                    val o = arr.getJSONObject(i)
                    ProjectTask(
                        id = o.getString("id"),
                        projectId = o.optString("projectId", SeedData.TEAM_PROJECT_ID),
                        title = o.getString("title"),
                        assignee = o.getString("assignee"),
                        dueLabel = o.getString("dueLabel"),
                        completed = o.getBoolean("completed"),
                        originLabel = o.optString("originLabel", "").ifBlank { null },
                        sourceRefId = o.optString("sourceRefId", "").ifBlank { null },
                        priority = runCatching { TaskPriority.valueOf(o.optString("priority", "MEDIUM")) }
                            .getOrDefault(TaskPriority.MEDIUM),
                        dueDateIso = o.optString("dueDateIso", "2027-01-20"),
                        comments = parseComments(o.optJSONArray("comments"))
                    )
                }
            } ?: SeedData.defaultTasks

            val announcements = root.optJSONArray("announcements")?.let { arr ->
                List(arr.length()) { i ->
                    val o = arr.getJSONObject(i)
                    ProjectAnnouncement(
                        id = o.getString("id"),
                        projectId = o.optString("projectId", SeedData.TEAM_PROJECT_ID),
                        author = o.getString("author"),
                        timestamp = o.getString("timestamp"),
                        message = o.getString("message")
                    )
                }
            } ?: SeedData.defaultAnnouncements

            val documents = root.optJSONArray("documents")?.let { arr ->
                List(arr.length()) { i ->
                    val o = arr.getJSONObject(i)
                    ProjectDocument(
                        id = o.getString("id"),
                        projectId = o.optString("projectId", SeedData.TEAM_PROJECT_ID),
                        title = o.getString("title"),
                        platform = o.getString("platform"),
                        owner = o.getString("owner"),
                        updatedAt = o.getString("updatedAt"),
                        link = o.getString("link")
                    )
                }
            } ?: SeedData.defaultDocuments

            val notifications = root.optJSONArray("notifications")?.let { arr ->
                List(arr.length()) { i ->
                    val o = arr.getJSONObject(i)
                    AppNotification(
                        id = o.getString("id"),
                        title = o.getString("title"),
                        body = o.getString("body"),
                        timeLabel = o.getString("timeLabel"),
                        unread = o.getBoolean("unread"),
                        category = runCatching {
                            NotificationCategory.valueOf(o.optString("category", NotificationCategory.TEAM_VERSION.name))
                        }.getOrDefault(NotificationCategory.TEAM_VERSION),
                        roomId = o.optString("roomId", "").ifBlank { null }
                    )
                }
            } ?: SeedData.defaultNotifications

            val watchedIds = root.optJSONArray("watchedRoomIds")?.let { wArr ->
                buildSet {
                    for (i in 0 until wArr.length()) {
                        add(wArr.getString(i))
                    }
                }
            } ?: emptySet()
            val alertScope = runCatching {
                AlertScope.valueOf(root.optString("alertScope", AlertScope.ALL_ROOMS.name))
            }.getOrDefault(AlertScope.ALL_ROOMS)

            val intakeYears = root.optJSONArray("intakeYears")?.let { yArr ->
                List(yArr.length()) { i ->
                    val o = yArr.getJSONObject(i)
                    IntakeYearRecord(
                        year = o.getInt("year"),
                        status = runCatching { IntakeStatus.valueOf(o.optString("status", IntakeStatus.ACTIVE.name)) }
                            .getOrDefault(IntakeStatus.ACTIVE),
                        label = o.optString("label", "")
                    )
                }
            }?.takeIf { it.isNotEmpty() } ?: SeedData.defaultIntakeYears

            val registeredStudents = root.optJSONArray("registeredStudents")?.let { sArr ->
                List(sArr.length()) { i ->
                    val o = sArr.getJSONObject(i)
                    RegisteredStudent(
                        nim = o.getString("nim"),
                        fullName = o.getString("fullName"),
                        majorCode = o.optString("majorCode", "05"),
                        intakeYear = o.optInt("intakeYear", 2025),
                        email = o.optString("email", ""),
                        notes = o.optString("notes", "")
                    )
                }
            } ?: SeedData.defaultRegisteredStudents

            val assignmentBriefs = root.optJSONArray("assignmentBriefs")?.let { bArr ->
                List(bArr.length()) { i ->
                    val o = bArr.getJSONObject(i)
                    val cObj = o.optJSONObject("criteria")
                    val formats = cObj?.optJSONArray("requiredFormats")?.let { f -> List(f.length()) { f.getString(it) } } ?: emptyList()
                    val sections = cObj?.optJSONArray("requiredSections")?.let { s -> List(s.length()) { s.getString(it) } } ?: emptyList()
                    val customs = cObj?.optJSONArray("customRules")?.let { cr -> List(cr.length()) { cr.getString(it) } } ?: emptyList()
                    AssignmentBrief(
                        id = o.getString("id"),
                        projectId = o.optString("projectId", SeedData.PERSONAL_WORKSPACE_ID),
                        fileName = o.getString("fileName"),
                        fileExtension = o.optString("fileExtension", "txt"),
                        rawText = o.optString("rawText", ""),
                        uploadedAt = o.optString("uploadedAt", "Today"),
                        pdfPageCount = if (o.has("pdfPageCount") && o.optInt("pdfPageCount", -1) >= 0) o.optInt("pdfPageCount") else null,
                        isScannedFallback = o.optBoolean("isScannedFallback", false),
                        criteria = AssignmentCriteria(
                            requiredFormats = formats,
                            maxPages = if (cObj != null && cObj.has("maxPages") && cObj.optInt("maxPages", -1) >= 0) cObj.optInt("maxPages") else null,
                            minWords = if (cObj != null && cObj.has("minWords") && cObj.optInt("minWords", -1) >= 0) cObj.optInt("minWords") else null,
                            maxWords = if (cObj != null && cObj.has("maxWords") && cObj.optInt("maxWords", -1) >= 0) cObj.optInt("maxWords") else null,
                            deadline = cObj?.optString("deadline", "")?.ifBlank { null },
                            fileNamingPattern = cObj?.optString("fileNamingPattern", "")?.ifBlank { null },
                            requiredSections = sections,
                            customRules = customs
                        )
                    )
                }
            } ?: emptyList()

            val isAuthenticated = root.optBoolean("isAuthenticated", false)
            val confirmedAtMap = root.optJSONObject("memberScheduleConfirmedAt")?.let { obj ->
                buildMap {
                    val keys = obj.keys()
                    while (keys.hasNext()) {
                        val k = keys.next()
                        put(k, obj.optLong(k, 0L))
                    }
                }
            } ?: TimetableBridgeService.defaultConfirmedMap()

            CampusSyncUiState(
                schemaVersion = CURRENT_SCHEMA_VERSION,
                syncMode = syncMode,
                currentScreen = if (isAuthenticated) AppScreen.DASHBOARD else AppScreen.LANDING,
                isAuthenticated = isAuthenticated,
                user = user,
                projects = projects,
                selectedProjectId = root.optString("selectedProjectId", SeedData.PERSONAL_WORKSPACE_ID)
                    .takeIf { id -> projects.any { it.id == id } } ?: projects.first().id,
                faqs = faqs,
                unansweredQuestions = unanswered,
                schedules = schedules,
                scheduleExceptions = exceptions,
                excludeSoftBlocks = root.optBoolean("excludeSoftBlocks", true),
                lastCalendarSyncLabel = root.optString("lastCalendarSyncLabel", "").ifBlank { null },
                lastIcsImportLabel = root.optString("lastIcsImportLabel", "").ifBlank { null },
                lastIcsImportFileName = root.optString("lastIcsImportFileName", "").ifBlank { null },
                memberScheduleConfirmedAt = confirmedAtMap,
                meetings = meetings,
                rooms = rooms,
                versions = versions,
                tasks = tasks,
                announcements = announcements,
                documents = documents,
                notifications = notifications,
                showDashboardResetBanner = root.optBoolean("showDashboardResetBanner", true),
                phoneAlertsEnabled = root.optBoolean("phoneAlertsEnabled", false),
                hasRequestedAlertPermission = root.optBoolean("hasRequestedAlertPermission", false),
                alertScope = alertScope,
                watchedRoomIds = watchedIds,
                intakeYears = intakeYears,
                registeredStudents = registeredStudents,
                assignmentBriefs = assignmentBriefs,
                roomFlags = parseRoomFlags(root.optJSONArray("roomFlags")),
                roomReportCooldowns = parseLongMap(root.optJSONObject("roomReportCooldowns")),
                roomActivityLog = root.optJSONArray("roomActivityLog")?.let { parseRoomHistory(it) }?.takeIf { it.isNotEmpty() }
                    ?: SeedData.defaultRoomActivityLog,
                hasCompletedOnboarding = root.optBoolean("hasCompletedOnboarding", false),
                completedGuideSections = root.optJSONArray("completedGuideSections")?.let { arr ->
                    buildSet { for (i in 0 until arr.length()) add(arr.getString(i)) }
                } ?: emptySet()
            )
        } catch (_: Exception) {
            null
        }
    }

    override fun saveState(state: CampusSyncUiState, broadcastEvent: String?): Boolean {
        return try {
            val root = JSONObject().apply {
                put("schemaVersion", CURRENT_SCHEMA_VERSION)
                put("isAuthenticated", state.isAuthenticated)
                put("selectedProjectId", state.selectedProjectId)
                put("excludeSoftBlocks", state.excludeSoftBlocks)
                put("lastCalendarSyncLabel", state.lastCalendarSyncLabel ?: "")
                put("showDashboardResetBanner", state.showDashboardResetBanner)
                put("phoneAlertsEnabled", state.phoneAlertsEnabled)
                put("hasRequestedAlertPermission", state.hasRequestedAlertPermission)
                put("alertScope", state.alertScope.name)
                put("watchedRoomIds", JSONArray(state.watchedRoomIds.toList()))
                put("user", JSONObject().apply {
                    put("fullName", state.user.fullName)
                    put("studentId", state.user.studentId)
                    put("university", state.user.university)
                    put("major", state.user.major)
                    put("majorCode", state.user.majorCode)
                    put("academicYear", state.user.academicYear)
                    put("email", state.user.email)
                    put("role", state.user.role.name)
                    put("intakeYear", state.user.intakeYear)
                })
                put("projects", JSONArray().apply {
                    state.projects.forEach { p ->
                        put(JSONObject().apply {
                            put("id", p.id)
                            put("name", p.name)
                            put("courseOrEvent", p.courseOrEvent)
                            put("description", p.description)
                            put("createdAt", p.createdAt)
                            put("mode", p.mode.name)
                            put("inviteCode", p.inviteCode ?: "")
                            put("members", JSONArray().apply {
                                p.members.forEach { m ->
                                    put(JSONObject().apply {
                                        put("name", m.name)
                                        put("role", m.role)
                                        put("email", m.email)
                                        put("initials", m.initials)
                                        put("studentId", m.studentId)
                                        put("majorCode", m.majorCode)
                                        put("majorName", m.majorName)
                                        put("isLeader", m.isLeader)
                                        put("intakeYear", m.intakeYear)
                                    })
                                }
                            })
                        })
                    }
                })
                put("faqs", JSONArray().apply {
                    state.faqs.forEach { f ->
                        put(JSONObject().apply {
                            put("id", f.id)
                            put("category", f.category)
                            put("question", f.question)
                            put("answer", f.answer)
                            put("source", f.source)
                            put("confidence", f.confidence)
                            put("keywords", JSONArray(f.keywords))
                            put("trustLevel", f.trustLevel.name)
                            put("authorName", f.authorName)
                            put("majorTags", JSONArray(f.majorTags))
                        })
                    }
                })
                put("unansweredQuestions", JSONArray().apply {
                    state.unansweredQuestions.forEach { u ->
                        put(JSONObject().apply {
                            put("id", u.id)
                            put("question", u.question)
                            put("submittedBy", u.submittedBy)
                            put("timestamp", u.timestamp)
                            put("status", u.status)
                            put("answeredBy", u.answeredBy ?: "")
                            put("answerText", u.answerText ?: "")
                            put("promotedFaqId", u.promotedFaqId ?: "")
                        })
                    }
                })
                put("schedules", JSONArray().apply {
                    state.schedules.forEach { s ->
                        put(JSONObject().apply {
                            put("id", s.id)
                            put("memberName", s.memberName)
                            put("day", s.day)
                            put("startHour", s.startHour)
                            put("endHour", s.endHour)
                            put("title", s.title)
                            put("isSelfStudy", s.isSelfStudy)
                        })
                    }
                })
                put("scheduleExceptions", JSONArray().apply {
                    state.scheduleExceptions.forEach { e ->
                        put(JSONObject().apply {
                            put("id", e.id)
                            put("memberName", e.memberName)
                            put("day", e.day)
                            put("startHour", e.startHour)
                            put("endHour", e.endHour)
                            put("title", e.title)
                            put("type", e.type.name)
                            put("expiresDateIso", e.expiresDateIso ?: "")
                        })
                    }
                })
                put("meetings", JSONArray().apply {
                    state.meetings.forEach { m ->
                        put(JSONObject().apply {
                            put("id", m.id)
                            put("projectId", m.projectId)
                            put("title", m.title)
                            put("dayLabel", m.dayLabel)
                            put("timeLabel", m.timeLabel)
                            put("location", m.location)
                            put("attendees", JSONArray(m.attendees))
                            put("slotKey", m.slotKey)
                            put("boundRoomId", m.boundRoomId ?: "")
                            put("boundRoomName", m.boundRoomName ?: "")
                            put("isSoloStudy", m.isSoloStudy)
                        })
                    }
                })
                put("rooms", JSONArray().apply {
                    state.rooms.forEach { r ->
                        put(JSONObject().apply {
                            put("id", r.id)
                            put("building", r.building)
                            put("name", r.name)
                            put("capacity", r.capacity)
                            put("facilities", JSONArray(r.facilities))
                            put("status", r.status.name)
                            put("availableUntil", r.availableUntil)
                            put("isFeatured", r.isFeatured)
                            put("reservedBy", r.reservedBy ?: "")
                            put("availableSlots", JSONArray(r.availableSlots))
                            put("boundSlotLabel", r.boundSlotLabel ?: "")
                            put("floor", r.floor)
                            put("capacityLabel", r.capacityLabel)
                            put("statusNote", r.statusNote ?: "")
                            put("checkedInGroup", r.checkedInGroup ?: "")
                            put("checkedInUntilLabel", r.checkedInUntilLabel ?: "")
                            put("checkedInUntilEpochMs", r.checkedInUntilEpochMs ?: -1L)
                            put("lastReportedBy", r.lastReportedBy ?: "")
                            put("lastReportedEpochMs", r.lastReportedEpochMs ?: -1L)
                            put("checkInMode", r.checkInMode)
                            put("openToShare", r.openToShare)
                            put("verifiedByAdmin", r.verifiedByAdmin)
                            put("statusSource", r.statusSource)
                            put("checkedInOwnerName", r.checkedInOwnerName ?: "")
                            put("checkedInBatchBadge", r.checkedInBatchBadge ?: "")
                            put("startTimeLabel", r.startTimeLabel ?: "")
                            put("startEpochMs", r.startEpochMs ?: -1L)
                            put("endTimeLabel", r.endTimeLabel ?: "")
                            put("reasonLabel", r.reasonLabel ?: "")
                            put("reportedEmptyBy", r.reportedEmptyBy ?: "")
                            put("reportedEmptyAtEpochMs", r.reportedEmptyAtEpochMs ?: -1L)
                            put("recentHistory", serializeRoomHistory(r.recentHistory))
                        })
                    }
                })
                put("versions", JSONArray().apply {
                    state.versions.forEach { v ->
                        put(JSONObject().apply {
                            put("id", v.id)
                            put("projectId", v.projectId)
                            put("versionNumber", v.versionNumber)
                            put("contributor", v.contributor)
                            put("timestamp", v.timestamp)
                            put("status", v.status.name)
                            put("description", v.description)
                            put("platform", v.platform)
                            put("link", v.link)
                            put("projectName", v.projectName)
                            put("originLabel", v.originLabel ?: "")
                            put("approvals", JSONArray(v.approvals))
                            put("comments", serializeComments(v.comments))
                            put("preCheckScore", v.preCheckScore ?: -1)
                        })
                    }
                })
                put("tasks", JSONArray().apply {
                    state.tasks.forEach { t ->
                        put(JSONObject().apply {
                            put("id", t.id)
                            put("projectId", t.projectId)
                            put("title", t.title)
                            put("assignee", t.assignee)
                            put("dueLabel", t.dueLabel)
                            put("completed", t.completed)
                            put("originLabel", t.originLabel ?: "")
                            put("sourceRefId", t.sourceRefId ?: "")
                            put("priority", t.priority.name)
                            put("dueDateIso", t.dueDateIso)
                            put("comments", serializeComments(t.comments))
                        })
                    }
                })
                put("announcements", JSONArray().apply {
                    state.announcements.forEach { a ->
                        put(JSONObject().apply {
                            put("id", a.id)
                            put("projectId", a.projectId)
                            put("author", a.author)
                            put("timestamp", a.timestamp)
                            put("message", a.message)
                        })
                    }
                })
                put("documents", JSONArray().apply {
                    state.documents.forEach { d ->
                        put(JSONObject().apply {
                            put("id", d.id)
                            put("projectId", d.projectId)
                            put("title", d.title)
                            put("platform", d.platform)
                            put("owner", d.owner)
                            put("updatedAt", d.updatedAt)
                            put("link", d.link)
                        })
                    }
                })
                put("notifications", JSONArray().apply {
                    state.notifications.forEach { n ->
                        put(JSONObject().apply {
                            put("id", n.id)
                            put("title", n.title)
                            put("body", n.body)
                            put("timeLabel", n.timeLabel)
                            put("unread", n.unread)
                            put("category", n.category.name)
                            put("roomId", n.roomId ?: "")
                        })
                    }
                })
                put("intakeYears", JSONArray().apply {
                    state.intakeYears.forEach { y ->
                        put(JSONObject().apply {
                            put("year", y.year)
                            put("status", y.status.name)
                            put("label", y.label)
                        })
                    }
                })
                put("registeredStudents", JSONArray().apply {
                    state.registeredStudents.forEach { s ->
                        put(JSONObject().apply {
                            put("nim", s.nim)
                            put("fullName", s.fullName)
                            put("majorCode", s.majorCode)
                            put("intakeYear", s.intakeYear)
                            put("email", s.email)
                            put("notes", s.notes)
                        })
                    }
                })
                put("assignmentBriefs", JSONArray().apply {
                    state.assignmentBriefs.forEach { b ->
                        put(JSONObject().apply {
                            put("id", b.id)
                            put("projectId", b.projectId)
                            put("fileName", b.fileName)
                            put("fileExtension", b.fileExtension)
                            put("rawText", b.rawText)
                            put("uploadedAt", b.uploadedAt)
                            put("pdfPageCount", b.pdfPageCount ?: -1)
                            put("isScannedFallback", b.isScannedFallback)
                            put("criteria", JSONObject().apply {
                                put("requiredFormats", JSONArray(b.criteria.requiredFormats))
                                put("maxPages", b.criteria.maxPages ?: -1)
                                put("minWords", b.criteria.minWords ?: -1)
                                put("maxWords", b.criteria.maxWords ?: -1)
                                put("deadline", b.criteria.deadline ?: "")
                                put("fileNamingPattern", b.criteria.fileNamingPattern ?: "")
                                put("requiredSections", JSONArray(b.criteria.requiredSections))
                                put("customRules", JSONArray(b.criteria.customRules))
                            })
                        })
                    }
                })
                put("lastIcsImportLabel", state.lastIcsImportLabel ?: "")
                put("lastIcsImportFileName", state.lastIcsImportFileName ?: "")
                put("memberScheduleConfirmedAt", JSONObject().apply {
                    state.memberScheduleConfirmedAt.forEach { (k, v) -> put(k, v) }
                })
                put("roomFlags", JSONArray().apply {
                    state.roomFlags.forEach { f ->
                        put(JSONObject().apply {
                            put("id", f.id)
                            put("roomId", f.roomId)
                            put("roomName", f.roomName)
                            put("reporterLabel", f.reporterLabel)
                            put("timestampLabel", f.timestampLabel)
                            put("timestampEpochMs", f.timestampEpochMs)
                            put("note", f.note)
                            put("isAdminLockedRoom", f.isAdminLockedRoom)
                            put("resolved", f.resolved)
                        })
                    }
                })
                put("roomReportCooldowns", JSONObject().apply {
                    state.roomReportCooldowns.forEach { (k, v) -> put(k, v) }
                })
                put("roomActivityLog", serializeRoomHistory(state.roomActivityLog.take(30)))
                put("hasCompletedOnboarding", state.hasCompletedOnboarding)
                put("completedGuideSections", JSONArray(state.completedGuideSections.toList()))
            }
            prefs?.edit()?.putString(KEY_STATE, root.toString())?.apply()
            if (broadcastEvent != null) {
                _realtimeEvents.tryEmit(broadcastEvent)
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun parseComments(arr: JSONArray?): List<ItemComment> {
        if (arr == null) return emptyList()
        return List(arr.length()) { i ->
            val c = arr.getJSONObject(i)
            ItemComment(
                id = c.getString("id"),
                author = c.getString("author"),
                timestamp = c.getString("timestamp"),
                text = c.getString("text")
            )
        }
    }

    private fun serializeComments(comments: List<ItemComment>): JSONArray {
        return JSONArray().apply {
            comments.forEach { c ->
                put(JSONObject().apply {
                    put("id", c.id)
                    put("author", c.author)
                    put("timestamp", c.timestamp)
                    put("text", c.text)
                })
            }
        }
    }

    override fun resetAll(): Boolean {
        return try {
            prefs?.edit()?.remove(KEY_STATE)?.apply()
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun parseRoomHistory(arr: JSONArray?): List<RoomHistoryItem> {
        if (arr == null) return emptyList()
        return List(arr.length()) { i ->
            val h = arr.getJSONObject(i)
            RoomHistoryItem(
                id = h.getString("id"),
                timestampLabel = h.optString("timestampLabel", ""),
                actorLabel = h.optString("actorLabel", ""),
                statusLabel = h.optString("statusLabel", ""),
                summary = h.optString("summary", ""),
                isAdminAction = h.optBoolean("isAdminAction", false)
            )
        }
    }

    private fun serializeRoomHistory(list: List<RoomHistoryItem>): JSONArray {
        return JSONArray().apply {
            list.forEach { h ->
                put(JSONObject().apply {
                    put("id", h.id)
                    put("timestampLabel", h.timestampLabel)
                    put("actorLabel", h.actorLabel)
                    put("statusLabel", h.statusLabel)
                    put("summary", h.summary)
                    put("isAdminAction", h.isAdminAction)
                })
            }
        }
    }

    private fun parseRoomFlags(arr: JSONArray?): List<RoomFlagAlert> {
        if (arr == null) return emptyList()
        return List(arr.length()) { i ->
            val f = arr.getJSONObject(i)
            RoomFlagAlert(
                id = f.getString("id"),
                roomId = f.getString("roomId"),
                roomName = f.optString("roomName", ""),
                reporterLabel = f.optString("reporterLabel", ""),
                timestampLabel = f.optString("timestampLabel", ""),
                timestampEpochMs = f.optLong("timestampEpochMs", 0L),
                note = f.optString("note", ""),
                isAdminLockedRoom = f.optBoolean("isAdminLockedRoom", false),
                resolved = f.optBoolean("resolved", false)
            )
        }
    }

    private fun parseLongMap(obj: JSONObject?): Map<String, Long> {
        if (obj == null) return emptyMap()
        return buildMap {
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                put(k, obj.optLong(k, 0L))
            }
        }
    }

    companion object {
        const val CURRENT_SCHEMA_VERSION = 7
        private const val PREFS_NAME = "campusync_local_store"
        private const val KEY_STATE = "state_v1"
    }
}
