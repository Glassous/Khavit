package com.glassous.khavit.data

import com.glassous.khavit.util.I18n
import org.json.JSONArray
import org.json.JSONObject

object SubmitApi {

    suspend fun getIdentities(client: JmapClient, accountId: String): List<Identity> {
        // using 必须带 submission，否则 unknownMethod（实测）
        val res = client.callOne(
            "Identity/get",
            JSONObject().apply { put("accountId", accountId) },
            listOf(JMAP_CORE, JMAP_MAIL, JMAP_SUBMISSION),
        )
        val arr = res.optJSONArray("list") ?: return emptyList()
        return List(arr.length()) { i ->
            val obj = arr.getJSONObject(i)
            Identity(
                id = obj.optString("id"),
                name = obj.optString("name"),
                email = obj.optString("email"),
                textSignature = obj.optString("textSignature").takeIf { it != "null" }.orEmpty(),
                htmlSignature = obj.optString("htmlSignature").takeIf { it != "null" }.orEmpty(),
            )
        }
    }

    suspend fun saveIdentity(
        client: JmapClient,
        accountId: String,
        id: String? = null,
        name: String,
        email: String,
        textSignature: String = "",
        htmlSignature: String = "",
    ): String {
        val using = listOf(JMAP_CORE, JMAP_MAIL, JMAP_SUBMISSION)
        if (!id.isNullOrBlank()) {
            val res = client.callOne(
                "Identity/set",
                JSONObject().apply {
                    put("accountId", accountId)
                    put("update", JSONObject().apply {
                        put(id, JSONObject().apply {
                            put("name", name)
                            put("textSignature", textSignature)
                            put("htmlSignature", htmlSignature)
                        })
                    })
                },
                using,
            )
            val err = res.optJSONObject("notUpdated")?.optJSONObject(id)
            if (err != null) {
                val type = err.optString("type", "unknown")
                val desc = err.optString("description").takeIf { it.isNotBlank() && it != "null" }
                throw JmapException(type, I18n.translateFailure(type, desc), detail = desc)
            }
            return id
        }
        val res = client.callOne(
            "Identity/set",
            JSONObject().apply {
                put("accountId", accountId)
                put("create", JSONObject().apply {
                    put("id1", JSONObject().apply {
                        put("name", name)
                        put("email", email)
                        put("textSignature", textSignature)
                        put("htmlSignature", htmlSignature)
                    })
                })
            },
            using,
        )
        val created = res.optJSONObject("created")?.optJSONObject("id1")
        if (created != null) return created.optString("id")
        val err = res.optJSONObject("notCreated")?.optJSONObject("id1")
        val type = err?.optString("type", "unknown") ?: "unknown"
        val desc = err?.optString("description")?.takeIf { it.isNotBlank() && it != "null" }
        throw JmapException(type, I18n.translateFailure(type, desc), detail = desc)
    }

    suspend fun deleteIdentity(client: JmapClient, accountId: String, identityId: String) {
        val res = client.callOne(
            "Identity/set",
            JSONObject().apply {
                put("accountId", accountId)
                put("destroy", JSONArray().put(identityId))
            },
            listOf(JMAP_CORE, JMAP_MAIL, JMAP_SUBMISSION),
        )
        val err = res.optJSONObject("notDestroyed")?.optJSONObject(identityId)
        if (err != null) {
            val type = err.optString("type", "unknown")
            val desc = err.optString("description").takeIf { it.isNotBlank() && it != "null" }
            throw JmapException(type, I18n.translateFailure(type, desc), detail = desc)
        }
    }

    private suspend fun createDraft(
        client: JmapClient,
        accountId: String,
        base: JSONObject,
    ): String {
        val res = client.callOne(
            "Email/set",
            JSONObject().apply {
                put("accountId", accountId)
                put("create", JSONObject().apply { put("draft", base) })
            },
            listOf(JMAP_CORE, JMAP_MAIL),
        )
        val created = res.optJSONObject("created")?.optJSONObject("draft")
        if (created != null) return created.optString("id")

        val failure = res.optJSONObject("notCreated")?.optJSONObject("draft")
        val type = failure?.optString("type", "unknown")
        val desc = failure?.optString("description")?.takeIf { it.isNotBlank() && it != "null" }
        val fields = failure?.optJSONArray("properties")?.let { arr ->
            List(arr.length()) { I18n.fieldLabel(arr.optString(it)) }.joinToString("、")
        }.orEmpty()
        val reason = I18n.translateFailure(type, desc)
        throw JmapException(
            type = type ?: "unknown",
            message = if (fields.isNotBlank()) "草稿创建失败：${fields}${reason}" else "草稿创建失败：$reason",
            detail = desc,
        )
    }

    /**
     * 创建或更新草稿（Stalwart 实测规则：可选字段不传 null；编辑草稿 = 新建 + 销毁旧的）。
     */
    suspend fun saveDraft(
        client: JmapClient,
        accountId: String,
        draftsMailboxId: String,
        input: OutgoingEmail,
        existingDraftId: String? = null,
    ): String {
        val base = JSONObject().apply {
            put("mailboxIds", JSONObject().apply { put(draftsMailboxId, true) })
            put("keywords", JSONObject().apply {
                put("\$draft", true)
                put("\$seen", true)
            })
            put("to", JSONArray().apply { input.to.forEach { put(it.toJson()) } })
            put("subject", input.subject.ifBlank { "(无主题)" })

            val bodyValues = JSONObject().apply {
                put("text", JSONObject().apply {
                    put("value", input.text)
                    put("charset", "utf-8")
                })
            }
            put("textBody", JSONArray().apply {
                put(JSONObject().apply {
                    put("partId", "text")
                    put("type", "text/plain")
                })
            })
            if (!input.html.isNullOrBlank()) {
                bodyValues.put("html", JSONObject().apply {
                    put("value", input.html)
                    put("charset", "utf-8")
                })
                put("htmlBody", JSONArray().apply {
                    put(JSONObject().apply {
                        put("partId", "html")
                        put("type", "text/html")
                    })
                })
            }
            put("bodyValues", bodyValues)

            if (input.attachments.isNotEmpty()) {
                put("attachments", JSONArray().apply {
                    input.attachments.forEach { item ->
                        put(JSONObject().apply {
                            put("blobId", item.blobId)
                            put("type", item.type.ifBlank { "application/octet-stream" })
                            put("name", item.name)
                            put("disposition", "attachment")
                        })
                    }
                })
            }

            if (input.from.isNotEmpty()) {
                put("from", JSONArray().apply { input.from.forEach { put(it.toJson()) } })
            }
            if (input.cc.isNotEmpty()) {
                put("cc", JSONArray().apply { input.cc.forEach { put(it.toJson()) } })
            }
            if (input.bcc.isNotEmpty()) {
                put("bcc", JSONArray().apply { input.bcc.forEach { put(it.toJson()) } })
            }
            if (input.inReplyTo.isNotEmpty()) {
                put("inReplyTo", JSONArray(input.inReplyTo))
            }
            if (input.references.isNotEmpty()) {
                put("references", JSONArray(input.references))
            }
        }

        val freshId = createDraft(client, accountId, base)
        if (!existingDraftId.isNullOrBlank()) {
            runCatching {
                client.callOne(
                    "Email/set",
                    JSONObject().apply {
                        put("accountId", accountId)
                        put("destroy", JSONArray().put(existingDraftId))
                    },
                    listOf(JMAP_CORE, JMAP_MAIL),
                )
            }
        }
        return freshId
    }

    suspend fun submitEmail(
        client: JmapClient,
        accountId: String,
        emailId: String,
        identityId: String,
        draftsMailboxId: String,
        sentMailboxId: String,
        envelopeFrom: String,
        envelopeTo: List<String>,
        sendAt: String? = null,
        holdForSeconds: Int = 0,
    ): String {
        val mailFromParams: Any = when {
            !sendAt.isNullOrBlank() -> JSONObject().apply { put("HOLDUNTIL", sendAt) }
            holdForSeconds > 0 -> JSONObject().apply { put("HOLDFOR", holdForSeconds.toString()) }
            else -> JSONObject.NULL
        }
        val rcptArr = JSONArray().apply {
            envelopeTo.forEach { email ->
                put(JSONObject().apply {
                    put("email", email)
                    put("parameters", JSONObject.NULL)
                })
            }
        }
        val res = client.callOne(
            "EmailSubmission/set",
            JSONObject().apply {
                put("accountId", accountId)
                put("create", JSONObject().apply {
                    put("submission", JSONObject().apply {
                        put("emailId", emailId)
                        put("identityId", identityId)
                        put("envelope", JSONObject().apply {
                            put("mailFrom", JSONObject().apply {
                                put("email", envelopeFrom)
                                put("parameters", mailFromParams)
                            })
                            put("rcptTo", rcptArr)
                        })
                    })
                })
                put("onSuccessUpdateEmail", JSONObject().apply {
                    put("#submission", JSONObject().apply {
                        put("mailboxIds/$draftsMailboxId", JSONObject.NULL)
                        put("mailboxIds/$sentMailboxId", true)
                        put("keywords/\$draft", JSONObject.NULL)
                        put("keywords/\$seen", true)
                    })
                })
            },
            listOf(JMAP_CORE, JMAP_MAIL, JMAP_SUBMISSION),
        )
        val created = res.optJSONObject("created")?.optJSONObject("submission")
        if (created != null) return created.optString("id")

        val failure = res.optJSONObject("notCreated")?.optJSONObject("submission")
        val type = failure?.optString("type", "unknown")
        val desc = failure?.optString("description")?.takeIf { it.isNotBlank() && it != "null" }
        throw JmapException(type ?: "unknown", I18n.translateFailure(type, desc), detail = desc)
    }

    suspend fun cancelSubmission(client: JmapClient, accountId: String, submissionId: String) {
        client.callOne(
            "EmailSubmission/set",
            JSONObject().apply {
                put("accountId", accountId)
                put("update", JSONObject().apply {
                    put(submissionId, JSONObject().apply { put("undoStatus", "canceled") })
                })
            },
            listOf(JMAP_CORE, JMAP_MAIL, JMAP_SUBMISSION),
        )
    }

    suspend fun sendEmail(
        client: JmapClient,
        accountId: String,
        identity: Identity,
        draftsMailboxId: String,
        sentMailboxId: String,
        input: OutgoingEmail,
        existingDraftId: String? = null,
        sendAt: String? = null,
        holdForSeconds: Int = 0,
    ): Pair<String, String> {
        val draftId = saveDraft(client, accountId, draftsMailboxId, input, existingDraftId)
        val recipients = (input.to + input.cc + input.bcc).map { it.email }.filter { it.isNotBlank() }
        val submissionId = submitEmail(
            client = client,
            accountId = accountId,
            emailId = draftId,
            identityId = identity.id,
            draftsMailboxId = draftsMailboxId,
            sentMailboxId = sentMailboxId,
            envelopeFrom = identity.email,
            envelopeTo = recipients,
            sendAt = sendAt,
            holdForSeconds = holdForSeconds,
        )
        return draftId to submissionId
    }
}
