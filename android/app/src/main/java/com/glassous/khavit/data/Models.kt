package com.glassous.khavit.data

import org.json.JSONArray
import org.json.JSONObject

data class JmapAccount(
    val id: String,
    val name: String,
    val isPersonal: Boolean,
    val isReadOnly: Boolean,
    val accountCapabilities: Set<String>,
)

data class JmapSession(
    val apiUrl: String,
    val uploadUrl: String,
    val downloadUrl: String,
    val username: String,
    val accounts: Map<String, JmapAccount>,
    val primaryAccounts: Map<String, String>,
    val capabilities: Set<String>,
    val state: String? = null,
)

data class UploadResult(
    val accountId: String,
    val blobId: String,
    val type: String,
    val size: Long,
)

data class Mailbox(
    val id: String,
    val name: String,
    val parentId: String? = null,
    val role: String? = null,
    val sortOrder: Int = 0,
    val totalEmails: Int = 0,
    val unreadEmails: Int = 0,
    val totalThreads: Int = 0,
    val unreadThreads: Int = 0,
)

data class EmailAddress(
    val name: String? = null,
    val email: String,
) {
    fun toJson(): JSONObject = JSONObject().apply {
        if (!name.isNullOrBlank()) put("name", name)
        put("email", email)
    }

    companion object {
        fun fromJson(obj: JSONObject): EmailAddress = EmailAddress(
            name = obj.optString("name").takeIf { it.isNotBlank() && it != "null" },
            email = obj.optString("email"),
        )

        fun listFromJson(arr: JSONArray?): List<EmailAddress> {
            if (arr == null) return emptyList()
            return List(arr.length()) { i -> fromJson(arr.getJSONObject(i)) }
                .filter { it.email.isNotBlank() }
        }
    }
}

data class BodyPart(
    val partId: String?,
    val blobId: String?,
    val size: Long,
    val name: String?,
    val type: String,
    val charset: String?,
    val disposition: String?,
    val cid: String?,
    val subParts: List<BodyPart> = emptyList(),
)

data class BodyValue(
    val value: String,
    val isEncodingProblem: Boolean = false,
    val isTruncated: Boolean = false,
)

data class Attachment(
    val partId: String,
    val blobId: String,
    val size: Long,
    val name: String?,
    val type: String,
    val disposition: String?,
    val cid: String?,
)

data class Email(
    val id: String,
    val threadId: String,
    val mailboxIds: Map<String, Boolean>,
    val keywords: Map<String, Boolean>,
    val from: List<EmailAddress> = emptyList(),
    val to: List<EmailAddress> = emptyList(),
    val cc: List<EmailAddress> = emptyList(),
    val bcc: List<EmailAddress> = emptyList(),
    val replyTo: List<EmailAddress> = emptyList(),
    val subject: String? = null,
    val sentAt: String? = null,
    val receivedAt: String? = null,
    val size: Long = 0,
    val preview: String = "",
    val hasAttachment: Boolean = false,
    val messageId: List<String> = emptyList(),
    val inReplyTo: List<String> = emptyList(),
    val references: List<String> = emptyList(),
    val bodyValues: Map<String, BodyValue> = emptyMap(),
    val attachments: List<Attachment> = emptyList(),
    val htmlBody: List<BodyPart> = emptyList(),
    val textBody: List<BodyPart> = emptyList(),
) {
    val isSeen: Boolean get() = keywords["\$seen"] == true
    val isStarred: Boolean get() = keywords["\$flagged"] == true
    val isDraft: Boolean get() = keywords["\$draft"] == true
    val displayTime: String? get() = receivedAt ?: sentAt
}

data class Identity(
    val id: String,
    val name: String,
    val email: String,
    val textSignature: String = "",
    val htmlSignature: String = "",
)

data class OutgoingAttachment(
    val blobId: String,
    val type: String,
    val name: String,
    val size: Long = 0,
)

data class OutgoingEmail(
    val from: List<EmailAddress> = emptyList(),
    val to: List<EmailAddress> = emptyList(),
    val cc: List<EmailAddress> = emptyList(),
    val bcc: List<EmailAddress> = emptyList(),
    val subject: String = "",
    val text: String = "",
    val html: String? = null,
    val attachments: List<OutgoingAttachment> = emptyList(),
    val inReplyTo: List<String> = emptyList(),
    val references: List<String> = emptyList(),
)

data class ListEmailsResult(
    val emails: List<Email>,
    val total: Int,
    val position: Int,
    val queryState: String,
    val hasMore: Boolean,
)

enum class MailFilter(val label: String) {
    ALL("全部"),
    UNREAD("未读"),
    STARRED("星标"),
}

enum class ThemeMode(val key: String, val label: String) {
    LIGHT("light", "浅色"),
    DARK("dark", "深色"),
    SYSTEM("system", "跟随系统"),
    ;

    companion object {
        fun fromKey(key: String?): ThemeMode = entries.firstOrNull { it.key == key } ?: SYSTEM
    }
}

enum class ComposeMode(val title: String) {
    NEW("撰写邮件"),
    REPLY("回复"),
    REPLY_ALL("回复全部"),
    FORWARD("转发"),
}

enum class AdminSection(val label: String) {
    DOMAINS("域名"),
    ACCOUNTS("邮箱账号"),
}

/* ---------------- 管理 API 对象（urn:stalwart:jmap） ---------------- */

data class EmailAlias(
    val enable: Boolean = true,
    val name: String,
    val domainId: String,
    val description: String? = null,
)

data class AccountQuotas(
    val maxDiskQuota: Long = 0,
    val maxEmails: Long = 0,
)

data class AccountRecord(
    val id: String,
    val type: String,
    val name: String,
    val domainId: String,
    val emailAddress: String? = null,
    val roleType: String = "User",
    val quotas: AccountQuotas = AccountQuotas(),
    val aliases: Map<String, EmailAlias> = emptyMap(),
    val description: String? = null,
    val locale: String? = null,
    val timeZone: String? = null,
    val usedDiskQuota: Long = 0,
    val createdAt: String? = null,
)

data class DomainRecord(
    val id: String,
    val name: String,
    val enable: Boolean,
    val description: String? = null,
    val createdAt: String? = null,
    val dnsZoneFile: String = "",
)

data class CreateAccountInput(
    val name: String,
    val domainId: String,
    val password: String,
    val quotaBytes: Long = 0,
    val description: String? = null,
    val aliases: List<String> = emptyList(),
)

data class MethodCall(
    val name: String,
    val args: JSONObject,
    val callId: String,
) {
    fun toJsonArray(): JSONArray = JSONArray().apply {
        put(name)
        put(args)
        put(callId)
    }
}

data class MethodResponse(
    val name: String,
    val args: JSONObject,
    val callId: String,
)

data class JmapResponse(
    val methodResponses: List<MethodResponse>,
    val sessionState: String? = null,
)
