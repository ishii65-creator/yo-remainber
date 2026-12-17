package com.ishii.geminiyo.data

import java.security.SecureRandom

object TopicIdGenerator {
    private const val PREFIX = "gyo_"
    private const val ALPHABET = "abcdefghijklmnopqrstuvwxyz0123456789"
    private const val RANDOM_LENGTH = 16
    private val secureRandom = SecureRandom()

    fun generate(): String {
        val sb = StringBuilder(PREFIX.length + RANDOM_LENGTH)
        sb.append(PREFIX)
        repeat(RANDOM_LENGTH) {
            sb.append(ALPHABET[secureRandom.nextInt(ALPHABET.length)])
        }
        return sb.toString()
    }
}
