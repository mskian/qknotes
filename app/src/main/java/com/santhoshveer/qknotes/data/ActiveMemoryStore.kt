package com.santhoshveer.qknotes.data

import com.santhoshveer.qknotes.model.QuoteCategories
import com.santhoshveer.qknotes.model.QuoteEntry
import com.santhoshveer.qknotes.util.InputValidator
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.locks.ReentrantReadWriteLock
import kotlin.concurrent.read
import kotlin.concurrent.write

class ActiveMemoryStore {

    private val rwLock = ReentrantReadWriteLock()
    private val entriesByFile = LinkedHashMap<String, QuoteEntry>()

    private val _entries = MutableStateFlow<List<QuoteEntry>>(emptyList())
    val entries: StateFlow<List<QuoteEntry>> = _entries.asStateFlow()

    fun snapshotByFileName(): Map<String, QuoteEntry> = rwLock.read {
        if (entriesByFile.isEmpty()) emptyMap() else HashMap(entriesByFile)
    }

    fun currentCount(): Int = rwLock.read { entriesByFile.size }

    fun replaceAll(rawEntries: List<QuoteEntry>): List<QuoteEntry> = rwLock.write {
        entriesByFile.clear()
        val validated = rawEntries
            .asSequence()
            .mapNotNull(::validateAndNormalizeEntry)
            .distinctBy { it.fileName }
            .sortedWith(ENTRY_COMPARATOR)
            .take(MAX_ENTRIES)
            .toList()

        val bounded = enforceCharacterBudget(validated)
        for (item in bounded) {
            entriesByFile[item.fileName] = item
        }
        publishLocked(bounded)
    }

    fun upsert(rawEntry: QuoteEntry): List<QuoteEntry> = rwLock.write {
        val valid = validateAndNormalizeEntry(rawEntry) ?: return@write _entries.value
        entriesByFile[valid.fileName] = valid
        val sorted = entriesByFile.values
            .sortedWith(ENTRY_COMPARATOR)
            .take(MAX_ENTRIES)
        val bounded = enforceCharacterBudget(sorted)
        entriesByFile.clear()
        for (item in bounded) {
            entriesByFile[item.fileName] = item
        }
        publishLocked(bounded)
    }

    fun removeByFileName(fileName: String): List<QuoteEntry> = rwLock.write {
        if (!InputValidator.isSafeRemoteJsonFileName(fileName)) {
            return@write _entries.value
        }
        if (entriesByFile.remove(fileName) == null) {
            return@write _entries.value
        }
        val sorted = entriesByFile.values.sortedWith(ENTRY_COMPARATOR)
        publishLocked(sorted)
    }

    fun clear() = rwLock.write {
        entriesByFile.clear()
        _entries.value = emptyList()
    }

    private fun publishLocked(sortedList: List<QuoteEntry>): List<QuoteEntry> {
        val immutableCopy = if (sortedList.isEmpty()) emptyList() else ArrayList(sortedList)
        _entries.value = immutableCopy
        return immutableCopy
    }

    private fun enforceCharacterBudget(sortedEntries: List<QuoteEntry>): List<QuoteEntry> {
        var totalChars = 0
        val accepted = ArrayList<QuoteEntry>(sortedEntries.size)
        for (entry in sortedEntries) {
            val weight = entry.content.length + entry.category.length + entry.fileName.length
            if (accepted.isNotEmpty() && totalChars + weight > MAX_TOTAL_CHARS) {
                break
            }
            accepted.add(entry)
            totalChars += weight
        }
        return accepted
    }

    private fun validateAndNormalizeEntry(entry: QuoteEntry): QuoteEntry? {
        val fileName = entry.fileName.trim()
        if (!InputValidator.isSafeRemoteJsonFileName(fileName)) return null
        if (InputValidator.containsUnsafeMarkup(entry.content)) return null

        val cleanContent = InputValidator.sanitizeMultiLine(entry.content, InputValidator.MAX_CONTENT_LENGTH)
        if (cleanContent.isEmpty()) return null

        val fallbackId = fileName.removeSuffix(".json")
        val cleanId = InputValidator.sanitizeId(entry.id, fallbackId)
        val cleanCategory = QuoteCategories.normalizeOrDefault(entry.category)

        val now = System.currentTimeMillis()
        val createdAt = entry.createdAtMillis.takeIf { it > 0L } ?: now
        val updatedAt = entry.updatedAtMillis.takeIf { it >= createdAt } ?: createdAt
        val dateMillis = entry.dateMillis.takeIf { it > 0L } ?: InputValidator.todayUtcMidnightMillis()
        val cleanEtag = entry.remoteEtag
            .filter { !it.isISOControl() }
            .trim()
            .take(MAX_ETAG_LENGTH)

        return QuoteEntry(
            id = cleanId,
            fileName = fileName,
            content = cleanContent,
            category = cleanCategory,
            dateMillis = dateMillis,
            createdAtMillis = createdAt,
            updatedAtMillis = updatedAt,
            remoteEtag = cleanEtag
        )
    }

    companion object {
        const val MAX_ENTRIES = 500
        const val MAX_TOTAL_CHARS = 1_500_000
        private const val MAX_ETAG_LENGTH = 128

        private val ENTRY_COMPARATOR = compareByDescending<QuoteEntry> { it.dateMillis }
            .thenByDescending { it.createdAtMillis }
            .thenByDescending { it.fileName }
    }
}
