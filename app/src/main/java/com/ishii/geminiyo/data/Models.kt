package com.ishii.geminiyo.data

import java.net.URI
import java.net.URLDecoder
import java.nio.charset.StandardCharsets

data class UserProfile(
    val displayName: String,
    val topicId: String,
    val hasCompletedSetup: Boolean
)

data class Friend(
    val name: String,
    val topicId: String,
    val colorIndex: Int = 0,
    val addedAt: Long = System.currentTimeMillis()
)

data class ParsedInvite(
    val name: String,
    val topicId: String
)

sealed interface AddFriendResult {
    data class Added(val friend: Friend) : AddFriendResult
    data class Updated(val friend: Friend) : AddFriendResult
    data object SelfNotAllowed : AddFriendResult
    data object Invalid : AddFriendResult
}

object InviteCodeCodec {
    private val TOPIC_REGEX = Regex("^[A-Za-z0-9_-]{8,64}$")
    private val PIPE_LINE_REGEX = Regex("([^|\\r\\n]+)\\|([A-Za-z0-9_-]{8,64})")

    fun encode(displayName: String, topicId: String): String {
        val safeName = displayName.trim().replace("|", " ").replace("\n", " ").replace("\r", " ")
        return "$safeName|$topicId"
    }

    fun buildShareText(displayName: String, topicId: String): String {
        val code = encode(displayName, topicId)
        return buildString {
            append("gemini-yo でつながろう！\n")
            append("アプリの「友達を追加 → コードを貼り付け」に、このまま貼り付けてね：\n")
            append(code)
        }
    }

    /**
     * Parses either:
     * - Plain invite code: "たろう|gyo_abc123def456..."
     * - Full multi-line shared text containing the code line
     * - Optional deep link format: "geminiyo://gyo_abc123...?name=..."
     */
    fun parse(rawInput: String): ParsedInvite? {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return null

        // Check custom URI format first
        if (trimmed.startsWith("geminiyo://", ignoreCase = true)) {
            val parsedUri = runCatching { URI(trimmed) }.getOrNull()
            val topic = parsedUri?.host?.trim().orEmpty()
            val name = parsedUri?.rawQuery
                ?.split("&")
                ?.mapNotNull { part ->
                    val idx = part.indexOf('=')
                    if (idx <= 0) null else part.substring(0, idx) to part.substring(idx + 1)
                }
                ?.firstOrNull { it.first == "name" }
                ?.second
                ?.let { URLDecoder.decode(it, StandardCharsets.UTF_8.name()) }
                ?.trim()
                .orEmpty()
            if (name.isNotEmpty() && TOPIC_REGEX.matches(topic)) {
                return ParsedInvite(name = name, topicId = topic)
            }
        }

        // Check each line for "name|topicId", preferring lines whose topic starts with "gyo_"
        val candidates = mutableListOf<ParsedInvite>()
        trimmed.lines().forEach { line ->
            val match = PIPE_LINE_REGEX.find(line.trim()) ?: return@forEach
            val name = match.groupValues[1].trim()
            val topic = match.groupValues[2].trim()
            if (name.isNotEmpty() && TOPIC_REGEX.matches(topic)) {
                candidates.add(ParsedInvite(name = name, topicId = topic))
            }
        }

        return candidates.firstOrNull { it.topicId.startsWith("gyo_") } ?: candidates.firstOrNull()
    }
}
