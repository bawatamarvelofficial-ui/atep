package com.example.ui.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.*
import com.example.ui.theme.*

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TimetableInputDialog(
    state: CampusSyncUiState,
    onToggleManualSlot: (day: String, startHour: Int, endHour: Int) -> Unit,
    onApplyPreset: (SchedulePreset) -> Unit,
    onImportIcs: (fileName: String, rawIcs: String) -> Unit,
    onToast: (String, Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var activeOption by remember { mutableStateOf(0) } // 0 = Manual, 1 = Preset, 2 = .ics
    var manualDay by remember { mutableStateOf("Mon") }

    // Option B state
    var presetInput by remember { mutableStateOf("") }
    var exportedPresetCode by remember { mutableStateOf<String?>(null) }
    var exportedPresetJson by remember { mutableStateOf<String?>(null) }
    val defaultPresetLabel = "${state.user.majorBadge} · Angkatan ${state.user.intakeYear} · Section A"

    // Option C state
    var icsStatusNote by remember { mutableStateOf<String?>(null) }

    val myBaseBlocks = remember(state.schedules, state.user.fullName) {
        state.schedules.filter {
            it.memberName.equals(state.user.fullName, ignoreCase = true) && !it.isSelfStudy
        }
    }

    // SAF launchers (zero broad storage permissions)
    val savePresetJsonLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            val json = exportedPresetJson ?: TimetableBridgeService.exportPresetJson(
                label = defaultPresetLabel,
                majorCode = state.user.majorCode,
                intakeYear = state.user.intakeYear,
                section = "A",
                baseBlocks = myBaseBlocks
            )
            val saved = runCatching {
                context.contentResolver.openOutputStream(uri)?.use { it.write(json.toByteArray(Charsets.UTF_8)) }
            }.isSuccess
            if (saved) onToast("Saved Class Schedule Preset (.json)", false)
            else onToast("Could not save .json file", true)
        }
    }

    val openPresetJsonLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val file = TimetableBridgeService.readTextFromUri(context, uri)
            val parsed = file?.second?.let { TimetableBridgeService.decodePreset(it) }
            if (parsed != null) {
                onApplyPreset(parsed)
                onDismiss()
            } else {
                onToast("Invalid Class Schedule Preset .json file", true)
            }
        }
    }

    val saveSampleIcsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/calendar")
    ) { uri ->
        if (uri != null) {
            val ok = runCatching {
                context.contentResolver.openOutputStream(uri)?.use {
                    it.write(TimetableBridgeService.SAMPLE_ICS_CONTENT.toByteArray(Charsets.UTF_8))
                }
            }.isSuccess
            if (ok) {
                icsStatusNote = "Saved ${TimetableBridgeService.SAMPLE_ICS_FILENAME}. Re-upload it above to verify .ics parsing!"
                onToast("Sample .ics schedule saved", false)
            } else {
                onToast("Could not save sample .ics file", true)
            }
        }
    }

    val openIcsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val file = TimetableBridgeService.readTextFromUri(context, uri)
            if (file != null) {
                val (name, content) = file
                val check = TimetableBridgeService.parseIcs(name, content, state.user.fullName)
                if (check.blocks.isNotEmpty()) {
                    onImportIcs(name, content)
                    icsStatusNote = "Imported ${check.blocks.size} class blocks from $name."
                    onDismiss()
                } else {
                    icsStatusNote = check.warning ?: "No valid Mon–Fri classes found in $name."
                    onToast(icsStatusNote!!, true)
                }
            } else {
                onToast("Unable to read selected .ics file", true)
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Timetable Input Options", color = NavyPrimary)
                Text(
                    "Choose the privacy-safe habit that fits you best.",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // 3-Option Selector Tabs
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        Triple(0, "A. Manual", "timetable_opt_manual"),
                        Triple(1, "B. Preset", "timetable_opt_preset"),
                        Triple(2, "C. .ics File", "timetable_opt_ics")
                    ).forEach { (idx, label, tag) ->
                        val selected = activeOption == idx
                        Surface(
                            onClick = { activeOption = idx },
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) NavyPrimary else SurfaceMuted,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag(tag)
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 4.dp)) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = if (selected) Color.White else TextSecondary,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                when (activeOption) {
                    // Option A: Manual Tap-to-Mark
                    0 -> {
                        Text(
                            "Default for non-Google Calendar users: tap any block to toggle Busy vs. Available for ${state.user.fullName}.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            SeedData.daysOfWeek.forEach { d ->
                                FilterChip(
                                    selected = manualDay == d,
                                    onClick = { manualDay = d },
                                    label = { Text(d) },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                )
                            }
                        }
                        val slotOptions = remember {
                            SeedData.campusTimeBlocks.filterNot { it.isSoftBlock }
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            slotOptions.forEach { blk ->
                                val isBusy = myBaseBlocks.any {
                                    it.day == manualDay &&
                                        (it.startHour * 60) < blk.endMinutes &&
                                        (it.endHour * 60) > blk.startMinutes
                                }
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (isBusy) StatusWarningBg else CyanSoft,
                                    border = BorderStroke(1.dp, if (isBusy) StatusWarning.copy(alpha = 0.5f) else CyanAccent),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .clickable {
                                            onToggleManualSlot(manualDay, blk.startHour, blk.endHour)
                                        }
                                        .testTag("manual_slot_${manualDay}_${blk.id}")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "${blk.label} WIB",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = NavyPrimary
                                        )
                                        StatusBadge(
                                            text = if (isBusy) "Busy (Tap to Free)" else "Available",
                                            backgroundColor = if (isBusy) StatusWarning else CardWhite,
                                            textColor = if (isBusy) Color.White else CyanDeepText
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Option B: Class Schedule Preset
                    1 -> {
                        Text(
                            "Share or apply your base weekly routine without Google Calendar. Personal exceptions & private notes are excluded.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                        StatusBadge(
                            text = "Label: $defaultPresetLabel",
                            backgroundColor = ElectricBlueSoft,
                            textColor = ElectricBlue,
                            icon = Icons.Outlined.School
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    val json = TimetableBridgeService.exportPresetJson(
                                        label = defaultPresetLabel,
                                        majorCode = state.user.majorCode,
                                        intakeYear = state.user.intakeYear,
                                        section = "A",
                                        baseBlocks = myBaseBlocks
                                    )
                                    val code = TimetableBridgeService.encodePresetCode(json)
                                    exportedPresetJson = json
                                    exportedPresetCode = code
                                    clipboard.setText(AnnotatedString(code))
                                    onToast("Preset Code copied to clipboard", false)
                                },
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, ElectricBlue),
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("share_preset_code_button")
                            ) {
                                Icon(Icons.Outlined.Share, contentDescription = null, tint = ElectricBlue, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Share Code", color = ElectricBlue, maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = {
                                    val json = TimetableBridgeService.exportPresetJson(
                                        label = defaultPresetLabel,
                                        majorCode = state.user.majorCode,
                                        intakeYear = state.user.intakeYear,
                                        section = "A",
                                        baseBlocks = myBaseBlocks
                                    )
                                    exportedPresetJson = json
                                    savePresetJsonLauncher.launch(TimetableBridgeService.SAMPLE_PRESET_FILENAME)
                                },
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, BorderLight),
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("save_preset_json_button")
                            ) {
                                Icon(Icons.Outlined.Download, contentDescription = null, tint = NavyPrimary, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Save .json", color = NavyPrimary, maxLines = 1)
                            }
                        }

                        if (exportedPresetCode != null) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = StatusSuccessBg,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "Copied: ${exportedPresetCode!!.take(42)}…",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = StatusSuccess,
                                    modifier = Modifier.padding(8.dp)
                                )
                            }
                        }

                        HorizontalDivider(color = SurfaceMuted)

                        OutlinedTextField(
                            value = presetInput,
                            onValueChange = { presetInput = it },
                            label = { Text("Paste Preset Code or .json") },
                            placeholder = { Text("CAMPUSYNC-PRESET:…") },
                            minLines = 2,
                            maxLines = 4,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth().testTag("preset_code_input")
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    val decoded = TimetableBridgeService.decodePreset(presetInput)
                                    if (decoded != null) {
                                        onApplyPreset(decoded)
                                        onDismiss()
                                    } else {
                                        onToast("Paste a valid Preset Code or JSON first", true)
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("apply_preset_button")
                            ) {
                                Text("Apply Preset", maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = { openPresetJsonLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, BorderLight),
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text(".json", color = NavyPrimary)
                            }
                        }
                        OutlinedButton(
                            onClick = {
                                onApplyPreset(TimetableBridgeService.SAMPLE_PRESET)
                                onDismiss()
                            },
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, CyanAccent),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("load_sample_preset_button")
                        ) {
                            Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = CyanDeepText, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Sample: IS 05 · Angkatan 2025", color = CyanDeepText, maxLines = 1)
                        }
                    }

                    // Option C: Native .ics Import
                    else -> {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = StatusWarningBg,
                            border = BorderStroke(1.dp, StatusWarning.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth().testTag("ics_one_way_notice")
                        ) {
                            Text(
                                text = "One-way snapshot only — new changes added later in Google Calendar will not sync automatically. Re-upload an updated .ics anytime to refresh your base schedule.",
                                style = MaterialTheme.typography.labelSmall,
                                color = NavyPrimary,
                                modifier = Modifier.padding(10.dp)
                            )
                        }

                        if (state.lastIcsImportLabel != null) {
                            StatusBadge(
                                text = "Last imported: ${state.lastIcsImportLabel} (${state.lastIcsImportFileName ?: "schedule.ics"})",
                                backgroundColor = StatusSuccessBg,
                                textColor = StatusSuccess,
                                icon = Icons.Outlined.History
                            )
                        }

                        Button(
                            onClick = {
                                openIcsLauncher.launch(arrayOf("text/calendar", "text/plain", "*/*"))
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("upload_ics_button")
                        ) {
                            Icon(Icons.Outlined.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                if (state.lastIcsImportLabel != null) "Re-Import / Overwrite .ics" else "Upload .ics Calendar File",
                                maxLines = 1
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                saveSampleIcsLauncher.launch(TimetableBridgeService.SAMPLE_ICS_FILENAME)
                            },
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, NavyPrimary),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("download_sample_ics_button")
                        ) {
                            Icon(Icons.Outlined.Download, contentDescription = null, tint = NavyPrimary, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Download Sample JIU Schedule (.ics)", color = NavyPrimary, maxLines = 1)
                        }

                        OutlinedButton(
                            onClick = {
                                onImportIcs(
                                    TimetableBridgeService.SAMPLE_ICS_FILENAME,
                                    TimetableBridgeService.SAMPLE_ICS_CONTENT
                                )
                                onDismiss()
                            },
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, CyanAccent),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("test_parse_sample_ics_button")
                        ) {
                            Icon(Icons.Outlined.PlayArrow, contentDescription = null, tint = CyanDeepText, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Parse Sample .ics Immediately", color = CyanDeepText, maxLines = 1)
                        }

                        icsStatusNote?.let { note ->
                            Text(note, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Done", color = NavyPrimary)
            }
        }
    )
}
