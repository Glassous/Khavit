package com.glassous.khavit.data

import com.glassous.khavit.util.I18n
import org.json.JSONArray
import org.json.JSONObject

object ContactsApi {
    private val USING = listOf(JMAP_CORE, JMAP_CONTACTS)

    suspend fun listAddressBooks(client: JmapClient, accountId: String): List<AddressBookRecord> {
        val res = client.callOne("AddressBook/get", JSONObject().apply { put("accountId", accountId) }, USING)
        val arr = res.optJSONArray("list") ?: return emptyList()
        return List(arr.length()) { i ->
            val obj = arr.getJSONObject(i)
            AddressBookRecord(
                id = obj.optString("id"),
                name = obj.optString("name"),
                description = obj.optString("description").takeIf { it.isNotBlank() && it != "null" },
                isDefault = obj.optBoolean("isDefault", false),
            )
        }
    }

    suspend fun listContacts(client: JmapClient, accountId: String): List<ContactCardRecord> {
        val res = client.callOne("ContactCard/get", JSONObject().apply { put("accountId", accountId) }, USING)
        val arr = res.optJSONArray("list") ?: return emptyList()
        return List(arr.length()) { i -> parseContact(arr.getJSONObject(i)) }
    }

    suspend fun saveContact(client: JmapClient, accountId: String, input: ContactCardRecord): String {
        val emailsArr = JSONArray(input.emails.filter { it.isNotBlank() })
        val phonesArr = JSONArray(input.phones.filter { it.isNotBlank() })
        if (input.id.isNotBlank()) {
            val res = client.callOne(
                "ContactCard/set",
                JSONObject().apply {
                    put("accountId", accountId)
                    put("update", JSONObject().apply {
                        put(input.id, JSONObject().apply {
                            put("fullName", input.fullName.trim())
                            put("emails", emailsArr)
                            put("phones", phonesArr)
                            put("organization", input.organization?.trim()?.takeIf { it.isNotBlank() } ?: JSONObject.NULL)
                            put("title", input.title?.trim()?.takeIf { it.isNotBlank() } ?: JSONObject.NULL)
                            put("note", input.note?.trim()?.takeIf { it.isNotBlank() } ?: JSONObject.NULL)
                        })
                    })
                },
                USING,
            )
            val err = res.optJSONObject("notUpdated")?.optJSONObject(input.id)
            if (err != null) {
                val type = err.optString("type", "unknown")
                val desc = err.optString("description").takeIf { it.isNotBlank() && it != "null" }
                throw JmapException(type, I18n.translateFailure(type, desc), detail = desc)
            }
            return input.id
        }
        val bookIds = JSONObject().apply {
            if (input.addressBookIds.isEmpty()) put("default", true)
            else input.addressBookIds.forEach { (k, v) -> put(k, v) }
        }
        val res = client.callOne(
            "ContactCard/set",
            JSONObject().apply {
                put("accountId", accountId)
                put("create", JSONObject().apply {
                    put("c1", JSONObject().apply {
                        put("addressBookIds", bookIds)
                        put("fullName", input.fullName.trim())
                        put("emails", emailsArr)
                        put("phones", phonesArr)
                        put("organization", input.organization?.trim()?.takeIf { it.isNotBlank() } ?: JSONObject.NULL)
                        put("title", input.title?.trim()?.takeIf { it.isNotBlank() } ?: JSONObject.NULL)
                        put("note", input.note?.trim()?.takeIf { it.isNotBlank() } ?: JSONObject.NULL)
                    })
                })
            },
            USING,
        )
        val created = res.optJSONObject("created")?.optJSONObject("c1")
        if (created != null) return created.optString("id")
        val err = res.optJSONObject("notCreated")?.optJSONObject("c1")
        val type = err?.optString("type", "unknown") ?: "unknown"
        val desc = err?.optString("description")?.takeIf { it.isNotBlank() && it != "null" }
        throw JmapException(type, I18n.translateFailure(type, desc), detail = desc)
    }

    suspend fun deleteContact(client: JmapClient, accountId: String, id: String) {
        client.callOne(
            "ContactCard/set",
            JSONObject().apply {
                put("accountId", accountId)
                put("destroy", JSONArray().put(id))
            },
            USING,
        )
    }

    private fun parseContact(obj: JSONObject): ContactCardRecord {
        val books = mutableMapOf<String, Boolean>()
        obj.optJSONObject("addressBookIds")?.let { b ->
            b.keys().forEach { k -> books[k] = b.optBoolean(k, true) }
        }
        val emails = obj.optJSONArray("emails")?.let { arr ->
            List(arr.length()) { arr.optString(it) }.filter { it.isNotBlank() }
        }.orEmpty()
        val phones = obj.optJSONArray("phones")?.let { arr ->
            List(arr.length()) { arr.optString(it) }.filter { it.isNotBlank() }
        }.orEmpty()
        return ContactCardRecord(
            id = obj.optString("id"),
            addressBookIds = books,
            fullName = obj.optString("fullName"),
            emails = emails,
            phones = phones,
            organization = obj.optString("organization").takeIf { it.isNotBlank() && it != "null" },
            title = obj.optString("title").takeIf { it.isNotBlank() && it != "null" },
            note = obj.optString("note").takeIf { it.isNotBlank() && it != "null" },
        )
    }
}
