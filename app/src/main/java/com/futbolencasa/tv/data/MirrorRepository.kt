package com.futbolencasa.tv.data

import android.content.Context
import android.content.SharedPreferences
import com.futbolencasa.tv.domain.MirrorMutationResult
import com.futbolencasa.tv.domain.MirrorSelector
import com.futbolencasa.tv.domain.UrlValidator
import com.futbolencasa.tv.domain.model.Mirror

class MirrorRepository(context: Context) {

    private val prefs: SharedPreferences? = try {
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    } catch (_: Exception) {
        null
    }

    fun getMirrors(): List<Mirror> = MirrorSelector.buildCatalog(readCustomUrls())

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

    fun addCustomMirror(rawInput: String?): MirrorMutationResult {
        val result = MirrorSelector.addCustomMirror(readCustomUrls(), rawInput)
        if (result is MirrorMutationResult.Success) {
            writeCustomUrls(result.customUrls)
        }
        return result
    }

    fun editCustomMirror(originalUrl: String, rawNewInput: String?): MirrorMutationResult {
        val currentActive = getActiveMirror().url
        val result = MirrorSelector.editCustomMirror(
            rawCustomUrls = readCustomUrls(),
            currentActiveUrl = currentActive,
            originalUrl = originalUrl,
            rawNewInput = rawNewInput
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

    fun deleteCustomMirror(targetUrl: String): MirrorMutationResult {
        val currentActive = getActiveMirror().url
        val result = MirrorSelector.deleteCustomMirror(
            rawCustomUrls = readCustomUrls(),
            currentActiveUrl = currentActive,
            targetUrl = targetUrl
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

    private fun readCustomUrls(): List<String> =
        MirrorSelector.parseStoredCustomUrls(readStringSafely(KEY_CUSTOM_MIRRORS))

    private fun writeCustomUrls(urls: List<String>) {
        writeStringSafely(KEY_CUSTOM_MIRRORS, MirrorSelector.serializeCustomUrls(urls))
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

    companion object {
        private const val PREFS_NAME = "futbol_en_casa_prefs"
        private const val KEY_CUSTOM_MIRRORS = "custom_mirrors"
        private const val KEY_ACTIVE_MIRROR_URL = "active_mirror_url"
        private const val KEY_PENDING_RELOAD = "pending_reload"
    }
}
