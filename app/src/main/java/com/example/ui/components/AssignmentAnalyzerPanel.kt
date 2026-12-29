package com.example.ui.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.*
import com.example.ui.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AssignmentAnalyzerPanel(
    state: CampusSyncUiState,
    onSaveBrief: (AssignmentBrief) -> Unit,
    onUpdateCriteria: (AssignmentCriteria) -> Unit,
    onClearBrief: () -> Unit,
    onSyncCriteriaToTasks: (AssignmentCriteria) -> Unit,
    onAuditComputed: (PreSubmissionAuditReport) -> Unit,
    onLogDraftToVersionTracker: (PreSubmissionAuditReport, String, String) -> Unit,
    onOpenVersionTracker: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val activeBrief = state.activeBrief

    var briefTextDraft by remember(activeBrief?.id) { mutableStateOf(activeBrief?.rawText ?: "") }
    var briefFileName by remember(activeBrief?.id) { mutableStateOf(activeBrief?.fileName ?: "Pasted_Instructions.txt") }
    var isExtractingBrief by remember { mutableStateOf(false) }
    var briefExtractNote by remember { mutableStateOf<String?>(null) }
    var waShareDraft by remember { mutableStateOf<String?>(null) }
    var waShareToast by remember { mutableStateOf<String?>(null) }

    // Step A: Edit / Confirm Criteria state
    var isEditingCriteria by remember { mutableStateOf(false) }
    var editFormats by remember(activeBrief?.criteria) {
        mutableStateOf(activeBrief?.criteria?.requiredFormats?.joinToString(", ") ?: "")
    }
    var editMaxPages by remember(activeBrief?.criteria) {
        mutableStateOf(activeBrief?.criteria?.maxPages?.toString() ?: "")
    }
    var editMinWords by remember(activeBrief?.criteria) {
        mutableStateOf(activeBrief?.criteria?.minWords?.toString() ?: "")
    }
    var editDeadline by remember(activeBrief?.criteria) {
        mutableStateOf(activeBrief?.criteria?.deadline ?: "")
    }
    var editNaming by remember(activeBrief?.criteria) {
        mutableStateOf(activeBrief?.criteria?.fileNamingPattern ?: "")
    }
    var editCustomRule by remember { mutableStateOf("") }

    // Step B: Personal Assignment Q&A state
    var briefQuestion by remember { mutableStateOf("") }
    var hasAskedBrief by remember { mutableStateOf(false) }
    var briefAnswer by remember { mutableStateOf<BriefAnswerResult?>(null) }

    // Step C: Pre-Submission Checker state
    var draftFileName by remember { mutableStateOf("") }
    var draftExtension by remember { mutableStateOf("txt") }
    var draftText by remember { mutableStateOf("") }
    var draftExternalLink by remember { mutableStateOf("") }
    var draftPdfPages by remember { mutableStateOf<Int?>(null) }
    var isExtractingDraft by remember { mutableStateOf(false) }
    var draftNote by remember { mutableStateOf<String?>(null) }
    val auditReport = state.lastPreCheckAudit

    val briefFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            isExtractingBrief = true
            briefExtractNote = null
            scope.launch {
                val extracted = withContext(Dispatchers.IO) {
                    AssignmentAnalyzerService.extractFromUri(context, uri)
                }
                isExtractingBrief = false
                briefFileName = extracted.fileName
                briefTextDraft = extracted.text
                briefExtractNote = extracted.note
                val analyzed = AssignmentAnalyzerService.analyzeBrief(
                    text = extracted.text,
                    fileName = extracted.fileName,
                    fileExtension = extracted.extension,
                    projectId = state.activeProject.id,
                    pdfPageCount = extracted.pdfPageCount,
                    isScannedFallback = extracted.isScannedFallback
                )
                onSaveBrief(analyzed)
            }
        }
    }

    val draftFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            isExtractingDraft = true
            draftNote = null
            scope.launch {
                val extracted = withContext(Dispatchers.IO) {
                    AssignmentAnalyzerService.extractFromUri(context, uri)
                }
                isExtractingDraft = false
                draftFileName = extracted.fileName
                draftExtension = extracted.extension
                draftText = extracted.text
                draftPdfPages = extracted.pdfPageCount
                draftNote = extracted.note
                if (activeBrief != null) {
                    val report = AssignmentAnalyzerService.auditDraft(
                        brief = activeBrief,
                        draftFileName = extracted.fileName,
                        draftExtension = extracted.extension,
                        draftText = extracted.text,
                        externalLink = draftExternalLink,
                        pdfPageCount = extracted.pdfPageCount
                    )
                    onAuditComputed(report)
                }
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // ============================================================
        // STEP A: Upload Assignment Brief / Rubric
        // ============================================================
        SectionCard(borderColor = ElectricBlue.copy(alpha = 0.35f)) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                StatusBadge("Step A", NavyPrimary, CyanAccent)
                Text(
                    "Upload Assignment Brief / Rubric",
                    style = MaterialTheme.typography.titleMedium,
                    color = NavyPrimary
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                "Analisa Kriteria Tugas · Saved to ${state.activeProject.name}. Supports .pdf, .docx, .txt, .md locally (zero storage permission needed).",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
            Spacer(modifier = Modifier.height(10.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {
                        briefFileLauncher.launch(
                            arrayOf(
                                "application/pdf",
                                "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                                "text/plain",
                                "text/markdown",
                                "*/*"
                            )
                        )
                    },
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, ElectricBlue),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("upload_brief_file_button")
                ) {
                    Icon(Icons.Outlined.UploadFile, contentDescription = null, tint = ElectricBlue, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Upload File", color = ElectricBlue, maxLines = 1)
                }
                Button(
                    onClick = {
                        briefFileName = AssignmentAnalyzerService.SAMPLE_BRIEF_FILENAME
                        briefTextDraft = AssignmentAnalyzerService.SAMPLE_BRIEF_TEXT
                        briefExtractNote = null
                        val sample = AssignmentAnalyzerService.analyzeBrief(
                            text = AssignmentAnalyzerService.SAMPLE_BRIEF_TEXT,
                            fileName = AssignmentAnalyzerService.SAMPLE_BRIEF_FILENAME,
                            fileExtension = "txt",
                            projectId = state.activeProject.id
                        )
                        onSaveBrief(sample)
                    },
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("load_sample_brief_button")
                ) {
                    Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Sample Brief", maxLines = 1)
                }
            }

            if (isExtractingBrief) {
                Spacer(modifier = Modifier.height(8.dp))
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }
            if (!briefExtractNote.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = StatusWarningBg,
                    border = BorderStroke(1.dp, StatusWarning.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = briefExtractNote!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = NavyPrimary,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            OutlinedTextField(
                value = briefTextDraft,
                onValueChange = { briefTextDraft = it },
                label = { Text("Or Paste Assignment Instructions (ID / EN)") },
                minLines = 3,
                maxLines = 6,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().testTag("paste_brief_input")
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PrimaryNavyButton(
                    text = "Analyze Instructions",
                    icon = Icons.Outlined.Analytics,
                    onClick = {
                        if (briefTextDraft.isNotBlank()) {
                            val analyzed = AssignmentAnalyzerService.analyzeBrief(
                                text = briefTextDraft,
                                fileName = briefFileName.ifBlank { "Pasted_Instructions.txt" },
                                fileExtension = briefFileName.substringAfterLast('.', "txt"),
                                projectId = state.activeProject.id
                            )
                            onSaveBrief(analyzed)
                        }
                    },
                    modifier = Modifier.weight(1f),
                    testTag = "analyze_brief_button"
                )
                if (activeBrief != null) {
                    OutlinedButton(
                        onClick = {
                            onClearBrief()
                            briefTextDraft = ""
                            briefExtractNote = null
                            hasAskedBrief = false
                            briefAnswer = null
                        },
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, StatusError.copy(alpha = 0.5f)),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Outlined.DeleteOutline, contentDescription = "Clear brief", tint = StatusError)
                    }
                }
            }

            // Extracted Criteria Cards
            if (activeBrief != null) {
                Spacer(modifier = Modifier.height(14.dp))
                HorizontalDivider(color = SurfaceMuted)
                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Extracted Criteria",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = NavyPrimary
                        )
                        Text(
                            "Source: ${activeBrief.fileName} · ${activeBrief.uploadedAt}",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted
                        )
                    }
                    TextButton(
                        onClick = { isEditingCriteria = !isEditingCriteria },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("edit_criteria_toggle")
                    ) {
                        Icon(
                            if (isEditingCriteria) Icons.Outlined.Check else Icons.Outlined.Edit,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = ElectricBlue
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (isEditingCriteria) "Done" else "Edit Criteria", color = ElectricBlue)
                    }
                }

                val c = activeBrief.criteria
                if (!isEditingCriteria) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        CriteriaCardRow(
                            icon = Icons.Outlined.Description,
                            title = "Required File Format",
                            value = c.requiredFormats.ifEmpty { listOf("Not specified") }.joinToString(" · ")
                        )
                        CriteriaCardRow(
                            icon = Icons.Outlined.FormatListNumbered,
                            title = "Page / Word Limit",
                            value = buildList {
                                c.maxPages?.let { add("Max $it pages") }
                                c.minWords?.let { add("Min $it words") }
                                c.maxWords?.let { add("Max $it words") }
                            }.ifEmpty { listOf("Not specified") }.joinToString(" · ")
                        )
                        CriteriaCardRow(
                            icon = Icons.Outlined.Event,
                            title = "Deadline / Due Date",
                            value = c.deadline ?: "Not detected"
                        )
                        CriteriaCardRow(
                            icon = Icons.Outlined.DriveFileRenameOutline,
                            title = "File Naming Convention",
                            value = c.fileNamingPattern ?: "Not specified"
                        )
                        if (c.requiredSections.isNotEmpty()) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = SurfaceMuted,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text("Required Sections (${c.requiredSections.size})", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = NavyPrimary)
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        c.requiredSections.forEach { sec ->
                                            StatusBadge(sec, CardWhite, ElectricBlue)
                                        }
                                    }
                                }
                            }
                        }
                        if (c.customRules.isNotEmpty()) {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                c.customRules.forEach { rule ->
                                    StatusBadge(rule, CyanSoft, CyanDeepText, icon = Icons.Outlined.Rule)
                                }
                            }
                        }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = editFormats,
                            onValueChange = { editFormats = it },
                            label = { Text("Required Formats (comma separated)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = editMaxPages,
                                onValueChange = { editMaxPages = it.filter { ch -> ch.isDigit() } },
                                label = { Text("Max Pages") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = editMinWords,
                                onValueChange = { editMinWords = it.filter { ch -> ch.isDigit() } },
                                label = { Text("Min Words") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        OutlinedTextField(
                            value = editDeadline,
                            onValueChange = { editDeadline = it },
                            label = { Text("Deadline / Due Date") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = editNaming,
                            onValueChange = { editNaming = it },
                            label = { Text("File Naming Pattern") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = editCustomRule,
                                onValueChange = { editCustomRule = it },
                                label = { Text("Add Custom Rule") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            Button(
                                onClick = {
                                    if (editCustomRule.isNotBlank()) {
                                        onUpdateCriteria(
                                            c.copy(
                                                requiredFormats = editFormats.split(",").map { it.trim() }.filter { it.isNotBlank() },
                                                maxPages = editMaxPages.toIntOrNull(),
                                                minWords = editMinWords.toIntOrNull(),
                                                deadline = editDeadline.trim().ifBlank { null },
                                                fileNamingPattern = editNaming.trim().ifBlank { null },
                                                customRules = c.customRules + editCustomRule.trim()
                                            )
                                        )
                                        editCustomRule = ""
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue),
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) { Text("Add") }
                        }
                        PrimaryNavyButton(
                            text = "Confirm & Save Criteria",
                            icon = Icons.Outlined.Save,
                            onClick = {
                                onUpdateCriteria(
                                    c.copy(
                                        requiredFormats = editFormats.split(",").map { it.trim() }.filter { it.isNotBlank() },
                                        maxPages = editMaxPages.toIntOrNull(),
                                        minWords = editMinWords.toIntOrNull(),
                                        deadline = editDeadline.trim().ifBlank { null },
                                        fileNamingPattern = editNaming.trim().ifBlank { null }
                                    )
                                )
                                isEditingCriteria = false
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                SecondaryBlueButton(
                    text = "Sync Criteria to Workspace Tasks",
                    onClick = { onSyncCriteriaToTasks(activeBrief.criteria) },
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "sync_criteria_tasks_button"
                )
            }
        }

        // ============================================================
        // STEP B: Ask About Uploaded Assignment (Personal Q&A)
        // ============================================================
        if (activeBrief != null) {
            SectionCard(borderColor = CyanAccent.copy(alpha = 0.7f)) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    StatusBadge("Step B", CyanSoft, CyanDeepText)
                    Text("Ask About Uploaded Assignment", style = MaterialTheme.typography.titleMedium, color = NavyPrimary)
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    "Tanya Aturan Tugas Saat Lupa — Answers strictly from ${activeBrief.fileName} with exact quotes.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = briefQuestion,
                    onValueChange = { briefQuestion = it },
                    placeholder = { Text("Ask \"format file apa?\", \"deadline kapan?\", \"maksimal halaman\"...") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    trailingIcon = {
                        IconButton(onClick = {
                            briefAnswer = AssignmentAnalyzerService.answerFromBrief(activeBrief, briefQuestion)
                            hasAskedBrief = true
                        }) {
                            Icon(Icons.Outlined.Search, contentDescription = "Ask brief", tint = ElectricBlue)
                        }
                    },
                    modifier = Modifier.fillMaxWidth().testTag("brief_qa_input")
                )
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf("format file apa?", "deadline kapan?", "maksimal berapa halaman?", "harus pakai GitHub?", "nama file?").forEach { chipQ ->
                        SuggestionChip(
                            onClick = {
                                briefQuestion = chipQ
                                briefAnswer = AssignmentAnalyzerService.answerFromBrief(activeBrief, chipQ)
                                hasAskedBrief = true
                            },
                            label = { Text(chipQ) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }
                if (hasAskedBrief) {
                    Spacer(modifier = Modifier.height(8.dp))
                    if (briefAnswer != null) {
                        val res = briefAnswer!!
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = ElectricBlueSoft,
                            border = BorderStroke(1.dp, ElectricBlue.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth().testTag("brief_qa_answer_card")
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                StatusBadge(
                                    text = "Source: Uploaded Assignment Brief (${res.sourceFileName})",
                                    backgroundColor = StatusSuccessBg,
                                    textColor = StatusSuccess,
                                    icon = Icons.Outlined.Verified
                                )
                                Text(res.answer, style = MaterialTheme.typography.titleSmall, color = NavyPrimary)
                                Text(
                                    text = "\"${res.quotedSnippet}\"",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                        }
                    } else {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = StatusWarningBg,
                            border = BorderStroke(1.dp, StatusWarning.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth().testTag("brief_not_found_guard")
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Outlined.WarningAmber, contentDescription = null, tint = StatusWarning)
                                Text(
                                    text = AssignmentAnalyzerService.NOT_FOUND_GUARD_MESSAGE,
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = NavyPrimary
                                )
                            }
                        }
                    }
                }
            }
        }

        // ============================================================
        // STEP C: Pre-Submission Checker (Koreksi Sebelum Kumpul)
        // ============================================================
        SectionCard(borderColor = NavyPrimary.copy(alpha = 0.25f)) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                StatusBadge("Step C", StatusSuccessBg, StatusSuccess)
                Text("Check My Draft Before Submitting", style = MaterialTheme.typography.titleMedium, color = NavyPrimary)
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                if (activeBrief != null) "Audits your draft against ${activeBrief.fileName} before submitting to Google Classroom."
                else "Upload or load a sample assignment brief in Step A first to audit your draft.",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )

            Spacer(modifier = Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {
                        draftFileLauncher.launch(
                            arrayOf(
                                "application/pdf",
                                "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                                "text/plain",
                                "text/markdown",
                                "*/*"
                            )
                        )
                    },
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, ElectricBlue),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("upload_draft_file_button")
                ) {
                    Icon(Icons.Outlined.UploadFile, contentDescription = null, tint = ElectricBlue, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Upload Draft", color = ElectricBlue, maxLines = 1)
                }
                OutlinedButton(
                    onClick = {
                        draftFileName = AssignmentAnalyzerService.SAMPLE_WEAK_DRAFT_FILENAME
                        draftExtension = "docx"
                        draftText = AssignmentAnalyzerService.SAMPLE_WEAK_DRAFT_TEXT
                        draftExternalLink = ""
                        draftPdfPages = null
                        draftNote = "Loaded weak .docx sample missing GitHub link, Results, & References."
                        if (activeBrief != null) {
                            onAuditComputed(
                                AssignmentAnalyzerService.auditDraft(
                                    brief = activeBrief,
                                    draftFileName = draftFileName,
                                    draftExtension = draftExtension,
                                    draftText = draftText,
                                    externalLink = draftExternalLink
                                )
                            )
                        }
                    },
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, StatusWarning),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("load_sample_draft_button")
                ) {
                    Text("Sample Draft", color = StatusWarning, maxLines = 1)
                }
            }

            if (isExtractingDraft) {
                Spacer(modifier = Modifier.height(8.dp))
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }
            if (!draftNote.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(draftNote!!, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            }

            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = draftFileName,
                    onValueChange = {
                        draftFileName = it
                        if (it.contains(".")) {
                            draftExtension = it.substringAfterLast(".").lowercase()
                        }
                    },
                    label = { Text("Draft Filename (e.g., Report.pdf)") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = draftExternalLink,
                onValueChange = { draftExternalLink = it },
                label = { Text("Optional GitHub / Slides Link") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = draftText,
                onValueChange = { draftText = it },
                label = { Text("Draft Text Content") },
                minLines = 3,
                maxLines = 5,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().testTag("draft_text_input")
            )
            Spacer(modifier = Modifier.height(10.dp))
            PrimaryNavyButton(
                text = "Run Pre-Submission Audit",
                icon = Icons.Outlined.FactCheck,
                enabled = activeBrief != null && (draftText.isNotBlank() || draftFileName.isNotBlank()),
                onClick = {
                    activeBrief?.let { brief ->
                        val ext = draftFileName.substringAfterLast('.', draftExtension).lowercase()
                        onAuditComputed(
                            AssignmentAnalyzerService.auditDraft(
                                brief = brief,
                                draftFileName = draftFileName.ifBlank { "My_Draft.$ext" },
                                draftExtension = ext,
                                draftText = draftText,
                                externalLink = draftExternalLink,
                                pdfPageCount = draftPdfPages
                            )
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                testTag = "run_precheck_audit_button"
            )

            // Pre-Submission Audit Report
            if (auditReport != null) {
                Spacer(modifier = Modifier.height(14.dp))
                HorizontalDivider(color = SurfaceMuted)
                Spacer(modifier = Modifier.height(12.dp))

                val (scoreBg, scoreFg) = when {
                    auditReport.readinessScore >= 85 -> StatusSuccessBg to StatusSuccess
                    auditReport.readinessScore >= 60 -> StatusWarningBg to StatusWarning
                    else -> StatusErrorBg to StatusError
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = scoreBg,
                    border = BorderStroke(1.dp, scoreFg.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth().testTag("precheck_audit_report")
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Readiness Score", style = MaterialTheme.typography.labelMedium, color = NavyPrimary)
                                Text(auditReport.readinessLabel, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = scoreFg)
                            }
                            Text(
                                text = "${auditReport.readinessScore}%",
                                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold),
                                color = scoreFg
                            )
                        }
                        LinearProgressIndicator(
                            progress = { auditReport.readinessScore / 100f },
                            modifier = Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(50)),
                            color = scoreFg,
                            trackColor = CardWhite
                        )
                        Text(
                            text = "${auditReport.draftFileName} · ${auditReport.wordCount} words (~${auditReport.estimatedPages} pages)",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Text("Automated Checks", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = NavyPrimary)
                Spacer(modifier = Modifier.height(6.dp))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    auditReport.checks.forEach { check ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = SurfaceMuted,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = if (check.passed) Icons.Outlined.CheckCircle else Icons.Outlined.Cancel,
                                    contentDescription = if (check.passed) "Passed" else "Missing",
                                    tint = if (check.passed) StatusSuccess else StatusError,
                                    modifier = Modifier.size(18.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(check.label, style = MaterialTheme.typography.labelLarge, color = NavyPrimary)
                                    Text(check.detail, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                }
                            }
                        }
                    }
                }

                if (auditReport.corrections.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = StatusWarningBg,
                        border = BorderStroke(1.dp, StatusWarning.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                "Perbaiki Sebelum Kumpul (${auditReport.corrections.size})",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = StatusWarning
                            )
                            auditReport.corrections.forEach { fix ->
                                Text("• $fix", style = MaterialTheme.typography.bodySmall, color = NavyPrimary)
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                Button(
                    onClick = {
                        onLogDraftToVersionTracker(auditReport, draftExternalLink, "")
                        onOpenVersionTracker()
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("log_checked_draft_button")
                ) {
                    Icon(Icons.Outlined.History, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Log Checked Draft to Version Tracker (V${state.nextVersionNumber} · ${auditReport.readinessScore}%)")
                }

                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = {
                        waShareDraft = ShareService.preCheckResultMessage(
                            projectName = state.activeProject.name,
                            readinessScore = auditReport.readinessScore,
                            readinessLabel = auditReport.readinessLabel,
                            remainingFixesCount = auditReport.corrections.size
                        )
                    },
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, StatusSuccess),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("wa_share_precheck_button")
                ) {
                    Icon(Icons.Outlined.Share, contentDescription = null, tint = StatusSuccess, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Share Readiness Score to WhatsApp", color = StatusSuccess)
                }
                waShareToast?.let { note ->
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(note, style = MaterialTheme.typography.labelSmall, color = StatusSuccess)
                }
            }
        }
    }

    waShareDraft?.let { draft ->
        WhatsAppShareDialog(
            initialMessage = draft,
            contextTitle = "Share Pre-Check Readiness",
            onDismiss = { waShareDraft = null },
            onToast = { msg -> waShareToast = msg }
        )
    }
}

@Composable
private fun CriteriaCardRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    value: String
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = SurfaceMuted,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(icon, contentDescription = null, tint = ElectricBlue, modifier = Modifier.size(18.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.labelSmall, color = TextMuted)
                Text(value, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold), color = NavyPrimary)
            }
        }
    }
}
