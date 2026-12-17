package com.ishii.geminiyo

import com.ishii.geminiyo.data.InviteCodeCodec
import com.ishii.geminiyo.data.TopicIdGenerator
import com.ishii.geminiyo.network.NtfyClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CoreLogicTest {

    @Test
    fun topicIdGeneratorCreatesUniqueLongIds() {
        val id1 = TopicIdGenerator.generate()
        val id2 = TopicIdGenerator.generate()
        assertTrue(id1.startsWith("gyo_"))
        assertTrue(id1.length >= 16)
        assertNotEquals(id1, id2)
    }

    @Test
    fun inviteCodeCodecParsesPlainAndSharedText() {
        val topic = "gyo_a1b2c3d4e5f6g7h8"
        val encoded = InviteCodeCodec.encode("たろう", topic)
        assertEquals("たろう|$topic", encoded)

        val parsedPlain = InviteCodeCodec.parse(encoded)
        assertNotNull(parsedPlain)
        assertEquals("たろう", parsedPlain?.name)
        assertEquals(topic, parsedPlain?.topicId)

        val shareText = InviteCodeCodec.buildShareText("はなこ", topic)
        val parsedShared = InviteCodeCodec.parse(shareText)
        assertNotNull(parsedShared)
        assertEquals("はなこ", parsedShared?.name)
        assertEquals(topic, parsedShared?.topicId)

        assertNull(InviteCodeCodec.parse("invalid text"))
    }

    @Test
    fun ntfyHeaderEncodesAndDecodesJapanese() {
        val ascii = NtfyClient.encodeHeaderValue("Taro")
        assertEquals("Taro", ascii)

        val jpEncoded = NtfyClient.encodeHeaderValue("ジェミニくん")
        assertTrue(jpEncoded.startsWith("=?UTF-8?B?"))
        assertTrue(jpEncoded.all { it.code in 0x20..0x7E })
        assertEquals("ジェミニくん", NtfyClient.decodeHeaderValueIfNeeded(jpEncoded))
    }
}
