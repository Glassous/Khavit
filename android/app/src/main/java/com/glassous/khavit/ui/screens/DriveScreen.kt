package com.glassous.khavit.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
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
import com.glassous.khavit.data.FileNodeRecord
import com.glassous.khavit.ui.DriveState
import com.glassous.khavit.ui.components.ConfirmDialog
import com.glassous.khavit.ui.components.FolderEditorDialog
import com.glassous.khavit.ui.components.KhavitIcons
import com.glassous.khavit.util.Format

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun DriveScreen(
    state: DriveState,
    onOpenDrawer: () -> Unit,
    onRefresh: () -> Unit,
    onOpenFolder: (String?) -> Unit,
    onCreateDirectory: (String) -> Unit,
    onUploadFiles: (List<Uri>) -> Unit,
    onDownloadFile: (FileNodeRecord) -> Unit,
    onRenameNode: (FileNodeRecord, String) -> Unit,
    onDeleteNode: (FileNodeRecord) -> Unit,
) {
    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris ->
        if (uris.isNotEmpty()) onUploadFiles(uris)
    }

    var showNewFolder by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf<FileNodeRecord?>(null) }
    var deleting by remember { mutableStateOf<FileNodeRecord?>(null) }

    PageBackdropBox(
        topBar = {
            FixedPageTopBar(
                title = "网盘",
                actions = {
                    GlassTopBarIconButton(onClick = onOpenDrawer) {
                        Icon(Icons.Rounded.Menu, contentDescription = "菜单", modifier = Modifier.size(20.dp))
                    }
                    GlassTopBarIconButton(onClick = { showNewFolder = true }) {
                        Icon(KhavitIcons.CreateFolder, contentDescription = "新建文件夹", modifier = Modifier.size(20.dp))
                    }
                    GlassTopBarIconButton(onClick = { if (!state.uploading) picker.launch(arrayOf("*/*")) }) {
                        Icon(KhavitIcons.Upload, contentDescription = "上传文件", modifier = Modifier.size(20.dp))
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
            item(key = "breadcrumbs") {
                val crumbs = state.breadcrumbs()
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    item {
                        AssistChip(onClick = { onOpenFolder(null) }, label = { Text("根目录") })
                    }
                    items(crumbs, key = { it.id }) { dir ->
                        AssistChip(onClick = { onOpenFolder(dir.id) }, label = { Text(dir.name) })
                    }
                }
            }

            if (state.uploading) {
                item(key = "uploading") {
                    LinearWavyProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
            }

            if (state.error.isNotBlank()) {
                item(key = "err") {
                    Surface(color = MaterialTheme.colorScheme.errorContainer, shape = MaterialTheme.shapes.small, modifier = Modifier.fillMaxWidth()) {
                        Text(state.error, color = MaterialTheme.colorScheme.onErrorContainer, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(12.dp))
                    }
                }
            }

            val itemsList = state.currentChildren
            when {
                state.loading && state.nodes.isEmpty() -> {
                    item(key = "loading") {
                        Box(Modifier.fillMaxWidth().height(240.dp), contentAlignment = Alignment.Center) {
                            LoadingIndicator()
                        }
                    }
                }
                itemsList.isEmpty() -> {
                    item(key = "empty") {
                        Box(Modifier.fillMaxWidth().height(260.dp), contentAlignment = Alignment.Center) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(KhavitIcons.Drive, contentDescription = null, modifier = Modifier.size(48.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f))
                                Text("当前目录为空", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
                else -> {
                    items(itemsList, key = { it.id }) { node ->
                        val downloading = state.downloadingNodeId == node.id
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = !downloading) {
                                    if (node.isDirectory) onOpenFolder(node.id)
                                    else onDownloadFile(node)
                                },
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = if (node.isDirectory) KhavitIcons.Folder else KhavitIcons.AttachFile,
                                    contentDescription = null,
                                    tint = if (node.isDirectory) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(22.dp),
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(node.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        text = if (node.isDirectory) "文件夹" else Format.formatBytes(node.size),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                if (downloading) {
                                    LoadingIndicator(modifier = Modifier.size(22.dp))
                                } else {
                                    IconButton(onClick = { renaming = node }) {
                                        Icon(Icons.Rounded.Edit, contentDescription = "重命名")
                                    }
                                    IconButton(onClick = { deleting = node }) {
                                        Icon(Icons.Rounded.Delete, contentDescription = "删除", tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showNewFolder) {
        FolderEditorDialog(
            title = "新建网盘文件夹",
            confirmLabel = "创建",
            onConfirm = { name ->
                showNewFolder = false
                onCreateDirectory(name)
            },
            onDismiss = { showNewFolder = false },
        )
    }

    renaming?.let { node ->
        var name by remember(node.id) { mutableStateOf(node.name) }
        LiquidGlassAlertDialog(
            onDismissRequest = { renaming = null },
            title = { Text("重命名", fontWeight = FontWeight.SemiBold) },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(
                    enabled = name.isNotBlank(),
                    onClick = {
                        val target = node
                        renaming = null
                        onRenameNode(target, name.trim())
                    },
                ) { Text("保存") }
            },
            dismissButton = { TextButton(onClick = { renaming = null }) { Text("取消") } },
        )
    }

    deleting?.let { node ->
        ConfirmDialog(
            title = "删除「${node.name}」？",
            description = if (node.isDirectory) "将同时删除该文件夹。" else "删除后无法恢复。",
            confirmLabel = "删除",
            destructive = true,
            onConfirm = {
                deleting = null
                onDeleteNode(node)
            },
            onDismiss = { deleting = null },
        )
    }
}
