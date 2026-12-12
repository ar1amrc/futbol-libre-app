package com.futbolencasa.tv.web

import android.graphics.Bitmap
import android.net.http.SslError
import android.os.SystemClock
import android.util.Log
import android.webkit.SslErrorHandler
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import com.futbolencasa.tv.BuildConfig
import com.futbolencasa.tv.domain.RequestFilter
import com.futbolencasa.tv.domain.UrlValidator
import com.futbolencasa.tv.domain.model.FilterDecision
import java.io.ByteArrayInputStream

class TvWebViewClient(
    private val requestFilter: RequestFilter,
    private val isAdBlockEnabled: () -> Boolean,
    private val onLoadingChanged: (Boolean) -> Unit,
    private val onMainFrameLoaded: () -> Unit,
    private val onMainFrameError: (WebError) -> Unit,
    private val onMirrorRedirectLoaded: (originUrl: String, finalUrl: String) -> Unit = { _, _ -> },
    private val onBlockedExternalMainNavigation: (targetUrl: String) -> Unit = {}
) : WebViewClient() {

    private var mainFrameFailed = false
    private var entryMirrorUrl: String? = null
    private var entryRedirectActive = false
    private var entryRedirectHops = 0
    private var entryPreparedAtMs = 0L
    private var resolvedRedirectUrl: String? = null
    private val debugLoggedHosts = java.util.Collections.synchronizedSet(HashSet<String>())
    var currentMainUrl: String? = null
        private set

    fun prepareLoad(url: String, allowEntryRedirect: Boolean = false) {
        mainFrameFailed = false
        currentMainUrl = url
        entryMirrorUrl = url
        entryRedirectActive = allowEntryRedirect
        entryRedirectHops = 0
        entryPreparedAtMs = SystemClock.elapsedRealtime()
        resolvedRedirectUrl = null
        debugLoggedHosts.clear()
    }

    override fun shouldOverrideUrlLoading(
        view: WebView?,
        request: WebResourceRequest?
    ): Boolean {
        val targetUrl = request?.url?.toString()
        val isMainFrame = request?.isForMainFrame ?: true
        if (isMainFrame && request?.hasGesture() == true) {
            entryRedirectActive = false
        }
        if (isMainFrame && entryRedirectActive) {
            val isServerRedirect = request?.isRedirect == true
            val isEarlyLandingRedirect = request?.hasGesture() == false &&
                (SystemClock.elapsedRealtime() - entryPreparedAtMs) <= ENTRY_CLIENT_REDIRECT_WINDOW_MS
            if ((isServerRedirect || isEarlyLandingRedirect) &&
                requestFilter.decideMirrorEntryRedirect(
                    rawUrl = targetUrl,
                    isAdBlockEnabled = isAdBlockEnabled(),
                    currentHopCount = entryRedirectHops
                ) == FilterDecision.ALLOW
            ) {
                entryRedirectHops++
                requestFilter.allowSessionHost(UrlValidator.extractHost(targetUrl))
                resolvedRedirectUrl = targetUrl
                if (BuildConfig.DEBUG) {
                    Log.d(
                        TAG,
                        "mirrorEntryRedirect ALLOW hop=$entryRedirectHops target=$targetUrl origin=$entryMirrorUrl"
                    )
                }
                return false
            }
        }
        val decision = requestFilter.decideNavigation(
            rawUrl = targetUrl,
            isForMainFrame = isMainFrame,
            isAdBlockEnabled = isAdBlockEnabled()
        )
        if (decision == FilterDecision.BLOCK &&
            isMainFrame &&
            request?.hasGesture() == true &&
            targetUrl != null &&
            requestFilter.isEligibleExternalLinkCandidate(
                rawUrl = targetUrl,
                currentMainUrl = currentMainUrl ?: view?.url,
                isUserGesture = true,
                isAdBlockEnabled = isAdBlockEnabled()
            )
        ) {
            onBlockedExternalMainNavigation(targetUrl)
        }
        return decision == FilterDecision.BLOCK
    }

    override fun shouldInterceptRequest(
        view: WebView?,
        request: WebResourceRequest?
    ): WebResourceResponse? {
        val resourceUrl = request?.url?.toString()
        val decision = requestFilter.decideResource(resourceUrl, isAdBlockEnabled())
        if (BuildConfig.DEBUG && resourceUrl != null) {
            val host = UrlValidator.extractHost(resourceUrl)
            if (host != null) {
                if (decision == FilterDecision.BLOCK) {
                    if (debugLoggedHosts.add("B:$host")) {
                        Log.d(TAG, "res BLOCK host=$host url=$resourceUrl")
                    }
                } else if (!UrlValidator.isSameSite(resourceUrl, currentMainUrl) &&
                    !hasStaticAssetExtension(resourceUrl) &&
                    debugLoggedHosts.add("A:$host")
                ) {
                    Log.d(TAG, "res ALLOW-3P host=$host url=$resourceUrl")
                }
            }
        }
        if (decision == FilterDecision.BLOCK) {
            return WebResourceResponse(
                "text/plain",
                "utf-8",
                ByteArrayInputStream(ByteArray(0))
            )
        }
        return super.shouldInterceptRequest(view, request)
    }

    override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
        super.onPageStarted(view, url, favicon)
        if (url == "about:blank") {
            return
        }
        if (BuildConfig.DEBUG) {
            Log.d(TAG, "onPageStarted url=$url")
        }
        debugLoggedHosts.clear()
        mainFrameFailed = false
        currentMainUrl = url
        if (entryRedirectActive &&
            url != null &&
            entryMirrorUrl != null &&
            !UrlValidator.isSameSite(entryMirrorUrl, url) &&
            resolvedRedirectUrl == null &&
            requestFilter.decideMirrorEntryRedirect(
                rawUrl = url,
                isAdBlockEnabled = isAdBlockEnabled(),
                currentHopCount = entryRedirectHops
            ) == FilterDecision.ALLOW
        ) {
            requestFilter.allowSessionHost(UrlValidator.extractHost(url))
            resolvedRedirectUrl = url
        }
        onLoadingChanged(true)
    }

    override fun onPageFinished(view: WebView?, url: String?) {
        super.onPageFinished(view, url)
        if (url == "about:blank") {
            return
        }
        if (BuildConfig.DEBUG) {
            Log.d(TAG, "onPageFinished url=$url mainFrameFailed=$mainFrameFailed")
        }
        onLoadingChanged(false)
        val pendingOrigin = entryMirrorUrl
        val pendingResolved = resolvedRedirectUrl
        entryRedirectActive = false
        resolvedRedirectUrl = null
        if (!mainFrameFailed) {
            onMainFrameLoaded()
            if (pendingResolved != null && pendingOrigin != null) {
                onMirrorRedirectLoaded(pendingOrigin, url ?: pendingResolved)
            }
        }
    }

    override fun onReceivedError(
        view: WebView?,
        request: WebResourceRequest?,
        error: WebResourceError?
    ) {
        super.onReceivedError(view, request, error)
        if (BuildConfig.DEBUG) {
            Log.d(
                TAG,
                "onReceivedError mainFrame=${request?.isForMainFrame} code=${error?.errorCode} desc=${error?.description} url=${request?.url}"
            )
        }
        if (request?.isForMainFrame == true) {
            mainFrameFailed = true
            onMainFrameError(WebError.Network(error?.errorCode ?: -1))
        }
    }

    override fun onReceivedHttpError(
        view: WebView?,
        request: WebResourceRequest?,
        errorResponse: WebResourceResponse?
    ) {
        super.onReceivedHttpError(view, request, errorResponse)
        if (BuildConfig.DEBUG) {
            Log.d(
                TAG,
                "onReceivedHttpError mainFrame=${request?.isForMainFrame} status=${errorResponse?.statusCode} url=${request?.url}"
            )
        }
        if (request?.isForMainFrame == true &&
            errorResponse != null &&
            UrlValidator.isHttpErrorStatus(errorResponse.statusCode)
        ) {
            mainFrameFailed = true
            onMainFrameError(WebError.Http(errorResponse.statusCode))
        }
    }

    override fun onReceivedSslError(
        view: WebView?,
        handler: SslErrorHandler?,
        error: SslError?
    ) {
        handler?.cancel()
        if (BuildConfig.DEBUG) {
            Log.d(TAG, "onReceivedSslError primaryError=${error?.primaryError} url=${error?.url}")
        }
        val failingUrl = error?.url
        if (failingUrl == null || failingUrl == currentMainUrl || failingUrl == view?.url) {
            mainFrameFailed = true
            onMainFrameError(WebError.Ssl)
        }
    }

    private fun hasStaticAssetExtension(rawUrl: String): Boolean {
        val path = rawUrl.substringBefore('?').substringBefore('#').lowercase(java.util.Locale.ROOT)
        return STATIC_ASSET_EXTENSIONS.any { path.endsWith(it) }
    }

    private companion object {
        private const val TAG = "TvWebView"
        private const val ENTRY_CLIENT_REDIRECT_WINDOW_MS = 3_000L
        private val STATIC_ASSET_EXTENSIONS = listOf(
            ".png", ".jpg", ".jpeg", ".webp", ".gif", ".svg", ".ico",
            ".css", ".woff", ".woff2", ".ttf",
            ".ts", ".m3u8", ".mp4", ".m4s", ".webm", ".aac"
        )
    }
}
