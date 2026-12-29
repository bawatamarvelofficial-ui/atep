package com.example.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import java.net.URLEncoder

/**
 * Privacy-first WhatsApp Click-to-Chat bridge.
 * Zero access to contacts, messages, or phone numbers; zero background sending.
 * Automatically strips NIMs, emails, passwords, and raw links before composing drafts.
 */
object ShareService {
    private val emailRegex = Regex("""[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}""")
    private val nimRegex = Regex("""\b\d{8,12}\b""")
    private val urlRegex = Regex("""https?://\S+""", RegexOption.IGNORE_CASE)
    private val passwordLineRegex = Regex("""(?i)\b(password|passkey|pin|token)\s*[:=]\s*\S+""")

    fun containsSensitiveData(text: String): Boolean {
        return emailRegex.containsMatchIn(text) ||
            nimRegex.containsMatchIn(text) ||
            passwordLineRegex.containsMatchIn(text)
    }

    fun redactPii(text: String): String {
        return text
            .replace(emailRegex, "[email redacted]")
            .replace(nimRegex, "[NIM redacted]")
            .replace(passwordLineRegex, "[credential redacted]")
            .replace(urlRegex, "[link in CAMPUSYNC]")
            .replace(Regex("""\s{2,}"""), " ")
            .trim()
    }

    fun buildWhatsAppUrl(message: String): String {
        val safeMessage = redactPii(message)
        val encoded = URLEncoder.encode(safeMessage, "UTF-8").replace("+", "%20")
        return "https://wa.me/?text=$encoded"
    }

    fun openWhatsApp(
        context: Context,
        message: String,
        onFallback: (String) -> Unit
    ) {
        val url = buildWhatsAppUrl(message)
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }.onFailure {
            onFallback("WhatsApp app/browser unavailable. Draft copied to clipboard.")
        }
    }

    fun roomCheckInMessage(
        projectName: String,
        timeWindow: String,
        roomName: String
    ): String {
        val shortRoom = roomName.replace("–", "-").trim()
        return redactPii(
            "[CAMPUSYNC · JIU] Meeting: $projectName | Time: $timeWindow | Room: $shortRoom. Check details in CAMPUSYNC."
        )
    }

    fun timetableCheckMessage(
        projectName: String,
        timeWindow: String,
        staleMembers: List<String> = emptyList()
    ): String {
        val base = "[CAMPUSYNC · JIU] Quick check: are we still free $timeWindow for $projectName? Please confirm or mark changes in CAMPUSYNC."
        val suffix = if (staleMembers.isNotEmpty()) {
            " (Unconfirmed: ${staleMembers.joinToString(", ")})"
        } else ""
        return redactPii(base + suffix)
    }

    fun versionUpdateMessage(
        versionCode: String,
        statusLabel: String,
        projectName: String
    ): String {
        return redactPii(
            "[CAMPUSYNC · JIU] Draft $versionCode ($statusLabel) uploaded for $projectName. Please review and approve in CAMPUSYNC."
        )
    }

    fun preCheckResultMessage(
        projectName: String,
        readinessScore: Int,
        readinessLabel: String,
        remainingFixesCount: Int
    ): String {
        return redactPii(
            "[CAMPUSYNC · JIU] Pre-Submission Check ($projectName): Readiness Score $readinessScore% — $readinessLabel · $remainingFixesCount fix(es) remaining. Check details in CAMPUSYNC."
        )
    }

    fun liveRoomsSummaryMessage(rooms: List<CampusRoom>): String {
        val lines = rooms.sortedBy { it.name }.joinToString("\n") { r ->
            val shortName = r.name.replace("Building – ", "").trim()
            when (r.status) {
                RoomStatus.AVAILABLE -> {
                    val verify = if (r.verifiedByAdmin) "Verified Open" else "No active report"
                    "• $shortName: Available ($verify)"
                }
                RoomStatus.OCCUPIED -> {
                    val range = listOfNotNull(r.startTimeLabel?.removeSuffix(" WIB"), r.endTimeLabel ?: r.checkedInUntilLabel).joinToString("–")
                    "• $shortName: Occupied ($range)${if (!r.checkedInBatchBadge.isNullOrBlank()) " · ${r.checkedInBatchBadge}" else ""}"
                }
                RoomStatus.RESERVED -> {
                    val range = listOfNotNull(r.startTimeLabel?.removeSuffix(" WIB"), r.endTimeLabel ?: r.checkedInUntilLabel).joinToString("–")
                    val reason = r.reasonLabel?.takeIf { it.isNotBlank() }?.let { " — $it" } ?: ""
                    "• $shortName: Reserved Official ($range)$reason"
                }
                RoomStatus.MAINTENANCE -> {
                    val range = listOfNotNull(r.startTimeLabel?.removeSuffix(" WIB"), r.endTimeLabel ?: r.checkedInUntilLabel).joinToString("–")
                    "• $shortName: Closed / Maintenance ($range)"
                }
            }
        }
        return redactPii("[CAMPUSYNC · JIU] Live Room Status Update:\n$lines\n\nCheck live details in CAMPUSYNC.")
    }
}
