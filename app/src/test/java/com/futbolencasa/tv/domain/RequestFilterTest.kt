package com.futbolencasa.tv.domain

import com.futbolencasa.tv.domain.model.FilterDecision
import org.junit.Assert.assertEquals
import org.junit.Test

class RequestFilterTest {

    private val blocklist = AdBlocklist.fromLines(
        listOf("doubleclick.net", "popads.net", "adsterra.com")
    )
    private val filter = RequestFilter(blocklist)

    @Test
    fun decideResourceBlocksListedDomainsAndAllowsUnlistedOrBlobData() {
        assertEquals(
            FilterDecision.BLOCK,
            filter.decideResource("https://doubleclick.net/ad.js", isAdBlockEnabled = true)
        )
        assertEquals(
            FilterDecision.BLOCK,
            filter.decideResource("https://sub.popads.net/pop.js", isAdBlockEnabled = true)
        )
        assertEquals(
            FilterDecision.ALLOW,
            filter.decideResource("https://stream.player.example/master.m3u8", isAdBlockEnabled = true)
        )
        assertEquals(
            FilterDecision.ALLOW,
            filter.decideResource("blob:https://futbol-libre.app/abc-123", isAdBlockEnabled = true)
        )
        assertEquals(
            FilterDecision.ALLOW,
            filter.decideResource("data:image/png;base64,AAA", isAdBlockEnabled = true)
        )
    }

    @Test
    fun decideResourceAllowsEverythingWhenAdBlockPaused() {
        assertEquals(
            FilterDecision.ALLOW,
            filter.decideResource("https://sub.doubleclick.net/ad.js", isAdBlockEnabled = false)
        )
        assertEquals(
            FilterDecision.ALLOW,
            filter.decideResource("https://popads.net/pop.js", isAdBlockEnabled = false)
        )
    }

    @Test
    fun decideNavigationAlwaysBlocksNonHttpsSchemesEvenWhenPaused() {
        val insecure = listOf(
            "http://futbol-libre.app/futbollibre",
            "intent://scan/#Intent;scheme=zxing;end",
            "market://details?id=com.spam",
            "file:///android_asset/test.html",
            "javascript:alert(1)",
            "not a valid url"
        )

        insecure.forEach { url ->
            assertEquals(FilterDecision.BLOCK, filter.decideNavigation(url, isForMainFrame = true, isAdBlockEnabled = true))
            assertEquals(FilterDecision.BLOCK, filter.decideNavigation(url, isForMainFrame = true, isAdBlockEnabled = false))
            assertEquals(FilterDecision.BLOCK, filter.decideNavigation(url, isForMainFrame = false, isAdBlockEnabled = true))
            assertEquals(FilterDecision.BLOCK, filter.decideNavigation(url, isForMainFrame = false, isAdBlockEnabled = false))
        }
    }

    @Test
    fun decideNavigationMainFrameEnforcesMirrorAllowlistWhenActive() {
        assertEquals(
            FilterDecision.ALLOW,
            filter.decideNavigation("https://futbol-libre.app/futbollibre", isForMainFrame = true, isAdBlockEnabled = true)
        )
        assertEquals(
            FilterDecision.ALLOW,
            filter.decideNavigation("https://www.futbol-libre.app/x", isForMainFrame = true, isAdBlockEnabled = true)
        )
        assertEquals(
            FilterDecision.ALLOW,
            filter.decideNavigation("https://futbolvivo.tv/", isForMainFrame = true, isAdBlockEnabled = true)
        )
        assertEquals(
            FilterDecision.ALLOW,
            filter.decideNavigation("https://futbol-libre.cam/canal", isForMainFrame = true, isAdBlockEnabled = true)
        )
        assertEquals(
            FilterDecision.ALLOW,
            filter.decideNavigation("https://www.pirlotvlive.click/", isForMainFrame = true, isAdBlockEnabled = true)
        )
        assertEquals(
            FilterDecision.ALLOW,
            filter.decideNavigation("https://pirlotvlive.click/canal", isForMainFrame = true, isAdBlockEnabled = true)
        )
        assertEquals(
            FilterDecision.ALLOW,
            filter.decideNavigation("https://librefutbol.com.es/", isForMainFrame = true, isAdBlockEnabled = true)
        )
        assertEquals(
            FilterDecision.ALLOW,
            filter.decideNavigation("https://pelotas.pro/", isForMainFrame = true, isAdBlockEnabled = true)
        )
        assertEquals(
            FilterDecision.ALLOW,
            filter.decideNavigation("https://vivogoal.space/", isForMainFrame = true, isAdBlockEnabled = true)
        )

        assertEquals(
            FilterDecision.BLOCK,
            filter.decideNavigation("https://evilfutbol-libre.app/", isForMainFrame = true, isAdBlockEnabled = true)
        )
        assertEquals(
            FilterDecision.BLOCK,
            filter.decideNavigation("https://futbol-libre.app.evil.com/", isForMainFrame = true, isAdBlockEnabled = true)
        )
        assertEquals(
            FilterDecision.BLOCK,
            filter.decideNavigation("https://betting-spam.com/", isForMainFrame = true, isAdBlockEnabled = true)
        )
        assertEquals(
            FilterDecision.BLOCK,
            filter.decideNavigation("https://doubleclick.net/", isForMainFrame = true, isAdBlockEnabled = true)
        )
    }

    @Test
    fun decideNavigationMainFrameAllowsExternalHttpsWhenPausedAndIframesUnlessBlocked() {
        assertEquals(
            FilterDecision.ALLOW,
            filter.decideNavigation("https://external-player.example/watch", isForMainFrame = true, isAdBlockEnabled = false)
        )
        assertEquals(
            FilterDecision.ALLOW,
            filter.decideNavigation("https://player.streamcdn.net/embed/1", isForMainFrame = false, isAdBlockEnabled = true)
        )
        assertEquals(
            FilterDecision.BLOCK,
            filter.decideNavigation("https://ads.doubleclick.net/frame", isForMainFrame = false, isAdBlockEnabled = true)
        )
    }

    @Test
    fun updateAllowedMirrorHostsDynamicallyAllowsAndRevokesCustomMirrors() {
        val dynamicFilter = RequestFilter(blocklist)
        val customUrl = "https://nuevo-espejo.example/agenda"
        val customSubUrl = "https://tv.nuevo-espejo.example/canal"

        assertEquals(
            FilterDecision.BLOCK,
            dynamicFilter.decideNavigation(customUrl, isForMainFrame = true, isAdBlockEnabled = true)
        )

        dynamicFilter.updateAllowedMirrorHosts(
            RequestFilter.DEFAULT_ALLOWED_MIRROR_HOSTS + "nuevo-espejo.example"
        )

        assertEquals(
            FilterDecision.ALLOW,
            dynamicFilter.decideNavigation(customUrl, isForMainFrame = true, isAdBlockEnabled = true)
        )
        assertEquals(
            FilterDecision.ALLOW,
            dynamicFilter.decideNavigation(customSubUrl, isForMainFrame = true, isAdBlockEnabled = true)
        )

        dynamicFilter.updateAllowedMirrorHosts(RequestFilter.DEFAULT_ALLOWED_MIRROR_HOSTS)

        assertEquals(
            FilterDecision.BLOCK,
            dynamicFilter.decideNavigation(customUrl, isForMainFrame = true, isAdBlockEnabled = true)
        )
    }

    @Test
    fun updateBlocklistAppliesNewAndRemovedDomainsImmediately() {
        val dynamicFilter = RequestFilter(blocklist)

        assertEquals(
            FilterDecision.ALLOW,
            dynamicFilter.decideResource("https://new-ad-network.example/pop.js", isAdBlockEnabled = true)
        )
        assertEquals(
            FilterDecision.BLOCK,
            dynamicFilter.decideResource("https://popads.net/pop.js", isAdBlockEnabled = true)
        )

        dynamicFilter.updateBlocklist(AdBlocklist.fromLines(listOf("new-ad-network.example")))

        assertEquals(
            FilterDecision.BLOCK,
            dynamicFilter.decideResource("https://cdn.new-ad-network.example/pop.js", isAdBlockEnabled = true)
        )
        assertEquals(
            FilterDecision.ALLOW,
            dynamicFilter.decideResource("https://popads.net/pop.js", isAdBlockEnabled = true)
        )
    }

    @Test
    fun decideNewWindowAllowsSameSiteWithUserGestureAndBlocksExternalOrAutomaticPopups() {
        val mainUrl = "https://www.pirlotvlive.click/"

        assertEquals(
            FilterDecision.ALLOW,
            filter.decideNewWindow(
                targetUrl = "https://pirlotvlive.click/canal-1",
                currentMainUrl = mainUrl,
                isUserGesture = true,
                isAdBlockEnabled = true
            )
        )
        assertEquals(
            FilterDecision.ALLOW,
            filter.decideNewWindow(
                targetUrl = "https://embed.pirlotvlive.click/stream",
                currentMainUrl = mainUrl,
                isUserGesture = true,
                isAdBlockEnabled = true
            )
        )
        assertEquals(
            FilterDecision.ALLOW,
            filter.decideNewWindow(
                targetUrl = "https://tv.librefutbol.com.es/partido",
                currentMainUrl = "https://librefutbol.com.es/",
                isUserGesture = true,
                isAdBlockEnabled = true
            )
        )

        assertEquals(
            FilterDecision.BLOCK,
            filter.decideNewWindow(
                targetUrl = "https://pirlotvlive.click/canal-1",
                currentMainUrl = mainUrl,
                isUserGesture = false,
                isAdBlockEnabled = true
            )
        )
        assertEquals(
            FilterDecision.BLOCK,
            filter.decideNewWindow(
                targetUrl = "https://betting-spam.com/offer",
                currentMainUrl = mainUrl,
                isUserGesture = true,
                isAdBlockEnabled = true
            )
        )
        assertEquals(
            FilterDecision.BLOCK,
            filter.decideNewWindow(
                targetUrl = "https://betting-spam.com/offer",
                currentMainUrl = mainUrl,
                isUserGesture = true,
                isAdBlockEnabled = false
            )
        )
        assertEquals(
            FilterDecision.BLOCK,
            filter.decideNewWindow(
                targetUrl = "https://evil.com.es/",
                currentMainUrl = "https://librefutbol.com.es/",
                isUserGesture = true,
                isAdBlockEnabled = true
            )
        )
        assertEquals(
            FilterDecision.ALLOW,
            filter.decideNewWindow(
                targetUrl = "https://vivogoal.space/latin/latin.html?p=latin&d=vivogoal.space&id=2506&ref=futbolvivo.tv",
                currentMainUrl = "https://futbolvivo.tv/",
                isUserGesture = true,
                isAdBlockEnabled = true
            )
        )
        assertEquals(
            FilterDecision.ALLOW,
            filter.decideNewWindow(
                targetUrl = "https://pelotas.pro/",
                currentMainUrl = mainUrl,
                isUserGesture = true,
                isAdBlockEnabled = true
            )
        )
        assertEquals(
            FilterDecision.BLOCK,
            filter.decideNewWindow(
                targetUrl = "https://bc.game/i-mvvhd791-n/",
                currentMainUrl = mainUrl,
                isUserGesture = true,
                isAdBlockEnabled = true
            )
        )
        assertEquals(
            FilterDecision.BLOCK,
            filter.decideNewWindow(
                targetUrl = "http://pirlotvlive.click/canal-1",
                currentMainUrl = mainUrl,
                isUserGesture = true,
                isAdBlockEnabled = false
            )
        )
        assertEquals(
            FilterDecision.BLOCK,
            filter.decideNewWindow(
                targetUrl = "about:blank",
                currentMainUrl = mainUrl,
                isUserGesture = true,
                isAdBlockEnabled = false
            )
        )

        val subdomainFilter = RequestFilter(AdBlocklist.fromLines(listOf("ads.pirlotvlive.click")))
        assertEquals(
            FilterDecision.BLOCK,
            subdomainFilter.decideNewWindow(
                targetUrl = "https://ads.pirlotvlive.click/pop",
                currentMainUrl = mainUrl,
                isUserGesture = true,
                isAdBlockEnabled = true
            )
        )
    }

    @Test
    fun decideMirrorEntryRedirectAllowsBoundedSafeHopsAndBlocksBlockedOrExcessiveHops() {
        val dynamicFilter = RequestFilter(blocklist)

        assertEquals(
            FilterDecision.ALLOW,
            dynamicFilter.decideMirrorEntryRedirect("https://futbollibrelat.net/", isAdBlockEnabled = true, currentHopCount = 0)
        )
        assertEquals(
            FilterDecision.ALLOW,
            dynamicFilter.decideMirrorEntryRedirect("https://futbollibrelat.net/home", isAdBlockEnabled = true, currentHopCount = 2)
        )
        assertEquals(
            FilterDecision.BLOCK,
            dynamicFilter.decideMirrorEntryRedirect("https://futbollibrelat.net/home", isAdBlockEnabled = true, currentHopCount = 3)
        )
        assertEquals(
            FilterDecision.BLOCK,
            dynamicFilter.decideMirrorEntryRedirect("https://popads.net/go", isAdBlockEnabled = true, currentHopCount = 0)
        )
        assertEquals(
            FilterDecision.BLOCK,
            dynamicFilter.decideMirrorEntryRedirect("http://futbollibrelat.net/", isAdBlockEnabled = false, currentHopCount = 0)
        )
    }

    @Test
    fun sessionAllowedHostsTemporarilyAllowNavigationAndNewWindowUntilRevokedOrCleared() {
        val dynamicFilter = RequestFilter(blocklist)
        val targetCanal = "https://futbollibrelat.net/canal"
        val targetWww = "https://www.futbollibrelat.net/partido"
        val targetSub = "https://embed.futbollibrelat.net/live"

        assertEquals(
            FilterDecision.BLOCK,
            dynamicFilter.decideNavigation(targetCanal, isForMainFrame = true, isAdBlockEnabled = true)
        )

        dynamicFilter.allowSessionHost("www.futbollibrelat.net")

        assertEquals(
            FilterDecision.ALLOW,
            dynamicFilter.decideNavigation(targetCanal, isForMainFrame = true, isAdBlockEnabled = true)
        )
        assertEquals(
            FilterDecision.ALLOW,
            dynamicFilter.decideNavigation(targetWww, isForMainFrame = true, isAdBlockEnabled = true)
        )
        assertEquals(
            FilterDecision.ALLOW,
            dynamicFilter.decideNavigation(targetSub, isForMainFrame = true, isAdBlockEnabled = true)
        )
        assertEquals(
            FilterDecision.ALLOW,
            dynamicFilter.decideNewWindow(
                targetUrl = targetSub,
                currentMainUrl = "https://futbollibrelat.net/",
                isUserGesture = true,
                isAdBlockEnabled = true
            )
        )
        assertEquals(
            FilterDecision.BLOCK,
            dynamicFilter.decideNavigation("https://bc.game/", isForMainFrame = true, isAdBlockEnabled = true)
        )

        dynamicFilter.revokeSessionHost("futbollibrelat.net")
        assertEquals(
            FilterDecision.BLOCK,
            dynamicFilter.decideNavigation(targetCanal, isForMainFrame = true, isAdBlockEnabled = true)
        )

        dynamicFilter.allowSessionHost("futbollibrelat.net")
        assertEquals(
            FilterDecision.ALLOW,
            dynamicFilter.decideNavigation(targetCanal, isForMainFrame = true, isAdBlockEnabled = true)
        )
        dynamicFilter.clearSessionAllowedHosts()
        assertEquals(
            FilterDecision.BLOCK,
            dynamicFilter.decideNavigation(targetCanal, isForMainFrame = true, isAdBlockEnabled = true)
        )
    }
}
