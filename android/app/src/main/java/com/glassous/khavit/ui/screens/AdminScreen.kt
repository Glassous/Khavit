package com.glassous.khavit.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SmallExtendedFloatingActionButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.glassous.glescompose.dialog.LiquidGlassAlertDialog
import com.glassous.glescompose.glass.LiquidGlassSegmentedControl
import com.glassous.glescompose.glass.LiquidGlassSwitch
import com.glassous.glescompose.topbar.FixedPageTopBar
import com.glassous.glescompose.topbar.GlassTopBarIconButton
import com.glassous.glescompose.topbar.PageBackdropBox
import com.glassous.glescompose.topbar.pageTopBarTopPadding
import com.glassous.khavit.data.AccountRecord
import com.glassous.khavit.data.AdminSection
import com.glassous.khavit.data.CreateAccountInput
import com.glassous.khavit.data.DomainRecord
import com.glassous.khavit.data.TracerRecord
import com.glassous.khavit.ui.AdminState
import com.glassous.khavit.ui.components.ConfirmDialog
import com.glassous.khavit.ui.components.KhavitIcons
import com.glassous.khavit.util.Format

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AdminScreen(
    admin: AdminState,
    onBack: () -> Unit,
    onSwitchSection: (AdminSection) -> Unit,
    onRefresh: () -> Unit,
    onAddDomain: (String, (Boolean, String?) -> Unit) -> Unit,
    onToggleDomain: (DomainRecord) -> Unit,
    onAddAccount: (CreateAccountInput, (Boolean, String?) -> Unit) -> Unit,
    onUpdateAccount: (AccountRecord, String, Long, List<String>, String, (Boolean, String?) -> Unit) -> Unit,
    onDeleteAccount: (AccountRecord) -> Unit,
    onUpdateTracerLevel: (TracerRecord, String) -> Unit,
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    var showAddDomain by remember { mutableStateOf(false) }
    var zoneDomain by remember { mutableStateOf<DomainRecord?>(null) }
    var showAccountDialog by remember { mutableStateOf(false) }
    var editingAccount by remember { mutableStateOf<AccountRecord?>(null) }
    var deletingAccount by remember { mutableStateOf<AccountRecord?>(null) }

    Box(modifier = Modifier.fillMaxSize()) {
        PageBackdropBox(
            topBar = {
                FixedPageTopBar(
                    title = "管理后台",
                    onBack = onBack,
                    backIcon = Icons.AutoMirrored.Rounded.ArrowBack,
                    actions = {
                        GlassTopBarIconButton(onClick = onRefresh) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "刷新", modifier = Modifier.size(20.dp))
                        }
                    },
                )
            },
        ) {
            val topPad = pageTopBarTopPadding()
            LazyColumn(
                contentPadding = PaddingValues(
                    start = 12.dp,
                    end = 12.dp,
                    top = topPad,
                    bottom = 104.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                item(key = "section_switch") {
                    LiquidGlassSegmentedControl(
                        options = AdminSection.entries.map { it to it.label },
                        selected = admin.section,
                        onSelect = onSwitchSection,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                item(key = "stats") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        StatCard("域名", "${admin.domains.size}", "启用 ${admin.enabledDomains.size}", Modifier.weight(1f))
                        StatCard("账号", "${admin.accountCount}", "个邮箱", Modifier.weight(1f))
                        StatCard("已用磁盘", Format.formatBytes(admin.totalDiskUsed), "", Modifier.weight(1f))
                    }
                }

                if (admin.error.isNotBlank()) {
                    item(key = "admin_error") {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = admin.error,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(12.dp),
                            )
                        }
                    }
                }

                if (admin.loading && admin.domains.isEmpty() && admin.accounts.isEmpty()) {
                    item(key = "loading") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            LoadingIndicator()
                        }
                    }
                } else {
                    when (admin.section) {
                        AdminSection.DOMAINS -> {
                            items(admin.domains, key = { it.id }) { domain ->
                                val count = admin.accounts.count { it.domainId == domain.id }
                                DomainCard(
                                    domain = domain,
                                    accountCount = count,
                                    onToggle = { onToggleDomain(domain) },
                                    onShowZone = { zoneDomain = domain },
                                )
                            }
                        }
                        AdminSection.ACCOUNTS -> {
                            items(admin.accounts, key = { it.id }) { account ->
                                AccountCard(
                                    account = account,
                                    domainName = admin.domainName(account.domainId),
                                    onEdit = {
                                        editingAccount = account
                                        showAccountDialog = true
                                    },
                                    onDelete = { deletingAccount = account },
                                )
                            }
                        }
                        AdminSection.SYSTEM -> {
                            admin.systemInfo?.let { sys ->
                                item(key = "sys_info") {
                                    Surface(
                                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                                        shape = MaterialTheme.shapes.large,
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Text("系统信息", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                            sys.hostname?.let { Text("主机名：$it", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                                            sys.version?.let { Text("版本：$it", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                                            if (sys.maxMessageSize > 0) {
                                                Text("单封邮件上限：${Format.formatBytes(sys.maxMessageSize)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                            Text("SMTP 服务：${if (sys.smtpEnabled) "已启用" else "已停用"}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                }
                            }
                            item(key = "certs_header") {
                                Text("TLS 证书状态", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 4.dp, start = 4.dp))
                            }
                            if (admin.certificates.isEmpty()) {
                                item(key = "certs_empty") {
                                    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth()) {
                                        Text("未读取到 TLS 证书记录", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(14.dp))
                                    }
                                }
                            } else {
                                items(admin.certificates, key = { "cert_${it.id}" }) { cert ->
                                    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth()) {
                                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(KhavitIcons.Shield, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text(cert.subject ?: cert.id, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                            }
                                            Text("签发方：${cert.issuer ?: "未知"}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            cert.notAfter?.let {
                                                Text("到期：$it", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                        }
                                    }
                                }
                            }
                            item(key = "tracers_header") {
                                Text("日志追踪器（Tracer）", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 6.dp, start = 4.dp))
                            }
                            items(admin.tracers, key = { "tracer_${it.id}" }) { tracer ->
                                TracerCard(tracer = tracer, onChangeLevel = { level -> onUpdateTracerLevel(tracer, level) })
                            }
                        }
                    }
                }
            }
        }

        if (admin.section != AdminSection.SYSTEM) {
            SmallExtendedFloatingActionButton(
                onClick = {
                    if (admin.section == AdminSection.DOMAINS) {
                        showAddDomain = true
                    } else if (admin.enabledDomains.isNotEmpty()) {
                        editingAccount = null
                        showAccountDialog = true
                    }
                },
                icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                text = { Text(if (admin.section == AdminSection.DOMAINS) "添加域名" else "新建账号") },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .navigationBarsPadding()
                    .padding(end = 16.dp, bottom = 16.dp),
            )
        }
    }

    if (showAddDomain) {
        AddDomainDialog(
            saving = admin.saving,
            onDismiss = { showAddDomain = false },
            onSubmit = { name, onErr ->
                onAddDomain(name) { ok, err ->
                    if (ok) showAddDomain = false else onErr(err ?: "创建失败")
                }
            },
        )
    }

    zoneDomain?.let { domain ->
        LiquidGlassAlertDialog(
            onDismissRequest = { zoneDomain = null },
            title = { Text("${domain.name} 的 DNS 记录", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold) },
            text = {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp),
                ) {
                    Text(
                        text = domain.dnsZoneFile.ifBlank { "（服务端暂未生成 zone 文件）" },
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        lineHeight = 16.sp,
                        modifier = Modifier
                            .verticalScroll(rememberScrollState())
                            .padding(10.dp),
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("DNS Zone", domain.dnsZoneFile))
                    },
                ) {
                    Icon(KhavitIcons.Copy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("复制")
                }
            },
            dismissButton = {
                TextButton(onClick = { zoneDomain = null }) { Text("关闭") }
            },
        )
    }

    if (showAccountDialog) {
        AccountEditorDialog(
            account = editingAccount,
            domains = admin.enabledDomains,
            saving = admin.saving,
            onDismiss = { showAccountDialog = false },
            onCreate = { input, onErr ->
                onAddAccount(input) { ok, err ->
                    if (ok) showAccountDialog = false else onErr(err ?: "创建失败")
                }
            },
            onUpdate = { acc, pwd, quota, aliases, desc, onErr ->
                onUpdateAccount(acc, pwd, quota, aliases, desc) { ok, err ->
                    if (ok) showAccountDialog = false else onErr(err ?: "保存失败")
                }
            },
        )
    }

    deletingAccount?.let { acc ->
        val label = acc.emailAddress ?: acc.name
        ConfirmDialog(
            title = "删除账号 $label？",
            description = "该账号的邮件会一并清理，且无法撤销。",
            confirmLabel = "永久删除",
            destructive = true,
            onConfirm = {
                deletingAccount = null
                onDeleteAccount(acc)
            },
            onDismiss = { deletingAccount = null },
        )
    }
}

@Composable
private fun TracerCard(tracer: TracerRecord, onChangeLevel: (String) -> Unit) {
    val levels = listOf("error", "warn", "info", "debug")
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(tracer.name ?: tracer.id, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            LiquidGlassSegmentedControl(
                options = levels.map { it to it.uppercase() },
                selected = tracer.level.lowercase(),
                onSelect = onChangeLevel,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun StatCard(label: String, value: String, sub: String, modifier: Modifier = Modifier) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = MaterialTheme.shapes.medium,
        modifier = modifier,
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(2.dp))
            Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            if (sub.isNotBlank()) {
                Text(sub, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun DomainCard(
    domain: DomainRecord,
    accountCount: Int,
    onToggle: () -> Unit,
    onShowZone: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(domain.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text(
                        text = "$accountCount 个账号 · ${if (domain.enable) "已启用" else "已停用"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                LiquidGlassSwitch(checked = domain.enable, onCheckedChange = { onToggle() })
            }
            OutlinedButton(onClick = onShowZone, shape = MaterialTheme.shapes.small) {
                Icon(KhavitIcons.Server, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("查看 DNS 记录")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AccountCard(
    account: AccountRecord,
    domainName: String,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val address = account.emailAddress ?: "${account.name}@$domainName"
    val quota = account.quotas.maxDiskQuota
    val fraction = if (quota > 0) (account.usedDiskQuota.toFloat() / quota.toFloat()).coerceIn(0f, 1f) else 0f

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(address, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    val meta = buildList {
                        add(if (account.roleType == "Admin") "管理员" else "普通账号")
                        account.description?.takeIf { it.isNotBlank() }?.let { add(it) }
                    }.joinToString(" · ")
                    Text(meta, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = onEdit) {
                    Icon(Icons.Rounded.Edit, contentDescription = "编辑")
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Rounded.Delete, contentDescription = "删除", tint = MaterialTheme.colorScheme.error)
                }
            }
            if (quota > 0) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "${Format.formatBytes(account.usedDiskQuota)} / ${Format.formatBytes(quota)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    LinearWavyProgressIndicator(progress = { fraction }, modifier = Modifier.fillMaxWidth())
                }
            }
            if (account.aliases.isNotEmpty()) {
                Text(
                    text = "别名：${account.aliases.values.joinToString(", ") { it.name }}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun AddDomainDialog(
    saving: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (String, (String) -> Unit) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }

    LiquidGlassAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("添加域名", fontWeight = FontWeight.SemiBold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("添加后系统会生成 DKIM 密钥与完整的 DNS 记录清单。", style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; error = "" },
                    label = { Text("域名") },
                    placeholder = { Text("example.com") },
                    singleLine = true,
                    isError = error.isNotBlank(),
                    supportingText = if (error.isNotBlank()) ({ Text(error) }) else null,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                enabled = !saving,
                onClick = {
                    val trimmed = name.trim().lowercase()
                    if (!Regex("^[a-z0-9.-]+\\.[a-z]{2,}$").matches(trimmed)) {
                        error = "请输入合法域名，例如 example.com"
                    } else {
                        onSubmit(trimmed) { error = it }
                    }
                },
            ) { Text("添加") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AccountEditorDialog(
    account: AccountRecord?,
    domains: List<DomainRecord>,
    saving: Boolean,
    onDismiss: () -> Unit,
    onCreate: (CreateAccountInput, (String) -> Unit) -> Unit,
    onUpdate: (AccountRecord, String, Long, List<String>, String, (String) -> Unit) -> Unit,
) {
    val editing = account != null
    var localPart by remember { mutableStateOf(account?.name.orEmpty()) }
    var domainId by remember { mutableStateOf(account?.domainId ?: domains.firstOrNull()?.id.orEmpty()) }
    var domainExpanded by remember { mutableStateOf(false) }
    var password by remember { mutableStateOf("") }
    var quotaGb by remember {
        mutableStateOf(
            if (account != null && account.quotas.maxDiskQuota > 0) {
                (account.quotas.maxDiskQuota / (1024L * 1024L * 1024L)).toString()
            } else {
                "5"
            },
        )
    }
    var description by remember { mutableStateOf(account?.description.orEmpty()) }
    var aliasText by remember { mutableStateOf(account?.aliases?.values?.joinToString(", ") { it.name }.orEmpty()) }
    var error by remember { mutableStateOf("") }

    LiquidGlassAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (editing) "编辑 ${account?.emailAddress ?: account?.name}" else "新建邮箱账号", fontWeight = FontWeight.SemiBold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (!editing) {
                    OutlinedTextField(
                        value = localPart,
                        onValueChange = { localPart = it },
                        label = { Text("账号名") },
                        placeholder = { Text("例如 alice") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    ExposedDropdownMenuBox(
                        expanded = domainExpanded,
                        onExpandedChange = { domainExpanded = !domainExpanded },
                    ) {
                        OutlinedTextField(
                            value = domains.firstOrNull { it.id == domainId }?.name.orEmpty(),
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("域名") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = domainExpanded) },
                            modifier = Modifier
                                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                                .fillMaxWidth(),
                        )
                        DropdownMenu(
                            expanded = domainExpanded,
                            onDismissRequest = { domainExpanded = false },
                        ) {
                            domains.forEach { d ->
                                DropdownMenuItem(
                                    text = { Text(d.name) },
                                    onClick = {
                                        domainId = d.id
                                        domainExpanded = false
                                    },
                                )
                            }
                        }
                    }
                }
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text(if (editing) "重置密码（留空不改）" else "初始密码") },
                    placeholder = { Text("至少 12 位") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = quotaGb,
                    onValueChange = { quotaGb = it },
                    label = { Text("容量上限（GB）") },
                    placeholder = { Text("0 表示不限") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("备注") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = aliasText,
                    onValueChange = { aliasText = it },
                    label = { Text("别名（逗号分隔）") },
                    placeholder = { Text("contact, hi") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (error.isNotBlank()) {
                    Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !saving,
                onClick = {
                    error = ""
                    val quotaBytes = (quotaGb.toLongOrNull() ?: 0L).coerceAtLeast(0L) * 1024L * 1024L * 1024L
                    val aliases = aliasText.split(Regex("[,，\\s]+")).map { it.trim() }.filter { it.isNotBlank() }
                    if (!editing) {
                        if (!Regex("^[a-z0-9][a-z0-9._-]*$", RegexOption.IGNORE_CASE).matches(localPart.trim())) {
                            error = "账号名只能包含字母、数字、点、下划线与短横线"
                            return@Button
                        }
                        if (password.length < 12) {
                            error = "密码至少 12 位"
                            return@Button
                        }
                        onCreate(
                            CreateAccountInput(
                                name = localPart.trim(),
                                domainId = domainId,
                                password = password,
                                quotaBytes = quotaBytes,
                                description = description.trim().ifBlank { null },
                                aliases = aliases,
                            ),
                        ) { error = it }
                    } else {
                        if (password.isNotBlank() && password.length < 12) {
                            error = "密码至少 12 位"
                            return@Button
                        }
                        onUpdate(account!!, password, quotaBytes, aliases, description.trim()) { error = it }
                    }
                },
            ) { Text(if (editing) "保存" else "创建") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
    )
}
