package com.example

import com.example.data.InstagramReelClient
import org.junit.Assert.*
import org.junit.Test

/**
 * Example local unit test, which will execute on the development machine (host).
 *
 * See [testing documentation](http://d.android.com/tools/testing).
 */
class ExampleUnitTest {
  @Test
  fun addition_isCorrect() {
    assertEquals(4, 2 + 2)
  }

  @Test
  fun extractReelUrl_handlesSharedCaptionAndTrackingParams() {
    val shared = "Check out this reel! https://www.instagram.com/reel/CxYz_1234/?igsh=MzRlODBiNWFlZA== funny hostel vibes"
    val parsed = InstagramReelClient.extractReelUrlFromSharedText(shared)
    assertNotNull(parsed)
    assertEquals("https://www.instagram.com/reel/CxYz_1234/", parsed?.canonicalUrl)
    assertEquals("CxYz_1234", parsed?.shortcode)
    assertEquals("reel", parsed?.kind)
  }

  @Test
  fun extractReelUrl_handlesMobileReelsAndRejectsForeignLinks() {
    val mobile = InstagramReelClient.extractReelUrlFromSharedText("https://m.instagram.com/reels/AbCd99/")
    assertEquals("https://www.instagram.com/reel/AbCd99/", mobile?.canonicalUrl)

    assertNull(InstagramReelClient.extractReelUrlFromSharedText("https://evil.example.com/reel/AbCd99/"))
    assertNull(InstagramReelClient.extractReelUrlFromSharedText("random text without link"))
  }

  @Test
  fun stickerPayload_roundTripsCleanly() {
    val item = com.example.ui.ChatStickerItem("ice_freeze", "Winter Ice", "❄️", "Freeze!")
    val encoded = com.example.ui.encodeStickerPayload(item)
    val decoded = com.example.ui.parseStickerPayload(encoded)
    assertNotNull(decoded)
    assertEquals("Winter Ice", decoded?.pack)
    assertEquals("❄️", decoded?.emoji)
    assertEquals("Freeze!", decoded?.label)
    assertNull(com.example.ui.parseStickerPayload("regular chat text"))
  }

  @Test
  fun gifPayload_validatesHttpsAndRejectsInsecureUrls() {
    val encoded = com.example.ui.encodeGifUrlPayload("https://media.giphy.com/media/123/giphy.gif", "So cold")
    val decoded = com.example.ui.parseGifUrlPayload(encoded)
    assertNotNull(decoded)
    assertEquals("https://media.giphy.com/media/123/giphy.gif", decoded?.url)
    assertEquals("So cold", decoded?.caption)

    assertFalse(com.example.ui.isValidHttpsGifUrl("http://media.giphy.com/media/123/giphy.gif"))
    assertFalse(com.example.ui.isValidHttpsGifUrl("https://evil.example.com/page.html"))
  }
}
