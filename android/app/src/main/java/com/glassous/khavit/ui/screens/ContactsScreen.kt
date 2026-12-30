package com.glassous.khavit.ui.screens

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.glassous.glescompose.dialog.LiquidGlassAlertDialog
import com.glassous.glescompose.dock.navigationDockInset
import com.glassous.glescompose.topbar.FixedPageTopBar
import com.glassous.glescompose.topbar.GlassTopBarIconButton
import com.glassous.glescompose.topbar.PageBackdropBox
import com.glassous.glescompose.topbar.pageTopBarTopPadding
import com.glassous.khavit.data.ContactCardRecord
import com.glassous.khavit.data.EmailAddress
import com.glassous.khavit.ui.ContactsState
import com.glassous.khavit.ui.components.ConfirmDialog
import com.glassous.khavit.ui.components.KhavitIcons
import com.glassous.khavit.ui.components.SenderAvatar

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ContactsScreen(
    state: ContactsState,
    onOpenDrawer: () -> Unit,
    onQueryChange: (String) -> Unit,
    onRefresh: () -> Unit,
    onSave: (ContactCardRecord, (Boolean) -> Unit) -> Unit,
    onDelete: (String) -> Unit,
    onComposeTo: (EmailAddress) -> Unit,
) {
    var editing by remember { mutableStateOf<ContactCardRecord?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<ContactCardRecord?>(null) }

    PageBackdropBox(
        topBar = {
            FixedPageTopBar(
                title = "通讯录",
                actions = {
                    GlassTopBarIconButton(onClick = onOpenDrawer) {
                        Icon(Icons.Rounded.Menu, contentDescription = "菜单", modifier = Modifier.size(20.dp))
                    }
                    GlassTopBarIconButton(onClick = { editing = null; showEditor = true }) {
                        Icon(Icons.Rounded.Add, contentDescription = "新建联系人", modifier = Modifier.size(20.dp))
                    }
                    GlassTopBarIconButton(onClick = onRefresh) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "刷新", modifier = Modifier.size(20.dp))
                    }
                },
            )
        },
    ) {
        LazyColumn(
            contentPadding = PaddingValues(
                start = 12.dp,
                end = 12.dp,
                top = pageTopBarTopPadding(),
                bottom = navigationDockInset() + 20.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            item(key = "search") {
                OutlinedTextField(
                    value = state.query,
                    onValueChange = onQueryChange,
                    placeholder = { Text("搜索姓名、邮箱或公司") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    singleLine = true,
                    shape = MaterialTheme.shapes.extraLarge,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            if (state.error.isNotBlank()) {
                item(key = "err") {
                    Surface(color = MaterialTheme.colorScheme.errorContainer, shape = MaterialTheme.shapes.small, modifier = Modifier.fillMaxWidth()) {
                        Text(state.error, color = MaterialTheme.colorScheme.onErrorContainer, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(12.dp))
                    }
                }
            }

            when {
                state.loading && state.contacts.isEmpty() -> {
                    item(key = "loading") {
                        Box(Modifier.fillMaxWidth().height(240.dp), contentAlignment = Alignment.Center) {
                            LoadingIndicator()
                        }
                    }
                }
                state.filtered.isEmpty() -> {
                    item(key = "empty") {
                        Box(Modifier.fillMaxWidth().height(260.dp), contentAlignment = Alignment.Center) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(KhavitIcons.Contacts, contentDescription = null, modifier = Modifier.size(48.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f))
                                Text("暂无联系人", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
                else -> {
                    items(state.filtered, key = { it.id }) { contact ->
                        val primaryEmail = contact.emails.firstOrNull().orEmpty()
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                SenderAvatar(label = contact.fullName, seed = primaryEmail.ifBlank { contact.id }, size = 40.dp)
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(contact.fullName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    if (primaryEmail.isNotBlank()) {
                                        Text(primaryEmail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    val orgLine = listOfNotNull(contact.organization, contact.title).joinToString(" · ")
                                    if (orgLine.isNotBlank()) {
                                        Text(orgLine, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                if (primaryEmail.isNotBlank()) {
                                    IconButton(onClick = { onComposeTo(EmailAddress(contact.fullName, primaryEmail)) }) {
                                        Icon(Icons.Rounded.Email, contentDescription = "发邮件", tint = MaterialTheme.colorScheme.primary)
                                    }
                                }
                                IconButton(onClick = { editing = contact; showEditor = true }) {
                                    Icon(Icons.Rounded.Edit, contentDescription = "编辑")
                                }
                                IconButton(onClick = { deleting = contact }) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "删除", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEditor) {
        ContactEditorDialog(
            contact = editing,
            saving = state.saving,
            onDismiss = { showEditor = false },
            onSave = { record ->
                onSave(record) { ok -> if (ok) showEditor = false }
            },
        )
    }

    deleting?.let { c ->
        ConfirmDialog(
            title = "删除联系人「${c.fullName}」？",
            description = "删除后无法恢复。",
            confirmLabel = "删除",
            destructive = true,
            onConfirm = {
                deleting = null
                onDelete(c.id)
            },
            onDismiss = { deleting = null },
        )
    }
}

@Composable
private fun ContactEditorDialog(
    contact: ContactCardRecord?,
    saving: Boolean,
    onDismiss: () -> Unit,
    onSave: (ContactCardRecord) -> Unit,
) {
    var fullName by remember(contact?.id) { mutableStateOf(contact?.fullName.orEmpty()) }
    var email by remember(contact?.id) { mutableStateOf(contact?.emails?.joinToString(", ").orEmpty()) }
    var phone by remember(contact?.id) { mutableStateOf(contact?.phones?.joinToString(", ").orEmpty()) }
    var org by remember(contact?.id) { mutableStateOf(contact?.organization.orEmpty()) }
    var title by remember(contact?.id) { mutableStateOf(contact?.title.orEmpty()) }

    LiquidGlassAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (contact == null) "新建联系人" else "编辑联系人", fontWeight = FontWeight.SemiBold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = fullName, onValueChange = { fullName = it }, label = { Text("姓名") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("邮箱（逗号分隔）") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("电话") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = org, onValueChange = { org = it }, label = { Text("公司/组织") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("职位") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(
                enabled = !saving && fullName.isNotBlank(),
                onClick = {
                    onSave(
                        ContactCardRecord(
                            id = contact?.id.orEmpty(),
                            addressBookIds = contact?.addressBookIds.orEmpty(),
                            fullName = fullName.trim(),
                            emails = email.split(Regex("[,，\\s]+")).map { it.trim() }.filter { it.isNotBlank() },
                            phones = phone.split(Regex("[,，\\s]+")).map { it.trim() }.filter { it.isNotBlank() },
                            organization = org.trim().ifBlank { null },
                            title = title.trim().ifBlank { null },
                        ),
                    )
                },
            ) { Text("保存") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
    )
}
