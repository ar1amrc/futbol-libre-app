package com.futbolencasa.tv.web

import android.graphics.Bitmap
import android.net.http.SslError
import android.webkit.SslErrorHandler
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import com.futbolencasa.tv.domain.RequestFilter
import com.futbolencasa.tv.domain.UrlValidator
import com.futbolencasa.tv.domain.model.FilterDecision
import java.io.ByteArrayInputStream

class TvWebViewClient(
    private val requestFilter: RequestFilter,
    private val isAdBlockEnabled: () -> Boolean,
    private val onLoadingChanged: (Boolean) -> Unit,
    private val onMainFrameLoaded: () -> Unit,
    private val onMainFrameError: (WebError) -> Unit
) : WebViewClient() {

    private var mainFrameFailed = false
    var currentMainUrl: String? = null
        private set

    fun prepareLoad(url: String) {
        mainFrameFailed = false
        currentMainUrl = url
    }

    override fun shouldOverrideUrlLoading(
        view: WebView?,
        request: WebResourceRequest?
    ): Boolean {
        val targetUrl = request?.url?.toString()
        val isMainFrame = request?.isForMainFrame ?: true
        return requestFilter.decideNavigation(
            rawUrl = targetUrl,
            isForMainFrame = isMainFrame,
            isAdBlockEnabled = isAdBlockEnabled()
        ) == FilterDecision.BLOCK
    }

    override fun shouldInterceptRequest(
        view: WebView?,
        request: WebResourceRequest?
    ): WebResourceResponse? {
        val resourceUrl = request?.url?.toString()
        if (requestFilter.decideResource(resourceUrl, isAdBlockEnabled()) == FilterDecision.BLOCK) {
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
        mainFrameFailed = false
        currentMainUrl = url
        onLoadingChanged(true)
    }

    override fun onPageFinished(view: WebView?, url: String?) {
        super.onPageFinished(view, url)
        onLoadingChanged(false)
        if (!mainFrameFailed) {
            onMainFrameLoaded()
        }
    }

    override fun onReceivedError(
        view: WebView?,
        request: WebResourceRequest?,
        error: WebResourceError?
    ) {
        super.onReceivedError(view, request, error)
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
        val failingUrl = error?.url
        if (failingUrl == null || failingUrl == currentMainUrl || failingUrl == view?.url) {
            mainFrameFailed = true
            onMainFrameError(WebError.Ssl)
        }
    }
}
