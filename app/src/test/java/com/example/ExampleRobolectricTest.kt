package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.ExtractedItemType
import com.example.data.Zee5Catalog
import com.example.data.Zee5UrlGuard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("Telugu Serials", appName)
  }

  @Test
  fun `url guard enforces official https zee5 and filters episodes vs promos`() {
    assertTrue(Zee5UrlGuard.isAllowedWebViewNavigation(Zee5Catalog.DEFAULT_START_URL))
    assertFalse(Zee5UrlGuard.isAllowedWebViewNavigation("http://www.zee5.com/tv-shows/telugu"))
    assertFalse(Zee5UrlGuard.isAllowedWebViewNavigation("javascript:alert(1)"))
    assertFalse(Zee5UrlGuard.isAllowedWebViewNavigation("https://evil.example.com/zee5.com"))

    val showPage = Zee5UrlGuard.classifyExtractedLink(
      Zee5Catalog.DEFAULT_START_URL,
      "Jagadhatri"
    )
    assertNotNull(showPage)
    assertEquals(ExtractedItemType.SERIAL, showPage?.type)

    val sampleEpisodeUrl =
      "https://www.zee5.com/tv-shows/details/jagadhatri/0-6-4z5414712/jagadhatri-december-10-2026/0-1-6z51119864"
    val episode = Zee5UrlGuard.classifyExtractedLink(
      sampleEpisodeUrl,
      "Jagadhatri - December 10, 2026 Full Episode"
    )
    assertNotNull(episode)
    assertEquals(ExtractedItemType.EPISODE, episode?.type)

    val promo = Zee5UrlGuard.classifyExtractedLink(
      "https://www.zee5.com/tv-shows/details/jagadhatri/0-6-4z5414712/jagadhatri-promo/0-1-6z999",
      "Jagadhatri Today Promo Teaser"
    )
    assertNotNull(promo)
    assertEquals(ExtractedItemType.PROMO_OR_CLIP, promo?.type)

    assertEquals(
      Zee5Catalog.TELUGU_TV_SHOWS_HUB_URL,
      Zee5UrlGuard.applyTeluguRouteFilter("https://www.zee5.com/tv-shows", teluguFilterEnabled = true)
    )
    assertEquals(
      Zee5Catalog.JAGADHATRI_SERIES_URL,
      Zee5UrlGuard.extractParentSeriesUrl(sampleEpisodeUrl)
    )
  }

  @Test
  fun `ad shield blocks third party ads and trackers while allowing official zee5 playback`() {
    // Essential ZEE5 stream/page requests must never be blocked
    val zee5Asset = com.example.data.AdShieldBlocker.evaluateRequest(
      urlString = "https://www.zee5.com/assets/player.js",
      isMainFrame = false,
      shieldsEnabled = true,
      level = com.example.data.ShieldLevel.AGGRESSIVE
    )
    assertFalse(zee5Asset.blocked)

    // Third-party ad network is blocked in Standard mode
    val adRequest = com.example.data.AdShieldBlocker.evaluateRequest(
      urlString = "https://pagead2.googlesyndication.com/pagead/js/adsbygoogle.js",
      isMainFrame = false,
      shieldsEnabled = true,
      level = com.example.data.ShieldLevel.STANDARD
    )
    assertTrue(adRequest.blocked)

    // Video ad SDK is blocked in Aggressive mode
    val imaRequest = com.example.data.AdShieldBlocker.evaluateRequest(
      urlString = "https://imasdk.googleapis.com/js/sdkloader/ima3.js",
      isMainFrame = false,
      shieldsEnabled = true,
      level = com.example.data.ShieldLevel.AGGRESSIVE
    )
    assertTrue(imaRequest.blocked)

    // When Shields are DOWN, nothing is blocked
    val shieldsOff = com.example.data.AdShieldBlocker.evaluateRequest(
      urlString = "https://pagead2.googlesyndication.com/pagead/js/adsbygoogle.js",
      isMainFrame = false,
      shieldsEnabled = false,
      level = com.example.data.ShieldLevel.AGGRESSIVE
    )
    assertFalse(shieldsOff.blocked)
  }
}
