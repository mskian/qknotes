package com.santhoshveer.qknotes.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.santhoshveer.qknotes.data.QKnotesRepository
import com.santhoshveer.qknotes.model.ConnectionState
import com.santhoshveer.qknotes.model.ConnectionStatus
import com.santhoshveer.qknotes.model.NextcloudConfig
import com.santhoshveer.qknotes.ui.components.ExpressiveLoadingButton
import com.santhoshveer.qknotes.ui.components.ExpressiveLoadingIndicator
import com.santhoshveer.qknotes.ui.components.ExpressiveWavyLoadingBar
import com.santhoshveer.qknotes.ui.components.OfflineWarningBanner
import com.santhoshveer.qknotes.util.InputValidator
import kotlinx.coroutines.delay

@Composable
fun NextcloudScreen(
    initialConfig: NextcloudConfig?,
    connectionStatus: ConnectionStatus,
    hideSensitiveDetails: Boolean,
    isOnline: Boolean,
    isSyncing: Boolean,
    syncMessage: String?,
    onConnectAndVerify: (
        url: String,
        username: String,
        token: String,
        onComplete: (Result<String>) -> Unit
    ) -> Unit,
    onSyncNow: () -> Unit,
    onDisconnect: () -> Unit
) {
    var serverUrl by rememberSaveable { mutableStateOf(initialConfig?.serverUrl.orEmpty()) }
    var username by rememberSaveable { mutableStateOf(initialConfig?.username.orEmpty()) }
    var apiToken by rememberSaveable { mutableStateOf(initialConfig?.apiToken.orEmpty()) }
    var tokenVisible by rememberSaveable { mutableStateOf(false) }
    var formError by remember { mutableStateOf<String?>(null) }
    var showDisconnectDialog by remember { mutableStateOf(false) }

    LaunchedEffect(hideSensitiveDetails) {
        if (hideSensitiveDetails) {
            tokenVisible = false
        }
    }

    LaunchedEffect(formError) {
        if (!formError.isNullOrBlank()) {
            delay(QKnotesRepository.AUTO_HIDE_ERROR_MS)
            formError = null
        }
    }

    val hasUnsavedChanges = remember(serverUrl, username, apiToken, initialConfig) {
        if (initialConfig == null) {
            serverUrl.isNotBlank() || username.isNotBlank() || apiToken.isNotBlank()
        } else {
            serverUrl.trim() != initialConfig.serverUrl.trim() ||
                username.trim() != initialConfig.username.trim() ||
                apiToken.trim() != initialConfig.apiToken.trim()
        }
    }

    val effectiveState = when {
        !isOnline -> ConnectionState.OFFLINE
        isSyncing -> ConnectionState.CONNECTING
        else -> connectionStatus.state
    }

    val (statusTitle, statusContainerColor, statusContentColor, statusIcon) = when (effectiveState) {
        ConnectionState.CONNECTED -> Quad(
            "Connected & Verified",
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.onPrimaryContainer,
            Icons.Rounded.CloudDone
        )
        ConnectionState.CONNECTING -> Quad(
            syncMessage ?: "Connecting to Nextcloud...",
            MaterialTheme.colorScheme.secondaryContainer,
            MaterialTheme.colorScheme.onSecondaryContainer,
            Icons.Rounded.CloudSync
        )
        ConnectionState.OFFLINE -> Quad(
            "Offline — Waiting for Internet",
            MaterialTheme.colorScheme.errorContainer,
            MaterialTheme.colorScheme.onErrorContainer,
            Icons.Rounded.CloudOff
        )
        ConnectionState.ERROR -> Quad(
            "Connection Error",
            MaterialTheme.colorScheme.errorContainer,
            MaterialTheme.colorScheme.onErrorContainer,
            Icons.Rounded.ErrorOutline
        )
        ConnectionState.CONFIGURED_UNVERIFIED -> Quad(
            "Saved • Verification Needed",
            MaterialTheme.colorScheme.tertiaryContainer,
            MaterialTheme.colorScheme.onTertiaryContainer,
            Icons.Rounded.CloudQueue
        )
        ConnectionState.NOT_CONFIGURED -> Quad(
            "Not Connected",
            MaterialTheme.colorScheme.surfaceContainerHigh,
            MaterialTheme.colorScheme.onSurface,
            Icons.Rounded.CloudQueue
        )
    }

    val (primaryButtonText, primaryButtonIcon) = when {
        !isOnline -> "Offline — Waiting for Internet" to Icons.Rounded.CloudOff
        isSyncing -> "Verifying Connection..." to Icons.Rounded.CloudSync
        effectiveState == ConnectionState.CONNECTED && !hasUnsavedChanges -> "Connected • Re-Verify" to Icons.Rounded.CheckCircle
        effectiveState == ConnectionState.CONNECTED && hasUnsavedChanges -> "Update & Re-Verify Connection" to Icons.Rounded.CloudDone
        effectiveState == ConnectionState.ERROR -> "Retry & Verify Connection" to Icons.Rounded.Refresh
        effectiveState == ConnectionState.CONFIGURED_UNVERIFIED -> "Verify & Connect Storage" to Icons.Rounded.CloudDone
        else -> "Connect & Verify Storage" to Icons.Rounded.CloudDone
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp)
    ) {
        val viewportHeight = maxHeight

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .heightIn(min = viewportHeight)
                .padding(vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (!isOnline) {
                OfflineWarningBanner(
                    isOnline = false,
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 520.dp)
                )
            }

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp),
                shape = RoundedCornerShape(30.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {

                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = statusContainerColor
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.surface,
                                    modifier = Modifier.size(42.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxSize(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        if (isSyncing) {
                                            ExpressiveLoadingIndicator(size = 24.dp)
                                        } else {
                                            Icon(
                                                imageVector = statusIcon,
                                                contentDescription = null,
                                                tint = statusContentColor,
                                                modifier = Modifier.size(22.dp)
                                            )
                                        }
                                    }
                                }

                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = statusTitle,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = statusContentColor
                                    )
                                    Text(
                                        text = connectionStatus.statusDetail,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = statusContentColor.copy(alpha = 0.88f)
                                    )
                                    if (connectionStatus.lastSyncedAtMillis > 0L) {
                                        Text(
                                            text = "Last synced: ${InputValidator.formatRelativeSync(connectionStatus.lastSyncedAtMillis)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = statusContentColor.copy(alpha = 0.78f)
                                        )
                                    }
                                }
                            }

                            if (isSyncing) {
                                ExpressiveWavyLoadingBar(
                                    height = 8.dp,
                                    activeColor = MaterialTheme.colorScheme.primary,
                                    trackColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.65f)
                                )
                            }
                        }
                    }

                    if (hideSensitiveDetails) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.VisibilityOff,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Privacy Mode active • URL, username & folder path hidden. Disable in About to view or edit.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = serverUrl,
                        onValueChange = {
                            if (!hideSensitiveDetails && it.length <= InputValidator.MAX_URL_LENGTH) {
                                serverUrl = it
                                formError = null
                            }
                        },
                        readOnly = hideSensitiveDetails,
                        enabled = !isSyncing,
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Nextcloud HTTPS URL") },
                        placeholder = {
                            Text(if (hideSensitiveDetails) "Hidden by Privacy Mode" else "https://cloud.example.com")
                        },
                        leadingIcon = {
                            Icon(Icons.Rounded.Language, contentDescription = null)
                        },
                        visualTransformation = if (hideSensitiveDetails) {
                            PasswordVisualTransformation()
                        } else {
                            VisualTransformation.None
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                        shape = RoundedCornerShape(16.dp),
                        supportingText = {
                            Text(
                                if (hideSensitiveDetails) "Hidden by Privacy Mode"
                                else "Supports base URL or /remote.php/dav/files/user • HTTPS only"
                            )
                        }
                    )

                    OutlinedTextField(
                        value = username,
                        onValueChange = {
                            if (!hideSensitiveDetails && it.length <= InputValidator.MAX_USERNAME_LENGTH) {
                                username = it
                                formError = null
                            }
                        },
                        readOnly = hideSensitiveDetails,
                        enabled = !isSyncing,
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Nextcloud Username") },
                        placeholder = {
                            Text(if (hideSensitiveDetails) "Hidden by Privacy Mode" else "your-username")
                        },
                        leadingIcon = {
                            Icon(Icons.Rounded.Person, contentDescription = null)
                        },
                        visualTransformation = if (hideSensitiveDetails) {
                            PasswordVisualTransformation()
                        } else {
                            VisualTransformation.None
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp)
                    )

                    OutlinedTextField(
                        value = apiToken,
                        onValueChange = {
                            if (!hideSensitiveDetails && it.length <= InputValidator.MAX_TOKEN_LENGTH) {
                                apiToken = it
                                formError = null
                            }
                        },
                        readOnly = hideSensitiveDetails,
                        enabled = !isSyncing,
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("App Password / API Token") },
                        placeholder = { Text("xxxxx-xxxxx-xxxxx-xxxxx-xxxxx") },
                        leadingIcon = {
                            Icon(Icons.Rounded.Key, contentDescription = null)
                        },
                        trailingIcon = {
                            IconButton(
                                onClick = { if (!hideSensitiveDetails) tokenVisible = !tokenVisible },
                                enabled = !hideSensitiveDetails
                            ) {
                                Icon(
                                    imageVector = if (tokenVisible && !hideSensitiveDetails) {
                                        Icons.Rounded.VisibilityOff
                                    } else {
                                        Icons.Rounded.Visibility
                                    },
                                    contentDescription = if (hideSensitiveDetails) "Hidden by Privacy Mode"
                                    else if (tokenVisible) "Hide token"
                                    else "Show token"
                                )
                            }
                        },
                        visualTransformation = if (tokenVisible && !hideSensitiveDetails) {
                            VisualTransformation.None
                        } else {
                            PasswordVisualTransformation()
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        shape = RoundedCornerShape(16.dp),
                        supportingText = {
                            Text("Encrypted on device via Android Keystore AES-256-GCM (AAD)")
                        }
                    )

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = if (hideSensitiveDetails) Icons.Rounded.VisibilityOff else Icons.Rounded.Folder,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (hideSensitiveDetails) {
                                        "Target Folder: /•••••••"
                                    } else {
                                        "Target Folder: /${InputValidator.FOLDER_NAME}"
                                    },
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = when {
                                        hideSensitiveDetails -> "Folder path hidden by Privacy Mode"
                                        connectionStatus.resolvedFolderUrl.isNotBlank() -> connectionStatus.resolvedFolderUrl
                                        else -> "Auto-created on Nextcloud WebDAV upon connection"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = "HTTPS Encrypted",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    if (!formError.isNullOrBlank()) {
                        Text(
                            text = formError.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    val isConnectedClean = effectiveState == ConnectionState.CONNECTED && !hasUnsavedChanges
                    ExpressiveLoadingButton(
                        text = primaryButtonText,
                        loadingText = "Verifying Connection...",
                        icon = primaryButtonIcon,
                        isLoading = isSyncing,
                        enabled = isOnline,
                        onClick = {
                            if (hideSensitiveDetails && serverUrl.isBlank()) {
                                formError = "Disable Hide Nextcloud Details in About to enter your server credentials."
                                return@ExpressiveLoadingButton
                            }
                            val preCheck = InputValidator.validateAndResolveNextcloud(serverUrl, username, apiToken)
                            if (preCheck.isFailure) {
                                formError = preCheck.exceptionOrNull()?.message ?: "Invalid Nextcloud configuration."
                                return@ExpressiveLoadingButton
                            }
                            onConnectAndVerify(serverUrl, username, apiToken) { result ->
                                result.onSuccess {
                                    formError = null
                                }.onFailure { err ->
                                    formError = err.message ?: "Unable to verify Nextcloud connection."
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        containerColor = if (isConnectedClean) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.primary
                        },
                        contentColor = if (isConnectedClean) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onPrimary
                        },
                        contentPadding = PaddingValues(vertical = 14.dp)
                    )

                    if (connectionStatus.isConfigured) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            FilledTonalButton(
                                onClick = onSyncNow,
                                enabled = !isSyncing && isOnline && !hasUnsavedChanges,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(16.dp)
                            ) {
                                Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Sync Now")
                            }

                            OutlinedButton(
                                onClick = { showDisconnectDialog = true },
                                enabled = !isSyncing,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    contentColor = MaterialTheme.colorScheme.error
                                )
                            ) {
                                Icon(Icons.Rounded.LinkOff, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Disconnect")
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDisconnectDialog) {
        AlertDialog(
            onDismissRequest = { showDisconnectDialog = false },
            icon = { Icon(Icons.Rounded.LinkOff, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            title = { Text("Disconnect Nextcloud?") },
            text = {
                Text("This removes your encrypted Nextcloud URL and API token from this device and clears the current session list. Your files inside Nextcloud /QKnotes remain untouched.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDisconnectDialog = false
                        serverUrl = ""
                        username = ""
                        apiToken = ""
                        formError = null
                        onDisconnect()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) {
                    Text("Disconnect")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDisconnectDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
