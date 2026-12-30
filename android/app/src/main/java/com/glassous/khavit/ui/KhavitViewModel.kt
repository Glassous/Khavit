package com.glassous.khavit.ui

import android.Manifest
import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.glassous.khavit.KhavitApp
import com.glassous.khavit.data.AccountRecord
import com.glassous.khavit.data.AdminApi
import com.glassous.khavit.data.AdminSection
import com.glassous.khavit.data.Attachment
import com.glassous.khavit.data.CalendarEventRecord
import com.glassous.khavit.data.CalendarsApi
import com.glassous.khavit.data.CertificateRecord
import com.glassous.khavit.data.ComposeMode
import com.glassous.khavit.data.ContactCardRecord
import com.glassous.khavit.data.ContactsApi
import com.glassous.khavit.data.CreateAccountInput
import com.glassous.khavit.data.DomainRecord
import com.glassous.khavit.data.Email
import com.glassous.khavit.data.EmailAddress
import com.glassous.khavit.data.FileNodeApi
import com.glassous.khavit.data.FileNodeRecord
import com.glassous.khavit.data.Identity
import com.glassous.khavit.data.JmapException
import com.glassous.khavit.data.MailApi
import com.glassous.khavit.data.MailFilter
import com.glassous.khavit.data.Mailbox
import com.glassous.khavit.data.MainTab
import com.glassous.khavit.data.OutgoingAttachment
import com.glassous.khavit.data.OutgoingEmail
import com.glassous.khavit.data.PushEventClient
import com.glassous.khavit.data.SieveApi
import com.glassous.khavit.data.SieveRule
import com.glassous.khavit.data.SubmitApi
import com.glassous.khavit.data.SystemSettingsRecord
import com.glassous.khavit.data.ThemeMode
import com.glassous.khavit.data.TracerRecord
import com.glassous.khavit.data.VacationApi
import com.glassous.khavit.data.VacationResponseRecord
import com.glassous.khavit.util.AuthResultsParser
import com.glassous.khavit.util.Format
import com.glassous.khavit.util.I18n
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

data class AuthState(
    val user: String = "",
    val accountId: String = "",
    val serverUrl: String = "",
    val isAdmin: Boolean = false,
    val mailboxes: List<Mailbox> = emptyList(),
    val identities: List<Identity> = emptyList(),
    val bootstrapped: Boolean = false,
    val loading: Boolean = false,
    val error: String = "",
) {
    val isLoggedIn: Boolean get() = user.isNotBlank() && accountId.isNotBlank()
    val displayName: String get() = user.substringBefore("@").ifBlank { user }
    val primaryIdentity: Identity? get() = identities.firstOrNull()
    val sortedMailboxes: List<Mailbox>
        get() = mailboxes.sortedWith(compareBy({ I18n.roleOrder(it.role) }, { it.sortOrder }, { it.name }))

    fun mailboxByRole(role: String): Mailbox? =
        mailboxes.firstOrNull { it.role?.equals(role, ignoreCase = true) == true }
}

data class MailState(
    val currentMailboxId: String = "",
    val emails: List<Email> = emptyList(),
    val total: Int = 0,
    val position: Int = 0,
    val hasMore: Boolean = false,
    val loading: Boolean = false,
    val loadingMore: Boolean = false,
    val error: String = "",
    val filter: MailFilter = MailFilter.ALL,
    val searchText: String = "",
    val activeSearch: String = "",
    val selectedEmailId: String? = null,
    val selectedEmail: Email? = null,
    val loadingEmail: Boolean = false,
    val multiSelectedIds: Set<String> = emptySet(),
    val allowRemoteImagesOnceIds: Set<String> = emptySet(),
    val downloadingBlobId: String? = null,
) {
    val isMultiSelect: Boolean get() = multiSelectedIds.isNotEmpty()
}

data class ComposeState(
    val visible: Boolean = false,
    val mode: ComposeMode = ComposeMode.NEW,
    val selectedIdentityId: String? = null,
    val from: EmailAddress? = null,
    val to: List<EmailAddress> = emptyList(),
    val cc: List<EmailAddress> = emptyList(),
    val bcc: List<EmailAddress> = emptyList(),
    val showCc: Boolean = false,
    val subject: String = "",
    val text: String = "",
    val attachments: List<OutgoingAttachment> = emptyList(),
    val uploading: Boolean = false,
    val sending: Boolean = false,
    val draftId: String? = null,
    val autoSaveState: String = "idle", // idle, saving, saved, error
    val sendAt: String? = null,
    val inReplyTo: List<String> = emptyList(),
    val references: List<String> = emptyList(),
) {
    val canSend: Boolean get() = to.isNotEmpty() || cc.isNotEmpty() || bcc.isNotEmpty()
    val hasContent: Boolean
        get() = subject.isNotBlank() || text.isNotBlank() || to.isNotEmpty() || attachments.isNotEmpty()
}

data class SettingsState(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val compactDensity: Boolean = false,
    val notifyEnabled: Boolean = false,
    val undoSendSeconds: Int = 10,
    val allowedImageSenders: List<String> = emptyList(),
    val account: AccountRecord? = null,
    val domains: List<DomainRecord> = emptyList(),
    val loadingAccount: Boolean = false,
    val savingPassword: Boolean = false,
    val savingIdentity: Boolean = false,
    val loadError: String = "",
)

data class AdminState(
    val section: AdminSection = AdminSection.DOMAINS,
    val domains: List<DomainRecord> = emptyList(),
    val accounts: List<AccountRecord> = emptyList(),
    val certificates: List<CertificateRecord> = emptyList(),
    val tracers: List<TracerRecord> = emptyList(),
    val systemInfo: SystemSettingsRecord? = null,
    val loading: Boolean = false,
    val saving: Boolean = false,
    val error: String = "",
) {
    val enabledDomains: List<DomainRecord> get() = domains.filter { it.enable }
    val accountCount: Int get() = accounts.count { it.type == "User" }
    val totalDiskUsed: Long get() = accounts.sumOf { it.usedDiskQuota }

    fun domainName(domainId: String): String =
        domains.firstOrNull { it.id == domainId }?.name ?: "未知域名"
}

enum class AppScreen {
    MAIL,
    SETTINGS,
    ADMIN,
}

class KhavitViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as KhavitApp
    private val client = app.jmapClient
    private val prefs = app.prefs

    private val _auth = MutableStateFlow(AuthState(serverUrl = client.currentServerUrl))
    val auth: StateFlow<AuthState> = _auth.asStateFlow()

    private val _mail = MutableStateFlow(MailState())
    val mail: StateFlow<MailState> = _mail.asStateFlow()

    private val _compose = MutableStateFlow(ComposeState())
    val compose: StateFlow<ComposeState> = _compose.asStateFlow()

    private val _settings = MutableStateFlow(
        SettingsState(
            themeMode = prefs.getThemeMode(),
            compactDensity = prefs.isCompactDensity(),
            notifyEnabled = prefs.isNotifyEnabled(),
            undoSendSeconds = prefs.getUndoSendSeconds(),
            allowedImageSenders = prefs.getAllowedImageSenders(),
        ),
    )
    val settings: StateFlow<SettingsState> = _settings.asStateFlow()

    private val _admin = MutableStateFlow(AdminState())
    val admin: StateFlow<AdminState> = _admin.asStateFlow()

    private val _contacts = MutableStateFlow(ContactsState())
    val contacts: StateFlow<ContactsState> = _contacts.asStateFlow()

    private val _calendar = MutableStateFlow(CalendarState())
    val calendar: StateFlow<CalendarState> = _calendar.asStateFlow()

    private val _drive = MutableStateFlow(DriveState())
    val drive: StateFlow<DriveState> = _drive.asStateFlow()

    private val _rules = MutableStateFlow(RulesState())
    val rules: StateFlow<RulesState> = _rules.asStateFlow()

    private val _mainTab = MutableStateFlow(MainTab.MAIL)
    val mainTab: StateFlow<MainTab> = _mainTab.asStateFlow()

    private val _screen = MutableStateFlow(AppScreen.MAIL)
    val screen: StateFlow<AppScreen> = _screen.asStateFlow()

    private val _pendingSubmission = MutableStateFlow<PendingSubmission?>(null)
    val pendingSubmission: StateFlow<PendingSubmission?> = _pendingSubmission.asStateFlow()

    private val _toast = MutableSharedFlow<String>(extraBufferCapacity = 16)
    val toast: SharedFlow<String> = _toast.asSharedFlow()

    private val pushClient = PushEventClient(client, viewModelScope)
    val pushConnected: StateFlow<Boolean> = pushClient.connected

    private var autoSaveJob: Job? = null
    private var pendingTimerJob: Job? = null

    init {
        ensureNotificationChannel()
        observePushEvents()
        bootstrap()
    }

    override fun onCleared() {
        pushClient.stop()
        super.onCleared()
    }

    private fun ensureNotificationChannel() {
        val nm = app.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        if (nm.getNotificationChannel(NOTIFY_CHANNEL_ID) == null) {
            nm.createNotificationChannel(
                NotificationChannel(
                    NOTIFY_CHANNEL_ID,
                    "新邮件通知",
                    NotificationManager.IMPORTANCE_DEFAULT,
                ).apply { description = "通过 JMAP 实时推送收到新邮件时提醒" },
            )
        }
    }

    private fun observePushEvents() {
        viewModelScope.launch {
            pushClient.stateEvents.collect {
                val prevUnread = _auth.value.mailboxByRole("inbox")?.unreadEmails ?: 0
                val accountId = _auth.value.accountId.ifBlank { return@collect }
                val boxes = runCatching { MailApi.getMailboxes(client, accountId) }.getOrNull()
                if (boxes != null) {
                    _auth.update { it.copy(mailboxes = boxes) }
                    val newUnread = _auth.value.mailboxByRole("inbox")?.unreadEmails ?: 0
                    val delta = newUnread - prevUnread
                    if (delta > 0 && _settings.value.notifyEnabled) {
                        postNewMailNotification(delta)
                    }
                }
                if (_screen.value == AppScreen.MAIL && _mainTab.value == MainTab.MAIL) {
                    loadFirstPage()
                }
            }
        }
    }

    private fun postNewMailNotification(newCount: Int) {
        if (ContextCompat.checkSelfPermission(app, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            return
        }
        val nm = app.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val notif = NotificationCompat.Builder(app, NOTIFY_CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_email)
            .setContentTitle("Khavit 邮局")
            .setContentText("收到 $newCount 封新邮件")
            .setAutoCancel(true)
            .build()
        nm.notify(NOTIFY_ID, notif)
    }

    fun selectMainTab(tab: MainTab) {
        _mainTab.value = tab
        _screen.value = AppScreen.MAIL
        when (tab) {
            MainTab.MAIL -> Unit
            MainTab.CONTACTS -> if (_contacts.value.contacts.isEmpty()) loadContacts()
            MainTab.CALENDAR -> if (_calendar.value.events.isEmpty()) loadCalendar()
            MainTab.DRIVE -> if (_drive.value.nodes.isEmpty()) loadDrive()
            MainTab.RULES -> if (_rules.value.scripts.isEmpty()) loadRules()
        }
    }

    private fun emitToast(message: String) {
        _toast.tryEmit(message)
    }

    fun navigateTo(target: AppScreen) {
        _screen.value = target
        if (target == AppScreen.SETTINGS) loadSettingsAccount()
        if (target == AppScreen.ADMIN) loadAdmin()
    }

    /* ---------------- Auth ---------------- */

    private fun bootstrap() {
        if (!client.authenticated) {
            _auth.update { it.copy(bootstrapped = true) }
            return
        }
        viewModelScope.launch {
            _auth.update { it.copy(loading = true, error = "") }
            try {
                hydrate()
            } catch (e: JmapException) {
                if (e.isAuth) client.logout()
            } catch (_: Exception) {
                // Keep saved credentials on transient offline launch
            } finally {
                _auth.update { it.copy(loading = false, bootstrapped = true) }
            }
        }
    }

    fun login(serverUrl: String, email: String, password: String) {
        if (!email.contains("@")) {
            _auth.update { it.copy(error = "请输入完整邮箱地址") }
            return
        }
        if (password.isBlank()) {
            _auth.update { it.copy(error = "请输入密码") }
            return
        }
        viewModelScope.launch {
            _auth.update { it.copy(loading = true, error = "") }
            client.setCredentials(serverUrl, email, password)
            try {
                hydrate()
                _auth.update { it.copy(serverUrl = client.currentServerUrl, loading = false, bootstrapped = true) }
            } catch (e: Exception) {
                val msg = if (e is JmapException && e.isAuth) {
                    "邮箱地址或密码不正确"
                } else {
                    I18n.describeError(e, "登录失败，请检查服务器连接")
                }
                client.logout()
                _auth.update { it.copy(loading = false, error = msg, bootstrapped = true) }
            }
        }
    }

    private suspend fun hydrate() {
        val accountId = client.primaryAccountId()
        val session = client.discover()
        val isAdmin = client.isAdmin()
        val mailboxes = runCatching { MailApi.getMailboxes(client, accountId) }.getOrDefault(emptyList())
        val identities = runCatching { SubmitApi.getIdentities(client, accountId) }.getOrDefault(emptyList())
        _auth.update {
            it.copy(
                user = session.username.ifBlank { client.username },
                accountId = accountId,
                serverUrl = client.currentServerUrl,
                isAdmin = isAdmin,
                mailboxes = mailboxes,
                identities = identities,
                error = "",
            )
        }
        val initialBox = _auth.value.mailboxByRole("inbox") ?: _auth.value.sortedMailboxes.firstOrNull()
        if (initialBox != null) {
            selectMailbox(initialBox.id)
        }
        pushClient.start()
    }

    fun refreshMailboxes() {
        val accountId = _auth.value.accountId.ifBlank { return }
        viewModelScope.launch {
            runCatching { MailApi.getMailboxes(client, accountId) }.onSuccess { boxes ->
                _auth.update { it.copy(mailboxes = boxes) }
            }
        }
    }

    fun createFolder(name: String, parentId: String? = null) {
        val accountId = _auth.value.accountId.ifBlank { return }
        val trimmed = name.trim()
        if (trimmed.isBlank()) return
        viewModelScope.launch {
            runCatching {
                MailApi.createMailbox(client, accountId, trimmed, parentId)
                refreshMailboxes()
                emitToast("已创建文件夹「$trimmed」")
            }.onFailure { emitToast(I18n.describeError(it, "创建文件夹失败")) }
        }
    }

    fun renameFolder(mailbox: Mailbox, newName: String) {
        val accountId = _auth.value.accountId.ifBlank { return }
        val trimmed = newName.trim()
        if (trimmed.isBlank()) return
        viewModelScope.launch {
            runCatching {
                MailApi.renameMailbox(client, accountId, mailbox.id, trimmed)
                refreshMailboxes()
                emitToast("已重命名为「$trimmed」")
            }.onFailure { emitToast(I18n.describeError(it, "重命名失败")) }
        }
    }

    fun deleteFolder(mailbox: Mailbox) {
        val accountId = _auth.value.accountId.ifBlank { return }
        viewModelScope.launch {
            runCatching {
                MailApi.deleteMailbox(client, accountId, mailbox.id)
                if (_mail.value.currentMailboxId == mailbox.id) {
                    _auth.value.mailboxByRole("inbox")?.let { selectMailbox(it.id) }
                }
                refreshMailboxes()
                emitToast("已删除文件夹「${mailbox.name}」")
            }.onFailure { emitToast(I18n.describeError(it, "删除文件夹失败")) }
        }
    }

    fun toggleEmailTag(email: Email, mailbox: Mailbox) {
        val accountId = _auth.value.accountId.ifBlank { return }
        val present = email.mailboxIds[mailbox.id] != true
        viewModelScope.launch {
            runCatching {
                MailApi.toggleEmailMailbox(client, accountId, listOf(email.id), mailbox.id, present)
                _mail.update { s ->
                    val patch: (Email) -> Email = { e ->
                        if (e.id != email.id) e
                        else {
                            val map = e.mailboxIds.toMutableMap()
                            if (present) map[mailbox.id] = true else map.remove(mailbox.id)
                            e.copy(mailboxIds = map)
                        }
                    }
                    s.copy(
                        emails = s.emails.map(patch),
                        selectedEmail = s.selectedEmail?.let(patch),
                    )
                }
                refreshMailboxes()
                emitToast(if (present) "已添加标签「${I18n.mailboxLabel(mailbox)}」" else "已移除标签「${I18n.mailboxLabel(mailbox)}」")
            }.onFailure { emitToast(I18n.describeError(it, "更新标签失败")) }
        }
    }

    fun exportRawEmail(context: Context, email: Email) {
        viewModelScope.launch {
            try {
                val safeSubject = (email.subject ?: "message").replace(Regex("[\\\\/:*?\"<>|]"), "_").take(40)
                val filename = "${safeSubject}.eml"
                val bytes = if (!email.blobId.isNullOrBlank()) {
                    runCatching { MailApi.downloadRawEmail(client, email.blobId, filename) }
                        .getOrElse { AuthResultsParser.buildFallbackEml(email).toByteArray(Charsets.UTF_8) }
                } else {
                    AuthResultsParser.buildFallbackEml(email).toByteArray(Charsets.UTF_8)
                }
                val dir = File(context.cacheDir, "eml").apply { mkdirs() }
                val file = File(dir, filename)
                file.writeBytes(bytes)
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "message/rfc822"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(Intent.createChooser(intent, "导出原始邮件").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            } catch (e: Exception) {
                emitToast(I18n.describeError(e, "导出失败"))
            }
        }
    }

    fun logout() {
        pushClient.stop()
        client.logout()
        autoSaveJob?.cancel()
        pendingTimerJob?.cancel()
        _auth.value = AuthState(serverUrl = client.currentServerUrl, bootstrapped = true)
        _mail.value = MailState()
        _compose.value = ComposeState()
        _admin.value = AdminState()
        _contacts.value = ContactsState()
        _calendar.value = CalendarState()
        _drive.value = DriveState()
        _rules.value = RulesState()
        _pendingSubmission.value = null
        _mainTab.value = MainTab.MAIL
        _screen.value = AppScreen.MAIL
    }

    /* ---------------- Mail List & Reader ---------------- */

    fun selectMailbox(mailboxId: String) {
        _screen.value = AppScreen.MAIL
        _mail.update {
            it.copy(
                currentMailboxId = mailboxId,
                activeSearch = "",
                searchText = "",
                filter = MailFilter.ALL,
                selectedEmailId = null,
                selectedEmail = null,
                multiSelectedIds = emptySet(),
            )
        }
        loadFirstPage()
    }

    fun setFilter(filter: MailFilter) {
        _mail.update { it.copy(filter = filter, multiSelectedIds = emptySet()) }
        loadFirstPage()
    }

    fun updateSearchText(text: String) {
        _mail.update { it.copy(searchText = text) }
    }

    fun runSearch(text: String = _mail.value.searchText) {
        val trimmed = text.trim()
        if (trimmed.isBlank()) {
            clearSearch()
            return
        }
        _mail.update { it.copy(searchText = trimmed, activeSearch = trimmed, multiSelectedIds = emptySet()) }
        loadFirstPage()
    }

    fun clearSearch() {
        _mail.update { it.copy(searchText = "", activeSearch = "", multiSelectedIds = emptySet()) }
        loadFirstPage()
    }

    fun loadFirstPage() {
        val accountId = _auth.value.accountId.ifBlank { return }
        val mailboxId = _mail.value.currentMailboxId.ifBlank { return }
        val search = _mail.value.activeSearch
        val filter = _mail.value.filter
        viewModelScope.launch {
            _mail.update { it.copy(loading = true, error = "") }
            try {
                val res = if (search.isNotBlank()) {
                    MailApi.searchEmails(client, accountId, search, PAGE_SIZE, 0)
                } else {
                    MailApi.listEmails(client, accountId, mailboxId, PAGE_SIZE, 0, filter)
                }
                _mail.update {
                    it.copy(
                        emails = res.emails,
                        total = res.total,
                        position = res.position,
                        hasMore = res.hasMore,
                        loading = false,
                    )
                }
                refreshMailboxes()
            } catch (e: Exception) {
                _mail.update {
                    it.copy(loading = false, error = I18n.describeError(e, "加载邮件失败"))
                }
            }
        }
    }

    fun loadMore() {
        val state = _mail.value
        val accountId = _auth.value.accountId.ifBlank { return }
        if (state.loadingMore || !state.hasMore || state.currentMailboxId.isBlank()) return
        viewModelScope.launch {
            _mail.update { it.copy(loadingMore = true) }
            try {
                val res = if (state.activeSearch.isNotBlank()) {
                    MailApi.searchEmails(client, accountId, state.activeSearch, PAGE_SIZE, state.position)
                } else {
                    MailApi.listEmails(
                        client, accountId, state.currentMailboxId, PAGE_SIZE, state.position, state.filter,
                    )
                }
                val known = _mail.value.emails.mapTo(mutableSetOf()) { it.id }
                _mail.update {
                    it.copy(
                        emails = it.emails + res.emails.filter { e -> e.id !in known },
                        total = res.total,
                        position = res.position,
                        hasMore = res.hasMore,
                        loadingMore = false,
                    )
                }
            } catch (_: Exception) {
                _mail.update { it.copy(loadingMore = false) }
            }
        }
    }

    fun openEmail(id: String) {
        val accountId = _auth.value.accountId.ifBlank { return }
        _mail.update { it.copy(selectedEmailId = id, selectedEmail = null, loadingEmail = true) }
        viewModelScope.launch {
            try {
                val email = MailApi.getEmail(client, accountId, id)
                _mail.update { it.copy(selectedEmail = email, loadingEmail = false) }
                if (email != null && !email.isSeen) {
                    runCatching {
                        MailApi.markSeen(client, accountId, listOf(id), true)
                        applyLocalKeywordPatch(setOf(id), "\$seen", true)
                        refreshMailboxes()
                    }.onFailure { e ->
                        emitToast(I18n.describeError(e, "标记已读失败"))
                    }
                }
            } catch (e: Exception) {
                _mail.update { it.copy(loadingEmail = false) }
                emitToast(I18n.describeError(e, "读取邮件失败"))
            }
        }
    }

    fun closeEmail() {
        _mail.update { it.copy(selectedEmailId = null, selectedEmail = null, loadingEmail = false) }
    }

    private fun applyLocalKeywordPatch(ids: Set<String>, keyword: String, value: Boolean) {
        _mail.update { state ->
            val updateKeywords: (Email) -> Email = { email ->
                if (email.id !in ids) email
                else {
                    val map = email.keywords.toMutableMap()
                    if (value) map[keyword] = true else map.remove(keyword)
                    email.copy(keywords = map)
                }
            }
            state.copy(
                emails = state.emails.map(updateKeywords),
                selectedEmail = state.selectedEmail?.let(updateKeywords),
            )
        }
    }

    fun toggleStar(email: Email) {
        val accountId = _auth.value.accountId.ifBlank { return }
        val next = !email.isStarred
        applyLocalKeywordPatch(setOf(email.id), "\$flagged", next)
        viewModelScope.launch {
            runCatching { MailApi.toggleStar(client, accountId, listOf(email.id), next) }
                .onFailure {
                    applyLocalKeywordPatch(setOf(email.id), "\$flagged", !next)
                    emitToast(I18n.describeError(it, "星标更新失败"))
                }
        }
    }

    fun toggleRead(email: Email, seen: Boolean) {
        val accountId = _auth.value.accountId.ifBlank { return }
        applyLocalKeywordPatch(setOf(email.id), "\$seen", seen)
        viewModelScope.launch {
            runCatching {
                MailApi.markSeen(client, accountId, listOf(email.id), seen)
                refreshMailboxes()
            }.onFailure {
                applyLocalKeywordPatch(setOf(email.id), "\$seen", !seen)
                emitToast(I18n.describeError(it, "标记已读失败"))
            }
        }
    }

    fun archiveEmails(ids: Set<String>) {
        val accountId = _auth.value.accountId.ifBlank { return }
        val target = _auth.value.mailboxByRole("archive") ?: _auth.value.mailboxByRole("trash") ?: return
        if (ids.isEmpty()) return
        viewModelScope.launch {
            runCatching {
                MailApi.moveEmails(client, accountId, ids.toList(), target.id)
                _mail.update { s ->
                    s.copy(
                        emails = s.emails.filterNot { it.id in ids },
                        selectedEmailId = if (s.selectedEmailId in ids) null else s.selectedEmailId,
                        selectedEmail = if (s.selectedEmail?.id in ids) null else s.selectedEmail,
                        multiSelectedIds = emptySet(),
                    )
                }
                refreshMailboxes()
                emitToast("已归档 ${ids.size} 封邮件")
            }.onFailure { emitToast(I18n.describeError(it, "归档失败")) }
        }
    }

    fun moveEmails(ids: Set<String>, targetMailbox: Mailbox) {
        val accountId = _auth.value.accountId.ifBlank { return }
        if (ids.isEmpty()) return
        viewModelScope.launch {
            runCatching {
                MailApi.moveEmails(client, accountId, ids.toList(), targetMailbox.id)
                _mail.update { s ->
                    s.copy(
                        emails = s.emails.filterNot { it.id in ids },
                        selectedEmailId = if (s.selectedEmailId in ids) null else s.selectedEmailId,
                        selectedEmail = if (s.selectedEmail?.id in ids) null else s.selectedEmail,
                        multiSelectedIds = emptySet(),
                    )
                }
                refreshMailboxes()
                emitToast("已移动到${I18n.mailboxLabel(targetMailbox)}")
            }.onFailure { emitToast(I18n.describeError(it, "移动失败")) }
        }
    }

    fun deleteEmails(ids: Set<String>) {
        val accountId = _auth.value.accountId.ifBlank { return }
        if (ids.isEmpty()) return
        val trashId = _auth.value.mailboxByRole("trash")?.id
        val currentId = _mail.value.currentMailboxId
        viewModelScope.launch {
            runCatching {
                val action = MailApi.deleteEmails(client, accountId, ids.toList(), trashId, currentId)
                _mail.update { s ->
                    s.copy(
                        emails = s.emails.filterNot { it.id in ids },
                        selectedEmailId = if (s.selectedEmailId in ids) null else s.selectedEmailId,
                        selectedEmail = if (s.selectedEmail?.id in ids) null else s.selectedEmail,
                        multiSelectedIds = emptySet(),
                    )
                }
                refreshMailboxes()
                emitToast(if (action == "destroyed") "已永久删除" else "已移入回收站")
            }.onFailure { emitToast(I18n.describeError(it, "删除失败")) }
        }
    }

    fun toggleMultiSelect(id: String) {
        _mail.update { s ->
            val next = s.multiSelectedIds.toMutableSet()
            if (!next.add(id)) next.remove(id)
            s.copy(multiSelectedIds = next)
        }
    }

    fun selectAllVisible() {
        _mail.update { s ->
            val all = s.emails.mapTo(mutableSetOf()) { it.id }
            s.copy(multiSelectedIds = if (s.multiSelectedIds.size == all.size) emptySet() else all)
        }
    }

    fun clearMultiSelect() {
        _mail.update { it.copy(multiSelectedIds = emptySet()) }
    }

    fun bulkRead(seen: Boolean) {
        val accountId = _auth.value.accountId.ifBlank { return }
        val ids = _mail.value.multiSelectedIds
        if (ids.isEmpty()) return
        applyLocalKeywordPatch(ids, "\$seen", seen)
        _mail.update { it.copy(multiSelectedIds = emptySet()) }
        viewModelScope.launch {
            runCatching {
                MailApi.markSeen(client, accountId, ids.toList(), seen)
                refreshMailboxes()
                emitToast(if (seen) "已标记为已读" else "已标记为未读")
            }.onFailure {
                applyLocalKeywordPatch(ids, "\$seen", !seen)
                emitToast(I18n.describeError(it, "批量标记失败"))
            }
        }
    }

    fun allowRemoteImagesOnce(emailId: String) {
        _mail.update { it.copy(allowRemoteImagesOnceIds = it.allowRemoteImagesOnceIds + emailId) }
    }

    fun allowRemoteImagesForDomain(domain: String) {
        prefs.allowImageSender(domain)
        _settings.update { it.copy(allowedImageSenders = prefs.getAllowedImageSenders()) }
        emitToast("已始终允许加载来自 $domain 的图片")
    }

    fun downloadAndOpenAttachment(context: Context, attachment: Attachment) {
        val name = attachment.name?.ifBlank { "attachment" } ?: "attachment"
        viewModelScope.launch {
            _mail.update { it.copy(downloadingBlobId = attachment.blobId) }
            try {
                val bytes = client.downloadBlob(attachment.blobId, name, attachment.type)
                val dir = File(context.cacheDir, "attachments").apply { mkdirs() }
                val safeName = name.replace(Regex("[\\\\/:*?\"<>|]"), "_")
                val file = File(dir, safeName)
                file.writeBytes(bytes)
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                val intent = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(uri, attachment.type.ifBlank { "*/*" })
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(Intent.createChooser(intent, "打开附件").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            } catch (e: Exception) {
                emitToast(I18n.describeError(e, "下载附件失败"))
            } finally {
                _mail.update { it.copy(downloadingBlobId = null) }
            }
        }
    }

    /* ---------------- Compose ---------------- */

    private fun primaryFrom(): EmailAddress? =
        _auth.value.primaryIdentity?.let { EmailAddress(it.name, it.email) }

    fun openComposeNew(prefillTo: EmailAddress? = null) {
        autoSaveJob?.cancel()
        val id = _auth.value.primaryIdentity
        val sig = id?.textSignature?.takeIf { it.isNotBlank() }?.let { "\n\n--\n$it" }.orEmpty()
        _compose.value = ComposeState(
            visible = true,
            mode = ComposeMode.NEW,
            selectedIdentityId = id?.id,
            from = id?.let { EmailAddress(it.name, it.email) },
            to = listOfNotNull(prefillTo),
            text = sig,
        )
    }

    fun selectComposeIdentity(identity: Identity) {
        _compose.update {
            it.copy(
                selectedIdentityId = identity.id,
                from = EmailAddress(identity.name, identity.email),
            )
        }
    }

    fun addDriveAttachment(node: FileNodeRecord) {
        val blobId = node.blobId ?: return
        _compose.update { s ->
            if (s.attachments.any { it.blobId == blobId }) s
            else s.copy(
                attachments = s.attachments + OutgoingAttachment(
                    blobId = blobId,
                    type = node.mediaType ?: "application/octet-stream",
                    name = node.name,
                    size = node.size,
                ),
            )
        }
        emitToast("已添加网盘附件：${node.name}")
        scheduleAutoSave()
    }

    fun setComposeSendAt(iso: String?) {
        _compose.update { it.copy(sendAt = iso) }
    }

    fun openReply(email: Email, all: Boolean = false) {
        autoSaveJob?.cancel()
        val self = _auth.value.user.lowercase()
        val baseTo = (email.replyTo.ifEmpty { email.from }).filter { it.email.lowercase() != self }
        val extraCc = if (all) {
            (email.to + email.cc)
                .filter { it.email.lowercase() != self && baseTo.none { t -> t.email.equals(it.email, true) } }
                .distinctBy { it.email.lowercase() }
        } else {
            emptyList()
        }
        val subject = email.subject?.let { if (it.startsWith("Re:", true)) it else "Re: $it" } ?: "Re: "
        val quoteFrom = email.from.firstOrNull()?.let { Format.formatAddress(it) } ?: "未知发件人"
        val quoteTime = Format.formatQuoteTime(email.displayTime)
        val bodySource = email.bodyValues.values.joinToString("\n") { it.value }.ifBlank { email.preview }.take(3000)
        val plainQuote = "\n\n\n----- 原始邮件 -----\n$quoteFrom 于 $quoteTime 写道：\n$bodySource"

        _compose.value = ComposeState(
            visible = true,
            mode = if (all) ComposeMode.REPLY_ALL else ComposeMode.REPLY,
            from = primaryFrom(),
            to = baseTo,
            cc = extraCc,
            showCc = extraCc.isNotEmpty(),
            subject = subject,
            text = plainQuote,
            inReplyTo = email.messageId,
            references = email.references + email.messageId,
        )
    }

    fun openForward(email: Email) {
        autoSaveJob?.cancel()
        val subject = email.subject?.let { if (it.startsWith("Fwd:", true)) it else "Fwd: $it" } ?: "Fwd: "
        val bodySource = email.bodyValues.values.joinToString("\n") { it.value }.ifBlank { email.preview }.take(6000)
        val header = listOf(
            "---------- 转发的邮件 ----------",
            "发件人：${email.from.firstOrNull()?.email.orEmpty()}",
            "时间：${Format.formatQuoteTime(email.displayTime)}",
            "主题：${email.subject.orEmpty()}",
            "",
        ).joinToString("\n")
        _compose.value = ComposeState(
            visible = true,
            mode = ComposeMode.FORWARD,
            from = primaryFrom(),
            subject = subject,
            text = "\n\n$header$bodySource",
        )
    }

    fun updateCompose(transform: (ComposeState) -> ComposeState) {
        _compose.update(transform)
        scheduleAutoSave()
    }

    fun closeCompose() {
        val state = _compose.value
        if (state.hasContent && state.autoSaveState != "saved") {
            persistDraft()
        }
        autoSaveJob?.cancel()
        _compose.update { it.copy(visible = false) }
    }

    private fun scheduleAutoSave() {
        if (!_compose.value.visible) return
        autoSaveJob?.cancel()
        autoSaveJob = viewModelScope.launch {
            delay(1800)
            persistDraft()
        }
    }

    private fun buildOutgoing(state: ComposeState): OutgoingEmail = OutgoingEmail(
        from = listOfNotNull(state.from),
        to = state.to,
        cc = state.cc,
        bcc = state.bcc,
        subject = state.subject,
        text = state.text,
        attachments = state.attachments,
        inReplyTo = state.inReplyTo,
        references = state.references,
    )

    fun persistDraft() {
        val state = _compose.value
        val accountId = _auth.value.accountId.ifBlank { return }
        val draftsId = _auth.value.mailboxByRole("drafts")?.id ?: return
        if (!state.hasContent) return
        viewModelScope.launch {
            _compose.update { it.copy(autoSaveState = "saving") }
            try {
                val id = SubmitApi.saveDraft(client, accountId, draftsId, buildOutgoing(state), state.draftId)
                _compose.update { it.copy(draftId = id, autoSaveState = "saved") }
            } catch (_: Exception) {
                _compose.update { it.copy(autoSaveState = "error") }
            }
        }
    }

    fun uploadAttachments(resolver: ContentResolver, uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            _compose.update { it.copy(uploading = true) }
            uris.forEach { uri ->
                val name = queryDisplayName(resolver, uri) ?: "附件"
                val mime = resolver.getType(uri) ?: "application/octet-stream"
                runCatching {
                    val bytes = resolver.openInputStream(uri)?.use { it.readBytes() }
                        ?: throw IllegalStateException("无法读取文件")
                    val uploaded = client.upload(bytes, mime)
                    _compose.update { s ->
                        s.copy(
                            attachments = s.attachments + OutgoingAttachment(
                                blobId = uploaded.blobId,
                                type = uploaded.type.ifBlank { mime },
                                name = name,
                                size = uploaded.size,
                            ),
                        )
                    }
                }.onFailure {
                    emitToast("附件上传失败：$name")
                }
            }
            _compose.update { it.copy(uploading = false) }
            scheduleAutoSave()
        }
    }

    fun removeAttachment(blobId: String) {
        _compose.update { s ->
            s.copy(attachments = s.attachments.filterNot { it.blobId == blobId })
        }
        scheduleAutoSave()
    }

    fun sendEmail() {
        val state = _compose.value
        val accountId = _auth.value.accountId.ifBlank { return }
        val identity = _auth.value.identities.firstOrNull { it.id == state.selectedIdentityId }
            ?: _auth.value.primaryIdentity
            ?: run {
                emitToast("缺少发信身份，请先在设置中检查账号")
                return
            }
        val draftsId = _auth.value.mailboxByRole("drafts")?.id ?: run {
            emitToast("找不到草稿箱")
            return
        }
        val sentId = _auth.value.mailboxByRole("sent")?.id ?: run {
            emitToast("找不到已发送文件夹")
            return
        }
        if (!state.canSend) {
            emitToast("请至少填写一个收件人")
            return
        }

        val scheduled = state.sendAt
        val holdSeconds = if (scheduled.isNullOrBlank()) _settings.value.undoSendSeconds else 0

        autoSaveJob?.cancel()
        viewModelScope.launch {
            _compose.update { it.copy(sending = true) }
            try {
                val (_, submissionId) = SubmitApi.sendEmail(
                    client = client,
                    accountId = accountId,
                    identity = identity,
                    draftsMailboxId = draftsId,
                    sentMailboxId = sentId,
                    input = buildOutgoing(state),
                    existingDraftId = state.draftId,
                    sendAt = scheduled,
                    holdForSeconds = holdSeconds,
                )
                val subject = state.subject.ifBlank { "(无主题)" }
                _compose.value = ComposeState()
                if (!scheduled.isNullOrBlank()) {
                    emitToast("已安排定时发送")
                } else if (holdSeconds > 0) {
                    _pendingSubmission.value = PendingSubmission(submissionId, subject, holdSeconds)
                    pendingTimerJob?.cancel()
                    pendingTimerJob = viewModelScope.launch {
                        delay(holdSeconds * 1000L)
                        _pendingSubmission.value = null
                    }
                    emitToast("邮件已提交（${holdSeconds} 秒内可撤销）")
                } else {
                    emitToast("邮件已发送")
                }
                refreshMailboxes()
                loadFirstPage()
            } catch (e: Exception) {
                _compose.update { it.copy(sending = false) }
                emitToast(I18n.describeError(e, "发送失败，请稍后重试"))
            }
        }
    }

    fun cancelPendingSubmission() {
        val pending = _pendingSubmission.value ?: return
        val accountId = _auth.value.accountId.ifBlank { return }
        pendingTimerJob?.cancel()
        _pendingSubmission.value = null
        viewModelScope.launch {
            runCatching {
                SubmitApi.cancelSubmission(client, accountId, pending.submissionId)
                refreshMailboxes()
                emitToast("已撤销发送")
            }.onFailure { emitToast(I18n.describeError(it, "撤销失败")) }
        }
    }

    private fun queryDisplayName(resolver: ContentResolver, uri: Uri): String? {
        return resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }

    /* ---------------- Settings ---------------- */

    private fun loadSettingsAccount() {
        if (!_auth.value.isAdmin) return
        val accountId = _auth.value.accountId.ifBlank { return }
        viewModelScope.launch {
            _settings.update { it.copy(loadingAccount = true, loadError = "") }
            try {
                val acc = AdminApi.getAccountById(client, accountId)
                val domains = runCatching { AdminApi.listDomains(client) }.getOrDefault(emptyList())
                _settings.update { it.copy(account = acc, domains = domains, loadingAccount = false) }
            } catch (e: Exception) {
                _settings.update {
                    it.copy(
                        loadingAccount = false,
                        loadError = I18n.describeError(e, "读取账号信息失败"),
                    )
                }
            }
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        prefs.saveThemeMode(mode)
        _settings.update { it.copy(themeMode = mode) }
    }

    fun setCompactDensity(compact: Boolean) {
        prefs.saveCompactDensity(compact)
        _settings.update { it.copy(compactDensity = compact) }
        emitToast(if (compact) "已切换为紧凑列表" else "已切换为舒适列表")
    }

    fun clearAllowedImageSenders() {
        prefs.clearAllowedImageSenders()
        _settings.update { it.copy(allowedImageSenders = emptyList()) }
        emitToast("已清空放行名单")
    }

    fun setNotifyEnabled(enabled: Boolean) {
        prefs.saveNotifyEnabled(enabled)
        _settings.update { it.copy(notifyEnabled = enabled) }
        emitToast(if (enabled) "已开启新邮件通知" else "已关闭新邮件通知")
    }

    fun setUndoSendSeconds(seconds: Int) {
        val clamped = seconds.coerceIn(0, 60)
        prefs.saveUndoSendSeconds(clamped)
        _settings.update { it.copy(undoSendSeconds = clamped) }
    }

    fun savePrimaryIdentity(displayName: String, textSignature: String) {
        val accountId = _auth.value.accountId.ifBlank { return }
        val primary = _auth.value.primaryIdentity ?: run {
            emitToast("未找到发信身份")
            return
        }
        viewModelScope.launch {
            _settings.update { it.copy(savingIdentity = true) }
            try {
                SubmitApi.saveIdentity(
                    client = client,
                    accountId = accountId,
                    id = primary.id,
                    name = displayName.trim(),
                    email = primary.email,
                    textSignature = textSignature,
                )
                val refreshed = runCatching { SubmitApi.getIdentities(client, accountId) }.getOrNull()
                if (refreshed != null) _auth.update { it.copy(identities = refreshed) }
                emitToast("发信身份与签名已保存")
            } catch (e: Exception) {
                emitToast(I18n.describeError(e, "保存身份失败"))
            } finally {
                _settings.update { it.copy(savingIdentity = false) }
            }
        }
    }

    fun changeOwnPassword(newPassword: String, onDone: (Boolean) -> Unit) {
        val accountId = _auth.value.accountId.ifBlank { return }
        viewModelScope.launch {
            _settings.update { it.copy(savingPassword = true) }
            try {
                AdminApi.setAccountPassword(client, accountId, newPassword)
                emitToast("密码已更新，下次登录请使用新密码")
                onDone(true)
            } catch (e: Exception) {
                emitToast(I18n.describeError(e, "修改密码失败"))
                onDone(false)
            } finally {
                _settings.update { it.copy(savingPassword = false) }
            }
        }
    }

    /* ---------------- Admin ---------------- */

    fun setAdminSection(section: AdminSection) {
        _admin.update { it.copy(section = section) }
    }

    fun loadAdmin() {
        viewModelScope.launch {
            _admin.update { it.copy(loading = true, error = "") }
            try {
                val domains = AdminApi.listDomains(client)
                val accounts = AdminApi.listAccounts(client)
                val certs = runCatching { AdminApi.listCertificates(client) }.getOrDefault(emptyList())
                val tracers = runCatching { AdminApi.listTracers(client) }.getOrDefault(emptyList())
                val sys = runCatching { AdminApi.getSystemSettings(client) }.getOrNull()
                _admin.update {
                    it.copy(
                        domains = domains,
                        accounts = accounts,
                        certificates = certs,
                        tracers = tracers,
                        systemInfo = sys,
                        loading = false,
                    )
                }
            } catch (e: Exception) {
                _admin.update {
                    it.copy(loading = false, error = I18n.describeError(e, "加载管理数据失败"))
                }
            }
        }
    }

    fun updateTracerLevel(tracer: TracerRecord, level: String) {
        viewModelScope.launch {
            runCatching {
                AdminApi.updateTracerLevel(client, tracer.id, level)
                _admin.update { s ->
                    s.copy(tracers = s.tracers.map { if (it.id == tracer.id) it.copy(level = level) else it })
                }
                emitToast("日志级别已更新为 $level")
            }.onFailure { emitToast(I18n.describeError(it, "更新日志级别失败")) }
        }
    }

    fun addAccountCredential(account: AccountRecord, type: String, secret: String, description: String) {
        viewModelScope.launch {
            runCatching {
                AdminApi.addAccountCredential(client, account, type, secret, description)
                loadAdmin()
                emitToast("已添加 $type 凭据")
            }.onFailure { emitToast(I18n.describeError(it, "添加凭据失败")) }
        }
    }

    fun removeAccountCredential(account: AccountRecord, key: String) {
        viewModelScope.launch {
            runCatching {
                AdminApi.removeAccountCredential(client, account, key)
                loadAdmin()
                emitToast("已移除凭据")
            }.onFailure { emitToast(I18n.describeError(it, "移除凭据失败")) }
        }
    }

    fun addDomain(name: String, onResult: (Boolean, String?) -> Unit) {
        viewModelScope.launch {
            _admin.update { it.copy(saving = true, error = "") }
            try {
                AdminApi.createDomain(client, name.trim().lowercase())
                loadAdmin()
                emitToast("域名已添加，请配置 DNS 记录")
                onResult(true, null)
            } catch (e: Exception) {
                val msg = I18n.describeError(e, "创建域名失败")
                _admin.update { it.copy(error = msg) }
                onResult(false, msg)
            } finally {
                _admin.update { it.copy(saving = false) }
            }
        }
    }

    fun toggleDomain(domain: DomainRecord) {
        viewModelScope.launch {
            runCatching {
                AdminApi.updateDomainEnable(client, domain.id, !domain.enable)
                loadAdmin()
                emitToast(if (domain.enable) "域名已停用" else "域名已启用")
            }.onFailure { emitToast(I18n.describeError(it, "更新域名失败")) }
        }
    }

    fun addAccount(input: CreateAccountInput, onResult: (Boolean, String?) -> Unit) {
        viewModelScope.launch {
            _admin.update { it.copy(saving = true, error = "") }
            try {
                AdminApi.createAccount(client, input)
                loadAdmin()
                emitToast("账号已创建")
                onResult(true, null)
            } catch (e: Exception) {
                val msg = I18n.describeError(e, "创建账号失败")
                _admin.update { it.copy(error = msg) }
                onResult(false, msg)
            } finally {
                _admin.update { it.copy(saving = false) }
            }
        }
    }

    fun updateAccount(
        account: AccountRecord,
        newPassword: String,
        quotaBytes: Long,
        aliases: List<String>,
        description: String,
        onResult: (Boolean, String?) -> Unit,
    ) {
        viewModelScope.launch {
            _admin.update { it.copy(saving = true, error = "") }
            try {
                if (newPassword.isNotBlank()) {
                    AdminApi.setAccountPassword(client, account.id, newPassword)
                }
                if (quotaBytes != account.quotas.maxDiskQuota) {
                    AdminApi.setAccountQuota(client, account.id, quotaBytes)
                }
                val currentAliases = account.aliases.values.map { it.name }
                if (aliases != currentAliases) {
                    AdminApi.setAccountAliases(client, account.id, aliases, account.domainId)
                }
                if (description != (account.description ?: "")) {
                    AdminApi.setAccountDescription(client, account.id, description)
                }
                loadAdmin()
                emitToast("已保存")
                onResult(true, null)
            } catch (e: Exception) {
                val msg = I18n.describeError(e, "保存失败")
                _admin.update { it.copy(error = msg) }
                onResult(false, msg)
            } finally {
                _admin.update { it.copy(saving = false) }
            }
        }
    }

    fun deleteAccount(account: AccountRecord) {
        viewModelScope.launch {
            runCatching {
                AdminApi.destroyAccount(client, account.id)
                loadAdmin()
                emitToast("已删除账号 ${account.emailAddress ?: account.name}")
            }.onFailure { emitToast(I18n.describeError(it, "删除账号失败")) }
        }
    }

    /* ---------------- Contacts ---------------- */

    fun updateContactsQuery(q: String) {
        _contacts.update { it.copy(query = q) }
    }

    fun loadContacts() {
        val accountId = _auth.value.accountId.ifBlank { return }
        viewModelScope.launch {
            _contacts.update { it.copy(loading = true, error = "") }
            try {
                val books = runCatching { ContactsApi.listAddressBooks(client, accountId) }.getOrDefault(emptyList())
                val list = ContactsApi.listContacts(client, accountId)
                _contacts.update { it.copy(addressBooks = books, contacts = list, loading = false) }
            } catch (e: Exception) {
                _contacts.update { it.copy(loading = false, error = I18n.describeError(e, "加载通讯录失败")) }
            }
        }
    }

    fun saveContact(record: ContactCardRecord, onDone: (Boolean) -> Unit = {}) {
        val accountId = _auth.value.accountId.ifBlank { return }
        viewModelScope.launch {
            _contacts.update { it.copy(saving = true) }
            try {
                val bookId = _contacts.value.addressBooks.firstOrNull { it.isDefault }?.id
                    ?: _contacts.value.addressBooks.firstOrNull()?.id
                val payload = if (record.addressBookIds.isEmpty() && bookId != null) {
                    record.copy(addressBookIds = mapOf(bookId to true))
                } else record
                ContactsApi.saveContact(client, accountId, payload)
                loadContacts()
                emitToast(if (record.id.isBlank()) "已添加联系人" else "已更新联系人")
                onDone(true)
            } catch (e: Exception) {
                emitToast(I18n.describeError(e, "保存联系人失败"))
                onDone(false)
            } finally {
                _contacts.update { it.copy(saving = false) }
            }
        }
    }

    fun deleteContact(id: String) {
        val accountId = _auth.value.accountId.ifBlank { return }
        viewModelScope.launch {
            runCatching {
                ContactsApi.deleteContact(client, accountId, id)
                _contacts.update { s -> s.copy(contacts = s.contacts.filterNot { it.id == id }) }
                emitToast("已删除联系人")
            }.onFailure { emitToast(I18n.describeError(it, "删除联系人失败")) }
        }
    }

    /* ---------------- Calendar ---------------- */

    fun loadCalendar() {
        val accountId = _auth.value.accountId.ifBlank { return }
        viewModelScope.launch {
            _calendar.update { it.copy(loading = true, error = "") }
            try {
                val cals = runCatching { CalendarsApi.listCalendars(client, accountId) }.getOrDefault(emptyList())
                val events = CalendarsApi.listEvents(client, accountId)
                _calendar.update { it.copy(calendars = cals, events = events, loading = false) }
            } catch (e: Exception) {
                _calendar.update { it.copy(loading = false, error = I18n.describeError(e, "加载日历失败")) }
            }
        }
    }

    fun createCalendarEvent(event: CalendarEventRecord, onDone: (Boolean) -> Unit = {}) {
        val accountId = _auth.value.accountId.ifBlank { return }
        viewModelScope.launch {
            _calendar.update { it.copy(saving = true) }
            try {
                val calId = _calendar.value.calendars.firstOrNull { it.isDefault }?.id
                    ?: _calendar.value.calendars.firstOrNull()?.id
                val payload = if (event.calendarIds.isEmpty() && calId != null) {
                    event.copy(calendarIds = mapOf(calId to true))
                } else event
                CalendarsApi.createEvent(client, accountId, payload)
                loadCalendar()
                emitToast("已添加到日历")
                onDone(true)
            } catch (e: Exception) {
                emitToast(I18n.describeError(e, "创建日程失败"))
                onDone(false)
            } finally {
                _calendar.update { it.copy(saving = false) }
            }
        }
    }

    fun updateEventRsvp(eventId: String, status: String) {
        val accountId = _auth.value.accountId.ifBlank { return }
        viewModelScope.launch {
            runCatching {
                CalendarsApi.updateRsvp(client, accountId, eventId, status)
                _calendar.update { s ->
                    s.copy(events = s.events.map { if (it.id == eventId) it.copy(myStatus = status) else it })
                }
                emitToast("已更新 RSVP 状态")
            }.onFailure { emitToast(I18n.describeError(it, "更新失败")) }
        }
    }

    fun deleteCalendarEvent(eventId: String) {
        val accountId = _auth.value.accountId.ifBlank { return }
        viewModelScope.launch {
            runCatching {
                CalendarsApi.deleteEvent(client, accountId, eventId)
                _calendar.update { s -> s.copy(events = s.events.filterNot { it.id == eventId }) }
                emitToast("已删除日程")
            }.onFailure { emitToast(I18n.describeError(it, "删除日程失败")) }
        }
    }

    fun importIcsAttachment(attachment: Attachment, status: String = "accepted") {
        viewModelScope.launch {
            runCatching {
                val bytes = client.downloadBlob(attachment.blobId, attachment.name ?: "invite.ics", attachment.type)
                val parsed = CalendarsApi.parseIcsPreview(String(bytes, Charsets.UTF_8))
                    ?: throw IllegalStateException("无法解析 .ics 会议邀请")
                createCalendarEvent(parsed.copy(myStatus = status))
            }.onFailure { emitToast(I18n.describeError(it, "解析会议邀请失败")) }
        }
    }

    /* ---------------- Drive (FileNode) ---------------- */

    fun loadDrive() {
        val accountId = _auth.value.accountId.ifBlank { return }
        viewModelScope.launch {
            _drive.update { it.copy(loading = true, error = "") }
            try {
                val list = FileNodeApi.listNodes(client, accountId)
                _drive.update { it.copy(nodes = list, loading = false) }
            } catch (e: Exception) {
                _drive.update { it.copy(loading = false, error = I18n.describeError(e, "加载网盘失败")) }
            }
        }
    }

    fun openDriveFolder(parentId: String?) {
        _drive.update { it.copy(currentParentId = parentId) }
    }

    fun createDriveDirectory(name: String) {
        val accountId = _auth.value.accountId.ifBlank { return }
        viewModelScope.launch {
            runCatching {
                FileNodeApi.createDirectory(client, accountId, name, _drive.value.currentParentId)
                loadDrive()
                emitToast("已新建文件夹「${name.trim()}」")
            }.onFailure { emitToast(I18n.describeError(it, "新建文件夹失败")) }
        }
    }

    fun uploadDriveFiles(resolver: ContentResolver, uris: List<Uri>) {
        val accountId = _auth.value.accountId.ifBlank { return }
        if (uris.isEmpty()) return
        viewModelScope.launch {
            _drive.update { it.copy(uploading = true) }
            uris.forEach { uri ->
                val name = queryDisplayName(resolver, uri) ?: "文件"
                val mime = resolver.getType(uri) ?: "application/octet-stream"
                runCatching {
                    val bytes = resolver.openInputStream(uri)?.use { it.readBytes() }
                        ?: throw IllegalStateException("无法读取文件")
                    val uploaded = client.upload(bytes, mime)
                    FileNodeApi.createFileFromBlob(
                        client = client,
                        accountId = accountId,
                        name = name,
                        blobId = uploaded.blobId,
                        mediaType = uploaded.type.ifBlank { mime },
                        size = uploaded.size,
                        parentId = _drive.value.currentParentId,
                    )
                }.onFailure { emitToast("上传失败：$name") }
            }
            _drive.update { it.copy(uploading = false) }
            loadDrive()
            emitToast("上传完成")
        }
    }

    fun downloadDriveFile(context: Context, node: FileNodeRecord) {
        val blobId = node.blobId ?: return
        viewModelScope.launch {
            _drive.update { it.copy(downloadingNodeId = node.id) }
            try {
                val bytes = client.downloadBlob(blobId, node.name, node.mediaType ?: "application/octet-stream")
                val dir = File(context.cacheDir, "drive").apply { mkdirs() }
                val safeName = node.name.replace(Regex("[\\\\/:*?\"<>|]"), "_")
                val file = File(dir, safeName)
                file.writeBytes(bytes)
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                val intent = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(uri, node.mediaType?.ifBlank { "*/*" } ?: "*/*")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(Intent.createChooser(intent, "打开文件").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            } catch (e: Exception) {
                emitToast(I18n.describeError(e, "下载文件失败"))
            } finally {
                _drive.update { it.copy(downloadingNodeId = null) }
            }
        }
    }

    fun renameDriveNode(node: FileNodeRecord, newName: String) {
        val accountId = _auth.value.accountId.ifBlank { return }
        viewModelScope.launch {
            runCatching {
                FileNodeApi.renameNode(client, accountId, node.id, newName)
                loadDrive()
                emitToast("已重命名")
            }.onFailure { emitToast(I18n.describeError(it, "重命名失败")) }
        }
    }

    fun deleteDriveNode(node: FileNodeRecord) {
        val accountId = _auth.value.accountId.ifBlank { return }
        viewModelScope.launch {
            runCatching {
                FileNodeApi.deleteNode(client, accountId, node.id)
                loadDrive()
                emitToast("已删除「${node.name}」")
            }.onFailure { emitToast(I18n.describeError(it, "删除失败")) }
        }
    }

    /* ---------------- Rules (Sieve & Vacation) ---------------- */

    fun setRulesSection(index: Int) {
        _rules.update { it.copy(section = index) }
    }

    fun loadRules() {
        val accountId = _auth.value.accountId.ifBlank { return }
        viewModelScope.launch {
            _rules.update { it.copy(loading = true, error = "") }
            try {
                val scripts = runCatching { SieveApi.listScripts(client, accountId) }.getOrDefault(emptyList())
                val vacation = runCatching { VacationApi.get(client, accountId) }.getOrDefault(VacationResponseRecord())
                _rules.update { it.copy(scripts = scripts, vacation = vacation, loading = false) }
            } catch (e: Exception) {
                _rules.update { it.copy(loading = false, error = I18n.describeError(e, "加载规则失败")) }
            }
        }
    }

    fun addOrUpdateSieveRule(rule: SieveRule) {
        _rules.update { s ->
            val exists = s.rules.any { it.id == rule.id }
            val next = if (exists) s.rules.map { if (it.id == rule.id) rule else it } else s.rules + rule
            s.copy(rules = next)
        }
    }

    fun deleteSieveRule(ruleId: String) {
        _rules.update { s -> s.copy(rules = s.rules.filterNot { it.id == ruleId }) }
    }

    fun saveAndActivateSieveRules(name: String = "khavit-rules") {
        val accountId = _auth.value.accountId.ifBlank { return }
        val scriptContent = SieveApi.compileSieveRules(_rules.value.rules)
        val existing = _rules.value.scripts.firstOrNull { it.name == name }?.id
        viewModelScope.launch {
            _rules.update { it.copy(saving = true) }
            try {
                SieveApi.saveScript(client, accountId, name, scriptContent, existing, activate = true)
                loadRules()
                emitToast("过滤规则已保存并激活")
            } catch (e: Exception) {
                emitToast(I18n.describeError(e, "保存过滤规则失败"))
            } finally {
                _rules.update { it.copy(saving = false) }
            }
        }
    }

    fun activateSieveScript(scriptId: String?) {
        val accountId = _auth.value.accountId.ifBlank { return }
        viewModelScope.launch {
            runCatching {
                SieveApi.activateScript(client, accountId, scriptId)
                loadRules()
                emitToast(if (scriptId != null) "脚本已激活" else "已停用脚本")
            }.onFailure { emitToast(I18n.describeError(it, "切换脚本失败")) }
        }
    }

    fun deleteSieveScript(scriptId: String) {
        val accountId = _auth.value.accountId.ifBlank { return }
        viewModelScope.launch {
            runCatching {
                SieveApi.deleteScript(client, accountId, scriptId)
                loadRules()
                emitToast("已删除脚本")
            }.onFailure { emitToast(I18n.describeError(it, "删除脚本失败")) }
        }
    }

    fun saveVacationResponse(record: VacationResponseRecord) {
        val accountId = _auth.value.accountId.ifBlank { return }
        viewModelScope.launch {
            _rules.update { it.copy(saving = true) }
            try {
                VacationApi.save(client, accountId, record)
                _rules.update { it.copy(vacation = record) }
                emitToast(if (record.isEnabled) "已开启假期自动回复" else "假期回复设置已保存")
            } catch (e: Exception) {
                emitToast(I18n.describeError(e, "保存假期回复失败"))
            } finally {
                _rules.update { it.copy(saving = false) }
            }
        }
    }

    companion object {
        private const val PAGE_SIZE = 50
        private const val NOTIFY_CHANNEL_ID = "khavit_mail_push"
        private const val NOTIFY_ID = 1001
    }
}
