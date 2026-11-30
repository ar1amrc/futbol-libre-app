package com.futbolencasa.tv.domain

object MediaPermissionPolicy {

    const val PROTECTED_MEDIA_ID = "android.webkit.resource.PROTECTED_MEDIA_ID"

    fun allowedResources(requested: Array<String>): List<String> =
        if (requested.contains(PROTECTED_MEDIA_ID)) {
            listOf(PROTECTED_MEDIA_ID)
        } else {
            emptyList()
        }
}
