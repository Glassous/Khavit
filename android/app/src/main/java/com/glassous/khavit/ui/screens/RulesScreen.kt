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
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.glassous.glescompose.dialog.LiquidGlassAlertDialog
import com.glassous.glescompose.dock.navigationDockInset
import com.glassous.glescompose.glass.LiquidGlassSegmentedControl
import com.glassous.glescompose.glass.LiquidGlassSwitch
import com.glassous.glescompose.topbar.FixedPageTopBar
import com.glassous.glescompose.topbar.GlassTopBarIconButton
import com.glassous.glescompose.topbar.PageBackdropBox
import com.glassous.glescompose.topbar.pageTopBarTopPadding
import com.glassous.khavit.data.SieveApi
import com.glassous.khavit.data.SieveRule
import com.glassous.khavit.data.VacationResponseRecord
import com.glassous.khavit.ui.RulesState
import java.util.UUID

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun RulesScreen(
    state: RulesState,
    onOpenDrawer: () -> Unit,
    onRefresh: () -> Unit,
    onSwitchSection: (Int) -> Unit,
    onAddOrUpdateRule: (SieveRule) -> Unit,
    onDeleteRule: (String) -> Unit,
    onSaveAndActivateRules: () -> Unit,
    onActivateScript: (String?) -> Unit,
    onDeleteScript: (String) -> Unit,
    onSaveVacation: (VacationResponseRecord) -> Unit,
) {
    var showAddRule by remember { mutableStateOf(false) }

    PageBackdropBox(
        topBar = {
            FixedPageTopBar(
                title = "规则与回复",
                actions = {
                    GlassTopBarIconButton(onClick = onOpenDrawer) {
                        Icon(Icons.Rounded.Menu, contentDescription = "菜单", modifier = Modifier.size(20.dp))
                    }
                    if (state.section == 0) {
                        GlassTopBarIconButton(onClick = { showAddRule = true }) {
                            Icon(Icons.Rounded.Add, contentDescription = "添加规则", modifier = Modifier.size(20.dp))
                        }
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
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            item(key = "section_switch") {
                LiquidGlassSegmentedControl(
                    options = listOf(0 to "过滤规则 (Sieve)", 1 to "假期回复"),
                    selected = state.section,
                    onSelect = onSwitchSection,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            if (state.loading && state.scripts.isEmpty()) {
                item(key = "loading") {
                    Box(Modifier.fillMaxWidth().height(220.dp), contentAlignment = Alignment.Center) {
                        LoadingIndicator()
                    }
                }
            } else if (state.section == 0) {
                if (state.rules.isNotEmpty()) {
                    items(state.rules, key = { it.id }) { rule ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(rule.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        text = "${rule.field} ${rule.op} \"${rule.value}\" → ${rule.action}${rule.target?.let { " ($it)" }.orEmpty()}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                LiquidGlassSwitch(
                                    checked = rule.enabled,
                                    onCheckedChange = { onAddOrUpdateRule(rule.copy(enabled = it)) },
                                )
                                IconButton(onClick = { onDeleteRule(rule.id) }) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "删除", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }

                    item(key = "preview") {
                        val preview = remember(state.rules) { SieveApi.compileSieveRules(state.rules) }
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("RFC 5228 脚本预览", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(preview.ifBlank { "# 暂无启用的规则" }, fontFamily = FontFamily.Monospace, fontSize = 11.sp, lineHeight = 16.sp)
                                Button(
                                    onClick = onSaveAndActivateRules,
                                    enabled = !state.saving,
                                ) {
                                    if (state.saving) LoadingIndicator(color = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(20.dp))
                                    else Text("保存并激活脚本")
                                }
                            }
                        }
                    }
                } else {
                    item(key = "rules_empty") {
                        Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("还没有本地规则草稿", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                Text("点击右上角 + 添加规则，完成后可编译并激活到服务端 Sieve。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }

                item(key = "scripts_title") {
                    Text("服务端脚本", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 4.dp, top = 4.dp))
                }
                if (state.scripts.isEmpty()) {
                    item(key = "scripts_empty") {
                        Text("暂无已保存的 Sieve 脚本。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 4.dp))
                    }
                } else {
                    items(state.scripts, key = { it.id }) { script ->
                        Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(script.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                    Text(
                                        text = if (script.isActive) "已激活" else "未激活",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (script.isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                OutlinedButton(onClick = { onActivateScript(if (script.isActive) null else script.id) }) {
                                    Text(if (script.isActive) "停用" else "激活")
                                }
                                Spacer(Modifier.width(4.dp))
                                IconButton(onClick = { onDeleteScript(script.id) }) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "删除", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            } else {
                // Vacation auto-reply
                item(key = "vacation_form") {
                    var enabled by remember(state.vacation.isEnabled) { mutableStateOf(state.vacation.isEnabled) }
                    var subject by remember(state.vacation.subject) { mutableStateOf(state.vacation.subject.orEmpty()) }
                    var body by remember(state.vacation.textBody) { mutableStateOf(state.vacation.textBody.orEmpty()) }
                    var fromDate by remember(state.vacation.fromDate) { mutableStateOf(state.vacation.fromDate.orEmpty()) }
                    var toDate by remember(state.vacation.toDate) { mutableStateOf(state.vacation.toDate.orEmpty()) }

                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = MaterialTheme.shapes.large,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("启用假期自动回复", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                    Text("不在时自动回复收到的新邮件。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                LiquidGlassSwitch(checked = enabled, onCheckedChange = { enabled = it })
                            }
                            OutlinedTextField(value = subject, onValueChange = { subject = it }, label = { Text("回复主题") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            OutlinedTextField(value = body, onValueChange = { body = it }, label = { Text("回复正文") }, minLines = 3, maxLines = 6, modifier = Modifier.fillMaxWidth())
                            OutlinedTextField(value = fromDate, onValueChange = { fromDate = it }, label = { Text("开始时间（可选，ISO）") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            OutlinedTextField(value = toDate, onValueChange = { toDate = it }, label = { Text("结束时间（可选，ISO）") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            Button(
                                onClick = {
                                    onSaveVacation(
                                        VacationResponseRecord(
                                            isEnabled = enabled,
                                            subject = subject.trim().ifBlank { null },
                                            textBody = body.trim().ifBlank { null },
                                            fromDate = fromDate.trim().ifBlank { null },
                                            toDate = toDate.trim().ifBlank { null },
                                        ),
                                    )
                                },
                                enabled = !state.saving,
                            ) {
                                if (state.saving) LoadingIndicator(color = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(20.dp))
                                else Text("保存设置")
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddRule) {
        var name by remember { mutableStateOf("") }
        var field by remember { mutableStateOf("from") }
        var value by remember { mutableStateOf("") }
        var action by remember { mutableStateOf("fileinto") }
        var target by remember { mutableStateOf("Archive") }

        LiquidGlassAlertDialog(
            onDismissRequest = { showAddRule = false },
            title = { Text("新建过滤规则", fontWeight = FontWeight.SemiBold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("规则名称") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    LiquidGlassSegmentedControl(
                        options = listOf("from" to "发件人", "subject" to "主题", "body" to "正文"),
                        selected = field,
                        onSelect = { field = it },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(value = value, onValueChange = { value = it }, label = { Text("包含关键词") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    LiquidGlassSegmentedControl(
                        options = listOf("fileinto" to "移动", "markRead" to "已读", "flag" to "星标", "junk" to "垃圾"),
                        selected = action,
                        onSelect = { action = it },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (action == "fileinto") {
                        OutlinedTextField(value = target, onValueChange = { target = it }, label = { Text("目标文件夹") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = name.isNotBlank() && value.isNotBlank(),
                    onClick = {
                        onAddOrUpdateRule(
                            SieveRule(
                                id = UUID.randomUUID().toString().take(8),
                                name = name.trim(),
                                enabled = true,
                                field = field,
                                op = "contains",
                                value = value.trim(),
                                action = action,
                                target = if (action == "fileinto") target.trim() else null,
                            ),
                        )
                        showAddRule = false
                    },
                ) { Text("添加") }
            },
            dismissButton = { TextButton(onClick = { showAddRule = false }) { Text("取消") } },
        )
    }
}
