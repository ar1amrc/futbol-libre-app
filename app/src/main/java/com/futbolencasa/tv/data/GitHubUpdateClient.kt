package com.futbolencasa.tv.data

import com.futbolencasa.tv.domain.UpdateChecker
import com.futbolencasa.tv.domain.model.AvailableUpdate
import com.futbolencasa.tv.domain.model.GitHubRelease
import com.futbolencasa.tv.domain.model.ReleaseAsset
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.URI
import java.net.URL
import java.security.MessageDigest
import javax.net.ssl.HttpsURLConnection

sealed class ApkDownloadResult {
    data class Success(val file: File) : ApkDownloadResult()
    data object Cancelled : ApkDownloadResult()
    data object IntegrityMismatch : ApkDownloadResult()
    data object NetworkError : ApkDownloadResult()
}

class GitHubUpdateClient {

    fun fetchLatestRelease(currentVersionName: String): GitHubRelease? =
        fetchLatestReleaseFromApi(currentVersionName)
            ?: fetchLatestReleaseFromWebRedirect(currentVersionName)

    private fun fetchLatestReleaseFromApi(currentVersionName: String): GitHubRelease? {
        var connection: HttpsURLConnection? = null
        return try {
            connection = openValidatedConnection(
                initialUrl = LATEST_RELEASE_API_URL,
                accept = "application/vnd.github+json",
                userAgent = "FutbolEnCasa-TV/$currentVersionName"
            )
            if (connection.responseCode != HttpsURLConnection.HTTP_OK) {
                return null
            }
            val body = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            parseReleaseJson(body)
        } catch (_: Exception) {
            null
        } finally {
            connection?.disconnect()
        }
    }

    private fun fetchLatestReleaseFromWebRedirect(currentVersionName: String): GitHubRelease? {
        if (!UpdateChecker.isAllowedGitHubUrl(LATEST_RELEASE_WEB_URL)) {
            return null
        }
        var connection: HttpsURLConnection? = null
        return try {
            connection = (URL(LATEST_RELEASE_WEB_URL).openConnection() as? HttpsURLConnection)
                ?: return null
            connection.instanceFollowRedirects = false
            connection.connectTimeout = CONNECT_TIMEOUT_MS
            connection.readTimeout = READ_TIMEOUT_MS
            connection.requestMethod = "HEAD"
            connection.setRequestProperty("Accept", "text/html,*/*")
            connection.setRequestProperty("User-Agent", "FutbolEnCasa-TV/$currentVersionName")

            if (connection.responseCode !in REDIRECT_CODES) {
                return null
            }
            val location = connection.getHeaderField("Location") ?: return null
            val resolvedUrl = URI(LATEST_RELEASE_WEB_URL).resolve(location).toString()
            val tag = UpdateChecker.parseReleaseTagFromRedirectUrl(resolvedUrl) ?: return null
            UpdateChecker.buildFallbackRelease(tag)
        } catch (_: Exception) {
            null
        } finally {
            connection?.disconnect()
        }
    }

    fun downloadAndVerifyApk(
        update: AvailableUpdate,
        updatesDir: File,
        currentVersionName: String,
        isCancelled: () -> Boolean,
        onProgress: (Int) -> Unit
    ): ApkDownloadResult {
        cleanUpdatesDirectory(updatesDir)
        val userAgent = "FutbolEnCasa-TV/$currentVersionName"

        val expectedSha256: String? = if (update.checksumsUrl != null) {
            val checksumsText = fetchTextResource(update.checksumsUrl, userAgent)
                ?: return ApkDownloadResult.IntegrityMismatch
            UpdateChecker.parseExpectedSha256(checksumsText, update.apkName)
                ?: return ApkDownloadResult.IntegrityMismatch
        } else {
            null
        }

        if (isCancelled()) {
            return ApkDownloadResult.Cancelled
        }

        val tempFile = File(updatesDir, "download.part")
        var connection: HttpsURLConnection? = null
        return try {
            connection = openValidatedConnection(
                initialUrl = update.apkUrl,
                accept = "application/octet-stream",
                userAgent = userAgent,
                readTimeoutMs = DOWNLOAD_READ_TIMEOUT_MS
            )
            if (connection.responseCode != HttpsURLConnection.HTTP_OK) {
                return ApkDownloadResult.NetworkError
            }

            val totalBytes = connection.contentLengthLong.takeIf { it > 0L } ?: update.apkSizeBytes
            val digest = MessageDigest.getInstance("SHA-256")
            var downloadedBytes = 0L
            var lastReportedPercent = -1

            connection.inputStream.use { input ->
                FileOutputStream(tempFile).use { output ->
                    val buffer = ByteArray(8 * 1024)
                    while (true) {
                        if (isCancelled()) {
                            tempFile.delete()
                            return ApkDownloadResult.Cancelled
                        }
                        val read = input.read(buffer)
                        if (read == -1) {
                            break
                        }
                        output.write(buffer, 0, read)
                        digest.update(buffer, 0, read)
                        downloadedBytes += read
                        if (totalBytes > 0L) {
                            val percent = ((downloadedBytes * 100L) / totalBytes).toInt().coerceIn(0, 100)
                            if (percent != lastReportedPercent) {
                                lastReportedPercent = percent
                                onProgress(percent)
                            }
                        }
                    }
                    output.flush()
                }
            }

            if (isCancelled()) {
                tempFile.delete()
                return ApkDownloadResult.Cancelled
            }

            if (expectedSha256 != null) {
                val actualHex = digest.digest().joinToString("") { "%02x".format(it) }
                if (!UpdateChecker.verifySha256(expectedSha256, actualHex)) {
                    tempFile.delete()
                    return ApkDownloadResult.IntegrityMismatch
                }
            }

            val safeFileName = update.apkName.replace(Regex("[^A-Za-z0-9._-]"), "_")
            val finalFile = File(updatesDir, safeFileName)
            if (finalFile.exists()) {
                finalFile.delete()
            }
            if (!tempFile.renameTo(finalFile)) {
                tempFile.delete()
                return ApkDownloadResult.NetworkError
            }
            onProgress(100)
            ApkDownloadResult.Success(finalFile)
        } catch (_: Exception) {
            tempFile.delete()
            if (isCancelled()) ApkDownloadResult.Cancelled else ApkDownloadResult.NetworkError
        } finally {
            connection?.disconnect()
        }
    }

    fun cleanUpdatesDirectory(updatesDir: File) {
        try {
            if (!updatesDir.exists()) {
                updatesDir.mkdirs()
                return
            }
            updatesDir.listFiles()?.forEach { child ->
                child.delete()
            }
        } catch (_: Exception) {
        }
    }

    private fun fetchTextResource(url: String, userAgent: String): String? {
        var connection: HttpsURLConnection? = null
        return try {
            connection = openValidatedConnection(
                initialUrl = url,
                accept = "text/plain,*/*",
                userAgent = userAgent
            )
            if (connection.responseCode != HttpsURLConnection.HTTP_OK) {
                return null
            }
            connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } catch (_: Exception) {
            null
        } finally {
            connection?.disconnect()
        }
    }

    private fun openValidatedConnection(
        initialUrl: String,
        accept: String,
        userAgent: String,
        readTimeoutMs: Int = READ_TIMEOUT_MS
    ): HttpsURLConnection {
        var currentUrl = initialUrl
        for (redirectCount in 0..MAX_REDIRECTS) {
            if (!UpdateChecker.isAllowedGitHubUrl(currentUrl)) {
                throw SecurityException("Blocked update URL outside GitHub allowlist")
            }
            val connection = (URL(currentUrl).openConnection() as? HttpsURLConnection)
                ?: throw IOException("Expected HTTPS connection")
            connection.instanceFollowRedirects = false
            connection.connectTimeout = CONNECT_TIMEOUT_MS
            connection.readTimeout = readTimeoutMs
            connection.requestMethod = "GET"
            connection.setRequestProperty("Accept", accept)
            connection.setRequestProperty("User-Agent", userAgent)

            val status = connection.responseCode
            if (status in REDIRECT_CODES) {
                val location = connection.getHeaderField("Location")
                connection.disconnect()
                if (location.isNullOrBlank()) {
                    throw IOException("Empty redirect location")
                }
                currentUrl = URI(currentUrl).resolve(location).toString()
                continue
            }
            return connection
        }
        throw IOException("Too many redirects")
    }

    private fun parseReleaseJson(jsonText: String): GitHubRelease? = try {
        val root = JSONObject(jsonText)
        val tagName = root.optString("tag_name", "")
        if (tagName.isBlank()) {
            null
        } else {
            val assetsArray = root.optJSONArray("assets") ?: JSONArray()
            val assets = buildList {
                for (i in 0 until assetsArray.length()) {
                    val item = assetsArray.optJSONObject(i) ?: continue
                    val name = item.optString("name", "")
                    val downloadUrl = item.optString("browser_download_url", "")
                    val size = item.optLong("size", -1L)
                    if (name.isNotBlank() && downloadUrl.isNotBlank()) {
                        add(ReleaseAsset(name = name, downloadUrl = downloadUrl, sizeBytes = size))
                    }
                }
            }
            GitHubRelease(
                tagName = tagName,
                name = root.optString("name", tagName),
                body = root.optString("body", ""),
                isDraft = root.optBoolean("draft", false),
                isPrerelease = root.optBoolean("prerelease", false),
                assets = assets
            )
        }
    } catch (_: Exception) {
        null
    }

    companion object {
        const val LATEST_RELEASE_API_URL =
            "https://api.github.com/repos/ar1amrc/futbol-libre-app/releases/latest"
        const val LATEST_RELEASE_WEB_URL = "${UpdateChecker.DEFAULT_REPO_WEB_URL}/releases/latest"

        private const val CONNECT_TIMEOUT_MS = 8_000
        private const val READ_TIMEOUT_MS = 10_000
        private const val DOWNLOAD_READ_TIMEOUT_MS = 25_000
        private const val MAX_REDIRECTS = 5
        private val REDIRECT_CODES = setOf(301, 302, 303, 307, 308)
    }
}
