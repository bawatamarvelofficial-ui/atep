package com.example.data

import java.util.Locale
import kotlin.math.min

/**
 * Bilingual (Indonesian–English) synonym expansion and Levenshtein fuzzy search engine
 * for the JIU Smart Course Q&A & FAQ Hub.
 */
object FaqSearchEngine {

    private val stopWords = setOf(
        "what", "is", "the", "and", "for", "are", "how", "can", "we", "our", "to", "in", "of",
        "a", "an", "do", "does", "apa", "yang", "dan", "untuk", "di", "ke", "dari", "bisa", "cara", "bagaimana"
    )

    // Each group represents semantically equivalent Indonesian & English academic terms
    private val synonymGroups: List<Set<String>> = listOf(
        setOf("page", "pages", "limit", "maximum", "max", "length", "batas", "lembar", "halaman", "maksimal", "maks", "panjang", "15"),
        setOf("deadline", "due", "date", "when", "late", "overdue", "tenggat", "waktu", "kapan", "telat", "terlambat", "jadwal", "tanggal"),
        setOf("submit", "submission", "upload", "format", "file", "filename", "kumpul", "pengumpulan", "unggah", "berkas", "nama", "pdf"),
        setOf("plagiarism", "originality", "turnitin", "similarity", "cite", "citation", "integrity", "plagiat", "plagiarisme", "orisinalitas", "kemiripan", "salin", "sitasi", "kutip", "20"),
        setOf("slide", "slides", "pitch", "deck", "presentation", "demo", "presentasi", "tayangan", "menit", "pptx"),
        setOf("grade", "grading", "rubric", "criteria", "score", "weight", "percentage", "nilai", "penilaian", "bobot", "rubrik", "skor", "kriteria", "persentase"),
        setOf("github", "repo", "repository", "readme", "link", "code", "source", "repositori", "kode", "tautan", "screenshot", "screenshots"),
        setOf("report", "laporan", "makalah", "dokumen", "document", "doc"),
        setOf("vacation", "challenge", "svc", "lomba", "kompetisi")
    )

    fun tokenize(query: String): List<String> {
        return query.trim()
            .lowercase(Locale.getDefault())
            .split(Regex("[^a-z0-9]+"))
            .filter { it.length >= 2 && it !in stopWords }
    }

    fun expandWithSynonyms(tokens: List<String>): Set<String> {
        val expanded = mutableSetOf<String>()
        tokens.forEach { token ->
            expanded.add(token)
            synonymGroups.forEach { group ->
                if (group.any { term -> isFuzzyMatch(token, term) }) {
                    expanded.addAll(group)
                }
            }
        }
        return expanded
    }

    fun scoreFaq(faq: FaqItem, rawQuery: String): Int {
        val clean = rawQuery.trim().lowercase(Locale.getDefault())
        if (clean.isBlank()) return 0

        val rawTokens = tokenize(clean)
        if (rawTokens.isEmpty()) return 0

        val expandedTokens = expandWithSynonyms(rawTokens)
        val haystack = (faq.question + " " + faq.answer + " " + faq.category + " " + faq.source)
            .lowercase(Locale.getDefault())
        val haystackTokens = tokenize(haystack) + faq.keywords.map { it.lowercase(Locale.getDefault()) }

        var score = 0
        if (faq.question.equals(rawQuery.trim(), ignoreCase = true)) score += 100
        if (haystack.contains(clean)) score += 14

        // Strong direct / fuzzy matches on the user's original tokens
        rawTokens.forEach { token ->
            when {
                faq.keywords.any { it.equals(token, ignoreCase = true) } -> score += 6
                faq.keywords.any { isFuzzyMatch(token, it.lowercase(Locale.getDefault())) } -> score += 5
                haystack.contains(token) -> score += 4
                haystackTokens.any { isFuzzyMatch(token, it) } -> score += 3
            }
        }

        // Cross-language synonym expansion matches
        val extraSynonyms = expandedTokens - rawTokens.toSet()
        var synonymHits = 0
        extraSynonyms.forEach { syn ->
            if (faq.keywords.any { it.equals(syn, ignoreCase = true) || it.contains(syn) }) {
                synonymHits += 3
            } else if (haystackTokens.any { it == syn }) {
                synonymHits += 2
            }
        }
        score += synonymHits.coerceAtMost(14)

        return score
    }

    fun findBestMatch(faqs: List<FaqItem>, rawQuery: String): FaqItem? {
        return faqs
            .map { it to scoreFaq(it, rawQuery) }
            .filter { it.second >= 4 }
            .maxByOrNull { it.second }
            ?.first
    }

    fun filterAndRank(faqs: List<FaqItem>, rawQuery: String, category: String): List<FaqItem> {
        val catFiltered = faqs.filter { category == "All" || it.category == category }
        if (rawQuery.isBlank()) return catFiltered
        return catFiltered
            .map { it to scoreFaq(it, rawQuery) }
            .filter { it.second >= 3 }
            .sortedByDescending { it.second }
            .map { it.first }
    }

    fun isFuzzyMatch(a: String, b: String): Boolean {
        if (a == b) return true
        if (a.length >= 4 && b.length >= 4 && (a.contains(b) || b.contains(a))) return true
        val maxLen = maxOf(a.length, b.length)
        val allowedDistance = when {
            maxLen <= 3 -> 0
            maxLen <= 5 -> 1
            else -> 2
        }
        if (allowedDistance == 0) return false
        if (kotlin.math.abs(a.length - b.length) > allowedDistance) return false
        return levenshtein(a, b) <= allowedDistance
    }

    private fun levenshtein(a: String, b: String): Int {
        val prev = IntArray(b.length + 1) { it }
        val curr = IntArray(b.length + 1)
        for (i in 1..a.length) {
            curr[0] = i
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                curr[j] = min(min(curr[j - 1] + 1, prev[j] + 1), prev[j - 1] + cost)
            }
            curr.copyInto(prev)
        }
        return prev[b.length]
    }
}
