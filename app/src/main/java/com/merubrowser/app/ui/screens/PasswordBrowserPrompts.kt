package com.merubrowser.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.merubrowser.app.model.AutofillLoginCandidate
import com.merubrowser.app.model.PendingLoginPrompt
import com.merubrowser.app.passwords.BiometricAuthHelper
import com.merubrowser.app.ui.theme.JetBrainsMonoFontFamily
import com.merubrowser.app.ui.theme.LocalMeruColors
import com.merubrowser.app.ui.theme.MeruMotion

/**
 * Non-intrusive bottom bar/card shown directly above the browser toolbar (or IME)
 * for saving/updating credentials and selecting saved logins for autofill.
 */
@Composable
fun PasswordBrowserPromptBar(
    prompt: PendingLoginPrompt?,
    addBottomNavPadding: Boolean,
    onConfirmSave: (PendingLoginPrompt.SaveOrUpdate, String, String) -> Unit,
    onSelectAutofill: (PendingLoginPrompt.SelectAutofill, AutofillLoginCandidate) -> Unit,
    onDismiss: () -> Unit,
    onStatusMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showNoDeviceLockDialog by remember { mutableStateOf(false) }

    AnimatedVisibility(
        visible = prompt != null,
        enter = slideInVertically(
            animationSpec = MeruMotion.SpatialSpringIntOffset
        ) { it / 2 } + fadeIn(MeruMotion.enterTween()),
        exit = slideOutVertically(
            animationSpec = MeruMotion.exitTween()
        ) { it / 2 } + fadeOut(MeruMotion.exitTween()),
        modifier = modifier
            .fillMaxWidth()
            .then(if (addBottomNavPadding) Modifier.navigationBarsPadding() else Modifier)
            .imePadding()
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        when (val active = prompt) {
            is PendingLoginPrompt.SaveOrUpdate -> {
                SaveOrUpdateCredentialBar(
                    prompt = active,
                    onSave = { user, pass -> onConfirmSave(active, user, pass) },
                    onDismiss = onDismiss
                )
            }

            is PendingLoginPrompt.SelectAutofill -> {
                AutofillSelectorBar(
                    prompt = active,
                    onPickCandidate = { candidate ->
                        if (active.requireBiometric) {
                            BiometricAuthHelper.authenticate(
                                context = context,
                                title = "Autofill password",
                                subtitle = "Verify your identity to fill ${active.host}",
                                onSuccess = { onSelectAutofill(active, candidate) },
                                onError = { msg -> onStatusMessage(msg) },
                                onUnavailable = { showNoDeviceLockDialog = true }
                            )
                        } else {
                            onSelectAutofill(active, candidate)
                        }
                    },
                    onDismiss = onDismiss
                )
            }

            null -> Unit
        }
    }

    if (showNoDeviceLockDialog) {
        DeviceLockRequiredDialog(
            reason = "Set up a device PIN, pattern, password, or biometric lock in Android Settings to use biometric autofill confirmation.",
            onOpenSecuritySettings = {
                showNoDeviceLockDialog = false
                BiometricAuthHelper.openDeviceSecuritySettings(context)
            },
            onDismiss = { showNoDeviceLockDialog = false }
        )
    }
}

@Composable
private fun SaveOrUpdateCredentialBar(
    prompt: PendingLoginPrompt.SaveOrUpdate,
    onSave: (String, String) -> Unit,
    onDismiss: () -> Unit
) {
    val meruColors = LocalMeruColors.current
    var username by remember(prompt.id) { mutableStateOf(prompt.username) }
    var password by remember(prompt.id) { mutableStateOf(prompt.password) }
    var isEditing by remember(prompt.id) { mutableStateOf(false) }
    var passwordVisible by remember(prompt.id) { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = meruColors.bgElevated,
        border = BorderStroke(1.dp, meruColors.stroke),
        shadowElevation = 8.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("password_save_prompt_bar")
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(meruColors.accent.copy(alpha = 0.14f))
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Key,
                        contentDescription = null,
                        tint = meruColors.accent,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (prompt.isUpdate) "Update password?" else "Save password?",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = prompt.host,
                        style = MaterialTheme.typography.labelSmall,
                        color = meruColors.muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = { isEditing = !isEditing },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("password_save_toggle_edit")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Edit,
                        contentDescription = "Edit credentials before saving",
                        tint = if (isEditing) meruColors.accent else meruColors.muted,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("password_save_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Dismiss save prompt",
                        tint = meruColors.muted,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            if (isEditing) {
                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it },
                    label = { Text("Username") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("password_save_username_input")
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Password") },
                    singleLine = true,
                    visualTransformation = if (passwordVisible) {
                        VisualTransformation.None
                    } else {
                        PasswordVisualTransformation()
                    },
                    trailingIcon = {
                        IconButton(onClick = { passwordVisible = !passwordVisible }) {
                            Icon(
                                imageVector = if (passwordVisible) {
                                    Icons.Outlined.VisibilityOff
                                } else {
                                    Icons.Outlined.Visibility
                                },
                                contentDescription = if (passwordVisible) "Hide password" else "Show password"
                            )
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("password_save_password_input")
                )
            } else {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = meruColors.bgPanel,
                    border = BorderStroke(1.dp, meruColors.stroke),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                    ) {
                        Text(
                            text = username.ifBlank { "(No username)" },
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = "•".repeat(password.length.coerceIn(6, 14)),
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = meruColors.muted,
                            maxLines = 1
                        )
                    }
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    border = BorderStroke(1.dp, meruColors.stroke),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("password_save_not_now_button")
                ) {
                    Text("Not now", color = MaterialTheme.colorScheme.onSurface)
                }
                Button(
                    onClick = {
                        if (password.isNotBlank()) {
                            onSave(username.trim(), password)
                        }
                    },
                    enabled = password.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = meruColors.accent,
                        contentColor = meruColors.onAccent
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("password_save_confirm_button")
                ) {
                    Text(
                        text = if (prompt.isUpdate) "Update" else "Save",
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
private fun AutofillSelectorBar(
    prompt: PendingLoginPrompt.SelectAutofill,
    onPickCandidate: (AutofillLoginCandidate) -> Unit,
    onDismiss: () -> Unit
) {
    val meruColors = LocalMeruColors.current

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = meruColors.bgElevated,
        border = BorderStroke(1.dp, meruColors.stroke),
        shadowElevation = 8.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("password_autofill_selector_bar")
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = if (prompt.requireBiometric) Icons.Outlined.Fingerprint else Icons.Outlined.Key,
                    contentDescription = null,
                    tint = meruColors.accent,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Autofill · ${prompt.host}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (prompt.requireBiometric) {
                        Text(
                            text = "Biometric or PIN confirmation required",
                            style = MaterialTheme.typography.labelSmall,
                            color = meruColors.muted
                        )
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("password_autofill_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Dismiss autofill selector",
                        tint = meruColors.muted,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            HorizontalDivider(color = meruColors.stroke)

            Column(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 200.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                prompt.candidates.forEachIndexed { index, candidate ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = meruColors.bgPanel,
                        border = BorderStroke(1.dp, meruColors.stroke),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onPickCandidate(candidate) }
                            .testTag("password_autofill_candidate_$index")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(meruColors.accent.copy(alpha = 0.14f))
                            ) {
                                Text(
                                    text = candidate.username.ifBlank { candidate.title }.trim().ifBlank { "L" }.take(1).uppercase(),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = meruColors.accent
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = candidate.username.ifBlank { "Saved login" },
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "••••••••••",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = JetBrainsMonoFontFamily
                                    ),
                                    color = meruColors.muted
                                )
                            }
                            Icon(
                                imageVector = if (prompt.requireBiometric) {
                                    Icons.Outlined.Lock
                                } else {
                                    Icons.Outlined.Key
                                },
                                contentDescription = "Autofill login",
                                tint = meruColors.accent,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun DeviceLockRequiredDialog(
    reason: String,
    onOpenSecuritySettings: () -> Unit,
    onDismiss: () -> Unit
) {
    val meruColors = LocalMeruColors.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = meruColors.bgElevated,
        icon = {
            Icon(
                imageVector = Icons.Outlined.Lock,
                contentDescription = null,
                tint = meruColors.accent
            )
        },
        title = { Text("Device Lock Required") },
        text = {
            Text(
                text = reason,
                style = MaterialTheme.typography.bodyMedium,
                color = meruColors.muted
            )
        },
        confirmButton = {
            Button(
                onClick = onOpenSecuritySettings,
                colors = ButtonDefaults.buttonColors(
                    containerColor = meruColors.accent,
                    contentColor = meruColors.onAccent
                ),
                modifier = Modifier.testTag("device_lock_open_settings_button")
            ) {
                Text("Security Settings")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
