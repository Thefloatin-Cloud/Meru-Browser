package com.merubrowser.app.network

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import com.merubrowser.app.model.TorDaemonStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.InetSocketAddress
import java.net.Socket

/**
 * Checks whether a local Tor SOCKS5 bridge (such as Orbot) is reachable and provides
 * zero-bloat intents to launch or install Orbot when the daemon isn't running.
 */
object TorBridgeChecker {

    const val ORBOT_PACKAGE = "org.torproject.android"
    private const val ORBOT_START_ACTION = "org.torproject.android.intent.action.START"

    fun isOrbotInstalled(context: Context): Boolean {
        return runCatching {
            context.packageManager.getPackageInfo(ORBOT_PACKAGE, 0)
            true
        }.getOrDefault(false)
    }

    suspend fun probe(context: Context, host: String, port: Int): TorDaemonStatus =
        withContext(Dispatchers.IO) {
            val trimmedHost = host.trim().ifBlank { "127.0.0.1" }
            val safePort = port.coerceIn(1, 65535)
            val orbotInstalled = isOrbotInstalled(context)
            val checkedAt = System.currentTimeMillis()

            val probeResult = runCatching {
                Socket().use { socket ->
                    socket.connect(InetSocketAddress(trimmedHost, safePort), 1_400)
                    socket.soTimeout = 1_400
                    // Perform a standard SOCKS5 greeting (VER=5, NMETHODS=1, METHOD=NO_AUTH)
                    val out = socket.getOutputStream()
                    out.write(byteArrayOf(0x05, 0x01, 0x00))
                    out.flush()
                    val reply = ByteArray(2)
                    val read = socket.getInputStream().read(reply)
                    read >= 2 && reply[0].toInt() == 0x05
                }
            }

            val reachable = probeResult.getOrDefault(false)
            val detail = when {
                reachable -> "SOCKS5 Tor bridge responding on $trimmedHost:$safePort"
                orbotInstalled -> "Orbot is installed, but no Tor SOCKS5 listener responded on $trimmedHost:$safePort. Start Orbot and tap Re-check."
                else -> "No Tor daemon found on $trimmedHost:$safePort. Install and start Orbot (or a local Tor SOCKS5 daemon) to browse over Tor."
            }

            TorDaemonStatus(
                isChecking = false,
                isReachable = reachable,
                isOrbotInstalled = orbotInstalled,
                checkedHost = trimmedHost,
                checkedPort = safePort,
                lastCheckedAt = checkedAt,
                detail = detail
            )
        }

    fun launchOrbot(context: Context): Boolean {
        val pm = context.packageManager
        // Send Orbot background start signal if supported, then bring Orbot UI forward cleanly.
        runCatching {
            val startIntent = Intent(ORBOT_START_ACTION).apply {
                setPackage(ORBOT_PACKAGE)
                putExtra("org.torproject.android.intent.extra.PACKAGE_NAME", context.packageName)
            }
            context.sendBroadcast(startIntent)
        }
        val launchIntent = pm.getLaunchIntentForPackage(ORBOT_PACKAGE)?.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (launchIntent != null) {
            return runCatching {
                context.startActivity(launchIntent)
                true
            }.getOrDefault(false)
        }
        return false
    }

    fun openInstallOrbot(context: Context): Boolean {
        val playMarket = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("market://details?id=$ORBOT_PACKAGE")
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val launchedMarket = runCatching {
            context.startActivity(playMarket)
            true
        }.getOrDefault(false)
        if (launchedMarket) return true

        val playWeb = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("https://play.google.com/store/apps/details?id=$ORBOT_PACKAGE")
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(playWeb)
            true
        }.getOrDefault(false)
    }
}
