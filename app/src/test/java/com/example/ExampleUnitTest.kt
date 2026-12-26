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
  fun extractReelUrl_handlesShareAndProfileFormats() {
    val shareReel = InstagramReelClient.extractReelUrlFromSharedText(
      "Watch this: https://www.instagram.com/share/reel/BA99xYz123/?igsh=abc"
    )
    assertNotNull(shareReel)
    assertEquals("share", shareReel?.kind)
    assertEquals("https://www.instagram.com/share/reel/BA99xYz123/", shareReel?.canonicalUrl)

    val shareShort = InstagramReelClient.extractReelUrlFromSharedText("https://www.instagram.com/share/BAbcd123")
    assertNotNull(shareShort)
    assertEquals("https://www.instagram.com/share/BAbcd123/", shareShort?.canonicalUrl)

    val profileReel = InstagramReelClient.extractReelUrlFromSharedText(
      "https://www.instagram.com/creator_name/reel/Cxyz9876/?igsh=foo"
    )
    assertEquals("https://www.instagram.com/reel/Cxyz9876/", profileReel?.canonicalUrl)

    val shortDomain = InstagramReelClient.extractReelUrlFromSharedText("http://instagr.am/reel/Short123/")
    assertEquals("https://www.instagram.com/reel/Short123/", shortDomain?.canonicalUrl)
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

  @Test
  fun buildMobileChromeUserAgent_stripsWebViewMarker() {
    val raw = "Mozilla/5.0 (Linux; Android 14; CPH2581 Build/UKQ1; wv) AppleWebKit/537.36 (KHTML, like Gecko) Version/4.0 Chrome/126.0.6478.122 Mobile Safari/537.36"
    val cleaned = com.example.ui.buildMobileChromeUserAgent(raw)
    assertFalse(cleaned.contains("; wv)"))
    assertFalse(cleaned.contains("Version/4.0"))
    assertTrue(cleaned.contains("Chrome/126.0.6478.122"))
  }

  @Test
  fun chatMediaPayload_validatesMimeAndMagicBytes() {
    val gifHeader = "GIF89a\u0001\u0000".toByteArray(Charsets.US_ASCII)
    assertEquals("image/gif", com.example.ui.detectImageMimeFromMagicBytes(gifHeader))

    val pngHeader = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)
    assertEquals("image/png", com.example.ui.detectImageMimeFromMagicBytes(pngHeader))

    val webpHeader = "RIFF\u0000\u0000\u0000\u0000WEBP".toByteArray(Charsets.US_ASCII)
    assertEquals("image/webp", com.example.ui.detectImageMimeFromMagicBytes(webpHeader))

    val encoded = com.example.ui.encodeMediaBytesPayload("image/gif", "R0lGODlh")
    assertEquals("::LOOPIN_MEDIA::image/gif::R0lGODlh", encoded)
    assertNull(com.example.ui.encodeMediaBytesPayload("text/html", "PHNjcmlwdD4="))
    assertNull(com.example.ui.encodeMediaBytesPayload("image/gif", ""))
  }

  @Test
  fun instagramLoginAndReelsOnlyGuards_workAccurately() {
    assertTrue(com.example.ui.isInstagramLoginOrAuthUrl("https://www.instagram.com/accounts/login/"))
    assertTrue(com.example.ui.isInstagramLoginOrAuthUrl("https://www.instagram.com/challenge/123"))
    assertFalse(com.example.ui.isLikelySignedInInstagramUrl("https://www.instagram.com/accounts/login/"))
    assertTrue(com.example.ui.isLikelySignedInInstagramUrl("https://www.instagram.com/"))
    assertTrue(com.example.ui.isLikelySignedInInstagramUrl("https://www.instagram.com/reels/"))
    assertFalse(com.example.ui.isLikelySignedInInstagramUrl("https://evil.example.com/reels/"))

    assertTrue(com.example.ui.isReelsOnlyAllowedPath("https://www.instagram.com/reels/"))
    assertTrue(com.example.ui.isReelsOnlyAllowedPath("https://www.instagram.com/reel/AbCd123/"))
    assertTrue(com.example.ui.isReelsOnlyAllowedPath("https://www.instagram.com/accounts/login/"))
    assertFalse(com.example.ui.isReelsOnlyAllowedPath("https://www.instagram.com/"))
    assertFalse(com.example.ui.isReelsOnlyAllowedPath("https://www.instagram.com/explore/"))
    assertFalse(com.example.ui.isReelsOnlyAllowedPath("https://www.instagram.com/direct/inbox/"))
  }

  @Test
  fun voiceNoteHelpers_roundTripAndValidate() {
    assertEquals("0:00", com.example.ui.formatVoiceDuration(0L))
    assertEquals("0:30", com.example.ui.formatVoiceDuration(30_000L))
    assertEquals("1:05", com.example.ui.formatVoiceDuration(65_400L))

    val digits = com.example.ui.downsampleWaveformDigits(listOf(0.1f, 0.5f, 1.0f, 0.25f), targetCount = 4)
    assertEquals(4, digits.length)
    assertTrue(digits.all { it in '1'..'9' })

    val encoded = com.example.ui.encodeVoiceNotePayload(12_500L, digits, "AAAAGGZ0eXBNNEEg")
    assertNotNull(encoded)
    val parsed = com.example.ui.parseVoiceNotePayload(encoded)
    assertNotNull(parsed)
    assertEquals(12_500L, parsed?.durationMs)
    assertEquals(4, parsed?.waveform?.size)
    assertEquals("AAAAGGZ0eXBNNEEg", parsed?.audioBase64)

    assertNull(com.example.ui.encodeVoiceNotePayload(5_000L, digits, ""))
    assertNull(com.example.ui.parseVoiceNotePayload("plain text message"))
    assertNull(com.example.ui.parseVoiceNotePayload("::LOOPIN_VOICE::bad::123::abc"))
  }
}
