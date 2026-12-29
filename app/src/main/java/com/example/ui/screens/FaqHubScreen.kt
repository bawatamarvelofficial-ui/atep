package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.*
import com.example.ui.components.AssignmentAnalyzerPanel
import com.example.ui.components.PrimaryNavyButton
import com.example.ui.components.SecondaryBlueButton
import com.example.ui.components.SectionCard
import com.example.ui.components.StatusBadge
import com.example.ui.theme.*

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FaqHubScreen(
    state: CampusSyncUiState,
    onMatchQuery: (String) -> FaqItem?,
    onAddTaskFromFaq: (FaqItem) -> Unit,
    onAddGuideline: (category: String, question: String, answer: String, source: String) -> Unit,
    onSubmitUnanswered: (String) -> Unit,
    onAnswerUnanswered: (questionId: String, category: String, answer: String, source: String) -> Unit,
    onSwitchPersona: (name: String, role: UserRole) -> Unit,
    onAnswerFromBrief: (String) -> BriefAnswerResult?,
    onSaveBrief: (AssignmentBrief) -> Unit,
    onUpdateBriefCriteria: (AssignmentCriteria) -> Unit,
    onClearBrief: () -> Unit,
    onSyncCriteriaToTasks: (AssignmentCriteria) -> Unit,
    onAuditComputed: (PreSubmissionAuditReport) -> Unit,
    onLogDraftToVersionTracker: (PreSubmissionAuditReport, String, String) -> Unit,
    onOpenVersionTracker: () -> Unit,
    onOpenHelpGuide: () -> Unit = {}
) {
    var activeTab by remember { mutableStateOf(0) } // 0 = FAQ List, 1 = Unanswered Queue, 2 = Analyzer & Pre-Check
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("All") }
    var smartQuestion by remember { mutableStateOf("") }
    var hasSearchedSmart by remember { mutableStateOf(false) }
    var matchedFaq by remember { mutableStateOf<FaqItem?>(state.faqs.firstOrNull()) }
    var matchedBriefAnswer by remember { mutableStateOf<BriefAnswerResult?>(null) }

    var showAddGuidelineModal by remember { mutableStateOf(false) }
    var showUnansweredModal by remember { mutableStateOf(false) }
    var questionToAnswer by remember { mutableStateOf<UnansweredQuestion?>(null) }
    var unansweredPrefill by remember { mutableStateOf("") }
    var filterMyMajorOnly by remember(state.isPersonalMode, state.user.majorCode) {
        mutableStateOf(state.isPersonalMode)
    }

    val linkedFaqIds = remember(state.activeTasks) {
        state.activeTasks.mapNotNull { it.sourceRefId }.toSet()
    }

    val scopedFaqs = remember(state.faqs, filterMyMajorOnly, state.user.majorCode) {
        if (filterMyMajorOnly) {
            state.faqs.filter { it.majorTags.isEmpty() || state.user.majorCode in it.majorTags }
        } else {
            state.faqs
        }
    }

    val filteredFaqs = remember(scopedFaqs, searchQuery, selectedCategory) {
        FaqSearchEngine.filterAndRank(scopedFaqs, searchQuery, selectedCategory)
    }

    val bilingualSuggestions = listOf(
        "batas halaman",
        "tenggat kumpul",
        "format file apa?",
        "turnitin plagiat",
        "slide pitch"
    )

    val runSmartSearch: (String) -> Unit = { query ->
        val briefHit = onAnswerFromBrief(query)
        matchedBriefAnswer = briefHit
        matchedFaq = if (briefHit == null) onMatchQuery(query) else null
        hasSearchedSmart = true
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(AppBackground),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Smart Course Q&A & FAQ Hub",
                        style = MaterialTheme.typography.headlineMedium,
                        color = NavyPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = onOpenHelpGuide,
                        modifier = Modifier.testTag("help_button_faq")
                    ) {
                        Icon(
                            Icons.Outlined.HelpOutline,
                            contentDescription = "Help guide for FAQ Hub & Assignment Analyzer",
                            tint = ElectricBlue
                        )
                    }
                }
                Text(
                    text = "Bilingual ID–EN fuzzy search, strict verification trust badges & live Q&A queue.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
                // Active Role Trust Indicator & Demo Switcher
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = CardWhite,
                    border = BorderStroke(1.dp, BorderLight),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Posting as ${state.user.fullName} (${state.user.role.displayName})",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = NavyPrimary
                            )
                            Text(
                                text = if (state.user.role.canVerifyOfficialDocs) {
                                    "Can publish Official Course Doc (Verified)"
                                } else {
                                    "New entries tagged Student Note (Community)"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (state.user.role.canVerifyOfficialDocs) StatusSuccess else StatusWarning
                            )
                        }
                        TextButton(
                            onClick = {
                                if (state.user.role.canVerifyOfficialDocs) {
                                    onSwitchPersona("Laura", UserRole.STUDENT)
                                } else {
                                    onSwitchPersona("Dr. Adi", UserRole.LECTURER)
                                }
                            },
                            modifier = Modifier.heightIn(min = 48.dp).testTag("faq_toggle_role_button")
                        ) {
                            Text(
                                text = if (state.user.role.canVerifyOfficialDocs) "Switch Student" else "Switch Lecturer",
                                color = ElectricBlue,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                            )
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PrimaryNavyButton(
                        text = "Add Guideline",
                        icon = Icons.Outlined.Add,
                        onClick = { showAddGuidelineModal = true },
                        testTag = "add_guideline_button",
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(
                        onClick = {
                            unansweredPrefill = smartQuestion
                            showUnansweredModal = true
                        },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("submit_unanswered_button"),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, BorderLight)
                    ) {
                        Icon(Icons.Outlined.HelpOutline, contentDescription = null, modifier = Modifier.size(18.dp), tint = NavyPrimary)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Ask Question", color = NavyPrimary, maxLines = 1)
                    }
                }
            }
        }

        // Section Tabs: FAQ Library, Unanswered Queue, Assignment Analyzer & Pre-Check
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(SurfaceMuted, RoundedCornerShape(12.dp))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                val tabItems = listOf(
                    Triple(0, "FAQs (${scopedFaqs.size})", "faq_tab_library"),
                    Triple(1, "Queue (${state.pendingUnansweredCount})", "faq_tab_unanswered"),
                    Triple(2, "Analyzer", "faq_tab_analyzer")
                )
                tabItems.forEach { (idx, label, tag) ->
                    val selected = activeTab == idx
                    Surface(
                        onClick = { activeTab = idx },
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) CardWhite else Color.Transparent,
                        shadowElevation = if (selected) 1.dp else 0.dp,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag(tag)
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 6.dp)) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = if (selected) NavyPrimary else TextSecondary,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        if (activeTab == 0) {
            // Active Assignment Brief shortcut pill
            state.activeBrief?.let { activeBrief ->
                item {
                    Surface(
                        onClick = { activeTab = 2 },
                        shape = RoundedCornerShape(12.dp),
                        color = StatusSuccessBg,
                        border = BorderStroke(1.dp, StatusSuccess.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("faq_active_brief_banner")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Outlined.Description, contentDescription = null, tint = StatusSuccess, modifier = Modifier.size(20.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Brief Active: ${activeBrief.fileName}",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = NavyPrimary,
                                    maxLines = 1
                                )
                                Text(
                                    text = "Connected to search bar · Tap for Pre-Check",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = StatusSuccess
                                )
                            }
                            Icon(Icons.AutoMirrored.Outlined.ArrowForward, contentDescription = "Open Analyzer", tint = StatusSuccess, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }

            // Smart Bilingual Q&A Assistant
            item {
                SectionCard(
                    containerColor = CardWhite,
                    borderColor = ElectricBlue.copy(alpha = 0.35f)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Outlined.Translate, contentDescription = null, tint = ElectricBlue, modifier = Modifier.size(20.dp))
                        Text(
                            text = "Bilingual Q&A Assistant (ID / EN)",
                            style = MaterialTheme.typography.titleMedium,
                            color = NavyPrimary
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = smartQuestion,
                        onValueChange = { smartQuestion = it },
                        placeholder = {
                            Text(
                                if (state.activeBrief != null) {
                                    "Ask about your uploaded brief or course FAQs..."
                                } else {
                                    "Try \"batas halaman\", \"tenggat\", or typo \"turnitn\"..."
                                }
                            )
                        },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("faq_smart_input"),
                        shape = RoundedCornerShape(12.dp),
                        trailingIcon = {
                            IconButton(onClick = { runSmartSearch(smartQuestion) }) {
                                Icon(Icons.Outlined.Search, contentDescription = "Search answer", tint = ElectricBlue)
                            }
                        }
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        bilingualSuggestions.forEach { suggestion ->
                            SuggestionChip(
                                onClick = {
                                    smartQuestion = suggestion
                                    searchQuery = suggestion
                                    runSmartSearch(suggestion)
                                },
                                label = { Text(suggestion, maxLines = 1) },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    SecondaryBlueButton(
                        text = "Find Best Match",
                        onClick = { runSmartSearch(smartQuestion) },
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "check_verified_answer_button"
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    val briefResult = if (hasSearchedSmart) matchedBriefAnswer else null
                    val displayFaq = if (!hasSearchedSmart) state.faqs.firstOrNull() else matchedFaq
                    if (briefResult != null) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = StatusSuccessBg,
                            border = BorderStroke(1.dp, StatusSuccess.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("faq_brief_answer_card")
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                StatusBadge(
                                    text = "Source: Uploaded Assignment Brief (${briefResult.sourceFileName})",
                                    backgroundColor = CardWhite,
                                    textColor = StatusSuccess,
                                    icon = Icons.Outlined.Description
                                )
                                Text(briefResult.answer, style = MaterialTheme.typography.titleSmall, color = NavyPrimary)
                                if (briefResult.quotedSnippet.isNotBlank()) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = CardWhite,
                                        border = BorderStroke(1.dp, BorderLight),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = "\"${briefResult.quotedSnippet}\"",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextSecondary,
                                            modifier = Modifier.padding(10.dp)
                                        )
                                    }
                                }
                            }
                        }
                    } else if (displayFaq != null) {
                        val isLinked = displayFaq.id in linkedFaqIds
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = ElectricBlueSoft,
                            border = BorderStroke(1.dp, ElectricBlue.copy(alpha = 0.25f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                TrustLevelBadge(displayFaq.trustLevel)
                                Text(displayFaq.question, style = MaterialTheme.typography.titleSmall, color = NavyPrimary)
                                Text(displayFaq.answer, style = MaterialTheme.typography.bodyMedium, color = NavyPrimary)
                                Text(
                                    text = "Source: ${displayFaq.source} · by ${displayFaq.authorName}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary
                                )
                                AddToChecklistButton(
                                    isLinked = isLinked,
                                    isPersonalMode = state.isPersonalMode,
                                    onClick = { onAddTaskFromFaq(displayFaq) },
                                    testTag = "smart_faq_add_checklist"
                                )
                            }
                        }
                    } else {
                        val guardMessage = if (state.activeBrief != null) {
                            AssignmentAnalyzerService.NOT_FOUND_GUARD_MESSAGE
                        } else {
                            "We won't guess unverified rules. Add this to the Unanswered Questions queue so a lecturer or teammate can reply."
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = StatusWarningBg,
                            border = BorderStroke(1.dp, StatusWarning.copy(alpha = 0.5f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("anti_hallucination_banner")
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Outlined.WarningAmber, contentDescription = null, tint = StatusWarning)
                                    Text("No Matching Guideline Found", style = MaterialTheme.typography.titleSmall, color = StatusWarning)
                                }
                                Text(
                                    text = guardMessage,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = NavyPrimary
                                )
                                OutlinedButton(
                                    onClick = {
                                        unansweredPrefill = smartQuestion
                                        showUnansweredModal = true
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, StatusWarning),
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text("Send to Unanswered Queue", color = NavyPrimary)
                                }
                            }
                        }
                    }
                }
            }

            // Fuzzy Bilingual Search & Category Filter
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Fuzzy search (e.g., \"batas lembar laporan\", \"tenggat\", \"kumpul\")...") },
                        leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Outlined.Close, contentDescription = "Clear filter")
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("faq_search_input"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = CardWhite,
                            unfocusedContainerColor = CardWhite
                        )
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = filterMyMajorOnly,
                            onClick = { filterMyMajorOnly = true },
                            label = { Text("My Major (${state.user.majorBadge}) + General") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ElectricBlue,
                                selectedLabelColor = Color.White,
                                containerColor = CardWhite
                            ),
                            modifier = Modifier.heightIn(min = 48.dp).testTag("faq_filter_my_major")
                        )
                        FilterChip(
                            selected = !filterMyMajorOnly,
                            onClick = { filterMyMajorOnly = false },
                            label = { Text("All JIU Majors") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = NavyPrimary,
                                selectedLabelColor = Color.White,
                                containerColor = CardWhite
                            ),
                            modifier = Modifier.heightIn(min = 48.dp).testTag("faq_filter_all_majors")
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SeedData.faqCategories.forEach { category ->
                            val selected = selectedCategory == category
                            FilterChip(
                                selected = selected,
                                onClick = { selectedCategory = category },
                                label = { Text(category) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = NavyPrimary,
                                    selectedLabelColor = Color.White,
                                    containerColor = CardWhite
                                ),
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }
                }
            }

            if (filteredFaqs.isEmpty()) {
                item {
                    SectionCard(containerColor = SurfaceMuted) {
                        Text(
                            text = "No FAQ entries matched \"$searchQuery\". Try submitting it to the Unanswered Questions queue.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }
                }
            }

            items(filteredFaqs, key = { it.id }) { faq ->
                val isLinked = faq.id in linkedFaqIds
                SectionCard(modifier = Modifier.fillMaxWidth()) {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        StatusBadge(faq.category, ElectricBlueSoft, ElectricBlue)
                        TrustLevelBadge(faq.trustLevel)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(faq.question, style = MaterialTheme.typography.titleMedium, color = NavyPrimary)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(faq.answer, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Source: ${faq.source} · Added by ${faq.authorName}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    AddToChecklistButton(
                        isLinked = isLinked,
                        isPersonalMode = state.isPersonalMode,
                        onClick = { onAddTaskFromFaq(faq) },
                        testTag = "faq_add_checklist_${faq.id}"
                    )
                }
            }
        } else if (activeTab == 1) {
            // Unanswered Questions Queue — Close the Loop
            item {
                SectionCard(
                    containerColor = ElectricBlueSoft,
                    borderColor = ElectricBlue.copy(alpha = 0.25f)
                ) {
                    Text("Unanswered Questions Queue", style = MaterialTheme.typography.titleMedium, color = NavyPrimary)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Answer any pending question to promote it directly into the FAQ Library and notify the team.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }

            if (state.unansweredQuestions.isEmpty()) {
                item {
                    SectionCard {
                        Text("All questions have been answered!", style = MaterialTheme.typography.bodyMedium, color = StatusSuccess)
                    }
                }
            }

            items(state.unansweredQuestions, key = { it.id }) { uq ->
                val isPending = uq.status == "Pending"
                SectionCard(
                    containerColor = CardWhite,
                    borderColor = if (isPending) StatusWarning.copy(alpha = 0.45f) else StatusSuccess.copy(alpha = 0.45f)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StatusBadge(
                            text = uq.status,
                            backgroundColor = if (isPending) StatusWarningBg else StatusSuccessBg,
                            textColor = if (isPending) StatusWarning else StatusSuccess,
                            icon = if (isPending) Icons.Outlined.Schedule else Icons.Outlined.CheckCircle
                        )
                        Text(uq.timestamp, style = MaterialTheme.typography.labelSmall, color = TextMuted)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(uq.question, style = MaterialTheme.typography.titleSmall, color = NavyPrimary)
                    Text("Asked by ${uq.submittedBy}", style = MaterialTheme.typography.labelSmall, color = TextMuted)

                    if (isPending) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Button(
                            onClick = { questionToAnswer = uq },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("answer_queue_${uq.id}"),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary)
                        ) {
                            Icon(Icons.Outlined.Reply, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Answer & Promote to FAQ")
                        }
                    } else if (!uq.answerText.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = StatusSuccessBg,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "Answered by ${uq.answeredBy ?: "Team"} · Promoted to FAQ Library",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = StatusSuccess
                                )
                                Text(uq.answerText, style = MaterialTheme.typography.bodySmall, color = NavyPrimary)
                            }
                        }
                    }
                }
            }
        } else {
            // Assignment Brief Analyzer, Brief Q&A & Pre-Submission Checker
            item {
                AssignmentAnalyzerPanel(
                    state = state,
                    onSaveBrief = onSaveBrief,
                    onUpdateCriteria = onUpdateBriefCriteria,
                    onClearBrief = onClearBrief,
                    onSyncCriteriaToTasks = onSyncCriteriaToTasks,
                    onAuditComputed = onAuditComputed,
                    onLogDraftToVersionTracker = onLogDraftToVersionTracker,
                    onOpenVersionTracker = onOpenVersionTracker
                )
            }
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
    }

    if (showAddGuidelineModal) {
        AddGuidelineDialog(
            userRole = state.user.role,
            onDismiss = { showAddGuidelineModal = false },
            onSave = { cat, q, a, src ->
                onAddGuideline(cat, q, a, src)
                showAddGuidelineModal = false
            }
        )
    }

    if (showUnansweredModal) {
        SubmitUnansweredDialog(
            initialQuestion = unansweredPrefill,
            onDismiss = { showUnansweredModal = false },
            onSubmit = { q ->
                onSubmitUnanswered(q)
                activeTab = 1
                showUnansweredModal = false
            }
        )
    }

    questionToAnswer?.let { uq ->
        AnswerQueueDialog(
            question = uq,
            userRole = state.user.role,
            onDismiss = { questionToAnswer = null },
            onSave = { cat, ans, src ->
                onAnswerUnanswered(uq.id, cat, ans, src)
                questionToAnswer = null
            }
        )
    }
}

@Composable
fun TrustLevelBadge(trustLevel: FaqTrustLevel) {
    val isOfficial = trustLevel == FaqTrustLevel.OFFICIAL_VERIFIED
    StatusBadge(
        text = trustLevel.badgeLabel,
        backgroundColor = if (isOfficial) StatusSuccessBg else StatusWarningBg,
        textColor = if (isOfficial) StatusSuccess else StatusWarning,
        icon = if (isOfficial) Icons.Outlined.Verified else Icons.Outlined.Groups
    )
}

@Composable
private fun AddToChecklistButton(
    isLinked: Boolean,
    isPersonalMode: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    val label = when {
        isLinked && isPersonalMode -> "Saved to My Study Checklist"
        isLinked -> "Added to Project Checklist"
        isPersonalMode -> "Save to My Study Checklist"
        else -> "Add to Project Checklist"
    }
    OutlinedButton(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, if (isLinked) StatusSuccess else ElectricBlue),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = if (isLinked) StatusSuccessBg else CardWhite,
            contentColor = if (isLinked) StatusSuccess else ElectricBlue
        ),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .testTag(testTag)
    ) {
        Icon(
            imageVector = if (isLinked) Icons.Outlined.TaskAlt else Icons.Outlined.AddTask,
            contentDescription = null,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddGuidelineDialog(
    userRole: UserRole,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String) -> Unit
) {
    var category by remember { mutableStateOf("Report Format") }
    var question by remember { mutableStateOf("") }
    var answer by remember { mutableStateOf("") }
    var source by remember {
        mutableStateOf(
            if (userRole.canVerifyOfficialDocs) "JIU IS Course Guidelines" else "Student Study Notes"
        )
    }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val resultingTrust = if (userRole.canVerifyOfficialDocs) {
        FaqTrustLevel.OFFICIAL_VERIFIED
    } else {
        FaqTrustLevel.STUDENT_NOTE
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Add Course Guideline", color = NavyPrimary)
                TrustLevelBadge(resultingTrust)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = if (userRole.canVerifyOfficialDocs) {
                        "Verified as Lecturer/Admin role."
                    } else {
                        "Students cannot assign Official Verified badges. Entry will be tagged Student Note (Community)."
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SeedData.faqCategories.filter { it != "All" }.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat) }
                        )
                    }
                }
                OutlinedTextField(
                    value = question,
                    onValueChange = { question = it; errorMsg = null },
                    label = { Text("Question *") },
                    isError = errorMsg != null && question.isBlank(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = answer,
                    onValueChange = { answer = it; errorMsg = null },
                    label = { Text("Answer *") },
                    isError = errorMsg != null && answer.isBlank(),
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2
                )
                OutlinedTextField(
                    value = source,
                    onValueChange = { source = it },
                    label = { Text("Source Document") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (errorMsg != null) {
                    Text(errorMsg!!, style = MaterialTheme.typography.bodySmall, color = StatusError)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (question.isBlank() || answer.isBlank()) {
                        errorMsg = "Please provide both a question and an answer."
                    } else {
                        onSave(category, question, answer, source)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary)
            ) {
                Text("Save Entry")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun SubmitUnansweredDialog(
    initialQuestion: String,
    onDismiss: () -> Unit,
    onSubmit: (String) -> Unit
) {
    var question by remember { mutableStateOf(initialQuestion) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Submit Unanswered Question", color = NavyPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Your question will appear immediately in the Unanswered Questions queue with a Pending badge.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                OutlinedTextField(
                    value = question,
                    onValueChange = { question = it; errorMsg = null },
                    label = { Text("Your Question *") },
                    isError = errorMsg != null,
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                if (errorMsg != null) {
                    Text(errorMsg!!, style = MaterialTheme.typography.bodySmall, color = StatusError)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (question.isBlank()) {
                        errorMsg = "Please enter your question."
                    } else {
                        onSubmit(question)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue)
            ) {
                Text("Add to Queue")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AnswerQueueDialog(
    question: UnansweredQuestion,
    userRole: UserRole,
    onDismiss: () -> Unit,
    onSave: (category: String, answer: String, source: String) -> Unit
) {
    var category by remember { mutableStateOf("Slides & Demo") }
    var answer by remember { mutableStateOf("") }
    var source by remember {
        mutableStateOf(
            if (userRole.canVerifyOfficialDocs) "Lecturer Clarification" else "Community Answer"
        )
    }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val trust = if (userRole.canVerifyOfficialDocs) FaqTrustLevel.OFFICIAL_VERIFIED else FaqTrustLevel.STUDENT_NOTE

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Answer & Promote to FAQ", color = NavyPrimary)
                TrustLevelBadge(trust)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(shape = RoundedCornerShape(8.dp), color = SurfaceMuted, modifier = Modifier.fillMaxWidth()) {
                    Text(question.question, style = MaterialTheme.typography.bodySmall, color = NavyPrimary, modifier = Modifier.padding(10.dp))
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SeedData.faqCategories.filter { it != "All" }.forEach { cat ->
                        FilterChip(selected = category == cat, onClick = { category = cat }, label = { Text(cat) })
                    }
                }
                OutlinedTextField(
                    value = answer,
                    onValueChange = { answer = it; errorMsg = null },
                    label = { Text("Your Answer *") },
                    isError = errorMsg != null,
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = source,
                    onValueChange = { source = it },
                    label = { Text("Source / Note") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (errorMsg != null) Text(errorMsg!!, style = MaterialTheme.typography.bodySmall, color = StatusError)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (answer.isBlank()) errorMsg = "Please enter an answer."
                    else onSave(category, answer, source)
                },
                colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary)
            ) {
                Text("Promote to FAQ")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
