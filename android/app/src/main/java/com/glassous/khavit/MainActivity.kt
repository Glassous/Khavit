package com.glassous.khavit

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.glassous.glescompose.dialog.LiquidGlassDialogHost
import com.glassous.glescompose.dialog.LocalLiquidGlassDialogHost
import com.glassous.glescompose.dialog.rememberLiquidGlassDialogHostState
import com.glassous.glescompose.dock.NavigationDock
import com.glassous.glescompose.dock.NavigationDockDestination
import com.glassous.glescompose.dock.NavigationDockLeadingAction
import com.glassous.glescompose.dock.navigationDockBottomMargin
import com.glassous.glescompose.dock.rememberNavigationDockCollapseState
import com.glassous.glescompose.drawer.GaussianDrawerLayout
import com.glassous.glescompose.drawer.rememberGaussianDrawerColors
import com.glassous.glescompose.drawer.rememberGaussianDrawerState
import com.glassous.glescompose.glass.LocalLiquidGlassEnabled
import com.glassous.glescompose.glass.LocalRootBackdrop
import com.glassous.glescompose.layout.LocalBottomContentInset
import com.glassous.glescompose.layout.LocalTopContentInset
import com.glassous.glescompose.motion.pressClickable
import com.glassous.glescompose.sheet.FloatingBottomSheetHost
import com.glassous.glescompose.sheet.LocalFloatingBottomSheetHost
import com.glassous.glescompose.sheet.rememberFloatingBottomSheetHostState
import com.glassous.khavit.data.Mailbox
import com.glassous.khavit.data.MainTab
import com.glassous.khavit.ui.AppScreen
import com.glassous.khavit.ui.KhavitViewModel
import com.glassous.khavit.ui.components.ConfirmDialog
import com.glassous.khavit.ui.components.FolderEditorDialog
import com.glassous.khavit.ui.components.KhavitBrandMark
import com.glassous.khavit.ui.components.KhavitIcons
import com.glassous.khavit.ui.components.mailboxIcon
import com.glassous.khavit.ui.screens.AdminScreen
import com.glassous.khavit.ui.screens.CalendarScreen
import com.glassous.khavit.ui.screens.ComposeScreen
import com.glassous.khavit.ui.screens.ContactsScreen
import com.glassous.khavit.ui.screens.DriveScreen
import com.glassous.khavit.ui.screens.LoginScreen
import com.glassous.khavit.ui.screens.MailListScreen
import com.glassous.khavit.ui.screens.MailReaderScreen
import com.glassous.khavit.ui.screens.RulesScreen
import com.glassous.khavit.ui.screens.SettingsScreen
import com.glassous.khavit.ui.theme.KhavitColors
import com.glassous.khavit.ui.theme.KhavitTheme
import com.glassous.khavit.util.I18n
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val viewModel: KhavitViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            val settings by viewModel.settings.collectAsStateWithLifecycle()
            KhavitTheme(themeMode = settings.themeMode) {
                KhavitRoot(viewModel = viewModel)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun KhavitRoot(viewModel: KhavitViewModel) {
    val auth by viewModel.auth.collectAsStateWithLifecycle()
    val mail by viewModel.mail.collectAsStateWithLifecycle()
    val compose by viewModel.compose.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val admin by viewModel.admin.collectAsStateWithLifecycle()
    val contacts by viewModel.contacts.collectAsStateWithLifecycle()
    val calendar by viewModel.calendar.collectAsStateWithLifecycle()
    val drive by viewModel.drive.collectAsStateWithLifecycle()
    val rules by viewModel.rules.collectAsStateWithLifecycle()
    val mainTab by viewModel.mainTab.collectAsStateWithLifecycle()
    val screen by viewModel.screen.collectAsStateWithLifecycle()
    val pushConnected by viewModel.pushConnected.collectAsStateWithLifecycle()
    val pendingSubmission by viewModel.pendingSubmission.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val dialogHostState = rememberLiquidGlassDialogHostState()
    val sheetHostState = rememberFloatingBottomSheetHostState()
    val drawerState = rememberGaussianDrawerState()
    val dockCollapseState = rememberNavigationDockCollapseState()
    val rootBackdrop = rememberLayerBackdrop()

    var showCreateFolder by remember { mutableStateOf(false) }
    var renamingFolder by remember { mutableStateOf<Mailbox?>(null) }
    var deletingFolder by remember { mutableStateOf<Mailbox?>(null) }

    LaunchedEffect(Unit) {
        viewModel.toast.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    LaunchedEffect(pendingSubmission?.submissionId) {
        val pending = pendingSubmission ?: return@LaunchedEffect
        val result = snackbarHostState.showSnackbar(
            message = "正在发送「${pending.subject}」",
            actionLabel = "撤销",
            duration = SnackbarDuration.Long,
        )
        if (result == SnackbarResult.ActionPerformed) {
            viewModel.cancelPendingSubmission()
        }
    }

    val topInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val bottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    CompositionLocalProvider(
        LocalLiquidGlassEnabled provides true,
        LocalRootBackdrop provides rootBackdrop,
        LocalLiquidGlassDialogHost provides dialogHostState,
        LocalFloatingBottomSheetHost provides sheetHostState,
        LocalTopContentInset provides topInset,
        LocalBottomContentInset provides bottomInset,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
        ) {
            Scaffold(
                snackbarHost = { SnackbarHost(snackbarHostState) },
                containerColor = MaterialTheme.colorScheme.background,
            ) { _ ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .layerBackdrop(rootBackdrop),
                ) {
                    when {
                        !auth.bootstrapped -> {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                LoadingIndicator()
                            }
                        }
                        !auth.isLoggedIn -> {
                            LoginScreen(
                                auth = auth,
                                onLogin = viewModel::login,
                            )
                        }
                        compose.visible -> {
                            ComposeScreen(
                                compose = compose,
                                identities = auth.identities,
                                driveFiles = drive.allFiles,
                                onLoadDriveFiles = viewModel::loadDrive,
                                onSelectIdentity = viewModel::selectComposeIdentity,
                                onAddDriveAttachment = viewModel::addDriveAttachment,
                                onSetSendAt = viewModel::setComposeSendAt,
                                onUpdate = viewModel::updateCompose,
                                onPickAttachments = { uris ->
                                    viewModel.uploadAttachments(context.contentResolver, uris)
                                },
                                onRemoveAttachment = viewModel::removeAttachment,
                                onSend = viewModel::sendEmail,
                                onClose = viewModel::closeCompose,
                            )
                        }
                        screen == AppScreen.SETTINGS -> {
                            SettingsScreen(
                                auth = auth,
                                settings = settings,
                                onBack = { viewModel.navigateTo(AppScreen.MAIL) },
                                onSetTheme = viewModel::setThemeMode,
                                onSetCompact = viewModel::setCompactDensity,
                                onSetNotify = viewModel::setNotifyEnabled,
                                onSetUndoSendSeconds = viewModel::setUndoSendSeconds,
                                onSaveIdentity = viewModel::savePrimaryIdentity,
                                onClearAllowedImages = viewModel::clearAllowedImageSenders,
                                onChangePassword = viewModel::changeOwnPassword,
                                onLogout = viewModel::logout,
                            )
                        }
                        screen == AppScreen.ADMIN -> {
                            AdminScreen(
                                admin = admin,
                                onBack = { viewModel.navigateTo(AppScreen.MAIL) },
                                onSwitchSection = viewModel::setAdminSection,
                                onRefresh = viewModel::loadAdmin,
                                onAddDomain = viewModel::addDomain,
                                onToggleDomain = viewModel::toggleDomain,
                                onAddAccount = viewModel::addAccount,
                                onUpdateAccount = viewModel::updateAccount,
                                onDeleteAccount = viewModel::deleteAccount,
                                onUpdateTracerLevel = viewModel::updateTracerLevel,
                            )
                        }
                        mail.selectedEmailId != null -> {
                            MailReaderScreen(
                                mail = mail,
                                mailboxes = auth.sortedMailboxes,
                                themeMode = settings.themeMode,
                                allowedImageSenders = settings.allowedImageSenders,
                                onBack = viewModel::closeEmail,
                                onToggleStar = viewModel::toggleStar,
                                onMarkUnread = { email ->
                                    viewModel.toggleRead(email, false)
                                    viewModel.closeEmail()
                                },
                                onArchive = { email -> viewModel.archiveEmails(setOf(email.id)) },
                                onMove = { email, target -> viewModel.moveEmails(setOf(email.id), target) },
                                onToggleTag = viewModel::toggleEmailTag,
                                onExportEml = { email -> viewModel.exportRawEmail(context, email) },
                                onDelete = { email -> viewModel.deleteEmails(setOf(email.id)) },
                                onReply = viewModel::openReply,
                                onForward = viewModel::openForward,
                                onAllowImagesOnce = viewModel::allowRemoteImagesOnce,
                                onAllowImagesDomain = viewModel::allowRemoteImagesForDomain,
                                onDownloadAttachment = { att ->
                                    viewModel.downloadAndOpenAttachment(context, att)
                                },
                                onImportIcs = viewModel::importIcsAttachment,
                            )
                        }
                        else -> {
                            GaussianDrawerLayout(
                                state = drawerState,
                                colors = rememberGaussianDrawerColors(),
                                drawerContent = { bodyModifier, footerModifier ->
                                    Column(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(top = topInset + 16.dp, bottom = bottomInset + 16.dp, start = 16.dp, end = 16.dp),
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp),
                                        ) {
                                            KhavitBrandMark(modifier = Modifier.size(28.dp))
                                            Spacer(Modifier.width(10.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text("Khavit 邮局", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(7.dp)
                                                            .clip(CircleShape)
                                                            .background(if (pushConnected) KhavitColors.Teal else MaterialTheme.colorScheme.outline),
                                                    )
                                                    Text(
                                                        text = auth.user,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                }
                                            }
                                        }

                                        Spacer(Modifier.height(10.dp))

                                        Column(
                                            modifier = bodyModifier
                                                .weight(1f)
                                                .verticalScroll(rememberScrollState()),
                                            verticalArrangement = Arrangement.spacedBy(2.dp),
                                        ) {
                                            auth.sortedMailboxes.forEach { box ->
                                                val selected = mainTab == MainTab.MAIL && box.id == mail.currentMailboxId
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .clip(RoundedCornerShape(14.dp))
                                                        .background(
                                                            if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
                                                            else MaterialTheme.colorScheme.surface.copy(alpha = 0f),
                                                        )
                                                        .pressClickable {
                                                            viewModel.selectMainTab(MainTab.MAIL)
                                                            viewModel.selectMailbox(box.id)
                                                            scope.launch { drawerState.close() }
                                                        }
                                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                ) {
                                                    Icon(
                                                        imageVector = mailboxIcon(box.role),
                                                        contentDescription = null,
                                                        tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                                        modifier = Modifier.size(19.dp),
                                                    )
                                                    Spacer(Modifier.width(12.dp))
                                                    Text(
                                                        text = I18n.mailboxLabel(box),
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                                        color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                                        modifier = Modifier.weight(1f),
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                    if (box.unreadEmails > 0) {
                                                        Text(
                                                            text = box.unreadEmails.toString(),
                                                            style = MaterialTheme.typography.labelSmall,
                                                            fontWeight = FontWeight.SemiBold,
                                                            color = MaterialTheme.colorScheme.primary,
                                                        )
                                                    }
                                                    if (!box.isSystem) {
                                                        IconButton(
                                                            onClick = { renamingFolder = box },
                                                            modifier = Modifier.size(28.dp),
                                                        ) {
                                                            Icon(Icons.Rounded.Edit, contentDescription = "重命名", modifier = Modifier.size(15.dp))
                                                        }
                                                        IconButton(
                                                            onClick = { deletingFolder = box },
                                                            modifier = Modifier.size(28.dp),
                                                        ) {
                                                            Icon(Icons.Rounded.Delete, contentDescription = "删除", modifier = Modifier.size(15.dp), tint = MaterialTheme.colorScheme.error)
                                                        }
                                                    }
                                                }
                                            }

                                            Spacer(Modifier.height(6.dp))
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(14.dp))
                                                    .clickable { showCreateFolder = true }
                                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Icon(Icons.Rounded.Add, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(19.dp))
                                                Spacer(Modifier.width(12.dp))
                                                Text("新建文件夹 / 标签", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Medium)
                                            }
                                        }

                                        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

                                        Column(
                                            modifier = footerModifier,
                                            verticalArrangement = Arrangement.spacedBy(4.dp),
                                        ) {
                                            if (auth.isAdmin) {
                                                DrawerFooterItem(
                                                    icon = KhavitIcons.Admin,
                                                    label = "管理后台",
                                                    onClick = {
                                                        scope.launch { drawerState.close() }
                                                        viewModel.navigateTo(AppScreen.ADMIN)
                                                    },
                                                )
                                            }
                                            DrawerFooterItem(
                                                icon = Icons.Rounded.Settings,
                                                label = "设置",
                                                onClick = {
                                                    scope.launch { drawerState.close() }
                                                    viewModel.navigateTo(AppScreen.SETTINGS)
                                                },
                                            )
                                        }
                                    }
                                },
                            ) {
                                Box(modifier = Modifier.fillMaxSize()) {
                                    when (mainTab) {
                                        MainTab.MAIL -> MailListScreen(
                                            auth = auth,
                                            mail = mail,
                                            compactDensity = settings.compactDensity,
                                            pushConnected = pushConnected,
                                            onOpenDrawer = { scope.launch { drawerState.open() } },
                                            onSetFilter = viewModel::setFilter,
                                            onSearchTextChange = viewModel::updateSearchText,
                                            onRunSearch = { viewModel.runSearch() },
                                            onClearSearch = viewModel::clearSearch,
                                            onRefresh = viewModel::loadFirstPage,
                                            onLoadMore = viewModel::loadMore,
                                            onOpenEmail = viewModel::openEmail,
                                            onToggleStar = viewModel::toggleStar,
                                            onToggleMultiSelect = viewModel::toggleMultiSelect,
                                            onSelectAll = viewModel::selectAllVisible,
                                            onClearMultiSelect = viewModel::clearMultiSelect,
                                            onBulkRead = viewModel::bulkRead,
                                            onBulkArchive = { viewModel.archiveEmails(mail.multiSelectedIds) },
                                            onBulkDelete = { viewModel.deleteEmails(mail.multiSelectedIds) },
                                            onBulkMove = { target -> viewModel.moveEmails(mail.multiSelectedIds, target) },
                                        )
                                        MainTab.CONTACTS -> ContactsScreen(
                                            state = contacts,
                                            onOpenDrawer = { scope.launch { drawerState.open() } },
                                            onQueryChange = viewModel::updateContactsQuery,
                                            onRefresh = viewModel::loadContacts,
                                            onSave = viewModel::saveContact,
                                            onDelete = viewModel::deleteContact,
                                            onComposeTo = { addr -> viewModel.openComposeNew(addr) },
                                        )
                                        MainTab.CALENDAR -> CalendarScreen(
                                            state = calendar,
                                            onOpenDrawer = { scope.launch { drawerState.open() } },
                                            onRefresh = viewModel::loadCalendar,
                                            onCreateEvent = viewModel::createCalendarEvent,
                                            onUpdateRsvp = viewModel::updateEventRsvp,
                                            onDeleteEvent = viewModel::deleteCalendarEvent,
                                        )
                                        MainTab.DRIVE -> DriveScreen(
                                            state = drive,
                                            onOpenDrawer = { scope.launch { drawerState.open() } },
                                            onRefresh = viewModel::loadDrive,
                                            onOpenFolder = viewModel::openDriveFolder,
                                            onCreateDirectory = viewModel::createDriveDirectory,
                                            onUploadFiles = { uris -> viewModel.uploadDriveFiles(context.contentResolver, uris) },
                                            onDownloadFile = { node -> viewModel.downloadDriveFile(context, node) },
                                            onRenameNode = viewModel::renameDriveNode,
                                            onDeleteNode = viewModel::deleteDriveNode,
                                        )
                                        MainTab.RULES -> RulesScreen(
                                            state = rules,
                                            onOpenDrawer = { scope.launch { drawerState.open() } },
                                            onRefresh = viewModel::loadRules,
                                            onSwitchSection = viewModel::setRulesSection,
                                            onAddOrUpdateRule = viewModel::addOrUpdateSieveRule,
                                            onDeleteRule = viewModel::deleteSieveRule,
                                            onSaveAndActivateRules = { viewModel.saveAndActivateSieveRules() },
                                            onActivateScript = viewModel::activateSieveScript,
                                            onDeleteScript = viewModel::deleteSieveScript,
                                            onSaveVacation = viewModel::saveVacationResponse,
                                        )
                                    }

                                    val destinations = remember {
                                        listOf(
                                            NavigationDockDestination(KhavitIcons.Inbox, MainTab.MAIL.label),
                                            NavigationDockDestination(KhavitIcons.Contacts, MainTab.CONTACTS.label),
                                            NavigationDockDestination(KhavitIcons.Calendar, MainTab.CALENDAR.label),
                                            NavigationDockDestination(KhavitIcons.Drive, MainTab.DRIVE.label),
                                            NavigationDockDestination(KhavitIcons.Rules, MainTab.RULES.label),
                                        )
                                    }
                                    NavigationDock(
                                        destinations = destinations,
                                        selectedIndex = mainTab.ordinal,
                                        onSelected = { idx -> viewModel.selectMainTab(MainTab.entries[idx]) },
                                        collapseState = dockCollapseState,
                                        leadingAction = NavigationDockLeadingAction(
                                            glyph = Icons.Rounded.Edit,
                                            contentDescription = "写信",
                                            onClick = { viewModel.openComposeNew() },
                                        ),
                                        bottomMargin = navigationDockBottomMargin(),
                                        modifier = Modifier.align(Alignment.BottomCenter),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Global liquid-glass hosts rendered above page content
            FloatingBottomSheetHost(sheetHostState)
            LiquidGlassDialogHost(dialogHostState)
        }
    }

    if (showCreateFolder) {
        FolderEditorDialog(
            title = "新建文件夹 / 标签",
            confirmLabel = "创建",
            onConfirm = { name ->
                showCreateFolder = false
                viewModel.createFolder(name)
            },
            onDismiss = { showCreateFolder = false },
        )
    }

    renamingFolder?.let { folder ->
        FolderEditorDialog(
            initialName = folder.name,
            title = "重命名文件夹",
            confirmLabel = "保存",
            onConfirm = { newName ->
                renamingFolder = null
                viewModel.renameFolder(folder, newName)
            },
            onDismiss = { renamingFolder = null },
        )
    }

    deletingFolder?.let { folder ->
        ConfirmDialog(
            title = "删除文件夹「${folder.name}」？",
            description = "文件夹会被删除，请确认其中的邮件已妥善处理。",
            confirmLabel = "删除",
            destructive = true,
            onConfirm = {
                deletingFolder = null
                viewModel.deleteFolder(folder)
            },
            onDismiss = { deletingFolder = null },
        )
    }
}

@Composable
private fun DrawerFooterItem(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.5f),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .pressClickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(19.dp), tint = MaterialTheme.colorScheme.onSurface)
            Spacer(Modifier.width(12.dp))
            Text(label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
        }
    }
}
