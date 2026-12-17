package com.ishii.geminiyo.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException
import java.nio.charset.StandardCharsets
import java.util.Base64
import java.util.concurrent.TimeUnit

data class NtfyMessage(
    val id: String,
    val time: Long,
    val title: String,
    val message: String
)

class NtfyClient {

    private val shortClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .writeTimeout(10, TimeUnit.SECONDS)
        .build()

    private val streamClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS) // Long-lived streaming connection
        .writeTimeout(10, TimeUnit.SECONDS)
        .pingInterval(30, TimeUnit.SECONDS)
        .build()

    /**
     * Sends a 1-tap Yo notification via HTTP POST to https://ntfy.sh/{targetTopicId}
     * with body "Yo!" and RFC 2047 UTF-8 safe Title header for the sender's display name.
     */
    suspend fun sendYo(
        targetTopicId: String,
        senderName: String,
        body: String = NtfyConfig.DEFAULT_YO_MESSAGE
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val url = "${NtfyConfig.BASE_URL}/$targetTopicId"
            val encodedTitle = encodeHeaderValue(senderName.ifBlank { "gemini-yo" })
            val request = Request.Builder()
                .url(url)
                .post(body.toRequestBody("text/plain; charset=utf-8".toMediaType()))
                .header("Title", encodedTitle)
                .header("Priority", "high")
                .header("Tags", "sparkles")
                .build()

            shortClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw IOException("HTTP ${response.code}: ${response.message}")
                }
            }
        }
    }

    /**
     * One-shot polling of recent messages via https://ntfy.sh/{topicId}/json?poll=1
     */
    suspend fun pollMessages(
        topicId: String,
        sinceTimestampSec: Long?
    ): Result<List<NtfyMessage>> = withContext(Dispatchers.IO) {
        runCatching {
            val sinceParam = sinceTimestampSec?.let { it.toString() } ?: "10m"
            val url = "${NtfyConfig.BASE_URL}/$topicId/json?poll=1&since=$sinceParam"
            val request = Request.Builder()
                .url(url)
                .get()
                .build()

            shortClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw IOException("HTTP ${response.code}: ${response.message}")
                }
                val messages = mutableListOf<NtfyMessage>()
                val bodyStream = response.body?.charStream() ?: return@use messages
                bodyStream.buffered().useLines { lines ->
                    lines.forEach { line ->
                        parseMessageLine(line)?.let { messages.add(it) }
                    }
                }
                messages
            }
        }
    }

    /**
     * Creates a long-lived NDJSON stream Call for https://ntfy.sh/{topicId}/json.
     * Caller executes it on a background thread and can cancel the returned Call at any time.
     */
    fun createStreamCall(topicId: String, sinceTimestampSec: Long?): Call {
        val url = buildString {
            append(NtfyConfig.BASE_URL)
            append("/")
            append(topicId)
            append("/json")
            if (sinceTimestampSec != null && sinceTimestampSec > 0L) {
                append("?since=")
                append(sinceTimestampSec)
            }
        }
        val request = Request.Builder()
            .url(url)
            .get()
            .build()
        return streamClient.newCall(request)
    }

    companion object {
        private val RFC2047_BASE64_REGEX = Regex("=\\?[Uu][Tt][Ff]-?8\\?[Bb]\\?([A-Za-z0-9+/=]+)\\?=")

        /**
         * HTTP headers only accept printable US-ASCII. Encode non-ASCII (e.g. Japanese)
         * using RFC 2047 UTF-8 Base64, which ntfy natively decodes.
         */
        fun encodeHeaderValue(value: String): String {
            val cleaned = value.replace("\r", "").replace("\n", "").trim()
            val isPureAscii = cleaned.all { it.code in 0x20..0x7E }
            if (isPureAscii) return cleaned
            val base64 = Base64.getEncoder().encodeToString(
                cleaned.toByteArray(StandardCharsets.UTF_8)
            )
            return "=?UTF-8?B?$base64?="
        }

        fun decodeHeaderValueIfNeeded(value: String): String {
            if (!value.contains("=?")) return value
            return RFC2047_BASE64_REGEX.replace(value) { match ->
                runCatching {
                    val bytes = Base64.getDecoder().decode(match.groupValues[1])
                    String(bytes, StandardCharsets.UTF_8)
                }.getOrDefault(match.value)
            }
        }

        fun parseMessageLine(line: String): NtfyMessage? {
            val trimmed = line.trim()
            if (trimmed.isEmpty()) return null
            return runCatching {
                val obj = JSONObject(trimmed)
                if (obj.optString("event") != "message") return null
                val id = obj.optString("id")
                if (id.isBlank()) return null
                val time = obj.optLong("time", System.currentTimeMillis() / 1000L)
                val rawTitle = obj.optString("title").ifBlank { "誰か" }
                val title = decodeHeaderValueIfNeeded(rawTitle)
                val message = obj.optString("message").ifBlank { NtfyConfig.DEFAULT_YO_MESSAGE }
                NtfyMessage(id = id, time = time, title = title, message = message)
            }.getOrNull()
        }
    }
}
