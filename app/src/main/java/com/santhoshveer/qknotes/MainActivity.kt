package com.santhoshveer.qknotes

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddCircle
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.santhoshveer.qknotes.data.QKnotesRepository
import com.santhoshveer.qknotes.model.QuoteEntry
import com.santhoshveer.qknotes.ui.screens.AboutScreen
import com.santhoshveer.qknotes.ui.screens.AddScreen
import com.santhoshveer.qknotes.ui.screens.EditQuoteModalOverlay
import com.santhoshveer.qknotes.ui.screens.FullQuoteModalOverlay
import com.santhoshveer.qknotes.ui.screens.HomeScreen
import com.santhoshveer.qknotes.ui.screens.NextcloudScreen
import com.santhoshveer.qknotes.ui.screens.copyQuoteText
import com.santhoshveer.qknotes.ui.screens.shareQuoteText
import com.santhoshveer.qknotes.ui.theme.QKnotesTheme
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class QKTab(val label: String) {
    HOME("Home"),
    ADD("Add"),
    NEXTCLOUD("Nextcloud"),
    ABOUT("About")
}

class MainActivity : ComponentActivity() {

    private lateinit var repository: QKnotesRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        repository = QKnotesRepository(applicationContext)

        setContent {
            val themeMode by repository.themeMode.collectAsState()
            val dynamicColor by repository.dynamicColor.collectAsState()

            QKnotesTheme(
                themeMode = themeMode,
                dynamicColor = dynamicColor
            ) {
                QKnotesApp(repository = repository)
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        if (::repository.isInitialized) {
            repository.release()
        }
    }
}

@Composable
private fun QKnotesApp(repository: QKnotesRepository) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var snackbarJob by remember { mutableStateOf<Job?>(null) }
    var selectedTabIndex by rememberSaveable { mutableIntStateOf(0) }

    var viewingEntry by remember { mutableStateOf<QuoteEntry?>(null) }
    var editingEntry by remember { mutableStateOf<QuoteEntry?>(null) }

    val entries by repository.entries.collectAsState()
    val connectionStatus by repository.connectionStatus.collectAsState()
    val isOnline by repository.isOnline.collectAsState()
    val isLoading by repository.isLoading.collectAsState()
    val isSyncing by repository.isSyncing.collectAsState()
    val syncMessage by repository.syncMessage.collectAsState()
    val errorBanner by repository.errorBanner.collectAsState()
    val themeMode by repository.themeMode.collectAsState()
    val dynamicColor by repository.dynamicColor.collectAsState()
    val hideNextcloudDetails by repository.hideNextcloudDetails.collectAsState()

    fun showMessage(msg: String) {
        snackbarJob?.cancel()
        snackbarHostState.currentSnackbarData?.dismiss()
        snackbarJob = scope.launch {
            val dismissTimer = launch {
                delay(QKnotesRepository.AUTO_HIDE_ERROR_MS)
                snackbarHostState.currentSnackbarData?.dismiss()
            }
            try {
                snackbarHostState.showSnackbar(
                    message = msg,
                    duration = SnackbarDuration.Indefinite
                )
            } finally {
                dismissTimer.cancel()
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                NavigationBar {
                    QKTab.entries.forEachIndexed { idx, tab ->
                        NavigationBarItem(
                            selected = selectedTabIndex == idx,
                            onClick = { selectedTabIndex = idx },
                            icon = {
                                Icon(
                                    imageVector = when (tab) {
                                        QKTab.HOME -> Icons.Rounded.Home
                                        QKTab.ADD -> Icons.Rounded.AddCircle
                                        QKTab.NEXTCLOUD -> Icons.Rounded.CloudSync
                                        QKTab.ABOUT -> Icons.Rounded.Info
                                    },
                                    contentDescription = tab.label
                                )
                            },
                            label = { Text(tab.label) }
                        )
                    }
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .consumeWindowInsets(innerPadding)
                    .imePadding()
            ) {
                AnimatedContent(
                    targetState = QKTab.entries[selectedTabIndex],
                    transitionSpec = {
                        fadeIn(tween(180, easing = FastOutSlowInEasing)) togetherWith
                            fadeOut(tween(140, easing = FastOutSlowInEasing))
                    },
                    label = "qk_tab_content"
                ) { tab ->
                    when (tab) {
                        QKTab.HOME -> HomeScreen(
                            entries = entries,
                            connectionStatus = connectionStatus,
                            isOnline = isOnline,
                            isLoading = isLoading,
                            isSyncing = isSyncing,
                            syncMessage = syncMessage,
                            errorBanner = errorBanner,
                            onRefreshClick = {
                                scope.launch {
                                    repository.refreshEntries(silent = false)
                                        .onSuccess { showMessage(it) }
                                        .onFailure { err ->
                                            if (repository.errorBanner.value.isNullOrBlank()) {
                                                showMessage(err.message ?: "Refresh failed.")
                                            }
                                        }
                                }
                            },
                            onDismissError = { repository.dismissErrorBanner() },
                            onOpenViewEntry = { viewingEntry = it },
                            onOpenEditEntry = { editingEntry = it },
                            onDeleteEntry = { target ->
                                scope.launch {
                                    repository.deleteEntry(target)
                                        .onSuccess { showMessage(it) }
                                        .onFailure { err ->
                                            if (repository.errorBanner.value.isNullOrBlank()) {
                                                showMessage(err.message ?: "Delete failed.")
                                            }
                                        }
                                }
                            },
                            onNavigateToAdd = { selectedTabIndex = QKTab.ADD.ordinal },
                            onNavigateToNextcloud = { selectedTabIndex = QKTab.NEXTCLOUD.ordinal },
                            onShowSnackbar = { showMessage(it) }
                        )

                        QKTab.ADD -> AddScreen(
                            connectionStatus = connectionStatus,
                            isOnline = isOnline,
                            isSyncing = isSyncing,
                            syncMessage = syncMessage,
                            onCreateEntry = { content, category, dateMillis, onResult ->
                                scope.launch {
                                    val res = repository.createEntry(content, category, dateMillis)
                                    onResult(res)
                                    res.onSuccess { msg ->
                                        showMessage(msg)
                                        selectedTabIndex = QKTab.HOME.ordinal
                                    }
                                }
                            },
                            onNavigateToNextcloud = { selectedTabIndex = QKTab.NEXTCLOUD.ordinal }
                        )

                        QKTab.NEXTCLOUD -> NextcloudScreen(
                            initialConfig = repository.getSavedConfig(),
                            connectionStatus = connectionStatus,
                            hideSensitiveDetails = hideNextcloudDetails,
                            isOnline = isOnline,
                            isSyncing = isSyncing,
                            syncMessage = syncMessage,
                            onConnectAndVerify = { url, user, token, onComplete ->
                                scope.launch {
                                    val res = repository.connectAndVerifyNextcloud(url, user, token)
                                    onComplete(res)
                                    res.onSuccess { msg -> showMessage(msg) }
                                }
                            },
                            onSyncNow = {
                                scope.launch {
                                    repository.refreshEntries(silent = false)
                                        .onSuccess { showMessage(it) }
                                        .onFailure { showMessage(it.message ?: "Sync failed.") }
                                }
                            },
                            onDisconnect = {
                                scope.launch {
                                    viewingEntry = null
                                    editingEntry = null
                                    repository.disconnectNextcloud()
                                        .onSuccess { showMessage(it) }
                                }
                            }
                        )

                        QKTab.ABOUT -> AboutScreen(
                            themeMode = themeMode,
                            dynamicColor = dynamicColor,
                            hideNextcloudDetails = hideNextcloudDetails,
                            isBusy = isSyncing || isLoading,
                            onThemeModeChange = { repository.setThemeMode(it) },
                            onDynamicColorChange = { repository.setDynamicColor(it) },
                            onHideNextcloudDetailsChange = { repository.setHideNextcloudDetails(it) },
                            onClearAllDataConfirm = {
                                scope.launch {
                                    viewingEntry = null
                                    editingEntry = null
                                    repository.clearAllAppData()
                                        .onSuccess { showMessage(it) }
                                }
                            }
                        )
                    }
                }
            }
        }

        FullQuoteModalOverlay(
            entry = viewingEntry,
            onDismiss = { viewingEntry = null },
            onCopy = { item -> copyQuoteText(context, item, ::showMessage) },
            onShare = { item -> shareQuoteText(context, item, ::showMessage) },
            onEdit = { item ->
                viewingEntry = null
                editingEntry = item
            }
        )

        EditQuoteModalOverlay(
            entry = editingEntry,
            isSyncing = isSyncing,
            isOnline = isOnline,
            onDismiss = { editingEntry = null },
            onSave = { target, updatedContent, updatedCategory, updatedDate, onError ->
                scope.launch {
                    val res = repository.updateEntry(target, updatedContent, updatedCategory, updatedDate)
                    res.onSuccess { msg ->
                        editingEntry = null
                        showMessage(msg)
                    }.onFailure { err ->
                        onError(err.message ?: "Update failed.")
                    }
                }
            }
        )
    }
}
