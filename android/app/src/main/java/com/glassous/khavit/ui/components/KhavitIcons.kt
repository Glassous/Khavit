package com.glassous.khavit.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * 精简本地矢量图标集，替代数 MB 的 material-icons-extended 依赖。
 * 与 material-icons-core 搭配使用，仅收录应用实际用到的图标。
 */
object KhavitIcons {

    private fun icon(
        name: String,
        autoMirror: Boolean = false,
        block: ImageVector.Builder.() -> Unit,
    ): ImageVector = ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
        autoMirror = autoMirror,
    ).apply(block).build()

    private fun ImageVector.Builder.fillPath(pathData: String) {
        path(fill = SolidColor(Color.Black)) {
            // Helper unused; see stroke icons below or parse simple paths
        }
    }

    private fun strokeIcon(
        name: String,
        autoMirror: Boolean = false,
        draw: ImageVector.Builder.() -> Unit,
    ): ImageVector = icon(name, autoMirror, draw)

    private fun ImageVector.Builder.stroke(
        strokeWidth: Float = 2f,
        commands: androidx.compose.ui.graphics.vector.PathBuilder.() -> Unit,
    ) {
        path(
            fill = null,
            stroke = SolidColor(Color.Black),
            strokeLineWidth = strokeWidth,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            pathBuilder = commands,
        )
    }

    val Inbox: ImageVector by lazy {
        strokeIcon("Inbox") {
            stroke {
                moveTo(3f, 13f); lineTo(5.5f, 5.5f); curveTo(5.8f, 4.6f, 6.6f, 4f, 7.5f, 4f)
                lineTo(16.5f, 4f); curveTo(17.4f, 4f, 18.2f, 4.6f, 18.5f, 5.5f); lineTo(21f, 13f)
                lineTo(21f, 18f); curveTo(21f, 19.1f, 20.1f, 20f, 19f, 20f); lineTo(5f, 20f)
                curveTo(3.9f, 20f, 3f, 19.1f, 3f, 18f); close()
            }
            stroke {
                moveTo(3f, 13f); lineTo(8f, 13f); lineTo(9.5f, 15.5f); lineTo(14.5f, 15.5f)
                lineTo(16f, 13f); lineTo(21f, 13f)
            }
        }
    }

    val Drafts: ImageVector by lazy {
        strokeIcon("Drafts") {
            stroke {
                moveTo(4f, 9f); lineTo(12f, 4f); lineTo(20f, 9f); lineTo(20f, 19f)
                curveTo(20f, 19.6f, 19.6f, 20f, 19f, 20f); lineTo(5f, 20f)
                curveTo(4.4f, 20f, 4f, 19.6f, 4f, 19f); close()
            }
            stroke { moveTo(4f, 9f); lineTo(12f, 14f); lineTo(20f, 9f) }
        }
    }

    val Archive: ImageVector by lazy {
        strokeIcon("Archive") {
            stroke {
                moveTo(3f, 5f); lineTo(21f, 5f); lineTo(21f, 8.5f); lineTo(3f, 8.5f); close()
            }
            stroke {
                moveTo(5f, 8.5f); lineTo(5f, 18f); curveTo(5f, 19.1f, 5.9f, 20f, 7f, 20f)
                lineTo(17f, 20f); curveTo(18.1f, 20f, 19f, 19.1f, 19f, 18f); lineTo(19f, 8.5f)
            }
            stroke { moveTo(10f, 12.5f); lineTo(14f, 12.5f) }
        }
    }

    val Junk: ImageVector by lazy {
        strokeIcon("Junk") {
            stroke {
                moveTo(12f, 3.5f); lineTo(20.5f, 18.5f); curveTo(20.9f, 19.2f, 20.4f, 20f, 19.6f, 20f)
                lineTo(4.4f, 20f); curveTo(3.6f, 20f, 3.1f, 19.2f, 3.5f, 18.5f); close()
            }
            stroke { moveTo(12f, 9.5f); lineTo(12f, 13.5f) }
            stroke(2.4f) { moveTo(12f, 16.5f); lineTo(12f, 16.6f) }
        }
    }

    val Folder: ImageVector by lazy {
        strokeIcon("Folder") {
            stroke {
                moveTo(3f, 7f); curveTo(3f, 5.9f, 3.9f, 5f, 5f, 5f); lineTo(9.5f, 5f)
                lineTo(11.5f, 7.5f); lineTo(19f, 7.5f); curveTo(20.1f, 7.5f, 21f, 8.4f, 21f, 9.5f)
                lineTo(21f, 17.5f); curveTo(21f, 18.6f, 20.1f, 19.5f, 19f, 19.5f)
                lineTo(5f, 19.5f); curveTo(3.9f, 19.5f, 3f, 18.6f, 3f, 17.5f); close()
            }
        }
    }

    val CreateFolder: ImageVector by lazy {
        strokeIcon("CreateFolder") {
            stroke {
                moveTo(3f, 7f); curveTo(3f, 5.9f, 3.9f, 5f, 5f, 5f); lineTo(9.5f, 5f)
                lineTo(11.5f, 7.5f); lineTo(19f, 7.5f); curveTo(20.1f, 7.5f, 21f, 8.4f, 21f, 9.5f)
                lineTo(21f, 17.5f); curveTo(21f, 18.6f, 20.1f, 19.5f, 19f, 19.5f)
                lineTo(5f, 19.5f); curveTo(3.9f, 19.5f, 3f, 18.6f, 3f, 17.5f); close()
            }
            stroke { moveTo(12f, 11f); lineTo(12f, 16f); moveTo(9.5f, 13.5f); lineTo(14.5f, 13.5f) }
        }
    }

    val AttachFile: ImageVector by lazy {
        strokeIcon("AttachFile") {
            stroke {
                moveTo(16.5f, 6.5f); lineTo(8.5f, 14.5f)
                curveTo(7.4f, 15.6f, 7.4f, 17.4f, 8.5f, 18.5f)
                curveTo(9.6f, 19.6f, 11.4f, 19.6f, 12.5f, 18.5f)
                lineTo(19.5f, 11.5f)
                curveTo(21.4f, 9.6f, 21.4f, 6.4f, 19.5f, 4.5f)
                curveTo(17.6f, 2.6f, 14.4f, 2.6f, 12.5f, 4.5f)
                lineTo(5.5f, 11.5f)
            }
        }
    }

    val Reply: ImageVector by lazy {
        strokeIcon("Reply", autoMirror = true) {
            stroke { moveTo(9f, 8f); lineTo(4f, 12.5f); lineTo(9f, 17f) }
            stroke {
                moveTo(4f, 12.5f); lineTo(13f, 12.5f)
                curveTo(16.9f, 12.5f, 20f, 15.1f, 20f, 18.5f)
            }
        }
    }

    val ReplyAll: ImageVector by lazy {
        strokeIcon("ReplyAll", autoMirror = true) {
            stroke { moveTo(7.5f, 8f); lineTo(3f, 12.5f); lineTo(7.5f, 17f) }
            stroke { moveTo(11.5f, 8f); lineTo(7f, 12.5f); lineTo(11.5f, 17f) }
            stroke {
                moveTo(7f, 12.5f); lineTo(13.5f, 12.5f)
                curveTo(17.1f, 12.5f, 20f, 15.1f, 20f, 18.5f)
            }
        }
    }

    val Forward: ImageVector by lazy {
        strokeIcon("Forward", autoMirror = true) {
            stroke { moveTo(15f, 8f); lineTo(20f, 12.5f); lineTo(15f, 17f) }
            stroke {
                moveTo(20f, 12.5f); lineTo(11f, 12.5f)
                curveTo(7.1f, 12.5f, 4f, 15.1f, 4f, 18.5f)
            }
        }
    }

    val MoveToFolder: ImageVector by lazy {
        strokeIcon("MoveToFolder", autoMirror = true) {
            stroke {
                moveTo(3f, 7f); curveTo(3f, 5.9f, 3.9f, 5f, 5f, 5f); lineTo(9.5f, 5f)
                lineTo(11.5f, 7.5f); lineTo(19f, 7.5f); curveTo(20.1f, 7.5f, 21f, 8.4f, 21f, 9.5f)
                lineTo(21f, 17.5f); curveTo(21f, 18.6f, 20.1f, 19.5f, 19f, 19.5f)
                lineTo(5f, 19.5f); curveTo(3.9f, 19.5f, 3f, 18.6f, 3f, 17.5f); close()
            }
            stroke { moveTo(10f, 13.5f); lineTo(15.5f, 13.5f); moveTo(13f, 11f); lineTo(15.5f, 13.5f); lineTo(13f, 16f) }
        }
    }

    val Label: ImageVector by lazy {
        strokeIcon("Label") {
            stroke {
                moveTo(4f, 7f); lineTo(14.5f, 7f); lineTo(20f, 12f); lineTo(14.5f, 17f); lineTo(4f, 17f); close()
            }
            stroke(2.2f) { moveTo(8f, 12f); lineTo(8.1f, 12f) }
        }
    }

    val Download: ImageVector by lazy {
        strokeIcon("Download") {
            stroke { moveTo(12f, 4f); lineTo(12f, 15f) }
            stroke { moveTo(7.5f, 10.5f); lineTo(12f, 15f); lineTo(16.5f, 10.5f) }
            stroke { moveTo(4f, 19f); lineTo(20f, 19f) }
        }
    }

    val Upload: ImageVector by lazy {
        strokeIcon("Upload") {
            stroke { moveTo(12f, 16f); lineTo(12f, 5f) }
            stroke { moveTo(7.5f, 9.5f); lineTo(12f, 5f); lineTo(16.5f, 9.5f) }
            stroke { moveTo(4f, 19f); lineTo(20f, 19f) }
        }
    }

    val MarkRead: ImageVector by lazy {
        strokeIcon("MarkRead") {
            stroke { moveTo(4f, 7f); lineTo(12f, 12.5f); lineTo(20f, 7f) }
            stroke { moveTo(4f, 7f); lineTo(4f, 18f); lineTo(12f, 18f) }
            stroke { moveTo(20f, 7f); lineTo(20f, 12f) }
            stroke { moveTo(14f, 16.5f); lineTo(16.2f, 18.7f); lineTo(20.5f, 14.5f) }
        }
    }

    val MarkUnread: ImageVector by lazy {
        strokeIcon("MarkUnread") {
            stroke {
                moveTo(4f, 8f); lineTo(18f, 8f); lineTo(18f, 19f); lineTo(4f, 19f); close()
            }
            stroke { moveTo(4f, 8f); lineTo(11f, 13f); lineTo(18f, 8f) }
            stroke(2.6f) { moveTo(19f, 6f); lineTo(19.1f, 6f) }
        }
    }

    val StarOutline: ImageVector by lazy {
        strokeIcon("StarOutline") {
            stroke {
                moveTo(12f, 3.5f); lineTo(14.7f, 9f); lineTo(20.7f, 9.8f); lineTo(16.3f, 14f)
                lineTo(17.4f, 20f); lineTo(12f, 17.1f); lineTo(6.6f, 20f); lineTo(7.7f, 14f)
                lineTo(3.3f, 9.8f); lineTo(9.3f, 9f); close()
            }
        }
    }

    val SelectAll: ImageVector by lazy {
        strokeIcon("SelectAll") {
            stroke { moveTo(4f, 6f); lineTo(4f, 4f); lineTo(6f, 4f) }
            stroke { moveTo(18f, 4f); lineTo(20f, 4f); lineTo(20f, 6f) }
            stroke { moveTo(20f, 18f); lineTo(20f, 20f); lineTo(18f, 20f) }
            stroke { moveTo(6f, 20f); lineTo(4f, 20f); lineTo(4f, 18f) }
            stroke { moveTo(8.5f, 12.2f); lineTo(11f, 14.7f); lineTo(15.8f, 9.5f) }
        }
    }

    val Copy: ImageVector by lazy {
        strokeIcon("Copy") {
            stroke { moveTo(8f, 8f); lineTo(19f, 8f); lineTo(19f, 19f); lineTo(8f, 19f); close() }
            stroke { moveTo(16f, 8f); lineTo(16f, 5f); lineTo(5f, 5f); lineTo(5f, 16f); lineTo(8f, 16f) }
        }
    }

    val Key: ImageVector by lazy {
        strokeIcon("Key") {
            stroke {
                moveTo(11f, 12f); curveTo(11f, 14.2f, 9.2f, 16f, 7f, 16f)
                curveTo(4.8f, 16f, 3f, 14.2f, 3f, 12f); curveTo(3f, 9.8f, 4.8f, 8f, 7f, 8f)
                curveTo(9.2f, 8f, 11f, 9.8f, 11f, 12f); close()
            }
            stroke { moveTo(11f, 12f); lineTo(21f, 12f); moveTo(17f, 12f); lineTo(17f, 15f); moveTo(20f, 12f); lineTo(20f, 15f) }
        }
    }

    val Shield: ImageVector by lazy {
        strokeIcon("Shield") {
            stroke {
                moveTo(12f, 3f); lineTo(19f, 6f); lineTo(19f, 11.5f)
                curveTo(19f, 16f, 16f, 19.3f, 12f, 21f)
                curveTo(8f, 19.3f, 5f, 16f, 5f, 11.5f); lineTo(5f, 6f); close()
            }
            stroke { moveTo(9f, 12f); lineTo(11.2f, 14.2f); lineTo(15.2f, 10f) }
        }
    }

    val ShieldWarn: ImageVector by lazy {
        strokeIcon("ShieldWarn") {
            stroke {
                moveTo(12f, 3f); lineTo(19f, 6f); lineTo(19f, 11.5f)
                curveTo(19f, 16f, 16f, 19.3f, 12f, 21f)
                curveTo(8f, 19.3f, 5f, 16f, 5f, 11.5f); lineTo(5f, 6f); close()
            }
            stroke { moveTo(12f, 8.5f); lineTo(12f, 13f) }
            stroke(2.4f) { moveTo(12f, 16f); lineTo(12f, 16.1f) }
        }
    }

    val Visibility: ImageVector by lazy {
        strokeIcon("Visibility") {
            stroke {
                moveTo(2.5f, 12f); curveTo(5f, 7.5f, 8.3f, 5.5f, 12f, 5.5f)
                curveTo(15.7f, 5.5f, 19f, 7.5f, 21.5f, 12f)
                curveTo(19f, 16.5f, 15.7f, 18.5f, 12f, 18.5f)
                curveTo(8.3f, 18.5f, 5f, 16.5f, 2.5f, 12f); close()
            }
            stroke {
                moveTo(14.5f, 12f); curveTo(14.5f, 13.4f, 13.4f, 14.5f, 12f, 14.5f)
                curveTo(10.6f, 14.5f, 9.5f, 13.4f, 9.5f, 12f)
                curveTo(9.5f, 10.6f, 10.6f, 9.5f, 12f, 9.5f)
                curveTo(13.4f, 9.5f, 14.5f, 10.6f, 14.5f, 12f); close()
            }
        }
    }

    val VisibilityOff: ImageVector by lazy {
        strokeIcon("VisibilityOff") {
            stroke { moveTo(3f, 3f); lineTo(21f, 21f) }
            stroke {
                moveTo(10f, 6f); curveTo(10.7f, 5.8f, 11.3f, 5.7f, 12f, 5.7f)
                curveTo(15.7f, 5.7f, 19f, 7.7f, 21.5f, 12f)
                curveTo(20.6f, 13.6f, 19.5f, 15f, 18.2f, 16f)
            }
            stroke {
                moveTo(5.8f, 8f); curveTo(4.5f, 9f, 3.4f, 10.4f, 2.5f, 12f)
                curveTo(5f, 16.3f, 8.3f, 18.3f, 12f, 18.3f)
                curveTo(12.9f, 18.3f, 13.8f, 18.1f, 14.6f, 17.8f)
            }
        }
    }

    val Server: ImageVector by lazy {
        strokeIcon("Server") {
            stroke { moveTo(4f, 5f); lineTo(20f, 5f); lineTo(20f, 10f); lineTo(4f, 10f); close() }
            stroke { moveTo(4f, 14f); lineTo(20f, 14f); lineTo(20f, 19f); lineTo(4f, 19f); close() }
            stroke(2.4f) { moveTo(8f, 7.5f); lineTo(8.1f, 7.5f); moveTo(8f, 16.5f); lineTo(8.1f, 16.5f) }
        }
    }

    val Calendar: ImageVector by lazy {
        strokeIcon("Calendar") {
            stroke {
                moveTo(4f, 6f); lineTo(20f, 6f); lineTo(20f, 20f); lineTo(4f, 20f); close()
            }
            stroke { moveTo(4f, 10f); lineTo(20f, 10f) }
            stroke { moveTo(8f, 3.5f); lineTo(8f, 7f); moveTo(16f, 3.5f); lineTo(16f, 7f) }
        }
    }

    val Contacts: ImageVector by lazy {
        strokeIcon("Contacts") {
            stroke {
                moveTo(15f, 8.5f); curveTo(15f, 10.4f, 13.4f, 12f, 11.5f, 12f)
                curveTo(9.6f, 12f, 8f, 10.4f, 8f, 8.5f)
                curveTo(8f, 6.6f, 9.6f, 5f, 11.5f, 5f)
                curveTo(13.4f, 5f, 15f, 6.6f, 15f, 8.5f); close()
            }
            stroke {
                moveTo(5f, 19.5f); curveTo(5.8f, 16f, 8.4f, 14.2f, 11.5f, 14.2f)
                curveTo(14.6f, 14.2f, 17.2f, 16f, 18f, 19.5f)
            }
        }
    }

    val Drive: ImageVector by lazy {
        strokeIcon("Drive") {
            stroke {
                moveTo(6.5f, 18f); curveTo(4f, 18f, 2.5f, 16.2f, 2.5f, 14f)
                curveTo(2.5f, 12f, 3.9f, 10.4f, 5.8f, 10.1f)
                curveTo(6.3f, 7.1f, 8.9f, 5f, 12f, 5f)
                curveTo(15.3f, 5f, 18f, 7.4f, 18.4f, 10.6f)
                curveTo(20.1f, 10.9f, 21.5f, 12.4f, 21.5f, 14.3f)
                curveTo(21.5f, 16.3f, 19.9f, 18f, 17.8f, 18f); close()
            }
        }
    }

    val Rules: ImageVector by lazy {
        strokeIcon("Rules") {
            stroke { moveTo(4f, 7f); lineTo(20f, 7f) }
            stroke { moveTo(7f, 12f); lineTo(17f, 12f) }
            stroke { moveTo(10f, 17f); lineTo(14f, 17f) }
        }
    }

    val Schedule: ImageVector by lazy {
        strokeIcon("Schedule") {
            stroke {
                moveTo(20f, 12f); curveTo(20f, 16.4f, 16.4f, 20f, 12f, 20f)
                curveTo(7.6f, 20f, 4f, 16.4f, 4f, 12f); curveTo(4f, 7.6f, 7.6f, 4f, 12f, 4f)
                curveTo(16.4f, 4f, 20f, 7.6f, 20f, 12f); close()
            }
            stroke { moveTo(12f, 7.5f); lineTo(12f, 12.2f); lineTo(15.3f, 14.2f) }
        }
    }

    val Logout: ImageVector by lazy {
        strokeIcon("Logout", autoMirror = true) {
            stroke { moveTo(14f, 5f); lineTo(5f, 5f); lineTo(5f, 19f); lineTo(14f, 19f) }
            stroke { moveTo(10f, 12f); lineTo(20f, 12f) }
            stroke { moveTo(16.5f, 8.5f); lineTo(20f, 12f); lineTo(16.5f, 15.5f) }
        }
    }

    val Admin: ImageVector by lazy {
        strokeIcon("Admin") {
            stroke {
                moveTo(12f, 3f); lineTo(19f, 6f); lineTo(19f, 12f)
                curveTo(19f, 16.2f, 16f, 19.3f, 12f, 21f)
                curveTo(8f, 19.3f, 5f, 16.2f, 5f, 12f); lineTo(5f, 6f); close()
            }
            stroke { moveTo(12f, 9f); lineTo(12f, 15f); moveTo(9f, 12f); lineTo(15f, 12f) }
        }
    }

    val ExpandMore: ImageVector by lazy {
        strokeIcon("ExpandMore") {
            stroke { moveTo(6f, 9f); lineTo(12f, 15f); lineTo(18f, 9f) }
        }
    }

    val ExpandLess: ImageVector by lazy {
        strokeIcon("ExpandLess") {
            stroke { moveTo(6f, 15f); lineTo(12f, 9f); lineTo(18f, 15f) }
        }
    }

    val Globe: ImageVector by lazy {
        strokeIcon("Globe") {
            stroke {
                moveTo(20f, 12f); curveTo(20f, 16.4f, 16.4f, 20f, 12f, 20f)
                curveTo(7.6f, 20f, 4f, 16.4f, 4f, 12f); curveTo(4f, 7.6f, 7.6f, 4f, 12f, 4f)
                curveTo(16.4f, 4f, 20f, 7.6f, 20f, 12f); close()
            }
            stroke { moveTo(4f, 12f); lineTo(20f, 12f) }
            stroke {
                moveTo(12f, 4f); curveTo(14.8f, 7f, 14.8f, 17f, 12f, 20f)
                moveTo(12f, 4f); curveTo(9.2f, 7f, 9.2f, 17f, 12f, 20f)
            }
        }
    }

    val ImageOff: ImageVector by lazy {
        strokeIcon("ImageOff") {
            stroke { moveTo(3f, 3f); lineTo(21f, 21f) }
            stroke { moveTo(5f, 5f); lineTo(19f, 5f); lineTo(19f, 19f) }
            stroke { moveTo(5f, 9f); lineTo(5f, 19f); lineTo(15f, 19f) }
            stroke { moveTo(6f, 16f); lineTo(10f, 12f); lineTo(13f, 15f) }
        }
    }

    val Storage: ImageVector by lazy {
        strokeIcon("Storage") {
            stroke {
                moveTo(4f, 7f); curveTo(4f, 5.3f, 7.6f, 4f, 12f, 4f)
                curveTo(16.4f, 4f, 20f, 5.3f, 20f, 7f)
                curveTo(20f, 8.7f, 16.4f, 10f, 12f, 10f)
                curveTo(7.6f, 10f, 4f, 8.7f, 4f, 7f); close()
            }
            stroke {
                moveTo(4f, 7f); lineTo(4f, 17f); curveTo(4f, 18.7f, 7.6f, 20f, 12f, 20f)
                curveTo(16.4f, 20f, 20f, 18.7f, 20f, 17f); lineTo(20f, 7f)
            }
            stroke {
                moveTo(4f, 12f); curveTo(4f, 13.7f, 7.6f, 15f, 12f, 15f)
                curveTo(16.4f, 15f, 20f, 13.7f, 20f, 12f)
            }
        }
    }
}
