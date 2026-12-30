package com.glassous.khavit.ui.screens

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.glassous.glescompose.topbar.FixedPageTopBar
import com.glassous.glescompose.topbar.GlassTopBarIconButton
import com.glassous.glescompose.topbar.PageBackdropBox
import com.glassous.glescompose.topbar.pageTopBarTopPadding
import com.glassous.khavit.data.Attachment
import com.glassous.khavit.data.Email
import com.glassous.khavit.data.Mailbox
import com.glassous.khavit.data.ThemeMode
import com.glassous.khavit.ui.HtmlMailRenderer
import com.glassous.khavit.ui.MailState
import com.glassous.khavit.ui.components.AuthBadgeRow
import com.glassous.khavit.ui.components.ConfirmDialog
import com.glassous.khavit.ui.components.KhavitIcons
import com.glassous.khavit.ui.components.LabelTagsDialog
import com.glassous.khavit.ui.components.MoveFolderDialog
import com.glassous.khavit.ui.components.SenderAvatar
import com.glassous.khavit.ui.theme.KhavitColors
import com.glassous.khavit.util.AuthResultsParser
import com.glassous.khavit.util.Format

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MailReaderScreen(
    mail: MailState,
    mailboxes: List<Mailbox>,
    themeMode: ThemeMode,
    allowedImageSenders: List<String>,
    onBack: () -> Unit,
    onToggleStar: (Email) -> Unit,
    onMarkUnread: (Email) -> Unit,
    onArchive: (Email) -> Unit,
    onMove: (Email, Mailbox) -> Unit,
    onToggleTag: (Email, Mailbox) -> Unit,
    onExportEml: (Email) -> Unit,
    onDelete: (Email) -> Unit,
    onReply: (Email, Boolean) -> Unit,
    onForward: (Email) -> Unit,
    onAllowImagesOnce: (String) -> Unit,
    onAllowImagesDomain: (String) -> Unit,
    onDownloadAttachment: (Attachment) -> Unit,
    onImportIcs: (Attachment, String) -> Unit,
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val email = mail.selectedEmail
    var showMoveDialog by remember { mutableStateOf(false) }
    var showTagsDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    val currentMailbox = mailboxes.firstOrNull { it.id == mail.currentMailboxId }
    val isTrash = currentMailbox?.role?.equals("trash", ignoreCase = true) == true
    val isDark = when (themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    Box(modifier = Modifier.fillMaxSize()) {
        PageBackdropBox(
            topBar = {
                FixedPageTopBar(
                    title = "",
                    onBack = onBack,
                    backIcon = Icons.AutoMirrored.Rounded.ArrowBack,
                    actions = {
                        if (email != null) {
                            GlassTopBarIconButton(onClick = { onToggleStar(email) }) {
                                Icon(
                                    imageVector = if (email.isStarred) Icons.Rounded.Star else KhavitIcons.StarOutline,
                                    contentDescription = if (email.isStarred) "取消星标" else "加星标",
                                    tint = if (email.isStarred) KhavitColors.Gold else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            GlassTopBarIconButton(onClick = { onMarkUnread(email) }) {
                                Icon(KhavitIcons.MarkUnread, contentDescription = "标记为未读", modifier = Modifier.size(20.dp))
                            }
                            GlassTopBarIconButton(onClick = { showTagsDialog = true }) {
                                Icon(KhavitIcons.Label, contentDescription = "标签", modifier = Modifier.size(20.dp))
                            }
                            GlassTopBarIconButton(onClick = { showMoveDialog = true }) {
                                Icon(KhavitIcons.MoveToFolder, contentDescription = "移动", modifier = Modifier.size(20.dp))
                            }
                            GlassTopBarIconButton(onClick = { onExportEml(email) }) {
                                Icon(KhavitIcons.Download, contentDescription = "导出 EML", modifier = Modifier.size(20.dp))
                            }
                            GlassTopBarIconButton(onClick = { onArchive(email) }) {
                                Icon(KhavitIcons.Archive, contentDescription = "归档", modifier = Modifier.size(20.dp))
                            }
                            GlassTopBarIconButton(onClick = { showDeleteConfirm = true }) {
                                Icon(Icons.Rounded.Delete, contentDescription = "删除", modifier = Modifier.size(20.dp))
                            }
                        }
                    },
                )
            },
        ) {
            val topPad = pageTopBarTopPadding()
            when {
                mail.loadingEmail -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        LoadingIndicator()
                    }
                }
                email == null -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("无法加载邮件内容", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                else -> {
                    val senderDomain = remember(email.id) { Format.senderDomain(email.from) }
                    val remoteAllowed = email.id in mail.allowRemoteImagesOnceIds ||
                        (senderDomain.isNotBlank() && senderDomain in allowedImageSenders)
                    val authResults = remember(email.id, email.headerAuthResults, email.headerReceivedSpf) {
                        AuthResultsParser.parse(email)
                    }

                    val htmlPartId = email.htmlBody.firstOrNull()?.partId
                    val textPartId = email.textBody.firstOrNull()?.partId
                    val rawHtml = htmlPartId?.let { email.bodyValues[it]?.value }
                    val rawText = textPartId?.let { email.bodyValues[it]?.value }
                        ?: email.bodyValues.values.firstOrNull()?.value
                        ?: email.preview

                    val processed = remember(email.id, remoteAllowed, isDark) {
                        if (!rawHtml.isNullOrBlank()) {
                            HtmlMailRenderer.process(rawHtml, remoteAllowed, isDark)
                        } else {
                            HtmlMailRenderer.plainTextToHtml(rawText, isDark)
                        }
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(start = 12.dp, end = 12.dp, top = topPad, bottom = 108.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        // Header island card
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            shape = MaterialTheme.shapes.large,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text(
                                    text = email.subject?.ifBlank { "(无主题)" } ?: "(无主题)",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                if (authResults != null) {
                                    Spacer(Modifier.height(8.dp))
                                    AuthBadgeRow(authResults = authResults)
                                }
                                Spacer(Modifier.height(14.dp))
                                Row(verticalAlignment = Alignment.Top) {
                                    val senderName = Format.senderDisplayName(email.from)
                                    val senderEmail = email.from.firstOrNull()?.email ?: ""
                                    SenderAvatar(label = senderName, seed = senderEmail, size = 40.dp)
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = senderName,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                        if (senderEmail.isNotBlank()) {
                                            Text(
                                                text = senderEmail,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = "收件人：${email.to.joinToString("，") { it.name?.ifBlank { it.email } ?: it.email }}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        if (email.cc.isNotEmpty()) {
                                            Text(
                                                text = "抄送：${email.cc.joinToString("，") { it.name?.ifBlank { it.email } ?: it.email }}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        Text(
                                            text = Format.formatDetailTime(email.displayTime),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(top = 4.dp),
                                        )
                                    }
                                }
                            }
                        }

                        // Remote image blocking banner
                        if (processed.blockedRemoteImages) {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                shape = MaterialTheme.shapes.medium,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = KhavitIcons.ImageOff,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = "已拦截远程图片以保护隐私",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        TextButton(onClick = { onAllowImagesOnce(email.id) }) {
                                            Text("仅这次显示")
                                        }
                                        if (senderDomain.isNotBlank()) {
                                            TextButton(onClick = { onAllowImagesDomain(senderDomain) }) {
                                                Text("始终允许 @$senderDomain")
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Body island card (sandboxed WebView, JS disabled)
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            shape = MaterialTheme.shapes.large,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            MailHtmlWebView(
                                html = processed.html,
                                onLinkClick = { url ->
                                    runCatching {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                            )
                        }

                        // .ics Calendar invite quick-action cards
                        email.attachments.filter { it.isCalendarInvite }.forEach { invite ->
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                                shape = MaterialTheme.shapes.medium,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(KhavitIcons.Calendar, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = "会议邀请：${invite.name ?: "invite.ics"}",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(onClick = { onImportIcs(invite, "accepted") }) {
                                            Text("接受并加入日历")
                                        }
                                        FilledTonalButton(onClick = { onImportIcs(invite, "tentative") }) {
                                            Text("待定")
                                        }
                                    }
                                }
                            }
                        }

                        // Attachments island card
                        if (email.attachments.isNotEmpty()) {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                shape = MaterialTheme.shapes.large,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = KhavitIcons.AttachFile,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = "附件（${email.attachments.size}）",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                    }
                                    email.attachments.forEach { att ->
                                        val downloading = mail.downloadingBlobId == att.blobId
                                        Surface(
                                            color = MaterialTheme.colorScheme.surfaceContainer,
                                            shape = MaterialTheme.shapes.small,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(MaterialTheme.shapes.small)
                                                .clickable(enabled = !downloading) { onDownloadAttachment(att) },
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = att.name?.ifBlank { "未命名附件" } ?: "未命名附件",
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                    Text(
                                                        text = Format.formatBytes(att.size),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    )
                                                }
                                                if (downloading) {
                                                    LoadingIndicator(modifier = Modifier.size(22.dp))
                                                } else {
                                                    Icon(
                                                        imageVector = KhavitIcons.Download,
                                                        contentDescription = "下载",
                                                        tint = MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier.size(20.dp),
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // M3E HorizontalFloatingToolbar for quick Reply / Reply All / Forward
        if (email != null) {
            HorizontalFloatingToolbar(
                expanded = true,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 16.dp),
            ) {
                FilledTonalButton(onClick = { onReply(email, false) }) {
                    Icon(KhavitIcons.Reply, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("回复")
                }
                Spacer(Modifier.width(6.dp))
                FilledTonalButton(onClick = { onReply(email, true) }) {
                    Icon(KhavitIcons.ReplyAll, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("全回复")
                }
                Spacer(Modifier.width(6.dp))
                FilledTonalButton(onClick = { onForward(email) }) {
                    Icon(KhavitIcons.Forward, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("转发")
                }
            }
        }
    }

    if (showMoveDialog && email != null) {
        MoveFolderDialog(
            mailboxes = mailboxes,
            currentMailboxId = mail.currentMailboxId,
            onSelect = { target ->
                showMoveDialog = false
                onMove(email, target)
            },
            onDismiss = { showMoveDialog = false },
        )
    }

    if (showTagsDialog && email != null) {
        LabelTagsDialog(
            email = email,
            mailboxes = mailboxes,
            onToggle = { box -> onToggleTag(email, box) },
            onDismiss = { showTagsDialog = false },
        )
    }

    if (showDeleteConfirm && email != null) {
        ConfirmDialog(
            title = if (isTrash) "永久删除这封邮件？" else "删除这封邮件？",
            description = if (isTrash) "删除后无法恢复。" else "这封邮件会被移入回收站。",
            confirmLabel = if (isTrash) "永久删除" else "删除",
            destructive = true,
            onConfirm = {
                showDeleteConfirm = false
                onDelete(email)
            },
            onDismiss = { showDeleteConfirm = false },
        )
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun MailHtmlWebView(
    html: String,
    onLinkClick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            WebView(ctx).apply {
                setBackgroundColor(AndroidColor.TRANSPARENT)
                isVerticalScrollBarEnabled = false
                isHorizontalScrollBarEnabled = true
                settings.apply {
                    javaScriptEnabled = false
                    allowFileAccess = false
                    allowContentAccess = false
                    loadsImagesAutomatically = true
                    blockNetworkImage = false
                    setSupportZoom(true)
                    builtInZoomControls = true
                    displayZoomControls = false
                }
                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                        val url = request?.url?.toString() ?: return true
                        if (url.startsWith("http://") || url.startsWith("https://") || url.startsWith("mailto:")) {
                            onLinkClick(url)
                        }
                        return true
                    }
                }
            }
        },
        update = { webView ->
            webView.loadDataWithBaseURL(null, html, "text/html", "UTF-8", null)
        },
    )
}
