package com.futbolencasa.tv.ui

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.View
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.core.content.FileProvider
import com.futbolencasa.tv.BuildConfig
import com.futbolencasa.tv.R
import com.futbolencasa.tv.data.ApkDownloadResult
import com.futbolencasa.tv.data.GitHubUpdateClient
import com.futbolencasa.tv.data.UpdatePreferences
import com.futbolencasa.tv.domain.UpdateChecker
import com.futbolencasa.tv.domain.model.AvailableUpdate
import com.futbolencasa.tv.domain.model.UpdateCheckOutcome
import java.io.File
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

class UpdateFlowController(
    private val activity: Activity,
    rootView: View,
    private val onVisibilityChanged: (Boolean) -> Unit,
    private val canShowAutoPrompt: () -> Boolean
) {

    private val updateOverlay: FrameLayout = rootView.findViewById(R.id.updateOverlay)
    private val updateTitle: TextView = rootView.findViewById(R.id.updateTitle)
    private val updateVersionInfo: TextView = rootView.findViewById(R.id.updateVersionInfo)
    private val updateNotes: TextView = rootView.findViewById(R.id.updateNotes)
    private val updateProgressContainer: LinearLayout = rootView.findViewById(R.id.updateProgressContainer)
    private val updateProgressText: TextView = rootView.findViewById(R.id.updateProgressText)
    private val updateProgressBar: ProgressBar = rootView.findViewById(R.id.updateProgressBar)
    private val updateErrorText: TextView = rootView.findViewById(R.id.updateErrorText)
    private val updatePromptActions: LinearLayout = rootView.findViewById(R.id.updatePromptActions)
    private val updateNowButton: Button = rootView.findViewById(R.id.updateNowButton)
    private val updateLaterButton: Button = rootView.findViewById(R.id.updateLaterButton)
    private val updateSkipButton: Button = rootView.findViewById(R.id.updateSkipButton)
    private val updateDownloadActions: LinearLayout = rootView.findViewById(R.id.updateDownloadActions)
    private val updateCancelDownloadButton: Button = rootView.findViewById(R.id.updateCancelDownloadButton)
    private val updatePermissionActions: LinearLayout = rootView.findViewById(R.id.updatePermissionActions)
    private val updateOpenSettingsButton: Button = rootView.findViewById(R.id.updateOpenSettingsButton)
    private val updatePermissionCancelButton: Button = rootView.findViewById(R.id.updatePermissionCancelButton)
    private val updateErrorActions: LinearLayout = rootView.findViewById(R.id.updateErrorActions)
    private val updateRetryButton: Button = rootView.findViewById(R.id.updateRetryButton)
    private val updateCloseErrorButton: Button = rootView.findViewById(R.id.updateCloseErrorButton)

    private val updateClient = GitHubUpdateClient()
    private val updatePreferences = UpdatePreferences(activity)
    private val updatesDir = File(activity.cacheDir, "updates")
    private val executor = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())
    private val cancelRequested = AtomicBoolean(false)

    private var isChecking = false
    private var isDownloading = false
    private var isDestroyed = false
    private var isDismissedThisSession = false
    private var waitingInstallPermission = false
    private var currentUpdate: AvailableUpdate? = null
    private var deferredAutoUpdate: AvailableUpdate? = null
    private var pendingApkFile: File? = null

    val isOverlayVisible: Boolean
        get() = updateOverlay.visibility == View.VISIBLE

    init {
        bindActions()
    }

    fun checkForUpdates(
        isManual: Boolean,
        onManualStatus: ((String) -> Unit)? = null
    ) {
        if (isDestroyed || isChecking || isDownloading || isOverlayVisible) {
            return
        }
        isChecking = true
        val installedVersion = BuildConfig.VERSION_NAME
        val skippedVersion = updatePreferences.getSkippedVersion()

        executor.execute {
            val release = updateClient.fetchLatestRelease(installedVersion)
            mainHandler.post {
                isChecking = false
                if (isInactive()) {
                    return@post
                }
                if (release == null) {
                    if (isManual) {
                        onManualStatus?.invoke(activity.getString(R.string.settings_update_check_error))
                    }
                    return@post
                }

                when (
                    val outcome = UpdateChecker.evaluateRelease(
                        currentVersionRaw = installedVersion,
                        release = release,
                        skippedVersionRaw = skippedVersion,
                        isManualCheck = isManual
                    )
                ) {
                    is UpdateCheckOutcome.UpdateAvailable -> {
                        if (isManual || (canShowAutoPrompt() && !isDismissedThisSession)) {
                            deferredAutoUpdate = null
                            showPromptState(outcome.update, allowSkip = !isManual)
                        } else if (!isManual && !isDismissedThisSession) {
                            deferredAutoUpdate = outcome.update
                        }
                    }
                    is UpdateCheckOutcome.UpToDate -> {
                        if (isManual) {
                            onManualStatus?.invoke(
                                activity.getString(R.string.settings_up_to_date, installedVersion)
                            )
                        }
                    }
                    is UpdateCheckOutcome.Ignored -> Unit
                    UpdateCheckOutcome.InvalidRelease -> {
                        if (isManual) {
                            onManualStatus?.invoke(
                                activity.getString(R.string.settings_up_to_date, installedVersion)
                            )
                        }
                    }
                }
            }
        }
    }

    fun handleBackPressed(): Boolean {
        if (!isOverlayVisible) {
            return false
        }
        if (isDownloading) {
            cancelDownload()
        } else {
            if (updatePromptActions.visibility == View.VISIBLE) {
                isDismissedThisSession = true
                deferredAutoUpdate = null
            }
            waitingInstallPermission = false
            hideOverlay()
        }
        return true
    }

    fun showDeferredUpdateIfReady() {
        if (isInactive() || isOverlayVisible || isDownloading || isDismissedThisSession) {
            return
        }
        val pending = deferredAutoUpdate ?: return
        if (canShowAutoPrompt()) {
            deferredAutoUpdate = null
            showPromptState(pending, allowSkip = true)
        }
    }

    fun onResume() {
        if (isInactive()) {
            return
        }
        if (waitingInstallPermission) {
            val apkFile = pendingApkFile
            if (apkFile != null && apkFile.exists() && activity.packageManager.canRequestPackageInstalls()) {
                waitingInstallPermission = false
                launchApkInstaller(apkFile)
            }
            return
        }
        showDeferredUpdateIfReady()
    }

    fun destroy() {
        isDestroyed = true
        cancelRequested.set(true)
        mainHandler.removeCallbacksAndMessages(null)
        executor.shutdownNow()
    }

    private fun bindActions() {
        updateNowButton.setOnClickListener {
            currentUpdate?.let { startDownload(it) }
        }
        updateLaterButton.setOnClickListener {
            deferredAutoUpdate = null
            isDismissedThisSession = true
            hideOverlay()
        }
        updateSkipButton.setOnClickListener {
            currentUpdate?.let { updatePreferences.setSkippedVersion(it.newVersion.asString()) }
            deferredAutoUpdate = null
            isDismissedThisSession = true
            hideOverlay()
        }
        updateCancelDownloadButton.setOnClickListener {
            cancelDownload()
        }
        updateOpenSettingsButton.setOnClickListener {
            openUnknownSourcesSettings()
        }
        updatePermissionCancelButton.setOnClickListener {
            waitingInstallPermission = false
            hideOverlay()
        }
        updateRetryButton.setOnClickListener {
            currentUpdate?.let { startDownload(it) }
        }
        updateCloseErrorButton.setOnClickListener {
            hideOverlay()
        }
    }

    private fun showPromptState(update: AvailableUpdate, allowSkip: Boolean) {
        currentUpdate = update
        waitingInstallPermission = false
        pendingApkFile = null

        updateTitle.setText(R.string.update_available_title)
        updateVersionInfo.text = activity.getString(
            R.string.update_version_summary,
            update.currentVersion.asString(),
            update.newVersion.asString()
        )
        updateVersionInfo.visibility = View.VISIBLE

        updateNotes.text = update.releaseNotesSummary.ifBlank {
            activity.getString(R.string.update_no_notes)
        }
        updateNotes.visibility = View.VISIBLE

        updateProgressContainer.visibility = View.GONE
        updateErrorText.visibility = View.GONE

        updatePromptActions.visibility = View.VISIBLE
        updateDownloadActions.visibility = View.GONE
        updatePermissionActions.visibility = View.GONE
        updateErrorActions.visibility = View.GONE

        if (allowSkip) {
            updateLaterButton.setText(R.string.update_action_later)
            updateLaterButton.nextFocusRightId = R.id.updateSkipButton
            updateSkipButton.visibility = View.VISIBLE
        } else {
            updateLaterButton.setText(R.string.update_action_close)
            updateLaterButton.nextFocusRightId = R.id.updateLaterButton
            updateSkipButton.visibility = View.GONE
        }

        showOverlay()
        updateNowButton.post { updateNowButton.requestFocus() }
    }

    private fun startDownload(update: AvailableUpdate) {
        if (isDownloading) {
            return
        }
        deferredAutoUpdate = null
        currentUpdate = update
        pendingApkFile = null
        waitingInstallPermission = false
        cancelRequested.set(false)
        isDownloading = true

        updateTitle.setText(R.string.update_downloading_title)
        updateVersionInfo.visibility = View.VISIBLE
        updateNotes.visibility = View.GONE
        updateErrorText.visibility = View.GONE

        updateProgressContainer.visibility = View.VISIBLE
        updateProgressBar.isIndeterminate = true
        updateProgressBar.progress = 0
        updateProgressText.text = activity.getString(R.string.update_downloading_indeterminate, update.apkName)

        updatePromptActions.visibility = View.GONE
        updateDownloadActions.visibility = View.VISIBLE
        updatePermissionActions.visibility = View.GONE
        updateErrorActions.visibility = View.GONE

        showOverlay()
        updateCancelDownloadButton.post { updateCancelDownloadButton.requestFocus() }

        executor.execute {
            val result = updateClient.downloadAndVerifyApk(
                update = update,
                updatesDir = updatesDir,
                currentVersionName = BuildConfig.VERSION_NAME,
                isCancelled = { cancelRequested.get() },
                onProgress = { percent ->
                    mainHandler.post {
                        if (!isInactive() && isDownloading) {
                            updateProgressBar.isIndeterminate = false
                            updateProgressBar.progress = percent
                            updateProgressText.text = activity.getString(
                                R.string.update_downloading_progress,
                                update.apkName,
                                percent
                            )
                        }
                    }
                }
            )
            mainHandler.post {
                isDownloading = false
                if (isInactive()) {
                    return@post
                }
                when (result) {
                    is ApkDownloadResult.Success -> {
                        pendingApkFile = result.file
                        if (activity.packageManager.canRequestPackageInstalls()) {
                            launchApkInstaller(result.file)
                        } else {
                            waitingInstallPermission = true
                            showPermissionState()
                        }
                    }
                    ApkDownloadResult.Cancelled -> hideOverlay()
                    ApkDownloadResult.IntegrityMismatch -> showErrorState(R.string.update_error_integrity)
                    ApkDownloadResult.NetworkError -> showErrorState(R.string.update_error_network)
                }
            }
        }
    }

    private fun cancelDownload() {
        cancelRequested.set(true)
        isDownloading = false
        waitingInstallPermission = false
        updateClient.cleanUpdatesDirectory(updatesDir)
        hideOverlay()
    }

    private fun showPermissionState() {
        updateTitle.setText(R.string.update_permission_title)
        updateVersionInfo.visibility = View.GONE
        updateNotes.visibility = View.GONE
        updateProgressContainer.visibility = View.GONE

        updateErrorText.setText(R.string.update_permission_message)
        updateErrorText.visibility = View.VISIBLE

        updatePromptActions.visibility = View.GONE
        updateDownloadActions.visibility = View.GONE
        updatePermissionActions.visibility = View.VISIBLE
        updateErrorActions.visibility = View.GONE

        showOverlay()
        updateOpenSettingsButton.post { updateOpenSettingsButton.requestFocus() }
    }

    private fun showErrorState(messageResId: Int) {
        updateTitle.setText(R.string.update_error_title)
        updateVersionInfo.visibility = View.GONE
        updateNotes.visibility = View.GONE
        updateProgressContainer.visibility = View.GONE

        updateErrorText.setText(messageResId)
        updateErrorText.visibility = View.VISIBLE

        updatePromptActions.visibility = View.GONE
        updateDownloadActions.visibility = View.GONE
        updatePermissionActions.visibility = View.GONE
        updateErrorActions.visibility = View.VISIBLE

        showOverlay()
        updateRetryButton.post { updateRetryButton.requestFocus() }
    }

    private fun openUnknownSourcesSettings() {
        waitingInstallPermission = true
        val appPackageUri = Uri.parse("package:${activity.packageName}")
        val candidates = listOf(
            Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, appPackageUri),
            Intent(Settings.ACTION_SECURITY_SETTINGS),
            Intent(Settings.ACTION_SETTINGS)
        )
        for (intent in candidates) {
            try {
                activity.startActivity(intent)
                return
            } catch (_: Exception) {
            }
        }
        waitingInstallPermission = false
        showErrorState(R.string.update_error_installer)
    }

    private fun launchApkInstaller(apkFile: File) {
        try {
            val apkUri = FileProvider.getUriForFile(
                activity,
                "${activity.packageName}.fileprovider",
                apkFile
            )
            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(apkUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            hideOverlay()
            activity.startActivity(installIntent)
        } catch (_: Exception) {
            showErrorState(R.string.update_error_installer)
        }
    }

    private fun showOverlay() {
        val changed = updateOverlay.visibility != View.VISIBLE
        updateOverlay.visibility = View.VISIBLE
        if (changed) {
            onVisibilityChanged(true)
        }
    }

    private fun hideOverlay() {
        val changed = updateOverlay.visibility != View.GONE
        updateOverlay.visibility = View.GONE
        if (changed) {
            onVisibilityChanged(false)
        }
    }

    private fun isInactive(): Boolean = isDestroyed || activity.isFinishing || activity.isDestroyed
}
