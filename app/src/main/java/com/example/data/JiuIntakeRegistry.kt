package com.example.data

import org.json.JSONArray

enum class IntakeStatus(val label: String) {
    ACTIVE("Active"),
    GRADUATED("Graduated"),
    UPCOMING("Upcoming")
}

data class IntakeYearRecord(
    val year: Int,
    val status: IntakeStatus = IntakeStatus.ACTIVE,
    val label: String = ""
) {
    val shortCode: String
        get() = "'${year.toString().takeLast(2)}"

    val angkatanLabel: String
        get() = "Angkatan $year"

    val displayLabel: String
        get() = if (label.isNotBlank()) "$year · $label" else angkatanLabel
}

data class RegisteredStudent(
    val nim: String,
    val fullName: String,
    val majorCode: String,
    val intakeYear: Int,
    val email: String = "",
    val notes: String = ""
) {
    val major: JiuMajor
        get() = JiuMajorRegistry.findByCode(majorCode) ?: JiuMajorRegistry.defaultIsMajor

    val shortBatchBadge: String
        get() = "'${intakeYear.toString().takeLast(2)}"

    val majorAndBatchBadge: String
        get() = "${major.shortCode} – ${major.code} · $shortBatchBadge"
}

data class NimParseResult(
    val major: JiuMajor?,
    val intakeYear: Int?,
    val matchedIntake: IntakeYearRecord?,
    val isYearRegistered: Boolean
) {
    val summaryLabel: String?
        get() = when {
            major != null && intakeYear != null ->
                "Detected: ${major.name} (${major.code}) · Angkatan $intakeYear"
            major != null ->
                "Detected: ${major.name} (${major.code})"
            intakeYear != null ->
                "Detected: Angkatan $intakeYear"
            else -> null
        }
}

/**
 * Centralized JIU Student Batch / Intake Year (Angkatan) Registry & Smart NIM Parser.
 * Supports NIM format: [MM][YYYY][NNN] (e.g., 052024001, 052025001, 052026012).
 */
object JiuIntakeRegistry {
    const val CURRENT_REFERENCE_YEAR = 2026

    fun parseNim(nim: String, registeredYears: List<IntakeYearRecord>): NimParseResult {
        val digits = nim.trim().filter { it.isDigit() }
        val major = if (digits.length >= 2) JiuMajorRegistry.findByCode(digits.take(2)) else null

        var parsedYear: Int? = null
        var matchedRecord: IntakeYearRecord? = null
        if (digits.length >= 6) {
            val yearCandidate = digits.substring(2, 6).toIntOrNull()
            if (yearCandidate != null && yearCandidate in 2000..2099) {
                val found = registeredYears.firstOrNull { it.year == yearCandidate }
                if (found != null) {
                    parsedYear = found.year
                    matchedRecord = found
                } else {
                    parsedYear = yearCandidate
                }
            }
        }
        return NimParseResult(
            major = major,
            intakeYear = parsedYear,
            matchedIntake = matchedRecord,
            isYearRegistered = matchedRecord != null
        )
    }

    fun academicStanding(intakeYear: Int, currentYear: Int = CURRENT_REFERENCE_YEAR): String {
        val diff = currentYear - intakeYear
        return when {
            diff < 0 -> "Incoming (Starts $intakeYear)"
            diff == 0 -> "Year 1 / Freshman"
            diff == 1 -> "Year 2 / Sophomore"
            diff == 2 -> "Year 3 / Senior-Track"
            diff == 3 -> "Year 4 / Final Year"
            else -> "Year ${diff + 1} / Senior-Grad"
        }
    }

    fun shortBadge(year: Int): String = "'${year.toString().takeLast(2)}"

    fun exportStudentsCsv(students: List<RegisteredStudent>): String {
        val header = "nim,fullName,majorCode,intakeYear,email,notes"
        val rows = students.sortedBy { it.nim }.map { s ->
            val safeName = s.fullName.replace(",", " ")
            val safeNotes = s.notes.replace(",", " ")
            "${s.nim},$safeName,${s.majorCode},${s.intakeYear},${s.email},$safeNotes"
        }
        return (listOf(header) + rows).joinToString("\n")
    }

    /**
     * Parses bulk student records from either JSON array or CSV lines:
     * CSV format: nim,fullName,majorCode,intakeYear,email,notes (header row optional)
     * JSON format: [{"nim":"052026015","fullName":"Dina","majorCode":"05","intakeYear":2026}]
     */
    fun parseBulkStudents(raw: String, registeredYears: List<IntakeYearRecord>): List<RegisteredStudent> {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return emptyList()

        if (trimmed.startsWith("[")) {
            return runCatching {
                val arr = JSONArray(trimmed)
                buildList {
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        val nim = o.optString("nim", o.optString("studentId", "")).trim().filter { it.isDigit() }
                        val name = o.optString("fullName", o.optString("name", "")).trim()
                        if (nim.length < 4 || name.isBlank()) continue
                        val parsed = parseNim(nim, registeredYears)
                        val majorCode = o.optString("majorCode", "").trim().ifBlank { parsed.major?.code ?: "05" }
                        val year = o.optInt("intakeYear", parsed.intakeYear ?: 2025)
                        val email = o.optString("email", "").trim().ifBlank {
                            val short = (JiuMajorRegistry.findByCode(majorCode)?.shortCode ?: "IS").lowercase()
                            "${name.lowercase().replace(" ", ".")}.$short@jiu.ac.id"
                        }
                        val notes = o.optString("notes", "").trim()
                        add(
                            RegisteredStudent(
                                nim = nim,
                                fullName = name,
                                majorCode = majorCode,
                                intakeYear = year,
                                email = email,
                                notes = notes
                            )
                        )
                    }
                }
            }.getOrDefault(emptyList())
        }

        val lines = trimmed.lines().map { it.trim() }.filter { it.isNotBlank() }
        return buildList {
            lines.forEachIndexed { idx, line ->
                if (idx == 0 && line.lowercase().contains("nim") && line.lowercase().contains("name")) {
                    return@forEachIndexed
                }
                val parts = line.split(",").map { it.trim().removeSurrounding("\"") }
                if (parts.size < 2) return@forEachIndexed
                val nim = parts[0].filter { it.isDigit() }
                val name = parts[1]
                if (nim.length < 4 || name.isBlank()) return@forEachIndexed
                val parsed = parseNim(nim, registeredYears)
                val majorCode = parts.getOrNull(2)?.takeIf { JiuMajorRegistry.findByCode(it) != null }
                    ?: parsed.major?.code
                    ?: "05"
                val intakeYear = parts.getOrNull(3)?.toIntOrNull()
                    ?: parsed.intakeYear
                    ?: 2025
                val email = parts.getOrNull(4)?.takeIf { it.contains("@") } ?: run {
                    val short = (JiuMajorRegistry.findByCode(majorCode)?.shortCode ?: "IS").lowercase()
                    "${name.lowercase().replace(" ", ".")}.$short@jiu.ac.id"
                }
                val notes = parts.getOrNull(5) ?: ""
                add(
                    RegisteredStudent(
                        nim = nim,
                        fullName = name,
                        majorCode = majorCode,
                        intakeYear = intakeYear,
                        email = email,
                        notes = notes
                    )
                )
            }
        }
    }
}
