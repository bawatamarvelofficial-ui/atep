package com.example.data

import kotlin.random.Random

data class JiuMajor(
    val code: String,      // "01".."07"
    val shortCode: String, // "ACC", "JP", "EN", "IT", "IS", "VCD", "GM"
    val name: String,
    val note: String? = null
) {
    val displayLabel: String
        get() = "$code – $name" + (if (note != null) " ($note)" else "")

    val badgeLabel: String
        get() = "$shortCode – $code"
}

/**
 * Full Jakarta International University (JIU) 7-Major SIAKAD Prefix Registry (01–07).
 * Used for NIM Login auto-detection, Sign Up, Profile settings, and Team Member invites.
 */
object JiuMajorRegistry {
    val allMajors: List<JiuMajor> = listOf(
        JiuMajor("01", "ACC", "Accounting"),
        JiuMajor("02", "JP", "Japanese Literature"),
        JiuMajor("03", "EN", "English Literature"),
        JiuMajor("04", "IT", "Information Technology"),
        JiuMajor("05", "IS", "Information Systems"),
        JiuMajor("06", "VCD", "Visual Communication Design"),
        JiuMajor("07", "GM", "Global Management", note = "Upcoming Program")
    )

    val defaultIsMajor: JiuMajor = allMajors.first { it.code == "05" }

    fun findByCode(code: String): JiuMajor? {
        return allMajors.firstOrNull { it.code == code.trim() }
    }

    fun findByName(name: String): JiuMajor? {
        return allMajors.firstOrNull { it.name.equals(name.trim(), ignoreCase = true) }
    }

    fun detectFromNim(nim: String): JiuMajor? {
        val digits = nim.trim().filter { it.isDigit() }
        if (digits.length < 2) return null
        return findByCode(digits.take(2))
    }

    fun generateInviteCode(majorCode: String = "05"): String {
        val short = findByCode(majorCode)?.shortCode ?: "IS"
        val number = Random.nextInt(1000, 9999)
        return "JIU-$short-$number"
    }
}
