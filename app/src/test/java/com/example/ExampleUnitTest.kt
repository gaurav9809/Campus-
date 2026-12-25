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
}
