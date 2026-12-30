package com.glassous.khavit.data

import com.glassous.khavit.util.I18n
import org.json.JSONArray
import org.json.JSONObject

object SieveApi {
    private val USING = listOf(JMAP_CORE, JMAP_SIEVE)

    private fun escapeSieve(value: String): String =
        value.replace("\\", "\\\\").replace("\"", "\\\"")

    /** 将结构化规则编译为可执行的 RFC 5228 Sieve 脚本 */
    fun compileSieveRules(rules: List<SieveRule>): String {
        val active = rules.filter { it.enabled && it.value.isNotBlank() }
        val requires = linkedSetOf<String>()
        val blocks = mutableListOf<String>()

        for (rule in active) {
            val v = escapeSieve(rule.value.trim())
            val op = when (rule.op) {
                "is" -> ":is"
                "matches" -> ":matches"
                else -> ":contains"
            }
            val test = when (rule.field) {
                "from" -> "address $op \"from\" \"$v\""
                "to" -> "address $op [\"to\", \"cc\"] \"$v\""
                "subject" -> "header $op \"subject\" \"$v\""
                "body" -> {
                    requires.add("body")
                    "body :text $op \"$v\""
                }
                else -> "header $op \"X-Spam-Status\" \"$v\""
            }
            val action = when (rule.action) {
                "fileinto" -> {
                    requires.add("fileinto")
                    val target = escapeSieve(rule.target?.trim().orEmpty().ifBlank { "Archive" })
                    "fileinto \"$target\";\n  stop;"
                }
                "markRead" -> {
                    requires.add("imap4flags")
                    "addflag \"\\\\Seen\";"
                }
                "flag" -> {
                    requires.add("imap4flags")
                    "addflag \"\\\\Flagged\";"
                }
                "junk" -> {
                    requires.add("fileinto")
                    "fileinto \"Junk Mail\";\n  stop;"
                }
                "discard" -> "discard;\n  stop;"
                "redirect" -> {
                    val target = escapeSieve(rule.target?.trim().orEmpty())
                    "redirect \"$target\";\n  stop;"
                }
                else -> "keep;"
            }
            blocks.add("# rule:${rule.id} ${rule.name}\nif $test {\n  $action\n}")
        }

        val header = if (requires.isNotEmpty()) {
            "require [${requires.joinToString(", ") { "\"$it\"" }}];\n\n"
        } else {
            ""
        }
        return "$header${blocks.joinToString("\n\n")}\n"
    }

    suspend fun listScripts(client: JmapClient, accountId: String): List<SieveScriptRecord> {
        val res = client.callOne("SieveScript/get", JSONObject().apply { put("accountId", accountId) }, USING)
        val arr = res.optJSONArray("list") ?: return emptyList()
        return List(arr.length()) { i ->
            val obj = arr.getJSONObject(i)
            SieveScriptRecord(
                id = obj.optString("id"),
                name = obj.optString("name"),
                blobId = obj.optString("blobId").takeIf { it.isNotBlank() && it != "null" },
                isActive = obj.optBoolean("isActive", false),
            )
        }
    }

    suspend fun validateScript(client: JmapClient, accountId: String, blobId: String): String? {
        val res = client.callOne(
            "SieveScript/validate",
            JSONObject().apply {
                put("accountId", accountId)
                put("blobId", blobId)
            },
            USING,
        )
        val err = res.optJSONObject("error") ?: return null
        return err.optString("description").ifBlank { err.optString("type", "脚本语法错误") }
    }

    suspend fun saveScript(
        client: JmapClient,
        accountId: String,
        name: String,
        content: String,
        existingId: String? = null,
        activate: Boolean = true,
    ): String {
        val uploaded = client.upload(content.toByteArray(Charsets.UTF_8), "application/sieve")
        if (!existingId.isNullOrBlank()) {
            val res = client.callOne(
                "SieveScript/set",
                JSONObject().apply {
                    put("accountId", accountId)
                    put("update", JSONObject().apply {
                        put(existingId, JSONObject().apply {
                            put("name", name)
                            put("blobId", uploaded.blobId)
                        })
                    })
                    if (activate) put("onSuccessActivateScript", existingId)
                },
                USING,
            )
            val err = res.optJSONObject("notUpdated")?.optJSONObject(existingId)
            if (err != null) {
                val type = err.optString("type", "unknown")
                val desc = err.optString("description").takeIf { it.isNotBlank() && it != "null" }
                throw JmapException(type, I18n.translateFailure(type, desc), detail = desc)
            }
            return existingId
        }
        val res = client.callOne(
            "SieveScript/set",
            JSONObject().apply {
                put("accountId", accountId)
                put("create", JSONObject().apply {
                    put("s1", JSONObject().apply {
                        put("name", name)
                        put("blobId", uploaded.blobId)
                    })
                })
                if (activate) put("onSuccessActivateScript", "#s1")
            },
            USING,
        )
        val created = res.optJSONObject("created")?.optJSONObject("s1")
        if (created != null) return created.optString("id")
        val err = res.optJSONObject("notCreated")?.optJSONObject("s1")
        val type = err?.optString("type", "unknown") ?: "unknown"
        val desc = err?.optString("description")?.takeIf { it.isNotBlank() && it != "null" }
        throw JmapException(type, I18n.translateFailure(type, desc), detail = desc)
    }

    suspend fun activateScript(client: JmapClient, accountId: String, id: String?) {
        client.callOne(
            "SieveScript/set",
            JSONObject().apply {
                put("accountId", accountId)
                put("onSuccessActivateScript", id ?: JSONObject.NULL)
            },
            USING,
        )
    }

    suspend fun deleteScript(client: JmapClient, accountId: String, id: String) {
        client.callOne(
            "SieveScript/set",
            JSONObject().apply {
                put("accountId", accountId)
                put("destroy", JSONArray().put(id))
            },
            USING,
        )
    }
}
