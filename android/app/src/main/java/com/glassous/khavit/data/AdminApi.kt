package com.glassous.khavit.data

import com.glassous.khavit.util.I18n
import org.json.JSONArray
import org.json.JSONObject

object AdminApi {
    private val USING = listOf(JMAP_CORE, JMAP_STALWART)

    suspend fun listDomains(client: JmapClient): List<DomainRecord> {
        val res = client.callOne(
            "x:Domain/get",
            JSONObject().apply { put("ids", JSONObject.NULL) },
            USING,
        )
        val arr = res.optJSONArray("list") ?: return emptyList()
        return List(arr.length()) { i -> parseDomain(arr.getJSONObject(i)) }
    }

    suspend fun createDomain(client: JmapClient, name: String): String {
        val res = client.callOne(
            "x:Domain/set",
            JSONObject().apply {
                put("create", JSONObject().apply {
                    put("domain", JSONObject().apply { put("name", name) })
                })
            },
            USING,
        )
        val created = res.optJSONObject("created")?.optJSONObject("domain")
        if (created != null) return created.optString("id")

        val failure = res.optJSONObject("notCreated")?.optJSONObject("domain")
        val type = failure?.optString("type", "unknown")
        val desc = failure?.optString("description")?.takeIf { it.isNotBlank() && it != "null" }
        val fields = failure?.optJSONArray("properties")?.let { arr ->
            List(arr.length()) { I18n.fieldLabel(arr.optString(it)) }.joinToString("、")
        }.orEmpty()
        val reason = I18n.translateFailure(type, desc)
        throw JmapException(
            type = type ?: "unknown",
            message = if (fields.isNotBlank()) "创建域名失败：${fields}${reason}" else "创建域名失败：$reason",
            detail = desc,
        )
    }

    suspend fun updateDomainEnable(client: JmapClient, id: String, enable: Boolean) {
        client.callOne(
            "x:Domain/set",
            JSONObject().apply {
                put("update", JSONObject().apply {
                    put(id, JSONObject().apply { put("enable", enable) })
                })
            },
            USING,
        )
    }

    suspend fun listAccounts(client: JmapClient): List<AccountRecord> {
        val res = client.callOne(
            "x:Account/get",
            JSONObject().apply { put("ids", JSONObject.NULL) },
            USING,
        )
        val arr = res.optJSONArray("list") ?: return emptyList()
        return List(arr.length()) { i -> parseAccount(arr.getJSONObject(i)) }
    }

    suspend fun getAccountById(client: JmapClient, id: String): AccountRecord? {
        val res = client.callOne(
            "x:Account/get",
            JSONObject().apply { put("ids", JSONArray().put(id)) },
            USING,
        )
        val arr = res.optJSONArray("list") ?: return null
        if (arr.length() == 0) return null
        return parseAccount(arr.getJSONObject(0))
    }

    suspend fun createAccount(client: JmapClient, input: CreateAccountInput): String {
        val aliases = JSONObject()
        input.aliases.forEachIndexed { index, alias ->
            aliases.put((index + 1).toString(), JSONObject().apply {
                put("enable", true)
                put("name", alias)
                put("domainId", input.domainId)
            })
        }

        val payload = JSONObject().apply {
            put("@type", "User")
            put("name", input.name)
            put("domainId", input.domainId)
            put("credentials", JSONObject().apply {
                put("1", JSONObject().apply {
                    put("@type", "Password")
                    put("secret", input.password)
                })
            })
            put("roles", JSONObject().apply { put("@type", "User") })
            put("quotas", JSONObject().apply {
                if (input.quotaBytes > 0) put("maxDiskQuota", input.quotaBytes)
            })
            put("aliases", aliases)
            if (!input.description.isNullOrBlank()) put("description", input.description)
            put("locale", "zh-CN")
            put("timeZone", "Asia/Shanghai")
        }

        val res = client.callOne(
            "x:Account/set",
            JSONObject().apply {
                put("create", JSONObject().apply { put("account", payload) })
            },
            USING,
        )
        val created = res.optJSONObject("created")?.optJSONObject("account")
        if (created != null) return created.optString("id")

        val failure = res.optJSONObject("notCreated")?.optJSONObject("account")
        val type = failure?.optString("type", "unknown")
        val desc = failure?.optString("description")?.takeIf { it.isNotBlank() && it != "null" }
        val fields = failure?.optJSONArray("properties")?.let { arr ->
            List(arr.length()) { I18n.fieldLabel(arr.optString(it)) }.joinToString("、")
        }.orEmpty()
        val reason = I18n.translateFailure(type, desc)
        throw JmapException(
            type = type ?: "unknown",
            message = if (fields.isNotBlank()) "${fields}：$reason" else reason,
            detail = desc,
        )
    }

    suspend fun setAccountPassword(client: JmapClient, id: String, password: String) {
        val res = client.callOne(
            "x:Account/set",
            JSONObject().apply {
                put("update", JSONObject().apply {
                    put(id, JSONObject().apply {
                        put("credentials", JSONObject().apply {
                            put("1", JSONObject().apply {
                                put("@type", "Password")
                                put("secret", password)
                            })
                        })
                    })
                })
            },
            USING,
        )
        assertAccountUpdated(res, id, "修改密码失败")
    }

    suspend fun setAccountQuota(client: JmapClient, id: String, quotaBytes: Long) {
        val res = client.callOne(
            "x:Account/set",
            JSONObject().apply {
                put("update", JSONObject().apply {
                    put(id, JSONObject().apply {
                        put("quotas", JSONObject().apply { put("maxDiskQuota", quotaBytes) })
                    })
                })
            },
            USING,
        )
        assertAccountUpdated(res, id, "修改配额失败")
    }

    suspend fun setAccountAliases(
        client: JmapClient,
        id: String,
        names: List<String>,
        domainId: String,
    ) {
        val aliases = JSONObject()
        names.forEachIndexed { index, name ->
            aliases.put((index + 1).toString(), JSONObject().apply {
                put("enable", true)
                put("name", name)
                put("domainId", domainId)
            })
        }
        val res = client.callOne(
            "x:Account/set",
            JSONObject().apply {
                put("update", JSONObject().apply {
                    put(id, JSONObject().apply { put("aliases", aliases) })
                })
            },
            USING,
        )
        assertAccountUpdated(res, id, "修改别名失败")
    }

    suspend fun setAccountDescription(client: JmapClient, id: String, description: String) {
        val res = client.callOne(
            "x:Account/set",
            JSONObject().apply {
                put("update", JSONObject().apply {
                    put(id, JSONObject().apply { put("description", description) })
                })
            },
            USING,
        )
        assertAccountUpdated(res, id, "修改备注失败")
    }

    suspend fun destroyAccount(client: JmapClient, id: String) {
        client.callOne(
            "x:Account/set",
            JSONObject().apply { put("destroy", JSONArray().put(id)) },
            USING,
        )
    }

    private fun assertAccountUpdated(res: JSONObject, id: String, fallback: String) {
        val failure = res.optJSONObject("notUpdated")?.optJSONObject(id) ?: return
        val type = failure.optString("type", "unknown")
        val desc = failure.optString("description").takeIf { it.isNotBlank() && it != "null" }
        throw JmapException(type, I18n.translateFailure(type, desc).ifBlank { fallback }, detail = desc)
    }

    private fun parseDomain(obj: JSONObject): DomainRecord = DomainRecord(
        id = obj.optString("id"),
        name = obj.optString("name"),
        enable = obj.optBoolean("enable", true),
        description = obj.optString("description").takeIf { it.isNotBlank() && it != "null" },
        createdAt = obj.optString("createdAt").takeIf { it.isNotBlank() && it != "null" },
        dnsZoneFile = obj.optString("dnsZoneFile").takeIf { it != "null" }.orEmpty(),
    )

    private fun parseAccount(obj: JSONObject): AccountRecord {
        val quotasObj = obj.optJSONObject("quotas")
        val quotas = AccountQuotas(
            maxDiskQuota = quotasObj?.optLong("maxDiskQuota", 0) ?: 0,
            maxEmails = quotasObj?.optLong("maxEmails", 0) ?: 0,
        )
        val aliases = mutableMapOf<String, EmailAlias>()
        obj.optJSONObject("aliases")?.let { aObj ->
            aObj.keys().forEach { k ->
                val item = aObj.optJSONObject(k)
                if (item != null) {
                    aliases[k] = EmailAlias(
                        enable = item.optBoolean("enable", true),
                        name = item.optString("name"),
                        domainId = item.optString("domainId"),
                        description = item.optString("description").takeIf { it.isNotBlank() && it != "null" },
                    )
                }
            }
        }
        return AccountRecord(
            id = obj.optString("id"),
            type = obj.optString("@type", "User"),
            name = obj.optString("name"),
            domainId = obj.optString("domainId"),
            emailAddress = obj.optString("emailAddress").takeIf { it.isNotBlank() && it != "null" },
            roleType = obj.optJSONObject("roles")?.optString("@type", "User") ?: "User",
            quotas = quotas,
            aliases = aliases,
            description = obj.optString("description").takeIf { it.isNotBlank() && it != "null" },
            locale = obj.optString("locale").takeIf { it.isNotBlank() && it != "null" },
            timeZone = obj.optString("timeZone").takeIf { it.isNotBlank() && it != "null" },
            usedDiskQuota = obj.optLong("usedDiskQuota", 0),
            createdAt = obj.optString("createdAt").takeIf { it.isNotBlank() && it != "null" },
        )
    }
}
