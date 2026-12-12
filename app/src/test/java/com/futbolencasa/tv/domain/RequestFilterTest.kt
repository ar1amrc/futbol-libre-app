package com.futbolencasa.tv.domain

import com.futbolencasa.tv.domain.model.FilterDecision
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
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
            filter.decideNavigation("https://tarjetaroja.pics/", isForMainFrame = true, isAdBlockEnabled = true)
        )
        assertEquals(
            FilterDecision.ALLOW,
            filter.decideNavigation("https://www.tarjetaroja.pics/x", isForMainFrame = true, isAdBlockEnabled = true)
        )
        assertEquals(
            FilterDecision.ALLOW,
            filter.decideNavigation("https://tarjetaroja.loan/stream/espn", isForMainFrame = true, isAdBlockEnabled = true)
        )
        assertEquals(
            FilterDecision.ALLOW,
            filter.decideNavigation("https://futbolvivo.tv/", isForMainFrame = true, isAdBlockEnabled = true)
        )
        assertEquals(
            FilterDecision.ALLOW,
            filter.decideNavigation("https://futbolalvivo.com/", isForMainFrame = true, isAdBlockEnabled = true)
        )
        assertEquals(
            FilterDecision.ALLOW,
            filter.decideNavigation("https://futbollibre.ws/", isForMainFrame = true, isAdBlockEnabled = true)
        )
        assertEquals(
            FilterDecision.ALLOW,
            filter.decideNavigation("https://tarjetaroja.blog/", isForMainFrame = true, isAdBlockEnabled = true)
        )
        assertEquals(
            FilterDecision.ALLOW,
            filter.decideNavigation("https://pirlotvonine.net/", isForMainFrame = true, isAdBlockEnabled = true)
        )
        assertEquals(
            FilterDecision.ALLOW,
            filter.decideNavigation("https://www.pirlotvlive.click/", isForMainFrame = true, isAdBlockEnabled = true)
        )
        assertEquals(
            FilterDecision.ALLOW,
            filter.decideNavigation("https://www.pirlotvweb.online/", isForMainFrame = true, isAdBlockEnabled = true)
        )
        assertEquals(
            FilterDecision.ALLOW,
            filter.decideNavigation("https://librefutbol.com.es/", isForMainFrame = true, isAdBlockEnabled = true)
        )
        assertEquals(
            FilterDecision.ALLOW,
            filter.decideNavigation("https://rojadirectatv.direct/", isForMainFrame = true, isAdBlockEnabled = true)
        )
        assertEquals(
            FilterDecision.ALLOW,
            filter.decideNavigation("https://www.rojadirectatvlive.click/", isForMainFrame = true, isAdBlockEnabled = true)
        )
        assertEquals(
            FilterDecision.ALLOW,
            filter.decideNavigation("https://www.rojadirectv.sbs/", isForMainFrame = true, isAdBlockEnabled = true)
        )
        assertEquals(
            FilterDecision.ALLOW,
            filter.decideNavigation("https://pelotas.pro/", isForMainFrame = true, isAdBlockEnabled = true)
        )
        assertEquals(
            FilterDecision.ALLOW,
            filter.decideNavigation("https://pelotalibretv.my/", isForMainFrame = true, isAdBlockEnabled = true)
        )
        assertEquals(
            FilterDecision.ALLOW,
            filter.decideNavigation("https://vivogoal.space/", isForMainFrame = true, isAdBlockEnabled = true)
        )
        assertEquals(
            FilterDecision.ALLOW,
            filter.decideNavigation("https://vivogol.space/", isForMainFrame = true, isAdBlockEnabled = true)
        )

        assertEquals(
            FilterDecision.BLOCK,
            filter.decideNavigation("https://eviltarjetaroja.pics/", isForMainFrame = true, isAdBlockEnabled = true)
        )
        assertEquals(
            FilterDecision.BLOCK,
            filter.decideNavigation("https://tarjetaroja.pics.evil.com/", isForMainFrame = true, isAdBlockEnabled = true)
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

    @Test
    fun adUrlPatternDetectionBlocksRotatingPopunderUrlsWithoutBlockingLegitimateLinks() {
        val dynamicFilter = RequestFilter(blocklist)

        assertTrue(dynamicFilter.isKnownAdUrlPattern("https://random-ad.xyz/4/abc?sub3=invoke_layer"))
        assertTrue(dynamicFilter.isKnownAdUrlPattern("https://greatdexchange.com/jump/next.php?r=12326162"))
        assertTrue(dynamicFilter.isKnownAdUrlPattern("https://nznoaaa1.com/click?trvid=17987"))
        assertTrue(
            dynamicFilter.isKnownAdUrlPattern(
                "https://realizationnewestfangs.com/q3yj0q0s?mtbpbw=27&sub3=invoke_layer"
            )
        )
        assertTrue(
            dynamicFilter.isKnownAdUrlPattern(
                "https://rotator.example/x?refer=a&scrWidth=960&scrHeight=540"
            )
        )
        assertTrue(
            dynamicFilter.isKnownAdUrlPattern(
                "https://pub-9746c45096d24b90b61b3fe2fac89c85.r2.dev/aclib.js"
            )
        )
        assertTrue(
            dynamicFilter.isKnownAdUrlPattern(
                "https://yamaexchange.com/script/suurl5.php?r=11345998"
            )
        )
        assertTrue(
            dynamicFilter.isKnownAdUrlPattern(
                "https://luugy.com/5/12259330/?oo=1&js_build=iclick-v1.2041.0"
            )
        )
        assertTrue(
            dynamicFilter.isKnownAdUrlPattern(
                "https://spendsdetachment.com/pixel/ase"
            )
        )
        assertTrue(
            dynamicFilter.isKnownAdUrlPattern(
                "https://usrpubtrck.com/ut/hb.php?cb=0.88"
            )
        )
        assertTrue(
            dynamicFilter.isKnownAdUrlPattern(
                "https://therocketlanguages.com/9/abc?uido=01a26b60"
            )
        )
        assertTrue(
            dynamicFilter.isKnownAdUrlPattern(
                "https://avegogglerequest.com/46f04a69/invoke.js"
            )
        )
        assertTrue(
            dynamicFilter.isKnownAdUrlPattern(
                "https://portalfluently.com/sfp.js"
            )
        )

        assertFalse(
            dynamicFilter.isKnownAdUrlPattern(
                "https://tarjetaroja.blog/reproducir/?url=https%3A%2F%2Fla18tv.su%2Fvivo%2Fcanal.php"
            )
        )
        assertFalse(
            dynamicFilter.isKnownAdUrlPattern(
                "https://vivogol.space/latin/latin.html?p=latin&d=vivogol.space&id=2869"
            )
        )
        assertFalse(
            dynamicFilter.isKnownAdUrlPattern(
                "https://cdn.jsdelivr.net/npm/@clappr/player@0.8.0/dist/clappr.min.js"
            )
        )
        assertFalse(
            dynamicFilter.isKnownAdUrlPattern(
                "https://la18tv.su/vivo/canal.php?stream=espn2"
            )
        )
        assertFalse(
            dynamicFilter.isKnownAdUrlPattern(
                "https://mia.cdnbye.net/v1/channel"
            )
        )

        assertEquals(
            FilterDecision.BLOCK,
            dynamicFilter.decideResource(
                "https://unknown-ad-network.example/4/item?sub3=invoke_layer",
                isAdBlockEnabled = true
            )
        )
        assertEquals(
            FilterDecision.BLOCK,
            dynamicFilter.decideResource(
                "https://realizationnewestfangs.com/q3yj0q0s?mtbpbw=27&sub3=invoke_layer",
                isAdBlockEnabled = true
            )
        )
        assertEquals(
            FilterDecision.BLOCK,
            dynamicFilter.decideResource(
                "https://rotator.example/x?refer=a&scrWidth=960&scrHeight=540",
                isAdBlockEnabled = true
            )
        )
        assertEquals(
            FilterDecision.BLOCK,
            dynamicFilter.decideResource(
                "https://pub-9746c45096d24b90b61b3fe2fac89c85.r2.dev/aclib.js",
                isAdBlockEnabled = true
            )
        )
        assertEquals(
            FilterDecision.BLOCK,
            dynamicFilter.decideResource(
                "https://rapidadexchange.com/script/suurl5.php?r=11410390",
                isAdBlockEnabled = true
            )
        )
        assertEquals(
            FilterDecision.ALLOW,
            dynamicFilter.decideResource(
                "https://cdn.jsdelivr.net/npm/@clappr/player@0.8.0/dist/clappr.min.js",
                isAdBlockEnabled = true
            )
        )
        assertEquals(
            FilterDecision.ALLOW,
            dynamicFilter.decideResource(
                "https://la18tv.su/vivo/canal.php?stream=espn2",
                isAdBlockEnabled = true
            )
        )
        assertEquals(
            FilterDecision.ALLOW,
            dynamicFilter.decideResource(
                "https://mia.cdnbye.net/v1/channel",
                isAdBlockEnabled = true
            )
        )
        assertEquals(
            FilterDecision.BLOCK,
            dynamicFilter.decideNewWindow(
                targetUrl = "https://unknown-ad-network.example/jump/next.php?r=999",
                currentMainUrl = "https://pirlotv.la/canal-22.php",
                isUserGesture = true,
                isAdBlockEnabled = true
            )
        )
        assertEquals(
            FilterDecision.BLOCK,
            dynamicFilter.decideNewWindow(
                targetUrl = "https://rotator.example/x?refer=a&scrWidth=960&scrHeight=540",
                currentMainUrl = "https://futbollibre.ws/",
                isUserGesture = true,
                isAdBlockEnabled = true
            )
        )
        assertEquals(
            FilterDecision.BLOCK,
            dynamicFilter.decideMirrorEntryRedirect(
                rawUrl = "https://unknown-ad-network.example/click?trvid=123",
                isAdBlockEnabled = true,
                currentHopCount = 0
            )
        )
        assertEquals(
            FilterDecision.ALLOW,
            dynamicFilter.decideNewWindow(
                targetUrl = "https://vivogol.space/latin/latin.html?p=latin&d=vivogol.space&id=2869&ref=futbolalvivo.com",
                currentMainUrl = "https://futbolalvivo.com/",
                isUserGesture = true,
                isAdBlockEnabled = true
            )
        )
    }

    @Test
    fun isEligibleExternalLinkCandidateFiltersOutAdsInsecureAndKnownSites() {
        val dynamicFilter = RequestFilter(blocklist)
        val mainUrl = "https://tarjetaroja.pics/"

        assertTrue(
            dynamicFilter.isEligibleExternalLinkCandidate(
                rawUrl = "https://newplayer.space/match/1",
                currentMainUrl = mainUrl,
                isUserGesture = true,
                isAdBlockEnabled = true
            )
        )
        assertFalse(
            dynamicFilter.isEligibleExternalLinkCandidate(
                rawUrl = "https://newplayer.space/match/1",
                currentMainUrl = mainUrl,
                isUserGesture = false,
                isAdBlockEnabled = true
            )
        )
        assertFalse(
            dynamicFilter.isEligibleExternalLinkCandidate(
                rawUrl = "https://popads.net/go",
                currentMainUrl = mainUrl,
                isUserGesture = true,
                isAdBlockEnabled = true
            )
        )
        assertFalse(
            dynamicFilter.isEligibleExternalLinkCandidate(
                rawUrl = "https://unknown-rotating.example/click?trvid=17987",
                currentMainUrl = mainUrl,
                isUserGesture = true,
                isAdBlockEnabled = true
            )
        )
        assertFalse(
            dynamicFilter.isEligibleExternalLinkCandidate(
                rawUrl = "https://realizationnewestfangs.com/q3yj0q0s?mtbpbw=27&sub3=invoke_layer",
                currentMainUrl = mainUrl,
                isUserGesture = true,
                isAdBlockEnabled = true
            )
        )
        assertFalse(
            dynamicFilter.isEligibleExternalLinkCandidate(
                rawUrl = "https://rotator.example/x?refer=a&scrWidth=960&scrHeight=540",
                currentMainUrl = mainUrl,
                isUserGesture = true,
                isAdBlockEnabled = true
            )
        )
        assertFalse(
            dynamicFilter.isEligibleExternalLinkCandidate(
                rawUrl = "http://newplayer.space/match/1",
                currentMainUrl = mainUrl,
                isUserGesture = true,
                isAdBlockEnabled = true
            )
        )
        assertFalse(
            dynamicFilter.isEligibleExternalLinkCandidate(
                rawUrl = "https://vivogol.space/match/1",
                currentMainUrl = mainUrl,
                isUserGesture = true,
                isAdBlockEnabled = true
            )
        )
    }
}
