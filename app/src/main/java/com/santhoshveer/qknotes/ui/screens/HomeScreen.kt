package com.santhoshveer.qknotes.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FormatQuote
import androidx.compose.material.icons.rounded.KeyboardHide
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.santhoshveer.qknotes.data.QKnotesRepository
import com.santhoshveer.qknotes.model.ConnectionState
import com.santhoshveer.qknotes.model.ConnectionStatus
import com.santhoshveer.qknotes.model.QuoteCategories
import com.santhoshveer.qknotes.model.QuoteEntry
import com.santhoshveer.qknotes.ui.components.CategoryDropdown
import com.santhoshveer.qknotes.ui.components.ErrorWarningBanner
import com.santhoshveer.qknotes.ui.components.ExpressiveLoadingButton
import com.santhoshveer.qknotes.ui.components.ExpressiveLoadingIndicator
import com.santhoshveer.qknotes.ui.components.ExpressiveWavyLinearProgressBar
import com.santhoshveer.qknotes.ui.components.ExpressiveWavyLoadingBar
import com.santhoshveer.qknotes.ui.components.OfflineWarningBanner
import com.santhoshveer.qknotes.ui.components.SyncProgressBanner
import com.santhoshveer.qknotes.util.InputValidator
import kotlinx.coroutines.delay

fun shareQuoteText(
    context: Context,
    entry: QuoteEntry,
    onFailureMessage: (String) -> Unit
) {
    val safeContent = InputValidator.sanitizeMultiLine(entry.content, InputValidator.MAX_CONTENT_LENGTH)
    val safeCat = InputValidator.sanitizeSingleLine(entry.category, InputValidator.MAX_CATEGORY_LENGTH)
    val dateStr = InputValidator.formatDate(entry.dateMillis)
    val shareBody = buildString {
        append(safeContent)
        append("\n\n— ")
        append(safeCat)
        append(" • ")
        append(dateStr)
    }
    val sendIntent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, "QKnotes — $safeCat")
        putExtra(Intent.EXTRA_TEXT, shareBody)
    }
    val chooser = Intent.createChooser(sendIntent, "Share Quote / Kavithai").apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching {
        context.startActivity(chooser)
    }.onFailure {
        onFailureMessage("No compatible share app found.")
    }
}

fun copyQuoteText(
    context: Context,
    entry: QuoteEntry,
    onCopied: (String) -> Unit
) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    if (clipboard != null) {
        clipboard.setPrimaryClip(ClipData.newPlainText("QKnotes", entry.content))
        onCopied("Copied to clipboard.")
    }
}

@Composable
fun HomeScreen(
    entries: List<QuoteEntry>,
    connectionStatus: ConnectionStatus,
    isOnline: Boolean,
    isLoading: Boolean,
    isSyncing: Boolean,
    syncMessage: String?,
    errorBanner: String?,
    onRefreshClick: () -> Unit,
    onDismissError: () -> Unit,
    onOpenViewEntry: (QuoteEntry) -> Unit,
    onOpenEditEntry: (QuoteEntry) -> Unit,
    onDeleteEntry: (QuoteEntry) -> Unit,
    onNavigateToAdd: () -> Unit,
    onNavigateToNextcloud: () -> Unit,
    onShowSnackbar: (String) -> Unit
) {
    val context = LocalContext.current
    var selectedCategory by rememberSaveable { mutableStateOf("All") }
    var currentPage by rememberSaveable { mutableIntStateOf(0) }
    var deletingEntry by remember { mutableStateOf<QuoteEntry?>(null) }

    val categoryCounts = remember(entries) {
        val counts = linkedMapOf<String, Int>()
        counts["All"] = entries.size
        entries.forEach { item ->
            counts[item.category] = (counts[item.category] ?: 0) + 1
        }
        counts
    }
    val availableCategories = remember(categoryCounts) { categoryCounts.keys.toList() }

    LaunchedEffect(availableCategories) {
        if (selectedCategory !in availableCategories) {
            selectedCategory = "All"
            currentPage = 0
        }
    }

    val filteredEntries = remember(entries, selectedCategory) {
        if (selectedCategory == "All") entries
        else entries.filter { it.category.equals(selectedCategory, ignoreCase = true) }
    }

    val totalPages = ((filteredEntries.size + QKnotesRepository.PAGE_SIZE - 1) / QKnotesRepository.PAGE_SIZE)
        .coerceAtLeast(1)

    LaunchedEffect(totalPages) {
        if (currentPage >= totalPages) {
            currentPage = (totalPages - 1).coerceAtLeast(0)
        }
    }

    val pageEntries = remember(filteredEntries, currentPage) {
        val fromIdx = (currentPage * QKnotesRepository.PAGE_SIZE).coerceAtMost(filteredEntries.size)
        val toIdx = (fromIdx + QKnotesRepository.PAGE_SIZE).coerceAtMost(filteredEntries.size)
        filteredEntries.subList(fromIdx, toIdx)
    }

    val totalCompact = InputValidator.formatCompactCount(entries.size)
    val filteredCompact = InputValidator.formatCompactCount(filteredEntries.size)
    val uniqueCategoriesCompact = InputValidator.formatCompactCount((categoryCounts.size - 1).coerceAtLeast(0))
    val currentPageCompact = InputValidator.formatCompactCount(currentPage + 1)
    val totalPagesCompact = InputValidator.formatCompactCount(totalPages)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {

        item(key = "home_header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "QKnotes",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val (statusIcon, statusTint) = when {
                            !isOnline -> Icons.Rounded.CloudOff to MaterialTheme.colorScheme.error
                            connectionStatus.state == ConnectionState.CONNECTED -> Icons.Rounded.CloudDone to MaterialTheme.colorScheme.primary
                            connectionStatus.state == ConnectionState.ERROR -> Icons.Rounded.ErrorOutline to MaterialTheme.colorScheme.error
                            else -> Icons.Rounded.CloudQueue to MaterialTheme.colorScheme.onSurfaceVariant
                        }
                        Icon(
                            imageVector = statusIcon,
                            contentDescription = null,
                            tint = statusTint,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (filteredEntries.isEmpty()) {
                                connectionStatus.statusDetail
                            } else {
                                "$filteredCompact items • Page $currentPageCompact / $totalPagesCompact"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                val isBusy = isLoading || isSyncing
                FilledTonalIconButton(
                    onClick = onRefreshClick,
                    enabled = !isBusy && isOnline,
                    shape = RoundedCornerShape(16.dp),
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        disabledContainerColor = if (isBusy) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHighest
                        },
                        disabledContentColor = if (isBusy) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                        }
                    ),
                    modifier = Modifier.size(46.dp)
                ) {
                    if (isBusy) {
                        ExpressiveLoadingIndicator(
                            size = 24.dp,
                            color = MaterialTheme.colorScheme.primary
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Refresh Nextcloud List"
                        )
                    }
                }
            }
        }

        if (connectionStatus.isConfigured) {
            item(key = "home_metrics") {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 600.dp),
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        HomeMetricBadge(
                            icon = Icons.Rounded.FormatQuote,
                            value = totalCompact,
                            label = "Quotes",
                            modifier = Modifier.weight(1f)
                        )
                        HomeMetricBadge(
                            icon = Icons.Rounded.Category,
                            value = uniqueCategoriesCompact,
                            label = "Categories",
                            modifier = Modifier.weight(1f)
                        )
                        HomeMetricBadge(
                            icon = Icons.Rounded.CalendarMonth,
                            value = "$currentPageCompact/$totalPagesCompact",
                            label = "Pages",
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        if (!isOnline) {
            item(key = "offline_banner") {
                OfflineWarningBanner(
                    isOnline = false,
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 600.dp)
                )
            }
        }

        if (isSyncing) {
            item(key = "sync_banner") {
                SyncProgressBanner(
                    isSyncing = true,
                    syncMessage = syncMessage,
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 600.dp)
                )
            }
        }

        if (!errorBanner.isNullOrBlank()) {
            item(key = "error_banner") {
                ErrorWarningBanner(
                    errorMessage = errorBanner,
                    onDismiss = onDismissError,
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 600.dp)
                )
            }
        }

        if (availableCategories.size > 1) {
            item(key = "category_filters") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 600.dp)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    availableCategories.forEach { cat ->
                        val countStr = InputValidator.formatCompactCount(categoryCounts[cat] ?: 0)
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = {
                                selectedCategory = cat
                                currentPage = 0
                            },
                            label = { Text("$cat ($countStr)") },
                            shape = RoundedCornerShape(14.dp)
                        )
                    }
                }
            }
        }

        if (entries.isEmpty() && (isLoading || isSyncing)) {
            item(key = "loading_state") {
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
                            .padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        ExpressiveLoadingIndicator(
                            size = 54.dp,
                            contained = true
                        )
                        Text(
                            text = syncMessage ?: "Fetching QKnotes from Nextcloud...",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        } else if (!connectionStatus.isConfigured && entries.isEmpty()) {
            item(key = "unconfigured_state") {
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
                            .padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.size(60.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.CloudQueue,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(30.dp)
                                )
                            }
                        }
                        Text(
                            text = "Connect Nextcloud Storage",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "QKnotes stores and syncs all your quotes and kavithai live inside your Nextcloud /QKnotes folder via HTTPS WebDAV with zero local caching.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = onNavigateToNextcloud,
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Text("Configure Nextcloud")
                        }
                    }
                }
            }
        } else if (pageEntries.isEmpty()) {
            item(key = "empty_state") {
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
                            .padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.size(60.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.FormatQuote,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(30.dp)
                                )
                            }
                        }
                        Text(
                            text = if (selectedCategory == "All") "No quotes or kavithai yet" else "No entries in $selectedCategory",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Write your first quote or Tamil kavithai and sync it straight to your Nextcloud /QKnotes folder.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = onNavigateToAdd,
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Write Quote / Kavithai")
                        }
                    }
                }
            }
        } else {
            items(
                items = pageEntries,
                key = { it.fileName },
                contentType = { "quote_card" }
            ) { entry ->
                QuoteCard(
                    entry = entry,
                    isActionEnabled = !isSyncing && isOnline,
                    onViewClick = { onOpenViewEntry(entry) },
                    onShareClick = { shareQuoteText(context, entry, onShowSnackbar) },
                    onEditClick = { onOpenEditEntry(entry) },
                    onDeleteClick = { deletingEntry = entry },
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 600.dp)
                )
            }

            if (totalPages > 1) {
                item(key = "pagination_bar") {
                    val startItem = currentPage * QKnotesRepository.PAGE_SIZE + 1
                    val endItem = (startItem + pageEntries.size - 1).coerceAtMost(filteredEntries.size)
                    val rangeText = "${InputValidator.formatCompactCount(startItem)}–${InputValidator.formatCompactCount(endItem)} of $filteredCompact"
                    val pageProgress = (currentPage + 1).toFloat() / totalPages.toFloat()

                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 600.dp),
                        shape = RoundedCornerShape(24.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            ExpressiveWavyLinearProgressBar(
                                progress = pageProgress,
                                height = 8.dp,
                                animateWave = false,
                                contentDescriptionText = "Page $currentPageCompact of $totalPagesCompact"
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedButton(
                                    onClick = { currentPage = (currentPage - 1).coerceAtLeast(0) },
                                    enabled = currentPage > 0,
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                                        contentDescription = "Previous Page",
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text("Prev")
                                }

                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = "Page $currentPageCompact / $totalPagesCompact",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = rangeText,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                FilledTonalButton(
                                    onClick = { currentPage = (currentPage + 1).coerceAtMost(totalPages - 1) },
                                    enabled = currentPage < totalPages - 1,
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Text("Next")
                                    Spacer(Modifier.width(4.dp))
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                        contentDescription = "Next Page",
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        item(key = "bottom_spacer") { Spacer(Modifier.height(10.dp)) }
    }

    deletingEntry?.let { entry ->
        AlertDialog(
            onDismissRequest = { if (!isSyncing) deletingEntry = null },
            icon = {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                )
            },
            title = { Text("Delete Quote / Kavithai?") },
            text = {
                Text("This will permanently delete this entry from your Nextcloud /QKnotes folder. This action cannot be undone.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        val target = entry
                        deletingEntry = null
                        onDeleteEntry(target)
                    },
                    enabled = !isSyncing && isOnline,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { deletingEntry = null },
                    enabled = !isSyncing
                ) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun HomeMetricBadge(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    value: String,
    label: String,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.size(34.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        Column {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                maxLines = 1
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                maxLines = 1
            )
        }
    }
}

@Composable
private fun QuoteCard(
    entry: QuoteEntry,
    isActionEnabled: Boolean,
    onViewClick: () -> Unit,
    onShareClick: () -> Unit,
    onEditClick: () -> Unit,
    onDeleteClick: () -> Unit,
    modifier: Modifier = Modifier
) {

    val (displayText, isTruncated) = remember(entry.content) {
        InputValidator.buildCardPreview(entry.content)
    }

    Card(
        modifier = modifier,
        shape = RoundedCornerShape(26.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.weight(1f, fill = false)
                ) {
                    Text(
                        text = entry.category,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }

                Spacer(Modifier.weight(1f))

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CalendarMonth,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = InputValidator.formatDate(entry.dateMillis),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
            }

            Text(
                text = displayText,
                style = MaterialTheme.typography.bodyLarge.copy(
                    lineHeight = 26.sp
                ),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = Int.MAX_VALUE,
                overflow = TextOverflow.Visible,
                softWrap = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 2.dp)
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilledTonalButton(
                    onClick = onViewClick,
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Visibility,
                        contentDescription = if (isTruncated) "View Full" else "View",
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(Modifier.width(7.dp))
                    Text(if (isTruncated) "View Full" else "View")
                }

                Spacer(Modifier.weight(1f))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onShareClick) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = "Share",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(
                        onClick = onEditClick,
                        enabled = isActionEnabled
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = "Edit",
                            tint = if (isActionEnabled) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                        )
                    }
                    IconButton(
                        onClick = onDeleteClick,
                        enabled = isActionEnabled
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete",
                            tint = if (isActionEnabled) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun FullQuoteModalOverlay(
    entry: QuoteEntry?,
    onDismiss: () -> Unit,
    onCopy: (QuoteEntry) -> Unit,
    onShare: (QuoteEntry) -> Unit,
    onEdit: (QuoteEntry) -> Unit
) {
    var retainedEntry by remember { mutableStateOf<QuoteEntry?>(null) }
    if (entry != null) {
        retainedEntry = entry
    }

    val isVisible = entry != null
    val activeEntry = entry ?: retainedEntry
    val configuration = LocalConfiguration.current
    val maxModalHeight = (configuration.screenHeightDp * 0.86f).dp

    BackHandler(enabled = isVisible) {
        onDismiss()
    }

    Box(modifier = Modifier.fillMaxSize()) {

        AnimatedVisibility(
            visible = isVisible,
            enter = fadeIn(tween(durationMillis = 190, easing = FastOutSlowInEasing)),
            exit = fadeOut(tween(durationMillis = 150, easing = FastOutSlowInEasing)),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.62f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismiss
                    )
            )
        }

        AnimatedVisibility(
            visible = isVisible && activeEntry != null,
            enter = fadeIn(tween(durationMillis = 200, easing = FastOutSlowInEasing)) +
                scaleIn(
                    initialScale = 0.93f,
                    animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing)
                ),
            exit = fadeOut(tween(durationMillis = 150, easing = FastOutSlowInEasing)) +
                scaleOut(
                    targetScale = 0.94f,
                    animationSpec = tween(durationMillis = 150, easing = FastOutSlowInEasing)
                ),
            modifier = Modifier
                .align(Alignment.Center)
                .systemBarsPadding()
        ) {
            activeEntry?.let { item ->
                val scrollState = rememberScrollState(initial = 0)
                LaunchedEffect(item.id) {
                    scrollState.scrollTo(0)
                }

                val isScrollable by remember(scrollState) {
                    derivedStateOf { scrollState.maxValue > 0 }
                }
                val scrollFraction by remember(scrollState) {
                    derivedStateOf {
                        val maxVal = scrollState.maxValue
                        if (maxVal <= 0) 1f else (scrollState.value.toFloat() / maxVal.toFloat()).coerceIn(0f, 1f)
                    }
                }
                val lineCount = remember(item.content) { item.content.count { it == '\n' } + 1 }
                val charCountCompact = remember(item.content) { InputValidator.formatCompactCount(item.content.length) }
                val lineCountCompact = remember(lineCount) { InputValidator.formatCompactCount(lineCount) }

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 640.dp)
                        .padding(horizontal = 16.dp, vertical = 18.dp)
                        .heightIn(max = maxModalHeight)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {}
                        ),
                    shape = RoundedCornerShape(30.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                    ),
                    border = BorderStroke(1.25.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.85f)),
                    elevation = CardDefaults.cardElevation(defaultElevation = 10.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
                                    ) {
                                        Text(
                                            text = item.category,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                        )
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainerHighest
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.CalendarMonth,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Text(
                                                text = InputValidator.formatDate(item.dateMillis),
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }

                                Text(
                                    text = "$lineCountCompact ${if (lineCount == 1) "line" else "lines"} • $charCountCompact chars",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(start = 2.dp)
                                )
                            }

                            FilledTonalIconButton(
                                onClick = onDismiss,
                                shape = CircleShape,
                                modifier = Modifier.size(40.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Close View"
                                )
                            }
                        }

                        if (isScrollable) {
                            ExpressiveWavyLinearProgressBar(
                                progress = scrollFraction,
                                height = 6.dp,
                                animateWave = false,
                                contentDescriptionText = "Reading scroll progress"
                            )
                        }

                        Surface(
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .fillMaxWidth(),
                            shape = RoundedCornerShape(22.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLowest,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.32f))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .verticalScroll(scrollState)
                                    .padding(horizontal = 20.dp, vertical = 20.dp)
                            ) {
                                SelectionContainer {
                                    Text(
                                        text = item.content,
                                        style = MaterialTheme.typography.bodyLarge.copy(
                                            fontSize = 17.sp,
                                            lineHeight = 29.sp
                                        ),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = Int.MAX_VALUE,
                                        softWrap = true,
                                        overflow = TextOverflow.Visible,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                FilledTonalIconButton(
                                    onClick = { onCopy(item) },
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ContentCopy,
                                        contentDescription = "Copy"
                                    )
                                }
                                FilledTonalIconButton(
                                    onClick = { onShare(item) },
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Share,
                                        contentDescription = "Share"
                                    )
                                }
                                FilledTonalIconButton(
                                    onClick = { onEdit(item) },
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Edit,
                                        contentDescription = "Edit"
                                    )
                                }
                            }

                            Spacer(Modifier.weight(1f))

                            Button(
                                onClick = onDismiss,
                                shape = RoundedCornerShape(16.dp),
                                contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp)
                            ) {
                                Text("Close")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun EditQuoteModalOverlay(
    entry: QuoteEntry?,
    isSyncing: Boolean,
    isOnline: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        existing: QuoteEntry,
        content: String,
        category: String,
        dateMillis: Long,
        onError: (String) -> Unit
    ) -> Unit
) {
    var retainedEntry by remember { mutableStateOf<QuoteEntry?>(null) }
    if (entry != null) {
        retainedEntry = entry
    }

    val isVisible = entry != null
    val activeEntry = entry ?: retainedEntry
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val density = LocalDensity.current
    val isImeOpen = WindowInsets.ime.getBottom(density) > 0

    BackHandler(enabled = isVisible && !isSyncing) {
        focusManager.clearFocus(force = true)
        keyboardController?.hide()
        onDismiss()
    }

    Box(modifier = Modifier.fillMaxSize()) {

        AnimatedVisibility(
            visible = isVisible,
            enter = fadeIn(tween(durationMillis = 180, easing = FastOutSlowInEasing)),
            exit = fadeOut(tween(durationMillis = 140, easing = FastOutSlowInEasing)),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.62f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {
                            if (!isSyncing) {
                                focusManager.clearFocus(force = true)
                                keyboardController?.hide()
                                onDismiss()
                            }
                        }
                    )
            )
        }

        AnimatedVisibility(
            visible = isVisible && activeEntry != null,
            enter = fadeIn(tween(durationMillis = 190, easing = FastOutSlowInEasing)) +
                scaleIn(
                    initialScale = 0.94f,
                    animationSpec = tween(durationMillis = 210, easing = FastOutSlowInEasing)
                ),
            exit = fadeOut(tween(durationMillis = 140, easing = FastOutSlowInEasing)) +
                scaleOut(
                    targetScale = 0.95f,
                    animationSpec = tween(durationMillis = 140, easing = FastOutSlowInEasing)
                ),
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxWidth()
                .systemBarsPadding()
                .imePadding()
        ) {
            activeEntry?.let { currentItem ->
                var contentText by rememberSaveable(currentItem.id) { mutableStateOf(currentItem.content) }
                var selectedCategory by rememberSaveable(currentItem.id) {
                    mutableStateOf(QuoteCategories.normalizeOrDefault(currentItem.category))
                }
                var dateMillis by rememberSaveable(currentItem.id) { mutableStateOf(currentItem.dateMillis) }
                var localError by remember(currentItem.id) { mutableStateOf<String?>(null) }
                var showDatePicker by remember(currentItem.id) { mutableStateOf(false) }

                val editLimit = InputValidator.MAX_EDIT_CONTENT_LENGTH
                val isOverEditLimit = contentText.length > editLimit
                val formScrollState = rememberScrollState()

                LaunchedEffect(localError) {
                    if (!localError.isNullOrBlank()) {
                        delay(QKnotesRepository.AUTO_HIDE_ERROR_MS)
                        localError = null
                    }
                }

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 600.dp)
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {}
                        ),
                    shape = RoundedCornerShape(28.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                    border = BorderStroke(1.25.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.8f)),
                    elevation = CardDefaults.cardElevation(defaultElevation = 10.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Edit Quote / Kavithai",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )

                            if (isImeOpen) {
                                FilledTonalIconButton(
                                    onClick = {
                                        focusManager.clearFocus(force = true)
                                        keyboardController?.hide()
                                    },
                                    shape = CircleShape,
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.KeyboardHide,
                                        contentDescription = "Hide Keyboard",
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }

                            FilledTonalIconButton(
                                onClick = {
                                    focusManager.clearFocus(force = true)
                                    keyboardController?.hide()
                                    onDismiss()
                                },
                                enabled = !isSyncing,
                                shape = CircleShape,
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Close",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        Column(
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .fillMaxWidth()
                                .verticalScroll(formScrollState),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            OutlinedTextField(
                                value = contentText,
                                onValueChange = { updated ->
                                    if (updated.length <= editLimit || updated.length < contentText.length) {
                                        contentText = updated
                                        localError = null
                                    }
                                },
                                enabled = !isSyncing,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(
                                        min = if (isImeOpen) 118.dp else 148.dp,
                                        max = if (isImeOpen) 168.dp else 256.dp
                                    ),
                                label = { Text("Quote / Kavithai") },
                                isError = isOverEditLimit,
                                minLines = if (isImeOpen) 4 else 6,
                                maxLines = if (isImeOpen) 6 else 10,
                                shape = RoundedCornerShape(18.dp),
                                supportingText = {
                                    val lenCompact = InputValidator.formatCompactCount(contentText.length)
                                    val maxCompact = InputValidator.formatCompactCount(editLimit)
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = if (isOverEditLimit) "Trim to 1K (1,000) chars to update" else "Max 1K characters in edit",
                                            color = if (isOverEditLimit) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = "$lenCompact / $maxCompact",
                                            color = if (isOverEditLimit) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            )

                            CategoryDropdown(
                                selectedCategory = selectedCategory,
                                onCategorySelected = {
                                    selectedCategory = it
                                    localError = null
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
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp),
                                contentPadding = PaddingValues(vertical = 12.dp)
                            ) {
                                Icon(Icons.Rounded.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Date: ${InputValidator.formatDate(dateMillis)}")
                            }
                        }

                        AnimatedVisibility(
                            visible = isSyncing,
                            enter = fadeIn(),
                            exit = fadeOut()
                        ) {
                            ExpressiveWavyLoadingBar(
                                height = 7.dp,
                                activeColor = MaterialTheme.colorScheme.primary,
                                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
                            )
                        }

                        AnimatedVisibility(
                            visible = !localError.isNullOrBlank(),
                            enter = fadeIn(),
                            exit = fadeOut()
                        ) {
                            Text(
                                text = localError.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = {
                                    focusManager.clearFocus(force = true)
                                    keyboardController?.hide()
                                    onDismiss()
                                },
                                enabled = !isSyncing,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp),
                                shape = RoundedCornerShape(16.dp)
                            ) {
                                Text("Cancel")
                            }

                            ExpressiveLoadingButton(
                                text = "Update",
                                loadingText = "Saving...",
                                icon = Icons.Rounded.Check,
                                isLoading = isSyncing,
                                enabled = isOnline && !isOverEditLimit,
                                onClick = {
                                    focusManager.clearFocus(force = true)
                                    keyboardController?.hide()
                                    val err = InputValidator.validateQuoteInput(
                                        content = contentText,
                                        category = selectedCategory,
                                        dateMillis = dateMillis,
                                        maxContentLength = editLimit
                                    )
                                    if (err != null) {
                                        localError = err
                                        return@ExpressiveLoadingButton
                                    }
                                    onSave(currentItem, contentText, selectedCategory, dateMillis) { saveErr ->
                                        localError = saveErr
                                    }
                                },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(16.dp)
                            )
                        }
                    }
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
                                Text("Select")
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
        }
    }
}
