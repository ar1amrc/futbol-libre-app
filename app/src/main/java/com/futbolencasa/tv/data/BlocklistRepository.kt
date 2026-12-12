package com.futbolencasa.tv.data

import android.content.Context
import android.content.SharedPreferences
import com.futbolencasa.tv.domain.AdBlocklist
import com.futbolencasa.tv.domain.BlocklistManager
import com.futbolencasa.tv.domain.BlocklistMutationResult
import com.futbolencasa.tv.domain.RemoteBlocklistValidationResult
import java.io.File

sealed class RemoteSyncResult {
    data class Updated(val totalActiveDomains: Int) : RemoteSyncResult()
    data class Unchanged(val totalActiveDomains: Int) : RemoteSyncResult()
    data object Failed : RemoteSyncResult()
}

data class BlocklistStatus(
    val totalActiveDomains: Int,
    val isUsingRemote: Boolean,
    val lastSyncEpochMs: Long?,
    val customDomains: List<String>
)

class BlocklistRepository(
    context: Context,
    private val remoteClient: RemoteBlocklistClient = RemoteBlocklistClient()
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

    private val builtInBlocklist: AdBlocklist by lazy {
        BlocklistLoader.load(appContext)
    }

    fun getEffectiveBlocklist(mirrorHosts: Set<String>): AdBlocklist {
        val cachedRemote = readRemoteCacheSafely()
        val customDomains = readCustomDomains()
        return BlocklistManager.buildEffectiveBlocklist(
            builtIn = builtInBlocklist,
            cachedRemoteText = cachedRemote,
            customDomains = customDomains,
            mirrorHosts = mirrorHosts
        )
    }

    fun getStatus(mirrorHosts: Set<String>): BlocklistStatus {
        val cachedRemote = readRemoteCacheSafely()
        val validation = BlocklistManager.validateRemoteContent(cachedRemote, mirrorHosts)
        val isUsingRemote = validation is RemoteBlocklistValidationResult.Valid
        val customDomains = readCustomDomains()
        val effective = BlocklistManager.buildEffectiveBlocklist(
            builtIn = builtInBlocklist,
            cachedRemoteText = if (isUsingRemote) (validation as RemoteBlocklistValidationResult.Valid).normalizedText else null,
            customDomains = customDomains,
            mirrorHosts = mirrorHosts
        )
        return BlocklistStatus(
            totalActiveDomains = effective.size,
            isUsingRemote = isUsingRemote,
            lastSyncEpochMs = if (isUsingRemote) readLastSyncSafely() else null,
            customDomains = customDomains
        )
    }

    fun shouldAutoSync(nowMs: Long = System.currentTimeMillis()): Boolean =
        BlocklistManager.shouldAutoSync(readLastSyncSafely(), nowMs)

    fun syncRemote(
        mirrorHosts: Set<String>,
        currentVersionName: String,
        nowMs: Long = System.currentTimeMillis()
    ): RemoteSyncResult {
        val rawContent = remoteClient.fetchRemoteBlocklist(currentVersionName)
            ?: return RemoteSyncResult.Failed
        val validation = BlocklistManager.validateRemoteContent(rawContent, mirrorHosts)
        if (validation !is RemoteBlocklistValidationResult.Valid) {
            return RemoteSyncResult.Failed
        }

        val previousCached = readRemoteCacheSafely()
        val previousValid = BlocklistManager.validateRemoteContent(previousCached, mirrorHosts)
        val previousNormalized = (previousValid as? RemoteBlocklistValidationResult.Valid)?.normalizedText
        val isChanged = previousNormalized != validation.normalizedText

        if (isChanged && !writeRemoteCacheSafely(validation.normalizedText)) {
            return RemoteSyncResult.Failed
        }

        writeLastSyncSafely(nowMs)
        val effective = BlocklistManager.buildEffectiveBlocklist(
            builtIn = builtInBlocklist,
            cachedRemoteText = validation.normalizedText,
            customDomains = readCustomDomains(),
            mirrorHosts = mirrorHosts
        )
        return if (isChanged) {
            RemoteSyncResult.Updated(effective.size)
        } else {
            RemoteSyncResult.Unchanged(effective.size)
        }
    }

    fun addCustomDomain(rawInput: String?, mirrorHosts: Set<String>): BlocklistMutationResult {
        val customDomains = readCustomDomains()
        val activeBaseDomains = getActiveBaseBlocklist(mirrorHosts).domains
        val result = BlocklistManager.addCustomDomain(
            existingCustomDomains = customDomains,
            activeBaseDomains = activeBaseDomains,
            rawInput = rawInput,
            mirrorHosts = mirrorHosts
        )
        if (result is BlocklistMutationResult.Success) {
            writeCustomDomains(result.customDomains)
        }
        return result
    }

    fun deleteCustomDomain(domain: String): BlocklistMutationResult {
        val result = BlocklistManager.deleteCustomDomain(readCustomDomains(), domain)
        if (result is BlocklistMutationResult.Success) {
            writeCustomDomains(result.customDomains)
        }
        return result
    }

    fun restoreBuiltIn(nowMs: Long = System.currentTimeMillis()) {
        deleteRemoteCacheSafely()
        writeLastSyncSafely(nowMs)
    }

    private fun getActiveBaseBlocklist(mirrorHosts: Set<String>): AdBlocklist {
        val cachedRemote = readRemoteCacheSafely()
        val validation = BlocklistManager.validateRemoteContent(cachedRemote, mirrorHosts)
        val remoteDomains = when (validation) {
            is RemoteBlocklistValidationResult.Valid ->
                AdBlocklist.fromLines(validation.normalizedText.lineSequence()).domains
            RemoteBlocklistValidationResult.Invalid -> emptySet()
        }
        return AdBlocklist.fromDomains(builtInBlocklist.domains + remoteDomains)
            .withoutProtectedMirrors(mirrorHosts)
    }

    private fun readCustomDomains(): List<String> {
        val stored = try {
            prefs?.getString(KEY_CUSTOM_DOMAINS, null)
        } catch (_: Exception) {
            null
        }
        return BlocklistManager.parseStoredCustomDomains(stored)
    }

    private fun writeCustomDomains(domains: List<String>) {
        try {
            prefs?.edit()
                ?.putString(KEY_CUSTOM_DOMAINS, BlocklistManager.serializeCustomDomains(domains))
                ?.apply()
        } catch (_: Exception) {
        }
    }

    private fun readLastSyncSafely(): Long? = try {
        val value = prefs?.getLong(KEY_LAST_SYNC_MS, -1L) ?: -1L
        value.takeIf { it > 0L }
    } catch (_: Exception) {
        null
    }

    private fun writeLastSyncSafely(epochMs: Long) {
        try {
            prefs?.edit()?.putLong(KEY_LAST_SYNC_MS, epochMs)?.apply()
        } catch (_: Exception) {
        }
    }

    private fun readRemoteCacheSafely(): String? = try {
        val file = remoteCacheFile ?: return null
        if (!file.exists() || !file.isFile || file.length() > BlocklistManager.MAX_REMOTE_BYTES) {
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
        private const val REMOTE_CACHE_FILE_NAME = "remote_ad_blocklist.txt"
        private const val KEY_CUSTOM_DOMAINS = "blocklist_custom_domains"
        private const val KEY_LAST_SYNC_MS = "blocklist_last_sync_ms"
    }
}
