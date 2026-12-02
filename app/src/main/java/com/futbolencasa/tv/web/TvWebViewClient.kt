package com.futbolencasa.tv.web

import android.graphics.Bitmap
import android.net.http.SslError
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
        if (url == "about:blank") {
            return
        }
        if (BuildConfig.DEBUG) {
            Log.d(TAG, "onPageStarted url=$url")
        }
        mainFrameFailed = false
        currentMainUrl = url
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

    private companion object {
        private const val TAG = "TvWebView"
    }
}
