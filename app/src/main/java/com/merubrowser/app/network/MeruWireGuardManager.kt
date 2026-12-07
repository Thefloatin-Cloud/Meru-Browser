package com.merubrowser.app.network

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.net.VpnService
import android.os.Build
import com.merubrowser.app.MainActivity
import com.merubrowser.app.R
import com.merubrowser.app.model.WireGuardProfile
import com.merubrowser.app.model.WireGuardRuntimeState
import com.wireguard.android.backend.GoBackend
import com.wireguard.android.backend.Tunnel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Manages Meru's WireGuard VPN tunnel through Android's VpnService via WireGuard's GoBackend,
 * maintaining live connection state and a persistent status notification with a one-tap Disconnect action.
 */
object MeruWireGuardManager {

    const val ACTION_DISCONNECT_VPN = "com.merubrowser.app.vpn.ACTION_DISCONNECT"
    private const val CHANNEL_ID = "meru_vpn_status"
    private const val NOTIFICATION_ID = 4112

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var backend: GoBackend? = null

    @Volatile
    private var appContext: Context? = null

    @Volatile
    var onExternalDisconnect: (() -> Unit)? = null

    private val _state = MutableStateFlow(WireGuardRuntimeState())
    val state: StateFlow<WireGuardRuntimeState> = _state.asStateFlow()

    private val meruTunnel = object : Tunnel {
        override fun getName(): String = "meru_wg0"

        override fun onStateChange(newState: Tunnel.State) {
            val isUp = newState == Tunnel.State.UP
            val wasUp = _state.value.isRunning
            _state.update { current ->
                if (isUp) {
                    current.copy(
                        isRunning = true,
                        isConnecting = false,
                        connectedSinceMs = if (current.connectedSinceMs > 0L) current.connectedSinceMs else System.currentTimeMillis(),
                        lastError = null
                    )
                } else {
                    current.copy(
                        isRunning = false,
                        isConnecting = false,
                        connectedSinceMs = 0L
                    )
                }
            }
            val ctx = appContext
            if (ctx != null) {
                if (isUp) {
                    showActiveNotification(ctx, _state.value)
                } else {
                    cancelActiveNotification(ctx)
                    if (wasUp) {
                        onExternalDisconnect?.invoke()
                    }
                }
            }
        }
    }

    private fun ensureBackend(context: Context): GoBackend {
        val ctx = context.applicationContext
        appContext = ctx
        return backend ?: synchronized(this) {
            backend ?: GoBackend(ctx).also { backend = it }
        }
    }

    fun prepareVpnIntent(context: Context): Intent? {
        appContext = context.applicationContext
        return runCatching { VpnService.prepare(context.applicationContext) }.getOrNull()
    }

    suspend fun connect(
        context: Context,
        profile: WireGuardProfile,
        chainedWithTor: Boolean
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val ctx = context.applicationContext
        appContext = ctx

        if (!profile.isConfigured) {
            val msg = "Import or paste a valid WireGuard .conf profile first"
            _state.update { it.copy(isConnecting = false, isRunning = false, lastError = msg) }
            return@withContext Result.failure(IllegalStateException(msg))
        }

        if (prepareVpnIntent(ctx) != null) {
            val msg = "Android VPN permission is required before connecting"
            _state.update { it.copy(isConnecting = false, isRunning = false, lastError = msg) }
            return@withContext Result.failure(SecurityException(msg))
        }

        _state.update {
            it.copy(
                isConnecting = true,
                chainedWithTor = chainedWithTor,
                activeProfileName = profile.name.ifBlank { "WireGuard Tunnel" },
                activeEndpoint = profile.endpoint,
                interfaceAddresses = profile.addresses,
                lastError = null
            )
        }

        runCatching {
            val nativeConfig = WireGuardConfigParser.parseProfileToNativeConfig(profile)
            val wgBackend = ensureBackend(ctx)
            // Ensure clean state before establishing a new/updated profile
            runCatching {
                if (wgBackend.getState(meruTunnel) == Tunnel.State.UP) {
                    wgBackend.setState(meruTunnel, Tunnel.State.DOWN, null)
                }
            }
            val resultState = wgBackend.setState(meruTunnel, Tunnel.State.UP, nativeConfig)
            if (resultState != Tunnel.State.UP) {
                error("WireGuard tunnel did not enter UP state")
            }
            val connectedState = WireGuardRuntimeState(
                isRunning = true,
                isConnecting = false,
                chainedWithTor = chainedWithTor,
                activeProfileName = profile.name.ifBlank { "WireGuard Tunnel" },
                activeEndpoint = profile.endpoint,
                interfaceAddresses = profile.addresses,
                connectedSinceMs = System.currentTimeMillis(),
                lastError = null
            )
            _state.value = connectedState
            showActiveNotification(ctx, connectedState)
        }.onFailure { err ->
            val msg = err.message?.takeIf { it.isNotBlank() } ?: "Failed to start WireGuard tunnel"
            _state.update {
                it.copy(
                    isRunning = false,
                    isConnecting = false,
                    connectedSinceMs = 0L,
                    lastError = msg
                )
            }
            cancelActiveNotification(ctx)
        }
    }

    suspend fun disconnect(context: Context): Result<Unit> = withContext(Dispatchers.IO) {
        val ctx = context.applicationContext
        appContext = ctx
        runCatching {
            val wgBackend = backend
            if (wgBackend != null) {
                runCatching { wgBackend.setState(meruTunnel, Tunnel.State.DOWN, null) }
            }
            _state.value = WireGuardRuntimeState()
            cancelActiveNotification(ctx)
        }
    }

    fun disconnectAsync(context: Context, notifyViewModel: Boolean = false) {
        val ctx = context.applicationContext
        scope.launch {
            disconnect(ctx)
            if (notifyViewModel) {
                onExternalDisconnect?.invoke()
            }
        }
    }

    fun updateChainedWithTor(context: Context, chainedWithTor: Boolean) {
        val current = _state.value
        if (current.isRunning && current.chainedWithTor != chainedWithTor) {
            val updated = current.copy(chainedWithTor = chainedWithTor)
            _state.value = updated
            showActiveNotification(context.applicationContext, updated)
        }
    }

    private fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            val channel = NotificationChannel(
                CHANNEL_ID,
                "VPN Connection Status",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Persistent status notification while Meru WireGuard VPN is active"
                setShowBadge(false)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
            nm.createNotificationChannel(channel)
        }
    }

    private fun showActiveNotification(context: Context, runtimeState: WireGuardRuntimeState) {
        runCatching {
            ensureChannel(context)
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return

            val openIntent = PendingIntent.getActivity(
                context,
                4112,
                Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val disconnectIntent = PendingIntent.getBroadcast(
                context,
                4113,
                Intent(context, MeruVpnActionReceiver::class.java).apply {
                    action = ACTION_DISCONNECT_VPN
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val title = if (runtimeState.chainedWithTor) {
                "Meru Tor over VPN Active"
            } else {
                "Meru WireGuard VPN Active"
            }
            val endpointPart = runtimeState.activeEndpoint.ifBlank { runtimeState.activeProfileName }
            val text = if (runtimeState.chainedWithTor) {
                "WireGuard ($endpointPart) → Tor SOCKS5"
            } else {
                "${runtimeState.activeProfileName} · $endpointPart"
            }

            val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                Notification.Builder(context, CHANNEL_ID)
            } else {
                @Suppress("DEPRECATION")
                Notification.Builder(context)
            }

            val disconnectAction = Notification.Action.Builder(
                Icon.createWithResource(context, android.R.drawable.ic_menu_close_clear_cancel),
                "Disconnect",
                disconnectIntent
            ).build()

            val notification = builder
                .setSmallIcon(R.drawable.ic_meru_mark)
                .setContentTitle(title)
                .setContentText(text)
                .setContentIntent(openIntent)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setCategory(Notification.CATEGORY_SERVICE)
                .addAction(disconnectAction)
                .build()

            nm.notify(NOTIFICATION_ID, notification)
        }
    }

    private fun cancelActiveNotification(context: Context) {
        runCatching {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            nm?.cancel(NOTIFICATION_ID)
        }
    }
}

class MeruVpnActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action == MeruWireGuardManager.ACTION_DISCONNECT_VPN) {
            MeruWireGuardManager.disconnectAsync(context, notifyViewModel = true)
        }
    }
}
