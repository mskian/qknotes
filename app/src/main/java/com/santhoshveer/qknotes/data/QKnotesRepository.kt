package com.santhoshveer.qknotes.data

import android.content.Context
import android.os.SystemClock
import com.santhoshveer.qknotes.model.ConnectionState
import com.santhoshveer.qknotes.model.ConnectionStatus
import com.santhoshveer.qknotes.model.NextcloudConfig
import com.santhoshveer.qknotes.model.QuoteCategories
import com.santhoshveer.qknotes.model.QuoteEntry
import com.santhoshveer.qknotes.model.ThemeMode
import com.santhoshveer.qknotes.network.ConnectivityObserver
import com.santhoshveer.qknotes.util.InputValidator
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import java.util.UUID

class QKnotesRepository(context: Context) {

    private val appContext = context.applicationContext
    private val configStore = NextcloudConfigStore(appContext)
    private val webDavClient = NextcloudWebDavClient()
    private val memoryStore = ActiveMemoryStore()
    private val connectivityObserver = ConnectivityObserver(appContext)

    private val crashGuard = CoroutineExceptionHandler { _, throwable ->
        _isLoading.value = false
        _isSyncing.value = false
        _syncMessage.value = null
        postErrorBanner(throwable.message ?: "Unexpected sync interruption. Please retry.")
    }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate + crashGuard)
    private val syncMutex = Mutex()
    private var errorDismissJob: Job? = null
    private var lastManualRefreshElapsedMs: Long = 0L

    val isOnline: StateFlow<Boolean> = connectivityObserver.isOnline

    val entries: StateFlow<List<QuoteEntry>> = memoryStore.entries

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    private val _syncMessage = MutableStateFlow<String?>(null)
    val syncMessage: StateFlow<String?> = _syncMessage.asStateFlow()

    private val _errorBanner = MutableStateFlow<String?>(null)
    val errorBanner: StateFlow<String?> = _errorBanner.asStateFlow()

    private val _connectionStatus = MutableStateFlow(buildInitialConnectionStatus())
    val connectionStatus: StateFlow<ConnectionStatus> = _connectionStatus.asStateFlow()

    private val _themeMode = MutableStateFlow(configStore.getThemeMode())
    val themeMode: StateFlow<ThemeMode> = _themeMode.asStateFlow()

    private val _dynamicColor = MutableStateFlow(configStore.isDynamicColorEnabled())
    val dynamicColor: StateFlow<Boolean> = _dynamicColor.asStateFlow()

    private val _hideNextcloudDetails = MutableStateFlow(configStore.isHideNextcloudDetailsEnabled())
    val hideNextcloudDetails: StateFlow<Boolean> = _hideNextcloudDetails.asStateFlow()

    init {
        val initialConfig = configStore.loadConfig()
        if (initialConfig != null && connectivityObserver.refreshNow()) {
            scope.launch {
                refreshEntries(silent = true)
            }
        } else if (initialConfig != null && !connectivityObserver.refreshNow()) {
            _connectionStatus.value = _connectionStatus.value.copy(
                state = ConnectionState.OFFLINE,
                statusDetail = "Offline • Waiting for internet"
            )
        }

        scope.launch {
            connectivityObserver.isOnline
                .drop(1)
                .distinctUntilChanged()
                .collect { online ->
                    val cfg = configStore.loadConfig()
                    if (online) {
                        if (cfg != null) {
                            clearErrorBanner()
                            refreshEntries(silent = false, statusOverride = "Internet restored • Syncing Nextcloud...")
                        }
                    } else {
                        _isLoading.value = false
                        _isSyncing.value = false
                        _syncMessage.value = null
                        if (cfg != null) {
                            _connectionStatus.value = _connectionStatus.value.copy(
                                state = ConnectionState.OFFLINE,
                                statusDetail = "Offline • Waiting for internet"
                            )
                        }
                    }
                }
        }
    }

    private fun postErrorBanner(message: String) {
        errorDismissJob?.cancel()
        _errorBanner.value = message
        errorDismissJob = scope.launch {
            delay(AUTO_HIDE_ERROR_MS)
            _errorBanner.value = null
        }
    }

    private fun clearErrorBanner() {
        errorDismissJob?.cancel()
        errorDismissJob = null
        _errorBanner.value = null
    }

    fun getSavedConfig(): NextcloudConfig? = configStore.loadConfig()

    fun dismissErrorBanner() {
        clearErrorBanner()
    }

    fun setThemeMode(mode: ThemeMode) {
        configStore.setThemeMode(mode)
        _themeMode.value = mode
    }

    fun setDynamicColor(enabled: Boolean) {
        configStore.setDynamicColorEnabled(enabled)
        _dynamicColor.value = enabled
    }

    fun setHideNextcloudDetails(enabled: Boolean) {
        configStore.setHideNextcloudDetailsEnabled(enabled)
        _hideNextcloudDetails.value = enabled
    }

    suspend fun connectAndVerifyNextcloud(
        rawUrl: String,
        rawUsername: String,
        rawToken: String
    ): Result<String> {
        if (!connectivityObserver.refreshNow()) {
            _connectionStatus.value = _connectionStatus.value.copy(
                state = ConnectionState.OFFLINE,
                statusDetail = "Offline • Connect to internet first"
            )
            return Result.failure(IllegalStateException("No internet connection. Connect to the internet before verifying Nextcloud."))
        }

        val validatedPair = InputValidator.validateAndResolveNextcloud(rawUrl, rawUsername, rawToken)
            .getOrElse { return Result.failure(it) }
        val (validatedConfig, endpoints) = validatedPair

        return syncMutex.withLock {
            _isSyncing.value = true
            _syncMessage.value = "Verifying HTTPS WebDAV & /QKnotes folder..."
            clearErrorBanner()
            _connectionStatus.value = _connectionStatus.value.copy(
                state = ConnectionState.CONNECTING,
                statusDetail = "Connecting to Nextcloud..."
            )
            try {
                val verifyResult = withTimeoutOrNull(OPERATION_TIMEOUT_MS) {
                    webDavClient.verifyAndEnsureFolder(validatedConfig)
                } ?: run {
                    val msg = "Connection verification timed out. Please check your Nextcloud server."
                    postErrorBanner(msg)
                    _connectionStatus.value = _connectionStatus.value.copy(
                        state = ConnectionState.ERROR,
                        isVerified = false,
                        statusDetail = "Connection timed out"
                    )
                    return@withLock Result.failure(IllegalStateException(msg))
                }

                verifyResult.onFailure { err ->
                    val msg = err.message ?: "Nextcloud verification failed."
                    postErrorBanner(msg)
                    _connectionStatus.value = _connectionStatus.value.copy(
                        state = ConnectionState.ERROR,
                        isVerified = false,
                        statusDetail = "Verification failed"
                    )
                    return@withLock Result.failure(IllegalStateException(msg))
                }

                configStore.saveConfig(validatedConfig).getOrElse {
                    return@withLock Result.failure(IllegalStateException("Unable to encrypt credentials in Android Keystore."))
                }

                _syncMessage.value = "Loading QKnotes from Nextcloud..."
                val currentSnapshot = memoryStore.snapshotByFileName()
                val fetchResult = withTimeoutOrNull(SYNC_TIMEOUT_MS) {
                    webDavClient.fetchAllEntries(validatedConfig, currentSnapshot)
                }

                val now = System.currentTimeMillis()
                lastManualRefreshElapsedMs = SystemClock.elapsedRealtime()
                if (fetchResult != null && fetchResult.isSuccess) {
                    val (resolved, list) = fetchResult.getOrThrow()
                    val validatedList = memoryStore.replaceAll(list)
                    val countCompact = InputValidator.formatCompactCount(validatedList.size)
                    _connectionStatus.value = ConnectionStatus(
                        state = ConnectionState.CONNECTED,
                        isConfigured = true,
                        isVerified = true,
                        resolvedFolderUrl = resolved.folderUrl,
                        username = resolved.resolvedUsername,
                        statusDetail = "Connected • $countCompact items in /QKnotes",
                        lastSyncedAtMillis = now
                    )
                } else {
                    memoryStore.clear()
                    _connectionStatus.value = ConnectionStatus(
                        state = ConnectionState.CONNECTED,
                        isConfigured = true,
                        isVerified = true,
                        resolvedFolderUrl = endpoints.folderUrl,
                        username = endpoints.resolvedUsername,
                        statusDetail = "Connected • /QKnotes folder ready",
                        lastSyncedAtMillis = now
                    )
                }

                Result.success("Connected to Nextcloud • /QKnotes ready.")
            } catch (ce: CancellationException) {
                throw ce
            } finally {
                _isSyncing.value = false
                _syncMessage.value = null
            }
        }
    }

    suspend fun disconnectNextcloud(): Result<String> {
        return syncMutex.withLock {
            configStore.clearCredentialsOnly()
            memoryStore.clear()
            clearErrorBanner()
            _syncMessage.value = null
            _isLoading.value = false
            _isSyncing.value = false
            lastManualRefreshElapsedMs = 0L
            _connectionStatus.value = ConnectionStatus(
                state = ConnectionState.NOT_CONFIGURED,
                isConfigured = false,
                isVerified = false,
                resolvedFolderUrl = "",
                username = "",
                statusDetail = "Not connected • Setup Nextcloud",
                lastSyncedAtMillis = 0L
            )
            Result.success("Disconnected Nextcloud and wiped encrypted credentials.")
        }
    }

    suspend fun refreshEntries(
        silent: Boolean = false,
        statusOverride: String? = null
    ): Result<String> {
        val config = configStore.loadConfig()
        if (config == null) {
            memoryStore.clear()
            _connectionStatus.value = buildInitialConnectionStatus()
            return Result.failure(IllegalStateException("Configure your Nextcloud URL and API token first."))
        }

        if (!connectivityObserver.refreshNow()) {
            _connectionStatus.value = _connectionStatus.value.copy(
                state = ConnectionState.OFFLINE,
                statusDetail = "Offline • Waiting for internet"
            )
            return Result.failure(IllegalStateException("No internet connection. Will sync automatically once reconnected."))
        }

        if (syncMutex.isLocked) {
            return Result.success("Sync already in progress.")
        }

        val elapsedNow = SystemClock.elapsedRealtime()
        if (!silent && statusOverride == null &&
            lastManualRefreshElapsedMs > 0L &&
            (elapsedNow - lastManualRefreshElapsedMs) < MIN_MANUAL_REFRESH_INTERVAL_MS
        ) {
            return Result.success("Already up to date.")
        }

        return syncMutex.withLock {
            _isLoading.value = true
            _isSyncing.value = true
            _syncMessage.value = statusOverride ?: "Syncing QKnotes from Nextcloud..."
            _connectionStatus.value = _connectionStatus.value.copy(
                state = ConnectionState.CONNECTING,
                statusDetail = "Syncing with Nextcloud..."
            )
            try {
                val snapshot = memoryStore.snapshotByFileName()
                val timedResult = withTimeoutOrNull(SYNC_TIMEOUT_MS) {
                    webDavClient.fetchAllEntries(config, snapshot)
                } ?: run {
                    val timeoutMsg = "Nextcloud sync timed out. Tap refresh to try again."
                    postErrorBanner(timeoutMsg)
                    _connectionStatus.value = _connectionStatus.value.copy(
                        state = ConnectionState.ERROR,
                        isVerified = false,
                        statusDetail = "Sync timed out"
                    )
                    return@withLock Result.failure(IllegalStateException(timeoutMsg))
                }

                timedResult.fold(
                    onSuccess = { (endpoints, fetchedList) ->
                        val now = System.currentTimeMillis()
                        lastManualRefreshElapsedMs = SystemClock.elapsedRealtime()
                        val validatedList = memoryStore.replaceAll(fetchedList)
                        val compactCount = InputValidator.formatCompactCount(validatedList.size)
                        clearErrorBanner()
                        _connectionStatus.value = ConnectionStatus(
                            state = ConnectionState.CONNECTED,
                            isConfigured = true,
                            isVerified = true,
                            resolvedFolderUrl = endpoints.folderUrl,
                            username = endpoints.resolvedUsername,
                            statusDetail = "Connected • $compactCount items in /QKnotes",
                            lastSyncedAtMillis = now
                        )
                        Result.success("Synced $compactCount items from Nextcloud.")
                    },
                    onFailure = { err ->
                        val msg = err.message ?: "Unable to sync with Nextcloud."
                        postErrorBanner(msg)
                        _connectionStatus.value = _connectionStatus.value.copy(
                            state = ConnectionState.ERROR,
                            isConfigured = true,
                            isVerified = false,
                            statusDetail = "Sync error • Tap Retry"
                        )
                        Result.failure(IllegalStateException(msg))
                    }
                )
            } catch (ce: CancellationException) {
                throw ce
            } finally {
                _isLoading.value = false
                _isSyncing.value = false
                _syncMessage.value = null
            }
        }
    }

    suspend fun createEntry(
        rawContent: String,
        rawCategory: String,
        dateMillis: Long
    ): Result<String> {
        val validationError = InputValidator.validateQuoteInput(
            content = rawContent,
            category = rawCategory,
            dateMillis = dateMillis,
            maxContentLength = InputValidator.MAX_COMPOSE_CONTENT_LENGTH
        )
        if (validationError != null) {
            return Result.failure(IllegalArgumentException(validationError))
        }

        val config = configStore.loadConfig()
            ?: return Result.failure(IllegalStateException("Please connect your Nextcloud account on the Nextcloud tab first."))

        if (!connectivityObserver.refreshNow()) {
            return Result.failure(IllegalStateException("No internet connection. Cannot upload to Nextcloud while offline."))
        }

        val cleanContent = InputValidator.sanitizeMultiLine(rawContent, InputValidator.MAX_COMPOSE_CONTENT_LENGTH)
        val canonicalCategory = QuoteCategories.normalizeOrDefault(rawCategory)
        val now = System.currentTimeMillis()
        val shortUuid = UUID.randomUUID().toString().replace("-", "").take(8)
        val tsPart = String.format(Locale.US, "%013d", now)
        val id = "qk_${tsPart}_$shortUuid"
        val fileName = "$id.json"

        val entry = QuoteEntry(
            id = id,
            fileName = fileName,
            content = cleanContent,
            category = canonicalCategory,
            dateMillis = dateMillis,
            createdAtMillis = now,
            updatedAtMillis = now
        )

        return syncMutex.withLock {
            _isSyncing.value = true
            _syncMessage.value = "Saving to Nextcloud /QKnotes..."
            try {
                val timedResult = withTimeoutOrNull(OPERATION_TIMEOUT_MS) {
                    webDavClient.upsertEntry(config, entry)
                } ?: return@withLock Result.failure(IllegalStateException("Upload to Nextcloud timed out."))

                timedResult.fold(
                    onSuccess = { saved ->
                        val updatedList = memoryStore.upsert(saved)
                        val compactCount = InputValidator.formatCompactCount(updatedList.size)
                        clearErrorBanner()
                        _connectionStatus.value = _connectionStatus.value.copy(
                            state = ConnectionState.CONNECTED,
                            isConfigured = true,
                            isVerified = true,
                            statusDetail = "Connected • $compactCount items in /QKnotes",
                            lastSyncedAtMillis = System.currentTimeMillis()
                        )
                        Result.success("Saved to Nextcloud /QKnotes.")
                    },
                    onFailure = { err ->
                        val msg = err.message ?: "Failed to save to Nextcloud."
                        postErrorBanner(msg)
                        Result.failure(IllegalStateException(msg))
                    }
                )
            } catch (ce: CancellationException) {
                throw ce
            } finally {
                _isSyncing.value = false
                _syncMessage.value = null
            }
        }
    }

    suspend fun updateEntry(
        existing: QuoteEntry,
        rawContent: String,
        rawCategory: String,
        dateMillis: Long
    ): Result<String> {
        val validationError = InputValidator.validateQuoteInput(
            content = rawContent,
            category = rawCategory,
            dateMillis = dateMillis,
            maxContentLength = InputValidator.MAX_EDIT_CONTENT_LENGTH
        )
        if (validationError != null) {
            return Result.failure(IllegalArgumentException(validationError))
        }

        val config = configStore.loadConfig()
            ?: return Result.failure(IllegalStateException("Nextcloud connection not configured."))

        if (!connectivityObserver.refreshNow()) {
            return Result.failure(IllegalStateException("No internet connection. Cannot update Nextcloud while offline."))
        }

        val cleanContent = InputValidator.sanitizeMultiLine(rawContent, InputValidator.MAX_EDIT_CONTENT_LENGTH)
        val canonicalCategory = QuoteCategories.normalizeOrDefault(rawCategory)
        val updatedEntry = existing.copy(
            content = cleanContent,
            category = canonicalCategory,
            dateMillis = dateMillis,
            updatedAtMillis = System.currentTimeMillis()
        )

        return syncMutex.withLock {
            _isSyncing.value = true
            _syncMessage.value = "Updating quote on Nextcloud..."
            try {
                val timedResult = withTimeoutOrNull(OPERATION_TIMEOUT_MS) {
                    webDavClient.upsertEntry(config, updatedEntry)
                } ?: return@withLock Result.failure(IllegalStateException("Update timed out while contacting Nextcloud."))

                timedResult.fold(
                    onSuccess = { saved ->
                        val updatedList = memoryStore.upsert(saved)
                        val compactCount = InputValidator.formatCompactCount(updatedList.size)
                        clearErrorBanner()
                        _connectionStatus.value = _connectionStatus.value.copy(
                            state = ConnectionState.CONNECTED,
                            lastSyncedAtMillis = System.currentTimeMillis(),
                            statusDetail = "Connected • $compactCount items in /QKnotes"
                        )
                        Result.success("Updated on Nextcloud.")
                    },
                    onFailure = { err ->
                        val msg = err.message ?: "Failed to update quote on Nextcloud."
                        postErrorBanner(msg)
                        Result.failure(IllegalStateException(msg))
                    }
                )
            } catch (ce: CancellationException) {
                throw ce
            } finally {
                _isSyncing.value = false
                _syncMessage.value = null
            }
        }
    }

    suspend fun deleteEntry(entry: QuoteEntry): Result<String> {
        val config = configStore.loadConfig()
            ?: return Result.failure(IllegalStateException("Nextcloud connection not configured."))

        if (!connectivityObserver.refreshNow()) {
            return Result.failure(IllegalStateException("No internet connection. Cannot delete from Nextcloud while offline."))
        }

        return syncMutex.withLock {
            _isSyncing.value = true
            _syncMessage.value = "Deleting from Nextcloud /QKnotes..."
            try {
                val timedResult = withTimeoutOrNull(OPERATION_TIMEOUT_MS) {
                    webDavClient.deleteEntry(config, entry.fileName)
                } ?: return@withLock Result.failure(IllegalStateException("Delete request timed out."))

                timedResult.fold(
                    onSuccess = {
                        val remaining = memoryStore.removeByFileName(entry.fileName)
                        val compactCount = InputValidator.formatCompactCount(remaining.size)
                        clearErrorBanner()
                        _connectionStatus.value = _connectionStatus.value.copy(
                            state = ConnectionState.CONNECTED,
                            lastSyncedAtMillis = System.currentTimeMillis(),
                            statusDetail = "Connected • $compactCount items in /QKnotes"
                        )
                        Result.success("Deleted from Nextcloud.")
                    },
                    onFailure = { err ->
                        val msg = err.message ?: "Failed to delete from Nextcloud."
                        postErrorBanner(msg)
                        Result.failure(IllegalStateException(msg))
                    }
                )
            } catch (ce: CancellationException) {
                throw ce
            } finally {
                _isSyncing.value = false
                _syncMessage.value = null
            }
        }
    }

    suspend fun clearAllAppData(): Result<String> {
        return syncMutex.withLock {
            configStore.clearAllDataAndCache()
            memoryStore.clear()
            clearErrorBanner()
            _syncMessage.value = null
            _isLoading.value = false
            _isSyncing.value = false
            lastManualRefreshElapsedMs = 0L
            _themeMode.value = ThemeMode.SYSTEM
            _dynamicColor.value = true
            _hideNextcloudDetails.value = false
            _connectionStatus.value = ConnectionStatus(
                state = ConnectionState.NOT_CONFIGURED,
                isConfigured = false,
                isVerified = false,
                resolvedFolderUrl = "",
                username = "",
                statusDetail = "Not connected • Setup Nextcloud",
                lastSyncedAtMillis = 0L
            )
            Result.success("Cleared all app data, encrypted credentials, and cache.")
        }
    }

    private fun buildInitialConnectionStatus(): ConnectionStatus {
        val cfg = configStore.loadConfig() ?: return ConnectionStatus()
        val resolved = InputValidator.validateAndResolveNextcloud(
            cfg.serverUrl,
            cfg.username,
            cfg.apiToken
        ).getOrNull()?.second
        return ConnectionStatus(
            state = ConnectionState.CONFIGURED_UNVERIFIED,
            isConfigured = true,
            isVerified = false,
            resolvedFolderUrl = resolved?.folderUrl.orEmpty(),
            username = cfg.username,
            statusDetail = "Saved • Ready to sync",
            lastSyncedAtMillis = 0L
        )
    }

    fun release() {
        memoryStore.clear()
        connectivityObserver.release()
        scope.cancel()
    }

    companion object {
        const val PAGE_SIZE = 10
        const val AUTO_HIDE_ERROR_MS = 3_000L
        private const val MIN_MANUAL_REFRESH_INTERVAL_MS = 1_500L
        private const val OPERATION_TIMEOUT_MS = 30_000L
        private const val SYNC_TIMEOUT_MS = 45_000L
    }
}
