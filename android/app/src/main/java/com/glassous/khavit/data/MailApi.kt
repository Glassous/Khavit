package com.glassous.khavit.data

import com.glassous.khavit.util.I18n
import org.json.JSONArray
import org.json.JSONObject

object MailApi {

    private val LIST_PROPERTIES = listOf(
        "id", "threadId", "mailboxIds", "keywords",
        "from", "to", "subject", "receivedAt", "sentAt",
        "preview", "hasAttachment", "size",
    )

    private val READ_PROPERTIES = LIST_PROPERTIES + listOf(
        "blobId", "cc", "bcc", "replyTo", "messageId", "inReplyTo", "references",
        "headers", "header:Authentication-Results:asText", "header:Received-SPF:asText",
        "bodyStructure", "bodyValues", "attachments", "htmlBody", "textBody",
    )

    suspend fun getMailboxes(client: JmapClient, accountId: String): List<Mailbox> {
        val res = client.callOne(
            "Mailbox/get",
            JSONObject().apply {
                put("accountId", accountId)
                put("ids", JSONObject.NULL)
            },
            listOf(JMAP_CORE, JMAP_MAIL),
        )
        val arr = res.optJSONArray("list") ?: return emptyList()
        return List(arr.length()) { i -> parseMailbox(arr.getJSONObject(i)) }
    }

    suspend fun listEmails(
        client: JmapClient,
        accountId: String,
        mailboxId: String,
        limit: Int = 50,
        position: Int = 0,
        filter: MailFilter = MailFilter.ALL,
    ): ListEmailsResult {
        val filterObj = JSONObject().apply {
            put("inMailbox", mailboxId)
            when (filter) {
                MailFilter.UNREAD -> put("notKeyword", "\$seen")
                MailFilter.STARRED -> put("hasKeyword", "\$flagged")
                MailFilter.ALL -> Unit
            }
        }
        return queryAndGet(client, accountId, filterObj, limit, position)
    }

    suspend fun searchEmails(
        client: JmapClient,
        accountId: String,
        text: String,
        limit: Int = 50,
        position: Int = 0,
    ): ListEmailsResult {
        val filterObj = JSONObject().apply {
            put("text", text)
        }
        return queryAndGet(client, accountId, filterObj, limit, position)
    }

    private suspend fun queryAndGet(
        client: JmapClient,
        accountId: String,
        filterObj: JSONObject,
        limit: Int,
        position: Int,
    ): ListEmailsResult {
        val queryArgs = JSONObject().apply {
            put("accountId", accountId)
            put("filter", filterObj)
            put("sort", JSONArray().apply {
                put(JSONObject().apply {
                    put("property", "receivedAt")
                    put("isAscending", false)
                })
            })
            put("limit", limit)
            put("position", position)
            put("calculateTotal", true)
        }
        val getArgs = JSONObject().apply {
            put("accountId", accountId)
            put("#ids", JSONObject().apply {
                put("resultOf", "q")
                put("name", "Email/query")
                put("path", "/ids/*")
            })
            put("properties", JSONArray(LIST_PROPERTIES))
        }
        val res = client.callMany(
            listOf(
                MethodCall("Email/query", queryArgs, "q"),
                MethodCall("Email/get", getArgs, "g"),
            ),
            listOf(JMAP_CORE, JMAP_MAIL),
        )
        val qRes = res["q"]
        if (qRes != null && qRes.has("type") && !qRes.has("ids")) {
            val type = qRes.optString("type", "unknown")
            val desc = qRes.optString("description").takeIf { it.isNotBlank() && it != "null" }
            throw JmapException(type, "查询失败：${I18n.translateFailure(type, desc)}", detail = desc)
        }
        val listArr = res["g"]?.optJSONArray("list") ?: JSONArray()
        val emails = List(listArr.length()) { i -> parseEmail(listArr.getJSONObject(i)) }
        val total = qRes?.optInt("total", emails.size) ?: emails.size
        val nextPos = position + emails.size
        return ListEmailsResult(
            emails = emails,
            total = total,
            position = nextPos,
            queryState = qRes?.optString("queryState").orEmpty(),
            hasMore = nextPos < total,
        )
    }

    suspend fun getEmail(client: JmapClient, accountId: String, id: String): Email? {
        val res = client.callOne(
            "Email/get",
            JSONObject().apply {
                put("accountId", accountId)
                put("ids", JSONArray().put(id))
                put("properties", JSONArray(READ_PROPERTIES))
                put("fetchTextBodyValues", true)
                put("fetchHTMLBodyValues", true)
                put("maxBodyValueBytes", 600_000)
            },
            listOf(JMAP_CORE, JMAP_MAIL),
        )
        val arr = res.optJSONArray("list") ?: return null
        if (arr.length() == 0) return null
        return parseEmail(arr.getJSONObject(0))
    }

    suspend fun patchEmailKeywords(
        client: JmapClient,
        accountId: String,
        ids: List<String>,
        patch: Map<String, Boolean?>,
    ) {
        if (ids.isEmpty()) return
        val update = JSONObject()
        ids.forEach { id ->
            val paths = JSONObject()
            patch.forEach { (keyword, value) ->
                paths.put("keywords/$keyword", value ?: JSONObject.NULL)
            }
            update.put(id, paths)
        }
        val res = client.callOne(
            "Email/set",
            JSONObject().apply {
                put("accountId", accountId)
                put("update", update)
            },
            listOf(JMAP_CORE, JMAP_MAIL),
        )
        assertSetSucceeded(res, "更新邮件标记")
    }

    suspend fun markSeen(client: JmapClient, accountId: String, ids: List<String>, seen: Boolean = true) {
        patchEmailKeywords(client, accountId, ids, mapOf("\$seen" to seen))
    }

    suspend fun toggleStar(client: JmapClient, accountId: String, ids: List<String>, starred: Boolean) {
        patchEmailKeywords(client, accountId, ids, mapOf("\$flagged" to starred))
    }

    suspend fun moveEmails(
        client: JmapClient,
        accountId: String,
        ids: List<String>,
        targetMailboxId: String,
    ) {
        if (ids.isEmpty()) return
        val update = JSONObject()
        ids.forEach { id ->
            update.put(id, JSONObject().apply {
                put("mailboxIds", JSONObject().apply {
                    put(targetMailboxId, true)
                })
            })
        }
        val res = client.callOne(
            "Email/set",
            JSONObject().apply {
                put("accountId", accountId)
                put("update", update)
            },
            listOf(JMAP_CORE, JMAP_MAIL),
        )
        assertSetSucceeded(res, "移动邮件")
    }

    /** 返回 "moved" 或 "destroyed" */
    suspend fun deleteEmails(
        client: JmapClient,
        accountId: String,
        ids: List<String>,
        trashMailboxId: String?,
        currentMailboxId: String?,
    ): String {
        if (ids.isEmpty()) return "moved"
        if (!trashMailboxId.isNullOrBlank() && currentMailboxId != trashMailboxId) {
            moveEmails(client, accountId, ids, trashMailboxId)
            return "moved"
        }
        val res = client.callOne(
            "Email/set",
            JSONObject().apply {
                put("accountId", accountId)
                put("destroy", JSONArray(ids))
            },
            listOf(JMAP_CORE, JMAP_MAIL),
        )
        assertSetSucceeded(res, "删除邮件")
        return "destroyed"
    }

    /* --------------------- 自定义文件夹 / 标签（Mailbox/set） --------------------- */

    suspend fun createMailbox(
        client: JmapClient,
        accountId: String,
        name: String,
        parentId: String? = null,
    ): String {
        val payload = JSONObject().apply {
            put("name", name.trim())
            put("isSubscribed", true)
            if (!parentId.isNullOrBlank()) put("parentId", parentId)
        }
        val res = client.callOne(
            "Mailbox/set",
            JSONObject().apply {
                put("accountId", accountId)
                put("create", JSONObject().apply { put("mb", payload) })
            },
            listOf(JMAP_CORE, JMAP_MAIL),
        )
        val created = res.optJSONObject("created")?.optJSONObject("mb")
        if (created != null) return created.optString("id")
        val failure = res.optJSONObject("notCreated")?.optJSONObject("mb")
        val type = failure?.optString("type", "unknown") ?: "unknown"
        val desc = failure?.optString("description")?.takeIf { it.isNotBlank() && it != "null" }
        throw JmapException(type, "创建文件夹失败：${I18n.translateFailure(type, desc)}", detail = desc)
    }

    suspend fun renameMailbox(
        client: JmapClient,
        accountId: String,
        mailboxId: String,
        name: String,
    ) {
        val res = client.callOne(
            "Mailbox/set",
            JSONObject().apply {
                put("accountId", accountId)
                put("update", JSONObject().apply {
                    put(mailboxId, JSONObject().apply { put("name", name.trim()) })
                })
            },
            listOf(JMAP_CORE, JMAP_MAIL),
        )
        assertSetSucceeded(res, "重命名文件夹")
    }

    suspend fun deleteMailbox(
        client: JmapClient,
        accountId: String,
        mailboxId: String,
        onDestroyRemoveEmails: Boolean = false,
    ) {
        val res = client.callOne(
            "Mailbox/set",
            JSONObject().apply {
                put("accountId", accountId)
                put("destroy", JSONArray().put(mailboxId))
                put("onDestroyRemoveEmails", onDestroyRemoveEmails)
            },
            listOf(JMAP_CORE, JMAP_MAIL),
        )
        assertSetSucceeded(res, "删除文件夹")
    }

    /** 增量添加/移除邮件的某个文件夹（标签语义，支持一封邮件多标签） */
    suspend fun toggleEmailMailbox(
        client: JmapClient,
        accountId: String,
        ids: List<String>,
        mailboxId: String,
        present: Boolean,
    ) {
        if (ids.isEmpty()) return
        val update = JSONObject()
        ids.forEach { id ->
            update.put(id, JSONObject().apply {
                put("mailboxIds/$mailboxId", if (present) true else JSONObject.NULL)
            })
        }
        val res = client.callOne(
            "Email/set",
            JSONObject().apply {
                put("accountId", accountId)
                put("update", update)
            },
            listOf(JMAP_CORE, JMAP_MAIL),
        )
        assertSetSucceeded(res, "更新邮件标签")
    }

    /** 下载原始 RFC 5322 .eml 字节 */
    suspend fun downloadRawEmail(client: JmapClient, blobId: String, filename: String = "message.eml"): ByteArray =
        client.downloadBlob(blobId, filename, "message/rfc822")

    private fun assertSetSucceeded(res: JSONObject, action: String) {
        val failureObj = firstFailure(res.optJSONObject("notUpdated"))
            ?: firstFailure(res.optJSONObject("notDestroyed"))
            ?: return
        val type = failureObj.optString("type", "unknown")
        val desc = failureObj.optString("description").takeIf { it.isNotBlank() && it != "null" }
        val props = failureObj.optJSONArray("properties")?.let { arr ->
            List(arr.length()) { I18n.fieldLabel(arr.optString(it)) }.joinToString("、")
        }.orEmpty()
        val reason = I18n.translateFailure(type, desc)
        val msg = if (props.isNotBlank()) "${action}失败（$props）：$reason" else "${action}失败：$reason"
        throw JmapException(type, msg, detail = desc)
    }

    private fun firstFailure(obj: JSONObject?): JSONObject? {
        if (obj == null) return null
        val keys = obj.keys()
        return if (keys.hasNext()) obj.optJSONObject(keys.next()) else null
    }

    private fun parseMailbox(obj: JSONObject): Mailbox = Mailbox(
        id = obj.optString("id"),
        name = obj.optString("name"),
        parentId = obj.optString("parentId").takeIf { it.isNotBlank() && it != "null" },
        role = obj.optString("role").takeIf { it.isNotBlank() && it != "null" },
        sortOrder = obj.optInt("sortOrder", 0),
        totalEmails = obj.optInt("totalEmails", 0),
        unreadEmails = obj.optInt("unreadEmails", 0),
        totalThreads = obj.optInt("totalThreads", 0),
        unreadThreads = obj.optInt("unreadThreads", 0),
        isSubscribed = obj.optBoolean("isSubscribed", true),
    )

    private fun parseEmail(obj: JSONObject): Email {
        val mailboxIds = mutableMapOf<String, Boolean>()
        obj.optJSONObject("mailboxIds")?.let { m ->
            m.keys().forEach { k -> mailboxIds[k] = m.optBoolean(k, false) }
        }
        val keywords = mutableMapOf<String, Boolean>()
        obj.optJSONObject("keywords")?.let { kObj ->
            kObj.keys().forEach { k -> keywords[k] = kObj.optBoolean(k, false) }
        }
        val bodyValues = mutableMapOf<String, BodyValue>()
        obj.optJSONObject("bodyValues")?.let { bv ->
            bv.keys().forEach { k ->
                val vObj = bv.optJSONObject(k)
                if (vObj != null) {
                    bodyValues[k] = BodyValue(
                        value = vObj.optString("value"),
                        isEncodingProblem = vObj.optBoolean("isEncodingProblem", false),
                        isTruncated = vObj.optBoolean("isTruncated", false),
                    )
                }
            }
        }
        val attachmentsArr = obj.optJSONArray("attachments")
        val attachments = if (attachmentsArr != null) {
            List(attachmentsArr.length()) { i ->
                val a = attachmentsArr.getJSONObject(i)
                Attachment(
                    partId = a.optString("partId"),
                    blobId = a.optString("blobId"),
                    size = a.optLong("size", 0),
                    name = a.optString("name").takeIf { it.isNotBlank() && it != "null" },
                    type = a.optString("type", "application/octet-stream"),
                    disposition = a.optString("disposition").takeIf { it.isNotBlank() && it != "null" },
                    cid = a.optString("cid").takeIf { it.isNotBlank() && it != "null" },
                )
            }
        } else {
            emptyList()
        }

        val headersArr = obj.optJSONArray("headers")
        val headers = if (headersArr != null) {
            List(headersArr.length()) { i ->
                val h = headersArr.getJSONObject(i)
                EmailHeader(
                    name = h.optString("name"),
                    value = h.optString("value"),
                )
            }
        } else {
            emptyList()
        }

        return Email(
            id = obj.optString("id"),
            blobId = obj.optString("blobId").takeIf { it.isNotBlank() && it != "null" },
            threadId = obj.optString("threadId"),
            mailboxIds = mailboxIds,
            keywords = keywords,
            from = EmailAddress.listFromJson(obj.optJSONArray("from")),
            to = EmailAddress.listFromJson(obj.optJSONArray("to")),
            cc = EmailAddress.listFromJson(obj.optJSONArray("cc")),
            bcc = EmailAddress.listFromJson(obj.optJSONArray("bcc")),
            replyTo = EmailAddress.listFromJson(obj.optJSONArray("replyTo")),
            subject = obj.optString("subject").takeIf { it.isNotBlank() && it != "null" },
            sentAt = obj.optString("sentAt").takeIf { it.isNotBlank() && it != "null" },
            receivedAt = obj.optString("receivedAt").takeIf { it.isNotBlank() && it != "null" },
            size = obj.optLong("size", 0),
            preview = obj.optString("preview").takeIf { it != "null" }.orEmpty(),
            hasAttachment = obj.optBoolean("hasAttachment", false) || attachments.isNotEmpty(),
            messageId = jsonStringList(obj.optJSONArray("messageId")),
            inReplyTo = jsonStringList(obj.optJSONArray("inReplyTo")),
            references = jsonStringList(obj.optJSONArray("references")),
            headers = headers,
            headerAuthResults = obj.optString("header:Authentication-Results:asText")
                .takeIf { it.isNotBlank() && it != "null" },
            headerReceivedSpf = obj.optString("header:Received-SPF:asText")
                .takeIf { it.isNotBlank() && it != "null" },
            bodyValues = bodyValues,
            attachments = attachments,
            htmlBody = parseBodyParts(obj.optJSONArray("htmlBody")),
            textBody = parseBodyParts(obj.optJSONArray("textBody")),
        )
    }

    private fun parseBodyParts(arr: JSONArray?): List<BodyPart> {
        if (arr == null) return emptyList()
        return List(arr.length()) { i ->
            val p = arr.getJSONObject(i)
            BodyPart(
                partId = p.optString("partId").takeIf { it.isNotBlank() && it != "null" },
                blobId = p.optString("blobId").takeIf { it.isNotBlank() && it != "null" },
                size = p.optLong("size", 0),
                name = p.optString("name").takeIf { it.isNotBlank() && it != "null" },
                type = p.optString("type"),
                charset = p.optString("charset").takeIf { it.isNotBlank() && it != "null" },
                disposition = p.optString("disposition").takeIf { it.isNotBlank() && it != "null" },
                cid = p.optString("cid").takeIf { it.isNotBlank() && it != "null" },
                subParts = parseBodyParts(p.optJSONArray("subParts")),
            )
        }
    }

    private fun jsonStringList(arr: JSONArray?): List<String> {
        if (arr == null) return emptyList()
        return List(arr.length()) { arr.optString(it) }.filter { it.isNotBlank() }
    }
}
