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
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Refresh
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
import androidx.compose.ui.unit.dp
import com.glassous.glescompose.dialog.LiquidGlassAlertDialog
import com.glassous.glescompose.dock.navigationDockInset
import com.glassous.glescompose.glass.LiquidGlassSegmentedControl
import com.glassous.glescompose.topbar.FixedPageTopBar
import com.glassous.glescompose.topbar.GlassTopBarIconButton
import com.glassous.glescompose.topbar.PageBackdropBox
import com.glassous.glescompose.topbar.pageTopBarTopPadding
import com.glassous.khavit.data.CalendarEventRecord
import com.glassous.khavit.ui.CalendarState
import com.glassous.khavit.ui.components.ConfirmDialog
import com.glassous.khavit.ui.components.KhavitIcons
import java.time.Instant
import java.time.temporal.ChronoUnit

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun CalendarScreen(
    state: CalendarState,
    onOpenDrawer: () -> Unit,
    onRefresh: () -> Unit,
    onCreateEvent: (CalendarEventRecord, (Boolean) -> Unit) -> Unit,
    onUpdateRsvp: (String, String) -> Unit,
    onDeleteEvent: (String) -> Unit,
) {
    var showCreate by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<CalendarEventRecord?>(null) }

    PageBackdropBox(
        topBar = {
            FixedPageTopBar(
                title = "日历",
                actions = {
                    GlassTopBarIconButton(onClick = onOpenDrawer) {
                        Icon(Icons.Rounded.Menu, contentDescription = "菜单", modifier = Modifier.size(20.dp))
                    }
                    GlassTopBarIconButton(onClick = { showCreate = true }) {
                        Icon(Icons.Rounded.Add, contentDescription = "新建日程", modifier = Modifier.size(20.dp))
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
            if (state.error.isNotBlank()) {
                item(key = "err") {
                    Surface(color = MaterialTheme.colorScheme.errorContainer, shape = MaterialTheme.shapes.small, modifier = Modifier.fillMaxWidth()) {
                        Text(state.error, color = MaterialTheme.colorScheme.onErrorContainer, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(12.dp))
                    }
                }
            }

            when {
                state.loading && state.events.isEmpty() -> {
                    item(key = "loading") {
                        Box(Modifier.fillMaxWidth().height(240.dp), contentAlignment = Alignment.Center) {
                            LoadingIndicator()
                        }
                    }
                }
                state.events.isEmpty() -> {
                    item(key = "empty") {
                        Box(Modifier.fillMaxWidth().height(260.dp), contentAlignment = Alignment.Center) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(KhavitIcons.Calendar, contentDescription = null, modifier = Modifier.size(48.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f))
                                Text("暂无日程", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
                else -> {
                    items(state.events, key = { it.id }) { event ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(KhavitIcons.Calendar, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(event.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                                    IconButton(onClick = { deleting = event }, modifier = Modifier.size(32.dp)) {
                                        Icon(Icons.Rounded.Delete, contentDescription = "删除", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                                    }
                                }
                                Text(
                                    text = buildString {
                                        append(event.start.replace("T", " ").take(16))
                                        event.end?.let { append(" - ${it.replace("T", " ").take(16)}") }
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                event.location?.takeIf { it.isNotBlank() }?.let {
                                    Text("地点：$it", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                LiquidGlassSegmentedControl(
                                    options = listOf(
                                        "accepted" to "接受",
                                        "tentative" to "待定",
                                        "declined" to "拒绝",
                                    ),
                                    selected = event.myStatus.lowercase(),
                                    onSelect = { status -> onUpdateRsvp(event.id, status) },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreate) {
        var title by remember { mutableStateOf("") }
        var location by remember { mutableStateOf("") }
        var start by remember { mutableStateOf(Instant.now().plus(1, ChronoUnit.HOURS).truncatedTo(ChronoUnit.MINUTES).toString()) }
        var desc by remember { mutableStateOf("") }

        LiquidGlassAlertDialog(
            onDismissRequest = { showCreate = false },
            title = { Text("新建日程", fontWeight = FontWeight.SemiBold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("标题") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = start, onValueChange = { start = it }, label = { Text("开始时间（ISO）") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = location, onValueChange = { location = it }, label = { Text("地点") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("备注") }, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(
                    enabled = !state.saving && title.isNotBlank(),
                    onClick = {
                        onCreateEvent(
                            CalendarEventRecord(
                                id = "",
                                title = title.trim(),
                                location = location.trim().ifBlank { null },
                                description = desc.trim().ifBlank { null },
                                start = start.trim(),
                                myStatus = "accepted",
                            ),
                        ) { ok -> if (ok) showCreate = false }
                    },
                ) { Text("创建") }
            },
            dismissButton = { TextButton(onClick = { showCreate = false }) { Text("取消") } },
        )
    }

    deleting?.let { ev ->
        ConfirmDialog(
            title = "删除日程「${ev.title}」？",
            description = "删除后无法恢复。",
            confirmLabel = "删除",
            destructive = true,
            onConfirm = {
                deleting = null
                onDeleteEvent(ev.id)
            },
            onDismiss = { deleting = null },
        )
    }
}
