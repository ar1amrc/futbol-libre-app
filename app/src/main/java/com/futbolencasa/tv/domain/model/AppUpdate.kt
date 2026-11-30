package com.futbolencasa.tv.domain.model

data class SemanticVersion(
    val major: Int,
    val minor: Int,
    val patch: Int
) : Comparable<SemanticVersion> {

    override fun compareTo(other: SemanticVersion): Int = when {
        major != other.major -> major.compareTo(other.major)
        minor != other.minor -> minor.compareTo(other.minor)
        else -> patch.compareTo(other.patch)
    }

    fun asString(): String = "$major.$minor.$patch"
}

data class ReleaseAsset(
    val name: String,
    val downloadUrl: String,
    val sizeBytes: Long
)

data class GitHubRelease(
    val tagName: String,
    val name: String,
    val body: String,
    val isDraft: Boolean,
    val isPrerelease: Boolean,
    val assets: List<ReleaseAsset>
)

data class AvailableUpdate(
    val currentVersion: SemanticVersion,
    val newVersion: SemanticVersion,
    val tagName: String,
    val apkName: String,
    val apkUrl: String,
    val apkSizeBytes: Long,
    val checksumsUrl: String?,
    val releaseNotesSummary: String
)

sealed class UpdateCheckOutcome {
    data class UpdateAvailable(val update: AvailableUpdate) : UpdateCheckOutcome()
    data class UpToDate(val currentVersion: SemanticVersion, val latestVersion: SemanticVersion) : UpdateCheckOutcome()
    data class Ignored(val skippedVersion: SemanticVersion) : UpdateCheckOutcome()
    data object InvalidRelease : UpdateCheckOutcome()
}
