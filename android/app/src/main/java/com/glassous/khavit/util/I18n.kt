package com.glassous.khavit.util

import com.glassous.khavit.data.JmapException
import com.glassous.khavit.data.Mailbox

object I18n {
    private val CJK = Regex("[\\u4e00-\\u9fff]")

    private val ROLE_LABELS = mapOf(
        "inbox" to "收件箱",
        "drafts" to "草稿箱",
        "sent" to "已发送",
        "junk" to "垃圾邮件",
        "trash" to "已删除",
        "archive" to "归档",
        "outbox" to "发件箱",
        "templates" to "模板",
        "snoozed" to "稍后处理",
        "important" to "重要",
        "flagged" to "星标",
        "all" to "全部邮件",
    )

    private val ROLE_ORDER = listOf("inbox", "drafts", "sent", "junk", "trash", "archive")

    private val NAME_LABELS = mapOf(
        "inbox" to "收件箱",
        "sent" to "已发送",
        "sentitems" to "已发送",
        "drafts" to "草稿箱",
        "junk" to "垃圾邮件",
        "junkmail" to "垃圾邮件",
        "spam" to "垃圾邮件",
        "trash" to "已删除",
        "deleteditems" to "已删除",
        "deleted" to "已删除",
        "archive" to "归档",
        "archives" to "归档",
    )

    private val ERROR_LABELS = mapOf(
        "unauthorized" to "登录状态已失效，请重新登录",
        "forbidden" to "没有权限执行该操作",
        "invalidCredentials" to "邮箱地址或密码不正确",
        "unknownMethod" to "服务端不支持该操作",
        "unknownCapability" to "服务端缺少所需能力，请确认版本",
        "invalidArguments" to "请求参数不合法",
        "invalidProperties" to "提交的字段不合法",
        "invalidPatch" to "提交的字段值不合法",
        "accountNotFound" to "账号不存在",
        "accountNotSupportedByMethod" to "该账号不支持此操作",
        "accountReadOnly" to "账号处于只读状态",
        "requestTooLarge" to "请求内容过大",
        "stateMismatch" to "数据已更新，请刷新后重试",
        "rateLimit" to "操作过于频繁，请稍后再试",
        "overQuota" to "邮箱容量已满",
        "tooLarge" to "内容超出大小限制",
        "notFound" to "找不到对应的数据",
        "blobNotFound" to "附件已不存在，可能已被清理",
        "serverUnavailable" to "邮件服务暂时不可用，请稍后重试",
        "serverFail" to "邮件服务内部错误",
        "serverBusy" to "邮件服务繁忙，请稍后重试",
        "network" to "网络连接失败，请检查网络与服务器",
        "empty" to "服务端没有返回任何结果",
        "http" to "请求被服务器拒绝",
        "upload" to "附件上传失败",
        "download" to "附件下载失败",
        "unknown" to "邮件服务返回了未知错误",
    )

    private val FIELD_LABELS = mapOf(
        "name" to "账号名",
        "domainId" to "域名",
        "credentials" to "密码",
        "quotas" to "容量配额",
        "aliases" to "别名",
        "description" to "备注",
        "locale" to "语言",
        "timeZone" to "时区",
        "subject" to "主题",
        "to" to "收件人",
        "cc" to "抄送",
        "bcc" to "密送",
        "from" to "发件人",
        "textBody" to "正文",
        "htmlBody" to "正文",
        "mailboxIds" to "所在文件夹",
        "keywords" to "标记",
        "attachments" to "附件",
    )

    fun isChinese(text: String?): Boolean = !text.isNullOrBlank() && CJK.containsMatchIn(text)

    fun mailboxLabel(mailbox: Mailbox?): String {
        if (mailbox == null) return "收件箱"
        val role = mailbox.role?.trim()?.lowercase()
        if (!role.isNullOrBlank() && ROLE_LABELS.containsKey(role)) return ROLE_LABELS[role]!!
        val name = mailbox.name.trim()
        if (name.isBlank()) return "未命名文件夹"
        val key = name.lowercase().replace(Regex("\\s+"), "")
        return NAME_LABELS[key] ?: ROLE_LABELS[key] ?: name
    }

    fun roleOrder(role: String?): Int {
        val idx = ROLE_ORDER.indexOf(role?.trim()?.lowercase().orEmpty())
        return if (idx == -1) ROLE_ORDER.size else idx
    }

    fun fieldLabel(field: String?, fallback: String = "字段"): String {
        val key = field?.trim().orEmpty()
        return FIELD_LABELS[key] ?: if (isChinese(key)) key else fallback
    }

    fun translateFailure(type: String?, description: String?): String {
        if (isChinese(description)) return description!!.trim()
        if (!type.isNullOrBlank() && ERROR_LABELS.containsKey(type)) return ERROR_LABELS[type]!!
        if (isChinese(type)) return type!!.trim()
        return "操作失败，请稍后重试"
    }

    fun describeError(err: Throwable?, fallback: String = "操作失败，请稍后重试"): String {
        if (err == null) return fallback
        if (err is JmapException) {
            return if (isChinese(err.message)) err.message else translateFailure(err.type, err.detail)
        }
        val msg = err.message
        if (isChinese(msg)) return msg!!.trim()
        val lower = msg?.lowercase().orEmpty()
        return when {
            lower.contains("timeout") || lower.contains("timed out") -> "请求超时，请重试"
            lower.contains("unable to resolve host") || lower.contains("failed to connect") -> "网络连接失败，请检查网络与服务器"
            else -> fallback
        }
    }
}
