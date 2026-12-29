package com.example.data

import android.content.Context
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.provider.OpenableColumns
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.zip.InflaterInputStream
import java.util.zip.ZipInputStream

data class AssignmentCriteria(
    val requiredFormats: List<String> = emptyList(),
    val maxPages: Int? = null,
    val minWords: Int? = null,
    val maxWords: Int? = null,
    val deadline: String? = null,
    val fileNamingPattern: String? = null,
    val requiredSections: List<String> = emptyList(),
    val customRules: List<String> = emptyList()
) {
    val requiresGithub: Boolean
        get() = requiredFormats.any { it.contains("GitHub", ignoreCase = true) } ||
            requiredSections.any { it.contains("GitHub", ignoreCase = true) } ||
            customRules.any { it.contains("GitHub", ignoreCase = true) }
}

data class AssignmentBrief(
    val id: String,
    val projectId: String,
    val fileName: String,
    val fileExtension: String,
    val rawText: String,
    val uploadedAt: String,
    val criteria: AssignmentCriteria,
    val pdfPageCount: Int? = null,
    val isScannedFallback: Boolean = false
)

data class BriefAnswerResult(
    val answer: String,
    val quotedSnippet: String,
    val sourceFileName: String,
    val categoryLabel: String
)

data class AuditCheckItem(
    val label: String,
    val passed: Boolean,
    val detail: String,
    val fixSuggestion: String? = null
)

data class PreSubmissionAuditReport(
    val draftFileName: String,
    val draftExtension: String,
    val wordCount: Int,
    val estimatedPages: Int,
    val readinessScore: Int,
    val checks: List<AuditCheckItem>,
    val corrections: List<String>,
    val auditedAt: String
) {
    val readinessLabel: String
        get() = when {
            readinessScore >= 85 -> "Ready for Google Classroom"
            readinessScore >= 60 -> "Needs Minor Fixes"
            else -> "Missing Critical Criteria"
        }
}

data class ExtractedFileContent(
    val fileName: String,
    val extension: String,
    val text: String,
    val pdfPageCount: Int? = null,
    val isScannedFallback: Boolean = false,
    val note: String? = null
)

/**
 * Local Assignment Brief Analyzer, Personal Assignment Q&A & Pre-Submission Auditor.
 * Runs 100% locally via smart Indonesian–English rule/keyword matching by default.
 */
object AssignmentAnalyzerService {
    // Optional LLM upgrade placeholder (leave blank for 100% local rule/keyword engine)
    const val AI_API_KEY: String = ""

    const val NOT_FOUND_GUARD_MESSAGE =
        "Not mentioned in your uploaded assignment file. Please confirm with your lecturer."

    const val SAMPLE_BRIEF_FILENAME = "JIU_SVC_Assignment_Brief.txt"
    val SAMPLE_BRIEF_TEXT = """
        JAKARTA INTERNATIONAL UNIVERSITY (JIU) — INFORMATION SYSTEMS (05)
        Student Vacation Challenge & Final Group Assignment Brief

        1. Required File Format & Submission:
        Submit your final report strictly in PDF format (.pdf) along with a public GitHub repository link and presentation Slides (PPTX/PDF) via Google Classroom.

        2. Page & Word Limits:
        Maximum 15 pages (excluding references and appendix). Minimum 1000 words recommended for the analytical report.

        3. Deadline / Tenggat Pengumpulan:
        Friday, 22 January 2027 at 23:59 WIB (Late submissions receive a 10% deduction per 24 hours).

        4. File Naming Convention:
        Use exact naming format: [SVC - Team Name] - Title.pdf

        5. Required Sections / Bagian Wajib:
        - Cover Page (Title, Team Name, NIM & Angkatan)
        - Background & Problem Statement
        - Proposed Solution & Architecture
        - Results & Evidence (Screenshots / Survey Data)
        - GitHub Repository URL & README.md
        - Conclusion
        - References & Citations (APA 7th Edition, Turnitin < 20%)
    """.trimIndent()

    const val SAMPLE_WEAK_DRAFT_FILENAME = "Draft_Report_Group4.docx"
    val SAMPLE_WEAK_DRAFT_TEXT = """
        CAMPUSYNC Final Project Draft

        Cover
        Team: Laura, Nata, Marvel
        Jakarta International University (JIU)

        Background & Problem
        Students at JIU often struggle to find empty study rooms across Union Building and Main Building and coordinate group project deadlines across WhatsApp chats.

        Proposed Solution
        We built CAMPUSYNC, a unified academic ecosystem connecting FAQ Hub, Timetable Matcher, Smart Classroom Finder, and Version Tracker in one app.

        Conclusion
        CAMPUSYNC streamlines group collaboration and improves room utilization at JIU.
    """.trimIndent()

    fun extractFromUri(context: Context, uri: Uri): ExtractedFileContent {
        val fileName = resolveFileName(context, uri)
        val ext = fileName.substringAfterLast('.', "txt").lowercase(Locale.ROOT)
        val bytes = try {
            context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: ByteArray(0)
        } catch (_: Exception) {
            ByteArray(0)
        }

        return when (ext) {
            "txt", "md" -> {
                val text = String(bytes, Charsets.UTF_8).trim()
                ExtractedFileContent(fileName, ext, text)
            }
            "docx" -> {
                val text = extractDocxText(bytes).trim()
                if (text.length < 15) {
                    ExtractedFileContent(
                        fileName = fileName,
                        extension = ext,
                        text = "",
                        isScannedFallback = true,
                        note = "Could not extract text from this .docx file. You can paste the text directly below."
                    )
                } else {
                    ExtractedFileContent(fileName, ext, text)
                }
            }
            "pdf" -> {
                val pageCount = readPdfPageCount(context, uri)
                val text = extractPdfTextHeuristic(bytes).trim()
                if (text.length < 30) {
                    ExtractedFileContent(
                        fileName = fileName,
                        extension = ext,
                        text = "",
                        pdfPageCount = pageCount,
                        isScannedFallback = true,
                        note = "This PDF looks scanned or image-only${pageCount?.let { " ($it pages detected)" } ?: ""}. Please paste key instructions below for full criteria extraction."
                    )
                } else {
                    ExtractedFileContent(fileName, ext, text, pdfPageCount = pageCount)
                }
            }
            else -> {
                val text = String(bytes, Charsets.UTF_8).trim()
                ExtractedFileContent(fileName, ext, text)
            }
        }
    }

    private fun resolveFileName(context: Context, uri: Uri): String {
        return try {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx) else null
                } else null
            } ?: uri.lastPathSegment?.substringAfterLast('/') ?: "assignment_file.txt"
        } catch (_: Exception) {
            "assignment_file.txt"
        }
    }

    private fun readPdfPageCount(context: Context, uri: Uri): Int? {
        return try {
            context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                PdfRenderer(pfd).use { renderer -> renderer.pageCount }
            }
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Pure-Kotlin DOCX text extractor reading word/document.xml inside the ZIP container.
     */
    private fun extractDocxText(bytes: ByteArray): String {
        return try {
            ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    if (entry.name == "word/document.xml") {
                        val xml = zis.readBytes().toString(Charsets.UTF_8)
                        val withBreaks = xml
                            .replace(Regex("</w:p>"), "\n")
                            .replace(Regex("<w:tab[^>]*/>"), " ")
                            .replace(Regex("<w:br[^>]*/>"), "\n")
                        val plain = withBreaks
                            .replace(Regex("<[^>]+>"), "")
                            .replace("&amp;", "&")
                            .replace("&lt;", "<")
                            .replace("&gt;", ">")
                            .replace("&quot;", "\"")
                            .replace("&apos;", "'")
                            .replace(Regex("[ \\t]+"), " ")
                            .replace(Regex("\\n{3,}"), "\n\n")
                        return plain.trim()
                    }
                    entry = zis.nextEntry
                }
            }
            ""
        } catch (_: Exception) {
            ""
        }
    }

    /**
     * Lightweight pure-Kotlin PDF text stream extractor supporting plain & FlateDecode streams.
     */
    private fun extractPdfTextHeuristic(bytes: ByteArray): String {
        if (bytes.isEmpty()) return ""
        val sb = StringBuilder()
        val latin = String(bytes, Charsets.ISO_8859_1)

        // Extract literal text inside PDF streams (both uncompressed and FlateDecode)
        val streamRegex = Regex("stream\\r?\\n([\\s\\S]*?)\\r?\\nendstream")
        var matchesChecked = 0
        for (match in streamRegex.findAll(latin)) {
            if (matchesChecked++ > 60) break
            val rawStream = match.groupValues[1].toByteArray(Charsets.ISO_8859_1)
            val decoded = tryInflate(rawStream) ?: rawStream
            val chunk = String(decoded, Charsets.ISO_8859_1)
            if (chunk.contains("Tj") || chunk.contains("TJ")) {
                Regex("\\(([^()\\\\]*(?:\\\\.[^()\\\\]*)*)\\)\\s*Tj").findAll(chunk).forEach { tj ->
                    sb.append(unescapePdfString(tj.groupValues[1])).append(' ')
                }
                Regex("\\[(.*?)]\\s*TJ").findAll(chunk).forEach { arr ->
                    Regex("\\(([^()\\\\]*(?:\\\\.[^()\\\\]*)*)\\)").findAll(arr.groupValues[1]).forEach { part ->
                        sb.append(unescapePdfString(part.groupValues[1]))
                    }
                    sb.append(' ')
                }
                sb.append('\n')
            }
        }
        return sb.toString()
            .replace(Regex("[^\\x20-\\x7E\\n]"), " ")
            .replace(Regex("[ \\t]{2,}"), " ")
            .replace(Regex("\\n{3,}"), "\n\n")
            .trim()
    }

    private fun tryInflate(data: ByteArray): ByteArray? {
        return try {
            InflaterInputStream(ByteArrayInputStream(data)).use { iis ->
                val out = ByteArrayOutputStream()
                val buf = ByteArray(4096)
                var total = 0
                while (total < 200_000) {
                    val r = iis.read(buf)
                    if (r <= 0) break
                    out.write(buf, 0, r)
                    total += r
                }
                out.toByteArray()
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun unescapePdfString(s: String): String {
        return s.replace("\\n", "\n")
            .replace("\\r", " ")
            .replace("\\t", " ")
            .replace("\\(", "(")
            .replace("\\)", ")")
            .replace("\\\\", "\\")
    }

    fun analyzeBrief(
        text: String,
        fileName: String,
        fileExtension: String,
        projectId: String,
        pdfPageCount: Int? = null,
        isScannedFallback: Boolean = false
    ): AssignmentBrief {
        val lower = text.lowercase(Locale.ROOT)
        val lines = text.lines().map { it.trim() }.filter { it.isNotBlank() }

        // 1. Required File Formats
        val formats = mutableListOf<String>()
        if (Regex("\\bpdf\\b|\\.pdf").containsMatchIn(lower)) formats.add("PDF")
        if (Regex("\\bdocx\\b|\\.docx|\\bword\\b").containsMatchIn(lower)) formats.add("DOCX")
        if (Regex("\\bslides?\\b|\\bpptx\\b|\\bpowerpoint\\b|\\bpitch deck\\b|presentasi").containsMatchIn(lower)) formats.add("Slides (PPTX/PDF)")
        if (Regex("\\bgithub\\b|\\brepo(sitory)?\\b|\\bgit link\\b|repositori").containsMatchIn(lower)) formats.add("GitHub Link")

        // 2. Page / Word Limits (EN & ID)
        val maxPages = Regex("(?:max(?:imum)?|maks(?:imal)?|up to|at most|batas)\\s*[:\\-]?\\s*(\\d{1,3})\\s*(?:pages?|halaman|lembar|hal\\b)")
            .find(lower)?.groupValues?.getOrNull(1)?.toIntOrNull()
        val minWords = Regex("(?:min(?:imum)?|minimal|at least|sedikitnya)\\s*[:\\-]?\\s*(\\d{3,5})\\s*(?:words?|kata)")
            .find(lower)?.groupValues?.getOrNull(1)?.toIntOrNull()
        val maxWords = Regex("(?:max(?:imum)?|maks(?:imal)?|up to|batas)\\s*[:\\-]?\\s*(\\d{3,5})\\s*(?:words?|kata)")
            .find(lower)?.groupValues?.getOrNull(1)?.toIntOrNull()

        // 3. Deadline / Due Date (EN & ID)
        val deadlineLine = lines.firstOrNull { line ->
            val l = line.lowercase(Locale.ROOT)
            (l.contains("deadline") || l.contains("due") || l.contains("tenggat") || l.contains("batas waktu") ||
                l.contains("wib") || l.contains("23:59") || l.contains("pengumpulan")) &&
                Regex("\\d").containsMatchIn(line)
        }?.let { line ->
            if (line.length > 96) line.take(93).trimEnd() + "…" else line
        }

        // 4. File Naming Convention
        val namingPattern = Regex("\\[[^\\]]{3,45}\\][^\\n]{0,30}").find(text)?.value?.trim()
            ?: lines.firstOrNull { line ->
                val l = line.lowercase(Locale.ROOT)
                l.contains("naming") || l.contains("filename") || l.contains("nama file") || l.contains("nama berkas")
            }?.substringAfter(":")?.trim()?.takeIf { it.length >= 4 }

        // 5. Required Sections / Components (EN & ID)
        val sectionMatchers = listOf(
            "Cover Page" to listOf("cover", "sampul", "title page", "halaman judul"),
            "Background / Problem" to listOf("background", "problem", "latar belakang", "rumusan masalah"),
            "Solution / Architecture" to listOf("solution", "solusi", "architecture", "arsitektur", "proposed", "methodology", "metode"),
            "Results / Evidence" to listOf("result", "evidence", "hasil", "bukti", "screenshot", "survey", "data", "evaluation"),
            "Conclusion" to listOf("conclusion", "kesimpulan", "summary", "ringkasan"),
            "References / Citations" to listOf("reference", "citation", "bibliography", "daftar pustaka", "referensi", "apa 7", "sitasi"),
            "GitHub URL" to listOf("github", "repository", "repositori", "readme")
        )
        val detectedSections = sectionMatchers
            .filter { (_, keys) -> keys.any { lower.contains(it) } }
            .map { it.first }

        val customRules = mutableListOf<String>()
        if (lower.contains("turnitin") || lower.contains("plagiar")) {
            val pct = Regex("(\\d{1,2})\\s*%").find(lower)?.groupValues?.getOrNull(1)
            customRules.add(if (pct != null) "Turnitin similarity < $pct%" else "Originality / Turnitin check required")
        }

        val nowLabel = SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault()).format(Date())
        return AssignmentBrief(
            id = "brief-${UUID.randomUUID().toString().take(6)}",
            projectId = projectId,
            fileName = fileName,
            fileExtension = fileExtension,
            rawText = text,
            uploadedAt = nowLabel,
            criteria = AssignmentCriteria(
                requiredFormats = formats.distinct(),
                maxPages = maxPages,
                minWords = minWords,
                maxWords = maxWords,
                deadline = deadlineLine,
                fileNamingPattern = namingPattern,
                requiredSections = detectedSections,
                customRules = customRules
            ),
            pdfPageCount = pdfPageCount,
            isScannedFallback = isScannedFallback
        )
    }

    /**
     * Answers student questions strictly from the uploaded assignment brief with exact quoted snippets.
     * Returns null if not mentioned (triggering FAQ fallback or Anti-Hallucination Guard).
     */
    fun answerFromBrief(brief: AssignmentBrief, rawQuery: String): BriefAnswerResult? {
        val q = rawQuery.trim().lowercase(Locale.ROOT)
        if (q.length < 2) return null
        val c = brief.criteria
        val lines = brief.rawText.lines().map { it.trim() }.filter { it.isNotBlank() }

        fun findQuote(keywords: List<String>, fallback: String): String {
            return lines.firstOrNull { line ->
                val l = line.lowercase(Locale.ROOT)
                keywords.any { l.contains(it) }
            }?.take(140) ?: fallback
        }

        // Format intent
        if (Regex("format|file|ekstensi|pdf|docx|pptx|slide|berkas").containsMatchIn(q) &&
            !Regex("nama\\s+file|filename|naming").containsMatchIn(q)
        ) {
            if (c.requiredFormats.isNotEmpty()) {
                return BriefAnswerResult(
                    answer = "Required submission format(s): ${c.requiredFormats.joinToString(", ")}.",
                    quotedSnippet = findQuote(listOf("pdf", "docx", "format", "submit", "slides", "pptx"), c.requiredFormats.joinToString(", ")),
                    sourceFileName = brief.fileName,
                    categoryLabel = "File Format"
                )
            }
        }

        // Naming intent
        if (Regex("nama\\s+file|filename|naming|format\\s+nama|penamaan").containsMatchIn(q)) {
            if (!c.fileNamingPattern.isNullOrBlank()) {
                return BriefAnswerResult(
                    answer = "Required file naming pattern: ${c.fileNamingPattern}",
                    quotedSnippet = findQuote(listOf("naming", "filename", "nama file", "["), c.fileNamingPattern),
                    sourceFileName = brief.fileName,
                    categoryLabel = "Naming Rule"
                )
            }
        }

        // Page / Word limit intent
        if (Regex("halaman|lembar|page|pages|maksimal|max|panjang|kata|word|words|batas").containsMatchIn(q) &&
            !Regex("deadline|tenggat|kapan|waktu").containsMatchIn(q)
        ) {
            val parts = buildList {
                c.maxPages?.let { add("Maximum $it pages") }
                c.minWords?.let { add("Minimum $it words") }
                c.maxWords?.let { add("Maximum $it words") }
            }
            if (parts.isNotEmpty()) {
                return BriefAnswerResult(
                    answer = parts.joinToString(" · "),
                    quotedSnippet = findQuote(listOf("page", "halaman", "lembar", "word", "kata", "max"), parts.joinToString(" · ")),
                    sourceFileName = brief.fileName,
                    categoryLabel = "Length Limit"
                )
            }
        }

        // Deadline intent
        if (Regex("deadline|tenggat|kapan|due|tanggal|jam|waktu|telat|late|kumpul").containsMatchIn(q)) {
            if (!c.deadline.isNullOrBlank()) {
                return BriefAnswerResult(
                    answer = "Submission deadline: ${c.deadline}",
                    quotedSnippet = findQuote(listOf("deadline", "tenggat", "due", "wib", "23:59"), c.deadline),
                    sourceFileName = brief.fileName,
                    categoryLabel = "Deadline"
                )
            }
        }

        // GitHub intent
        if (Regex("github|repo|repositori|link|kode|source").containsMatchIn(q)) {
            if (c.requiresGithub) {
                return BriefAnswerResult(
                    answer = "Yes — a GitHub repository link is required for this assignment.",
                    quotedSnippet = findQuote(listOf("github", "repository", "repositori", "readme"), "GitHub repository link required"),
                    sourceFileName = brief.fileName,
                    categoryLabel = "GitHub Requirement"
                )
            }
        }

        // Required sections intent
        if (Regex("bagian|section|isi|struktur|komponen|wajib|component|daftar pustaka|referensi|cover|kesimpulan").containsMatchIn(q)) {
            if (c.requiredSections.isNotEmpty()) {
                return BriefAnswerResult(
                    answer = "Required sections: ${c.requiredSections.joinToString(", ")}.",
                    quotedSnippet = findQuote(listOf("section", "bagian", "cover", "background", "references"), c.requiredSections.joinToString(", ")),
                    sourceFileName = brief.fileName,
                    categoryLabel = "Required Sections"
                )
            }
        }

        // Custom / Turnitin rules
        if (Regex("turnitin|plagiat|similarity|kemiripan|apa").containsMatchIn(q) && c.customRules.isNotEmpty()) {
            return BriefAnswerResult(
                answer = c.customRules.joinToString(" · "),
                quotedSnippet = findQuote(listOf("turnitin", "plagiar", "apa", "similarity"), c.customRules.joinToString(" · ")),
                sourceFileName = brief.fileName,
                categoryLabel = "Originality / Rule"
            )
        }

        // Fallback keyword search directly inside raw brief text
        val tokens = FaqSearchEngine.tokenize(rawQuery)
        if (tokens.isNotEmpty()) {
            val matchedLine = lines.firstOrNull { line ->
                val l = line.lowercase(Locale.ROOT)
                tokens.count { tok -> l.contains(tok) } >= minOf(2, tokens.size)
            }
            if (matchedLine != null) {
                return BriefAnswerResult(
                    answer = "Found in your uploaded brief: $matchedLine",
                    quotedSnippet = matchedLine.take(160),
                    sourceFileName = brief.fileName,
                    categoryLabel = "Brief Excerpt"
                )
            }
        }

        return null
    }

    /**
     * Audits a student's draft file / text against the extracted assignment criteria.
     */
    fun auditDraft(
        brief: AssignmentBrief,
        draftFileName: String,
        draftExtension: String,
        draftText: String,
        externalLink: String,
        pdfPageCount: Int? = null
    ): PreSubmissionAuditReport {
        val c = brief.criteria
        val lowerText = (draftText + "\n" + externalLink).lowercase(Locale.ROOT)
        val cleanName = draftFileName.trim().ifBlank { "Untitled_Draft.$draftExtension" }
        val extLower = draftExtension.trim().lowercase(Locale.ROOT).removePrefix(".")
        val words = draftText.trim().split(Regex("\\s+")).count { it.isNotBlank() }
        val estPages = pdfPageCount ?: if (words == 0) 0 else maxOf(1, (words + 349) / 350)

        val checks = mutableListOf<AuditCheckItem>()
        val corrections = mutableListOf<String>()
        var totalWeight = 0
        var earnedWeight = 0

        fun addCheck(weight: Int, label: String, passed: Boolean, detail: String, fix: String? = null) {
            totalWeight += weight
            if (passed) earnedWeight += weight
            else if (fix != null) corrections.add(fix)
            checks.add(AuditCheckItem(label = label, passed = passed, detail = detail, fixSuggestion = fix))
        }

        // 1. File Extension Check (weight 25)
        val wantsPdf = c.requiredFormats.any { it.contains("PDF", ignoreCase = true) }
        val wantsDocx = c.requiredFormats.any { it.contains("DOCX", ignoreCase = true) }
        if (wantsPdf || wantsDocx) {
            val expected = buildList {
                if (wantsPdf) add("pdf")
                if (wantsDocx) add("docx")
            }
            val ok = extLower in expected
            addCheck(
                weight = 25,
                label = "File Extension Check",
                passed = ok,
                detail = if (ok) ".$extLower matches required format (${expected.joinToString("/") { ".$it" }})"
                else "Uploaded .$extLower, but brief requires ${expected.joinToString("/") { ".$it" }}",
                fix = "Convert draft file from .$extLower to .${expected.first()}"
            )
        }

        // 2. File Naming Check (weight 15)
        if (!c.fileNamingPattern.isNullOrBlank()) {
            val requiredTokens = Regex("[A-Za-z0-9]{2,}").findAll(c.fileNamingPattern)
                .map { it.value.lowercase(Locale.ROOT) }
                .filterNot { it in setOf("team", "name", "title", "pdf", "docx", "file", "use", "exact", "format", "naming") }
                .toList()
            val nameLower = cleanName.lowercase(Locale.ROOT)
            val ok = requiredTokens.isEmpty() || requiredTokens.all { nameLower.contains(it) }
            addCheck(
                weight = 15,
                label = "File Naming Convention",
                passed = ok,
                detail = if (ok) "\"$cleanName\" matches template ${c.fileNamingPattern}"
                else "\"$cleanName\" does not match ${c.fileNamingPattern}",
                fix = "Rename file to follow: ${c.fileNamingPattern}"
            )
        }

        // 3. Length Check (weight 15)
        val pageOk = c.maxPages == null || estPages <= c.maxPages
        val minWordOk = c.minWords == null || words >= c.minWords
        val maxWordOk = c.maxWords == null || words <= c.maxWords
        val lengthOk = pageOk && minWordOk && maxWordOk
        val lengthDetail = buildString {
            append("$words words · ~$estPages page(s)")
            c.maxPages?.let { append(" (max $it pages)") }
            c.minWords?.let { append(" (min $it words)") }
        }
        val lengthFix = when {
            !pageOk -> "Reduce report length to ${c.maxPages} pages or fewer (currently ~$estPages)"
            !minWordOk -> "Expand content to reach at least ${c.minWords} words (currently $words)"
            !maxWordOk -> "Trim report under ${c.maxWords} words (currently $words)"
            else -> null
        }
        addCheck(weight = 15, label = "Length Check (Pages / Words)", passed = lengthOk, detail = lengthDetail, fix = lengthFix)

        // 4. Required Sections & GitHub Check (weight distributed evenly, total 45)
        val sectionChecks = c.requiredSections.ifEmpty { listOf("Background / Problem", "Solution / Architecture", "Conclusion") }
        val perSectionWeight = maxOf(5, 45 / sectionChecks.size)
        val sectionKeywordMap = mapOf(
            "Cover Page" to listOf("cover", "sampul", "team", "nim", "jakarta international"),
            "Background / Problem" to listOf("background", "problem", "latar belakang", "masalah", "struggle"),
            "Solution / Architecture" to listOf("solution", "solusi", "architecture", "arsitektur", "built", "method"),
            "Results / Evidence" to listOf("result", "evidence", "hasil", "bukti", "screenshot", "survey", "data", "chart"),
            "Conclusion" to listOf("conclusion", "kesimpulan", "summary"),
            "References / Citations" to listOf("reference", "citation", "bibliography", "daftar pustaka", "referensi", "apa", "http"),
            "GitHub URL" to listOf("github.com", "github")
        )
        sectionChecks.forEach { section ->
            val keys = sectionKeywordMap[section] ?: listOf(section.lowercase(Locale.ROOT))
            val found = keys.any { lowerText.contains(it) }
            val fix = when (section) {
                "GitHub URL" -> "Missing GitHub repository link (include https://github.com/...)"
                "References / Citations" -> "Add References / Citations section (APA 7th Edition)"
                else -> "Add missing section: $section"
            }
            addCheck(
                weight = perSectionWeight,
                label = section,
                passed = found,
                detail = if (found) "Found in draft" else "Not detected in draft text or links",
                fix = fix
            )
        }

        val score = if (totalWeight == 0) 100 else ((earnedWeight * 100) / totalWeight).coerceIn(0, 100)
        return PreSubmissionAuditReport(
            draftFileName = cleanName,
            draftExtension = extLower,
            wordCount = words,
            estimatedPages = estPages,
            readinessScore = score,
            checks = checks,
            corrections = corrections,
            auditedAt = SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault()).format(Date())
        )
    }
}
