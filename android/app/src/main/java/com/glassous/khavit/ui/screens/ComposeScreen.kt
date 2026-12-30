package com.glassous.khavit.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import com.glassous.khavit.data.EmailAddress
import com.glassous.khavit.ui.ComposeState
import com.glassous.khavit.util.Format

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ComposeScreen(
    compose: ComposeState,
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

    val statusText = when (compose.autoSaveState) {
        "saving" -> "保存草稿中…"
        "saved" -> "草稿已保存"
        "error" -> "草稿保存失败"
        else -> ""
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                ),
                navigationIcon = {
                    IconButton(onClick = onClose) {
                        Icon(Icons.Rounded.Close, contentDescription = "关闭")
                    }
                },
                title = {
                    Column {
                        Text(
                            text = compose.mode.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        if (statusText.isNotBlank()) {
                            Text(
                                text = statusText,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                },
                actions = {
                    IconButton(
                        onClick = { filePicker.launch(arrayOf("*/*")) },
                        enabled = !compose.uploading && !compose.sending,
                    ) {
                        if (compose.uploading) {
                            CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                        } else {
                            Icon(Icons.Rounded.AttachFile, contentDescription = "添加附件")
                        }
                    }
                    IconButton(
                        onClick = onSend,
                        enabled = compose.canSend && !compose.sending && !compose.uploading,
                    ) {
                        if (compose.sending) {
                            CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                        } else {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Send,
                                contentDescription = "发送",
                                tint = if (compose.canSend) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                            )
                        }
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            compose.from?.let { from ->
                Text(
                    text = "发件人：${Format.formatAddress(from)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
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
                            imageVector = if (compose.showCc) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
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
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth(),
            )

            if (compose.attachments.isNotEmpty()) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(12.dp),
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
                                    imageVector = Icons.Rounded.AttachFile,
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
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 260.dp),
            )

            Spacer(Modifier.height(16.dp))
        }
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
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
