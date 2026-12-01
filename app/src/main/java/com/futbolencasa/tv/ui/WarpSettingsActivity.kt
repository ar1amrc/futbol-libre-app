package com.futbolencasa.tv.ui

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.VpnService
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.futbolencasa.tv.R
import com.futbolencasa.tv.data.WarpConnectResult
import com.futbolencasa.tv.data.WarpRegistrationClient
import com.futbolencasa.tv.data.WarpRegistrationResult
import com.futbolencasa.tv.data.WarpRepository
import com.futbolencasa.tv.data.WarpTunnelController
import com.futbolencasa.tv.domain.WarpConfigError
import com.futbolencasa.tv.domain.WarpConfigParseResult
import com.futbolencasa.tv.domain.WireGuardConfigCodec
import com.futbolencasa.tv.domain.model.WarpProfile
import com.futbolencasa.tv.domain.model.WarpProfileSource
import com.futbolencasa.tv.domain.model.WarpTunnelState
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

class WarpSettingsActivity : Activity() {

    private lateinit var warpRepository: WarpRepository
    private val registrationClient = WarpRegistrationClient()
    private val registrationExecutor: ExecutorService = Executors.newSingleThreadExecutor()

    private lateinit var warpContentContainer: LinearLayout
    private lateinit var warpSummary: TextView
    private lateinit var warpBackButton: Button
    private lateinit var warpToggleButton: Button
    private lateinit var warpGenerateButton: Button
    private lateinit var warpImportButton: Button
    private lateinit var warpClearButton: Button
    private lateinit var warpEndpointsContainer: LinearLayout

    private lateinit var endpointEditorOverlay: FrameLayout
    private lateinit var endpointInput: EditText
    private lateinit var endpointErrorText: TextView
    private lateinit var endpointSaveButton: Button
    private lateinit var endpointCancelButton: Button

    private lateinit var importConfOverlay: FrameLayout
    private lateinit var importConfInput: EditText
    private lateinit var importConfErrorText: TextView
    private lateinit var importConfSaveButton: Button
    private lateinit var importConfCancelButton: Button

    private lateinit var clearConfirmOverlay: FrameLayout
    private lateinit var clearConfirmButton: Button
    private lateinit var clearCancelButton: Button

    private lateinit var warpStatusBanner: TextView

    private val mainHandler = Handler(Looper.getMainLooper())
    private val hideStatusRunnable = Runnable { warpStatusBanner.visibility = View.GONE }

    private var isRegistering: Boolean = false
    private var consumedBackPress: Boolean = false
    private var pendingProfileForPermission: WarpProfile? = null

    private val tunnelListener: (WarpTunnelState) -> Unit = {
        if (!isDestroyed && !isFinishing) {
            renderUi(preserveFocus = true)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setContentView(R.layout.activity_warp_settings)
        hideSystemBars()

        warpRepository = WarpRepository(this)
        bindViews()
        bindActions()
        WarpTunnelController.addListener(tunnelListener)
        WarpTunnelController.syncStateFromBackend()
        renderUi(focusView = warpToggleButton)
    }

    override fun onResume() {
        super.onResume()
        hideSystemBars()
        WarpTunnelController.syncStateFromBackend()
        renderUi(preserveFocus = true)
    }

    override fun onDestroy() {
        WarpTunnelController.removeListener(tunnelListener)
        mainHandler.removeCallbacks(hideStatusRunnable)
        registrationExecutor.shutdownNow()
        super.onDestroy()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            hideSystemBars()
        }
    }

    @Suppress("OVERRIDE_DEPRECATION")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQ_VPN_PERMISSION) {
            val pending = pendingProfileForPermission
            pendingProfileForPermission = null
            if (resultCode == RESULT_OK && pending != null) {
                connectWithProfile(pending)
            } else {
                warpRepository.setAutoConnectEnabled(false)
                showStatusBanner(getString(R.string.warp_permission_denied))
            }
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (KeyEventAdapter.isBackEquivalent(event.keyCode)) {
            if (event.action == KeyEvent.ACTION_DOWN) {
                when {
                    endpointEditorOverlay.visibility == View.VISIBLE -> {
                        consumedBackPress = true
                        closeEndpointEditor()
                        return true
                    }
                    importConfOverlay.visibility == View.VISIBLE -> {
                        consumedBackPress = true
                        closeImportOverlay()
                        return true
                    }
                    clearConfirmOverlay.visibility == View.VISIBLE -> {
                        consumedBackPress = true
                        closeClearConfirm()
                        return true
                    }
                    event.keyCode != KeyEvent.KEYCODE_BACK && event.repeatCount == 0 -> {
                        consumedBackPress = true
                        finish()
                        return true
                    }
                }
            } else if (event.action == KeyEvent.ACTION_UP && consumedBackPress) {
                consumedBackPress = false
                return true
            }
        }
        return super.dispatchKeyEvent(event)
    }

    private fun bindViews() {
        warpContentContainer = findViewById(R.id.warpContentContainer)
        warpSummary = findViewById(R.id.warpSummary)
        warpBackButton = findViewById(R.id.warpBackButton)
        warpToggleButton = findViewById(R.id.warpToggleButton)
        warpGenerateButton = findViewById(R.id.warpGenerateButton)
        warpImportButton = findViewById(R.id.warpImportButton)
        warpClearButton = findViewById(R.id.warpClearButton)
        warpEndpointsContainer = findViewById(R.id.warpEndpointsContainer)

        endpointEditorOverlay = findViewById(R.id.endpointEditorOverlay)
        endpointInput = findViewById(R.id.endpointInput)
        endpointErrorText = findViewById(R.id.endpointErrorText)
        endpointSaveButton = findViewById(R.id.endpointSaveButton)
        endpointCancelButton = findViewById(R.id.endpointCancelButton)

        importConfOverlay = findViewById(R.id.importConfOverlay)
        importConfInput = findViewById(R.id.importConfInput)
        importConfErrorText = findViewById(R.id.importConfErrorText)
        importConfSaveButton = findViewById(R.id.importConfSaveButton)
        importConfCancelButton = findViewById(R.id.importConfCancelButton)

        clearConfirmOverlay = findViewById(R.id.clearConfirmOverlay)
        clearConfirmButton = findViewById(R.id.clearConfirmButton)
        clearCancelButton = findViewById(R.id.clearCancelButton)

        warpStatusBanner = findViewById(R.id.warpStatusBanner)
    }

    private fun bindActions() {
        warpBackButton.setOnClickListener { finish() }
        warpToggleButton.setOnClickListener { handleToggleClicked() }
        warpGenerateButton.setOnClickListener { generateNewProfile(autoConnectAfter = false) }
        warpImportButton.setOnClickListener { openImportOverlay() }
        warpClearButton.setOnClickListener { openClearConfirm() }

        endpointSaveButton.setOnClickListener { submitCustomEndpoint() }
        endpointCancelButton.setOnClickListener { closeEndpointEditor() }
        endpointInput.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                submitCustomEndpoint()
                true
            } else {
                false
            }
        }

        importConfSaveButton.setOnClickListener { submitImportConf() }
        importConfCancelButton.setOnClickListener { closeImportOverlay() }

        clearConfirmButton.setOnClickListener { confirmClearCredentials() }
        clearCancelButton.setOnClickListener { closeClearConfirm() }
    }

    private fun handleToggleClicked() {
        val state = WarpTunnelController.getState()
        if (state == WarpTunnelState.CONNECTED || state == WarpTunnelState.CONNECTING) {
            warpRepository.setAutoConnectEnabled(false)
            WarpTunnelController.disconnect(this) {
                if (!isDestroyed && !isFinishing) {
                    showStatusBanner(getString(R.string.warp_disconnected_hint))
                    renderUi(preserveFocus = true)
                }
            }
            return
        }

        val profile = warpRepository.getProfile()
        if (profile == null) {
            generateNewProfile(autoConnectAfter = true)
        } else {
            connectWithProfile(profile)
        }
    }

    private fun generateNewProfile(autoConnectAfter: Boolean) {
        if (isRegistering) {
            return
        }
        isRegistering = true
        warpGenerateButton.isEnabled = false
        showStatusBanner(getString(R.string.warp_registering))

        registrationExecutor.execute {
            val result = registrationClient.registerFreeWarpProfile()
            mainHandler.post {
                if (isDestroyed || isFinishing) {
                    return@post
                }
                isRegistering = false
                warpGenerateButton.isEnabled = true

                when (result) {
                    is WarpRegistrationResult.Success -> {
                        val existingEndpoint = warpRepository.getProfile()?.endpoint
                        val savedProfile = if (existingEndpoint != null) {
                            result.profile.copy(endpoint = existingEndpoint)
                        } else {
                            result.profile
                        }
                        warpRepository.saveProfile(savedProfile)
                        renderUi(preserveFocus = true)
                        showStatusBanner(getString(R.string.warp_registered_ok, savedProfile.endpoint))
                        if (autoConnectAfter || WarpTunnelController.getState() == WarpTunnelState.CONNECTED) {
                            connectWithProfile(savedProfile)
                        }
                    }
                    WarpRegistrationResult.Failed -> {
                        showStatusBanner(getString(R.string.warp_register_failed))
                    }
                }
            }
        }
    }

    private fun connectWithProfile(profile: WarpProfile) {
        val prepareIntent = try {
            VpnService.prepare(this)
        } catch (_: Exception) {
            null
        }
        if (prepareIntent != null) {
            pendingProfileForPermission = profile
            try {
                @Suppress("DEPRECATION")
                startActivityForResult(prepareIntent, REQ_VPN_PERMISSION)
            } catch (_: Exception) {
                pendingProfileForPermission = null
                warpRepository.setAutoConnectEnabled(false)
                showStatusBanner(getString(R.string.warp_permission_denied))
            }
            return
        }

        showStatusBanner(getString(R.string.warp_connecting_hint))
        WarpTunnelController.connect(this, profile) { result ->
            if (isDestroyed || isFinishing) {
                return@connect
            }
            when (result) {
                WarpConnectResult.Connected -> {
                    warpRepository.setAutoConnectEnabled(true)
                    showStatusBanner(getString(R.string.warp_connected_hint))
                }
                WarpConnectResult.PermissionRequired -> {
                    warpRepository.setAutoConnectEnabled(false)
                    showStatusBanner(getString(R.string.warp_permission_denied))
                }
                WarpConnectResult.Failed -> {
                    warpRepository.setAutoConnectEnabled(false)
                    showStatusBanner(getString(R.string.warp_connect_failed))
                }
            }
            renderUi(preserveFocus = true)
        }
    }

    private fun renderUi(focusView: View? = null, preserveFocus: Boolean = false) {
        val state = WarpTunnelController.getState()
        val profile = warpRepository.getProfile()

        val stateLabel = when (state) {
            WarpTunnelState.DISCONNECTED -> getString(R.string.warp_state_disconnected)
            WarpTunnelState.CONNECTING -> getString(R.string.warp_state_connecting)
            WarpTunnelState.CONNECTED -> getString(R.string.warp_state_connected)
            WarpTunnelState.ERROR -> getString(R.string.warp_state_error)
        }

        warpSummary.text = if (profile == null) {
            getString(R.string.warp_summary_no_profile, stateLabel)
        } else {
            val sourceLabel = when (profile.source) {
                WarpProfileSource.AUTO_REGISTERED -> getString(R.string.warp_source_auto)
                WarpProfileSource.IMPORTED -> getString(R.string.warp_source_imported)
            }
            getString(R.string.warp_summary_with_profile, stateLabel, sourceLabel, profile.endpoint)
        }

        val isUpOrConnecting = state == WarpTunnelState.CONNECTED || state == WarpTunnelState.CONNECTING
        warpToggleButton.setText(
            if (isUpOrConnecting) R.string.warp_action_disconnect else R.string.warp_action_connect
        )
        warpToggleButton.setBackgroundResource(
            if (state == WarpTunnelState.CONNECTED) R.drawable.tv_button_active_bg else R.drawable.tv_button_bg
        )
        warpClearButton.isEnabled = profile != null

        val activeEndpoint = profile?.endpoint
        val endpoints = buildList {
            addAll(WireGuardConfigCodec.PRESET_ENDPOINTS)
            if (activeEndpoint != null && activeEndpoint !in this) {
                add(activeEndpoint)
            }
        }

        warpEndpointsContainer.removeAllViews()
        val rowSpacingPx = dpToPx(8)
        val horizontalPaddingPx = dpToPx(20)
        val minButtonHeightPx = dpToPx(48)
        val primaryTextColor = ContextCompat.getColor(this, R.color.text_primary)

        val buttons = mutableListOf<Button>()
        endpoints.forEachIndexed { _, endpoint ->
            val isActive = endpoint == activeEndpoint
            val button = Button(this).apply {
                id = View.generateViewId()
                isAllCaps = false
                minHeight = minButtonHeightPx
                gravity = Gravity.CENTER_VERTICAL or Gravity.START
                setPadding(horizontalPaddingPx, 0, horizontalPaddingPx, 0)
                setTextColor(primaryTextColor)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
                setSingleLine(true)
                ellipsize = TextUtils.TruncateAt.END
                setBackgroundResource(
                    if (isActive) R.drawable.tv_button_active_bg else R.drawable.tv_button_bg
                )
                text = if (isActive) {
                    getString(R.string.warp_endpoint_item_active, endpoint)
                } else {
                    getString(R.string.warp_endpoint_item, endpoint)
                }
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply {
                    bottomMargin = rowSpacingPx
                }
                setOnClickListener { selectEndpoint(endpoint) }
            }
            warpEndpointsContainer.addView(button)
            buttons.add(button)
        }

        val customButton = Button(this).apply {
            id = View.generateViewId()
            isAllCaps = false
            minHeight = minButtonHeightPx
            gravity = Gravity.CENTER_VERTICAL or Gravity.START
            setPadding(horizontalPaddingPx, 0, horizontalPaddingPx, 0)
            setTextColor(primaryTextColor)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
            setBackgroundResource(R.drawable.tv_button_bg)
            setText(R.string.warp_endpoint_custom_button)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
            setOnClickListener { openEndpointEditor(activeEndpoint) }
        }
        warpEndpointsContainer.addView(customButton)
        buttons.add(customButton)

        wireFocusNavigation(buttons)

        if (focusView != null && !preserveFocus) {
            focusView.post { focusView.requestFocus() }
        }
    }

    private fun wireFocusNavigation(endpointButtons: List<Button>) {
        val firstId = endpointButtons.first().id
        warpToggleButton.nextFocusDownId = firstId
        warpGenerateButton.nextFocusDownId = firstId
        warpImportButton.nextFocusDownId = firstId
        warpClearButton.nextFocusDownId = firstId

        endpointButtons.forEachIndexed { index, button ->
            button.nextFocusUpId = endpointButtons.getOrNull(index - 1)?.id ?: R.id.warpToggleButton
            button.nextFocusDownId = endpointButtons.getOrNull(index + 1)?.id ?: button.id
            button.nextFocusLeftId = button.id
            button.nextFocusRightId = button.id
        }
    }

    private fun selectEndpoint(endpoint: String) {
        if (warpRepository.getProfile() == null) {
            showStatusBanner(getString(R.string.warp_need_profile_hint))
            return
        }
        when (val updated = warpRepository.updateEndpoint(endpoint)) {
            is WarpConfigParseResult.Success -> {
                showStatusBanner(getString(R.string.warp_endpoint_updated, updated.profile.endpoint))
                renderUi(preserveFocus = true)
                if (WarpTunnelController.getState() == WarpTunnelState.CONNECTED) {
                    connectWithProfile(updated.profile)
                }
            }
            is WarpConfigParseResult.Failure -> {
                showStatusBanner(getString(errorMessageRes(updated.error)))
            }
        }
    }

    private fun openEndpointEditor(currentEndpoint: String?) {
        if (warpRepository.getProfile() == null) {
            showStatusBanner(getString(R.string.warp_need_profile_hint))
            return
        }
        endpointErrorText.visibility = View.GONE
        endpointInput.setText(currentEndpoint.orEmpty())
        endpointInput.setSelection(endpointInput.text.length)
        endpointEditorOverlay.visibility = View.VISIBLE
        warpContentContainer.descendantFocusability = ViewGroup.FOCUS_BLOCK_DESCENDANTS
        endpointInput.post { endpointInput.requestFocus() }
    }

    private fun closeEndpointEditor() {
        hideKeyboard(endpointInput)
        endpointEditorOverlay.visibility = View.GONE
        warpContentContainer.descendantFocusability = ViewGroup.FOCUS_AFTER_DESCENDANTS
        hideSystemBars()
        warpToggleButton.post { warpToggleButton.requestFocus() }
    }

    private fun submitCustomEndpoint() {
        val raw = endpointInput.text?.toString()
        if (raw.isNullOrBlank()) {
            endpointErrorText.setText(R.string.warp_error_empty)
            endpointErrorText.visibility = View.VISIBLE
            endpointInput.post { endpointInput.requestFocus() }
            return
        }
        when (val updated = warpRepository.updateEndpoint(raw)) {
            is WarpConfigParseResult.Success -> {
                hideKeyboard(endpointInput)
                endpointEditorOverlay.visibility = View.GONE
                warpContentContainer.descendantFocusability = ViewGroup.FOCUS_AFTER_DESCENDANTS
                hideSystemBars()
                renderUi(focusView = warpToggleButton)
                showStatusBanner(getString(R.string.warp_endpoint_updated, updated.profile.endpoint))
                if (WarpTunnelController.getState() == WarpTunnelState.CONNECTED) {
                    connectWithProfile(updated.profile)
                }
            }
            is WarpConfigParseResult.Failure -> {
                endpointErrorText.setText(errorMessageRes(updated.error))
                endpointErrorText.visibility = View.VISIBLE
                endpointInput.post { endpointInput.requestFocus() }
            }
        }
    }

    private fun openImportOverlay() {
        importConfErrorText.visibility = View.GONE
        importConfInput.setText("")
        importConfOverlay.visibility = View.VISIBLE
        warpContentContainer.descendantFocusability = ViewGroup.FOCUS_BLOCK_DESCENDANTS
        importConfInput.post { importConfInput.requestFocus() }
    }

    private fun closeImportOverlay() {
        hideKeyboard(importConfInput)
        importConfOverlay.visibility = View.GONE
        warpContentContainer.descendantFocusability = ViewGroup.FOCUS_AFTER_DESCENDANTS
        hideSystemBars()
        warpImportButton.post { warpImportButton.requestFocus() }
    }

    private fun submitImportConf() {
        val rawConf = importConfInput.text?.toString()
        when (val parsed = WireGuardConfigCodec.parseConf(rawConf, WarpProfileSource.IMPORTED)) {
            is WarpConfigParseResult.Success -> {
                warpRepository.saveProfile(parsed.profile)
                hideKeyboard(importConfInput)
                importConfOverlay.visibility = View.GONE
                warpContentContainer.descendantFocusability = ViewGroup.FOCUS_AFTER_DESCENDANTS
                hideSystemBars()
                renderUi(focusView = warpToggleButton)
                showStatusBanner(getString(R.string.warp_import_saved, parsed.profile.endpoint))
                if (WarpTunnelController.getState() == WarpTunnelState.CONNECTED) {
                    connectWithProfile(parsed.profile)
                }
            }
            is WarpConfigParseResult.Failure -> {
                importConfErrorText.setText(errorMessageRes(parsed.error))
                importConfErrorText.visibility = View.VISIBLE
                importConfInput.post { importConfInput.requestFocus() }
            }
        }
    }

    private fun openClearConfirm() {
        if (warpRepository.getProfile() == null) {
            return
        }
        clearConfirmOverlay.visibility = View.VISIBLE
        warpContentContainer.descendantFocusability = ViewGroup.FOCUS_BLOCK_DESCENDANTS
        clearCancelButton.post { clearCancelButton.requestFocus() }
    }

    private fun closeClearConfirm() {
        clearConfirmOverlay.visibility = View.GONE
        warpContentContainer.descendantFocusability = ViewGroup.FOCUS_AFTER_DESCENDANTS
        hideSystemBars()
        warpImportButton.post { warpImportButton.requestFocus() }
    }

    private fun confirmClearCredentials() {
        clearConfirmOverlay.visibility = View.GONE
        warpContentContainer.descendantFocusability = ViewGroup.FOCUS_AFTER_DESCENDANTS
        hideSystemBars()
        warpRepository.clearProfile()
        WarpTunnelController.disconnect(this) {
            if (!isDestroyed && !isFinishing) {
                renderUi(focusView = warpGenerateButton)
                showStatusBanner(getString(R.string.warp_cleared_hint))
            }
        }
    }

    private fun errorMessageRes(error: WarpConfigError): Int = when (error) {
        WarpConfigError.EMPTY -> R.string.warp_error_empty
        WarpConfigError.INVALID_PRIVATE_KEY -> R.string.warp_error_invalid_private_key
        WarpConfigError.MISSING_ADDRESS -> R.string.warp_error_missing_address
        WarpConfigError.INVALID_ADDRESS -> R.string.warp_error_invalid_address
        WarpConfigError.INVALID_PUBLIC_KEY -> R.string.warp_error_invalid_public_key
        WarpConfigError.INVALID_ENDPOINT -> R.string.warp_error_invalid_endpoint
        WarpConfigError.INVALID_MTU -> R.string.warp_error_invalid_mtu
    }

    private fun showStatusBanner(message: String) {
        mainHandler.removeCallbacks(hideStatusRunnable)
        warpStatusBanner.text = message
        warpStatusBanner.visibility = View.VISIBLE
        mainHandler.postDelayed(hideStatusRunnable, STATUS_BANNER_DURATION_MS)
    }

    private fun hideKeyboard(target: View) {
        try {
            val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
            imm?.hideSoftInputFromWindow(target.windowToken, 0)
        } catch (_: Exception) {
        }
    }

    private fun hideSystemBars() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.hide(WindowInsetsCompat.Type.systemBars())
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
    }

    private fun dpToPx(dp: Int): Int = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP,
        dp.toFloat(),
        resources.displayMetrics
    ).toInt()

    companion object {
        private const val REQ_VPN_PERMISSION = 4012
        private const val STATUS_BANNER_DURATION_MS = 3_500L
    }
}
