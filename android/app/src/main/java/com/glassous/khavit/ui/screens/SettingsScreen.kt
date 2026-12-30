package com.glassous.khavit.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.glassous.glescompose.glass.LiquidGlassSegmentedControl
import com.glassous.glescompose.glass.LiquidGlassSlider
import com.glassous.glescompose.glass.LiquidGlassSwitch
import com.glassous.glescompose.topbar.CollapsibleTopBar
import com.glassous.khavit.data.ThemeMode
import com.glassous.khavit.ui.AuthState
import com.glassous.khavit.ui.SettingsState
import com.glassous.khavit.ui.components.ConfirmDialog
import com.glassous.khavit.ui.components.KhavitIcons
import com.glassous.khavit.util.Format
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SettingsScreen(
    auth: AuthState,
    settings: SettingsState,
    onBack: () -> Unit,
    onSetTheme: (ThemeMode) -> Unit,
    onSetCompact: (Boolean) -> Unit,
    onSetNotify: (Boolean) -> Unit,
    onSetUndoSendSeconds: (Int) -> Unit,
    onSaveIdentity: (String, String) -> Unit,
    onClearAllowedImages: () -> Unit,
    onChangePassword: (String, (Boolean) -> Unit) -> Unit,
    onLogout: () -> Unit,
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        onSetNotify(granted)
    }

    var newPassword by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var identityName by remember(auth.primaryIdentity?.id) { mutableStateOf(auth.primaryIdentity?.name.orEmpty()) }
    var identitySignature by remember(auth.primaryIdentity?.id) { mutableStateOf(auth.primaryIdentity?.textSignature.orEmpty()) }
    var showLogoutConfirm by remember { mutableStateOf(false) }

    val passwordError = when {
        newPassword.isBlank() -> ""
        newPassword.length < 12 -> "至少 12 位，建议用多词短语"
        confirmPassword.isNotBlank() && newPassword != confirmPassword -> "两次输入不一致"
        else -> ""
    }

    val quotaBytes = settings.account?.quotas?.maxDiskQuota ?: 0L
    val usedBytes = settings.account?.usedDiskQuota ?: 0L
    val usedFraction = if (quotaBytes > 0) (usedBytes.toFloat() / quotaBytes.toFloat()).coerceIn(0f, 1f) else 0f

    val fallbackDomain = auth.user.substringAfter("@", "")
    val aliasEmails = settings.account?.aliases?.values?.map { alias ->
        val name = alias.name.trim()
        val domain = settings.domains.firstOrNull { it.id == alias.domainId }?.name ?: fallbackDomain
        if (name.contains("@") || domain.isBlank()) name else "$name@$domain"
    }.orEmpty()

    CollapsibleTopBar(
        title = "设置",
        onBack = onBack,
    ) { topPad ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding(),
            contentPadding = PaddingValues(
                start = 12.dp,
                end = 12.dp,
                top = topPad + 8.dp,
                bottom = 32.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Account card
            item(key = "account") {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = if (auth.isAdmin) KhavitIcons.Admin else Icons.Rounded.Person,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp),
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("账号", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                Text(auth.user, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Surface(
                                color = if (auth.isAdmin) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                                shape = MaterialTheme.shapes.extraSmall,
                            ) {
                                Text(
                                    text = if (auth.isAdmin) "管理员" else "普通账号",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (auth.isAdmin) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                )
                            }
                        }

                        if (settings.loadingAccount) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                LoadingIndicator(modifier = Modifier.size(22.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("正在读取容量…", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        } else if (quotaBytes > 0) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(KhavitIcons.Storage, contentDescription = null, modifier = Modifier.size(15.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Spacer(Modifier.width(6.dp))
                                        Text("邮箱容量", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Text(
                                        text = "${Format.formatBytes(usedBytes)} / ${Format.formatBytes(quotaBytes)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                LinearWavyProgressIndicator(
                                    progress = { usedFraction },
                                    color = if (usedFraction > 0.85f) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }

                        if (aliasEmails.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("别名地址（支持 name+tag@domain 子地址）", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    aliasEmails.forEach { alias ->
                                        AssistChip(onClick = {}, label = { Text(alias, style = MaterialTheme.typography.labelSmall) })
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Identity & signature card
            if (auth.primaryIdentity != null) {
                item(key = "identity") {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = MaterialTheme.shapes.large,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("发信身份与签名", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            OutlinedTextField(
                                value = identityName,
                                onValueChange = { identityName = it },
                                label = { Text("发件人显示名") },
                                singleLine = true,
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            OutlinedTextField(
                                value = identitySignature,
                                onValueChange = { identitySignature = it },
                                label = { Text("默认签名") },
                                placeholder = { Text("--\n发自 Khavit 邮局") },
                                minLines = 2,
                                maxLines = 5,
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Button(
                                onClick = { onSaveIdentity(identityName, identitySignature) },
                                enabled = !settings.savingIdentity,
                            ) {
                                if (settings.savingIdentity) {
                                    LoadingIndicator(color = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(20.dp))
                                } else {
                                    Text("保存签名")
                                }
                            }
                        }
                    }
                }
            }

            // Appearance & Sending card
            item(key = "appearance") {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Text("外观与发送", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        LiquidGlassSegmentedControl(
                            options = ThemeMode.entries.map { it to it.label },
                            selected = settings.themeMode,
                            onSelect = onSetTheme,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("紧凑列表", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                Text(
                                    text = "减少每封邮件的高度，一屏看更多。",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            LiquidGlassSwitch(
                                checked = settings.compactDensity,
                                onCheckedChange = onSetCompact,
                            )
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("撤销发送窗口", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                Text(
                                    text = if (settings.undoSendSeconds == 0) "关闭" else "${settings.undoSendSeconds} 秒",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                            LiquidGlassSlider(
                                value = settings.undoSendSeconds.toFloat(),
                                onValueChange = { onSetUndoSendSeconds(it.roundToInt()) },
                                valueRange = 0f..30f,
                                steps = 5,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Text(
                                text = "基于 JMAP HOLDFOR 参数，在指定秒数内可撤销误发邮件。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            // Realtime push notifications card
            item(key = "notify") {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Rounded.Notifications, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text("实时推送与通知", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                Text(
                                    text = "通过 EventSource 监听收件箱变更并弹出通知。",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        LiquidGlassSwitch(
                            checked = settings.notifyEnabled,
                            onCheckedChange = { want ->
                                if (want && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                                    notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    onSetNotify(want)
                                }
                            },
                        )
                    }
                }
            }

            // Password card (admin only)
            if (auth.isAdmin) {
                item(key = "password") {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = MaterialTheme.shapes.large,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(KhavitIcons.Key, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("修改密码", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            }
                            Text(
                                text = "密码由服务端做强度校验，弱口令会被拒绝。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            OutlinedTextField(
                                value = newPassword,
                                onValueChange = { newPassword = it },
                                label = { Text("新密码") },
                                placeholder = { Text("至少 12 位") },
                                visualTransformation = PasswordVisualTransformation(),
                                singleLine = true,
                                isError = passwordError.isNotBlank(),
                                supportingText = if (passwordError.isNotBlank()) ({ Text(passwordError) }) else null,
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            OutlinedTextField(
                                value = confirmPassword,
                                onValueChange = { confirmPassword = it },
                                label = { Text("确认新密码") },
                                visualTransformation = PasswordVisualTransformation(),
                                singleLine = true,
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Button(
                                onClick = {
                                    onChangePassword(newPassword) { ok ->
                                        if (ok) {
                                            newPassword = ""
                                            confirmPassword = ""
                                        }
                                    }
                                },
                                enabled = newPassword.isNotBlank() && passwordError.isBlank() && !settings.savingPassword,
                            ) {
                                if (settings.savingPassword) {
                                    LoadingIndicator(color = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(20.dp))
                                } else {
                                    Text("更新密码")
                                }
                            }
                        }
                    }
                }
            }

            // Privacy card
            item(key = "privacy") {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(KhavitIcons.ImageOff, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("外部图片", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        }
                        Text(
                            text = "默认拦截邮件里的远程图片，避免发件人通过追踪像素确认你已读。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (settings.allowedImageSenders.isNotEmpty()) {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                settings.allowedImageSenders.forEach { domain ->
                                    AssistChip(onClick = {}, label = { Text(domain, style = MaterialTheme.typography.labelSmall) })
                                }
                            }
                            TextButton(
                                onClick = onClearAllowedImages,
                                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                            ) {
                                Icon(Icons.Rounded.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("全部清空")
                            }
                        } else {
                            Text("还没有放行任何发件人。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f))
                        }
                    }
                }
            }

            // Logout card
            item(key = "logout") {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(KhavitIcons.Logout, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("退出登录", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        }
                        Text(
                            text = "退出后本地加密保存的凭据会被清除，${auth.user} 的邮件与草稿仍保留在服务器上。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Button(
                            onClick = { showLogoutConfirm = true },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.error,
                                contentColor = MaterialTheme.colorScheme.onError,
                            ),
                        ) {
                            Text("退出当前账号")
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }

    if (showLogoutConfirm) {
        ConfirmDialog(
            title = "退出登录？",
            description = "会话凭据会从本机清除，草稿保存在服务器上不会丢失。",
            confirmLabel = "退出",
            destructive = true,
            onConfirm = {
                showLogoutConfirm = false
                onLogout()
            },
            onDismiss = { showLogoutConfirm = false },
        )
    }
}
