package com.futbolencasa.tv.ui

import android.app.Activity
import android.content.Context
import android.content.Intent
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
import com.futbolencasa.tv.data.MirrorRepository
import com.futbolencasa.tv.domain.MirrorMutationResult
import com.futbolencasa.tv.domain.MirrorValidationError
import com.futbolencasa.tv.domain.UrlValidator
import com.futbolencasa.tv.domain.model.Mirror

class SettingsActivity : Activity() {

    private lateinit var mirrorRepository: MirrorRepository
    private lateinit var settingsContentContainer: LinearLayout
    private lateinit var settingsSubtitle: TextView
    private lateinit var checkUpdatesButton: Button
    private lateinit var blocklistButton: Button
    private lateinit var warpSettingsButton: Button
    private lateinit var addMirrorButton: Button
    private lateinit var backToViewerButton: Button
    private lateinit var mirrorListContainer: LinearLayout
    private lateinit var editorOverlay: FrameLayout
    private lateinit var editorTitle: TextView
    private lateinit var editorUrlInput: EditText
    private lateinit var editorErrorText: TextView
    private lateinit var editorSaveButton: Button
    private lateinit var editorCancelButton: Button
    private lateinit var deleteConfirmOverlay: FrameLayout
    private lateinit var deleteConfirmUrl: TextView
    private lateinit var deleteConfirmButton: Button
    private lateinit var deleteCancelButton: Button
    private lateinit var settingsStatusBanner: TextView
    private lateinit var updateFlowController: UpdateFlowController

    private val statusHandler = Handler(Looper.getMainLooper())
    private val hideStatusRunnable = Runnable { settingsStatusBanner.visibility = View.GONE }

    private var editingOriginalUrl: String? = null
    private var pendingDeleteUrl: String? = null
    private var consumedBackPress: Boolean = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setContentView(R.layout.activity_settings)
        hideSystemBars()

        mirrorRepository = MirrorRepository(this)
        bindViews()
        updateFlowController = UpdateFlowController(
            activity = this,
            rootView = findViewById(android.R.id.content),
            onVisibilityChanged = { visible ->
                if (visible) {
                    statusHandler.removeCallbacks(hideStatusRunnable)
                    settingsStatusBanner.visibility = View.GONE
                    settingsContentContainer.descendantFocusability = ViewGroup.FOCUS_BLOCK_DESCENDANTS
                } else {
                    settingsContentContainer.descendantFocusability = ViewGroup.FOCUS_AFTER_DESCENDANTS
                    hideSystemBars()
                    checkUpdatesButton.post { checkUpdatesButton.requestFocus() }
                }
            },
            canShowAutoPrompt = { false }
        )
        bindActions()
        renderMirrors()
    }

    override fun onResume() {
        super.onResume()
        hideSystemBars()
        updateFlowController.onResume()
    }

    override fun onDestroy() {
        statusHandler.removeCallbacks(hideStatusRunnable)
        updateFlowController.destroy()
        super.onDestroy()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            hideSystemBars()
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (updateFlowController.isOverlayVisible) {
            if (KeyEventAdapter.isBackEquivalent(event.keyCode)) {
                if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
                    if (updateFlowController.handleBackPressed()) {
                        consumedBackPress = true
                        return true
                    }
                } else if (event.action == KeyEvent.ACTION_UP && consumedBackPress) {
                    consumedBackPress = false
                    return true
                }
            }
            return super.dispatchKeyEvent(event)
        }

        if (KeyEventAdapter.isBackEquivalent(event.keyCode)) {
            if (event.action == KeyEvent.ACTION_DOWN) {
                when {
                    editorOverlay.visibility == View.VISIBLE -> {
                        consumedBackPress = true
                        closeEditor(restoreFocusUrl = editingOriginalUrl)
                        return true
                    }
                    deleteConfirmOverlay.visibility == View.VISIBLE -> {
                        consumedBackPress = true
                        closeDeleteConfirm(restoreFocusUrl = pendingDeleteUrl)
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
        settingsContentContainer = findViewById(R.id.settingsContentContainer)
        settingsSubtitle = findViewById(R.id.settingsSubtitle)
        checkUpdatesButton = findViewById(R.id.checkUpdatesButton)
        blocklistButton = findViewById(R.id.blocklistButton)
        warpSettingsButton = findViewById(R.id.warpSettingsButton)
        addMirrorButton = findViewById(R.id.addMirrorButton)
        backToViewerButton = findViewById(R.id.backToViewerButton)
        mirrorListContainer = findViewById(R.id.mirrorListContainer)
        editorOverlay = findViewById(R.id.editorOverlay)
        editorTitle = findViewById(R.id.editorTitle)
        editorUrlInput = findViewById(R.id.editorUrlInput)
        editorErrorText = findViewById(R.id.editorErrorText)
        editorSaveButton = findViewById(R.id.editorSaveButton)
        editorCancelButton = findViewById(R.id.editorCancelButton)
        deleteConfirmOverlay = findViewById(R.id.deleteConfirmOverlay)
        deleteConfirmUrl = findViewById(R.id.deleteConfirmUrl)
        deleteConfirmButton = findViewById(R.id.deleteConfirmButton)
        deleteCancelButton = findViewById(R.id.deleteCancelButton)
        settingsStatusBanner = findViewById(R.id.settingsStatusBanner)
    }

    private fun bindActions() {
        checkUpdatesButton.setOnClickListener {
            showStatusBanner(getString(R.string.settings_checking_updates))
            updateFlowController.checkForUpdates(isManual = true) { statusMessage ->
                showStatusBanner(statusMessage)
            }
        }
        blocklistButton.setOnClickListener {
            startActivity(Intent(this, BlocklistActivity::class.java))
        }
        warpSettingsButton.setOnClickListener {
            startActivity(Intent(this, WarpSettingsActivity::class.java))
        }
        addMirrorButton.setOnClickListener {
            openEditor(originalUrl = null)
        }
        backToViewerButton.setOnClickListener {
            finish()
        }
        editorSaveButton.setOnClickListener {
            submitEditor()
        }
        editorCancelButton.setOnClickListener {
            closeEditor(restoreFocusUrl = editingOriginalUrl)
        }
        editorUrlInput.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                submitEditor()
                true
            } else {
                false
            }
        }
        deleteConfirmButton.setOnClickListener {
            confirmDelete()
        }
        deleteCancelButton.setOnClickListener {
            closeDeleteConfirm(restoreFocusUrl = pendingDeleteUrl)
        }
    }

    private fun renderMirrors(focusUrl: String? = null) {
        val mirrors = mirrorRepository.getMirrors()
        val activeMirror = mirrorRepository.getActiveMirror()
        val activeKey = UrlValidator.canonicalKey(activeMirror.url)
        val requestedFocusKey = UrlValidator.canonicalKey(focusUrl) ?: activeKey

        settingsSubtitle.text = getString(
            R.string.settings_subtitle_with_version,
            activeMirror.label,
            BuildConfig.VERSION_NAME
        )
        mirrorListContainer.removeAllViews()

        val rowSpacingPx = dpToPx(10)
        val horizontalPaddingPx = dpToPx(20)
        val actionSpacingPx = dpToPx(12)
        val minButtonHeightPx = dpToPx(54)
        val actionMinWidthPx = dpToPx(120)
        val primaryTextColor = ContextCompat.getColor(this, R.color.text_primary)

        val rows = mirrors.mapIndexed { index, mirror ->
            val isActive = UrlValidator.canonicalKey(mirror.url) == activeKey
            val rowLayout = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply {
                    if (index < mirrors.lastIndex) {
                        bottomMargin = rowSpacingPx
                    }
                }
            }

            val primaryButton = Button(this).apply {
                id = View.generateViewId()
                isAllCaps = false
                minHeight = minButtonHeightPx
                gravity = Gravity.CENTER_VERTICAL or Gravity.START
                setPadding(horizontalPaddingPx, 0, horizontalPaddingPx, 0)
                setTextColor(primaryTextColor)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 19f)
                setSingleLine(true)
                ellipsize = TextUtils.TruncateAt.END
                setBackgroundResource(
                    if (isActive) R.drawable.tv_button_active_bg else R.drawable.tv_button_bg
                )
                text = if (isActive) {
                    getString(R.string.settings_mirror_item_active, mirror.label, mirror.url)
                } else {
                    getString(R.string.settings_mirror_item, mirror.label, mirror.url)
                }
                layoutParams = LinearLayout.LayoutParams(
                    0,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    1f
                )
                setOnClickListener {
                    mirrorRepository.setActiveMirror(mirror.url, markPendingReload = true)
                    finish()
                }
            }
            rowLayout.addView(primaryButton)

            var editButton: Button? = null
            var deleteButton: Button? = null
            if (!mirror.isBuiltIn) {
                editButton = Button(this).apply {
                    id = View.generateViewId()
                    isAllCaps = false
                    minWidth = actionMinWidthPx
                    minHeight = minButtonHeightPx
                    setTextColor(primaryTextColor)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
                    setBackgroundResource(R.drawable.tv_button_bg)
                    setText(R.string.settings_edit)
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply {
                        marginStart = actionSpacingPx
                    }
                    setOnClickListener {
                        openEditor(originalUrl = mirror.url)
                    }
                }
                deleteButton = Button(this).apply {
                    id = View.generateViewId()
                    isAllCaps = false
                    minWidth = actionMinWidthPx
                    minHeight = minButtonHeightPx
                    setTextColor(primaryTextColor)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
                    setBackgroundResource(R.drawable.tv_button_danger_bg)
                    setText(R.string.settings_delete)
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply {
                        marginStart = actionSpacingPx
                    }
                    setOnClickListener {
                        openDeleteConfirm(mirror.url)
                    }
                }
                rowLayout.addView(editButton)
                rowLayout.addView(deleteButton)
            }

            mirrorListContainer.addView(rowLayout)
            MirrorRow(mirror, primaryButton, editButton, deleteButton)
        }

        wireFocusNavigation(rows)

        val focusTarget = rows.firstOrNull {
            UrlValidator.canonicalKey(it.mirror.url) == requestedFocusKey
        }?.primary ?: rows.firstOrNull()?.primary ?: addMirrorButton
        focusTarget.post { focusTarget.requestFocus() }
    }

    private fun wireFocusNavigation(rows: List<MirrorRow>) {
        if (rows.isEmpty()) {
            checkUpdatesButton.nextFocusDownId = checkUpdatesButton.id
            warpSettingsButton.nextFocusDownId = warpSettingsButton.id
            blocklistButton.nextFocusDownId = blocklistButton.id
            addMirrorButton.nextFocusDownId = addMirrorButton.id
            backToViewerButton.nextFocusDownId = checkUpdatesButton.id
            return
        }
        val firstRow = rows.first()
        checkUpdatesButton.nextFocusDownId = firstRow.primary.id
        warpSettingsButton.nextFocusDownId = firstRow.primary.id
        blocklistButton.nextFocusDownId = firstRow.primary.id
        addMirrorButton.nextFocusDownId = firstRow.primary.id
        backToViewerButton.nextFocusDownId = checkUpdatesButton.id

        rows.forEachIndexed { index, row ->
            val previousRow = rows.getOrNull(index - 1)
            val nextRow = rows.getOrNull(index + 1)

            row.primary.nextFocusUpId = previousRow?.primary?.id ?: R.id.addMirrorButton
            row.primary.nextFocusDownId = nextRow?.primary?.id ?: row.primary.id
            row.primary.nextFocusLeftId = row.primary.id
            row.primary.nextFocusRightId = row.edit?.id ?: row.primary.id

            val edit = row.edit
            val delete = row.delete
            if (edit != null && delete != null) {
                edit.nextFocusLeftId = row.primary.id
                edit.nextFocusRightId = delete.id
                edit.nextFocusUpId = previousRow?.edit?.id ?: previousRow?.primary?.id ?: R.id.blocklistButton
                edit.nextFocusDownId = nextRow?.edit?.id ?: nextRow?.primary?.id ?: edit.id

                delete.nextFocusLeftId = edit.id
                delete.nextFocusRightId = delete.id
                delete.nextFocusUpId = previousRow?.delete?.id ?: previousRow?.primary?.id ?: R.id.checkUpdatesButton
                delete.nextFocusDownId = nextRow?.delete?.id ?: nextRow?.primary?.id ?: delete.id
            }
        }
    }

    private fun openEditor(originalUrl: String?) {
        editingOriginalUrl = originalUrl
        editorTitle.setText(
            if (originalUrl == null) R.string.settings_editor_add_title else R.string.settings_editor_edit_title
        )
        editorErrorText.visibility = View.GONE
        editorUrlInput.setText(originalUrl.orEmpty())
        editorUrlInput.setSelection(editorUrlInput.text.length)
        editorOverlay.visibility = View.VISIBLE
        settingsContentContainer.descendantFocusability = ViewGroup.FOCUS_BLOCK_DESCENDANTS
        editorUrlInput.post { editorUrlInput.requestFocus() }
    }

    private fun closeEditor(restoreFocusUrl: String? = null) {
        hideKeyboard()
        editingOriginalUrl = null
        editorOverlay.visibility = View.GONE
        settingsContentContainer.descendantFocusability = ViewGroup.FOCUS_AFTER_DESCENDANTS
        hideSystemBars()
        if (restoreFocusUrl != null) {
            focusMirrorRow(restoreFocusUrl)
        } else {
            addMirrorButton.post { addMirrorButton.requestFocus() }
        }
    }

    private fun submitEditor() {
        val rawInput = editorUrlInput.text?.toString()
        val original = editingOriginalUrl
        val result = if (original == null) {
            mirrorRepository.addCustomMirror(rawInput)
        } else {
            mirrorRepository.editCustomMirror(original, rawInput)
        }
        when (result) {
            is MirrorMutationResult.Success -> {
                val savedUrl = result.savedMirror?.url
                hideKeyboard()
                editingOriginalUrl = null
                editorOverlay.visibility = View.GONE
                settingsContentContainer.descendantFocusability = ViewGroup.FOCUS_AFTER_DESCENDANTS
                hideSystemBars()
                renderMirrors(focusUrl = savedUrl)
            }
            is MirrorMutationResult.Failure -> {
                editorErrorText.setText(errorMessageRes(result.error))
                editorErrorText.visibility = View.VISIBLE
                editorUrlInput.post { editorUrlInput.requestFocus() }
            }
        }
    }

    private fun openDeleteConfirm(targetUrl: String) {
        pendingDeleteUrl = targetUrl
        deleteConfirmUrl.text = targetUrl
        deleteConfirmOverlay.visibility = View.VISIBLE
        settingsContentContainer.descendantFocusability = ViewGroup.FOCUS_BLOCK_DESCENDANTS
        deleteCancelButton.post { deleteCancelButton.requestFocus() }
    }

    private fun closeDeleteConfirm(restoreFocusUrl: String? = null) {
        pendingDeleteUrl = null
        deleteConfirmOverlay.visibility = View.GONE
        settingsContentContainer.descendantFocusability = ViewGroup.FOCUS_AFTER_DESCENDANTS
        hideSystemBars()
        if (restoreFocusUrl != null) {
            focusMirrorRow(restoreFocusUrl)
        }
    }

    private fun confirmDelete() {
        val targetUrl = pendingDeleteUrl ?: return
        mirrorRepository.deleteCustomMirror(targetUrl)
        pendingDeleteUrl = null
        deleteConfirmOverlay.visibility = View.GONE
        settingsContentContainer.descendantFocusability = ViewGroup.FOCUS_AFTER_DESCENDANTS
        hideSystemBars()
        renderMirrors()
    }

    private fun focusMirrorRow(targetUrl: String) {
        val targetKey = UrlValidator.canonicalKey(targetUrl)
        val childrenCount = mirrorListContainer.childCount
        for (i in 0 until childrenCount) {
            val row = mirrorListContainer.getChildAt(i) as? ViewGroup ?: continue
            val primary = row.getChildAt(0) as? Button ?: continue
            val label = primary.text?.toString().orEmpty()
            if (targetKey != null && label.contains(targetUrl, ignoreCase = true)) {
                primary.post { primary.requestFocus() }
                return
            }
        }
        addMirrorButton.post { addMirrorButton.requestFocus() }
    }

    private fun errorMessageRes(error: MirrorValidationError): Int = when (error) {
        MirrorValidationError.EMPTY -> R.string.settings_error_empty
        MirrorValidationError.INVALID_OR_INSECURE -> R.string.settings_error_invalid
        MirrorValidationError.DUPLICATE -> R.string.settings_error_duplicate
        MirrorValidationError.PROTECTED_BUILT_IN -> R.string.settings_error_protected
        MirrorValidationError.NOT_FOUND -> R.string.settings_error_not_found
    }

    private fun showStatusBanner(message: String) {
        statusHandler.removeCallbacks(hideStatusRunnable)
        settingsStatusBanner.text = message
        settingsStatusBanner.visibility = View.VISIBLE
        statusHandler.postDelayed(hideStatusRunnable, STATUS_BANNER_DURATION_MS)
    }

    private fun hideKeyboard() {
        try {
            val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
            imm?.hideSoftInputFromWindow(editorUrlInput.windowToken, 0)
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

    private data class MirrorRow(
        val mirror: Mirror,
        val primary: Button,
        val edit: Button?,
        val delete: Button?
    )

    companion object {
        private const val STATUS_BANNER_DURATION_MS = 3_500L
    }
}
