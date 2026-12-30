package com.glassous.khavit

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.glassous.khavit.ui.AppScreen
import com.glassous.khavit.ui.KhavitViewModel
import com.glassous.khavit.ui.screens.AdminScreen
import com.glassous.khavit.ui.screens.ComposeScreen
import com.glassous.khavit.ui.screens.LoginScreen
import com.glassous.khavit.ui.screens.MailListScreen
import com.glassous.khavit.ui.screens.MailReaderScreen
import com.glassous.khavit.ui.screens.SettingsScreen
import com.glassous.khavit.ui.theme.KhavitTheme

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
    val screen by viewModel.screen.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.toast.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background,
    ) { outerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(bottom = outerPadding.calculateBottomPadding()),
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
                        onDelete = { email -> viewModel.deleteEmails(setOf(email.id)) },
                        onReply = viewModel::openReply,
                        onForward = viewModel::openForward,
                        onAllowImagesOnce = viewModel::allowRemoteImagesOnce,
                        onAllowImagesDomain = viewModel::allowRemoteImagesForDomain,
                        onDownloadAttachment = { att ->
                            viewModel.downloadAndOpenAttachment(context, att)
                        },
                    )
                }
                else -> {
                    MailListScreen(
                        auth = auth,
                        mail = mail,
                        compactDensity = settings.compactDensity,
                        onSelectMailbox = viewModel::selectMailbox,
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
                        onOpenCompose = viewModel::openComposeNew,
                        onNavigate = viewModel::navigateTo,
                    )
                }
            }
        }
    }
}
