package com.futbolencasa.tv.web

import android.graphics.Bitmap
import android.graphics.Color
import android.os.Message
import android.view.View
import android.webkit.PermissionRequest
import android.webkit.WebChromeClient
import android.webkit.WebView
import com.futbolencasa.tv.domain.MediaPermissionPolicy

class TvWebChromeClient(
    private val onProgressChanged: (Int) -> Unit,
    private val onShowFullscreen: (View) -> Unit,
    private val onHideFullscreen: () -> Unit
) : WebChromeClient() {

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
    ): Boolean = false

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
}
