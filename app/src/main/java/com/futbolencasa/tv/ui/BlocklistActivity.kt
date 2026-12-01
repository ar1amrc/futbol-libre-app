package com.futbolencasa.tv.ui

import android.app.Activity
import android.content.Context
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
import com.futbolencasa.tv.BuildConfig
import com.futbolencasa.tv.R
import com.futbolencasa.tv.data.BlocklistRepository
import com.futbolencasa.tv.data.MirrorRepository
import com.futbolencasa.tv.data.RemoteSyncResult
import com.futbolencasa.tv.domain.BlocklistDomainError
import com.futbolencasa.tv.domain.BlocklistMutationResult
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

class BlocklistActivity : Activity() {

    private lateinit var mirrorRepository: MirrorRepository
    private lateinit var blocklistRepository: BlocklistRepository

    private lateinit var blocklistContentContainer: LinearLayout
    private lateinit var blocklistSummary: TextView
    private lateinit var blocklistBackButton: Button
    private lateinit var syncBlocklistButton: Button
    private lateinit var addDomainButton: Button
    private lateinit var restoreBuiltInButton: Button
    private lateinit var customDomainsContainer: LinearLayout

    private lateinit var domainEditorOverlay: FrameLayout
    private lateinit var domainInput: EditText
    private lateinit var domainErrorText: TextView
    private lateinit var domainSaveButton: Button
    private lateinit var domainCancelButton: Button

    private lateinit var restoreConfirmOverlay: FrameLayout
    private lateinit var restoreConfirmButton: Button
    private lateinit var restoreCancelButton: Button

    private lateinit var blocklistStatusBanner: TextView

    private val mainHandler = Handler(Looper.getMainLooper())
    private val hideStatusRunnable = Runnable { blocklistStatusBanner.visibility = View.GONE }
    private val syncExecutor: ExecutorService = Executors.newSingleThreadExecutor()

    private var isSyncing: Boolean = false
    private var consumedBackPress: Boolean = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setContentView(R.layout.activity_blocklist)
        hideSystemBars()

        mirrorRepository = MirrorRepository(this)
        blocklistRepository = BlocklistRepository(this)
        bindViews()
        bindActions()
        renderBlocklist(focusTargetView = syncBlocklistButton)
    }

    override fun onResume() {
        super.onResume()
        hideSystemBars()
    }

    override fun onDestroy() {
        mainHandler.removeCallbacks(hideStatusRunnable)
        syncExecutor.shutdownNow()
        super.onDestroy()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            hideSystemBars()
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (KeyEventAdapter.isBackEquivalent(event.keyCode)) {
            if (event.action == KeyEvent.ACTION_DOWN) {
                when {
                    domainEditorOverlay.visibility == View.VISIBLE -> {
                        consumedBackPress = true
                        closeDomainEditor()
                        return true
                    }
                    restoreConfirmOverlay.visibility == View.VISIBLE -> {
                        consumedBackPress = true
                        closeRestoreConfirm()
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
        blocklistContentContainer = findViewById(R.id.blocklistContentContainer)
        blocklistSummary = findViewById(R.id.blocklistSummary)
        blocklistBackButton = findViewById(R.id.blocklistBackButton)
        syncBlocklistButton = findViewById(R.id.syncBlocklistButton)
        addDomainButton = findViewById(R.id.addDomainButton)
        restoreBuiltInButton = findViewById(R.id.restoreBuiltInButton)
        customDomainsContainer = findViewById(R.id.customDomainsContainer)
        domainEditorOverlay = findViewById(R.id.domainEditorOverlay)
        domainInput = findViewById(R.id.domainInput)
        domainErrorText = findViewById(R.id.domainErrorText)
        domainSaveButton = findViewById(R.id.domainSaveButton)
        domainCancelButton = findViewById(R.id.domainCancelButton)
        restoreConfirmOverlay = findViewById(R.id.restoreConfirmOverlay)
        restoreConfirmButton = findViewById(R.id.restoreConfirmButton)
        restoreCancelButton = findViewById(R.id.restoreCancelButton)
        blocklistStatusBanner = findViewById(R.id.blocklistStatusBanner)
    }

    private fun bindActions() {
        blocklistBackButton.setOnClickListener {
            finish()
        }
        syncBlocklistButton.setOnClickListener {
            triggerManualSync()
        }
        addDomainButton.setOnClickListener {
            openDomainEditor()
        }
        restoreBuiltInButton.setOnClickListener {
            openRestoreConfirm()
        }
        domainSaveButton.setOnClickListener {
            submitDomainEditor()
        }
        domainCancelButton.setOnClickListener {
            closeDomainEditor()
        }
        domainInput.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                submitDomainEditor()
                true
            } else {
                false
            }
        }
        restoreConfirmButton.setOnClickListener {
            confirmRestoreBuiltIn()
        }
        restoreCancelButton.setOnClickListener {
            closeRestoreConfirm()
        }
    }

    private fun triggerManualSync() {
        if (isSyncing) {
            return
        }
        isSyncing = true
        syncBlocklistButton.isEnabled = false
        showStatusBanner(getString(R.string.blocklist_syncing))
        val mirrorHosts = mirrorRepository.getAllowedHosts()
        syncExecutor.execute {
            val result = blocklistRepository.syncRemote(mirrorHosts, BuildConfig.VERSION_NAME)
            mainHandler.post {
                if (isDestroyed || isFinishing) {
                    return@post
                }
                isSyncing = false
                syncBlocklistButton.isEnabled = true
                renderBlocklist(focusTargetView = syncBlocklistButton)
                val bannerText = when (result) {
                    is RemoteSyncResult.Updated ->
                        getString(R.string.blocklist_sync_updated, result.totalActiveDomains)
                    is RemoteSyncResult.Unchanged ->
                        getString(R.string.blocklist_sync_unchanged, result.totalActiveDomains)
                    RemoteSyncResult.Failed ->
                        getString(R.string.blocklist_sync_failed)
                }
                showStatusBanner(bannerText)
            }
        }
    }

    private fun renderBlocklist(focusTargetView: View? = null, focusDomain: String? = null) {
        val status = blocklistRepository.getStatus(mirrorRepository.getAllowedHosts())
        blocklistSummary.text = if (status.isUsingRemote) {
            val dateEpoch = status.lastSyncEpochMs
            if (dateEpoch != null) {
                val formatted = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
                    .format(Date(dateEpoch))
                getString(R.string.blocklist_summary_remote, status.totalActiveDomains, formatted)
            } else {
                getString(R.string.blocklist_summary_remote_no_date, status.totalActiveDomains)
            }
        } else {
            getString(R.string.blocklist_summary_builtin, status.totalActiveDomains)
        }

        customDomainsContainer.removeAllViews()
        val domains = status.customDomains
        if (domains.isEmpty()) {
            val emptyView = TextView(this).apply {
                text = getString(R.string.blocklist_custom_empty)
                setTextColor(ContextCompat.getColor(this@BlocklistActivity, R.color.text_secondary))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 19f)
                setPadding(dpToPx(4), dpToPx(8), dpToPx(4), dpToPx(8))
            }
            customDomainsContainer.addView(emptyView)
            wireFocusNavigation(emptyList())
            val fallbackFocus = focusTargetView ?: syncBlocklistButton
            fallbackFocus.post { fallbackFocus.requestFocus() }
            return
        }

        val rowSpacingPx = dpToPx(10)
        val horizontalPaddingPx = dpToPx(20)
        val minButtonHeightPx = dpToPx(52)
        val deleteMinWidthPx = dpToPx(120)
        val primaryTextColor = ContextCompat.getColor(this, R.color.text_primary)

        val rows = domains.mapIndexed { index, domain ->
            val rowLayout = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply {
                    if (index < domains.lastIndex) {
                        bottomMargin = rowSpacingPx
                    }
                }
            }

            val domainLabel = TextView(this).apply {
                layoutParams = LinearLayout.LayoutParams(
                    0,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    1f
                )
                minHeight = minButtonHeightPx
                gravity = Gravity.CENTER_VERTICAL or Gravity.START
                setPadding(horizontalPaddingPx, 0, horizontalPaddingPx, 0)
                setBackgroundResource(R.drawable.tv_input_bg)
                text = domain
                setTextColor(primaryTextColor)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 19f)
                setSingleLine(true)
                ellipsize = TextUtils.TruncateAt.END
            }

            val deleteButton = Button(this).apply {
                id = View.generateViewId()
                isAllCaps = false
                minWidth = deleteMinWidthPx
                minHeight = minButtonHeightPx
                setTextColor(primaryTextColor)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
                setBackgroundResource(R.drawable.tv_button_danger_bg)
                setText(R.string.settings_delete)
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply {
                    marginStart = dpToPx(12)
                }
                setOnClickListener {
                    deleteCustomDomain(domain, nextFocusIndex = index)
                }
            }

            rowLayout.addView(domainLabel)
            rowLayout.addView(deleteButton)
            customDomainsContainer.addView(rowLayout)
            DomainRow(domain, deleteButton)
        }

        wireFocusNavigation(rows)

        val resolvedFocus = when {
            focusDomain != null -> rows.firstOrNull { it.domain == focusDomain }?.deleteButton
            focusTargetView != null -> focusTargetView
            else -> rows.first().deleteButton
        } ?: syncBlocklistButton
        resolvedFocus.post { resolvedFocus.requestFocus() }
    }

    private fun wireFocusNavigation(rows: List<DomainRow>) {
        if (rows.isEmpty()) {
            syncBlocklistButton.nextFocusDownId = syncBlocklistButton.id
            addDomainButton.nextFocusDownId = addDomainButton.id
            restoreBuiltInButton.nextFocusDownId = restoreBuiltInButton.id
            return
        }

        val firstDeleteId = rows.first().deleteButton.id
        syncBlocklistButton.nextFocusDownId = firstDeleteId
        addDomainButton.nextFocusDownId = firstDeleteId
        restoreBuiltInButton.nextFocusDownId = firstDeleteId

        rows.forEachIndexed { index, row ->
            val previousDeleteId = rows.getOrNull(index - 1)?.deleteButton?.id ?: R.id.addDomainButton
            val nextDeleteId = rows.getOrNull(index + 1)?.deleteButton?.id ?: row.deleteButton.id
            row.deleteButton.nextFocusUpId = previousDeleteId
            row.deleteButton.nextFocusDownId = nextDeleteId
            row.deleteButton.nextFocusLeftId = row.deleteButton.id
            row.deleteButton.nextFocusRightId = row.deleteButton.id
        }
    }

    private fun deleteCustomDomain(domain: String, nextFocusIndex: Int) {
        val result = blocklistRepository.deleteCustomDomain(domain)
        if (result is BlocklistMutationResult.Success) {
            val remaining = result.customDomains
            val fallbackDomain = remaining.getOrNull(nextFocusIndex) ?: remaining.lastOrNull()
            renderBlocklist(
                focusTargetView = if (fallbackDomain == null) addDomainButton else null,
                focusDomain = fallbackDomain
            )
            showStatusBanner(getString(R.string.blocklist_domain_deleted, result.affectedDomain))
        } else {
            showStatusBanner(getString(R.string.blocklist_error_not_found))
        }
    }

    private fun openDomainEditor() {
        domainErrorText.visibility = View.GONE
        domainInput.setText("")
        domainEditorOverlay.visibility = View.VISIBLE
        blocklistContentContainer.descendantFocusability = ViewGroup.FOCUS_BLOCK_DESCENDANTS
        domainInput.post { domainInput.requestFocus() }
    }

    private fun closeDomainEditor() {
        hideKeyboard()
        domainEditorOverlay.visibility = View.GONE
        blocklistContentContainer.descendantFocusability = ViewGroup.FOCUS_AFTER_DESCENDANTS
        hideSystemBars()
        addDomainButton.post { addDomainButton.requestFocus() }
    }

    private fun submitDomainEditor() {
        val raw = domainInput.text?.toString()
        val result = blocklistRepository.addCustomDomain(raw, mirrorRepository.getAllowedHosts())
        when (result) {
            is BlocklistMutationResult.Success -> {
                hideKeyboard()
                domainEditorOverlay.visibility = View.GONE
                blocklistContentContainer.descendantFocusability = ViewGroup.FOCUS_AFTER_DESCENDANTS
                hideSystemBars()
                renderBlocklist(focusDomain = result.affectedDomain)
                showStatusBanner(getString(R.string.blocklist_domain_added, result.affectedDomain))
            }
            is BlocklistMutationResult.Failure -> {
                domainErrorText.setText(errorMessageRes(result.error))
                domainErrorText.visibility = View.VISIBLE
                domainInput.post { domainInput.requestFocus() }
            }
        }
    }

    private fun openRestoreConfirm() {
        restoreConfirmOverlay.visibility = View.VISIBLE
        blocklistContentContainer.descendantFocusability = ViewGroup.FOCUS_BLOCK_DESCENDANTS
        restoreCancelButton.post { restoreCancelButton.requestFocus() }
    }

    private fun closeRestoreConfirm() {
        restoreConfirmOverlay.visibility = View.GONE
        blocklistContentContainer.descendantFocusability = ViewGroup.FOCUS_AFTER_DESCENDANTS
        hideSystemBars()
        restoreBuiltInButton.post { restoreBuiltInButton.requestFocus() }
    }

    private fun confirmRestoreBuiltIn() {
        blocklistRepository.restoreBuiltIn()
        restoreConfirmOverlay.visibility = View.GONE
        blocklistContentContainer.descendantFocusability = ViewGroup.FOCUS_AFTER_DESCENDANTS
        hideSystemBars()
        renderBlocklist(focusTargetView = syncBlocklistButton)
        showStatusBanner(getString(R.string.blocklist_restored))
    }

    private fun errorMessageRes(error: BlocklistDomainError): Int = when (error) {
        BlocklistDomainError.EMPTY -> R.string.blocklist_error_empty
        BlocklistDomainError.INVALID_FORMAT -> R.string.blocklist_error_invalid
        BlocklistDomainError.DUPLICATE -> R.string.blocklist_error_duplicate
        BlocklistDomainError.PROTECTED_MIRROR -> R.string.blocklist_error_protected_mirror
        BlocklistDomainError.NOT_FOUND -> R.string.blocklist_error_not_found
    }

    private fun showStatusBanner(message: String) {
        mainHandler.removeCallbacks(hideStatusRunnable)
        blocklistStatusBanner.text = message
        blocklistStatusBanner.visibility = View.VISIBLE
        mainHandler.postDelayed(hideStatusRunnable, STATUS_BANNER_DURATION_MS)
    }

    private fun hideKeyboard() {
        try {
            val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
            imm?.hideSoftInputFromWindow(domainInput.windowToken, 0)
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

    private data class DomainRow(
        val domain: String,
        val deleteButton: Button
    )

    companion object {
        private const val STATUS_BANNER_DURATION_MS = 3_500L
    }
}
