package com.futbolencasa.tv.ui

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.graphics.Color
import android.graphics.Typeface
import android.net.VpnService
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.util.TypedValue
import android.view.Gravity
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.SurfaceView
import android.view.TextureView
import android.view.View
import android.view.ViewGroup
import android.view.ViewTreeObserver
import android.view.WindowManager
import android.webkit.CookieManager
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.futbolencasa.tv.BuildConfig
import com.futbolencasa.tv.R
import com.futbolencasa.tv.data.BlocklistRepository
import com.futbolencasa.tv.data.MirrorHealthChecker
import com.futbolencasa.tv.data.MirrorRepository
import com.futbolencasa.tv.data.RemoteMirrorsSyncResult
import com.futbolencasa.tv.data.RemoteSyncResult
import com.futbolencasa.tv.data.WarpConnectResult
import com.futbolencasa.tv.data.WarpRegistrationClient
import com.futbolencasa.tv.data.WarpRegistrationResult
import com.futbolencasa.tv.data.WarpRepository
import com.futbolencasa.tv.data.WarpTunnelController
import com.futbolencasa.tv.domain.AutoFullscreenPolicy
import com.futbolencasa.tv.domain.AutoFullscreenState
import com.futbolencasa.tv.domain.BackLongPressPolicy
import com.futbolencasa.tv.domain.BackPressDecision
import com.futbolencasa.tv.domain.BackPressState
import com.futbolencasa.tv.domain.BlocklistDomainError
import com.futbolencasa.tv.domain.BlocklistMutationResult
import com.futbolencasa.tv.domain.CursorController
import com.futbolencasa.tv.domain.CursorDirection
import com.futbolencasa.tv.domain.CursorState
import com.futbolencasa.tv.domain.DesktopUserAgent
import com.futbolencasa.tv.domain.DeviceCompatibilityProfile
import com.futbolencasa.tv.domain.DevicePlatformPolicy
import com.futbolencasa.tv.domain.ExternalAttemptState
import com.futbolencasa.tv.domain.ExternalWindowPromptPolicy
import com.futbolencasa.tv.domain.FullscreenTriggerResult
import com.futbolencasa.tv.domain.MirrorMutationResult
import com.futbolencasa.tv.domain.MirrorRedirectPolicy
import com.futbolencasa.tv.domain.MirrorValidationError
import com.futbolencasa.tv.domain.PendingExternalLinkCandidate
import com.futbolencasa.tv.domain.PendingRedirectCandidate
import com.futbolencasa.tv.domain.RemoteKeyMapper
import com.futbolencasa.tv.domain.RequestFilter
import com.futbolencasa.tv.domain.UpdateChecker
import com.futbolencasa.tv.domain.UrlValidator
import com.futbolencasa.tv.domain.ViewerKeyState
import com.futbolencasa.tv.domain.model.FilterDecision
import com.futbolencasa.tv.domain.model.RemoteAction
import com.futbolencasa.tv.domain.model.RemoteKey
import com.futbolencasa.tv.domain.model.WarpTunnelState
import com.futbolencasa.tv.web.AdOverlayNeutralizerScript
import com.futbolencasa.tv.web.FullscreenScript
import com.futbolencasa.tv.web.TvLayoutStyleScript
import com.futbolencasa.tv.web.TvWebChromeClient
import com.futbolencasa.tv.web.TvWebViewClient
import com.futbolencasa.tv.web.WebError
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

class MainActivity : Activity() {

    private lateinit var webView: WebView
    private lateinit var fullscreenContainer: FrameLayout
    private lateinit var loadingBar: ProgressBar
    private lateinit var cursorOverlay: CursorOverlayView
    private lateinit var errorOverlay: LinearLayout
    private lateinit var errorTitle: TextView
    private lateinit var errorDetail: TextView
    private lateinit var retryButton: Button
    private lateinit var errorNextMirrorButton: Button
    private lateinit var errorHomeButton: Button
    private lateinit var errorWarpButton: Button
    private lateinit var quickMenuOverlay: FrameLayout
    private lateinit var menuReloadButton: Button
    private lateinit var menuHomeButton: Button
    private lateinit var menuSettingsButton: Button
    private lateinit var menuFullscreenNowButton: Button
    private lateinit var menuAutoFullscreenButton: Button
    private lateinit var menuCursorButton: Button
    private lateinit var menuAdBlockButton: Button
    private lateinit var menuWarpButton: Button
    private lateinit var menuExitButton: Button
    private lateinit var redirectConfirmOverlay: FrameLayout
    private lateinit var redirectConfirmTitle: TextView
    private lateinit var redirectConfirmDetail: TextView
    private lateinit var redirectAddButton: Button
    private lateinit var redirectBlockButton: Button
    private lateinit var redirectCloseButton: Button
    private lateinit var exitHintBanner: TextView

    private lateinit var mirrorRepository: MirrorRepository
    private lateinit var blocklistRepository: BlocklistRepository
    private lateinit var warpRepository: WarpRepository
    private lateinit var requestFilter: RequestFilter
    private lateinit var tvWebViewClient: TvWebViewClient
    private lateinit var tvWebChromeClient: TvWebChromeClient
    private lateinit var updateFlowController: UpdateFlowController

    private val mainHandler = Handler(Looper.getMainLooper())
    private val blocklistSyncExecutor: ExecutorService = Executors.newSingleThreadExecutor()
    private val mirrorsMaintenanceExecutor: ExecutorService = Executors.newSingleThreadExecutor()
    private val warpRegistrationExecutor: ExecutorService = Executors.newSingleThreadExecutor()
    private val mirrorHealthChecker = MirrorHealthChecker()
    private val warpRegistrationClient = WarpRegistrationClient()
    private val hideExitHintRunnable = Runnable { exitHintBanner.visibility = View.GONE }
    private val hideCursorRunnable = Runnable { cursorOverlay.visibility = View.GONE }
    private val autoFullscreenRunnable = Runnable { evaluateAutoFullscreen() }
    private val applyLayoutFixRunnable = Runnable { applyTvWebLayoutFix() }
    private val alignSurfaceRunnable = Runnable { alignFullscreenSurfaceChild() }
    private val modalTransparencyRecheckRunnable = Runnable { applyModalVideoTransparencyIfNeeded() }
    private val loadStartTimeoutRunnable = Runnable { handleLoadStartTimeout() }
    private val hideWebViewForFullscreenRunnable = Runnable {
        if (tvWebChromeClient.isFullscreenActive && isWebViewAvailable && !isDestroyed && !isFinishing) {
            webView.visibility = View.INVISIBLE
        }
    }
    private val backLongPressRunnable = Runnable { handleBackLongPressTimeout() }
    private val showRedirectPromptRunnable = Runnable { showPendingRedirectModalIfReady() }
    private val consumedKeyCodes = mutableSetOf<Int>()
    private val dismissedRedirectHosts = mutableSetOf<String>()

    private val deviceProfile: DeviceCompatibilityProfile by lazy {
        DevicePlatformPolicy.resolve(Build.MANUFACTURER, Build.MODEL, Build.PRODUCT)
    }

    @Volatile
    private var isAdBlockEnabled: Boolean = true
    private var isWarpRegistering: Boolean = false
    private var isAwaitingPageStart: Boolean = false
    private var isFixedVideoModalOpen: Boolean = false
    private var isWebViewAvailable: Boolean = true
    private var lastObservedWarpGeneration: Long = WarpTunnelController.getNetworkGeneration()
    private var backPressState: BackPressState = BackLongPressPolicy.reset()
    private var pendingRedirectCandidate: PendingRedirectCandidate? = null
    private var activeRedirectCandidate: PendingRedirectCandidate? = null
    private var externalAttemptState: ExternalAttemptState = ExternalAttemptState()
    private var activeExternalLinkCandidate: PendingExternalLinkCandidate? = null
    private var consumedRedirectBackPress: Boolean = false

    private val warpStateListener: (WarpTunnelState) -> Unit = {
        if (!isDestroyed && !isFinishing && isWebViewAvailable) {
            updateWarpUiState()
        }
    }
    private var autoFullscreenState: AutoFullscreenState = AutoFullscreenState()
    private var isCursorEnabled: Boolean = false
    private var cursorState: CursorState = CursorController.center(0, 0)
    private var activeMirrorUrl: String = UrlValidator.DEFAULT_HOME_URL
    private var pendingSettingsReturn: Boolean = false
    private var lastAttemptedUrl: String = UrlValidator.DEFAULT_HOME_URL
    private var lastRootBackPressMs: Long? = null
    private var savedScrollX: Int = 0
    private var savedScrollY: Int = 0

    private val fullscreenPreDrawListener = ViewTreeObserver.OnPreDrawListener {
        if (tvWebChromeClient.isFullscreenActive) {
            alignFullscreenSurfaceChild()
        }
        true
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        try {
            setContentView(R.layout.activity_main)
        } catch (_: Throwable) {
            isWebViewAvailable = false
            hideSystemBars()
            showMissingWebViewFallback()
            return
        }
        hideSystemBars()

        mirrorRepository = MirrorRepository(this)
        blocklistRepository = BlocklistRepository(this)
        warpRepository = WarpRepository(this)
        activeMirrorUrl = mirrorRepository.getActiveMirror().url

        bindViews()
        updateFlowController = UpdateFlowController(
            activity = this,
            rootView = findViewById(android.R.id.content),
            onVisibilityChanged = { visible ->
                if (visible) {
                    resetBackLongPressTracking()
                    hideExitHint()
                    hideCursorVisually()
                    cancelPendingAutoFullscreen()
                    cancelPendingRedirectPrompt()
                    updateWebViewFocusability()
                } else {
                    updateWebViewFocusability()
                    hideSystemBars()
                    when {
                        redirectConfirmOverlay.visibility == View.VISIBLE ->
                            redirectAddButton.post { redirectAddButton.requestFocus() }
                        quickMenuOverlay.visibility == View.VISIBLE ->
                            menuReloadButton.post { menuReloadButton.requestFocus() }
                        errorOverlay.visibility == View.VISIBLE ->
                            retryButton.post { retryButton.requestFocus() }
                        else -> webView.requestFocus()
                    }
                }
            },
            canShowAutoPrompt = {
                redirectConfirmOverlay.visibility != View.VISIBLE &&
                    UpdateChecker.shouldShowAutoPrompt(
                        isFullscreenVideo = tvWebChromeClient.isFullscreenActive,
                        isMenuOpen = quickMenuOverlay.visibility == View.VISIBLE,
                        isErrorVisible = errorOverlay.visibility == View.VISIBLE,
                        isSettingsOpen = pendingSettingsReturn,
                        isDismissedThisSession = false
                    )
            }
        )
        configureWebView()
        bindActions()
        WarpTunnelController.addListener(warpStateListener)
        WarpTunnelController.syncStateFromBackend()
        lastObservedWarpGeneration = WarpTunnelController.getNetworkGeneration()
        updateWarpUiState()
        val autoConnectWarp = shouldAutoConnectWarpOnStartup()
        if (BuildConfig.DEBUG) {
            Log.d(TAG, "onCreate autoConnectWarp=$autoConnectWarp activeMirror=$activeMirrorUrl")
        }
        if (autoConnectWarp) {
            startWarpBeforeInitialLoad()
        } else {
            startInitialViewerLoads()
        }
    }

    @Suppress("OVERRIDE_DEPRECATION")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQ_VPN_PERMISSION && isWebViewAvailable) {
            if (resultCode == RESULT_OK) {
                connectOrRegisterWarpFromViewer()
            } else {
                warpRepository.setAutoConnectEnabled(false)
                showTemporaryHint(R.string.warp_permission_denied)
                updateWarpUiState()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        hideSystemBars()
        if (!isWebViewAvailable) {
            return
        }
        webView.onResume()
        updateFlowController.onResume()
        WarpTunnelController.syncStateFromBackend()
        updateWarpUiState()
        val currentWarpGeneration = WarpTunnelController.getNetworkGeneration()
        val warpChangedInSettings = currentWarpGeneration != lastObservedWarpGeneration
        if (warpChangedInSettings) {
            lastObservedWarpGeneration = currentWarpGeneration
        }
        var reloadedForMirror = false
        if (pendingSettingsReturn) {
            pendingSettingsReturn = false
            val allowedHosts = mirrorRepository.getAllowedHosts()
            requestFilter.updateAllowedMirrorHosts(allowedHosts)
            requestFilter.updateBlocklist(blocklistRepository.getEffectiveBlocklist(allowedHosts))
            val latestActive = mirrorRepository.getActiveMirror()
            val shouldReload = mirrorRepository.consumePendingReload() ||
                UrlValidator.canonicalKey(latestActive.url) != UrlValidator.canonicalKey(activeMirrorUrl)
            activeMirrorUrl = latestActive.url
            if (shouldReload) {
                reloadedForMirror = true
                if (warpChangedInSettings) {
                    resetAndReloadAfterNetworkChange(activeMirrorUrl)
                } else {
                    loadSecureUrl(activeMirrorUrl, isMirrorEntry = true)
                }
            }
        }
        if (warpChangedInSettings && !reloadedForMirror) {
            resetAndReloadAfterNetworkChange()
        }
    }

    override fun onPause() {
        resetBackLongPressTracking()
        cancelPendingRedirectPrompt()
        cancelLoadStartWatchdog()
        if (isWebViewAvailable) {
            webView.onPause()
        }
        super.onPause()
    }

    override fun onDestroy() {
        resetBackLongPressTracking()
        cancelPendingRedirectPrompt()
        WarpTunnelController.removeListener(warpStateListener)
        blocklistSyncExecutor.shutdownNow()
        mirrorsMaintenanceExecutor.shutdownNow()
        warpRegistrationExecutor.shutdownNow()
        if (isFinishing) {
            WarpTunnelController.disconnectOnAppExit(this)
        }
        if (!isWebViewAvailable) {
            mainHandler.removeCallbacksAndMessages(null)
            super.onDestroy()
            return
        }
        updateFlowController.destroy()
        mainHandler.removeCallbacks(hideExitHintRunnable)
        mainHandler.removeCallbacks(hideCursorRunnable)
        cancelPendingLayoutFix()
        cancelPendingSurfaceAlignment()
        cancelPendingModalTransparencyRecheck()
        cancelLoadStartWatchdog()
        mainHandler.removeCallbacks(hideWebViewForFullscreenRunnable)
        cancelPendingAutoFullscreen()
        closeRedirectConfirmModal(restoreFocus = false)
        webView.setOnHierarchyChangeListener(null)
        if (webView.viewTreeObserver.isAlive) {
            webView.viewTreeObserver.removeOnPreDrawListener(fullscreenPreDrawListener)
        }
        tvWebChromeClient.exitFullscreen()
        tvWebChromeClient.destroyPendingWindows()
        (webView.parent as? ViewGroup)?.removeView(webView)
        webView.stopLoading()
        webView.webChromeClient = null
        webView.webViewClient = WebViewClient()
        webView.destroy()
        super.onDestroy()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            hideSystemBars()
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (!isWebViewAvailable) {
            return super.dispatchKeyEvent(event)
        }
        if (updateFlowController.isOverlayVisible) {
            if (KeyEventAdapter.isBackEquivalent(event.keyCode)) {
                if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
                    if (updateFlowController.handleBackPressed()) {
                        consumedKeyCodes.add(event.keyCode)
                        return true
                    }
                } else if (event.action == KeyEvent.ACTION_UP && consumedKeyCodes.remove(event.keyCode)) {
                    return true
                }
            }
            return super.dispatchKeyEvent(event)
        }
        if (redirectConfirmOverlay.visibility == View.VISIBLE) {
            if (KeyEventAdapter.isBackEquivalent(event.keyCode)) {
                if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
                    consumedRedirectBackPress = true
                    dismissRedirectConfirmModal()
                    return true
                } else if (event.action == KeyEvent.ACTION_UP && consumedRedirectBackPress) {
                    consumedRedirectBackPress = false
                    return true
                }
            }
            return super.dispatchKeyEvent(event)
        }

        val remoteKey = KeyEventAdapter.fromKeyCode(event.keyCode)
        if (remoteKey == RemoteKey.BACK) {
            return handleBackKeyEvent(event)
        }

        if (event.action == KeyEvent.ACTION_DOWN) {
            val isDirectionalKey = remoteKey == RemoteKey.UP ||
                remoteKey == RemoteKey.DOWN ||
                remoteKey == RemoteKey.LEFT ||
                remoteKey == RemoteKey.RIGHT

            if (event.repeatCount > 0 && !(isDirectionalKey && isCursorEnabled)) {
                if (event.keyCode in consumedKeyCodes) {
                    return true
                }
                return super.dispatchKeyEvent(event)
            }

            if (dispatchViewerRemoteKey(remoteKey, event.repeatCount)) {
                consumedKeyCodes.add(event.keyCode)
                return true
            }
        } else if (event.action == KeyEvent.ACTION_UP) {
            if (consumedKeyCodes.remove(event.keyCode)) {
                return true
            }
        }
        return super.dispatchKeyEvent(event)
    }

    private fun handleBackKeyEvent(event: KeyEvent): Boolean {
        when (event.action) {
            KeyEvent.ACTION_DOWN -> {
                val transition = BackLongPressPolicy.onBackDown(
                    state = backPressState,
                    isMenuOpen = quickMenuOverlay.visibility == View.VISIBLE,
                    isBlockingOverlayVisible = false,
                    nowMs = SystemClock.elapsedRealtime(),
                    repeatCount = event.repeatCount
                )
                backPressState = transition.state
                when (transition.decision) {
                    BackPressDecision.START_TIMER -> {
                        mainHandler.removeCallbacks(backLongPressRunnable)
                        mainHandler.postDelayed(
                            backLongPressRunnable,
                            BackLongPressPolicy.LONG_PRESS_THRESHOLD_MS
                        )
                    }
                    BackPressDecision.OPEN_MENU -> {
                        mainHandler.removeCallbacks(backLongPressRunnable)
                        openQuickMenu()
                    }
                    BackPressDecision.SHORT_PRESS_ACTION -> {
                        mainHandler.removeCallbacks(backLongPressRunnable)
                        dispatchViewerRemoteKey(RemoteKey.BACK, repeatCount = 0)
                    }
                    BackPressDecision.IGNORE, BackPressDecision.PASS_THROUGH -> Unit
                }
                return true
            }
            KeyEvent.ACTION_UP -> {
                mainHandler.removeCallbacks(backLongPressRunnable)
                val transition = BackLongPressPolicy.onBackUp(backPressState)
                backPressState = transition.state
                if (transition.decision == BackPressDecision.SHORT_PRESS_ACTION) {
                    dispatchViewerRemoteKey(RemoteKey.BACK, repeatCount = 0)
                }
                return true
            }
            else -> return true
        }
    }

    private fun dispatchViewerRemoteKey(remoteKey: RemoteKey, repeatCount: Int): Boolean {
        val state = ViewerKeyState(
            isMenuOpen = quickMenuOverlay.visibility == View.VISIBLE,
            isErrorVisible = errorOverlay.visibility == View.VISIBLE,
            canGoBack = webView.canGoBack(),
            lastRootBackPressMs = lastRootBackPressMs,
            isFullscreenVideo = tvWebChromeClient.isFullscreenActive,
            isCursorEnabled = isCursorEnabled
        )
        val result = RemoteKeyMapper.map(
            key = remoteKey,
            state = state,
            nowMs = SystemClock.elapsedRealtime(),
            repeatCount = repeatCount
        )
        lastRootBackPressMs = result.nextLastRootBackPressMs

        return if (result.action != RemoteAction.PassThrough) {
            executeAction(result.action)
            true
        } else {
            false
        }
    }

    private fun handleBackLongPressTimeout() {
        if (!isWebViewAvailable || isDestroyed || isFinishing) {
            return
        }
        val transition = BackLongPressPolicy.onLongPressTimeout(
            state = backPressState,
            isMenuOpen = quickMenuOverlay.visibility == View.VISIBLE,
            isBlockingOverlayVisible = updateFlowController.isOverlayVisible
        )
        backPressState = transition.state
        if (transition.decision == BackPressDecision.OPEN_MENU) {
            openQuickMenu()
        }
    }

    private fun resetBackLongPressTracking() {
        mainHandler.removeCallbacks(backLongPressRunnable)
        backPressState = BackLongPressPolicy.reset()
    }

    private fun bindViews() {
        webView = findViewById(R.id.webView)
        fullscreenContainer = findViewById(R.id.fullscreenContainer)
        loadingBar = findViewById(R.id.loadingBar)
        cursorOverlay = findViewById(R.id.cursorOverlay)
        errorOverlay = findViewById(R.id.errorOverlay)
        errorTitle = findViewById(R.id.errorTitle)
        errorDetail = findViewById(R.id.errorDetail)
        retryButton = findViewById(R.id.retryButton)
        errorNextMirrorButton = findViewById(R.id.errorNextMirrorButton)
        errorHomeButton = findViewById(R.id.errorHomeButton)
        errorWarpButton = findViewById(R.id.errorWarpButton)
        quickMenuOverlay = findViewById(R.id.quickMenuOverlay)
        menuReloadButton = findViewById(R.id.menuReloadButton)
        menuHomeButton = findViewById(R.id.menuHomeButton)
        menuSettingsButton = findViewById(R.id.menuSettingsButton)
        menuFullscreenNowButton = findViewById(R.id.menuFullscreenNowButton)
        menuAutoFullscreenButton = findViewById(R.id.menuAutoFullscreenButton)
        menuCursorButton = findViewById(R.id.menuCursorButton)
        menuAdBlockButton = findViewById(R.id.menuAdBlockButton)
        menuWarpButton = findViewById(R.id.menuWarpButton)
        menuExitButton = findViewById(R.id.menuExitButton)
        redirectConfirmOverlay = findViewById(R.id.redirectConfirmOverlay)
        redirectConfirmTitle = findViewById(R.id.redirectConfirmTitle)
        redirectConfirmDetail = findViewById(R.id.redirectConfirmDetail)
        redirectAddButton = findViewById(R.id.redirectAddButton)
        redirectBlockButton = findViewById(R.id.redirectBlockButton)
        redirectCloseButton = findViewById(R.id.redirectCloseButton)
        exitHintBanner = findViewById(R.id.exitHintBanner)

        cursorOverlay.onSizeChangedCallback = { width, height ->
            cursorState = CursorController.resize(cursorState, width, height)
            cursorOverlay.setCursorPosition(cursorState.x, cursorState.y)
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun configureWebView() {
        webView.setBackgroundColor(
            if (deviceProfile.requiresTransparentWebView) {
                Color.TRANSPARENT
            } else {
                ContextCompat.getColor(this, R.color.background)
            }
        )
        fullscreenContainer.setBackgroundColor(
            if (deviceProfile.useOpaqueFullscreenBackdrop) {
                Color.BLACK
            } else {
                Color.TRANSPARENT
            }
        )

        val settings = webView.settings
        settings.javaScriptEnabled = true
        settings.domStorageEnabled = true
        settings.mediaPlaybackRequiresUserGesture = false
        settings.allowFileAccess = false
        settings.allowContentAccess = false
        settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
        settings.useWideViewPort = true
        settings.loadWithOverviewMode = true
        settings.setSupportMultipleWindows(true)
        settings.javaScriptCanOpenWindowsAutomatically = false
        settings.userAgentString = DesktopUserAgent.toDesktop(settings.userAgentString)

        val cookieManager = CookieManager.getInstance()
        cookieManager.setAcceptCookie(true)
        cookieManager.setAcceptThirdPartyCookies(webView, true)

        if ((applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0) {
            WebView.setWebContentsDebuggingEnabled(true)
        }

        val allowedHosts = mirrorRepository.getAllowedHosts()
        requestFilter = RequestFilter(
            blocklist = blocklistRepository.getEffectiveBlocklist(allowedHosts),
            allowedMirrorHosts = allowedHosts
        )
        tvWebViewClient = TvWebViewClient(
            requestFilter = requestFilter,
            isAdBlockEnabled = { isAdBlockEnabled },
            onLoadingChanged = { isLoading ->
                cancelLoadStartWatchdog()
                if (isLoading) {
                    isFixedVideoModalOpen = false
                    resetAutoFullscreenForNewPage()
                }
                loadingBar.visibility = if (isLoading) View.VISIBLE else View.GONE
            },
            onMainFrameLoaded = {
                cancelLoadStartWatchdog()
                hideErrorOverlay()
                scheduleTvWebLayoutFix()
            },
            onMainFrameError = { error ->
                cancelLoadStartWatchdog()
                showErrorOverlay(error)
            },
            onMirrorRedirectLoaded = ::scheduleRedirectConfirmation,
            onBlockedExternalMainNavigation = ::handleBlockedExternalAttempt
        )
        tvWebChromeClient = TvWebChromeClient(
            onProgressChanged = { progress ->
                loadingBar.progress = progress
            },
            onShowFullscreen = ::enterFullscreenVideo,
            onHideFullscreen = ::exitFullscreenVideo,
            onNewWindowRequested = ::handleNewWindowRequest
        )
        webView.webViewClient = tvWebViewClient
        webView.webChromeClient = tvWebChromeClient
        webView.setDownloadListener { _, _, _, _, _ -> }
        webView.setOnScrollChangeListener { _, scrollX, scrollY, _, _ ->
            if ((tvWebChromeClient.isFullscreenActive || isFixedVideoModalOpen) &&
                (scrollX != 0 || scrollY != 0)
            ) {
                webView.scrollTo(0, 0)
            }
        }
        webView.setOnHierarchyChangeListener(object : ViewGroup.OnHierarchyChangeListener {
            override fun onChildViewAdded(parent: View?, child: View?) {
                if (child is SurfaceView || child is TextureView) {
                    scheduleAutoFullscreenCheck()
                    applyModalVideoTransparencyWithRecheck()
                }
            }

            override fun onChildViewRemoved(parent: View?, child: View?) {
                if (child is SurfaceView || child is TextureView) {
                    cancelPendingAutoFullscreen()
                }
            }
        })
    }

    private fun bindActions() {
        updateAutoFullscreenButtonLabel()
        updateCursorButtonLabel()
        updateAdBlockButtonLabel()
        retryButton.setOnClickListener {
            reloadCurrentPage()
        }
        errorNextMirrorButton.setOnClickListener {
            val nextMirror = mirrorRepository.selectNextMirror(activeMirrorUrl)
            activeMirrorUrl = nextMirror.url
            showTemporaryHint(getString(R.string.mirror_switched_hint, nextMirror.label))
            loadSecureUrl(activeMirrorUrl, isMirrorEntry = true)
        }
        errorHomeButton.setOnClickListener {
            activeMirrorUrl = mirrorRepository.getActiveMirror().url
            loadSecureUrl(activeMirrorUrl, isMirrorEntry = true)
        }
        errorWarpButton.setOnClickListener {
            toggleWarpFromViewer()
        }
        menuReloadButton.setOnClickListener {
            closeQuickMenu()
            reloadCurrentPage()
        }
        menuHomeButton.setOnClickListener {
            closeQuickMenu()
            activeMirrorUrl = mirrorRepository.getActiveMirror().url
            loadSecureUrl(activeMirrorUrl, isMirrorEntry = true)
        }
        menuSettingsButton.setOnClickListener {
            closeQuickMenu()
            pendingSettingsReturn = true
            startActivity(Intent(this, SettingsActivity::class.java))
        }
        menuFullscreenNowButton.setOnClickListener {
            closeQuickMenu()
            triggerFullscreenRequest(showNotFoundHint = true)
        }
        menuAutoFullscreenButton.setOnClickListener {
            autoFullscreenState = AutoFullscreenPolicy.onToggleEnabled(autoFullscreenState)
            updateAutoFullscreenButtonLabel()
            closeQuickMenu()
        }
        menuCursorButton.setOnClickListener {
            toggleCursorMode(showHint = false)
            closeQuickMenu()
        }
        menuAdBlockButton.setOnClickListener {
            isAdBlockEnabled = !isAdBlockEnabled
            updateAdBlockButtonLabel()
            closeQuickMenu()
            reloadCurrentPage()
        }
        menuWarpButton.setOnClickListener {
            closeQuickMenu()
            toggleWarpFromViewer()
        }
        menuExitButton.setOnClickListener {
            hideExitHint()
            finish()
        }
        redirectAddButton.setOnClickListener {
            if (activeExternalLinkCandidate != null) {
                handleAllowExternalLink()
            } else {
                handleAddRedirectMirror()
            }
        }
        redirectBlockButton.setOnClickListener {
            if (activeExternalLinkCandidate != null) {
                handleBlockExternalLink()
            } else {
                handleBlockRedirectHost()
            }
        }
        redirectCloseButton.setOnClickListener {
            dismissRedirectConfirmModal()
        }
    }

    private fun executeAction(action: RemoteAction) {
        when (action) {
            RemoteAction.NavigateBack -> {
                hideErrorOverlay()
                if (webView.canGoBack()) {
                    webView.goBack()
                }
            }
            RemoteAction.ExitFullscreen -> tvWebChromeClient.exitFullscreen()
            RemoteAction.WarnExit -> showTemporaryHint(R.string.exit_back_hint)
            RemoteAction.ExitApp -> {
                hideExitHint()
                finish()
            }
            RemoteAction.OpenMenu -> openQuickMenu()
            RemoteAction.CloseMenu -> closeQuickMenu()
            RemoteAction.Reload -> reloadCurrentPage()
            RemoteAction.ToggleCursor -> toggleCursorMode(showHint = true)
            is RemoteAction.MoveCursor -> moveCursor(action.direction, action.repeatCount)
            RemoteAction.ClickCursor -> clickAtCursor()
            RemoteAction.PassThrough -> Unit
        }
    }

    private fun enterFullscreenVideo(view: View) {
        hideCursorVisually()
        cancelPendingRedirectPrompt()
        savedScrollX = webView.scrollX
        savedScrollY = webView.scrollY
        if (deviceProfile.requiresFullscreenSurfaceAlignment) {
            webView.scrollTo(0, 0)
            webView.evaluateJavascript(FullscreenScript.RESET_SCROLL_FOR_FULLSCREEN_JS, null)

            if (webView.viewTreeObserver.isAlive) {
                webView.viewTreeObserver.removeOnPreDrawListener(fullscreenPreDrawListener)
                webView.viewTreeObserver.addOnPreDrawListener(fullscreenPreDrawListener)
            }
        }

        if (deviceProfile.requiresTransparentWebView) {
            clearOpaqueCustomViewBackgrounds(view)
        }
        fullscreenContainer.removeAllViews()
        fullscreenContainer.addView(
            view,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )
        fullscreenContainer.visibility = View.VISIBLE
        mainHandler.removeCallbacks(hideWebViewForFullscreenRunnable)
        if (!deviceProfile.requiresTransparentWebView) {
            mainHandler.postDelayed(hideWebViewForFullscreenRunnable, FULLSCREEN_HIDE_WEBVIEW_DELAY_MS)
        }
        updateWebViewFocusability()
        hideSystemBars()
        if (deviceProfile.requiresFullscreenSurfaceAlignment) {
            alignFullscreenSurfaceChild()
            webView.post { alignFullscreenSurfaceChild() }
            cancelPendingSurfaceAlignment()
            mainHandler.postDelayed(alignSurfaceRunnable, SURFACE_ALIGN_RECHECK_FAST_MS)
            mainHandler.postDelayed(alignSurfaceRunnable, SURFACE_ALIGN_RECHECK_SLOW_MS)
            mainHandler.postDelayed(alignSurfaceRunnable, SURFACE_ALIGN_RECHECK_EXTRA_MS)
        }
    }

    private fun exitFullscreenVideo() {
        cancelPendingAutoFullscreen()
        cancelPendingSurfaceAlignment()
        mainHandler.removeCallbacks(hideWebViewForFullscreenRunnable)
        autoFullscreenState = AutoFullscreenPolicy.onManualFullscreenExit(autoFullscreenState)
        if (webView.viewTreeObserver.isAlive) {
            webView.viewTreeObserver.removeOnPreDrawListener(fullscreenPreDrawListener)
        }
        fullscreenContainer.removeAllViews()
        fullscreenContainer.visibility = View.GONE
        if (errorOverlay.visibility != View.VISIBLE) {
            webView.visibility = View.VISIBLE
        }
        updateWebViewFocusability()
        hideSystemBars()
        webView.post {
            if (!tvWebChromeClient.isFullscreenActive) {
                webView.scrollTo(savedScrollX, savedScrollY)
                webView.evaluateJavascript(FullscreenScript.RESTORE_SCROLL_AFTER_FULLSCREEN_JS, null)
                updateFlowController.showDeferredUpdateIfReady()
            }
        }
    }

    private fun alignFullscreenSurfaceChild() {
        if (!deviceProfile.requiresFullscreenSurfaceAlignment || !tvWebChromeClient.isFullscreenActive) {
            return
        }
        if (webView.scrollX != 0 || webView.scrollY != 0) {
            webView.scrollTo(0, 0)
        }
        alignSurfaceViewsInGroup(webView)
        alignSurfaceViewsInGroup(fullscreenContainer)
    }

    private fun alignSurfaceViewsInGroup(group: ViewGroup) {
        for (i in 0 until group.childCount) {
            val child = group.getChildAt(i)
            if (child is SurfaceView) {
                val lp = child.layoutParams
                if (lp is ViewGroup.MarginLayoutParams && (lp.leftMargin != 0 || lp.topMargin != 0)) {
                    lp.leftMargin = 0
                    lp.topMargin = 0
                    child.layoutParams = lp
                }
                if (child.translationX != 0f) child.translationX = 0f
                if (child.translationY != 0f) child.translationY = 0f
                if (child.left != 0) child.offsetLeftAndRight(-child.left)
                if (child.top != 0) child.offsetTopAndBottom(-child.top)
            } else if (child is ViewGroup) {
                alignSurfaceViewsInGroup(child)
            }
        }
    }

    private fun clearOpaqueCustomViewBackgrounds(view: View) {
        if (view !is SurfaceView) {
            view.setBackgroundColor(Color.TRANSPARENT)
        }
        if (view is ViewGroup) {
            for (i in 0 until view.childCount) {
                clearOpaqueCustomViewBackgrounds(view.getChildAt(i))
            }
        }
    }

    private fun handleNewWindowRequest(targetUrl: String) {
        if (!isWebViewAvailable || isDestroyed || isFinishing) {
            return
        }
        val currentMainUrl = tvWebViewClient.currentMainUrl ?: webView.url
        val decision = requestFilter.decideNewWindow(
            targetUrl = targetUrl,
            currentMainUrl = currentMainUrl,
            isUserGesture = true,
            isAdBlockEnabled = isAdBlockEnabled
        )
        if (BuildConfig.DEBUG) {
            Log.d(TAG, "onNewWindowRequested decision=$decision target=$targetUrl main=$currentMainUrl")
        }
        if (decision == FilterDecision.ALLOW) {
            loadSecureUrl(targetUrl)
        } else if (requestFilter.isEligibleExternalLinkCandidate(
                rawUrl = targetUrl,
                currentMainUrl = currentMainUrl,
                isUserGesture = true,
                isAdBlockEnabled = isAdBlockEnabled
            )
        ) {
            handleBlockedExternalAttempt(targetUrl)
        }
    }

    private fun loadSecureUrl(url: String, isMirrorEntry: Boolean = false) {
        cancelPendingRedirectPrompt()
        cancelPendingModalTransparencyRecheck()
        cancelLoadStartWatchdog()
        isFixedVideoModalOpen = false
        closeRedirectConfirmModal(restoreFocus = false)
        externalAttemptState = ExternalAttemptState()
        if (!UrlValidator.isAllowedHttpsUrl(url)) {
            showErrorOverlay(WebError.InvalidUrl)
            return
        }
        if (BuildConfig.DEBUG) {
            Log.d(TAG, "loadSecureUrl url=$url isMirrorEntry=$isMirrorEntry")
        }
        if (isMirrorEntry) {
            requestFilter.clearSessionAllowedHosts()
        }
        lastAttemptedUrl = url
        resetAutoFullscreenForNewPage()
        hideErrorOverlay()
        loadingBar.progress = INITIAL_LOADING_PROGRESS
        loadingBar.visibility = View.VISIBLE
        tvWebViewClient.prepareLoad(url, allowEntryRedirect = isMirrorEntry)
        scheduleLoadStartWatchdog()
        webView.loadUrl(url)
    }

    private fun reloadCurrentPage() {
        if (errorOverlay.visibility == View.VISIBLE || webView.url.isNullOrBlank()) {
            loadSecureUrl(
                lastAttemptedUrl,
                isMirrorEntry = UrlValidator.canonicalKey(lastAttemptedUrl) == UrlValidator.canonicalKey(activeMirrorUrl)
            )
        } else {
            cancelPendingRedirectPrompt()
            closeRedirectConfirmModal(restoreFocus = false)
            resetAutoFullscreenForNewPage()
            hideErrorOverlay()
            loadingBar.progress = INITIAL_LOADING_PROGRESS
            loadingBar.visibility = View.VISIBLE
            scheduleLoadStartWatchdog()
            webView.reload()
        }
    }

    private fun openQuickMenu() {
        resetBackLongPressTracking()
        hideExitHint()
        hideCursorVisually()
        cancelPendingAutoFullscreen()
        cancelPendingRedirectPrompt()
        updateAutoFullscreenButtonLabel()
        updateCursorButtonLabel()
        updateAdBlockButtonLabel()
        updateWarpUiState()
        quickMenuOverlay.visibility = View.VISIBLE
        updateWebViewFocusability()
        menuReloadButton.post { menuReloadButton.requestFocus() }
    }

    private fun updateAutoFullscreenButtonLabel() {
        menuAutoFullscreenButton.setText(
            if (autoFullscreenState.isEnabled) {
                R.string.menu_auto_fullscreen_on
            } else {
                R.string.menu_auto_fullscreen_off
            }
        )
    }

    private fun updateCursorButtonLabel() {
        menuCursorButton.setText(
            if (isCursorEnabled) R.string.menu_cursor_on else R.string.menu_cursor_off
        )
    }

    private fun updateAdBlockButtonLabel() {
        menuAdBlockButton.setText(
            if (isAdBlockEnabled) R.string.menu_adblock_on else R.string.menu_adblock_off
        )
    }

    private fun closeQuickMenu() {
        quickMenuOverlay.visibility = View.GONE
        updateWebViewFocusability()
        hideSystemBars()
        if (errorOverlay.visibility == View.VISIBLE) {
            retryButton.post { retryButton.requestFocus() }
        } else {
            webView.requestFocus()
        }
        updateFlowController.showDeferredUpdateIfReady()
    }

    private fun showErrorOverlay(error: WebError) {
        hideCursorVisually()
        cancelPendingAutoFullscreen()
        cancelPendingRedirectPrompt()
        closeRedirectConfirmModal(restoreFocus = false)
        when (error) {
            is WebError.Network -> {
                errorTitle.setText(R.string.error_title_network)
                errorDetail.setText(R.string.error_detail_network)
            }
            is WebError.Http -> {
                errorTitle.setText(R.string.error_title_http)
                errorDetail.text = getString(R.string.error_detail_http, error.statusCode)
            }
            WebError.Ssl -> {
                errorTitle.setText(R.string.error_title_ssl)
                errorDetail.setText(R.string.error_detail_ssl)
            }
            WebError.InvalidUrl -> {
                errorTitle.setText(R.string.error_title_invalid_url)
                errorDetail.setText(R.string.error_detail_invalid_url)
            }
        }
        loadingBar.visibility = View.GONE
        webView.visibility = View.INVISIBLE
        updateWarpUiState()
        errorOverlay.visibility = View.VISIBLE
        updateWebViewFocusability()
        retryButton.post { retryButton.requestFocus() }
    }

    private fun hideErrorOverlay() {
        errorOverlay.visibility = View.GONE
        if (!tvWebChromeClient.isFullscreenActive) {
            webView.visibility = View.VISIBLE
        }
        updateWebViewFocusability()
    }

    private fun updateWebViewFocusability() {
        val blocked = quickMenuOverlay.visibility == View.VISIBLE ||
            redirectConfirmOverlay.visibility == View.VISIBLE ||
            errorOverlay.visibility == View.VISIBLE ||
            fullscreenContainer.visibility == View.VISIBLE ||
            updateFlowController.isOverlayVisible
        if (blocked) {
            webView.descendantFocusability = ViewGroup.FOCUS_BLOCK_DESCENDANTS
            webView.isFocusable = false
        } else {
            webView.descendantFocusability = ViewGroup.FOCUS_AFTER_DESCENDANTS
            webView.isFocusable = true
        }
    }

    private fun toggleCursorMode(showHint: Boolean) {
        isCursorEnabled = !isCursorEnabled
        updateCursorButtonLabel()
        if (isCursorEnabled) {
            val width = if (cursorOverlay.width > 0) cursorOverlay.width else webView.width
            val height = if (cursorOverlay.height > 0) cursorOverlay.height else webView.height
            cursorState = CursorController.center(width, height)
            cursorOverlay.setCursorPosition(cursorState.x, cursorState.y)
            if (tvWebChromeClient.isFullscreenActive) {
                hideCursorVisually()
            } else {
                showCursorWithAutoHide()
            }
        } else {
            hideCursorVisually()
        }
        if (showHint) {
            showTemporaryHint(
                if (isCursorEnabled) R.string.cursor_enabled_hint else R.string.cursor_disabled_hint
            )
        }
    }

    private fun moveCursor(direction: CursorDirection, repeatCount: Int) {
        if (cursorState.width <= 0 || cursorState.height <= 0) {
            val width = if (cursorOverlay.width > 0) cursorOverlay.width else webView.width
            val height = if (cursorOverlay.height > 0) cursorOverlay.height else webView.height
            cursorState = CursorController.center(width, height)
        }
        val result = CursorController.move(cursorState, direction, repeatCount)
        cursorState = result.state
        cursorOverlay.setCursorPosition(cursorState.x, cursorState.y)
        showCursorWithAutoHide()
        if (result.scrollYDelta != 0 && !tvWebChromeClient.isFullscreenActive && !isFixedVideoModalOpen) {
            webView.scrollBy(0, result.scrollYDelta)
        }
    }

    private fun scheduleAutoFullscreenCheck() {
        mainHandler.removeCallbacks(autoFullscreenRunnable)
        mainHandler.postDelayed(autoFullscreenRunnable, AutoFullscreenPolicy.TRIGGER_DELAY_MS)
    }

    private fun cancelPendingAutoFullscreen() {
        mainHandler.removeCallbacks(autoFullscreenRunnable)
    }

    private fun resetAutoFullscreenForNewPage() {
        cancelPendingAutoFullscreen()
        autoFullscreenState = AutoFullscreenPolicy.onPageReset(autoFullscreenState)
    }

    private fun evaluateAutoFullscreen() {
        val decision = AutoFullscreenPolicy.onPlaybackDetected(
            state = autoFullscreenState,
            isFullscreenActive = tvWebChromeClient.isFullscreenActive,
            isMenuOpen = quickMenuOverlay.visibility == View.VISIBLE,
            isErrorVisible = errorOverlay.visibility == View.VISIBLE
        )
        autoFullscreenState = decision.nextState
        if (decision.shouldTrigger) {
            triggerFullscreenRequest(showNotFoundHint = false)
        }
    }

    private fun triggerFullscreenRequest(showNotFoundHint: Boolean) {
        if (tvWebChromeClient.isFullscreenActive) {
            return
        }
        webView.evaluateJavascript(FullscreenScript.REQUEST_FULLSCREEN_JS) { raw ->
            when (FullscreenTriggerResult.fromJsResult(raw)) {
                FullscreenTriggerResult.ARMED -> performSyntheticClickOnView(webView, 2f, 2f)
                FullscreenTriggerResult.NOT_FOUND -> {
                    if (showNotFoundHint) {
                        showTemporaryHint(R.string.fullscreen_video_not_found)
                    }
                }
                FullscreenTriggerResult.ALREADY_FULLSCREEN -> Unit
            }
        }
    }

    private fun clickAtCursor() {
        if (cursorState.width <= 0 || cursorState.height <= 0) {
            val width = if (cursorOverlay.width > 0) cursorOverlay.width else webView.width
            val height = if (cursorOverlay.height > 0) cursorOverlay.height else webView.height
            cursorState = CursorController.center(width, height)
        }
        cursorOverlay.setCursorPosition(cursorState.x, cursorState.y)
        showCursorWithAutoHide()
        cursorOverlay.showClickFeedback()
        val targetView: View = if (tvWebChromeClient.isFullscreenActive) {
            fullscreenContainer
        } else {
            webView
        }
        performSyntheticClickOnView(targetView, cursorState.x, cursorState.y)
    }

    private fun performSyntheticClickOnView(targetView: View, x: Float, y: Float) {
        val downTime = SystemClock.uptimeMillis()
        val downEvent = MotionEvent.obtain(downTime, downTime, MotionEvent.ACTION_DOWN, x, y, 0).apply {
            source = InputDevice.SOURCE_TOUCHSCREEN
        }
        val upEvent = MotionEvent.obtain(downTime, downTime + 40L, MotionEvent.ACTION_UP, x, y, 0).apply {
            source = InputDevice.SOURCE_TOUCHSCREEN
        }
        targetView.dispatchTouchEvent(downEvent)
        targetView.dispatchTouchEvent(upEvent)
        downEvent.recycle()
        upEvent.recycle()
    }

    private fun showCursorWithAutoHide() {
        mainHandler.removeCallbacks(hideCursorRunnable)
        cursorOverlay.visibility = View.VISIBLE
        mainHandler.postDelayed(hideCursorRunnable, CursorController.INACTIVITY_HIDE_MS)
    }

    private fun hideCursorVisually() {
        mainHandler.removeCallbacks(hideCursorRunnable)
        cursorOverlay.visibility = View.GONE
    }

    private fun showTemporaryHint(messageResId: Int) {
        showTemporaryHint(getString(messageResId))
    }

    private fun showTemporaryHint(message: String) {
        mainHandler.removeCallbacks(hideExitHintRunnable)
        exitHintBanner.text = message
        exitHintBanner.visibility = View.VISIBLE
        mainHandler.postDelayed(hideExitHintRunnable, RemoteKeyMapper.DEFAULT_EXIT_WINDOW_MS)
    }

    private fun hideExitHint() {
        mainHandler.removeCallbacks(hideExitHintRunnable)
        exitHintBanner.visibility = View.GONE
    }

    private fun maybeAutoSyncBlocklist() {
        if (!blocklistRepository.shouldAutoSync()) {
            return
        }
        val allowedHosts = mirrorRepository.getAllowedHosts()
        blocklistSyncExecutor.execute {
            val result = blocklistRepository.syncRemote(allowedHosts, BuildConfig.VERSION_NAME)
            if (result is RemoteSyncResult.Updated) {
                mainHandler.post {
                    if (!isDestroyed && !isFinishing) {
                        val refreshedHosts = mirrorRepository.getAllowedHosts()
                        requestFilter.updateBlocklist(
                            blocklistRepository.getEffectiveBlocklist(refreshedHosts)
                        )
                    }
                }
            }
        }
    }

    private fun maybeAutoSyncAndCheckMirrors() {
        val shouldSync = mirrorRepository.shouldAutoSync()
        val shouldCheck = mirrorRepository.shouldAutoHealthCheck()
        if (!shouldSync && !shouldCheck) {
            return
        }
        val isWarpConnected = WarpTunnelController.getState() == WarpTunnelState.CONNECTED
        mirrorsMaintenanceExecutor.execute {
            var catalogUpdated = false
            var activeMirrorChanged = false
            var newActiveUrl = activeMirrorUrl

            if (shouldSync) {
                val syncResult = mirrorRepository.syncRemote(BuildConfig.VERSION_NAME)
                if (syncResult is RemoteMirrorsSyncResult.Updated) {
                    catalogUpdated = true
                }
            }

            if (shouldCheck) {
                val mirrors = mirrorRepository.getMirrors()
                val allowedHosts = mirrorRepository.getAllowedHosts()
                val adBlocklist = blocklistRepository.getEffectiveBlocklist(allowedHosts)
                val plan = mirrorHealthChecker.checkAll(
                    mirrors = mirrors,
                    existingAllowedHosts = allowedHosts,
                    adBlocklist = adBlocklist,
                    isWarpConnected = isWarpConnected
                )
                val applyResult = mirrorRepository.applyHealthPlan(plan)
                if (applyResult.hiddenAppliedCount > 0 || applyResult.addedCount > 0) {
                    catalogUpdated = true
                }
                if (applyResult.activeMirrorChanged) {
                    activeMirrorChanged = true
                    newActiveUrl = applyResult.newActiveUrl
                }
            }

            if (catalogUpdated || activeMirrorChanged) {
                mainHandler.post {
                    if (isDestroyed || isFinishing || !isWebViewAvailable) {
                        return@post
                    }
                    val refreshedHosts = mirrorRepository.getAllowedHosts()
                    requestFilter.updateAllowedMirrorHosts(refreshedHosts)
                    requestFilter.updateBlocklist(
                        blocklistRepository.getEffectiveBlocklist(refreshedHosts)
                    )
                    if (activeMirrorChanged) {
                        activeMirrorUrl = newActiveUrl
                        if (errorOverlay.visibility == View.VISIBLE) {
                            val newLabel = mirrorRepository.getActiveMirror().label
                            showTemporaryHint(
                                getString(R.string.settings_mirrors_active_changed_hint, newLabel)
                            )
                            loadSecureUrl(activeMirrorUrl, isMirrorEntry = true)
                        }
                    }
                }
            }
        }
    }

    private fun showMissingWebViewFallback() {
        val horizontalPadding = dpToPx(48)
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(ContextCompat.getColor(this@MainActivity, R.color.background))
            setPadding(horizontalPadding, horizontalPadding, horizontalPadding, horizontalPadding)
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }
        val titleView = TextView(this).apply {
            setText(R.string.error_title_webview_missing)
            setTextColor(ContextCompat.getColor(this@MainActivity, R.color.text_primary))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 30f)
            setTypeface(typeface, Typeface.BOLD)
            gravity = Gravity.CENTER
        }
        val detailView = TextView(this).apply {
            setText(R.string.error_detail_webview_missing)
            setTextColor(ContextCompat.getColor(this@MainActivity, R.color.text_secondary))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f)
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dpToPx(16)
            }
        }
        val exitButton = Button(this).apply {
            isAllCaps = false
            setBackgroundResource(R.drawable.tv_button_bg)
            setText(R.string.menu_exit)
            setTextColor(ContextCompat.getColor(this@MainActivity, R.color.text_primary))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f)
            minWidth = dpToPx(200)
            minHeight = dpToPx(56)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dpToPx(28)
            }
            setOnClickListener { finish() }
        }
        container.addView(titleView)
        container.addView(detailView)
        container.addView(exitButton)
        setContentView(container)
        exitButton.post { exitButton.requestFocus() }
    }

    private fun dpToPx(dp: Int): Int = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP,
        dp.toFloat(),
        resources.displayMetrics
    ).toInt()

    private fun updateWarpUiState() {
        val state = WarpTunnelController.getState()
        val labelRes = when {
            isWarpRegistering || state == WarpTunnelState.CONNECTING -> R.string.menu_warp_connecting
            state == WarpTunnelState.CONNECTED -> R.string.menu_warp_on
            else -> R.string.menu_warp_off
        }
        menuWarpButton.setText(labelRes)

        val showErrorWarp = !isWarpRegistering &&
            state != WarpTunnelState.CONNECTED &&
            state != WarpTunnelState.CONNECTING
        errorWarpButton.visibility = if (showErrorWarp) View.VISIBLE else View.GONE
        if (showErrorWarp) {
            retryButton.nextFocusDownId = R.id.errorWarpButton
            errorNextMirrorButton.nextFocusDownId = R.id.errorWarpButton
            errorHomeButton.nextFocusDownId = R.id.errorWarpButton
        } else {
            retryButton.nextFocusDownId = R.id.retryButton
            errorNextMirrorButton.nextFocusDownId = R.id.errorNextMirrorButton
            errorHomeButton.nextFocusDownId = R.id.errorHomeButton
        }
    }

    private fun toggleWarpFromViewer() {
        if (isWarpRegistering) {
            return
        }
        val state = WarpTunnelController.getState()
        if (state == WarpTunnelState.CONNECTED || state == WarpTunnelState.CONNECTING) {
            warpRepository.setAutoConnectEnabled(false)
            cancelLoadStartWatchdog()
            webView.stopLoading()
            WarpTunnelController.disconnect(this) {
                if (!isDestroyed && !isFinishing && isWebViewAvailable) {
                    lastObservedWarpGeneration = WarpTunnelController.getNetworkGeneration()
                    updateWarpUiState()
                    showTemporaryHint(R.string.warp_disconnected_hint)
                    resetAndReloadAfterNetworkChange()
                }
            }
            return
        }

        val prepareIntent = try {
            VpnService.prepare(this)
        } catch (_: Exception) {
            null
        }
        if (prepareIntent != null) {
            try {
                @Suppress("DEPRECATION")
                startActivityForResult(prepareIntent, REQ_VPN_PERMISSION)
            } catch (_: Exception) {
                warpRepository.setAutoConnectEnabled(false)
                showTemporaryHint(R.string.warp_permission_denied)
            }
            return
        }

        cancelLoadStartWatchdog()
        webView.stopLoading()
        connectOrRegisterWarpFromViewer()
    }

    private fun connectOrRegisterWarpFromViewer() {
        val existingProfile = warpRepository.getProfile()
        if (existingProfile != null) {
            connectWarpProfileFromViewer(existingProfile, reloadOnSuccess = true)
            return
        }

        isWarpRegistering = true
        updateWarpUiState()
        showTemporaryHint(R.string.warp_registering)
        warpRegistrationExecutor.execute {
            val result = warpRegistrationClient.registerFreeWarpProfile()
            mainHandler.post {
                if (isDestroyed || isFinishing || !isWebViewAvailable) {
                    return@post
                }
                isWarpRegistering = false
                when (result) {
                    is WarpRegistrationResult.Success -> {
                        warpRepository.saveProfile(result.profile)
                        connectWarpProfileFromViewer(result.profile, reloadOnSuccess = true)
                    }
                    WarpRegistrationResult.Failed -> {
                        updateWarpUiState()
                        showTemporaryHint(R.string.warp_register_failed)
                    }
                }
            }
        }
    }

    private fun connectWarpProfileFromViewer(
        profile: com.futbolencasa.tv.domain.model.WarpProfile,
        reloadOnSuccess: Boolean
    ) {
        updateWarpUiState()
        WarpTunnelController.connect(this, profile) { result ->
            if (isDestroyed || isFinishing || !isWebViewAvailable) {
                return@connect
            }
            when (result) {
                WarpConnectResult.Connected -> {
                    warpRepository.setAutoConnectEnabled(true)
                    lastObservedWarpGeneration = WarpTunnelController.getNetworkGeneration()
                    updateWarpUiState()
                    showTemporaryHint(R.string.warp_connected_hint)
                    if (reloadOnSuccess) {
                        resetAndReloadAfterNetworkChange()
                    }
                }
                WarpConnectResult.PermissionRequired -> {
                    warpRepository.setAutoConnectEnabled(false)
                    updateWarpUiState()
                    showTemporaryHint(R.string.warp_permission_denied)
                }
                WarpConnectResult.Failed -> {
                    warpRepository.setAutoConnectEnabled(false)
                    updateWarpUiState()
                    showTemporaryHint(R.string.warp_connect_failed)
                }
            }
        }
    }

    private fun shouldAutoConnectWarpOnStartup(): Boolean {
        if (!warpRepository.isAutoConnectEnabled()) {
            return false
        }
        if (warpRepository.getProfile() == null) {
            return false
        }
        if (!WarpTunnelController.isVpnPermissionGranted(this)) {
            return false
        }
        return WarpTunnelController.getState() != WarpTunnelState.CONNECTED
    }

    private fun startWarpBeforeInitialLoad() {
        val profile = warpRepository.getProfile()
        if (profile == null) {
            startInitialViewerLoads()
            return
        }
        if (BuildConfig.DEBUG) {
            Log.d(TAG, "startWarpBeforeInitialLoad start")
        }
        cancelLoadStartWatchdog()
        loadingBar.visibility = View.VISIBLE
        showTemporaryHint(R.string.warp_connecting_hint)
        WarpTunnelController.connect(this, profile) { result ->
            if (isDestroyed || isFinishing || !isWebViewAvailable) {
                return@connect
            }
            lastObservedWarpGeneration = WarpTunnelController.getNetworkGeneration()
            if (BuildConfig.DEBUG) {
                Log.d(
                    TAG,
                    "startWarpBeforeInitialLoad result=$result gen=$lastObservedWarpGeneration"
                )
            }
            if (result != WarpConnectResult.Connected) {
                warpRepository.setAutoConnectEnabled(false)
                showTemporaryHint(R.string.warp_connect_failed)
            }
            updateWarpUiState()
            startInitialViewerLoads()
        }
    }

    private fun startInitialViewerLoads() {
        if (BuildConfig.DEBUG) {
            Log.d(TAG, "startInitialViewerLoads url=$activeMirrorUrl")
        }
        loadSecureUrl(activeMirrorUrl, isMirrorEntry = true)
        updateFlowController.checkForUpdates(isManual = false)
        maybeAutoSyncBlocklist()
        maybeAutoSyncAndCheckMirrors()
    }

    private fun resetAndReloadAfterNetworkChange(explicitUrl: String? = null) {
        val candidateUrl = explicitUrl
            ?: webView.url?.takeIf { UrlValidator.isAllowedHttpsUrl(it) }
            ?: lastAttemptedUrl
        val targetUrl = if (UrlValidator.isAllowedHttpsUrl(candidateUrl)) {
            candidateUrl
        } else {
            activeMirrorUrl
        }
        if (BuildConfig.DEBUG) {
            Log.d(TAG, "resetAndReloadAfterNetworkChange target=$targetUrl webViewUrl=${webView.url}")
        }
        cancelPendingLayoutFix()
        resetAutoFullscreenForNewPage()
        hideErrorOverlay()
        webView.stopLoading()
        if (errorOverlay.visibility == View.VISIBLE || webView.url.isNullOrBlank() || !targetUrl.contains('#')) {
            val isMirrorEntry = explicitUrl != null ||
                UrlValidator.canonicalKey(targetUrl) == UrlValidator.canonicalKey(activeMirrorUrl)
            loadSecureUrl(targetUrl, isMirrorEntry = isMirrorEntry)
        } else {
            loadingBar.progress = INITIAL_LOADING_PROGRESS
            loadingBar.visibility = View.VISIBLE
            scheduleLoadStartWatchdog()
            webView.reload()
        }
    }

    private fun scheduleRedirectConfirmation(originUrl: String, finalUrl: String) {
        if (!isWebViewAvailable || isDestroyed || isFinishing) {
            return
        }
        val candidate = MirrorRedirectPolicy.shouldOfferConfirmation(
            originMirrorUrl = originUrl,
            finalUrl = finalUrl,
            catalogAllowedHosts = mirrorRepository.getAllowedHosts(),
            dismissedHosts = dismissedRedirectHosts
        ) ?: return

        if (BuildConfig.DEBUG) {
            Log.d(
                TAG,
                "scheduleRedirectConfirmation delay=${MirrorRedirectPolicy.CONFIRM_MODAL_DELAY_MS}ms resolved=${candidate.resolvedUrl}"
            )
        }
        cancelPendingRedirectPrompt()
        pendingRedirectCandidate = candidate
        mainHandler.postDelayed(
            showRedirectPromptRunnable,
            MirrorRedirectPolicy.CONFIRM_MODAL_DELAY_MS
        )
    }

    private fun showPendingRedirectModalIfReady() {
        val candidate = pendingRedirectCandidate ?: return
        if (!isWebViewAvailable || isDestroyed || isFinishing) {
            return
        }
        val canShow = MirrorRedirectPolicy.shouldShowModalNow(
            isFullscreenVideo = tvWebChromeClient.isFullscreenActive,
            isMenuOpen = quickMenuOverlay.visibility == View.VISIBLE,
            isErrorVisible = errorOverlay.visibility == View.VISIBLE,
            isUpdateVisible = updateFlowController.isOverlayVisible,
            isSettingsOpen = pendingSettingsReturn
        )
        if (!canShow) {
            return
        }
        pendingRedirectCandidate = null
        activeExternalLinkCandidate = null
        activeRedirectCandidate = candidate
        redirectConfirmTitle.setText(R.string.redirect_confirm_title)
        val originLabel = UrlValidator.extractHost(candidate.originMirrorUrl) ?: candidate.originMirrorUrl
        redirectConfirmDetail.text = getString(
            R.string.redirect_confirm_detail,
            originLabel,
            candidate.resolvedUrl
        )
        redirectAddButton.setText(R.string.redirect_action_add)
        resetBackLongPressTracking()
        hideCursorVisually()
        hideExitHint()
        cancelPendingAutoFullscreen()
        redirectConfirmOverlay.visibility = View.VISIBLE
        updateWebViewFocusability()
        redirectAddButton.post { redirectAddButton.requestFocus() }
    }

    private fun handleBlockedExternalAttempt(targetUrl: String) {
        if (!isWebViewAvailable || isDestroyed || isFinishing) {
            return
        }
        val outcome = ExternalWindowPromptPolicy.onBlockedExternalAttempt(
            state = externalAttemptState,
            targetUrl = targetUrl,
            nowMs = SystemClock.elapsedRealtime(),
            dismissedHosts = dismissedRedirectHosts
        )
        externalAttemptState = outcome.nextState
        val candidate = outcome.promptCandidate ?: return
        val canShow = MirrorRedirectPolicy.shouldShowModalNow(
            isFullscreenVideo = tvWebChromeClient.isFullscreenActive,
            isMenuOpen = quickMenuOverlay.visibility == View.VISIBLE,
            isErrorVisible = errorOverlay.visibility == View.VISIBLE,
            isUpdateVisible = updateFlowController.isOverlayVisible,
            isSettingsOpen = pendingSettingsReturn
        ) && redirectConfirmOverlay.visibility != View.VISIBLE
        if (!canShow) {
            return
        }
        cancelPendingRedirectPrompt()
        activeRedirectCandidate = null
        activeExternalLinkCandidate = candidate
        redirectConfirmTitle.setText(R.string.external_link_confirm_title)
        redirectConfirmDetail.text = getString(
            R.string.external_link_confirm_detail,
            candidate.targetUrl
        )
        redirectAddButton.setText(R.string.external_link_action_open_and_add)
        resetBackLongPressTracking()
        hideCursorVisually()
        hideExitHint()
        cancelPendingAutoFullscreen()
        redirectConfirmOverlay.visibility = View.VISIBLE
        updateWebViewFocusability()
        redirectAddButton.post { redirectAddButton.requestFocus() }
    }

    private fun handleAllowExternalLink() {
        val candidate = activeExternalLinkCandidate ?: return
        dismissedRedirectHosts.add(candidate.host)
        mirrorRepository.addCustomMirror(candidate.rootMirrorUrl)
        val allowedHosts = mirrorRepository.getAllowedHosts()
        requestFilter.updateAllowedMirrorHosts(allowedHosts)
        requestFilter.updateBlocklist(blocklistRepository.getEffectiveBlocklist(allowedHosts))
        requestFilter.allowSessionHost(candidate.host)
        closeRedirectConfirmModal(restoreFocus = false)
        showTemporaryHint(getString(R.string.external_link_allowed_hint, candidate.host))
        loadSecureUrl(candidate.targetUrl)
    }

    private fun handleBlockExternalLink() {
        val candidate = activeExternalLinkCandidate ?: return
        val allowedHosts = mirrorRepository.getAllowedHosts()
        val result = blocklistRepository.addCustomDomain(candidate.host, allowedHosts)
        val blockedSuccessfully = result is BlocklistMutationResult.Success ||
            (result is BlocklistMutationResult.Failure && result.error == BlocklistDomainError.DUPLICATE)
        dismissedRedirectHosts.add(candidate.host)
        if (blockedSuccessfully) {
            requestFilter.revokeSessionHost(candidate.host)
            requestFilter.updateBlocklist(blocklistRepository.getEffectiveBlocklist(allowedHosts))
            closeRedirectConfirmModal(restoreFocus = true)
            showTemporaryHint(getString(R.string.redirect_blocked_hint, candidate.host))
        } else {
            closeRedirectConfirmModal(restoreFocus = true)
            showTemporaryHint(getString(R.string.redirect_block_failed_hint, candidate.host))
        }
    }

    private fun handleAddRedirectMirror() {
        val candidate = activeRedirectCandidate ?: return
        dismissedRedirectHosts.add(candidate.resolvedHost)
        val result = mirrorRepository.addCustomMirror(candidate.resolvedUrl)
        val allowedHosts = mirrorRepository.getAllowedHosts()
        requestFilter.updateAllowedMirrorHosts(allowedHosts)
        requestFilter.updateBlocklist(blocklistRepository.getEffectiveBlocklist(allowedHosts))
        closeRedirectConfirmModal(restoreFocus = true)
        when (result) {
            is MirrorMutationResult.Success ->
                showTemporaryHint(getString(R.string.redirect_added_hint, candidate.resolvedUrl))
            is MirrorMutationResult.Failure -> {
                if (result.error == MirrorValidationError.DUPLICATE) {
                    showTemporaryHint(R.string.redirect_already_exists_hint)
                }
            }
        }
    }

    private fun handleBlockRedirectHost() {
        val candidate = activeRedirectCandidate ?: return
        val allowedHosts = mirrorRepository.getAllowedHosts()
        val result = blocklistRepository.addCustomDomain(candidate.resolvedHost, allowedHosts)
        val blockedSuccessfully = result is BlocklistMutationResult.Success ||
            (result is BlocklistMutationResult.Failure && result.error == BlocklistDomainError.DUPLICATE)
        if (!blockedSuccessfully) {
            closeRedirectConfirmModal(restoreFocus = true)
            showTemporaryHint(getString(R.string.redirect_block_failed_hint, candidate.resolvedHost))
            return
        }

        dismissedRedirectHosts.add(candidate.resolvedHost)
        requestFilter.revokeSessionHost(candidate.resolvedHost)
        requestFilter.updateBlocklist(blocklistRepository.getEffectiveBlocklist(allowedHosts))
        closeRedirectConfirmModal(restoreFocus = false)
        showTemporaryHint(getString(R.string.redirect_blocked_hint, candidate.resolvedHost))

        webView.stopLoading()
        val currentActive = mirrorRepository.getActiveMirror().url
        val safeTarget = if (UrlValidator.isSameSite(currentActive, candidate.resolvedUrl)) {
            mirrorRepository.setActiveMirror(UrlValidator.DEFAULT_HOME_URL).url
        } else {
            UrlValidator.DEFAULT_HOME_URL
        }
        activeMirrorUrl = safeTarget
        loadSecureUrl(activeMirrorUrl, isMirrorEntry = true)
    }

    private fun dismissRedirectConfirmModal() {
        activeRedirectCandidate?.let { candidate ->
            dismissedRedirectHosts.add(candidate.resolvedHost)
        }
        activeExternalLinkCandidate?.let { candidate ->
            dismissedRedirectHosts.add(candidate.host)
        }
        closeRedirectConfirmModal(restoreFocus = true)
    }

    private fun closeRedirectConfirmModal(restoreFocus: Boolean) {
        activeRedirectCandidate = null
        activeExternalLinkCandidate = null
        consumedRedirectBackPress = false
        if (redirectConfirmOverlay.visibility != View.GONE) {
            redirectConfirmOverlay.visibility = View.GONE
            updateWebViewFocusability()
            if (restoreFocus && !isDestroyed && !isFinishing) {
                hideSystemBars()
                when {
                    quickMenuOverlay.visibility == View.VISIBLE ->
                        menuReloadButton.post { menuReloadButton.requestFocus() }
                    errorOverlay.visibility == View.VISIBLE ->
                        retryButton.post { retryButton.requestFocus() }
                    else -> webView.requestFocus()
                }
                if (quickMenuOverlay.visibility != View.VISIBLE) {
                    updateFlowController.showDeferredUpdateIfReady()
                }
            }
        }
    }

    private fun cancelPendingRedirectPrompt() {
        mainHandler.removeCallbacks(showRedirectPromptRunnable)
        pendingRedirectCandidate = null
    }

    private fun scheduleTvWebLayoutFix() {
        if (!isWebViewAvailable || isDestroyed || isFinishing) {
            return
        }
        cancelPendingLayoutFix()
        applyTvWebLayoutFix()
        mainHandler.postDelayed(applyLayoutFixRunnable, LAYOUT_FIX_RECHECK_DELAY_MS)
    }

    private fun applyTvWebLayoutFix() {
        if (!isWebViewAvailable || isDestroyed || isFinishing) {
            return
        }
        if (tvWebChromeClient.isFullscreenActive) {
            return
        }
        webView.evaluateJavascript(TvLayoutStyleScript.APPLY_TV_LAYOUT_FIX_JS, null)
        if (isAdBlockEnabled) {
            webView.evaluateJavascript(AdOverlayNeutralizerScript.INSTALL_NEUTRALIZER_JS, null)
        }
        applyModalVideoTransparencyIfNeeded()
    }

    private fun applyModalVideoTransparencyWithRecheck() {
        applyModalVideoTransparencyIfNeeded()
        if (deviceProfile.requiresTransparentWebView) {
            mainHandler.removeCallbacks(modalTransparencyRecheckRunnable)
            mainHandler.postDelayed(modalTransparencyRecheckRunnable, MODAL_TRANSPARENCY_RECHECK_MS)
        }
    }

    private fun applyModalVideoTransparencyIfNeeded() {
        if (!isWebViewAvailable || isDestroyed || isFinishing) {
            return
        }
        if (deviceProfile.requiresTransparentWebView) {
            webView.evaluateJavascript(TvLayoutStyleScript.APPLY_MODAL_VIDEO_TRANSPARENCY_JS) { raw ->
                if (!isWebViewAvailable || isDestroyed || isFinishing || raw == null) {
                    return@evaluateJavascript
                }
                if (raw.contains("MODAL_ACTIVE")) {
                    isFixedVideoModalOpen = true
                    if (!tvWebChromeClient.isFullscreenActive &&
                        (webView.scrollX != 0 || webView.scrollY != 0)
                    ) {
                        webView.scrollTo(0, 0)
                    }
                } else if (raw.contains("MODAL_RESTORED") ||
                    raw.contains("TRANSPARENT_OK") ||
                    raw.contains("FULL_VIEWPORT_CLEARED")
                ) {
                    isFixedVideoModalOpen = false
                }
            }
        }
    }

    private fun cancelPendingModalTransparencyRecheck() {
        mainHandler.removeCallbacks(modalTransparencyRecheckRunnable)
    }

    private fun scheduleLoadStartWatchdog() {
        cancelLoadStartWatchdog()
        isAwaitingPageStart = true
        mainHandler.postDelayed(loadStartTimeoutRunnable, LOAD_START_TIMEOUT_MS)
    }

    private fun cancelLoadStartWatchdog() {
        isAwaitingPageStart = false
        mainHandler.removeCallbacks(loadStartTimeoutRunnable)
    }

    private fun handleLoadStartTimeout() {
        if (!isAwaitingPageStart || !isWebViewAvailable || isDestroyed || isFinishing) {
            return
        }
        isAwaitingPageStart = false
        if (errorOverlay.visibility == View.VISIBLE) {
            return
        }
        if (BuildConfig.DEBUG) {
            Log.d(TAG, "loadStartTimeout url=$lastAttemptedUrl")
        }
        webView.stopLoading()
        showErrorOverlay(WebError.Network(WebViewClient.ERROR_TIMEOUT))
    }

    private fun cancelPendingSurfaceAlignment() {
        mainHandler.removeCallbacks(alignSurfaceRunnable)
    }

    private fun cancelPendingLayoutFix() {
        mainHandler.removeCallbacks(applyLayoutFixRunnable)
    }

    private fun hideSystemBars() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.hide(WindowInsetsCompat.Type.systemBars())
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
    }

    companion object {
        private const val TAG = "MainActivity"
        private const val REQ_VPN_PERMISSION = 4012
        private const val LAYOUT_FIX_RECHECK_DELAY_MS = 700L
        private const val SURFACE_ALIGN_RECHECK_FAST_MS = 150L
        private const val SURFACE_ALIGN_RECHECK_SLOW_MS = 450L
        private const val SURFACE_ALIGN_RECHECK_EXTRA_MS = 900L
        private const val MODAL_TRANSPARENCY_RECHECK_MS = 300L
        private const val FULLSCREEN_HIDE_WEBVIEW_DELAY_MS = 80L
        private const val LOAD_START_TIMEOUT_MS = 10_000L
        private const val INITIAL_LOADING_PROGRESS = 15
    }
}
