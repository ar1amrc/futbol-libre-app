package com.futbolencasa.tv.data

import android.content.Context
import android.content.SharedPreferences
import com.futbolencasa.tv.domain.MirrorCatalogManager
import com.futbolencasa.tv.domain.MirrorHealthPlan
import com.futbolencasa.tv.domain.MirrorMutationResult
import com.futbolencasa.tv.domain.MirrorSelector
import com.futbolencasa.tv.domain.RemoteMirrorsValidationResult
import com.futbolencasa.tv.domain.UrlValidator
import com.futbolencasa.tv.domain.model.Mirror
import java.io.File

sealed class RemoteMirrorsSyncResult {
    data class Updated(val totalCount: Int) : RemoteMirrorsSyncResult()
    data class Unchanged(val totalCount: Int) : RemoteMirrorsSyncResult()
    data object Failed : RemoteMirrorsSyncResult()
}

data class MirrorHealthApplyResult(
    val plan: MirrorHealthPlan,
    val hiddenAppliedCount: Int,
    val addedCount: Int,
    val activeMirrorChanged: Boolean,
    val newActiveUrl: String
)

data class MirrorCatalogStatus(
    val visibleCount: Int,
    val hiddenDeadCount: Int,
    val isUsingRemote: Boolean,
    val lastSyncEpochMs: Long?
)

class MirrorRepository(
    context: Context,
    private val remoteClient: RemoteMirrorsClient = RemoteMirrorsClient()
) {

    private val appContext: Context = context.applicationContext

    private val prefs: SharedPreferences? = try {
        appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    } catch (_: Exception) {
        null
    }

    private val remoteCacheFile: File? = try {
        File(appContext.filesDir, REMOTE_CACHE_FILE_NAME)
    } catch (_: Exception) {
        null
    }

    private val builtInUrls: List<String> by lazy {
        MirrorsLoader.load(appContext)
    }

    fun getMirrors(): List<Mirror> {
        val baseMirrors = getEffectiveBaseMirrors()
        val customUrls = readCustomUrls(baseMirrors)
        val hiddenDeadUrls = readHiddenDeadUrls().toSet()
        return MirrorCatalogManager.buildEffectiveCatalog(
            baseMirrors = baseMirrors,
            customUrls = customUrls,
            hiddenDeadUrls = hiddenDeadUrls
        )
    }

    fun getCatalogStatus(): MirrorCatalogStatus {
        val cachedRemote = readRemoteCacheSafely()
        val validation = MirrorCatalogManager.validateRemoteContent(cachedRemote)
        val isUsingRemote = validation is RemoteMirrorsValidationResult.Valid
        val baseMirrors = getEffectiveBaseMirrors()
        val customUrls = readCustomUrls(baseMirrors)
        val fullCatalog = MirrorSelector.buildCatalog(customUrls, baseMirrors)
        val visibleCatalog = getMirrors()
        val hiddenCount = (fullCatalog.size - visibleCatalog.size).coerceAtLeast(0)
        return MirrorCatalogStatus(
            visibleCount = visibleCatalog.size,
            hiddenDeadCount = hiddenCount,
            isUsingRemote = isUsingRemote,
            lastSyncEpochMs = if (isUsingRemote) readLongSafely(KEY_LAST_SYNC_MS) else null
        )
    }

    fun getActiveMirror(): Mirror {
        val mirrors = getMirrors()
        val savedActiveUrl = readStringSafely(KEY_ACTIVE_MIRROR_URL)
        return MirrorSelector.resolveActiveMirror(mirrors, savedActiveUrl)
    }

    fun setActiveMirror(url: String, markPendingReload: Boolean = false): Mirror {
        val mirrors = getMirrors()
        val resolved = MirrorSelector.resolveActiveMirror(mirrors, url)
        writeStringSafely(KEY_ACTIVE_MIRROR_URL, resolved.url)
        if (markPendingReload) {
            writeBooleanSafely(KEY_PENDING_RELOAD, true)
        }
        return resolved
    }

    fun selectNextMirror(currentUrl: String? = null): Mirror {
        val mirrors = getMirrors()
        val baselineUrl = currentUrl ?: getActiveMirror().url
        val nextMirror = MirrorSelector.next(mirrors, baselineUrl)
        writeStringSafely(KEY_ACTIVE_MIRROR_URL, nextMirror.url)
        return nextMirror
    }

    fun getAllowedHosts(): Set<String> = MirrorSelector.allowedHosts(getMirrors())

    fun shouldAutoSync(nowMs: Long = System.currentTimeMillis()): Boolean =
        MirrorCatalogManager.shouldAutoRun(
            lastEpochMs = readLongSafely(KEY_LAST_SYNC_MS),
            nowEpochMs = nowMs,
            intervalMs = MirrorCatalogManager.AUTO_SYNC_INTERVAL_MS
        )

    fun shouldAutoHealthCheck(nowMs: Long = System.currentTimeMillis()): Boolean =
        MirrorCatalogManager.shouldAutoRun(
            lastEpochMs = readLongSafely(KEY_LAST_HEALTH_CHECK_MS),
            nowEpochMs = nowMs,
            intervalMs = MirrorCatalogManager.AUTO_HEALTH_CHECK_INTERVAL_MS
        )

    fun syncRemote(
        currentVersionName: String,
        nowMs: Long = System.currentTimeMillis()
    ): RemoteMirrorsSyncResult {
        val rawContent = remoteClient.fetchRemoteMirrors(currentVersionName)
            ?: return RemoteMirrorsSyncResult.Failed
        val validation = MirrorCatalogManager.validateRemoteContent(rawContent)
        if (validation !is RemoteMirrorsValidationResult.Valid) {
            return RemoteMirrorsSyncResult.Failed
        }

        val previousCached = readRemoteCacheSafely()
        val previousValid = MirrorCatalogManager.validateRemoteContent(previousCached)
        val previousNormalized = (previousValid as? RemoteMirrorsValidationResult.Valid)?.normalizedText
        val isChanged = previousNormalized != validation.normalizedText

        if (isChanged) {
            if (!writeRemoteCacheSafely(validation.normalizedText)) {
                return RemoteMirrorsSyncResult.Failed
            }
            writeHiddenDeadUrls(emptyList())
        }

        writeLongSafely(KEY_LAST_SYNC_MS, nowMs)
        val visibleMirrors = getMirrors()
        val savedActiveUrl = readStringSafely(KEY_ACTIVE_MIRROR_URL)
        val resolvedActive = MirrorSelector.resolveActiveMirror(visibleMirrors, savedActiveUrl)
        writeStringSafely(KEY_ACTIVE_MIRROR_URL, resolvedActive.url)

        return if (isChanged) {
            RemoteMirrorsSyncResult.Updated(visibleMirrors.size)
        } else {
            RemoteMirrorsSyncResult.Unchanged(visibleMirrors.size)
        }
    }

    fun applyHealthPlan(
        plan: MirrorHealthPlan,
        nowMs: Long = System.currentTimeMillis()
    ): MirrorHealthApplyResult {
        val previousActiveUrl = getActiveMirror().url
        val previousActiveKey = UrlValidator.canonicalKey(previousActiveUrl)
        val baseMirrors = getEffectiveBaseMirrors()
        var customUrls = readCustomUrls(baseMirrors)

        var addedCount = 0
        plan.discoveredUrlsToAdd.forEach { discoveredUrl ->
            val addResult = MirrorSelector.addCustomMirror(customUrls, discoveredUrl, baseMirrors)
            if (addResult is MirrorMutationResult.Success) {
                customUrls = addResult.customUrls
                addedCount++
            }
        }

        val removeKeys = plan.customUrlsToRemove.mapNotNullTo(HashSet()) { UrlValidator.canonicalKey(it) }
        if (removeKeys.isNotEmpty()) {
            customUrls = customUrls.filterNot { url ->
                val key = UrlValidator.canonicalKey(url)
                key != null && key in removeKeys
            }
        }
        writeCustomUrls(customUrls)

        val currentHidden = readHiddenDeadUrls()
        val currentHiddenKeys = currentHidden.mapNotNullTo(HashSet()) { UrlValidator.canonicalKey(it) }
        val updatedHidden = currentHidden.toMutableList()
        var newlyHiddenCount = 0
        plan.urlsToHideBuiltIn.forEach { deadUrl ->
            val normalized = UrlValidator.normalizeUserInputUrl(deadUrl) ?: return@forEach
            val key = UrlValidator.canonicalKey(normalized) ?: return@forEach
            if (currentHiddenKeys.add(key)) {
                updatedHidden.add(normalized)
                newlyHiddenCount++
            }
        }
        writeHiddenDeadUrls(updatedHidden)
        writeLongSafely(KEY_LAST_HEALTH_CHECK_MS, nowMs)

        val updatedCatalog = getMirrors()
        val resolvedActive = MirrorSelector.resolveActiveMirror(updatedCatalog, previousActiveUrl)
        val activeChanged = UrlValidator.canonicalKey(resolvedActive.url) != previousActiveKey
        if (activeChanged) {
            writeStringSafely(KEY_ACTIVE_MIRROR_URL, resolvedActive.url)
        }

        return MirrorHealthApplyResult(
            plan = plan,
            hiddenAppliedCount = newlyHiddenCount + removeKeys.size,
            addedCount = addedCount,
            activeMirrorChanged = activeChanged,
            newActiveUrl = resolvedActive.url
        )
    }

    fun restoreDefaultCatalog(nowMs: Long = System.currentTimeMillis()) {
        deleteRemoteCacheSafely()
        writeHiddenDeadUrls(emptyList())
        writeLongSafely(KEY_LAST_SYNC_MS, nowMs)
        writeLongSafely(KEY_LAST_HEALTH_CHECK_MS, nowMs)
        val active = getActiveMirror()
        writeStringSafely(KEY_ACTIVE_MIRROR_URL, active.url)
    }

    fun addCustomMirror(rawInput: String?): MirrorMutationResult {
        val baseMirrors = getEffectiveBaseMirrors()
        val normalizedInput = UrlValidator.normalizeUserInputUrl(rawInput)
        if (normalizedInput != null) {
            unhideUrlIfPresent(normalizedInput)
        }
        val result = MirrorSelector.addCustomMirror(readCustomUrls(baseMirrors), rawInput, baseMirrors)
        if (result is MirrorMutationResult.Success) {
            writeCustomUrls(result.customUrls)
            result.savedMirror?.url?.let(::unhideUrlIfPresent)
        }
        return result
    }

    fun editCustomMirror(originalUrl: String, rawNewInput: String?): MirrorMutationResult {
        val baseMirrors = getEffectiveBaseMirrors()
        val currentActive = getActiveMirror().url
        val result = MirrorSelector.editCustomMirror(
            rawCustomUrls = readCustomUrls(baseMirrors),
            currentActiveUrl = currentActive,
            originalUrl = originalUrl,
            rawNewInput = rawNewInput,
            baseMirrors = baseMirrors
        )
        if (result is MirrorMutationResult.Success) {
            writeCustomUrls(result.customUrls)
            result.savedMirror?.url?.let(::unhideUrlIfPresent)
            result.updatedActiveUrl?.let { updatedUrl ->
                writeStringSafely(KEY_ACTIVE_MIRROR_URL, updatedUrl)
                writeBooleanSafely(KEY_PENDING_RELOAD, true)
            }
        }
        return result
    }

    fun deleteCustomMirror(targetUrl: String): MirrorMutationResult {
        val baseMirrors = getEffectiveBaseMirrors()
        val currentActive = getActiveMirror().url
        val result = MirrorSelector.deleteCustomMirror(
            rawCustomUrls = readCustomUrls(baseMirrors),
            currentActiveUrl = currentActive,
            targetUrl = targetUrl,
            baseMirrors = baseMirrors
        )
        if (result is MirrorMutationResult.Success) {
            writeCustomUrls(result.customUrls)
            result.updatedActiveUrl?.let { updatedUrl ->
                writeStringSafely(KEY_ACTIVE_MIRROR_URL, updatedUrl)
                writeBooleanSafely(KEY_PENDING_RELOAD, true)
            }
        }
        return result
    }

    fun consumePendingReload(): Boolean {
        val pending = readBooleanSafely(KEY_PENDING_RELOAD)
        if (pending) {
            writeBooleanSafely(KEY_PENDING_RELOAD, false)
        }
        return pending
    }

    private fun getEffectiveBaseMirrors(): List<Mirror> =
        MirrorCatalogManager.buildEffectiveBaseMirrors(builtInUrls, readRemoteCacheSafely())

    private fun unhideUrlIfPresent(url: String) {
        val targetKey = UrlValidator.canonicalKey(url) ?: return
        val currentHidden = readHiddenDeadUrls()
        val filtered = currentHidden.filterNot { UrlValidator.canonicalKey(it) == targetKey }
        if (filtered.size != currentHidden.size) {
            writeHiddenDeadUrls(filtered)
        }
    }

    private fun readCustomUrls(baseMirrors: List<Mirror>): List<String> =
        MirrorSelector.parseStoredCustomUrls(readStringSafely(KEY_CUSTOM_MIRRORS), baseMirrors)

    private fun writeCustomUrls(urls: List<String>) {
        writeStringSafely(KEY_CUSTOM_MIRRORS, MirrorSelector.serializeCustomUrls(urls))
    }

    private fun readHiddenDeadUrls(): List<String> =
        MirrorCatalogManager.parseStoredUrls(readStringSafely(KEY_HIDDEN_DEAD_MIRRORS))

    private fun writeHiddenDeadUrls(urls: List<String>) {
        writeStringSafely(KEY_HIDDEN_DEAD_MIRRORS, MirrorCatalogManager.serializeUrls(urls))
    }

    private fun readStringSafely(key: String): String? = try {
        prefs?.getString(key, null)
    } catch (_: Exception) {
        null
    }

    private fun writeStringSafely(key: String, value: String) {
        try {
            val sanitized = UrlValidator.normalizeUserInputUrl(value) ?: value
            prefs?.edit()?.putString(key, sanitized)?.apply()
        } catch (_: Exception) {
        }
    }

    private fun readLongSafely(key: String): Long? = try {
        val value = prefs?.getLong(key, -1L) ?: -1L
        value.takeIf { it > 0L }
    } catch (_: Exception) {
        null
    }

    private fun writeLongSafely(key: String, value: Long) {
        try {
            prefs?.edit()?.putLong(key, value)?.apply()
        } catch (_: Exception) {
        }
    }

    private fun readBooleanSafely(key: String): Boolean = try {
        prefs?.getBoolean(key, false) ?: false
    } catch (_: Exception) {
        false
    }

    private fun writeBooleanSafely(key: String, value: Boolean) {
        try {
            prefs?.edit()?.putBoolean(key, value)?.apply()
        } catch (_: Exception) {
        }
    }

    private fun readRemoteCacheSafely(): String? = try {
        val file = remoteCacheFile ?: return null
        if (!file.exists() || !file.isFile || file.length() > MirrorCatalogManager.MAX_REMOTE_BYTES) {
            null
        } else {
            file.readText(Charsets.UTF_8)
        }
    } catch (_: Exception) {
        null
    }

    private fun writeRemoteCacheSafely(content: String): Boolean {
        val target = remoteCacheFile ?: return false
        return try {
            val parent = target.parentFile
            if (parent != null && !parent.exists()) {
                parent.mkdirs()
            }
            val tempFile = File(target.parentFile, "$REMOTE_CACHE_FILE_NAME.tmp")
            tempFile.writeText(content, Charsets.UTF_8)
            if (target.exists()) {
                target.delete()
            }
            if (tempFile.renameTo(target)) {
                true
            } else {
                target.writeText(content, Charsets.UTF_8)
                tempFile.delete()
                true
            }
        } catch (_: Exception) {
            false
        }
    }

    private fun deleteRemoteCacheSafely() {
        try {
            remoteCacheFile?.let { file ->
                if (file.exists()) {
                    file.delete()
                }
            }
            remoteCacheFile?.parentFile?.let { dir ->
                val temp = File(dir, "$REMOTE_CACHE_FILE_NAME.tmp")
                if (temp.exists()) {
                    temp.delete()
                }
            }
        } catch (_: Exception) {
        }
    }

    companion object {
        private const val PREFS_NAME = "futbol_en_casa_prefs"
        private const val REMOTE_CACHE_FILE_NAME = "remote_mirrors.txt"
        private const val KEY_CUSTOM_MIRRORS = "custom_mirrors"
        private const val KEY_ACTIVE_MIRROR_URL = "active_mirror_url"
        private const val KEY_PENDING_RELOAD = "pending_reload"
        private const val KEY_LAST_SYNC_MS = "mirrors_last_sync_ms"
        private const val KEY_LAST_HEALTH_CHECK_MS = "mirrors_last_health_check_ms"
        private const val KEY_HIDDEN_DEAD_MIRRORS = "hidden_dead_mirrors"
    }
}
