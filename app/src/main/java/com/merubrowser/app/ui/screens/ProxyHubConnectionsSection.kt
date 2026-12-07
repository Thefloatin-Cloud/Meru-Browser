package com.merubrowser.app.ui.screens

import android.app.Activity
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.FileOpen
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Router
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.VpnKey
import androidx.compose.material.icons.outlined.VpnLock
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.merubrowser.app.model.CustomProxyConfig
import com.merubrowser.app.model.CustomProxyScheme
import com.merubrowser.app.model.IpCheckResult
import com.merubrowser.app.model.ProxyConnectionMode
import com.merubrowser.app.model.ProxyHubConfig
import com.merubrowser.app.model.TorDaemonStatus
import com.merubrowser.app.model.WireGuardProfile
import com.merubrowser.app.model.WireGuardRuntimeState
import com.merubrowser.app.network.MeruWireGuardManager
import com.merubrowser.app.network.TorBridgeChecker
import com.merubrowser.app.ui.theme.LocalMeruColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ProxyHubConnectionsSection(
    proxyHub: ProxyHubConfig,
    torDaemonStatus: TorDaemonStatus,
    wireGuardState: WireGuardRuntimeState,
    ipCheckResult: IpCheckResult,
    pendingVpnConsentMode: ProxyConnectionMode?,
    onSelectMode: (ProxyConnectionMode) -> Unit,
    onSaveCustomProxy: (CustomProxyConfig, Boolean) -> Boolean,
    onSaveTorBridge: (String, Int, Boolean) -> Boolean,
    onCheckTorDaemon: () -> Unit,
    onImportWireGuardText: (String, String) -> String?,
    onImportWireGuardUri: (Uri, String, (String?) -> Unit) -> Unit,
    onClearWireGuardProfile: () -> Unit,
    onRequestConnectWireGuard: (Boolean) -> Unit,
    onVpnPermissionResult: (Boolean) -> Unit,
    onTestConnection: () -> Unit
) {
    val context = LocalContext.current
    val meruColors = LocalMeruColors.current
    var showPasteWgDialog by remember { mutableStateOf(false) }
    var wgImportError by remember { mutableStateOf<String?>(null) }

    // System VpnService.prepare() consent launcher
    val vpnConsentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        onVpnPermissionResult(result.resultCode == Activity.RESULT_OK)
    }

    LaunchedEffect(pendingVpnConsentMode) {
        if (pendingVpnConsentMode != null) {
            val intent = MeruWireGuardManager.prepareVpnIntent(context)
            if (intent != null) {
                vpnConsentLauncher.launch(intent)
            } else {
                onVpnPermissionResult(true)
            }
        }
    }

    // Probe Tor daemon automatically when entering Tor / Tor over VPN mode
    LaunchedEffect(proxyHub.mode) {
        if (proxyHub.mode == ProxyConnectionMode.TOR || proxyHub.mode == ProxyConnectionMode.TOR_OVER_VPN) {
            onCheckTorDaemon()
        }
    }

    // Zero-permission SAF picker for WireGuard .conf files
    val wgFilePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val displayName = resolveDocumentDisplayName(context, uri)
            onImportWireGuardUri(uri, displayName) { err ->
                wgImportError = err
            }
        }
    }

    // Compute live header status
    val (statusLabel, statusDetail, statusColor) = remember(
        proxyHub,
        torDaemonStatus,
        wireGuardState,
        meruColors
    ) {
        resolveHeaderStatus(proxyHub, torDaemonStatus, wireGuardState, meruColors)
    }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        // 1. Status-Driven Connections Manager Hero Card
        SettingsSectionCard(title = "Connections Manager") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = statusColor.copy(alpha = 0.11f),
                    border = BorderStroke(1.dp, statusColor.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(14.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(statusColor)
                                )
                                Text(
                                    text = statusLabel,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = statusColor,
                                    modifier = Modifier.testTag("proxy_hub_active_status_label")
                                )
                            }
                            if (proxyHub.mode != ProxyConnectionMode.DIRECT || wireGuardState.isRunning) {
                                OutlinedButton(
                                    onClick = { onSelectMode(ProxyConnectionMode.DIRECT) },
                                    border = BorderStroke(1.dp, meruColors.stroke),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("proxy_hub_disconnect_direct_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PowerSettingsNew,
                                        contentDescription = null,
                                        tint = meruColors.danger,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(5.dp))
                                    Text(
                                        text = "Direct",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }

                        Text(
                            text = statusDetail,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f)
                        )

                        // Explicit two-hop visual indicator for Tor over VPN
                        if (proxyHub.mode == ProxyConnectionMode.TOR_OVER_VPN) {
                            TwoHopChainBanner(
                                wgConnected = wireGuardState.isRunning,
                                wgLabel = proxyHub.wireGuardProfile.name.ifBlank { "WireGuard" },
                                torReachable = torDaemonStatus.isReachable,
                                torPort = proxyHub.torBridge.port
                            )
                        }
                    }
                }

                // Test Connection / Check IP Action Button
                Button(
                    onClick = onTestConnection,
                    enabled = !ipCheckResult.isTesting,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = meruColors.accent,
                        contentColor = meruColors.onAccent
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("proxy_hub_test_connection_button")
                ) {
                    if (ipCheckResult.isTesting) {
                        CircularProgressIndicator(
                            strokeWidth = 2.dp,
                            color = meruColors.onAccent,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Testing Active Route…", fontWeight = FontWeight.SemiBold)
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Speed,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Test Connection / Check IP", fontWeight = FontWeight.SemiBold)
                    }
                }

                // Egress IP & Country Result Panel
                AnimatedVisibility(visible = ipCheckResult.checkedAt > 0L && !ipCheckResult.isTesting) {
                    IpCheckResultCard(result = ipCheckResult)
                }

                HorizontalDivider(color = meruColors.stroke)

                // Connection Mode Selector (5 modes)
                Text(
                    text = "Connection Mode",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ProxyConnectionMode.entries.forEach { mode ->
                        val selected = proxyHub.mode == mode
                        val icon = modeIcon(mode)
                        val modeTint = when (mode) {
                            ProxyConnectionMode.TOR, ProxyConnectionMode.TOR_OVER_VPN -> meruColors.privateAccent
                            else -> meruColors.accent
                        }
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (selected) modeTint.copy(alpha = 0.12f) else meruColors.bgElevated,
                            border = BorderStroke(
                                width = if (selected) 1.5.dp else 1.dp,
                                color = if (selected) modeTint else meruColors.stroke
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onSelectMode(mode) }
                                .testTag("proxy_mode_${mode.name.lowercase()}")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 11.dp)
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(
                                            if (selected) modeTint.copy(alpha = 0.18f) else meruColors.bgPanel
                                        )
                                ) {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = null,
                                        tint = if (selected) modeTint else meruColors.muted,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = mode.label,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (selected) modeTint else MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = mode.subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = meruColors.muted
                                    )
                                }
                                if (selected) {
                                    Spacer(Modifier.width(8.dp))
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = "${mode.label} selected",
                                        tint = modeTint,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 2. Context-Specific Configuration Card for the Selected Mode
        when (proxyHub.mode) {
            ProxyConnectionMode.DIRECT -> Unit

            ProxyConnectionMode.CUSTOM_PROXY -> {
                CustomProxyConfigCard(
                    config = proxyHub.customProxy,
                    onSave = { cfg -> onSaveCustomProxy(cfg, true) }
                )
            }

            ProxyConnectionMode.TOR -> {
                TorBridgeConfigCard(
                    torBridge = proxyHub.torBridge,
                    torStatus = torDaemonStatus,
                    onSavePort = { host, port -> onSaveTorBridge(host, port, true) },
                    onRecheck = onCheckTorDaemon
                )
            }

            ProxyConnectionMode.WIREGUARD -> {
                WireGuardConfigCard(
                    profile = proxyHub.wireGuardProfile,
                    runtimeState = wireGuardState,
                    chainedWithTor = false,
                    importError = wgImportError,
                    onImportFile = {
                        wgImportError = null
                        wgFilePicker.launch(arrayOf("text/*", "application/octet-stream", "*/*"))
                    },
                    onOpenPasteDialog = {
                        wgImportError = null
                        showPasteWgDialog = true
                    },
                    onConnect = { onRequestConnectWireGuard(false) },
                    onDisconnect = { onSelectMode(ProxyConnectionMode.DIRECT) },
                    onClearProfile = {
                        wgImportError = null
                        onClearWireGuardProfile()
                    }
                )
            }

            ProxyConnectionMode.TOR_OVER_VPN -> {
                WireGuardConfigCard(
                    profile = proxyHub.wireGuardProfile,
                    runtimeState = wireGuardState,
                    chainedWithTor = true,
                    importError = wgImportError,
                    onImportFile = {
                        wgImportError = null
                        wgFilePicker.launch(arrayOf("text/*", "application/octet-stream", "*/*"))
                    },
                    onOpenPasteDialog = {
                        wgImportError = null
                        showPasteWgDialog = true
                    },
                    onConnect = { onRequestConnectWireGuard(true) },
                    onDisconnect = { onSelectMode(ProxyConnectionMode.DIRECT) },
                    onClearProfile = {
                        wgImportError = null
                        onClearWireGuardProfile()
                    }
                )
                TorBridgeConfigCard(
                    torBridge = proxyHub.torBridge,
                    torStatus = torDaemonStatus,
                    onSavePort = { host, port -> onSaveTorBridge(host, port, false) },
                    onRecheck = onCheckTorDaemon
                )
            }
        }
    }

    if (showPasteWgDialog) {
        WireGuardPasteDialog(
            initialText = proxyHub.wireGuardProfile.rawConfig,
            initialName = proxyHub.wireGuardProfile.name,
            onImport = { name, raw ->
                val error = onImportWireGuardText(raw, name)
                if (error == null) {
                    showPasteWgDialog = false
                    wgImportError = null
                }
                error
            },
            onDismiss = { showPasteWgDialog = false }
        )
    }
}

@Composable
private fun TwoHopChainBanner(
    wgConnected: Boolean,
    wgLabel: String,
    torReachable: Boolean,
    torPort: Int
) {
    val meruColors = LocalMeruColors.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("proxy_hub_two_hop_banner")
    ) {
        HopPill(
            label = "1. $wgLabel",
            ready = wgConnected,
            modifier = Modifier.weight(1f)
        )
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
            contentDescription = null,
            tint = meruColors.muted,
            modifier = Modifier.size(16.dp)
        )
        HopPill(
            label = "2. Tor :$torPort",
            ready = torReachable,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun HopPill(
    label: String,
    ready: Boolean,
    modifier: Modifier = Modifier
) {
    val meruColors = LocalMeruColors.current
    val tint = if (ready) meruColors.accent else meruColors.warning
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = meruColors.bgPanel,
        border = BorderStroke(1.dp, tint.copy(alpha = 0.55f)),
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(tint)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun IpCheckResultCard(result: IpCheckResult) {
    val meruColors = LocalMeruColors.current
    val hasError = !result.error.isNullOrBlank()
    val tint = if (hasError) meruColors.danger else meruColors.accent

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = meruColors.bgElevated,
        border = BorderStroke(1.dp, tint.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("proxy_hub_ip_result_card")
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(12.dp)
        ) {
            if (hasError) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ErrorOutline,
                        contentDescription = null,
                        tint = meruColors.danger,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Connection Test Failed",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = meruColors.danger
                    )
                }
                Text(
                    text = result.error.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = meruColors.muted
                )
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Public,
                            contentDescription = null,
                            tint = meruColors.accent,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = result.ip.ifBlank { "Unknown IP" },
                            style = MaterialTheme.typography.titleSmall,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.testTag("proxy_hub_egress_ip")
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = meruColors.bgPanel,
                        border = BorderStroke(1.dp, meruColors.stroke)
                    ) {
                        Text(
                            text = "${result.latencyMs} ms",
                            style = MaterialTheme.typography.labelSmall,
                            color = meruColors.muted,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }

                val countryDisplay = buildString {
                    append(result.country.ifBlank { "Unknown" })
                    if (result.countryCode.isNotBlank()) {
                        append(" (${result.countryCode})")
                    }
                }
                Text(
                    text = buildString {
                        append("Region: $countryDisplay")
                        if (result.ispOrOrg.isNotBlank()) {
                            append(" · ${result.ispOrOrg}")
                        }
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = meruColors.muted
                )

                if (result.isTorExit != null) {
                    val torBadgeColor = if (result.isTorExit) meruColors.privateAccent else meruColors.warning
                    Text(
                        text = if (result.isTorExit) {
                            "Verified Tor Exit Node (check.torproject.org)"
                        } else {
                            "Warning: Egress IP was not recognized as a Tor exit node"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = torBadgeColor
                    )
                }

                if (result.routeSummary.isNotBlank()) {
                    Text(
                        text = "Route: ${result.routeSummary}",
                        style = MaterialTheme.typography.labelSmall,
                        color = meruColors.muted
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CustomProxyConfigCard(
    config: CustomProxyConfig,
    onSave: (CustomProxyConfig) -> Boolean
) {
    val meruColors = LocalMeruColors.current
    var scheme by remember(config.scheme) { mutableStateOf(config.scheme) }
    var host by remember(config.host) { mutableStateOf(config.host) }
    var portText by remember(config.port) { mutableStateOf(config.port.toString()) }
    var username by remember(config.username) { mutableStateOf(config.username) }
    var password by remember(config.password) { mutableStateOf(config.password) }
    var proxyDnsOverSocks5 by remember(config.proxyDnsOverSocks5) { mutableStateOf(config.proxyDnsOverSocks5) }
    var showPassword by remember { mutableStateOf(false) }
    var validationError by remember { mutableStateOf<String?>(null) }

    SettingsSectionCard(title = "Custom Proxy Configuration") {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = "Protocol",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CustomProxyScheme.entries.forEach { option ->
                    val selected = scheme == option
                    FilterChip(
                        selected = selected,
                        onClick = {
                            val prevDefault = scheme.defaultPort.toString()
                            scheme = option
                            if (portText.isBlank() || portText == prevDefault) {
                                portText = option.defaultPort.toString()
                            }
                        },
                        label = { Text(option.label, fontWeight = FontWeight.SemiBold) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = meruColors.accent.copy(alpha = 0.16f),
                            selectedLabelColor = meruColors.accent
                        ),
                        modifier = Modifier.testTag("custom_proxy_scheme_${option.name.lowercase()}")
                    )
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedTextField(
                    value = host,
                    onValueChange = {
                        host = it
                        validationError = null
                    },
                    singleLine = true,
                    label = { Text("Host / IP") },
                    placeholder = { Text("proxy.example.com") },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = meruColors.accent,
                        unfocusedBorderColor = meruColors.stroke,
                        focusedLabelColor = meruColors.accent
                    ),
                    modifier = Modifier
                        .weight(1.7f)
                        .testTag("custom_proxy_host_input")
                )
                OutlinedTextField(
                    value = portText,
                    onValueChange = { value ->
                        portText = value.filter { it.isDigit() }.take(5)
                        validationError = null
                    },
                    singleLine = true,
                    label = { Text("Port") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = meruColors.accent,
                        unfocusedBorderColor = meruColors.stroke,
                        focusedLabelColor = meruColors.accent
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("custom_proxy_port_input")
                )
            }

            OutlinedTextField(
                value = username,
                onValueChange = { username = it },
                singleLine = true,
                label = { Text("Username (optional)") },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = meruColors.accent,
                    unfocusedBorderColor = meruColors.stroke,
                    focusedLabelColor = meruColors.accent
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("custom_proxy_username_input")
            )

            OutlinedTextField(
                value = password,
                onValueChange = { password = it },
                singleLine = true,
                label = { Text("Password (optional)") },
                visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    IconButton(onClick = { showPassword = !showPassword }) {
                        Icon(
                            imageVector = if (showPassword) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                            contentDescription = if (showPassword) "Hide password" else "Show password"
                        )
                    }
                },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = meruColors.accent,
                    unfocusedBorderColor = meruColors.stroke,
                    focusedLabelColor = meruColors.accent
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("custom_proxy_password_input")
            )

            if (scheme == CustomProxyScheme.SOCKS5) {
                HorizontalDivider(color = meruColors.stroke)
                SettingSwitchRow(
                    title = "Proxy DNS over SOCKS5",
                    subtitle = "Resolve domain names remotely through the SOCKS5 server to prevent local DNS leaks",
                    checked = proxyDnsOverSocks5,
                    onCheckedChange = { proxyDnsOverSocks5 = it },
                    tag = "custom_proxy_dns_socks5_switch"
                )
            }

            if (validationError != null) {
                Text(
                    text = validationError.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = meruColors.danger
                )
            }

            Button(
                onClick = {
                    val port = portText.toIntOrNull()
                    if (host.trim().isEmpty() || host.any { it.isWhitespace() }) {
                        validationError = "Enter a valid proxy hostname or IP address"
                        return@Button
                    }
                    if (port == null || port !in 1..65535) {
                        validationError = "Port must be between 1 and 65535"
                        return@Button
                    }
                    val ok = onSave(
                        CustomProxyConfig(
                            scheme = scheme,
                            host = host.trim(),
                            port = port,
                            username = username.trim(),
                            password = password,
                            proxyDnsOverSocks5 = proxyDnsOverSocks5
                        )
                    )
                    if (!ok) {
                        validationError = "Could not apply proxy configuration"
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = meruColors.accent,
                    contentColor = meruColors.onAccent
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("custom_proxy_apply_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text("Save & Apply Proxy", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun TorBridgeConfigCard(
    torBridge: com.merubrowser.app.model.TorBridgeConfig,
    torStatus: TorDaemonStatus,
    onSavePort: (String, Int) -> Boolean,
    onRecheck: () -> Unit
) {
    val context = LocalContext.current
    val meruColors = LocalMeruColors.current
    var host by remember(torBridge.host) { mutableStateOf(torBridge.host) }
    var portText by remember(torBridge.port) { mutableStateOf(torBridge.port.toString()) }
    var errorText by remember { mutableStateOf<String?>(null) }

    SettingsSectionCard(title = "Tor SOCKS5 Bridge (Orbot)") {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            // Reachability Status Banner
            val bannerTint = when {
                torStatus.isChecking -> meruColors.accent
                torStatus.isReachable -> meruColors.accent
                else -> meruColors.warning
            }
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = bannerTint.copy(alpha = 0.11f),
                border = BorderStroke(1.dp, bannerTint.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tor_daemon_status_card")
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (torStatus.isChecking) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                color = bannerTint,
                                modifier = Modifier.size(18.dp)
                            )
                        } else {
                            Icon(
                                imageVector = if (torStatus.isReachable) {
                                    Icons.Rounded.CheckCircle
                                } else {
                                    Icons.Rounded.WarningAmber
                                },
                                contentDescription = null,
                                tint = bannerTint,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        Text(
                            text = when {
                                torStatus.isChecking -> "Checking ${torStatus.checkedHost}:${torStatus.checkedPort}…"
                                torStatus.isReachable -> "Tor SOCKS5 Bridge Ready"
                                else -> "Tor Daemon Not Detected"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = bannerTint
                        )
                    }

                    Text(
                        text = torStatus.detail.ifBlank {
                            "Probes local SOCKS5 port (${torBridge.host}:${torBridge.port}) provided by Orbot or a local Tor daemon."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = meruColors.muted
                    )

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (!torStatus.isReachable) {
                            Button(
                                onClick = {
                                    if (torStatus.isOrbotInstalled) {
                                        TorBridgeChecker.launchOrbot(context)
                                    } else {
                                        TorBridgeChecker.openInstallOrbot(context)
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = meruColors.privateAccent,
                                    contentColor = if (meruColors.isDark) Color(0xFF0F0D1A) else Color.White
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .testTag("tor_orbot_action_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.OpenInNew,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (torStatus.isOrbotInstalled) "Launch Orbot" else "Install Orbot",
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        OutlinedButton(
                            onClick = onRecheck,
                            enabled = !torStatus.isChecking,
                            border = BorderStroke(1.dp, meruColors.stroke),
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("tor_recheck_port_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = null,
                                tint = meruColors.accent,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Re-check Port",
                                color = meruColors.accent,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            // Editable Tor Bridge Host & Port
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedTextField(
                    value = host,
                    onValueChange = {
                        host = it
                        errorText = null
                    },
                    singleLine = true,
                    label = { Text("Bridge Host") },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = meruColors.privateAccent,
                        unfocusedBorderColor = meruColors.stroke,
                        focusedLabelColor = meruColors.privateAccent
                    ),
                    modifier = Modifier
                        .weight(1.5f)
                        .testTag("tor_bridge_host_input")
                )
                OutlinedTextField(
                    value = portText,
                    onValueChange = { value ->
                        portText = value.filter { it.isDigit() }.take(5)
                        errorText = null
                    },
                    singleLine = true,
                    label = { Text("SOCKS5 Port") },
                    placeholder = { Text("9050") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = meruColors.privateAccent,
                        unfocusedBorderColor = meruColors.stroke,
                        focusedLabelColor = meruColors.privateAccent
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("tor_bridge_port_input")
                )
            }

            if (errorText != null) {
                Text(
                    text = errorText.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = meruColors.danger
                )
            }

            OutlinedButton(
                onClick = {
                    val port = portText.toIntOrNull()
                    if (port == null || port !in 1..65535) {
                        errorText = "Enter a valid port (default: 9050)"
                        return@OutlinedButton
                    }
                    onSavePort(host.trim().ifBlank { "127.0.0.1" }, port)
                },
                border = BorderStroke(1.dp, meruColors.privateAccent.copy(alpha = 0.55f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("tor_save_bridge_button")
            ) {
                Text(
                    text = "Update Bridge & Probe Port",
                    color = meruColors.privateAccent,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Text(
                text = "DNS queries and .onion addresses are automatically routed remotely through Tor SOCKS5.",
                style = MaterialTheme.typography.bodySmall,
                color = meruColors.muted
            )
        }
    }
}

@Composable
private fun WireGuardConfigCard(
    profile: WireGuardProfile,
    runtimeState: WireGuardRuntimeState,
    chainedWithTor: Boolean,
    importError: String?,
    onImportFile: () -> Unit,
    onOpenPasteDialog: () -> Unit,
    onConnect: () -> Unit,
    onDisconnect: () -> Unit,
    onClearProfile: () -> Unit
) {
    val meruColors = LocalMeruColors.current
    val cardTitle = if (chainedWithTor) {
        "Hop 1 · WireGuard VPN Tunnel"
    } else {
        "WireGuard VPN Tunnel"
    }

    SettingsSectionCard(title = cardTitle) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (profile.isConfigured) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = meruColors.bgElevated,
                    border = BorderStroke(
                        1.dp,
                        if (runtimeState.isRunning) meruColors.accent.copy(alpha = 0.55f) else meruColors.stroke
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.VpnKey,
                                    contentDescription = null,
                                    tint = meruColors.accent,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = profile.name.ifBlank { "WireGuard Profile" },
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(
                                onClick = onClearProfile,
                                modifier = Modifier.testTag("wg_clear_profile_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.DeleteOutline,
                                    contentDescription = "Remove WireGuard profile",
                                    tint = meruColors.danger,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        Text(
                            text = "Endpoint: ${profile.endpoint}",
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = FontFamily.Monospace,
                            color = meruColors.muted
                        )
                        Text(
                            text = "Address: ${profile.addresses.joinToString(", ")}",
                            style = MaterialTheme.typography.bodySmall,
                            color = meruColors.muted
                        )
                        if (profile.dnsServers.isNotEmpty()) {
                            Text(
                                text = "DNS: ${profile.dnsServers.joinToString(", ")} · MTU ${profile.mtu}",
                                style = MaterialTheme.typography.bodySmall,
                                color = meruColors.muted
                            )
                        }
                    }
                }

                if (!runtimeState.lastError.isNullOrBlank()) {
                    Text(
                        text = runtimeState.lastError,
                        style = MaterialTheme.typography.bodySmall,
                        color = meruColors.danger
                    )
                }

                if (runtimeState.isRunning) {
                    Button(
                        onClick = onDisconnect,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = meruColors.danger,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("wg_disconnect_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PowerSettingsNew,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Disconnect WireGuard Tunnel", fontWeight = FontWeight.SemiBold)
                    }
                } else {
                    Button(
                        onClick = onConnect,
                        enabled = !runtimeState.isConnecting,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = meruColors.accent,
                            contentColor = meruColors.onAccent
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("wg_connect_button")
                    ) {
                        if (runtimeState.isConnecting) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                color = meruColors.onAccent,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("Connecting WireGuard…", fontWeight = FontWeight.SemiBold)
                        } else {
                            Icon(
                                imageVector = Icons.Outlined.VpnLock,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (chainedWithTor) "Connect WireGuard + Tor" else "Connect WireGuard VPN",
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            } else {
                Text(
                    text = "Import a standard WireGuard .conf file or paste your [Interface] and [Peer] configuration to manage an encrypted tunnel through Android's VpnService.",
                    style = MaterialTheme.typography.bodySmall,
                    color = meruColors.muted
                )
            }

            if (!importError.isNullOrBlank()) {
                Text(
                    text = importError,
                    style = MaterialTheme.typography.bodySmall,
                    color = meruColors.danger,
                    modifier = Modifier.testTag("wg_import_error_text")
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedButton(
                    onClick = onImportFile,
                    border = BorderStroke(1.dp, meruColors.stroke),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("wg_import_conf_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.FileOpen,
                        contentDescription = null,
                        tint = meruColors.accent,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Import .conf",
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                OutlinedButton(
                    onClick = onOpenPasteDialog,
                    border = BorderStroke(1.dp, meruColors.stroke),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("wg_paste_conf_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ContentPaste,
                        contentDescription = null,
                        tint = meruColors.accent,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Paste Config",
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun WireGuardPasteDialog(
    initialText: String,
    initialName: String,
    onImport: (String, String) -> String?,
    onDismiss: () -> Unit
) {
    val meruColors = LocalMeruColors.current
    var name by remember { mutableStateOf(initialName) }
    var configText by remember { mutableStateOf(initialText) }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = meruColors.bgPanel,
        title = { Text("Paste WireGuard Config", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    singleLine = true,
                    label = { Text("Profile Name (optional)") },
                    placeholder = { Text("Home WireGuard") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("wg_paste_name_input")
                )
                OutlinedTextField(
                    value = configText,
                    onValueChange = {
                        configText = it
                        errorText = null
                    },
                    minLines = 7,
                    maxLines = 12,
                    label = { Text("WireGuard .conf Contents") },
                    placeholder = {
                        Text(
                            "[Interface]\nPrivateKey = ...\nAddress = 10.66.66.2/32\nDNS = 1.1.1.1\n\n[Peer]\nPublicKey = ...\nEndpoint = vpn.example.com:51820\nAllowedIPs = 0.0.0.0/0, ::/0"
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("wg_paste_config_input")
                )
                if (errorText != null) {
                    Text(
                        text = errorText.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = meruColors.danger
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val err = onImport(name, configText)
                    if (err != null) {
                        errorText = err
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = meruColors.accent,
                    contentColor = meruColors.onAccent
                ),
                modifier = Modifier.testTag("wg_paste_save_button")
            ) {
                Text("Validate & Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

private fun modeIcon(mode: ProxyConnectionMode): ImageVector {
    return when (mode) {
        ProxyConnectionMode.DIRECT -> Icons.Outlined.Router
        ProxyConnectionMode.CUSTOM_PROXY -> Icons.Outlined.Hub
        ProxyConnectionMode.TOR -> Icons.Outlined.Security
        ProxyConnectionMode.WIREGUARD -> Icons.Outlined.VpnLock
        ProxyConnectionMode.TOR_OVER_VPN -> Icons.Outlined.Layers
    }
}

private fun resolveHeaderStatus(
    proxyHub: ProxyHubConfig,
    torStatus: TorDaemonStatus,
    wgState: WireGuardRuntimeState,
    meruColors: com.merubrowser.app.ui.theme.MeruExtraColors
): Triple<String, String, Color> {
    return when (proxyHub.mode) {
        ProxyConnectionMode.DIRECT -> Triple(
            "Direct",
            "Standard system network routing · no proxy or VPN override active",
            meruColors.accent
        )

        ProxyConnectionMode.CUSTOM_PROXY -> {
            val cp = proxyHub.customProxy
            if (cp.isValid) {
                val dnsTag = if (cp.scheme == CustomProxyScheme.SOCKS5 && cp.proxyDnsOverSocks5) {
                    " · Remote SOCKS5 DNS"
                } else {
                    ""
                }
                Triple(
                    "Proxy Active",
                    "${cp.scheme.label} → ${cp.host}:${cp.port}$dnsTag",
                    meruColors.accent
                )
            } else {
                Triple(
                    "Proxy Incomplete",
                    "Configure proxy host and port below to route GeckoView traffic",
                    meruColors.warning
                )
            }
        }

        ProxyConnectionMode.TOR -> {
            val tor = proxyHub.torBridge
            when {
                torStatus.isChecking -> Triple(
                    "Checking Tor Bridge…",
                    "Probing ${tor.host}:${tor.port} for an active Tor SOCKS5 daemon",
                    meruColors.privateAccent
                )
                torStatus.isReachable -> Triple(
                    "Tor Connected",
                    "Routing GeckoView & DNS through Tor SOCKS5 (${tor.host}:${tor.port})",
                    meruColors.privateAccent
                )
                else -> Triple(
                    "Tor Waiting for Orbot",
                    "GeckoView configured for ${tor.host}:${tor.port}, but no local Tor daemon responded",
                    meruColors.warning
                )
            }
        }

        ProxyConnectionMode.WIREGUARD -> {
            when {
                wgState.isRunning -> Triple(
                    "WireGuard Active",
                    "${wgState.activeProfileName} · ${wgState.activeEndpoint}",
                    meruColors.accent
                )
                wgState.isConnecting -> Triple(
                    "Connecting WireGuard…",
                    "Establishing Android VpnService tunnel to ${proxyHub.wireGuardProfile.endpoint}",
                    meruColors.accent
                )
                else -> Triple(
                    "WireGuard Disconnected",
                    if (proxyHub.wireGuardProfile.isConfigured) {
                        "Profile ready (${proxyHub.wireGuardProfile.name}) — tap Connect below"
                    } else {
                        "Import or paste a WireGuard .conf profile below to connect"
                    },
                    meruColors.warning
                )
            }
        }

        ProxyConnectionMode.TOR_OVER_VPN -> {
            val wgReady = wgState.isRunning
            val torReady = torStatus.isReachable
            when {
                wgReady && torReady -> Triple(
                    "Tor over VPN",
                    "Two-hop active: WireGuard (${wgState.activeEndpoint}) → Tor (:${proxyHub.torBridge.port})",
                    meruColors.privateAccent
                )
                wgState.isConnecting -> Triple(
                    "Connecting Tor over VPN…",
                    "Bringing up WireGuard tunnel before chaining Tor SOCKS5",
                    meruColors.privateAccent
                )
                wgReady && !torReady -> Triple(
                    "VPN Up · Waiting for Tor",
                    "WireGuard tunnel is active — start Orbot on :${proxyHub.torBridge.port} to complete Hop 2",
                    meruColors.warning
                )
                !wgReady && torReady -> Triple(
                    "Tor Ready · Connect VPN",
                    "Tor bridge is reachable — connect WireGuard below to enable two-hop routing",
                    meruColors.warning
                )
                else -> Triple(
                    "Tor over VPN Setup",
                    "Configure & connect WireGuard (Hop 1) and start Orbot (Hop 2)",
                    meruColors.warning
                )
            }
        }
    }
}

private fun resolveDocumentDisplayName(context: android.content.Context, uri: Uri): String {
    return runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                cursor.getString(0)
            } else {
                null
            }
        }
    }.getOrNull().orEmpty()
}
