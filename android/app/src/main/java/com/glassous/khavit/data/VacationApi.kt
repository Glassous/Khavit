package com.glassous.khavit.data

import com.glassous.khavit.util.I18n
import org.json.JSONArray
import org.json.JSONObject

object VacationApi {
    private val USING = listOf(JMAP_CORE, JMAP_VACATION)

    suspend fun get(client: JmapClient, accountId: String): VacationResponseRecord {
        val res = client.callOne(
            "VacationResponse/get",
            JSONObject().apply {
                put("accountId", accountId)
                put("ids", JSONArray().put("singleton"))
            },
            USING,
        )
        val obj = res.optJSONArray("list")?.optJSONObject(0) ?: return VacationResponseRecord()
        return VacationResponseRecord(
            id = obj.optString("id", "singleton"),
            isEnabled = obj.optBoolean("isEnabled", false),
            fromDate = obj.optString("fromDate").takeIf { it.isNotBlank() && it != "null" },
            toDate = obj.optString("toDate").takeIf { it.isNotBlank() && it != "null" },
            subject = obj.optString("subject").takeIf { it.isNotBlank() && it != "null" },
            textBody = obj.optString("textBody").takeIf { it.isNotBlank() && it != "null" },
        )
    }

    suspend fun save(client: JmapClient, accountId: String, record: VacationResponseRecord) {
        val patch = JSONObject().apply {
            put("isEnabled", record.isEnabled)
            put("fromDate", record.fromDate?.takeIf { it.isNotBlank() } ?: JSONObject.NULL)
            put("toDate", record.toDate?.takeIf { it.isNotBlank() } ?: JSONObject.NULL)
            put("subject", record.subject?.takeIf { it.isNotBlank() } ?: JSONObject.NULL)
            put("textBody", record.textBody?.takeIf { it.isNotBlank() } ?: JSONObject.NULL)
        }
        val res = client.callOne(
            "VacationResponse/set",
            JSONObject().apply {
                put("accountId", accountId)
                put("update", JSONObject().apply { put("singleton", patch) })
            },
            USING,
        )
        val err = res.optJSONObject("notUpdated")?.optJSONObject("singleton")
        if (err != null) {
            val type = err.optString("type", "unknown")
            val desc = err.optString("description").takeIf { it.isNotBlank() && it != "null" }
            throw JmapException(type, I18n.translateFailure(type, desc), detail = desc)
        }
    }
}
