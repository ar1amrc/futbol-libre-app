package com.futbolencasa.tv.web

import android.graphics.Bitmap
import android.graphics.Color
import android.os.Handler
import android.os.Looper
import android.os.Message
import android.view.View
import android.webkit.PermissionRequest
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import com.futbolencasa.tv.domain.MediaPermissionPolicy

class TvWebChromeClient(
    private val onProgressChanged: (Int) -> Unit,
    private val onShowFullscreen: (View) -> Unit,
    private val onHideFullscreen: () -> Unit,
    private val onNewWindowRequested: (String) -> Unit = {}
) : WebChromeClient() {

    private class PendingTransport(
        val webView: WebView,
        var timeoutRunnable: Runnable? = null,
        var completed: Boolean = false
    )

    private val mainHandler = Handler(Looper.getMainLooper())
    private val pendingTransports = mutableSetOf<PendingTransport>()
    private var customView: View? = null
    private var customViewCallback: CustomViewCallback? = null

    val isFullscreenActive: Boolean
        get() = customView != null

    override fun onProgressChanged(view: WebView?, newProgress: Int) {
        super.onProgressChanged(view, newProgress)
        onProgressChanged(newProgress)
    }

    override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
        if (view == null || customView != null) {
            callback?.onCustomViewHidden()
            return
        }
        customView = view
        customViewCallback = callback
        onShowFullscreen(view)
    }

    override fun onHideCustomView() {
        if (customView == null) {
            return
        }
        customView = null
        customViewCallback?.onCustomViewHidden()
        customViewCallback = null
        onHideFullscreen()
    }

    fun exitFullscreen() {
        if (customView != null) {
            onHideCustomView()
        }
    }

    override fun onCreateWindow(
        view: WebView?,
        isDialog: Boolean,
        isUserGesture: Boolean,
        resultMsg: Message?
    ): Boolean {
        if (!isUserGesture || view == null || resultMsg == null) {
            return false
        }
        val transport = resultMsg.obj as? WebView.WebViewTransport ?: return false

        val transportWebView = WebView(view.context).apply {
            settings.javaScriptEnabled = false
            settings.allowFileAccess = false
            settings.allowContentAccess = false
            settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            setDownloadListener { _, _, _, _, _ -> }
        }
        val pending = PendingTransport(transportWebView)
        val timeoutRunnable = Runnable { disposeTransport(pending) }
        pending.timeoutRunnable = timeoutRunnable
        pendingTransports.add(pending)

        transportWebView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(
                w: WebView?,
                request: WebResourceRequest?
            ): Boolean {
                val targetUrl = request?.url?.toString()
                if (targetUrl.isNullOrBlank() || targetUrl == ABOUT_BLANK_URL) {
                    return false
                }
                dispatchAndDispose(pending, targetUrl)
                return true
            }

            override fun onPageStarted(w: WebView?, url: String?, favicon: Bitmap?) {
                super.onPageStarted(w, url, favicon)
                if (!url.isNullOrBlank() && url != ABOUT_BLANK_URL) {
                    w?.stopLoading()
                    dispatchAndDispose(pending, url)
                }
            }
        }

        mainHandler.postDelayed(timeoutRunnable, TRANSPORT_TIMEOUT_MS)
        transport.webView = transportWebView
        resultMsg.sendToTarget()
        return true
    }

    fun destroyPendingWindows() {
        pendingTransports.toList().forEach(::disposeTransport)
    }

    private fun dispatchAndDispose(pending: PendingTransport, url: String) {
        if (pending.completed) {
            return
        }
        disposeTransport(pending)
        onNewWindowRequested(url)
    }

    private fun disposeTransport(pending: PendingTransport) {
        if (pending.completed) {
            return
        }
        pending.completed = true
        pending.timeoutRunnable?.let { mainHandler.removeCallbacks(it) }
        pending.timeoutRunnable = null
        pendingTransports.remove(pending)
        try {
            pending.webView.stopLoading()
            pending.webView.webViewClient = WebViewClient()
            pending.webView.destroy()
        } catch (_: Throwable) {
        }
    }

    override fun onPermissionRequest(request: PermissionRequest?) {
        if (request == null) {
            return
        }
        val allowed = MediaPermissionPolicy.allowedResources(request.resources)
        if (allowed.isNotEmpty()) {
            request.grant(allowed.toTypedArray())
        } else {
            request.deny()
        }
    }

    override fun getDefaultVideoPoster(): Bitmap =
        Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.BLACK)
        }

    private companion object {
        private const val ABOUT_BLANK_URL = "about:blank"
        private const val TRANSPORT_TIMEOUT_MS = 2_000L
    }
}
