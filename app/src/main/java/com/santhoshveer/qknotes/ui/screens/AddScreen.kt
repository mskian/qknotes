package com.santhoshveer.qknotes.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.unit.dp
import com.santhoshveer.qknotes.model.ConnectionStatus
import com.santhoshveer.qknotes.model.QuoteCategories
import com.santhoshveer.qknotes.ui.components.CategoryDropdown
import com.santhoshveer.qknotes.ui.components.ExpressiveLoadingButton
import com.santhoshveer.qknotes.ui.components.OfflineWarningBanner
import com.santhoshveer.qknotes.ui.components.SyncProgressBanner
import com.santhoshveer.qknotes.data.QKnotesRepository
import com.santhoshveer.qknotes.util.InputValidator
import kotlinx.coroutines.delay

@Composable
fun AddScreen(
    connectionStatus: ConnectionStatus,
    isOnline: Boolean,
    isSyncing: Boolean,
    syncMessage: String?,
    onCreateEntry: (
        content: String,
        category: String,
        dateMillis: Long,
        onResult: (Result<String>) -> Unit
    ) -> Unit,
    onNavigateToNextcloud: () -> Unit
) {
    var contentText by rememberSaveable { mutableStateOf("") }
    var selectedCategory by rememberSaveable { mutableStateOf(QuoteCategories.ALL_CATEGORIES.first()) }
    var dateMillis by rememberSaveable { mutableStateOf(InputValidator.todayUtcMidnightMillis()) }
    var validationError by remember { mutableStateOf<String?>(null) }
    var showDatePicker by remember { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    LaunchedEffect(validationError) {
        if (!validationError.isNullOrBlank()) {
            delay(QKnotesRepository.AUTO_HIDE_ERROR_MS)
            validationError = null
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {

        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "Write Kavithai / Quote",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Compose multiline Tamil kavithai or quotes and sync live to /QKnotes",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (!isOnline) {
            item {
                OfflineWarningBanner(
                    isOnline = false,
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 600.dp)
                )
            }
        }

        if (isSyncing) {
            item {
                SyncProgressBanner(
                    isSyncing = true,
                    syncMessage = syncMessage,
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 600.dp)
                )
            }
        }

        if (!connectionStatus.isConfigured) {
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 600.dp),
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Connect Nextcloud first to save entries.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(10.dp))
                        Button(
                            onClick = onNavigateToNextcloud,
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text("Connect")
                        }
                    }
                }
            }
        }

        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp),
                shape = RoundedCornerShape(28.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.EditNote,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Composer",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    val composeLimit = InputValidator.MAX_COMPOSE_CONTENT_LENGTH
                    val isOverLimit = contentText.length > composeLimit
                    OutlinedTextField(
                        value = contentText,
                        onValueChange = { updated ->
                            if (updated.length <= composeLimit || updated.length < contentText.length) {
                                contentText = updated
                                validationError = null
                            }
                        },
                        enabled = !isSyncing,
                        isError = isOverLimit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 160.dp, max = 270.dp),
                        label = { Text("Your Quote or Kavithai") },
                        placeholder = {
                            Text("Write your multiline kavithai or quote here...")
                        },
                        minLines = 8,
                        maxLines = 16,
                        shape = RoundedCornerShape(20.dp),
                        supportingText = {
                            val lenCompact = InputValidator.formatCompactCount(contentText.length)
                            val maxCompact = InputValidator.formatCompactCount(composeLimit)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = if (isOverLimit) "Max 1K (1,000) characters allowed" else "Multiline Tamil & English • Max 1K",
                                    color = if (isOverLimit) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "$lenCompact / $maxCompact",
                                    color = if (isOverLimit) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    )

                    CategoryDropdown(
                        selectedCategory = selectedCategory,
                        onCategorySelected = {
                            selectedCategory = it
                            validationError = null
                        },
                        enabled = !isSyncing
                    )

                    OutlinedButton(
                        onClick = {
                            focusManager.clearFocus(force = true)
                            keyboardController?.hide()
                            showDatePicker = true
                        },
                        enabled = !isSyncing,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CalendarMonth,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = "Date: ${InputValidator.formatDate(dateMillis)}",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }

                    if (!validationError.isNullOrBlank()) {
                        Text(
                            text = validationError.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    ExpressiveLoadingButton(
                        text = "Save & Sync to Nextcloud",
                        loadingText = "Saving to Nextcloud...",
                        icon = Icons.Rounded.CloudUpload,
                        isLoading = isSyncing,
                        enabled = isOnline && connectionStatus.isConfigured && contentText.length <= InputValidator.MAX_COMPOSE_CONTENT_LENGTH,
                        onClick = {
                            val err = InputValidator.validateQuoteInput(
                                content = contentText,
                                category = selectedCategory,
                                dateMillis = dateMillis,
                                maxContentLength = InputValidator.MAX_COMPOSE_CONTENT_LENGTH
                            )
                            if (err != null) {
                                validationError = err
                                return@ExpressiveLoadingButton
                            }
                            onCreateEntry(contentText, selectedCategory, dateMillis) { result ->
                                result.onSuccess {
                                    contentText = ""
                                    validationError = null
                                }.onFailure { throwable ->
                                    validationError = throwable.message ?: "Unable to save to Nextcloud."
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        contentPadding = PaddingValues(vertical = 15.dp)
                    )
                }
            }
        }

        item { Spacer(Modifier.height(10.dp)) }
    }

    if (showDatePicker) {
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = dateMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { dateMillis = it }
                        showDatePicker = false
                    }
                ) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Confirm")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Cancel")
                }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }
}
