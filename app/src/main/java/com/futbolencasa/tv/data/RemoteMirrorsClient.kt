package com.futbolencasa.tv.data

import com.futbolencasa.tv.domain.MirrorCatalogManager
import com.futbolencasa.tv.domain.UpdateChecker
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.URI
import java.net.URL
import javax.net.ssl.HttpsURLConnection

class RemoteMirrorsClient {

    fun fetchRemoteMirrors(
        currentVersionName: String,
        initialUrl: String = MirrorCatalogManager.REMOTE_MIRRORS_URL
    ): String? {
        var connection: HttpsURLConnection? = null
        return try {
            connection = openValidatedConnection(
                initialUrl = initialUrl,
                userAgent = "FutbolEnCasa-TV/$currentVersionName"
            )
            if (connection.responseCode != HttpsURLConnection.HTTP_OK) {
                return null
            }

            val output = ByteArrayOutputStream()
            val buffer = ByteArray(8 * 1024)
            var totalBytes = 0
            connection.inputStream.use { input ->
                while (true) {
                    val read = input.read(buffer)
                    if (read == -1) {
                        break
                    }
                    totalBytes += read
                    if (totalBytes > MirrorCatalogManager.MAX_REMOTE_BYTES) {
                        return null
                    }
                    output.write(buffer, 0, read)
                }
            }
            output.toString(Charsets.UTF_8.name())
        } catch (_: Exception) {
            null
        } finally {
            connection?.disconnect()
        }
    }

    private fun openValidatedConnection(
        initialUrl: String,
        userAgent: String
    ): HttpsURLConnection {
        var currentUrl = initialUrl
        for (redirectCount in 0..MAX_REDIRECTS) {
            if (!UpdateChecker.isAllowedGitHubUrl(currentUrl)) {
                throw SecurityException("Blocked remote mirrors URL outside GitHub allowlist")
            }
            val connection = (URL(currentUrl).openConnection() as? HttpsURLConnection)
                ?: throw IOException("Expected HTTPS connection")
            connection.instanceFollowRedirects = false
            connection.connectTimeout = CONNECT_TIMEOUT_MS
            connection.readTimeout = READ_TIMEOUT_MS
            connection.requestMethod = "GET"
            connection.setRequestProperty("Accept", "text/plain,*/*")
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

    companion object {
        private const val CONNECT_TIMEOUT_MS = 8_000
        private const val READ_TIMEOUT_MS = 10_000
        private const val MAX_REDIRECTS = 3
        private val REDIRECT_CODES = setOf(301, 302, 303, 307, 308)
    }
}
