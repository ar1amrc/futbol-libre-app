package com.futbolencasa.tv.data

import android.content.Context
import android.net.VpnService
import android.os.Handler
import android.os.Looper
import com.futbolencasa.tv.domain.WireGuardConfigCodec
import com.futbolencasa.tv.domain.model.WarpProfile
import com.futbolencasa.tv.domain.model.WarpTunnelState
import com.wireguard.android.backend.GoBackend
import com.wireguard.android.backend.Tunnel
import com.wireguard.config.Config
import java.io.BufferedReader
import java.io.StringReader
import java.util.concurrent.CopyOnWriteArraySet
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

sealed class WarpConnectResult {
    data object Connected : WarpConnectResult()
    data object PermissionRequired : WarpConnectResult()
    data object Failed : WarpConnectResult()
}

object WarpTunnelController {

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
            publishState(mapped)
        }
    }

    fun getState(): WarpTunnelState = currentState

    fun getActiveEndpoint(): String? = currentEndpoint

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
            try {
                val goBackend = getOrCreateBackend(appContext)
                val confText = WireGuardConfigCodec.renderWireGuardConfig(
                    profile = profile,
                    includedPackageName = appContext.packageName
                )
                val wgConfig = Config.parse(BufferedReader(StringReader(confText)))
                if (goBackend.getState(tunnel) == Tunnel.State.UP) {
                    goBackend.setState(tunnel, Tunnel.State.DOWN, null)
                }
                goBackend.setState(tunnel, Tunnel.State.UP, wgConfig)
                currentEndpoint = profile.endpoint
                publishState(WarpTunnelState.CONNECTED)
                mainHandler.post { onResult(WarpConnectResult.Connected) }
            } catch (_: Throwable) {
                currentEndpoint = null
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
            try {
                val goBackend = backend ?: getOrCreateBackend(appContext)
                if (goBackend.getState(tunnel) == Tunnel.State.UP) {
                    goBackend.setState(tunnel, Tunnel.State.DOWN, null)
                }
            } catch (_: Throwable) {
            } finally {
                currentEndpoint = null
                publishState(WarpTunnelState.DISCONNECTED)
                mainHandler.post(onDone)
            }
        }
    }

    fun disconnectOnAppExit(context: Context) {
        val currentBackend = backend ?: return
        if (currentState == WarpTunnelState.DISCONNECTED) {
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
                publishState(WarpTunnelState.DISCONNECTED)
            }
        }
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
}
