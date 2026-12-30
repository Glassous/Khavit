package com.glassous.khavit.data

import com.glassous.khavit.util.I18n
import org.json.JSONArray
import org.json.JSONObject

object FileNodeApi {
    private val USING = listOf(JMAP_CORE, JMAP_FILENODE)

    suspend fun listNodes(client: JmapClient, accountId: String): List<FileNodeRecord> {
        val res = client.callOne("FileNode/get", JSONObject().apply { put("accountId", accountId) }, USING)
        val arr = res.optJSONArray("list") ?: return emptyList()
        return List(arr.length()) { i ->
            val obj = arr.getJSONObject(i)
            FileNodeRecord(
                id = obj.optString("id"),
                parentId = obj.optString("parentId").takeIf { it.isNotBlank() && it != "null" },
                name = obj.optString("name"),
                nodeType = obj.optString("nodeType", "File"),
                blobId = obj.optString("blobId").takeIf { it.isNotBlank() && it != "null" },
                mediaType = obj.optString("mediaType").takeIf { it.isNotBlank() && it != "null" },
                size = obj.optLong("size", 0),
                modifiedAt = obj.optString("modifiedAt").takeIf { it.isNotBlank() && it != "null" },
            )
        }
    }

    suspend fun createDirectory(
        client: JmapClient,
        accountId: String,
        name: String,
        parentId: String? = null,
    ): String {
        val res = client.callOne(
            "FileNode/set",
            JSONObject().apply {
                put("accountId", accountId)
                put("create", JSONObject().apply {
                    put("dir", JSONObject().apply {
                        put("parentId", parentId ?: JSONObject.NULL)
                        put("name", name.trim())
                        put("nodeType", "Directory")
                    })
                })
            },
            USING,
        )
        val created = res.optJSONObject("created")?.optJSONObject("dir")
        if (created != null) return created.optString("id")
        val err = res.optJSONObject("notCreated")?.optJSONObject("dir")
        val type = err?.optString("type", "unknown") ?: "unknown"
        val desc = err?.optString("description")?.takeIf { it.isNotBlank() && it != "null" }
        throw JmapException(type, I18n.translateFailure(type, desc), detail = desc)
    }

    suspend fun createFileFromBlob(
        client: JmapClient,
        accountId: String,
        name: String,
        blobId: String,
        mediaType: String,
        size: Long,
        parentId: String? = null,
    ): String {
        val res = client.callOne(
            "FileNode/set",
            JSONObject().apply {
                put("accountId", accountId)
                put("create", JSONObject().apply {
                    put("file", JSONObject().apply {
                        put("parentId", parentId ?: JSONObject.NULL)
                        put("name", name)
                        put("nodeType", "File")
                        put("blobId", blobId)
                        put("mediaType", mediaType.ifBlank { "application/octet-stream" })
                        put("size", size)
                    })
                })
            },
            USING,
        )
        val created = res.optJSONObject("created")?.optJSONObject("file")
        if (created != null) return created.optString("id")
        val err = res.optJSONObject("notCreated")?.optJSONObject("file")
        val type = err?.optString("type", "unknown") ?: "unknown"
        val desc = err?.optString("description")?.takeIf { it.isNotBlank() && it != "null" }
        throw JmapException(type, I18n.translateFailure(type, desc), detail = desc)
    }

    suspend fun renameNode(client: JmapClient, accountId: String, id: String, name: String) {
        val res = client.callOne(
            "FileNode/set",
            JSONObject().apply {
                put("accountId", accountId)
                put("update", JSONObject().apply {
                    put(id, JSONObject().apply { put("name", name.trim()) })
                })
            },
            USING,
        )
        val err = res.optJSONObject("notUpdated")?.optJSONObject(id)
        if (err != null) {
            val type = err.optString("type", "unknown")
            val desc = err.optString("description").takeIf { it.isNotBlank() && it != "null" }
            throw JmapException(type, I18n.translateFailure(type, desc), detail = desc)
        }
    }

    suspend fun deleteNode(client: JmapClient, accountId: String, id: String) {
        client.callOne(
            "FileNode/set",
            JSONObject().apply {
                put("accountId", accountId)
                put("destroy", JSONArray().put(id))
            },
            USING,
        )
    }
}
