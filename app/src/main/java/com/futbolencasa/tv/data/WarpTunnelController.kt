package com.futbolencasa.tv.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.VpnService
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import com.futbolencasa.tv.BuildConfig
import com.futbolencasa.tv.domain.WireGuardConfigCodec
import com.futbolencasa.tv.domain.model.WarpProfile
import com.futbolencasa.tv.domain.model.WarpTunnelState
import com.wireguard.android.backend.GoBackend
import com.wireguard.android.backend.Tunnel
import com.wireguard.config.Config
import java.io.BufferedReader
import java.io.StringReader
import java.net.InetSocketAddress
import java.net.Socket
import java.util.concurrent.CopyOnWriteArraySet
import java.util.concurrent.CountDownLatch
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

sealed class WarpConnectResult {
    data object Connected : WarpConnectResult()
    data object PermissionRequired : WarpConnectResult()
    data object Failed : WarpConnectResult()
}

object WarpTunnelController {

    private const val TAG = "WarpTunnel"
    private const val TUNNEL_NAME = "futbolencasa_warp"

    private val mainHandler = Handler(Looper.getMainLooper())
    private val executor: ExecutorService = Executors.newSingleThreadExecutor()
    private val listeners = CopyOnWriteArraySet<(WarpTunnelState) -> Unit>()

    @Volatile
    private var backend: GoBackend? = null

    @Volatile
    private var currentState: WarpTunnelState = WarpTunnelState.DISCONNECTED

    @Volatile
    private var currentEndpoint: String? = null

    @Volatile
    private var networkGeneration: Long = 0L

    private val tunnel = object : Tunnel {
        override fun getName(): String = TUNNEL_NAME

        override fun onStateChange(newState: Tunnel.State) {
            val mapped = when (newState) {
                Tunnel.State.UP -> WarpTunnelState.CONNECTED
                Tunnel.State.DOWN -> WarpTunnelState.DISCONNECTED
                Tunnel.State.TOGGLE -> WarpTunnelState.CONNECTING
            }
            if (mapped == WarpTunnelState.DISCONNECTED) {
                currentEndpoint = null
            }
            if (BuildConfig.DEBUG) {
                Log.d(TAG, "tunnel.onStateChange -> $newState (mapped=$mapped)")
            }
            publishState(mapped)
        }
    }

    fun getState(): WarpTunnelState = currentState

    fun getActiveEndpoint(): String? = currentEndpoint

    fun getNetworkGeneration(): Long = networkGeneration

    fun addListener(listener: (WarpTunnelState) -> Unit) {
        listeners.add(listener)
    }

    fun removeListener(listener: (WarpTunnelState) -> Unit) {
        listeners.remove(listener)
    }

    fun isVpnPermissionGranted(context: Context): Boolean = try {
        VpnService.prepare(context.applicationContext) == null
    } catch (_: Exception) {
        false
    }

    fun syncStateFromBackend() {
        val currentBackend = backend ?: return
        try {
            val state = if (currentBackend.getState(tunnel) == Tunnel.State.UP) {
                WarpTunnelState.CONNECTED
            } else {
                currentEndpoint = null
                WarpTunnelState.DISCONNECTED
            }
            publishState(state)
        } catch (_: Exception) {
        }
    }

    fun connect(
        context: Context,
        profile: WarpProfile,
        onResult: (WarpConnectResult) -> Unit = {}
    ) {
        val appContext = context.applicationContext
        if (!isVpnPermissionGranted(appContext)) {
            currentEndpoint = null
            publishState(WarpTunnelState.DISCONNECTED)
            mainHandler.post { onResult(WarpConnectResult.PermissionRequired) }
            return
        }

        publishState(WarpTunnelState.CONNECTING)
        executor.execute {
            val startMs = SystemClock.elapsedRealtime()
            try {
                val goBackend = getOrCreateBackend(appContext)
                val confText = WireGuardConfigCodec.renderWireGuardConfig(
                    profile = profile,
                    includedPackageName = appContext.packageName
                )
                val wgConfig = Config.parse(BufferedReader(StringReader(confText)))
                if (goBackend.getState(tunnel) == Tunnel.State.UP) {
                    goBackend.setState(tunnel, Tunnel.State.DOWN, null)
                    waitForNetworkTransition(appContext, expectVpn = false)
                }
                val setStateStartMs = SystemClock.elapsedRealtime()
                if (BuildConfig.DEBUG) {
                    Log.d(TAG, "connect setState(UP) start (endpoint=${profile.endpoint})")
                }
                goBackend.setState(tunnel, Tunnel.State.UP, wgConfig)
                val setStateElapsedMs = SystemClock.elapsedRealtime() - setStateStartMs
                if (BuildConfig.DEBUG) {
                    Log.d(TAG, "connect setState(UP) done in ${setStateElapsedMs}ms")
                }

                val waitStartMs = SystemClock.elapsedRealtime()
                val vpnNetwork = waitForNetworkTransition(appContext, expectVpn = true)
                val waitElapsedMs = SystemClock.elapsedRealtime() - waitStartMs
                if (BuildConfig.DEBUG) {
                    Log.d(
                        TAG,
                        "waitForNetworkTransition(expectVpn=true) done in ${waitElapsedMs}ms -> ${describeNetwork(appContext, vpnNetwork)}"
                    )
                }

                val warmUpStartMs = SystemClock.elapsedRealtime()
                warmUpTunnelHandshake(vpnNetwork)
                if (BuildConfig.DEBUG) {
                    Log.d(
                        TAG,
                        "warmUpTunnelHandshake finished in ${SystemClock.elapsedRealtime() - warmUpStartMs}ms"
                    )
                }
                Thread.sleep(CHROMIUM_NETWORK_SETTLE_MS)

                currentEndpoint = profile.endpoint
                networkGeneration++
                Log.i(
                    TAG,
                    "connect ready in ${SystemClock.elapsedRealtime() - startMs}ms (vpnNet=${vpnNetwork != null})"
                )
                publishState(WarpTunnelState.CONNECTED)
                mainHandler.post { onResult(WarpConnectResult.Connected) }
            } catch (_: Throwable) {
                currentEndpoint = null
                Log.w(TAG, "connect failed after ${SystemClock.elapsedRealtime() - startMs}ms")
                publishState(WarpTunnelState.ERROR)
                mainHandler.post { onResult(WarpConnectResult.Failed) }
            }
        }
    }

    fun disconnect(
        context: Context,
        onDone: () -> Unit = {}
    ) {
        val appContext = context.applicationContext
        executor.execute {
            val startMs = SystemClock.elapsedRealtime()
            try {
                val goBackend = backend ?: getOrCreateBackend(appContext)
                if (goBackend.getState(tunnel) == Tunnel.State.UP) {
                    val downStartMs = SystemClock.elapsedRealtime()
                    goBackend.setState(tunnel, Tunnel.State.DOWN, null)
                    val downElapsedMs = SystemClock.elapsedRealtime() - downStartMs
                    val waitStartMs = SystemClock.elapsedRealtime()
                    val nonVpnNet = waitForNetworkTransition(appContext, expectVpn = false)
                    val waitElapsedMs = SystemClock.elapsedRealtime() - waitStartMs
                    if (BuildConfig.DEBUG) {
                        Log.d(
                            TAG,
                            "disconnect setState(DOWN)=${downElapsedMs}ms waitTransition=${waitElapsedMs}ms -> ${describeNetwork(appContext, nonVpnNet)}"
                        )
                    }
                    Thread.sleep(CHROMIUM_NETWORK_SETTLE_MS)
                }
            } catch (_: Throwable) {
            } finally {
                currentEndpoint = null
                networkGeneration++
                Log.i(TAG, "disconnect ready in ${SystemClock.elapsedRealtime() - startMs}ms")
                publishState(WarpTunnelState.DISCONNECTED)
                mainHandler.post(onDone)
            }
        }
    }

    fun disconnectOnAppExit(context: Context) {
        if (backend == null || currentState == WarpTunnelState.DISCONNECTED) {
            return
        }
        val appContext = context.applicationContext
        executor.execute {
            try {
                val instance = backend ?: getOrCreateBackend(appContext)
                if (instance.getState(tunnel) == Tunnel.State.UP) {
                    instance.setState(tunnel, Tunnel.State.DOWN, null)
                }
            } catch (_: Throwable) {
            } finally {
                currentEndpoint = null
                networkGeneration++
                publishState(WarpTunnelState.DISCONNECTED)
            }
        }
    }

    private fun waitForNetworkTransition(
        appContext: Context,
        expectVpn: Boolean,
        timeoutMs: Long = NETWORK_SWITCH_TIMEOUT_MS
    ): Network? {
        val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return null

        val immediate = cm.activeNetwork
        if (isNetworkMatching(cm, immediate, expectVpn)) {
            return immediate
        }

        val latch = CountDownLatch(1)
        val matched = AtomicReference<Network?>(null)
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                if (isNetworkMatching(cm, network, expectVpn)) {
                    matched.compareAndSet(null, network)
                    latch.countDown()
                }
            }

            override fun onCapabilitiesChanged(
                network: Network,
                networkCapabilities: NetworkCapabilities
            ) {
                if (isCapabilitiesMatching(networkCapabilities, expectVpn)) {
                    matched.compareAndSet(null, network)
                    latch.countDown()
                }
            }
        }

        return try {
            cm.registerDefaultNetworkCallback(callback)
            // Re-check immediately after registering to avoid missing an in-flight transition.
            val current = cm.activeNetwork
            if (isNetworkMatching(cm, current, expectVpn)) {
                return current
            }
            latch.await(timeoutMs, TimeUnit.MILLISECONDS)
            matched.get() ?: cm.activeNetwork.takeIf { isNetworkMatching(cm, it, expectVpn) }
        } catch (_: Exception) {
            null
        } finally {
            try {
                cm.unregisterNetworkCallback(callback)
            } catch (_: Exception) {
            }
        }
    }

    private fun isNetworkMatching(
        cm: ConnectivityManager,
        network: Network?,
        expectVpn: Boolean
    ): Boolean {
        if (network == null) {
            return false
        }
        val caps = try {
            cm.getNetworkCapabilities(network)
        } catch (_: Exception) {
            null
        } ?: return false
        return isCapabilitiesMatching(caps, expectVpn)
    }

    private fun isCapabilitiesMatching(
        caps: NetworkCapabilities,
        expectVpn: Boolean
    ): Boolean = if (expectVpn) {
        caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)
    } else {
        !caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    private fun warmUpTunnelHandshake(vpnNetwork: Network?) {
        repeat(2) { attempt ->
            val attemptStartMs = SystemClock.elapsedRealtime()
            try {
                val socket = vpnNetwork?.socketFactory?.createSocket() ?: Socket()
                socket.use { s ->
                    s.connect(
                        InetSocketAddress(HANDSHAKE_PROBE_HOST, HANDSHAKE_PROBE_PORT),
                        HANDSHAKE_PROBE_TIMEOUT_MS
                    )
                }
                if (BuildConfig.DEBUG) {
                    Log.d(
                        TAG,
                        "warmUpTunnelHandshake attempt=$attempt succeeded in ${SystemClock.elapsedRealtime() - attemptStartMs}ms"
                    )
                }
                return
            } catch (e: Throwable) {
                if (BuildConfig.DEBUG) {
                    Log.d(
                        TAG,
                        "warmUpTunnelHandshake attempt=$attempt failed in ${SystemClock.elapsedRealtime() - attemptStartMs}ms: ${e.javaClass.simpleName}: ${e.message}"
                    )
                }
                if (attempt == 0) {
                    try {
                        Thread.sleep(HANDSHAKE_RETRY_DELAY_MS)
                    } catch (_: InterruptedException) {
                        return
                    }
                }
            }
        }
    }

    private fun describeNetwork(appContext: Context, network: Network?): String {
        if (network == null) {
            return "null"
        }
        val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return "net=$network (no cm)"
        val caps = try {
            cm.getNetworkCapabilities(network)?.toString()
        } catch (_: Exception) {
            null
        }
        val linkSummary = try {
            cm.getLinkProperties(network)?.let {
                "iface=${it.interfaceName} dns=${it.dnsServers} routes=${it.routes.size}"
            }
        } catch (_: Exception) {
            null
        }
        return "net=$network caps=$caps link=[$linkSummary]"
    }

    @Synchronized
    private fun getOrCreateBackend(appContext: Context): GoBackend {
        val existing = backend
        if (existing != null) {
            return existing
        }
        val created = GoBackend(appContext)
        backend = created
        return created
    }

    private fun publishState(newState: WarpTunnelState) {
        currentState = newState
        mainHandler.post {
            listeners.forEach { listener ->
                listener(newState)
            }
        }
    }

    private const val HANDSHAKE_PROBE_HOST = "1.1.1.1"
    private const val HANDSHAKE_PROBE_PORT = 443
    private const val HANDSHAKE_PROBE_TIMEOUT_MS = 1_000
    private const val HANDSHAKE_RETRY_DELAY_MS = 200L
    private const val CHROMIUM_NETWORK_SETTLE_MS = 250L
    private const val NETWORK_SWITCH_TIMEOUT_MS = 4_000L
}
