package com.futbolencasa.tv.data

import android.content.Context
import android.content.SharedPreferences

class UpdatePreferences(context: Context) {

    private val prefs: SharedPreferences? = try {
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    } catch (_: Exception) {
        null
    }

    fun getSkippedVersion(): String? = try {
        prefs?.getString(KEY_SKIPPED_UPDATE_VERSION, null)
    } catch (_: Exception) {
        null
    }

    fun setSkippedVersion(version: String) {
        try {
            prefs?.edit()?.putString(KEY_SKIPPED_UPDATE_VERSION, version)?.apply()
        } catch (_: Exception) {
        }
    }

    fun clearSkippedVersion() {
        try {
            prefs?.edit()?.remove(KEY_SKIPPED_UPDATE_VERSION)?.apply()
        } catch (_: Exception) {
        }
    }

    companion object {
        private const val PREFS_NAME = "futbol_en_casa_prefs"
        private const val KEY_SKIPPED_UPDATE_VERSION = "skipped_update_version"
    }
}
