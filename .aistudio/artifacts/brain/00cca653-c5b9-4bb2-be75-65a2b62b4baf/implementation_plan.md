# CAMPUSYNC Connected Workflow Upgrade

Upgrade the existing native Android **CAMPUSYNC** app from four standalone modules into a single **campus-aware collaborative workflow** backed by a centralized, schema-versioned local `DataService` layer. Team actions now flow end-to-end from clarifying assignment rules to syncing schedules, booking a nearby room, and logging document versions (V4+).

## User Review & Critical Decisions

> [!IMPORTANT]
> All core architectural and product choices below were confirmed during clarification and govern this upgrade.

- **Confirmed Decision — Local Versioned `DataService`**: Retain on-device JSON persistence wrapped in safe error handling, refactored into a centralized `DataService` contract with schema versioning (`schemaVersion = 2`) and automatic migration from v1 state so the storage backend can be swapped to Supabase PostgreSQL or another cloud API later without rewriting UI screens.
- **Confirmed Decision — Native Android Jetpack Compose Upgrade**: Continue enhancing the existing Kotlin/Compose app with responsive compact/expanded layouts while preserving the established `CAMPUSYNC` branding, `Inter` typography, adaptive launcher icon, and Navy/Electric Blue/Cyan visual system.
- **Confirmed Decision — Instant Demo Sync with Loading Animation**: Provide a `"Sync Google Calendar / Import KRS (Demo)"` control that displays a brief animated syncing state, imports realistic campus-aware schedule blocks for Laura, Nata, and Marvel, and surfaces the optimal **Wednesday, 14:00–16:00 WIB (100% available)** window.
- **Confirmed Decision — All Four Cross-Workflow Enhancements**:
  1. Visual origin badges on linked items (`From FAQ`, `Bound: Wed 14:00–16:00`, `From Meeting Outcome`).
  2. `"Log Meeting Outcome (V4)"` shortcut (dynamically showing `V(latest + 1)`) opening the Version Tracker modal pre-linked to the active project.
  3. Automatic Daily List mode in Timetable Matcher on compact phone widths, with manual toggle to Weekly Grid.
  4. `"Reset Demo Data"` confirmation banner directly on the Dashboard (alongside the existing Profile & Settings control).

## 1. Overview & Core Concept

- **What It Does**: Positions CAMPUSYNC as a **campus-aware collaborative layer** on top of students' existing calendars rather than a generic calendar replacement. Every core module feeds context into the next stage of a group assignment: verified course rules become checklist tasks, synced schedules pre-filter study rooms for the best free window, reserved rooms bind to the upcoming team meeting, and completed meetings launch pre-filled version logs.
- **Target Audience / Persona**: University student project teams (pre-loaded with **Laura** as Student / Team Leader, **Nata**, and **Marvel**) collaborating on *"Information System Group Assignment"*.
- **Key Value**: Eliminates copy-pasting and context switching across chats, calendars, booking forms, and document trackers by linking every decision directly to shared project state that persists cleanly across app restarts.

## 2. User Experience & Visual Design

### Connected End-to-End User Flows

1. **FAQ Hub → Workspace Tasks**: Every verified FAQ answer card (both in the Smart Q&A result card and the browsable FAQ list) gains an **`Add to Project Checklist`** action. Tapping it validates against duplicates (offering clear feedback if already added), inserts a linked task into the Project Workspace tagged with a **`From FAQ`** origin badge and source reference, increments Dashboard **Pending Tasks**, recalculates the project progress bar, and displays a toast confirmation.
2. **Timetable Matcher → Classroom Finder**: A prominent **`Sync Google Calendar / Import KRS (Demo)`** button runs a brief animated progress state (`Syncing team calendars…`), populates campus-aware class blocks, and records the last-synced timestamp. When the optimal slot (**Wednesday, 14:00–16:00 WIB — 100% available**) is identified, its banner highlights a primary **`Find Room for This Slot`** button. Tapping it navigates directly to Classroom Finder with the time filter pre-set to `Wed 14:00–16:00 WIB`, an active slot filter banner (clearable), and **Building B – Room 204** spotlighted at the top.
3. **Classroom Finder → Upcoming Meeting**: Confirming a room reservation (such as **Building B – Room 204**) marks the room **Reserved** live, attaches the bound slot (`Wed 14:00–16:00 WIB`), updates the scheduled Wednesday meeting's location and binding status, and refreshes the **Upcoming Meeting** card on the Dashboard immediately with a **`Room Bound`** badge.
4. **Meeting → Version Tracker**: Both the Dashboard **Upcoming Meeting** card and the Timetable/Workspace meeting rows provide a **`Log Meeting Outcome (V4)`** shortcut (dynamically numbered `V(latest + 1)`). Tapping it routes to Version Tracker and automatically opens the log modal pre-filled with the active project name, contributor, default `Ready for Review` status, meeting reference note, and **`From Meeting Outcome`** origin tag.

### Visual Identity & Theme

- **Aesthetic Direction**: Clean, high-contrast minimalist university SaaS (inspired by Linear and Notion) with crisp hairline card borders and restrained tonal depth.
- **Color Palette & Mood**: Preserves exact brand tokens via centralized Material 3 theming — **Navy Blue** (`#101D35`) for sidebar, headings, primary buttons, and dark hero/meeting banners; **Electric Blue** (`#2878D0`) for active states, links, and cross-module highlights; **Cyan** (`#72D6FF`) for 100% overlapping free slots, progress highlights, and sync badges; **Light Gray** (`#F5F7FA`) app background; **White** (`#FFFFFF`) cards with `#E1E6EF` subtle borders.
- **Typography & Hierarchy**: Bundled local **Inter** typeface with bold display greetings, medium semibold card headers, and legible `11–12sp` badge labels scaled in `sp`.
- **Responsive Layout & Adaptive Timetable**:
  - Wide screens (tablet/desktop width) render the persistent Navy sidebar and split-screen Auth panel; compact phones render a collapsible drawer, clean top bar, and bottom navigation bar with zero horizontal overflow.
  - Inside **Timetable Matcher**, measuring available width switches the default view automatically to a scannable **Daily List View** on compact phones while still letting users manually toggle to the horizontally scrollable **Weekly Grid**.
- **Interactive Feedback, Validation & Motion**:
  - Every form (Auth Login/Sign Up/Reset, Add Guideline, Submit Unanswered Question, Add Schedule Block, Reserve Room, Log Version, Post Announcement, Invite Member, Add Task, Edit Profile) displays inline validation error messages before submission and triggers a crisp bottom toast pill on success.
  - Brief animated syncing indicator on Google Calendar / KRS import, smooth progress bar animation on the Dashboard, and animated origin badges/filter chips that clearly trace how items connect.
  - Clear transparency badges stay prominent: *"Simulated Availability Data (Prototype)"* on Classroom Finder and *"Manual Link Submission Mode"* on Version Tracker.
  - Subtle **Dashboard Demo Reset Banner** lets evaluators restore initial demo data in one confirmed tap right from the home view (in addition to Profile & Settings).

## 3. Key Product Decisions & Trade-Offs

- **Decision 1: Schema-Versioned Local `DataService` Interface**
  - *Chosen Approach*: Introduce a repository-style `DataService` interface with a versioned local storage implementation (`schemaVersion = 2`) that safely parses, migrates, saves, and resets serialized app state inside `try/catch` guards.
  - *Why*: Mirrors the requested local-persistence reliability, prevents crashes if stored schemas evolve, and isolates UI/ViewModel layers cleanly so a future Supabase PostgreSQL adapter requires zero UI rewrites.
  - *Alternatives Considered*: Direct `SharedPreferences` calls in the ViewModel (harder to swap later); Room SQLite or Firebase Firestore (heavier setup and unnecessary for a confirmed local-first prototype).
- **Decision 2: Pre-Linked Cross-Navigation Intents in Shared State**
  - *Chosen Approach*: Store lightweight pending workflow context (target room time-slot filter and pending Version Tracker outcome pre-fill flag) in the ViewModel's reactive UI state.
  - *Why*: Allows Timetable → Classroom Finder and Meeting → Version Tracker transitions to pass exact context deterministically across screens without fragile route string parsing or lost state.
- **Decision 3: Dynamic Version Numbering & Origin Metadata on Domain Models**
  - *Chosen Approach*: Extend tasks with optional `originLabel` and `originRefId`, meetings with `boundRoomId` and `boundRoomName`, rooms with `boundSlotLabel`, and versions with optional `originLabel` and `projectName`.
  - *Why*: Makes cross-feature relationships transparent to users via crisp origin pills (`From FAQ`, `From Meeting Outcome`, `Room Bound`) while dynamically computing the next version label (`V4`, `V5`, ...).

## 4. Technical Architecture & Data Strategy

### Architecture & Component Diagram

```text
┌──────────────────────────────────────────────────────────────────┐
│                 Centralized DataService Layer                    │
│  ┌─────────────────────────┐    ┌─────────────────────────────┐  │
│  │  DataService Interface  │◄───┤  LocalDataService (v2)      │  │
│  │  load / save / reset    │    │  schemaVersion + try/catch  │  │
│  │  (Supabase-ready seam)  │    │  v1→v2 automatic migration  │  │
│  └────────────┬────────────┘    └─────────────────────────────┘  │
└───────────────┼──────────────────────────────────────────────────┘
                ▼
┌──────────────────────────────────────────────────────────────────┐
│               CampusSyncViewModel (StateFlow)                    │
│  • Single source of truth for Auth, FAQ, Schedules, Meetings,    │
│    Rooms, Versions, Tasks, Workspace, Profile, Notifications     │
│  • Cross-feature workflow intents (pendingSlotFilter,            │
│    pendingOutcomeModal) & simulated sync loading flag            │
│  • Inline form validation helpers & toast event queue            │
└───────────────┬──────────────────────────────────────────────────┘
                ▼
┌──────────────────────────────────────────────────────────────────┐
│        Adaptive Compose Shell (Sidebar / Drawer / Topbar)        │
│                                                                  │
│  ┌────────────┐   addTaskFromFaq    ┌─────────────────────────┐  │
│  │  FAQ Hub   ├────────────────────►│    Project Workspace    │  │
│  │ (Verified) │   [From FAQ] badge  │  (6 tabs + Live Tasks)  │  │
│  └────────────┘                     └────────────┬────────────┘  │
│                                                  │ progress      │
│  ┌────────────┐   findRoomForSlot   ┌────────────▼────────────┐  │
│  │ Timetable  ├────────────────────►│       Dashboard         │  │
│  │  Matcher   │   Wed 14:00–16:00   │  4 KPIs • Progress Bar  │  │
│  │ (KRS Sync) │                     │  Meeting • Chart • V#   │  │
│  └────────────┘                     │  Reset Demo Banner      │  │
│         │                           └─────▲─────────────┬─────┘  │
│         ▼                                 │             │        │
│  ┌────────────────┐  bindRoomToMeeting    │  logOutcome │        │
│  │Classroom Finder├───────────────────────┘    (V4+)    │        │
│  │ (Room B-204)   │  [Room Bound] badge                 ▼        │
│  └────────────────┘                           ┌───────────────┐  │
│                                               │Version Tracker│  │
│                                               │ (V1–V3 → V4+) │  │
│                                               └───────────────┘  │
└──────────────────────────────────────────────────────────────────┘
```

### Data Model & State Enhancements

- **Schema Wrapper (`StoredPayload`)**: Pairs `schemaVersion: Int` (bumped to `2`) with serialized user profile, FAQs, unanswered questions, schedules, sync metadata (`lastCalendarSyncLabel`), meetings, rooms, versions, tasks, team members, announcements, documents, and notifications. Missing v2 fields default safely during migration.
- **Linked Task (`ProjectTask`)**: Adds `originLabel` (e.g., `"From FAQ"`) and `sourceRefId` (e.g., FAQ ID) so duplicates can be detected and linked origin pills display in both Dashboard and Workspace.
- **Linked Meeting (`Meeting`)**: Adds `slotKey` (`"Wed 14:00–16:00 WIB"`), `boundRoomId`, and `boundRoomName` so room bookings update the meeting in place and reflect across Timetable, Workspace, and Dashboard.
- **Linked Room (`CampusRoom`)**: Adds `availableSlots` and `boundSlotLabel` so pre-filtered searches from Timetable accurately match and highlight **Building B – Room 204** for `Wed 14:00–16:00 WIB`.
- **Linked Version (`VersionEntry`)**: Adds `projectName` (`"Information System Group Assignment"`) and `originLabel` (e.g., `"From Meeting Outcome"`).
- **Workflow Navigation State**: Tracks `isSyncingCalendar: Boolean`, `lastCalendarSyncLabel: String?`, `activeRoomSlotFilter: String?`, `highlightedRoomId: String?`, and `pendingVersionOutcomeDraft: VersionOutcomeDraft?`.

### Interactive Component & State Mapping

- **Dashboard**: Computes 4 live KPIs and project completion progress dynamically from `tasks`, renders the **Reset Demo Data** confirmation banner (with safe confirmation dialog), surfaces **`Log Meeting Outcome (V{next})`** on the Upcoming Meeting card, shows **`From FAQ`** pills on linked Pending Tasks, and displays the latest version entry synced from Version Tracker.
- **FAQ Hub**: Adds **`Add to Project Checklist`** on every verified FAQ result card and FAQ list item. Prevents silent empty submissions inside Add Guideline and Ask Lecturer dialogs via inline validation messages.
- **Timetable Matcher**: Measures width via `BoxWithConstraints` to auto-select **Daily List** on compact phone screens (`< 600.dp`) and **Weekly Grid** on wider layouts while keeping a manual view toggle. Hosts **`Sync Google Calendar / Import KRS (Demo)`** with an animated syncing state, realistic schedule upsert, and **`Find Room for This Slot`** CTA inside the optimal overlap banner. Also enforces inline validation on Add Class Block.
- **Classroom Finder**: Displays an active dismissible slot filter chip when arriving from Timetable (`Filtered for: Wed 14:00–16:00 WIB`), highlights **Building B – Room 204**, enforces validation on the reservation purpose input, and updates both the room status and the bound Wednesday meeting atomically on confirm.
- **Version Tracker**: Automatically opens its Log Version dialog when launched via a meeting outcome shortcut, pre-populated with project name, next auto-incremented version number, contributor, **`From Meeting Outcome`** origin tag, and meeting summary template. Enforces inline validation on link and change summary fields.
- **Project Workspace**: Shows origin badges inside the Tasks and Version History tabs, validates Add Task / Post Announcement / Invite Member inputs inline, and exposes meeting outcome shortcuts inside the Schedule tab.

### End-to-End Verification Plan

1. Validate **all 4 cross-feature links**: FAQ → Checklist Task (+ KPI bump + `From FAQ` badge), Calendar/KRS Sync → optimal Wed 14:00–16:00 WIB → Find Room (`Building B – Room 204` highlighted), Room Reservation → live `Reserved` status + bound Dashboard Upcoming Meeting, and Meeting → `Log Meeting Outcome (V4)` pre-filled modal → new V4 top entry synced to Dashboard.
2. Verify **schema-versioned persistence**: Relaunching restores created tasks, room bindings, sync timestamp, and V4 logs; **Reset Demo Data** (from Dashboard banner or Settings) cleanly resets back to initial demo defaults.
3. Verify **layout integrity & compilation**: Compact phone widths automatically show Daily List in Timetable with no clipped controls or horizontal overflow; compile the full Android project cleanly via `compile_applet`.
