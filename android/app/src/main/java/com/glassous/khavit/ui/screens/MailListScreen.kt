package com.glassous.khavit.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.glassous.glescompose.dock.navigationDockInset
import com.glassous.glescompose.glass.LiquidGlassSegmentedControl
import com.glassous.glescompose.topbar.FixedPageTopBar
import com.glassous.glescompose.topbar.GlassTopBarIconButton
import com.glassous.glescompose.topbar.PageBackdropBox
import com.glassous.glescompose.topbar.pageTopBarTopPadding
import com.glassous.khavit.data.Email
import com.glassous.khavit.data.MailFilter
import com.glassous.khavit.data.Mailbox
import com.glassous.khavit.ui.AuthState
import com.glassous.khavit.ui.MailState
import com.glassous.khavit.ui.components.ConfirmDialog
import com.glassous.khavit.ui.components.KhavitIcons
import com.glassous.khavit.ui.components.MoveFolderDialog
import com.glassous.khavit.ui.components.SenderAvatar
import com.glassous.khavit.ui.components.mailboxIcon
import com.glassous.khavit.ui.theme.KhavitColors
import com.glassous.khavit.util.Format
import com.glassous.khavit.util.I18n

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MailListScreen(
    auth: AuthState,
    mail: MailState,
    compactDensity: Boolean,
    pushConnected: Boolean,
    onOpenDrawer: () -> Unit,
    onSetFilter: (MailFilter) -> Unit,
    onSearchTextChange: (String) -> Unit,
    onRunSearch: () -> Unit,
    onClearSearch: () -> Unit,
    onRefresh: () -> Unit,
    onLoadMore: () -> Unit,
    onOpenEmail: (String) -> Unit,
    onToggleStar: (Email) -> Unit,
    onToggleMultiSelect: (String) -> Unit,
    onSelectAll: () -> Unit,
    onClearMultiSelect: () -> Unit,
    onBulkRead: (Boolean) -> Unit,
    onBulkArchive: () -> Unit,
    onBulkDelete: () -> Unit,
    onBulkMove: (Mailbox) -> Unit,
) {
    var searchExpanded by remember { mutableStateOf(false) }
    var showMoveDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val currentMailbox = auth.mailboxes.firstOrNull { it.id == mail.currentMailboxId }
    val isTrash = currentMailbox?.role?.equals("trash", ignoreCase = true) == true
    val titleText = when {
        mail.isMultiSelect -> "已选 ${mail.multiSelectedIds.size} 封"
        mail.activeSearch.isNotBlank() -> "搜索：${mail.activeSearch}"
        else -> I18n.mailboxLabel(currentMailbox)
    }

    PageBackdropBox(
        topBar = {
            FixedPageTopBar(
                title = titleText,
                onBack = if (mail.isMultiSelect) onClearMultiSelect else null,
                backIcon = Icons.Rounded.Close,
                actions = {
                    if (mail.isMultiSelect) {
                        GlassTopBarIconButton(onClick = onSelectAll) {
                            Icon(KhavitIcons.SelectAll, contentDescription = "全选", modifier = Modifier.size(20.dp))
                        }
                        GlassTopBarIconButton(onClick = { onBulkRead(true) }) {
                            Icon(KhavitIcons.MarkRead, contentDescription = "标记已读", modifier = Modifier.size(20.dp))
                        }
                        GlassTopBarIconButton(onClick = { onBulkRead(false) }) {
                            Icon(KhavitIcons.MarkUnread, contentDescription = "标记未读", modifier = Modifier.size(20.dp))
                        }
                        GlassTopBarIconButton(onClick = { showMoveDialog = true }) {
                            Icon(KhavitIcons.MoveToFolder, contentDescription = "移动", modifier = Modifier.size(20.dp))
                        }
                        GlassTopBarIconButton(onClick = onBulkArchive) {
                            Icon(KhavitIcons.Archive, contentDescription = "归档", modifier = Modifier.size(20.dp))
                        }
                        GlassTopBarIconButton(onClick = { showDeleteConfirm = true }) {
                            Icon(Icons.Rounded.Delete, contentDescription = "删除", modifier = Modifier.size(20.dp))
                        }
                    } else {
                        GlassTopBarIconButton(onClick = onOpenDrawer) {
                            Icon(Icons.Rounded.Menu, contentDescription = "打开菜单", modifier = Modifier.size(20.dp))
                        }
                        GlassTopBarIconButton(onClick = { searchExpanded = !searchExpanded }) {
                            Icon(
                                imageVector = if (searchExpanded) Icons.Rounded.Close else Icons.Rounded.Search,
                                contentDescription = if (searchExpanded) "收起搜索" else "搜索邮件",
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        GlassTopBarIconButton(onClick = onRefresh) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "刷新", modifier = Modifier.size(20.dp))
                        }
                    }
                },
            )
        },
    ) {
        val topPad = pageTopBarTopPadding()
        val bottomPad = navigationDockInset() + 20.dp

        PullToRefreshBox(
            isRefreshing = mail.loading,
            onRefresh = onRefresh,
            modifier = Modifier.fillMaxSize(),
        ) {
            LazyColumn(
                contentPadding = PaddingValues(
                    start = 12.dp,
                    end = 12.dp,
                    top = topPad,
                    bottom = bottomPad,
                ),
                verticalArrangement = Arrangement.spacedBy(if (compactDensity) 6.dp else 8.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                if (searchExpanded || mail.activeSearch.isNotBlank()) {
                    item(key = "search_box") {
                        OutlinedTextField(
                            value = mail.searchText,
                            onValueChange = onSearchTextChange,
                            placeholder = { Text("搜索主题、发件人或正文") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = { onRunSearch() }),
                            shape = MaterialTheme.shapes.extraLarge,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = MaterialTheme.colorScheme.primary,
                                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            ),
                            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                            trailingIcon = {
                                if (mail.searchText.isNotBlank() || mail.activeSearch.isNotBlank()) {
                                    IconButton(onClick = {
                                        onClearSearch()
                                        searchExpanded = false
                                    }) {
                                        Icon(Icons.Rounded.Close, contentDescription = "清除", modifier = Modifier.size(18.dp))
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }

                if (mail.activeSearch.isBlank()) {
                    item(key = "filter_segmented") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            LiquidGlassSegmentedControl(
                                options = MailFilter.entries.map { it to it.label },
                                selected = mail.filter,
                                onSelect = onSetFilter,
                                modifier = Modifier.weight(1f),
                            )
                            if (pushConnected) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(KhavitColors.Teal),
                                )
                            }
                        }
                    }
                } else {
                    item(key = "search_summary") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "搜索结果：${mail.total} 封",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = "清除搜索",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable {
                                        onClearSearch()
                                        searchExpanded = false
                                    }
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        }
                    }
                }

                if (mail.error.isNotBlank()) {
                    item(key = "mail_error") {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = mail.error,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = "重试",
                                    color = MaterialTheme.colorScheme.error,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier
                                        .clickable { onRefresh() }
                                        .padding(horizontal = 8.dp, vertical = 4.dp),
                                )
                            }
                        }
                    }
                }

                when {
                    mail.loading && mail.emails.isEmpty() -> {
                        item(key = "loading") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(260.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                LoadingIndicator()
                            }
                        }
                    }
                    mail.emails.isEmpty() -> {
                        item(key = "empty") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(280.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        imageVector = mailboxIcon(currentMailbox?.role),
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                                        modifier = Modifier.size(48.dp),
                                    )
                                    Text(
                                        text = if (mail.activeSearch.isNotBlank()) "没有找到匹配的邮件" else "这里还没有邮件",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                    else -> {
                        items(mail.emails, key = { it.id }) { email ->
                            MailItemCard(
                                email = email,
                                compact = compactDensity,
                                selected = email.id in mail.multiSelectedIds,
                                onClick = {
                                    if (mail.isMultiSelect) onToggleMultiSelect(email.id)
                                    else onOpenEmail(email.id)
                                },
                                onLongClick = { onToggleMultiSelect(email.id) },
                                onToggleStar = { onToggleStar(email) },
                            )
                        }

                        if (mail.hasMore) {
                            item(key = "load_more") {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 12.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (mail.loadingMore) {
                                        LoadingIndicator(modifier = Modifier.size(32.dp))
                                    } else {
                                        Button(
                                            onClick = onLoadMore,
                                            shape = MaterialTheme.shapes.small,
                                        ) {
                                            Text("加载更多")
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

    if (showMoveDialog) {
        MoveFolderDialog(
            mailboxes = auth.sortedMailboxes,
            currentMailboxId = mail.currentMailboxId,
            onSelect = { target ->
                showMoveDialog = false
                onBulkMove(target)
            },
            onDismiss = { showMoveDialog = false },
        )
    }

    if (showDeleteConfirm) {
        ConfirmDialog(
            title = if (isTrash) "永久删除 ${mail.multiSelectedIds.size} 封邮件？" else "删除 ${mail.multiSelectedIds.size} 封邮件？",
            description = if (isTrash) "删除后无法恢复。" else "这些邮件会被移入回收站。",
            confirmLabel = if (isTrash) "永久删除" else "删除",
            destructive = true,
            onConfirm = {
                showDeleteConfirm = false
                onBulkDelete()
            },
            onDismiss = { showDeleteConfirm = false },
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MailItemCard(
    email: Email,
    compact: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onToggleStar: () -> Unit,
) {
    val senderName = Format.senderDisplayName(email.from)
    val senderEmail = email.from.firstOrNull()?.email ?: senderName
    val unread = !email.isSeen
    val containerColor = if (selected) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainerLow
    }

    Surface(
        color = containerColor,
        shape = MaterialTheme.shapes.medium,
        tonalElevation = if (selected) 2.dp else 0.dp,
        shadowElevation = if (selected) 0.dp else 0.5.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = if (compact) 12.dp else 14.dp,
                    vertical = if (compact) 9.dp else 12.dp,
                ),
            verticalAlignment = Alignment.Top,
        ) {
            if (selected) {
                Box(
                    modifier = Modifier
                        .size(if (compact) 34.dp else 40.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = "已选中",
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(22.dp),
                    )
                }
            } else {
                SenderAvatar(
                    label = senderName,
                    seed = senderEmail,
                    size = if (compact) 34.dp else 40.dp,
                )
            }

            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (unread) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary),
                        )
                        Spacer(Modifier.width(6.dp))
                    }
                    Text(
                        text = senderName,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (unread) FontWeight.Bold else FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = Format.formatListTime(email.displayTime),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (unread) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (unread) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Spacer(Modifier.height(2.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = email.subject?.ifBlank { "(无主题)" } ?: "(无主题)",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (unread) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (unread) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (email.hasAttachment) {
                        Spacer(Modifier.width(6.dp))
                        Icon(
                            imageVector = KhavitIcons.AttachFile,
                            contentDescription = "有附件",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(15.dp),
                        )
                    }
                }

                if (!compact && email.preview.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = email.preview,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(Modifier.width(4.dp))
                        Icon(
                            imageVector = if (email.isStarred) Icons.Rounded.Star else KhavitIcons.StarOutline,
                            contentDescription = if (email.isStarred) "取消星标" else "加星标",
                            tint = if (email.isStarred) KhavitColors.Gold else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .clickable(onClick = onToggleStar)
                                .padding(2.dp),
                        )
                    }
                }
            }
        }
    }
}
