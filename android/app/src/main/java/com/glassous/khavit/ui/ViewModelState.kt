package com.glassous.khavit.ui

import com.glassous.khavit.data.AddressBookRecord
import com.glassous.khavit.data.CalendarEventRecord
import com.glassous.khavit.data.CalendarRecord
import com.glassous.khavit.data.ContactCardRecord
import com.glassous.khavit.data.FileNodeRecord
import com.glassous.khavit.data.SieveRule
import com.glassous.khavit.data.SieveScriptRecord
import com.glassous.khavit.data.VacationResponseRecord

data class PendingSubmission(
    val submissionId: String,
    val subject: String,
    val holdSeconds: Int,
)

data class ContactsState(
    val addressBooks: List<AddressBookRecord> = emptyList(),
    val contacts: List<ContactCardRecord> = emptyList(),
    val query: String = "",
    val loading: Boolean = false,
    val saving: Boolean = false,
    val error: String = "",
) {
    val filtered: List<ContactCardRecord>
        get() {
            val q = query.trim().lowercase()
            if (q.isBlank()) return contacts
            return contacts.filter { c ->
                c.fullName.lowercase().contains(q) ||
                    c.emails.any { it.lowercase().contains(q) } ||
                    (c.organization?.lowercase()?.contains(q) == true)
            }
        }
}

data class CalendarState(
    val calendars: List<CalendarRecord> = emptyList(),
    val events: List<CalendarEventRecord> = emptyList(),
    val loading: Boolean = false,
    val saving: Boolean = false,
    val error: String = "",
)

data class DriveState(
    val nodes: List<FileNodeRecord> = emptyList(),
    val currentParentId: String? = null,
    val loading: Boolean = false,
    val uploading: Boolean = false,
    val downloadingNodeId: String? = null,
    val error: String = "",
) {
    val currentChildren: List<FileNodeRecord>
        get() = nodes
            .filter { it.parentId == currentParentId }
            .sortedWith(compareBy({ !it.isDirectory }, { it.name.lowercase() }))

    val allFiles: List<FileNodeRecord>
        get() = nodes.filter { !it.isDirectory && !it.blobId.isNullOrBlank() }

    fun breadcrumbs(): List<FileNodeRecord> {
        val byId = nodes.associateBy { it.id }
        val chain = mutableListOf<FileNodeRecord>()
        var cursor = currentParentId
        val guard = mutableSetOf<String>()
        while (cursor != null && guard.add(cursor)) {
            val node = byId[cursor] ?: break
            chain.add(node)
            cursor = node.parentId
        }
        return chain.reversed()
    }
}

data class RulesState(
    val scripts: List<SieveScriptRecord> = emptyList(),
    val rules: List<SieveRule> = emptyList(),
    val vacation: VacationResponseRecord = VacationResponseRecord(),
    val section: Int = 0, // 0: Sieve 规则, 1: 假期回复
    val loading: Boolean = false,
    val saving: Boolean = false,
    val error: String = "",
)
