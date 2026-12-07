package com.merubrowser.app.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.GppBad
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.merubrowser.app.model.PageLoadError
import com.merubrowser.app.model.PendingSitePermission
import com.merubrowser.app.model.PendingWebPrompt
import com.merubrowser.app.model.SitePermissionKind
import com.merubrowser.app.model.WebChoiceMode
import com.merubrowser.app.model.WebDateTimeKind
import com.merubrowser.app.ui.theme.JetBrainsMonoFontFamily
import com.merubrowser.app.ui.theme.LocalMeruColors
import com.merubrowser.app.util.UrlResolver
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@Composable
fun WebPromptHost(
    prompt: PendingWebPrompt?,
    onClearPrompt: () -> Unit
) {
    if (prompt == null) return

    when (prompt) {
        is PendingWebPrompt.Alert -> WebAlertDialog(
            prompt = prompt,
            onConfirm = {
                onClearPrompt()
                prompt.onConfirm()
            },
            onDismiss = {
                onClearPrompt()
                prompt.onDismiss()
            }
        )

        is PendingWebPrompt.Confirm -> WebConfirmDialog(
            prompt = prompt,
            onDecision = { accepted ->
                onClearPrompt()
                prompt.onConfirm(accepted)
            },
            onDismiss = {
                onClearPrompt()
                prompt.onDismiss()
            }
        )

        is PendingWebPrompt.TextInput -> WebTextInputDialog(
            prompt = prompt,
            onConfirm = { value ->
                onClearPrompt()
                prompt.onConfirm(value)
            },
            onDismiss = {
                onClearPrompt()
                prompt.onDismiss()
            }
        )

        is PendingWebPrompt.HttpAuth -> WebHttpAuthDialog(
            prompt = prompt,
            onConfirm = { user, pass ->
                onClearPrompt()
                prompt.onConfirm(user, pass)
            },
            onDismiss = {
                onClearPrompt()
                prompt.onDismiss()
            }
        )

        is PendingWebPrompt.Choice -> WebChoiceSheet(
            prompt = prompt,
            onConfirmSingle = { id ->
                onClearPrompt()
                prompt.onConfirmSingle(id)
            },
            onConfirmMultiple = { ids ->
                onClearPrompt()
                prompt.onConfirmMultiple(ids)
            },
            onDismiss = {
                onClearPrompt()
                prompt.onDismiss()
            }
        )

        is PendingWebPrompt.DateTime -> WebDateTimeDialog(
            prompt = prompt,
            onConfirm = { formatted ->
                onClearPrompt()
                prompt.onConfirm(formatted)
            },
            onDismiss = {
                onClearPrompt()
                prompt.onDismiss()
            }
        )

        is PendingWebPrompt.FileUpload -> WebFileUploadLauncher(
            prompt = prompt,
            onConfirmUris = { uris ->
                onClearPrompt()
                prompt.onConfirmUris(uris)
            },
            onDismiss = {
                onClearPrompt()
                prompt.onDismiss()
            }
        )

        is PendingWebPrompt.ColorPicker -> WebColorPickerDialog(
            prompt = prompt,
            onConfirm = { hex ->
                onClearPrompt()
                prompt.onConfirm(hex)
            },
            onDismiss = {
                onClearPrompt()
                prompt.onDismiss()
            }
        )

        is PendingWebPrompt.Popup -> WebPopupPromptDialog(
            prompt = prompt,
            onDecision = { allowed ->
                onClearPrompt()
                prompt.onConfirm(allowed)
            },
            onDismiss = {
                onClearPrompt()
                prompt.onDismiss()
            }
        )
    }
}

@Composable
private fun WebAlertDialog(
    prompt: PendingWebPrompt.Alert,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val meruColors = LocalMeruColors.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = meruColors.bgElevated,
        title = {
            Text(
                text = prompt.title.ifBlank { prompt.host.ifBlank { "Page says" } },
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        },
        text = {
            Text(
                text = prompt.message,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.verticalScroll(rememberScrollState())
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                modifier = Modifier.testTag("web_alert_ok_button")
            ) {
                Text("OK")
            }
        }
    )
}

@Composable
private fun WebConfirmDialog(
    prompt: PendingWebPrompt.Confirm,
    onDecision: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val meruColors = LocalMeruColors.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = meruColors.bgElevated,
        title = {
            Text(
                text = prompt.title.ifBlank { prompt.host.ifBlank { "Confirm action" } },
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        },
        text = {
            Text(
                text = prompt.message,
                color = meruColors.muted,
                modifier = Modifier.verticalScroll(rememberScrollState())
            )
        },
        confirmButton = {
            Button(
                onClick = { onDecision(true) },
                modifier = Modifier.testTag("web_confirm_positive_button")
            ) {
                Text(prompt.positiveLabel)
            }
        },
        dismissButton = {
            TextButton(
                onClick = { onDecision(false) },
                modifier = Modifier.testTag("web_confirm_negative_button")
            ) {
                Text(prompt.negativeLabel)
            }
        }
    )
}

@Composable
private fun WebTextInputDialog(
    prompt: PendingWebPrompt.TextInput,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val meruColors = LocalMeruColors.current
    var input by remember(prompt) { mutableStateOf(prompt.defaultValue) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = meruColors.bgElevated,
        title = {
            Text(
                text = prompt.title.ifBlank { prompt.host.ifBlank { "Page prompt" } },
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (prompt.message.isNotBlank()) {
                    Text(prompt.message, color = meruColors.muted)
                }
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("web_prompt_text_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(input) },
                modifier = Modifier.testTag("web_prompt_ok_button")
            ) {
                Text("OK")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun WebHttpAuthDialog(
    prompt: PendingWebPrompt.HttpAuth,
    onConfirm: (String, String) -> Unit,
    onDismiss: () -> Unit
) {
    val meruColors = LocalMeruColors.current
    var username by remember(prompt) { mutableStateOf(prompt.defaultUsername) }
    var password by remember(prompt) { mutableStateOf(prompt.defaultPassword) }
    var showPassword by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = meruColors.bgElevated,
        icon = {
            Icon(
                imageVector = Icons.Rounded.Lock,
                contentDescription = null,
                tint = meruColors.accent
            )
        },
        title = {
            Text(
                text = prompt.title.ifBlank { "Sign in required" },
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = prompt.message.ifBlank {
                        "Sign in to ${prompt.host.ifBlank { "this site" }}"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = meruColors.muted
                )
                if (!prompt.onlyPassword) {
                    OutlinedTextField(
                        value = username,
                        onValueChange = { username = it },
                        label = { Text("Username") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("http_auth_username_input")
                    )
                }
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Password") },
                    singleLine = true,
                    visualTransformation = if (showPassword) {
                        VisualTransformation.None
                    } else {
                        PasswordVisualTransformation()
                    },
                    trailingIcon = {
                        IconButton(onClick = { showPassword = !showPassword }) {
                            Icon(
                                imageVector = if (showPassword) {
                                    Icons.Outlined.VisibilityOff
                                } else {
                                    Icons.Outlined.Visibility
                                },
                                contentDescription = if (showPassword) "Hide password" else "Show password"
                            )
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("http_auth_password_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(username, password) },
                modifier = Modifier.testTag("http_auth_submit_button")
            ) {
                Text("Sign in")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WebChoiceSheet(
    prompt: PendingWebPrompt.Choice,
    onConfirmSingle: (String) -> Unit,
    onConfirmMultiple: (List<String>) -> Unit,
    onDismiss: () -> Unit
) {
    val meruColors = LocalMeruColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedIds by remember(prompt) {
        mutableStateOf(
            prompt.items.filter { it.selected && !it.disabled && !it.isGroupHeader }.map { it.id }.toSet()
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = meruColors.bgPanel,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 6.dp)
                .testTag("web_choice_sheet")
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 4.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = prompt.title.ifBlank {
                            if (prompt.mode == WebChoiceMode.MULTIPLE) "Select options" else "Choose an option"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (prompt.message.isNotBlank()) {
                        Text(
                            text = prompt.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = meruColors.muted
                        )
                    }
                }
                if (prompt.mode == WebChoiceMode.MULTIPLE) {
                    Button(
                        onClick = { onConfirmMultiple(selectedIds.toList()) },
                        modifier = Modifier.testTag("web_choice_done_button")
                    ) {
                        Text("Done")
                    }
                }
            }

            Spacer(Modifier.height(6.dp))
            HorizontalDivider(color = meruColors.stroke)

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp)
            ) {
                items(
                    items = prompt.items,
                    key = { "${it.id}_${it.separator}_${it.isGroupHeader}_${it.label}" },
                    contentType = {
                        when {
                            it.separator -> "separator"
                            it.isGroupHeader -> "group_header"
                            else -> "choice_option"
                        }
                    }
                ) { item ->
                    when {
                        item.separator -> {
                            HorizontalDivider(
                                color = meruColors.stroke,
                                modifier = Modifier.padding(vertical = 4.dp)
                            )
                        }

                        item.isGroupHeader -> {
                            Text(
                                text = item.label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = meruColors.accent,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp, vertical = 10.dp)
                            )
                        }

                        else -> {
                            val isSelected = item.id in selectedIds
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable(enabled = !item.disabled) {
                                        if (prompt.mode == WebChoiceMode.MULTIPLE) {
                                            selectedIds = if (isSelected) {
                                                selectedIds - item.id
                                            } else {
                                                selectedIds + item.id
                                            }
                                        } else {
                                            onConfirmSingle(item.id)
                                        }
                                    }
                                    .padding(
                                        start = if (item.indented) 22.dp else 8.dp,
                                        end = 8.dp,
                                        top = 6.dp,
                                        bottom = 6.dp
                                    )
                            ) {
                                if (prompt.mode == WebChoiceMode.MULTIPLE) {
                                    Checkbox(
                                        checked = isSelected,
                                        enabled = !item.disabled,
                                        onCheckedChange = { checked ->
                                            selectedIds = if (checked) {
                                                selectedIds + item.id
                                            } else {
                                                selectedIds - item.id
                                            }
                                        },
                                        colors = CheckboxDefaults.colors(
                                            checkedColor = meruColors.accent,
                                            checkmarkColor = meruColors.onAccent,
                                            uncheckedColor = meruColors.muted
                                        )
                                    )
                                } else if (prompt.mode == WebChoiceMode.SINGLE) {
                                    RadioButton(
                                        selected = isSelected,
                                        enabled = !item.disabled,
                                        onClick = { onConfirmSingle(item.id) },
                                        colors = RadioButtonDefaults.colors(
                                            selectedColor = meruColors.accent,
                                            unselectedColor = meruColors.muted
                                        )
                                    )
                                }
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = item.label,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = when {
                                        item.disabled -> meruColors.muted.copy(alpha = 0.45f)
                                        isSelected -> meruColors.accent
                                        else -> MaterialTheme.colorScheme.onSurface
                                    },
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                    modifier = Modifier.weight(1f)
                                )
                                if (prompt.mode == WebChoiceMode.MENU && isSelected) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = meruColors.accent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WebDateTimeDialog(
    prompt: PendingWebPrompt.DateTime,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val meruColors = LocalMeruColors.current
    val initialCal = remember(prompt.defaultValue, prompt.kind) {
        parseWebDateTime(prompt.defaultValue, prompt.kind)
    }
    val initialUtcMillis = remember(initialCal) {
        Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(
                initialCal.get(Calendar.YEAR),
                initialCal.get(Calendar.MONTH),
                initialCal.get(Calendar.DAY_OF_MONTH)
            )
        }.timeInMillis
    }

    val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialUtcMillis)
    val timePickerState = rememberTimePickerState(
        initialHour = initialCal.get(Calendar.HOUR_OF_DAY),
        initialMinute = initialCal.get(Calendar.MINUTE),
        is24Hour = true
    )

    var activeTab by remember(prompt) {
        mutableIntStateOf(if (prompt.kind == WebDateTimeKind.TIME) 1 else 0)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = meruColors.bgElevated,
            border = BorderStroke(1.dp, meruColors.stroke),
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = 420.dp)
                .testTag("web_datetime_dialog")
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 12.dp)
            ) {
                if (prompt.kind == WebDateTimeKind.DATETIME_LOCAL) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp)
                    ) {
                        listOf("Date", "Time").forEachIndexed { idx, label ->
                            val selected = activeTab == idx
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = if (selected) meruColors.accent.copy(alpha = 0.16f) else meruColors.bgDeep,
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) meruColors.accent else meruColors.stroke
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(999.dp))
                                    .clickable { activeTab = idx }
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                    color = if (selected) meruColors.accent else meruColors.muted,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(vertical = 10.dp)
                                )
                            }
                        }
                    }
                }

                if (activeTab == 0 && prompt.kind != WebDateTimeKind.TIME) {
                    DatePicker(state = datePickerState)
                } else {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        TimePicker(state = timePickerState)
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                ) {
                    TextButton(onClick = { onConfirm("") }) {
                        Text("Clear", color = meruColors.muted)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = onDismiss) {
                            Text("Cancel")
                        }
                        Button(
                            onClick = {
                                val selectedMillis = datePickerState.selectedDateMillis ?: initialUtcMillis
                                val formatted = formatWebDateTime(
                                    kind = prompt.kind,
                                    utcDateMillis = selectedMillis,
                                    hour = timePickerState.hour,
                                    minute = timePickerState.minute
                                )
                                onConfirm(formatted)
                            },
                            modifier = Modifier.testTag("web_datetime_confirm_button")
                        ) {
                            Text("Set")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WebFileUploadLauncher(
    prompt: PendingWebPrompt.FileUpload,
    onConfirmUris: (List<Uri>) -> Unit,
    onDismiss: () -> Unit
) {
    val normalizedMimes = remember(prompt.mimeTypes) {
        val cleaned = prompt.mimeTypes
            .map { it.trim() }
            .filter { it.isNotEmpty() && it.contains("/") }
        if (cleaned.isEmpty()) arrayOf("*/*") else cleaned.toTypedArray()
    }

    val singleLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onConfirmUris(listOf(uri)) else onDismiss()
    }

    val multiLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) onConfirmUris(uris) else onDismiss()
    }

    LaunchedEffect(prompt) {
        runCatching {
            if (prompt.allowMultiple) {
                multiLauncher.launch(normalizedMimes)
            } else {
                singleLauncher.launch(normalizedMimes)
            }
        }.onFailure {
            onDismiss()
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WebColorPickerDialog(
    prompt: PendingWebPrompt.ColorPicker,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val meruColors = LocalMeruColors.current
    val presets = remember {
        listOf(
            "#000000", "#FFFFFF", "#EF4444", "#F97316", "#EAB308",
            "#22C55E", "#2DD4A0", "#06B6D4", "#3B82F6", "#6366F1",
            "#9B8AFB", "#EC4899", "#64748B", "#1E293B"
        )
    }
    var hexValue by remember(prompt) {
        mutableStateOf(prompt.defaultHex.ifBlank { "#2DD4A0" }.uppercase(Locale.US))
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = meruColors.bgElevated,
        title = { Text(prompt.title.ifBlank { "Pick a color" }) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    presets.forEach { swatchHex ->
                        val swatchColor = runCatching {
                            Color(android.graphics.Color.parseColor(swatchHex))
                        }.getOrDefault(meruColors.accent)
                        val isSelected = hexValue.equals(swatchHex, ignoreCase = true)
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(swatchColor)
                                .border(
                                    width = if (isSelected) 3.dp else 1.dp,
                                    color = if (isSelected) meruColors.accent else meruColors.stroke,
                                    shape = CircleShape
                                )
                                .clickable { hexValue = swatchHex }
                        )
                    }
                }
                OutlinedTextField(
                    value = hexValue,
                    onValueChange = { hexValue = it.take(7) },
                    label = { Text("Hex color (#RRGGBB)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val clean = if (Regex("^#[0-9A-Fa-f]{6}$").matches(hexValue.trim())) {
                        hexValue.trim().lowercase(Locale.US)
                    } else {
                        prompt.defaultHex.ifBlank { "#000000" }
                    }
                    onConfirm(clean)
                }
            ) {
                Text("Select")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun WebPopupPromptDialog(
    prompt: PendingWebPrompt.Popup,
    onDecision: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val meruColors = LocalMeruColors.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = meruColors.bgElevated,
        icon = {
            Icon(
                imageVector = Icons.Outlined.OpenInNew,
                contentDescription = null,
                tint = meruColors.accent
            )
        },
        title = { Text("Allow popup window?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "${prompt.host.ifBlank { "This website" }} wants to open a popup window (common for sign-in or checkout).",
                    color = meruColors.muted
                )
                if (prompt.targetUri.isNotBlank()) {
                    Text(
                        text = prompt.targetUri,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onDecision(true) },
                modifier = Modifier.testTag("web_popup_allow_button")
            ) {
                Text("Allow")
            }
        },
        dismissButton = {
            TextButton(
                onClick = { onDecision(false) },
                modifier = Modifier.testTag("web_popup_block_button")
            ) {
                Text("Block")
            }
        }
    )
}

@Composable
fun SitePermissionDialog(
    permission: PendingSitePermission,
    isPrivate: Boolean,
    onApprove: () -> Unit,
    onDeny: () -> Unit
) {
    val meruColors = LocalMeruColors.current
    val accent = if (isPrivate) meruColors.privateAccent else meruColors.accent
    val icon = when (permission.kind) {
        SitePermissionKind.LOCATION -> Icons.Outlined.LocationOn
        SitePermissionKind.CAMERA, SitePermissionKind.CAMERA_AND_MIC -> Icons.Outlined.Videocam
        SitePermissionKind.MICROPHONE -> Icons.Outlined.Mic
        SitePermissionKind.NOTIFICATIONS -> Icons.Outlined.Notifications
        SitePermissionKind.STORAGE -> Icons.Outlined.Storage
        SitePermissionKind.OTHER -> Icons.Rounded.Security
    }

    AlertDialog(
        onDismissRequest = onDeny,
        containerColor = meruColors.bgElevated,
        icon = {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.16f))
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(24.dp)
                )
            }
        },
        title = {
            Text(
                text = "Allow ${permission.permissionLabel}?",
                textAlign = TextAlign.Center
            )
        },
        text = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = meruColors.bgDeep,
                    border = BorderStroke(1.dp, meruColors.stroke)
                ) {
                    Text(
                        text = permission.host,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                    )
                }
                Text(
                    text = "This site wants to access ${permission.permissionLabel}. You can revoke site permissions anytime.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = meruColors.muted,
                    textAlign = TextAlign.Center
                )
            }
        },
        confirmButton = {
            val onPrimaryColor = if (isPrivate) {
                if (meruColors.isDark) Color(0xFF0F0D1A) else Color.White
            } else {
                meruColors.onAccent
            }
            Button(
                onClick = onApprove,
                colors = ButtonDefaults.buttonColors(
                    containerColor = accent,
                    contentColor = onPrimaryColor
                ),
                modifier = Modifier.testTag("site_permission_allow_button")
            ) {
                Text("Allow", fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDeny,
                modifier = Modifier.testTag("site_permission_block_button")
            ) {
                Text("Block", color = meruColors.muted)
            }
        }
    )
}

@Composable
fun BrowserErrorPage(
    error: PageLoadError,
    canGoBack: Boolean,
    isPrivate: Boolean,
    onRetry: () -> Unit,
    onGoBack: () -> Unit,
    onGoHome: () -> Unit,
    modifier: Modifier = Modifier
) {
    val meruColors = LocalMeruColors.current
    val accent = if (isPrivate) meruColors.privateAccent else meruColors.accent
    val badgeTint = if (error.isSecurityError) meruColors.danger else accent
    val icon = when {
        error.isSecurityError -> Icons.Rounded.GppBad
        error.isOffline -> Icons.Rounded.WifiOff
        else -> Icons.Rounded.CloudOff
    }
    val host = remember(error.uri) { UrlResolver.hostFromUrl(error.uri).ifBlank { error.uri } }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxSize()
            .background(meruColors.bgDeep)
            .padding(horizontal = 24.dp, vertical = 20.dp)
            .testTag("browser_error_page")
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = meruColors.bgPanel,
            border = BorderStroke(1.dp, meruColors.stroke),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 420.dp)
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(horizontal = 22.dp, vertical = 26.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(62.dp)
                        .clip(CircleShape)
                        .background(badgeTint.copy(alpha = 0.14f))
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = badgeTint,
                        modifier = Modifier.size(30.dp)
                    )
                }

                Text(
                    text = error.title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )

                if (host.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = meruColors.bgElevated,
                        border = BorderStroke(1.dp, meruColors.stroke)
                    ) {
                        Text(
                            text = host,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                        )
                    }
                }

                Text(
                    text = error.message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = meruColors.muted,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = error.errorCodeLabel,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 11.sp,
                    color = meruColors.muted.copy(alpha = 0.85f),
                    textAlign = TextAlign.Center
                )

                Spacer(Modifier.height(4.dp))

                val onPrimaryColor = if (isPrivate) {
                    if (meruColors.isDark) Color(0xFF0F0D1A) else Color.White
                } else {
                    meruColors.onAccent
                }
                Button(
                    onClick = onRetry,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accent,
                        contentColor = onPrimaryColor
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("error_page_retry_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Try Again", fontWeight = FontWeight.SemiBold)
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (canGoBack) {
                        OutlinedButton(
                            onClick = onGoBack,
                            border = BorderStroke(1.dp, meruColors.stroke),
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("error_page_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Back")
                        }
                    }
                    OutlinedButton(
                        onClick = onGoHome,
                        border = BorderStroke(1.dp, meruColors.stroke),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("error_page_home_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Home,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Home")
                    }
                }
            }
        }
    }
}

private fun parseWebDateTime(raw: String, kind: WebDateTimeKind): Calendar {
    val cal = Calendar.getInstance()
    val value = raw.trim()
    if (value.isEmpty()) return cal

    val patterns = when (kind) {
        WebDateTimeKind.DATE -> listOf("yyyy-MM-dd")
        WebDateTimeKind.MONTH -> listOf("yyyy-MM")
        WebDateTimeKind.WEEK -> listOf("yyyy-'W'ww")
        WebDateTimeKind.TIME -> listOf("HH:mm:ss", "HH:mm")
        WebDateTimeKind.DATETIME_LOCAL -> listOf("yyyy-MM-dd'T'HH:mm:ss", "yyyy-MM-dd'T'HH:mm")
    }
    for (pattern in patterns) {
        val parsed = runCatching {
            SimpleDateFormat(pattern, Locale.US).apply { isLenient = false }.parse(value)
        }.getOrNull()
        if (parsed != null) {
            cal.time = parsed
            return cal
        }
    }
    return cal
}

private fun formatWebDateTime(
    kind: WebDateTimeKind,
    utcDateMillis: Long,
    hour: Int,
    minute: Int
): String {
    val utcCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
        time = Date(utcDateMillis)
    }
    val year = utcCal.get(Calendar.YEAR)
    val month = utcCal.get(Calendar.MONTH) + 1
    val day = utcCal.get(Calendar.DAY_OF_MONTH)
    val week = utcCal.get(Calendar.WEEK_OF_YEAR)

    return when (kind) {
        WebDateTimeKind.DATE -> String.format(Locale.US, "%04d-%02d-%02d", year, month, day)
        WebDateTimeKind.MONTH -> String.format(Locale.US, "%04d-%02d", year, month)
        WebDateTimeKind.WEEK -> String.format(Locale.US, "%04d-W%02d", year, week)
        WebDateTimeKind.TIME -> String.format(Locale.US, "%02d:%02d", hour, minute)
        WebDateTimeKind.DATETIME_LOCAL ->
            String.format(Locale.US, "%04d-%02d-%02dT%02d:%02d", year, month, day, hour, minute)
    }
}
