package com.santhoshveer.qknotes.model

import androidx.compose.runtime.Immutable

enum class ThemeMode(val key: String, val label: String) {
    SYSTEM("system", "System"),
    LIGHT("light", "Light"),
    DARK("dark", "Dark"),
    AMOLED("amoled", "AMOLED");

    companion object {
        fun fromKey(raw: String?): ThemeMode =
            entries.firstOrNull { it.key.equals(raw, ignoreCase = true) } ?: SYSTEM
    }
}

enum class ConnectionState {
    NOT_CONFIGURED,
    CONFIGURED_UNVERIFIED,
    CONNECTING,
    CONNECTED,
    OFFLINE,
    ERROR
}

object QuoteCategories {
    val ALL_CATEGORIES = listOf(
        "Life",
        "Motivation",
        "Love",
        "Kadhal",
        "Attitude",
        "Sad",
        "Funny",
        "Reality",
        "Thathuvam",
        "Wishes",
        "Spiritual",
        "Personal",
        "Nature",
        "Philosophy",
        "Rain",
        "Goals",
        "Inspirational"
    )

    fun normalizeOrNull(raw: String?): String? {
        val cleaned = raw?.trim().orEmpty()
        if (cleaned.isEmpty()) return null
        return ALL_CATEGORIES.firstOrNull { it.equals(cleaned, ignoreCase = true) }
    }

    fun normalizeOrDefault(raw: String?): String =
        normalizeOrNull(raw) ?: ALL_CATEGORIES.first()
}

@Immutable
data class QuoteEntry(
    val id: String,
    val fileName: String,
    val content: String,
    val category: String,
    val dateMillis: Long,
    val createdAtMillis: Long,
    val updatedAtMillis: Long,
    val remoteEtag: String = ""
)

@Immutable
data class NextcloudConfig(
    val serverUrl: String,
    val username: String,
    val apiToken: String,
    val folderName: String = "QKnotes"
)

@Immutable
data class ConnectionStatus(
    val state: ConnectionState = ConnectionState.NOT_CONFIGURED,
    val isConfigured: Boolean = false,
    val isVerified: Boolean = false,
    val resolvedFolderUrl: String = "",
    val username: String = "",
    val statusDetail: String = "Not connected • Setup Nextcloud",
    val lastSyncedAtMillis: Long = 0L
)
