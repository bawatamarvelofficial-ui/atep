package com.example.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID

data class SchedulePresetBlock(
    val day: String,
    val startHour: Int,
    val endHour: Int,
    val title: String
)

data class SchedulePreset(
    val label: String,
    val majorCode: String,
    val intakeYear: Int,
    val section: String,
    val blocks: List<SchedulePresetBlock>
)

data class IcsParseResult(
    val fileName: String,
    val blocks: List<ScheduleBlock>,
    val eventCount: Int,
    val warning: String? = null
)

/**
 * Pure-Kotlin timetable bridge supporting:
 * - Class Schedule Presets (privacy-safe share/copy codes & .json export/import)
 * - Native RFC 5545 .ics parsing (one-way Google Calendar snapshot, client-side only)
 * - Schedule Freshness calculations (7-day staleness threshold)
 */
object TimetableBridgeService {
    const val PRESET_PREFIX = "CAMPUSYNC-PRESET:"
    const val SAMPLE_ICS_FILENAME = "JIU_Sample_Schedule.ics"
    const val SAMPLE_PRESET_FILENAME = "IS_05_Angkatan_2025_Preset.json"
    const val STALE_THRESHOLD_MS = 7L * 24L * 60L * 60L * 1000L

    val SAMPLE_PRESET = SchedulePreset(
        label = "IS (05) · Angkatan 2025 · Section A",
        majorCode = "05",
        intakeYear = 2025,
        section = "A",
        blocks = listOf(
            SchedulePresetBlock("Mon", 8, 10, "Information Systems Fundamentals"),
            SchedulePresetBlock("Mon", 13, 15, "Database Systems Lab"),
            SchedulePresetBlock("Tue", 10, 12, "Business Process Modeling"),
            SchedulePresetBlock("Wed", 9, 11, "UI/UX Engineering Studio"),
            SchedulePresetBlock("Thu", 13, 15, "System Analysis & Design"),
            SchedulePresetBlock("Fri", 8, 10, "IT Project Management")
        )
    )

    val SAMPLE_ICS_CONTENT = """
        BEGIN:VCALENDAR
        VERSION:2.0
        PRODID:-//Jakarta International University//CAMPUSYNC Sample//EN
        CALSCALE:GREGORIAN
        METHOD:PUBLISH
        BEGIN:VEVENT
        UID:jiu-is-101@jiu.ac.id
        SUMMARY:IS Fundamentals Lecture
        DTSTART:20261221T080000
        DTEND:20261221T100000
        RRULE:FREQ=WEEKLY;BYDAY=MO
        LOCATION:Main Building 211
        END:VEVENT
        BEGIN:VEVENT
        UID:jiu-db-202@jiu.ac.id
        SUMMARY:Database Design & SQL
        DTSTART:20261222T100000
        DTEND:20261222T120000
        RRULE:FREQ=WEEKLY;BYDAY=TU,TH
        LOCATION:Union Building 201
        END:VEVENT
        BEGIN:VEVENT
        UID:jiu-ux-303@jiu.ac.id
        SUMMARY:HCI & Prototyping
        DTSTART:20261223T090000
        DTEND:20261223T110000
        RRULE:FREQ=WEEKLY;BYDAY=WE
        LOCATION:Union Building 202
        END:VEVENT
        BEGIN:VEVENT
        UID:jiu-pm-404@jiu.ac.id
        SUMMARY:Agile Project Studio
        DTSTART:20261225T130000
        DTEND:20261225T150000
        RRULE:FREQ=WEEKLY;BYDAY=FR
        LOCATION:Union Building 205
        END:VEVENT
        END:VCALENDAR
    """.trimIndent() + "\n"

    fun exportPresetJson(
        label: String,
        majorCode: String,
        intakeYear: Int,
        section: String,
        baseBlocks: List<ScheduleBlock>
    ): String {
        val cleanBlocks = baseBlocks.filterNot { it.isSelfStudy }
        val root = JSONObject().apply {
            put("type", "campusync_schedule_preset")
            put("version", 1)
            put("label", label.trim().ifBlank { "JIU Preset · $majorCode · $intakeYear" })
            put("majorCode", majorCode)
            put("intakeYear", intakeYear)
            put("section", section.ifBlank { "A" })
            put("blocks", JSONArray().apply {
                cleanBlocks.forEach { b ->
                    put(JSONObject().apply {
                        put("day", b.day)
                        put("startHour", b.startHour)
                        put("endHour", b.endHour)
                        put("title", b.title)
                    })
                }
            })
        }
        return root.toString(2)
    }

    fun encodePresetCode(json: String): String {
        val compact = runCatching { JSONObject(json).toString() }.getOrDefault(json)
        val encoded = Base64.encodeToString(compact.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
        return "$PRESET_PREFIX$encoded"
    }

    fun decodePreset(rawInput: String): SchedulePreset? {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return null
        val jsonText = if (trimmed.startsWith(PRESET_PREFIX, ignoreCase = true)) {
            val payload = trimmed.substring(PRESET_PREFIX.length).trim()
            runCatching {
                String(Base64.decode(payload, Base64.DEFAULT), Charsets.UTF_8)
            }.getOrNull() ?: return null
        } else {
            trimmed
        }

        return runCatching {
            val obj = JSONObject(jsonText)
            val blocksArr = obj.optJSONArray("blocks") ?: return null
            val blocks = buildList {
                for (i in 0 until blocksArr.length()) {
                    val b = blocksArr.getJSONObject(i)
                    val day = b.optString("day", "").trim()
                    if (day !in SeedData.daysOfWeek) continue
                    val start = b.optInt("startHour", 8).coerceIn(8, 19)
                    val end = maxOf(start + 1, b.optInt("endHour", start + 2)).coerceIn(9, 20)
                    val title = b.optString("title", "Class").trim().ifBlank { "Class" }
                    add(SchedulePresetBlock(day, start, end, title))
                }
            }
            if (blocks.isEmpty()) return null
            SchedulePreset(
                label = obj.optString("label", "Shared Class Preset").trim(),
                majorCode = obj.optString("majorCode", "05").trim(),
                intakeYear = obj.optInt("intakeYear", 2025),
                section = obj.optString("section", "A").trim(),
                blocks = blocks
            )
        }.getOrNull()
    }

    fun readTextFromUri(context: Context, uri: Uri): Pair<String, String>? {
        return runCatching {
            val name = queryDisplayName(context, uri) ?: "imported_file"
            val text = context.contentResolver.openInputStream(uri)?.use { stream ->
                BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).readText()
            } ?: return null
            name to text
        }.getOrNull()
    }

    private fun queryDisplayName(context: Context, uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        }.getOrNull()
    }

    /**
     * Parses RFC 5545 .ics calendar snapshots (VEVENT: SUMMARY, DTSTART, DTEND, RRULE BYDAY).
     * Purely local — no Google OAuth or network calls.
     */
    fun parseIcs(fileName: String, rawIcs: String, memberName: String): IcsParseResult {
        val unfolded = unfoldIcsLines(rawIcs)
        val parsedBlocks = mutableListOf<ScheduleBlock>()
        var inEvent = false
        var eventCount = 0

        var summary = ""
        var dtStartRaw = ""
        var dtEndRaw = ""
        var rruleRaw = ""

        val flushEvent = {
            if (dtStartRaw.isNotBlank()) {
                val startParsed = parseIcsDateTime(dtStartRaw)
                val endParsed = if (dtEndRaw.isNotBlank()) parseIcsDateTime(dtEndRaw) else null
                if (startParsed != null && !startParsed.isDateOnly) {
                    val startHour = startParsed.hour.coerceIn(8, 19)
                    val endHour = if (endParsed != null && !endParsed.isDateOnly) {
                        maxOf(startHour + 1, if (endParsed.minute > 0) endParsed.hour + 1 else endParsed.hour).coerceIn(9, 20)
                    } else {
                        (startHour + 2).coerceIn(9, 20)
                    }
                    val days = parseRruleDays(rruleRaw).ifEmpty { listOfNotNull(startParsed.dayShort) }
                    val cleanTitle = unescapeIcsText(summary).ifBlank { "Calendar Class" }
                    days.filter { it in SeedData.daysOfWeek }.distinct().forEach { day ->
                        val duplicate = parsedBlocks.any {
                            it.day == day && it.startHour == startHour && it.endHour == endHour && it.title == cleanTitle
                        }
                        if (!duplicate) {
                            parsedBlocks.add(
                                ScheduleBlock(
                                    id = "ics-${UUID.randomUUID().toString().take(6)}",
                                    memberName = memberName,
                                    day = day,
                                    startHour = startHour,
                                    endHour = endHour,
                                    title = cleanTitle,
                                    isSelfStudy = false
                                )
                            )
                        }
                    }
                    if (days.isNotEmpty()) eventCount++
                }
            }
        }

        for (line in unfolded) {
            when {
                line.equals("BEGIN:VEVENT", ignoreCase = true) -> {
                    inEvent = true
                    summary = ""
                    dtStartRaw = ""
                    dtEndRaw = ""
                    rruleRaw = ""
                }
                line.equals("END:VEVENT", ignoreCase = true) -> {
                    if (inEvent) flushEvent()
                    inEvent = false
                }
                inEvent -> {
                    val colonIdx = line.indexOf(':')
                    if (colonIdx <= 0) continue
                    val key = line.substring(0, colonIdx).uppercase(Locale.US)
                    val value = line.substring(colonIdx + 1).trim()
                    when {
                        key == "SUMMARY" || key.startsWith("SUMMARY;") -> summary = value
                        key == "DTSTART" || key.startsWith("DTSTART;") -> dtStartRaw = "$key:$value"
                        key == "DTEND" || key.startsWith("DTEND;") -> dtEndRaw = "$key:$value"
                        key == "RRULE" || key.startsWith("RRULE;") -> rruleRaw = value
                    }
                }
            }
        }

        val warning = when {
            !rawIcs.contains("BEGIN:VCALENDAR", ignoreCase = true) ->
                "File does not look like a standard .ics calendar snapshot."
            parsedBlocks.isEmpty() ->
                "No Mon–Fri timed class events found in this .ics file."
            else -> null
        }

        return IcsParseResult(
            fileName = fileName,
            blocks = parsedBlocks.sortedWith(compareBy({ SeedData.daysOfWeek.indexOf(it.day) }, { it.startHour })),
            eventCount = eventCount,
            warning = warning
        )
    }

    private fun unfoldIcsLines(raw: String): List<String> {
        val rawLines = raw.replace("\r\n", "\n").replace("\r", "\n").split("\n")
        val result = mutableListOf<String>()
        for (line in rawLines) {
            if ((line.startsWith(" ") || line.startsWith("\t")) && result.isNotEmpty()) {
                result[result.lastIndex] = result.last() + line.substring(1)
            } else if (line.isNotBlank()) {
                result.add(line)
            }
        }
        return result
    }

    private data class ParsedIcsTime(
        val hour: Int,
        val minute: Int,
        val dayShort: String?,
        val isDateOnly: Boolean
    )

    private fun parseIcsDateTime(keyAndVal: String): ParsedIcsTime? {
        val colonIdx = keyAndVal.indexOf(':')
        if (colonIdx <= 0) return null
        val key = keyAndVal.substring(0, colonIdx)
        val value = keyAndVal.substring(colonIdx + 1).trim()
        if (key.contains("VALUE=DATE", ignoreCase = true) && !value.contains('T')) {
            return ParsedIcsTime(0, 0, null, isDateOnly = true)
        }
        val match = Regex("""^(\d{4})(\d{2})(\d{2})T(\d{2})(\d{2})""").find(value) ?: return null
        val year = match.groupValues[1].toInt()
        val month = match.groupValues[2].toInt() - 1
        val day = match.groupValues[3].toInt()
        val hour = match.groupValues[4].toInt()
        val minute = match.groupValues[5].toInt()
        val cal = Calendar.getInstance().apply {
            set(year, month, day, hour, minute, 0)
        }
        val dayShort = when (cal.get(Calendar.DAY_OF_WEEK)) {
            Calendar.MONDAY -> "Mon"
            Calendar.TUESDAY -> "Tue"
            Calendar.WEDNESDAY -> "Wed"
            Calendar.THURSDAY -> "Thu"
            Calendar.FRIDAY -> "Fri"
            else -> null
        }
        return ParsedIcsTime(hour, minute, dayShort, isDateOnly = false)
    }

    private fun parseRruleDays(rrule: String): List<String> {
        if (rrule.isBlank()) return emptyList()
        val match = Regex("""BYDAY=([A-Z,]+)""", RegexOption.IGNORE_CASE).find(rrule) ?: return emptyList()
        return match.groupValues[1]
            .uppercase(Locale.US)
            .split(",")
            .mapNotNull { token ->
                when (token.takeLast(2)) {
                    "MO" -> "Mon"
                    "TU" -> "Tue"
                    "WE" -> "Wed"
                    "TH" -> "Thu"
                    "FR" -> "Fri"
                    else -> null
                }
            }
    }

    private fun unescapeIcsText(value: String): String {
        return value
            .replace("\\n", " ")
            .replace("\\,", ",")
            .replace("\\;", ";")
            .replace("\\\\", "\\")
            .trim()
    }

    fun isStale(lastConfirmedEpochMs: Long?, nowEpochMs: Long): Boolean {
        if (lastConfirmedEpochMs == null || lastConfirmedEpochMs <= 0L) return true
        return (nowEpochMs - lastConfirmedEpochMs) >= STALE_THRESHOLD_MS
    }

    fun formatFreshnessLabel(lastConfirmedEpochMs: Long?, nowEpochMs: Long): String {
        if (lastConfirmedEpochMs == null || lastConfirmedEpochMs <= 0L) {
            return "Unconfirmed (7+ days ago)"
        }
        val diffMs = (nowEpochMs - lastConfirmedEpochMs).coerceAtLeast(0L)
        if (diffMs >= STALE_THRESHOLD_MS) {
            return "Unconfirmed (7+ days ago)"
        }
        val days = diffMs / (24L * 60L * 60L * 1000L)
        val timeText = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(lastConfirmedEpochMs))
        return when {
            days == 0L -> "Updated: Today, $timeText WIB"
            days == 1L -> "Updated: Yesterday, $timeText WIB"
            else -> "Updated: ${days}d ago"
        }
    }

    fun formatImportTimestamp(epochMs: Long = System.currentTimeMillis()): String {
        return SimpleDateFormat("dd MMM yyyy, HH:mm 'WIB'", Locale.getDefault()).format(Date(epochMs))
    }

    fun defaultConfirmedMap(nowEpochMs: Long = System.currentTimeMillis()): Map<String, Long> {
        val twoDaysAgo = nowEpochMs - (2L * 24L * 60L * 60L * 1000L)
        val nineDaysAgo = nowEpochMs - (9L * 24L * 60L * 60L * 1000L)
        return mapOf(
            "Laura" to nowEpochMs,
            "Nata" to twoDaysAgo,
            "Marvel" to nineDaysAgo
        )
    }
}
