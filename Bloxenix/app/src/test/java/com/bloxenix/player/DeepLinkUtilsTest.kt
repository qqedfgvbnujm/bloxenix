package com.bloxenix.player

import com.bloxenix.player.util.DeepLinkUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DeepLinkUtilsTest {

    @Test
    fun testBuildGameLink() {
        val link = DeepLinkUtils.buildGameLink("game_12345")
        assertEquals("https://bloxenix.netlify.app/download/game_12345", link)
    }

    @Test
    fun testParseGameIdFromUrlString_netlifyFormat() {
        val url = "https://bloxenix-download.netlify.app/?gameId=my_game_777"
        val gameId = DeepLinkUtils.parseGameIdFromUrlString(url)
        assertEquals("my_game_777", gameId)
    }

    @Test
    fun testParseGameIdFromUrlString_netlifyFormatWithMultipleParams() {
        val url = "https://bloxenix-download.netlify.app/?gameId=my_game_777&source=web#section"
        val gameId = DeepLinkUtils.parseGameIdFromUrlString(url)
        assertEquals("my_game_777", gameId)
    }

    @Test
    fun testParseGameIdFromUrlString_standardFormat() {
        val url = "bloxenix://game/my_game_123"
        val gameId = DeepLinkUtils.parseGameIdFromUrlString(url)
        assertEquals("my_game_123", gameId)
    }

    @Test
    fun testParseGameIdFromUrlString_trailingSlash() {
        val url = "bloxenix://game/my_game_123/"
        val gameId = DeepLinkUtils.parseGameIdFromUrlString(url)
        assertEquals("my_game_123", gameId)
    }

    @Test
    fun testParseGameIdFromUrlString_queryParams() {
        val url = "bloxenix://game/my_game_123?ref=share&autoplay=true"
        val gameId = DeepLinkUtils.parseGameIdFromUrlString(url)
        assertEquals("my_game_123", gameId)
    }

    @Test
    fun testParseGameIdFromUrlString_singleSlash() {
        val url = "bloxenix:/game/game_abc"
        val gameId = DeepLinkUtils.parseGameIdFromUrlString(url)
        assertEquals("game_abc", gameId)
    }

    @Test
    fun testParseGameIdFromUrlString_emptyOrInvalid() {
        assertNull(DeepLinkUtils.parseGameIdFromUrlString("bloxenix://game/"))
        assertNull(DeepLinkUtils.parseGameIdFromUrlString("bloxenix://other/"))
        assertNull(DeepLinkUtils.parseGameIdFromUrlString(null))
    }

    @Test
    fun testBuildGameLink_encodesSpecialCharacters() {
        assertEquals("https://bloxenix.netlify.app/download/a%20b%2Fc", DeepLinkUtils.buildGameLink("a b/c"))
    }

    @Test
    fun testParseGameIdFromUrlString_downloadPath() {
        assertEquals("my_game_777", DeepLinkUtils.parseGameIdFromUrlString("https://bloxenix.netlify.app/download/my_game_777"))
        assertEquals("my_game_777", DeepLinkUtils.parseGameIdFromUrlString("https://bloxenix.netlify.app/download/my_game_777/?ref=share#x"))
    }

    @Test
    fun testParseGameIdFromUrlString_roundTrip() {
        val id = "игра 42+x"
        assertEquals(id, DeepLinkUtils.parseGameIdFromUrlString(DeepLinkUtils.buildGameLink(id)))
    }

    @Test
    fun testParseGameIdFromUrlString_nonGamePages() {
        assertNull(DeepLinkUtils.parseGameIdFromUrlString("https://bloxenix.netlify.app/download/"))
        assertNull(DeepLinkUtils.parseGameIdFromUrlString("https://bloxenix.netlify.app/download/index.html"))
        assertNull(DeepLinkUtils.parseGameIdFromUrlString("https://bloxenix.netlify.app/verify.html"))
        assertNull(DeepLinkUtils.parseGameIdFromUrlString("https://bloxenix.netlify.app/web"))
    }
}
