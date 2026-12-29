package com.example.data

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object SeedData {
    const val PERSONAL_WORKSPACE_ID = "proj-personal"
    const val TEAM_PROJECT_ID = "proj-is"
    const val PERSONAL_WORKSPACE_NAME = "My Study Space"
    const val ACTIVE_TEAM_PROJECT_NAME = "IS Group Assignment"
    const val UNIVERSITY_NAME = "Jakarta International University (JIU)"
    const val OPTIMAL_SLOT_KEY = "Wed 13:00–14:40 WIB"

    val DEFAULT_TODAY_ISO: String
        get() = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    // Realistic JIU campus session blocks including Soft Blocks (Lunch/Prayer & Evening)
    val campusTimeBlocks = listOf(
        CampusTimeBlock("blk-1", "08:00–09:40", 8 * 60, 9 * 60 + 40),
        CampusTimeBlock("blk-2", "10:00–11:40", 10 * 60, 11 * 60 + 40),
        CampusTimeBlock(
            id = "blk-lunch",
            label = "12:00–13:00",
            startMinutes = 12 * 60,
            endMinutes = 13 * 60,
            isLunchBreak = true,
            isSoftBlock = true,
            softBlockReason = "Lunch / Prayer Break"
        ),
        CampusTimeBlock("blk-3", "13:00–14:40", 13 * 60, 14 * 60 + 40),
        CampusTimeBlock("blk-4", "15:00–16:40", 15 * 60, 16 * 60 + 40),
        CampusTimeBlock("blk-5", "17:00–18:00", 17 * 60, 18 * 60),
        CampusTimeBlock(
            id = "blk-evening",
            label = "18:00–20:00",
            startMinutes = 18 * 60,
            endMinutes = 20 * 60,
            isSoftBlock = true,
            softBlockReason = "After 18:00 WIB (Not Recommended)"
        )
    )

    val faqCategories = listOf(
        "All",
        "Report Format",
        "Slides & Demo",
        "GitHub & Files",
        "Originality Rules",
        "Deadline & Grading"
    )

    val allFacilities = listOf(
        "Projector",
        "Air Conditioning",
        "Whiteboard",
        "Wi-Fi",
        "Electrical Outlets"
    )

    val daysOfWeek = listOf("Mon", "Tue", "Wed", "Thu", "Fri")

    // Centralized JIU Intake Year (Angkatan) Registry
    val defaultIntakeYears = listOf(
        IntakeYearRecord(2024, IntakeStatus.ACTIVE, "Senior-Track Batch"),
        IntakeYearRecord(2025, IntakeStatus.ACTIVE, "Sophomore Batch"),
        IntakeYearRecord(2026, IntakeStatus.ACTIVE, "Freshman 2026")
    )

    // Pre-seeded Student Directory for Instant Batch Verifier & Admin Intake Tool
    val defaultRegisteredStudents = listOf(
        RegisteredStudent(
            nim = "052025001",
            fullName = "Laura",
            majorCode = "05",
            intakeYear = 2025,
            email = "laura.is@jiu.ac.id",
            notes = "IS Group Assignment Leader"
        ),
        RegisteredStudent(
            nim = "052025002",
            fullName = "Nata",
            majorCode = "05",
            intakeYear = 2025,
            email = "nata.is@jiu.ac.id",
            notes = "Data & Visuals"
        ),
        RegisteredStudent(
            nim = "052024003",
            fullName = "Marvel",
            majorCode = "05",
            intakeYear = 2024,
            email = "marvel.is@jiu.ac.id",
            notes = "Senior Peer Mentor · QA & Finalization"
        ),
        RegisteredStudent(
            nim = "052026012",
            fullName = "Keira",
            majorCode = "05",
            intakeYear = 2026,
            email = "keira.is@jiu.ac.id",
            notes = "Freshman Orientation Cohort"
        ),
        RegisteredStudent(
            nim = "062025014",
            fullName = "Rafael",
            majorCode = "06",
            intakeYear = 2025,
            email = "rafael.vcd@jiu.ac.id",
            notes = "Cross-major VCD collaborator"
        )
    )

    // Fixed Demo Accounts: Laura, Nata, and Marvel are ALL Information Systems (Prefix 05) across 2024 & 2025 batches
    val defaultUser = UserProfile(
        fullName = "Laura",
        studentId = "052025001",
        university = UNIVERSITY_NAME,
        major = "Information Systems",
        majorCode = "05",
        academicYear = "2025/2026",
        email = "laura.is@jiu.ac.id",
        role = UserRole.TEAM_LEADER,
        intakeYear = 2025
    )

    val defaultTeamMembers = listOf(
        TeamMember(
            name = "Laura",
            role = "Team Leader · Research",
            email = "laura.is@jiu.ac.id",
            initials = "L",
            studentId = "052025001",
            majorCode = "05",
            majorName = "Information Systems",
            isLeader = true,
            intakeYear = 2025
        ),
        TeamMember(
            name = "Nata",
            role = "Member · Data & Visuals",
            email = "nata.is@jiu.ac.id",
            initials = "N",
            studentId = "052025002",
            majorCode = "05",
            majorName = "Information Systems",
            isLeader = false,
            intakeYear = 2025
        ),
        TeamMember(
            name = "Marvel",
            role = "Member · QA & Finalization",
            email = "marvel.is@jiu.ac.id",
            initials = "M",
            studentId = "052024003",
            majorCode = "05",
            majorName = "Information Systems",
            isLeader = false,
            intakeYear = 2024
        )
    )

    // Pre-loaded Dual Workspaces: 1 Personal Study Space (default) + 1 Team Workspace (IS Group Assignment)
    val defaultProjects = listOf(
        CampusProject(
            id = PERSONAL_WORKSPACE_ID,
            name = PERSONAL_WORKSPACE_NAME,
            courseOrEvent = "Personal · Information Systems (05)",
            description = "Private solo study dashboard, schedule, drafts, and major-filtered JIU guidelines.",
            members = listOf(defaultTeamMembers.first()),
            createdAt = "Today",
            mode = WorkspaceMode.PERSONAL,
            inviteCode = null
        ),
        CampusProject(
            id = TEAM_PROJECT_ID,
            name = ACTIVE_TEAM_PROJECT_NAME,
            courseOrEvent = "Information Systems (05) · Team Project",
            description = "Collaborative group report, room sync, shared tasks, and peer-approved milestone snapshots.",
            members = defaultTeamMembers,
            createdAt = "02 Jan 2027",
            mode = WorkspaceMode.TEAM,
            inviteCode = "JIU-IS-8492"
        )
    )

    // JIU FAQs tagged by major code (empty = General JIU guideline shown to all majors)
    val defaultFaqs = listOf(
        FaqItem(
            id = "faq-1",
            category = "Report Format",
            question = "What is the maximum page limit and required submission format?",
            answer = "Maximum 15 pages. Submit PDF + GitHub link via the JIU LMS portal. Use 11 pt Inter/Arial, 1.15 spacing, A4 margins, and APA 7th edition citations.",
            source = "JIU IS (05) Course Project Guidelines",
            confidence = "Official Course Doc (Verified)",
            keywords = listOf("page", "pages", "limit", "maximum", "format", "pdf", "github", "submission", "15", "report", "apa", "font", "batas", "lembar", "halaman"),
            trustLevel = FaqTrustLevel.OFFICIAL_VERIFIED,
            authorName = "JIU IS Lecturer",
            majorTags = listOf("05")
        ),
        FaqItem(
            id = "faq-2",
            category = "Slides & Demo",
            question = "What are the slide requirements for the Student Vacation Challenge pitch?",
            answer = "Prepare 12–15 clean slides (PDF/PPTX) covering Problem, Campus Insights, Live Prototype Demo, Architecture, and Impact. Presentations run 10 minutes + 5 minutes Q&A.",
            source = "Student Vacation Challenge Handbook",
            confidence = "Official Course Doc (Verified)",
            keywords = listOf("slide", "slides", "pitch", "deck", "presentation", "demo", "vacation", "challenge", "minutes", "qa", "pptx", "presentasi"),
            trustLevel = FaqTrustLevel.OFFICIAL_VERIFIED,
            authorName = "SVC Committee",
            majorTags = emptyList() // General JIU
        ),
        FaqItem(
            id = "faq-3",
            category = "GitHub & Files",
            question = "What must be included in our GitHub repository and PDF filename?",
            answer = "Name the report IS_Group04_JIU_CampusSync_Final.pdf (max 25 MB). Your public GitHub link must contain source code, README.md setup steps, and key screenshots.",
            source = "JIU IS (05) LMS Technical Checklist",
            confidence = "Official Course Doc (Verified)",
            keywords = listOf("github", "repo", "repository", "readme", "filename", "name", "pdf", "mb", "screenshots", "link", "file", "kumpul", "berkas"),
            trustLevel = FaqTrustLevel.OFFICIAL_VERIFIED,
            authorName = "JIU Lab Admin",
            majorTags = listOf("04", "05")
        ),
        FaqItem(
            id = "faq-4",
            category = "Originality Rules",
            question = "What are the anti-plagiarism and originality rules for JIU reports?",
            answer = "Turnitin similarity must stay strictly below 20% (excluding bibliography). Cite all external datasets, UI inspirations, and academic sources transparently.",
            source = "JIU Academic Integrity Policy",
            confidence = "Official Course Doc (Verified)",
            keywords = listOf("plagiarism", "originality", "turnitin", "similarity", "20", "cite", "citation", "integrity", "copy", "rules", "plagiat", "kemiripan"),
            trustLevel = FaqTrustLevel.OFFICIAL_VERIFIED,
            authorName = "JIU Academic Office",
            majorTags = emptyList() // General JIU
        ),
        FaqItem(
            id = "faq-5",
            category = "Deadline & Grading",
            question = "When is the final Information System Group Assignment deadline?",
            answer = "Upload the final PDF, slide deck, and GitHub URL by Friday, 22 January at 23:59 WIB. Late submissions incur a 10% deduction per 24 hours.",
            source = "JIU IS Course Syllabus v2.6",
            confidence = "Official Course Doc (Verified)",
            keywords = listOf("deadline", "due", "date", "when", "late", "submit", "friday", "23:59", "wib", "lms", "tenggat", "kumpul", "telat"),
            trustLevel = FaqTrustLevel.OFFICIAL_VERIFIED,
            authorName = "JIU IS Lecturer",
            majorTags = listOf("05")
        ),
        FaqItem(
            id = "faq-6",
            category = "Deadline & Grading",
            question = "How are Accounting (01) financial ledger exports formatted for JIU LMS?",
            answer = "Export balance sheets in PDF plus Excel workbook (.xlsx) with active formulas preserved.",
            source = "JIU Accounting Department Guide",
            confidence = "Official Course Doc (Verified)",
            keywords = listOf("accounting", "ledger", "excel", "xlsx", "balance", "akuntansi", "laporan"),
            trustLevel = FaqTrustLevel.OFFICIAL_VERIFIED,
            authorName = "JIU Accounting Dept",
            majorTags = listOf("01")
        ),
        FaqItem(
            id = "faq-7",
            category = "Slides & Demo",
            question = "Any quick tip for pitching smoothly in Union Building rooms?",
            answer = "Bring a USB-C HDMI adapter and test the Union Floor 2 projector 10 minutes before your slot; Room 202 and 203 connect fastest.",
            source = "Peer Team Study Notes",
            confidence = "Student Note (Community)",
            keywords = listOf("projector", "hdmi", "adapter", "union", "room", "pitch", "tip", "presentasi"),
            trustLevel = FaqTrustLevel.STUDENT_NOTE,
            authorName = "Nata",
            majorTags = emptyList() // General JIU
        ),
        FaqItem(
            id = "faq-8",
            category = "Report Format",
            question = "What font & resolution guidelines apply to VCD (06) portfolio submissions?",
            answer = "Export print proofs at 300 DPI CMYK PDF and web previews at 150 DPI sRGB.",
            source = "JIU VCD Studio Handbook",
            confidence = "Official Course Doc (Verified)",
            keywords = listOf("vcd", "portfolio", "dpi", "pdf", "design", "visual", "desain"),
            trustLevel = FaqTrustLevel.OFFICIAL_VERIFIED,
            authorName = "JIU VCD Faculty",
            majorTags = listOf("06")
        )
    )

    val defaultUnansweredQuestions = listOf(
        UnansweredQuestion(
            id = "uq-1",
            question = "Can we embed a 90-second backup demo video inside our Student Vacation Challenge slides?",
            submittedBy = "Nata",
            timestamp = "15 January, 14:20 WIB",
            status = "Pending"
        ),
        UnansweredQuestion(
            id = "uq-2",
            question = "Are Indonesian-language survey quotes allowed in the appendix if summarized in English?",
            submittedBy = "Marvel",
            timestamp = "16 January, 08:45 WIB",
            status = "Pending"
        )
    )

    val defaultSchedules = listOf(
        // Laura (052025001 - IS) classes + 1 personal self-study block
        ScheduleBlock("s-1", "Laura", "Mon", 8, 10, "Enterprise Architecture"),
        ScheduleBlock("s-2", "Laura", "Mon", 13, 15, "Database Lab"),
        ScheduleBlock("s-3", "Laura", "Tue", 10, 12, "UX Research Methods"),
        ScheduleBlock("s-4", "Laura", "Wed", 8, 12, "System Analysis & Design"),
        ScheduleBlock("s-5", "Laura", "Thu", 8, 10, "Data Analytics"),
        ScheduleBlock("s-6", "Laura", "Fri", 10, 12, "Project Management"),
        ScheduleBlock("s-solo-1", "Laura", "Tue", 15, 17, "Solo Study: Midterm Exam Prep", isSelfStudy = true),
        // Nata (052025002 - IS)
        ScheduleBlock("s-7", "Nata", "Mon", 8, 10, "Statistics for IS"),
        ScheduleBlock("s-8", "Nata", "Tue", 8, 10, "Software Engineering"),
        ScheduleBlock("s-9", "Nata", "Tue", 13, 15, "Visualization Studio"),
        ScheduleBlock("s-10", "Nata", "Wed", 10, 12, "System Analysis & Design"),
        ScheduleBlock("s-11", "Nata", "Thu", 13, 15, "Cloud Computing"),
        ScheduleBlock("s-12", "Nata", "Fri", 8, 10, "Information Ethics"),
        // Marvel (052024003 - IS · Angkatan 2024)
        ScheduleBlock("s-13", "Marvel", "Mon", 10, 12, "Network Security"),
        ScheduleBlock("s-14", "Marvel", "Tue", 13, 15, "IT Governance"),
        ScheduleBlock("s-15", "Marvel", "Wed", 8, 12, "System Analysis & Design"),
        ScheduleBlock("s-16", "Marvel", "Thu", 8, 10, "Business Intelligence"),
        ScheduleBlock("s-17", "Marvel", "Thu", 15, 17, "Agile Workshop"),
        ScheduleBlock("s-18", "Marvel", "Fri", 13, 15, "Capstone Seminar")
    )

    val defaultScheduleExceptions = listOf(
        ScheduleException(
            id = "ex-demo-1",
            memberName = "Laura",
            day = "Thu",
            startHour = 8,
            endHour = 10,
            title = "Data Analytics cancelled (this week)",
            type = ExceptionType.CANCELLED
        )
    )

    val syncedKrsExtraBlocks = listOf(
        ScheduleBlock("krs-1", "Laura", "Thu", 13, 15, "KRS: Human-Computer Interaction"),
        ScheduleBlock("krs-2", "Nata", "Fri", 13, 15, "GCal: Lab Assistant Office Hours"),
        ScheduleBlock("krs-3", "Marvel", "Mon", 15, 17, "KRS: Digital Transformation Seminar"),
        ScheduleBlock("krs-4", "Laura", "Tue", 15, 17, "GCal: Student Council Sync")
    )

    val defaultMeetings = listOf(
        // Personal Solo Study Session
        Meeting(
            id = "m-solo-1",
            projectId = PERSONAL_WORKSPACE_ID,
            title = "Solo Study: Database Normalization Review",
            dayLabel = "Tuesday",
            timeLabel = "15:00–16:40 WIB",
            location = "Main Building – Room 211 (Open to Share)",
            attendees = listOf("Laura"),
            slotKey = "Tue 15:00–16:40 WIB",
            boundRoomId = "r-m211",
            boundRoomName = "Main Building – Room 211",
            isSoloStudy = true
        ),
        // Team Project Meetings
        Meeting(
            id = "m-1",
            projectId = TEAM_PROJECT_ID,
            title = "Final Report Review & Sync",
            dayLabel = "Wednesday",
            timeLabel = "13:00–14:40 WIB",
            location = "Union Building – Room 204",
            attendees = listOf("Laura", "Nata", "Marvel"),
            slotKey = OPTIMAL_SLOT_KEY,
            boundRoomId = "r-u204",
            boundRoomName = "Union Building – Room 204",
            isSoloStudy = false
        ),
        Meeting(
            id = "m-2",
            projectId = TEAM_PROJECT_ID,
            title = "Slide Deck Dry Run",
            dayLabel = "Friday",
            timeLabel = "15:00–16:40 WIB",
            location = "Main Building – Room 211",
            attendees = listOf("Laura", "Nata", "Marvel"),
            slotKey = "Fri 15:00–16:40 WIB",
            boundRoomId = "r-m211",
            boundRoomName = "Main Building – Room 211",
            isSoloStudy = false
        )
    )

    private val seedNowMs: Long = System.currentTimeMillis()

    private fun seedWibLabel(offsetMinutes: Int): String {
        val cal = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("Asia/Jakarta"))
        cal.timeInMillis = seedNowMs + offsetMinutes.toLong() * 60L * 1000L
        return String.format(java.util.Locale.US, "%02d:%02d", cal.get(java.util.Calendar.HOUR_OF_DAY), cal.get(java.util.Calendar.MINUTE))
    }

    val defaultRoomActivityLog: List<RoomHistoryItem> = listOf(
        RoomHistoryItem(
            id = "rh-seed-1",
            timestampLabel = "${seedWibLabel(-12)} WIB",
            actorLabel = "Campus Admin",
            statusLabel = "Reserved · Official",
            summary = "Main 211 locked for IS Lecture – Database Systems (${seedWibLabel(-12)}–${seedWibLabel(78)} WIB)",
            isAdminAction = true
        ),
        RoomHistoryItem(
            id = "rh-seed-2",
            timestampLabel = "${seedWibLabel(-8)} WIB",
            actorLabel = "Nata · '25",
            statusLabel = "Occupied · Student Check-In",
            summary = "Union 204 checked in by IS Group Assignment (${seedWibLabel(-8)}–${seedWibLabel(42)} WIB)",
            isAdminAction = false
        ),
        RoomHistoryItem(
            id = "rh-seed-3",
            timestampLabel = "${seedWibLabel(-20)} WIB",
            actorLabel = "Campus Admin",
            statusLabel = "Available (Verified)",
            summary = "Union 201 and Union 205 inspected and verified open",
            isAdminAction = true
        )
    )

    val defaultRooms = listOf(
        CampusRoom(
            id = "r-u204",
            building = "Union Building",
            name = "Union Building – Room 204",
            capacity = 8,
            facilities = listOf("Projector", "Air Conditioning", "Whiteboard", "Wi-Fi"),
            status = RoomStatus.OCCUPIED,
            availableUntil = "${seedWibLabel(42)} WIB",
            isFeatured = true,
            reservedBy = "IS Group Assignment · Nata · '25",
            checkedInGroup = "IS Group Assignment",
            checkedInOwnerName = "Nata",
            checkedInBatchBadge = "Nata · '25",
            startTimeLabel = "${seedWibLabel(-8)} WIB",
            startEpochMs = seedNowMs - 8L * 60L * 1000L,
            endTimeLabel = "${seedWibLabel(42)} WIB",
            checkedInUntilLabel = "${seedWibLabel(42)} WIB",
            checkedInUntilEpochMs = seedNowMs + 42L * 60L * 1000L,
            lastReportedBy = "Nata · '25",
            lastReportedEpochMs = seedNowMs - 8L * 60L * 1000L,
            availableSlots = listOf(OPTIMAL_SLOT_KEY, "Wed 15:00–16:40 WIB", "Thu 10:00–11:40 WIB"),
            floor = "Floor 2",
            capacityLabel = "8 Students",
            checkInMode = "TEAM",
            openToShare = false,
            verifiedByAdmin = false,
            statusSource = "STUDENT",
            reasonLabel = "Group study · IS Capstone draft review",
            recentHistory = listOf(
                RoomHistoryItem("h-u204-1", "${seedWibLabel(-8)} WIB", "Nata · '25", "Occupied", "Checked in ${seedWibLabel(-8)}–${seedWibLabel(42)} WIB (IS Group Assignment)"),
                RoomHistoryItem("h-u204-2", "${seedWibLabel(-65)} WIB", "Campus Admin", "Available", "Verified open after morning session", isAdminAction = true)
            )
        ),
        CampusRoom(
            id = "r-u201",
            building = "Union Building",
            name = "Union Building – Room 201",
            capacity = 12,
            facilities = listOf("Projector", "Air Conditioning", "Whiteboard", "Wi-Fi", "Electrical Outlets"),
            status = RoomStatus.AVAILABLE,
            availableUntil = "16:30 WIB",
            availableSlots = listOf(OPTIMAL_SLOT_KEY, "Wed 15:00–16:40 WIB", "Thu 10:00–11:40 WIB"),
            floor = "Floor 2",
            capacityLabel = "8–12 Students",
            verifiedByAdmin = true,
            statusSource = "ADMIN",
            lastReportedBy = "Campus Admin",
            lastReportedEpochMs = seedNowMs - 20L * 60L * 1000L,
            recentHistory = listOf(
                RoomHistoryItem("h-u201-1", "${seedWibLabel(-20)} WIB", "Campus Admin", "Available (Verified)", "Inspected open & AC ready", isAdminAction = true)
            )
        ),
        CampusRoom(
            id = "r-u202",
            building = "Union Building",
            name = "Union Building – Room 202",
            capacity = 12,
            facilities = listOf("Projector", "Air Conditioning", "Whiteboard", "Wi-Fi"),
            status = RoomStatus.AVAILABLE,
            availableUntil = "16:00 WIB",
            availableSlots = listOf(OPTIMAL_SLOT_KEY, "Wed 15:00–16:40 WIB", "Fri 10:00–11:40 WIB"),
            floor = "Floor 2",
            capacityLabel = "8–12 Students",
            verifiedByAdmin = false,
            statusSource = "UNVERIFIED",
            recentHistory = listOf(
                RoomHistoryItem("h-u202-1", "${seedWibLabel(-120)} WIB", "System", "Available", "No active report — verify on arrival")
            )
        ),
        CampusRoom(
            id = "r-u203",
            building = "Union Building",
            name = "Union Building – Room 203",
            capacity = 15,
            facilities = listOf("Projector", "Air Conditioning", "Whiteboard", "Wi-Fi", "Electrical Outlets"),
            status = RoomStatus.AVAILABLE,
            availableUntil = "17:00 WIB",
            availableSlots = listOf(OPTIMAL_SLOT_KEY, "Wed 15:00–16:40 WIB", "Mon 15:00–16:40 WIB"),
            floor = "Floor 2",
            capacityLabel = "10–15 Students",
            verifiedByAdmin = false,
            statusSource = "UNVERIFIED",
            recentHistory = listOf(
                RoomHistoryItem("h-u203-1", "${seedWibLabel(-140)} WIB", "System", "Available", "No active report — verify on arrival")
            )
        ),
        CampusRoom(
            id = "r-u205",
            building = "Union Building",
            name = "Union Building – Room 205",
            capacity = 15,
            facilities = listOf("Air Conditioning", "Whiteboard", "Wi-Fi", "Electrical Outlets"),
            status = RoomStatus.AVAILABLE,
            availableUntil = "16:30 WIB",
            availableSlots = listOf(OPTIMAL_SLOT_KEY, "Wed 15:00–16:40 WIB", "Tue 15:00–16:40 WIB"),
            floor = "Floor 2",
            capacityLabel = "10–15 Students",
            verifiedByAdmin = true,
            statusSource = "ADMIN",
            lastReportedBy = "Campus Admin",
            lastReportedEpochMs = seedNowMs - 20L * 60L * 1000L,
            recentHistory = listOf(
                RoomHistoryItem("h-u205-1", "${seedWibLabel(-20)} WIB", "Campus Admin", "Available (Verified)", "Open for group & solo study", isAdminAction = true)
            )
        ),
        CampusRoom(
            id = "r-m211",
            building = "Main Building",
            name = "Main Building – Room 211",
            capacity = 20,
            facilities = listOf("Projector", "Air Conditioning", "Whiteboard", "Wi-Fi", "Electrical Outlets"),
            status = RoomStatus.RESERVED,
            availableUntil = "${seedWibLabel(78)} WIB",
            reservedBy = "Campus Admin · IS Lecture",
            reasonLabel = "IS Lecture – Database Systems",
            startTimeLabel = "${seedWibLabel(-12)} WIB",
            startEpochMs = seedNowMs - 12L * 60L * 1000L,
            endTimeLabel = "${seedWibLabel(78)} WIB",
            checkedInUntilLabel = "${seedWibLabel(78)} WIB",
            checkedInUntilEpochMs = seedNowMs + 78L * 60L * 1000L,
            lastReportedBy = "Campus Admin",
            lastReportedEpochMs = seedNowMs - 12L * 60L * 1000L,
            availableSlots = listOf("Wed 15:00–16:40 WIB", "Fri 15:00–16:40 WIB"),
            floor = "Floor 2",
            capacityLabel = "15–20 Students",
            statusNote = "Official Class Lock",
            verifiedByAdmin = true,
            statusSource = "ADMIN",
            recentHistory = listOf(
                RoomHistoryItem("h-m211-1", "${seedWibLabel(-12)} WIB", "Campus Admin", "Reserved · Official", "IS Lecture – Database Systems (${seedWibLabel(-12)}–${seedWibLabel(78)} WIB)", isAdminAction = true)
            )
        )
    )

    val defaultVersions = listOf(
        // Personal Drafts (Solo Essay — direct Final allowed!)
        VersionEntry(
            id = "solo-v-2",
            projectId = PERSONAL_WORKSPACE_ID,
            versionNumber = 2,
            contributor = "Laura",
            timestamp = "16 January, 10:15",
            status = VersionStatus.DRAFT,
            description = "Solo Essay: added JIU library survey citations and tightened conclusion paragraph.",
            platform = "Google Docs",
            link = "https://docs.google.com/document/d/laura-solo-essay-v2",
            projectName = PERSONAL_WORKSPACE_NAME
        ),
        VersionEntry(
            id = "solo-v-1",
            projectId = PERSONAL_WORKSPACE_ID,
            versionNumber = 1,
            contributor = "Laura",
            timestamp = "14 January, 20:05",
            status = VersionStatus.FINAL,
            description = "Initial outline and thesis statement for Enterprise Architecture reflection.",
            platform = "PDF Export",
            link = "https://docs.google.com/document/d/laura-solo-essay-v1",
            projectName = PERSONAL_WORKSPACE_NAME
        ),
        // Team Workspace: IS Group Assignment (2+ Peer Approvals required!)
        VersionEntry(
            id = "v-3",
            projectId = TEAM_PROJECT_ID,
            versionNumber = 3,
            contributor = "Marvel",
            timestamp = "16 January, 09:00",
            status = VersionStatus.READY_FOR_REVIEW,
            description = "Added Turnitin check (< 14%), fixed APA 7th bibliography, and verified 14-page PDF export.",
            platform = "PDF Export",
            link = "https://docs.google.com/document/d/campusync-final-v3",
            projectName = ACTIVE_TEAM_PROJECT_NAME,
            approvals = listOf("Laura"),
            comments = listOf(
                ItemComment("vc-1", "Laura", "16 Jan, 09:20", "Page count looks great. Waiting for Nata's approval before marking Final.")
            )
        ),
        VersionEntry(
            id = "v-2",
            projectId = TEAM_PROJECT_ID,
            versionNumber = 2,
            contributor = "Nata",
            timestamp = "15 January, 21:30",
            status = VersionStatus.FINAL,
            description = "Organized survey tables and embedded JIU campus room occupancy charts.",
            platform = "Google Docs",
            link = "https://docs.google.com/document/d/campusync-draft-v2",
            projectName = ACTIVE_TEAM_PROJECT_NAME,
            approvals = listOf("Laura", "Marvel"),
            comments = listOf(
                ItemComment("vc-2", "Marvel", "15 Jan, 22:05", "Charts are crisp and match our survey counts.")
            )
        ),
        VersionEntry(
            id = "v-1",
            projectId = TEAM_PROJECT_ID,
            versionNumber = 1,
            contributor = "Laura",
            timestamp = "14 January, 19:10",
            status = VersionStatus.DRAFT,
            description = "Initial Chapter 1 outline, research scope, and stakeholder map.",
            platform = "GitHub Commit",
            link = "https://github.com/campusync-team/is-project-v1",
            projectName = ACTIVE_TEAM_PROJECT_NAME
        )
    )

    val defaultTasks = listOf(
        // Personal Solo Study Tasks
        ProjectTask(
            id = "solo-t-1",
            projectId = PERSONAL_WORKSPACE_ID,
            title = "Review Chapter 4 ERD diagrams for exam",
            assignee = "Laura",
            dueLabel = "21 Dec",
            completed = false,
            priority = TaskPriority.HIGH,
            dueDateIso = "2026-12-21"
        ),
        ProjectTask(
            id = "solo-t-2",
            projectId = PERSONAL_WORKSPACE_ID,
            title = "Finish individual Enterprise Architecture essay draft",
            assignee = "Laura",
            dueLabel = "28 Dec",
            completed = false,
            priority = TaskPriority.MEDIUM,
            dueDateIso = "2026-12-28"
        ),
        ProjectTask(
            id = "solo-t-3",
            projectId = PERSONAL_WORKSPACE_ID,
            title = "Upload weekly IS reflection notes",
            assignee = "Laura",
            dueLabel = "15 Dec",
            completed = true,
            priority = TaskPriority.LOW,
            dueDateIso = "2026-12-15"
        ),
        // Team Workspace: IS Group Assignment
        ProjectTask(
            id = "t-1",
            projectId = TEAM_PROJECT_ID,
            title = "Finalize Chapter 1 problem statement",
            assignee = "Laura",
            dueLabel = "14 Dec",
            completed = true,
            priority = TaskPriority.HIGH,
            dueDateIso = "2026-12-14",
            comments = listOf(
                ItemComment("tc-1", "Nata", "14 Dec, 10:00", "Looks sharp! Aligned with JIU IS problem framing.")
            )
        ),
        ProjectTask(
            id = "t-2",
            projectId = TEAM_PROJECT_ID,
            title = "Build statistical charts for survey",
            assignee = "Nata",
            dueLabel = "15 Dec",
            completed = true,
            priority = TaskPriority.MEDIUM,
            dueDateIso = "2026-12-15"
        ),
        ProjectTask(
            id = "t-3",
            projectId = TEAM_PROJECT_ID,
            title = "Submit Turnitin pre-check PDF export",
            assignee = "Marvel",
            dueLabel = "20 Dec",
            completed = false,
            priority = TaskPriority.HIGH,
            dueDateIso = "2026-12-20",
            comments = listOf(
                ItemComment("tc-2", "Laura", "21 Dec, 08:30", "Marvel, can we run Turnitin before Wednesday's meeting?")
            )
        ),
        ProjectTask(
            id = "t-4",
            projectId = TEAM_PROJECT_ID,
            title = "Check in to Union Floor 2 room for Wed sync",
            assignee = "Laura",
            dueLabel = "28 Dec",
            completed = false,
            priority = TaskPriority.MEDIUM,
            dueDateIso = "2026-12-28"
        ),
        ProjectTask(
            id = "t-5",
            projectId = TEAM_PROJECT_ID,
            title = "Add README setup guide to GitHub repo",
            assignee = "Nata",
            dueLabel = "30 Dec",
            completed = false,
            priority = TaskPriority.LOW,
            dueDateIso = "2026-12-30"
        )
    )

    val defaultAnnouncements = listOf(
        ProjectAnnouncement(
            id = "an-solo-1",
            projectId = PERSONAL_WORKSPACE_ID,
            author = "Laura",
            timestamp = "16 Jan · 08:30",
            message = "Focus this week: finish ERD exam prep and mark Solo Essay V2 as Final before Friday."
        ),
        ProjectAnnouncement(
            id = "an-1",
            projectId = TEAM_PROJECT_ID,
            author = "Marvel",
            timestamp = "16 Jan · 09:15",
            message = "V3 is ready for peer approval (1/2). Please review before we finalize for LMS upload!"
        ),
        ProjectAnnouncement(
            id = "an-2",
            projectId = TEAM_PROJECT_ID,
            author = "Laura",
            timestamp = "15 Jan · 18:40",
            message = "All 3 team members verified as Information Systems (05): Laura '25 (052025001), Nata '25 (052025002), Marvel '24 (052024003)."
        )
    )

    val defaultDocuments = listOf(
        ProjectDocument(
            id = "solo-doc-1",
            projectId = PERSONAL_WORKSPACE_ID,
            title = "Solo Essay Draft (V2)",
            platform = "Google Docs",
            owner = "Laura",
            updatedAt = "16 Jan, 10:15",
            link = "https://docs.google.com/document/d/laura-solo-essay-v2"
        ),
        ProjectDocument(
            id = "doc-1",
            projectId = TEAM_PROJECT_ID,
            title = "IS Group Report (V3 Ready for Review)",
            platform = "PDF Export",
            owner = "Marvel",
            updatedAt = "16 Jan, 09:00",
            link = "https://docs.google.com/document/d/campusync-final-v3"
        ),
        ProjectDocument(
            id = "doc-2",
            projectId = TEAM_PROJECT_ID,
            title = "Survey Dataset & Graphs",
            platform = "Google Docs",
            owner = "Nata",
            updatedAt = "15 Jan, 21:30",
            link = "https://docs.google.com/document/d/campusync-draft-v2"
        ),
        ProjectDocument(
            id = "doc-3",
            projectId = TEAM_PROJECT_ID,
            title = "IS Group Code & README",
            platform = "GitHub Commit",
            owner = "Laura",
            updatedAt = "14 Jan, 19:10",
            link = "https://github.com/campusync-team/is-project-v1"
        )
    )

    val defaultNotifications = listOf(
        AppNotification(
            id = "n-1",
            title = "Main 211 Reserved (Official Class)",
            body = "IS Lecture – Database Systems until ${seedWibLabel(78)} WIB. Check Union 201 or 205 for open study rooms.",
            timeLabel = "12m ago",
            unread = true,
            category = NotificationCategory.ROOM_LOCK,
            roomId = "r-m211"
        ),
        AppNotification(
            id = "n-2",
            title = "Nata · '25 checked into Union 204",
            body = "Occupied until ${seedWibLabel(42)} WIB (IS Group Assignment).",
            timeLabel = "8m ago",
            unread = true,
            category = NotificationCategory.ROOM_LOCK,
            roomId = "r-u204"
        ),
        AppNotification(
            id = "n-3",
            title = "IS Group Assignment V3 awaits approval",
            body = "1/2 peer approvals (Laura). Switch to Team Workspace to review.",
            timeLabel = "25m ago",
            unread = false,
            category = NotificationCategory.TEAM_VERSION
        )
    )

    val defaultWeeklyActivity = listOf(
        DailyActivity("Mon", 58),
        DailyActivity("Tue", 74),
        DailyActivity("Wed", 96),
        DailyActivity("Thu", 64),
        DailyActivity("Fri", 82),
        DailyActivity("Sat", 38),
        DailyActivity("Sun", 48)
    )
}
