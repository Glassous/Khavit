package com.glassous.khavit.data

import com.glassous.khavit.util.I18n
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant

object CalendarsApi {
    private val USING = listOf(JMAP_CORE, JMAP_CALENDARS)

    suspend fun listCalendars(client: JmapClient, accountId: String): List<CalendarRecord> {
        val res = client.callOne("Calendar/get", JSONObject().apply { put("accountId", accountId) }, USING)
        val arr = res.optJSONArray("list") ?: return emptyList()
        return List(arr.length()) { i ->
            val obj = arr.getJSONObject(i)
            CalendarRecord(
                id = obj.optString("id"),
                name = obj.optString("name"),
                color = obj.optString("color").takeIf { it.isNotBlank() && it != "null" },
                isDefault = obj.optBoolean("isDefault", false),
            )
        }
    }

    suspend fun listEvents(client: JmapClient, accountId: String): List<CalendarEventRecord> {
        val res = client.callOne("CalendarEvent/get", JSONObject().apply { put("accountId", accountId) }, USING)
        val arr = res.optJSONArray("list") ?: return emptyList()
        return List(arr.length()) { i -> parseEvent(arr.getJSONObject(i)) }
    }

    suspend fun createEvent(client: JmapClient, accountId: String, event: CalendarEventRecord): String {
        val calIds = JSONObject().apply {
            if (event.calendarIds.isEmpty()) put("default", true)
            else event.calendarIds.forEach { (k, v) -> put(k, v) }
        }
        val payload = JSONObject().apply {
            put("calendarIds", calIds)
            put("title", event.title.trim())
            put("location", event.location?.trim()?.takeIf { it.isNotBlank() } ?: JSONObject.NULL)
            put("description", event.description?.trim()?.takeIf { it.isNotBlank() } ?: JSONObject.NULL)
            put("organizer", event.organizer?.trim()?.takeIf { it.isNotBlank() } ?: JSONObject.NULL)
            put("start", event.start)
            put("end", event.end?.takeIf { it.isNotBlank() } ?: JSONObject.NULL)
            put("myStatus", event.myStatus)
        }
        val res = client.callOne(
            "CalendarEvent/set",
            JSONObject().apply {
                put("accountId", accountId)
                put("create", JSONObject().apply { put("ev1", payload) })
            },
            USING,
        )
        val created = res.optJSONObject("created")?.optJSONObject("ev1")
        if (created != null) return created.optString("id")
        val err = res.optJSONObject("notCreated")?.optJSONObject("ev1")
        val type = err?.optString("type", "unknown") ?: "unknown"
        val desc = err?.optString("description")?.takeIf { it.isNotBlank() && it != "null" }
        throw JmapException(type, I18n.translateFailure(type, desc), detail = desc)
    }

    suspend fun updateRsvp(client: JmapClient, accountId: String, eventId: String, status: String) {
        val res = client.callOne(
            "CalendarEvent/set",
            JSONObject().apply {
                put("accountId", accountId)
                put("update", JSONObject().apply {
                    put(eventId, JSONObject().apply { put("myStatus", status) })
                })
            },
            USING,
        )
        val err = res.optJSONObject("notUpdated")?.optJSONObject(eventId)
        if (err != null) {
            val type = err.optString("type", "unknown")
            val desc = err.optString("description").takeIf { it.isNotBlank() && it != "null" }
            throw JmapException(type, I18n.translateFailure(type, desc), detail = desc)
        }
    }

    suspend fun deleteEvent(client: JmapClient, accountId: String, eventId: String) {
        client.callOne(
            "CalendarEvent/set",
            JSONObject().apply {
                put("accountId", accountId)
                put("destroy", JSONArray().put(eventId))
            },
            USING,
        )
    }

    /** 轻量级解析 .ics 文本为会议卡片 */
    fun parseIcsPreview(icsText: String): CalendarEventRecord? {
        if (!icsText.contains("BEGIN:VEVENT")) return null
        fun field(key: String): String =
            Regex("^$key(?:;[^:]*)?:(.*)$", setOf(RegexOption.MULTILINE, RegexOption.IGNORE_CASE))
                .find(icsText)?.groupValues?.getOrNull(1)?.trim().orEmpty()

        fun toIso(raw: String): String {
            val m = Regex("^(\\d{4})(\\d{2})(\\d{2})(?:T(\\d{2})(\\d{2})(\\d{2})(Z)?)?").find(raw)
                ?: return Instant.now().toString()
            val (y, mo, d, h, mi, s, z) = m.destructured
            return if (h.isBlank()) "$y-$mo-${d}T00:00:00" else "$y-$mo-${d}T$h:$mi:$s$z"
        }

        val dtStart = field("DTSTART")
        val dtEnd = field("DTEND")
        return CalendarEventRecord(
            id = "",
            title = field("SUMMARY").ifBlank { "未命名会议" },
            location = field("LOCATION").ifBlank { null },
            description = field("DESCRIPTION").replace("\\n", "\n").ifBlank { null },
            organizer = field("ORGANIZER").replace(Regex("^mailto:", RegexOption.IGNORE_CASE), "").ifBlank { null },
            start = toIso(dtStart),
            end = if (dtEnd.isNotBlank()) toIso(dtEnd) else null,
            myStatus = "needs-action",
        )
    }

    private fun parseEvent(obj: JSONObject): CalendarEventRecord {
        val cals = mutableMapOf<String, Boolean>()
        obj.optJSONObject("calendarIds")?.let { c ->
            c.keys().forEach { k -> cals[k] = c.optBoolean(k, true) }
        }
        return CalendarEventRecord(
            id = obj.optString("id"),
            calendarIds = cals,
            title = obj.optString("title", "未命名日程"),
            location = obj.optString("location").takeIf { it.isNotBlank() && it != "null" },
            description = obj.optString("description").takeIf { it.isNotBlank() && it != "null" },
            organizer = obj.optString("organizer").takeIf { it.isNotBlank() && it != "null" },
            start = obj.optString("start"),
            end = obj.optString("end").takeIf { it.isNotBlank() && it != "null" },
            myStatus = obj.optString("myStatus", "needs-action").ifBlank { "needs-action" },
        )
    }
}
