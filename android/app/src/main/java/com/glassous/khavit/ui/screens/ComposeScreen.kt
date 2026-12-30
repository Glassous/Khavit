package com.glassous.khavit.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.glassous.glescompose.dialog.LiquidGlassAlertDialog
import com.glassous.glescompose.topbar.FixedPageTopBar
import com.glassous.glescompose.topbar.GlassTopBarIconButton
import com.glassous.glescompose.topbar.PageBackdropBox
import com.glassous.glescompose.topbar.pageTopBarTopPadding
import com.glassous.khavit.data.EmailAddress
import com.glassous.khavit.data.FileNodeRecord
import com.glassous.khavit.data.Identity
import com.glassous.khavit.ui.ComposeState
import com.glassous.khavit.ui.components.KhavitIcons
import com.glassous.khavit.util.Format
import java.time.Instant
import java.time.temporal.ChronoUnit

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ComposeScreen(
    compose: ComposeState,
    identities: List<Identity>,
    driveFiles: List<FileNodeRecord>,
    onLoadDriveFiles: () -> Unit,
    onSelectIdentity: (Identity) -> Unit,
    onAddDriveAttachment: (FileNodeRecord) -> Unit,
    onSetSendAt: (String?) -> Unit,
    onUpdate: ((ComposeState) -> ComposeState) -> Unit,
    onPickAttachments: (List<Uri>) -> Unit,
    onRemoveAttachment: (String) -> Unit,
    onSend: () -> Unit,
    onClose: () -> Unit,
) {
    BackHandler(onBack = onClose)

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris ->
        if (uris.isNotEmpty()) onPickAttachments(uris)
    }

    var showDrivePicker by remember { mutableStateOf(false) }
    var showScheduleDialog by remember { mutableStateOf(false) }
    var showIdentityDialog by remember { mutableStateOf(false) }

    val statusText = when (compose.autoSaveState) {
        "saving" -> "保存草稿中…"
        "saved" -> "草稿已保存"
        "error" -> "草稿保存失败"
        else -> ""
    }

    PageBackdropBox(
        topBar = {
            FixedPageTopBar(
                title = compose.mode.title,
                onBack = onClose,
                backIcon = Icons.Rounded.Close,
                actions = {
                    GlassTopBarIconButton(
                        onClick = {
                            if (!compose.uploading && !compose.sending) {
                                onLoadDriveFiles()
                                showDrivePicker = true
                            }
                        },
                    ) {
                        Icon(KhavitIcons.Drive, contentDescription = "从网盘添加", modifier = Modifier.size(20.dp))
                    }
                    GlassTopBarIconButton(
                        onClick = { if (!compose.sending) showScheduleDialog = true },
                    ) {
                        Icon(
                            KhavitIcons.Schedule,
                            contentDescription = "定时发送",
                            tint = if (!compose.sendAt.isNullOrBlank()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    GlassTopBarIconButton(
                        onClick = { if (!compose.uploading && !compose.sending) filePicker.launch(arrayOf("*/*")) },
                    ) {
                        if (compose.uploading) {
                            LoadingIndicator(modifier = Modifier.size(20.dp))
                        } else {
                            Icon(KhavitIcons.AttachFile, contentDescription = "添加附件", modifier = Modifier.size(20.dp))
                        }
                    }
                    GlassTopBarIconButton(
                        onClick = { if (compose.canSend && !compose.sending && !compose.uploading) onSend() },
                    ) {
                        if (compose.sending) {
                            LoadingIndicator(modifier = Modifier.size(20.dp))
                        } else {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Send,
                                contentDescription = "发送",
                                tint = if (compose.canSend) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                },
            )
        },
    ) {
        val topPad = pageTopBarTopPadding()
        Column(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, top = topPad, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                val fromText = compose.from?.let { "发件人：${Format.formatAddress(it)}" } ?: "未选择发信身份"
                Text(
                    text = fromText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = if (identities.size > 1) Modifier.clickable { showIdentityDialog = true } else Modifier,
                )
                if (statusText.isNotBlank()) {
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }

            if (!compose.sendAt.isNullOrBlank()) {
                AssistChip(
                    onClick = { onSetSendAt(null) },
                    leadingIcon = { Icon(KhavitIcons.Schedule, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("定时发送：${compose.sendAt}（点击取消）") },
                )
            }

            RecipientField(
                label = "收件人",
                recipients = compose.to,
                onAdd = { addr -> onUpdate { it.copy(to = it.to + addr) } },
                onRemove = { addr -> onUpdate { it.copy(to = it.to.filterNot { r -> r.email == addr.email }) } },
                trailingAction = {
                    IconButton(
                        onClick = { onUpdate { it.copy(showCc = !it.showCc) } },
                        modifier = Modifier.size(32.dp),
                    ) {
                        Icon(
                            imageVector = if (compose.showCc) KhavitIcons.ExpandLess else KhavitIcons.ExpandMore,
                            contentDescription = "抄送/密送",
                        )
                    }
                },
            )

            AnimatedVisibility(visible = compose.showCc) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    RecipientField(
                        label = "抄送",
                        recipients = compose.cc,
                        onAdd = { addr -> onUpdate { it.copy(cc = it.cc + addr) } },
                        onRemove = { addr -> onUpdate { it.copy(cc = it.cc.filterNot { r -> r.email == addr.email }) } },
                    )
                    RecipientField(
                        label = "密送",
                        recipients = compose.bcc,
                        onAdd = { addr -> onUpdate { it.copy(bcc = it.bcc + addr) } },
                        onRemove = { addr -> onUpdate { it.copy(bcc = it.bcc.filterNot { r -> r.email == addr.email }) } },
                    )
                }
            }

            OutlinedTextField(
                value = compose.subject,
                onValueChange = { v -> onUpdate { it.copy(subject = v) } },
                label = { Text("主题") },
                singleLine = true,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.fillMaxWidth(),
            )

            if (compose.attachments.isNotEmpty()) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        compose.attachments.forEach { att ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Icon(
                                    imageVector = KhavitIcons.AttachFile,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "${att.name} (${Format.formatBytes(att.size)})",
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                IconButton(
                                    onClick = { onRemoveAttachment(att.blobId) },
                                    modifier = Modifier.size(28.dp),
                                ) {
                                    Icon(Icons.Rounded.Close, contentDescription = "移除", modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            OutlinedTextField(
                value = compose.text,
                onValueChange = { v -> onUpdate { it.copy(text = v) } },
                placeholder = { Text("写点什么…") },
                shape = MaterialTheme.shapes.small,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 260.dp),
            )

            Spacer(Modifier.height(16.dp))
        }
    }

    if (showDrivePicker) {
        LiquidGlassAlertDialog(
            onDismissRequest = { showDrivePicker = false },
            title = { Text("从网盘选择附件", fontWeight = FontWeight.SemiBold) },
            text = {
                if (driveFiles.isEmpty()) {
                    Text("网盘中暂无可选文件。")
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        driveFiles.take(12).forEach { file ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onAddDriveAttachment(file)
                                        showDrivePicker = false
                                    }
                                    .padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(KhavitIcons.AttachFile, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(file.name, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(Format.formatBytes(file.size), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showDrivePicker = false }) { Text("关闭") }
            },
        )
    }

    if (showScheduleDialog) {
        val now = remember { Instant.now() }
        val presets = listOf(
            "1 小时后" to now.plus(1, ChronoUnit.HOURS).truncatedTo(ChronoUnit.SECONDS).toString(),
            "3 小时后" to now.plus(3, ChronoUnit.HOURS).truncatedTo(ChronoUnit.SECONDS).toString(),
            "明天此时" to now.plus(1, ChronoUnit.DAYS).truncatedTo(ChronoUnit.SECONDS).toString(),
            "下周此时" to now.plus(7, ChronoUnit.DAYS).truncatedTo(ChronoUnit.SECONDS).toString(),
        )
        LiquidGlassAlertDialog(
            onDismissRequest = { showScheduleDialog = false },
            title = { Text("定时发送", fontWeight = FontWeight.SemiBold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    presets.forEach { (label, iso) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onSetSendAt(iso)
                                    showScheduleDialog = false
                                }
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(KhavitIcons.Schedule, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(10.dp))
                            Text(label, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onSetSendAt(null)
                    showScheduleDialog = false
                }) { Text("立即发送") }
            },
            dismissButton = {
                TextButton(onClick = { showScheduleDialog = false }) { Text("取消") }
            },
        )
    }

    if (showIdentityDialog) {
        LiquidGlassAlertDialog(
            onDismissRequest = { showIdentityDialog = false },
            title = { Text("选择发信身份", fontWeight = FontWeight.SemiBold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    identities.forEach { id ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onSelectIdentity(id)
                                    showIdentityDialog = false
                                }
                                .padding(vertical = 10.dp),
                        ) {
                            Text("${id.name} <${id.email}>", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showIdentityDialog = false }) { Text("取消") }
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RecipientField(
    label: String,
    recipients: List<EmailAddress>,
    onAdd: (EmailAddress) -> Unit,
    onRemove: (EmailAddress) -> Unit,
    trailingAction: (@Composable () -> Unit)? = null,
) {
    var input by remember { mutableStateOf("") }

    fun commit() {
        val candidate = input.trim().trimEnd(',', '，', ';', '；')
        if (candidate.contains("@")) {
            onAdd(EmailAddress(email = candidate))
            input = ""
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (recipients.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                recipients.forEach { addr ->
                    InputChip(
                        selected = false,
                        onClick = { onRemove(addr) },
                        label = {
                            Text(
                                text = addr.name?.ifBlank { addr.email } ?: addr.email,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        trailingIcon = {
                            Icon(Icons.Rounded.Close, contentDescription = "移除", modifier = Modifier.size(16.dp))
                        },
                    )
                }
            }
        }
        OutlinedTextField(
            value = input,
            onValueChange = { value ->
                if (value.endsWith(",") || value.endsWith("，") || value.endsWith(";") || value.endsWith("；") || value.endsWith("\n")) {
                    input = value
                    commit()
                } else {
                    input = value
                }
            },
            label = { Text(label) },
            placeholder = { Text("输入邮箱地址后回车添加") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Email,
                imeAction = ImeAction.Done,
            ),
            keyboardActions = KeyboardActions(onDone = { commit() }),
            trailingIcon = trailingAction,
            shape = MaterialTheme.shapes.small,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
