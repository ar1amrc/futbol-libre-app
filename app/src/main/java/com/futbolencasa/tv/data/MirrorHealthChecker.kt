package com.futbolencasa.tv.data

import com.futbolencasa.tv.domain.AdBlocklist
import com.futbolencasa.tv.domain.DesktopUserAgent
import com.futbolencasa.tv.domain.MirrorHealthEvaluator
import com.futbolencasa.tv.domain.MirrorHealthPlan
import com.futbolencasa.tv.domain.MirrorProbeOutcome
import com.futbolencasa.tv.domain.MirrorProbeStatus
import com.futbolencasa.tv.domain.UrlValidator
import com.futbolencasa.tv.domain.model.Mirror
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.URI
import java.net.URL
import java.net.UnknownHostException
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.SSLException

class MirrorHealthChecker {

    fun checkAll(
        mirrors: List<Mirror>,
        existingAllowedHosts: Set<String>,
        adBlocklist: AdBlocklist,
        isWarpConnected: Boolean
    ): MirrorHealthPlan {
        if (mirrors.isEmpty()) {
            return MirrorHealthEvaluator.evaluate(
                outcomes = emptyList(),
                isWarpConnected = isWarpConnected,
                existingCatalogUrls = emptyList(),
                existingAllowedHosts = existingAllowedHosts,
                adBlocklist = adBlocklist
            )
        }

        val executor = Executors.newFixedThreadPool(MAX_PARALLEL_PROBES.coerceAtMost(mirrors.size))
        val outcomes = try {
            val tasks = mirrors.map { mirror ->
                Callable { probeMirror(mirror, adBlocklist) }
            }
            executor.invokeAll(tasks).mapIndexed { index, future ->
                try {
                    future.get()
                } catch (_: Exception) {
                    MirrorProbeOutcome(
                        mirrorUrl = mirrors[index].url,
                        isBuiltIn = mirrors[index].isBuiltIn,
                        status = MirrorProbeStatus.TIMEOUT_OR_BLOCKED
                    )
                }
            }
        } finally {
            executor.shutdownNow()
        }

        return MirrorHealthEvaluator.evaluate(
            outcomes = outcomes,
            isWarpConnected = isWarpConnected,
            existingCatalogUrls = mirrors.map { it.url },
            existingAllowedHosts = existingAllowedHosts,
            adBlocklist = adBlocklist
        )
    }

    private fun probeMirror(mirror: Mirror, adBlocklist: AdBlocklist): MirrorProbeOutcome {
        var currentUrl = mirror.url
        var hopCount = 0

        while (true) {
            var connection: HttpsURLConnection? = null
            try {
                if (!UrlValidator.isAllowedHttpsUrl(currentUrl)) {
                    return MirrorProbeOutcome(
                        mirrorUrl = mirror.url,
                        isBuiltIn = mirror.isBuiltIn,
                        status = MirrorProbeStatus.DEAD
                    )
                }
                connection = (URL(currentUrl).openConnection() as? HttpsURLConnection)
                    ?: return MirrorProbeOutcome(
                        mirrorUrl = mirror.url,
                        isBuiltIn = mirror.isBuiltIn,
                        status = MirrorProbeStatus.DEAD
                    )
                connection.instanceFollowRedirects = false
                connection.connectTimeout = CONNECT_TIMEOUT_MS
                connection.readTimeout = READ_TIMEOUT_MS
                connection.requestMethod = "GET"
                connection.setRequestProperty("User-Agent", DesktopUserAgent.FALLBACK_DESKTOP_USER_AGENT)
                connection.setRequestProperty("Accept", "text/html,application/xhtml+xml,*/*;q=0.8")
                connection.setRequestProperty("Connection", "close")

                val statusCode = connection.responseCode
                if (statusCode in REDIRECT_CODES) {
                    val location = connection.getHeaderField("Location")
                    if (location.isNullOrBlank() || hopCount >= MAX_REDIRECTS) {
                        return MirrorProbeOutcome(
                            mirrorUrl = mirror.url,
                            isBuiltIn = mirror.isBuiltIn,
                            status = MirrorProbeStatus.DEAD,
                            httpStatus = statusCode
                        )
                    }
                    val nextUrl = try {
                        URI(currentUrl).resolve(location).toString()
                    } catch (_: Exception) {
                        return MirrorProbeOutcome(
                            mirrorUrl = mirror.url,
                            isBuiltIn = mirror.isBuiltIn,
                            status = MirrorProbeStatus.DEAD,
                            httpStatus = statusCode
                        )
                    }
                    val nextHost = UrlValidator.extractHost(nextUrl)
                    if (!UrlValidator.isAllowedHttpsUrl(nextUrl) ||
                        (nextHost != null && adBlocklist.isBlocked(nextHost))
                    ) {
                        // No seguimos redirecciones a anuncios o HTTP inseguro, ni ocultamos por este salto.
                        return MirrorProbeOutcome(
                            mirrorUrl = mirror.url,
                            isBuiltIn = mirror.isBuiltIn,
                            status = MirrorProbeStatus.ALIVE,
                            httpStatus = statusCode
                        )
                    }
                    currentUrl = nextUrl
                    hopCount++
                    continue
                }

                val status = MirrorHealthEvaluator.classifyHttpStatus(statusCode)
                return if (status == MirrorProbeStatus.ALIVE && !UrlValidator.isSameSite(mirror.url, currentUrl)) {
                    MirrorProbeOutcome(
                        mirrorUrl = mirror.url,
                        isBuiltIn = mirror.isBuiltIn,
                        status = MirrorProbeStatus.REDIRECTED,
                        redirectedToUrl = currentUrl,
                        httpStatus = statusCode
                    )
                } else {
                    MirrorProbeOutcome(
                        mirrorUrl = mirror.url,
                        isBuiltIn = mirror.isBuiltIn,
                        status = status,
                        httpStatus = statusCode
                    )
                }
            } catch (_: UnknownHostException) {
                return MirrorProbeOutcome(
                    mirrorUrl = mirror.url,
                    isBuiltIn = mirror.isBuiltIn,
                    status = MirrorProbeStatus.DEAD
                )
            } catch (_: SSLException) {
                return MirrorProbeOutcome(
                    mirrorUrl = mirror.url,
                    isBuiltIn = mirror.isBuiltIn,
                    status = MirrorProbeStatus.DEAD
                )
            } catch (_: SocketTimeoutException) {
                return MirrorProbeOutcome(
                    mirrorUrl = mirror.url,
                    isBuiltIn = mirror.isBuiltIn,
                    status = MirrorProbeStatus.TIMEOUT_OR_BLOCKED
                )
            } catch (_: ConnectException) {
                return MirrorProbeOutcome(
                    mirrorUrl = mirror.url,
                    isBuiltIn = mirror.isBuiltIn,
                    status = MirrorProbeStatus.TIMEOUT_OR_BLOCKED
                )
            } catch (_: IOException) {
                return MirrorProbeOutcome(
                    mirrorUrl = mirror.url,
                    isBuiltIn = mirror.isBuiltIn,
                    status = MirrorProbeStatus.TIMEOUT_OR_BLOCKED
                )
            } catch (_: Exception) {
                return MirrorProbeOutcome(
                    mirrorUrl = mirror.url,
                    isBuiltIn = mirror.isBuiltIn,
                    status = MirrorProbeStatus.TIMEOUT_OR_BLOCKED
                )
            } finally {
                connection?.disconnect()
            }
        }
    }

    companion object {
        private const val MAX_PARALLEL_PROBES = 4
        private const val CONNECT_TIMEOUT_MS = 5_000
        private const val READ_TIMEOUT_MS = 6_000
        private const val MAX_REDIRECTS = 3
        private val REDIRECT_CODES = setOf(301, 302, 303, 307, 308)
    }
}
