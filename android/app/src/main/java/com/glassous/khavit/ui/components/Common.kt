package com.glassous.khavit.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.glassous.glescompose.dialog.LiquidGlassAlertDialog
import com.glassous.glescompose.motion.pressClickable
import com.glassous.khavit.data.AuthVerdict
import com.glassous.khavit.data.Email
import com.glassous.khavit.data.EmailAuthResults
import com.glassous.khavit.data.Mailbox
import com.glassous.khavit.ui.theme.KhavitColors
import com.glassous.khavit.util.Format
import com.glassous.khavit.util.I18n

/**
 * 真实品牌标记：与 Web 端 BrandMark.vue 及启动器图标同一套「Kv」路径。
 * K 使用自上而下的渐变描边，v 使用同色 68% 不透明度形成前后层次。
 */
@Composable
fun KhavitBrandMark(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
) {
    Canvas(modifier = modifier) {
        val sx = size.width / 24f
        val sy = size.height / 24f
        val strokeW = 2.8f * minOf(sx, sy)
        val grad = Brush.linearGradient(
            colors = listOf(color, color.copy(alpha = 0.78f)),
            start = Offset(4f * sx, 3f * sy),
            end = Offset(14f * sx, 21f * sy),
        )
        val kStroke = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val kPath = Path().apply {
            moveTo(3.6f * sx, 4.4f * sy)
            lineTo(3.6f * sx, 19.6f * sy)
            moveTo(12.4f * sx, 4.4f * sy)
            lineTo(3.8f * sx, 12.2f * sy)
            moveTo(5.2f * sx, 10.4f * sy)
            lineTo(12.6f * sx, 19.6f * sy)
        }
        drawPath(path = kPath, brush = grad, style = kStroke)

        val vPath = Path().apply {
            moveTo(14f * sx, 11f * sy)
            lineTo(17.3f * sx, 19.6f * sy)
            lineTo(20.6f * sx, 11f * sy)
        }
        drawPath(
            path = vPath,
            color = color.copy(alpha = 0.68f),
            style = kStroke,
        )
    }
}

@Composable
fun SenderAvatar(
    label: String,
    seed: String = label,
    size: Dp = 40.dp,
) {
    val bg = KhavitColors.AvatarPalette[Format.avatarColorIndex(seed)]
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(bg.copy(alpha = 0.16f)),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = Format.avatarInitial(label),
            color = bg,
            fontWeight = FontWeight.SemiBold,
            fontSize = (size.value * 0.4f).sp,
        )
    }
}

fun mailboxIcon(role: String?): ImageVector = when (role?.trim()?.lowercase()) {
    "inbox" -> KhavitIcons.Inbox
    "drafts" -> KhavitIcons.Drafts
    "sent" -> Icons.Rounded.Send
    "junk" -> KhavitIcons.Junk
    "trash" -> Icons.Rounded.Delete
    "archive" -> KhavitIcons.Archive
    else -> KhavitIcons.Folder
}

@Composable
fun ConfirmDialog(
    title: String,
    description: String,
    confirmLabel: String,
    destructive: Boolean = false,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    LiquidGlassAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold) },
        text = { Text(description, style = MaterialTheme.typography.bodyMedium) },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                colors = if (destructive) {
                    ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                } else {
                    ButtonDefaults.textButtonColors()
                },
            ) {
                Text(confirmLabel, fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        },
    )
}

@Composable
fun MoveFolderDialog(
    mailboxes: List<Mailbox>,
    currentMailboxId: String,
    onSelect: (Mailbox) -> Unit,
    onDismiss: () -> Unit,
) {
    val targets = mailboxes.filter { it.id != currentMailboxId }
    LiquidGlassAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("移动到文件夹", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold) },
        text = {
            if (targets.isEmpty()) {
                Text("没有其他可用文件夹", style = MaterialTheme.typography.bodyMedium)
            } else {
                LazyColumn(modifier = Modifier.heightIn(max = 320.dp)) {
                    items(targets, key = { it.id }) { box ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .pressClickable { onSelect(box) }
                                .padding(horizontal = 12.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = mailboxIcon(box.role),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = I18n.mailboxLabel(box),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                            if (box.unreadEmails > 0) {
                                Text(
                                    text = box.unreadEmails.toString(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("关闭") }
        },
    )
}

@Composable
fun LabelTagsDialog(
    email: Email,
    mailboxes: List<Mailbox>,
    onToggle: (Mailbox) -> Unit,
    onDismiss: () -> Unit,
) {
    val customBoxes = mailboxes.filter { !it.isSystem }
    LiquidGlassAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("管理标签", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold) },
        text = {
            if (customBoxes.isEmpty()) {
                Text("暂无自定义文件夹/标签，可先在侧栏创建。", style = MaterialTheme.typography.bodyMedium)
            } else {
                LazyColumn(modifier = Modifier.heightIn(max = 280.dp)) {
                    items(customBoxes, key = { it.id }) { box ->
                        val active = email.mailboxIds[box.id] == true
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onToggle(box) }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = KhavitIcons.Label,
                                contentDescription = null,
                                tint = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = I18n.mailboxLabel(box),
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f),
                            )
                            if (active) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = "已选中",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("完成") }
        },
    )
}

@Composable
fun FolderEditorDialog(
    initialName: String = "",
    title: String,
    confirmLabel: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember(initialName) { mutableStateOf(initialName) }
    LiquidGlassAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("文件夹名称") },
                placeholder = { Text("例如：工作、账单") },
                singleLine = true,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(name.trim()) },
                enabled = name.isNotBlank(),
            ) { Text(confirmLabel) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AuthBadgeRow(
    authResults: EmailAuthResults,
    modifier: Modifier = Modifier,
) {
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        AuthPill("SPF", authResults.spf)
        AuthPill("DKIM", authResults.dkim)
        AuthPill("DMARC", authResults.dmarc)
    }
}

@Composable
private fun AuthPill(label: String, verdict: AuthVerdict) {
    if (verdict == AuthVerdict.NONE) return
    val (bg, fg, icon) = when (verdict) {
        AuthVerdict.PASS -> Triple(
            KhavitColors.Teal.copy(alpha = 0.14f),
            KhavitColors.Teal,
            KhavitIcons.Shield,
        )
        AuthVerdict.SOFTFAIL -> Triple(
            KhavitColors.Amber.copy(alpha = 0.16f),
            KhavitColors.Amber,
            KhavitIcons.ShieldWarn,
        )
        AuthVerdict.FAIL -> Triple(
            MaterialTheme.colorScheme.errorContainer,
            MaterialTheme.colorScheme.error,
            KhavitIcons.ShieldWarn,
        )
        AuthVerdict.NONE -> return
    }
    val text = when (verdict) {
        AuthVerdict.PASS -> "$label 通过"
        AuthVerdict.SOFTFAIL -> "$label 待定"
        AuthVerdict.FAIL -> "$label 失败"
        AuthVerdict.NONE -> label
    }
    Surface(
        color = bg,
        shape = RoundedCornerShape(8.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(13.dp))
            Text(text, style = MaterialTheme.typography.labelSmall, color = fg, fontWeight = FontWeight.Medium)
        }
    }
}
