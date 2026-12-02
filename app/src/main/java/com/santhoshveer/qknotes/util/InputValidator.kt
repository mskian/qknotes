package com.santhoshveer.qknotes.util

import com.santhoshveer.qknotes.model.NextcloudConfig
import com.santhoshveer.qknotes.model.QuoteCategories
import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

object InputValidator {
    const val MAX_CONTENT_LENGTH = 4000
    const val MAX_COMPOSE_CONTENT_LENGTH = 1000
    const val MAX_EDIT_CONTENT_LENGTH = MAX_COMPOSE_CONTENT_LENGTH
    const val LIST_PREVIEW_CHAR_LIMIT = 140
    const val MAX_CATEGORY_LENGTH = 32
    const val MAX_URL_LENGTH = 512
    const val MAX_USERNAME_LENGTH = 128
    const val MAX_TOKEN_LENGTH = 256
    const val FOLDER_NAME = "QKnotes"

    private val HTML_COMMENT_REGEX = Regex("""<!--.*?-->""", setOf(RegexOption.DOT_MATCHES_ALL))
    private val SCRIPT_BLOCK_REGEX =
        Regex("""(?is)<(script|style|iframe|object|embed|svg|math|form|template|noscript)[^>]*>.*?</\1>""")
    private val HTML_TAG_REGEX = Regex("""</?[a-zA-Z][^>]*>""")
    private val DANGEROUS_SCHEME_REGEX =
        Regex("""(?i)\b(javascript|vbscript|file|blob|data\s*:\s*text/(html|javascript)|data\s*:\s*application/javascript)\s*:""")
    private val INLINE_EVENT_REGEX = Regex("""(?i)\bon[a-z]{2,24}\s*=""")
    private val CSS_EXPRESSION_REGEX = Regex("""(?i)expression\s*\(""")
    private val HTML_ENTITY_HEX_REGEX = Regex("""(?i)&#x?[0-9a-f]{1,8};?""")
    private val NAMED_ANGLE_ENTITY_REGEX = Regex("""(?i)&(lt|gt|quot|apos);""")
    private val UNSAFE_PROBE_REGEX = Regex(
        """(?is)(<\s*/?\s*(script|iframe|svg|object|embed|style|img|body|form)|\b(javascript|vbscript)\s*:|\bon[a-z]{2,20}\s*=|&#x?3c;?)"""
    )
    private val SAFE_JSON_FILE_REGEX = Regex("^[a-zA-Z0-9._-]{1,120}\\.json$")
    private val SAFE_ID_REGEX = Regex("^[a-zA-Z0-9_-]{4,80}$")

    fun containsUnsafeMarkup(raw: String): Boolean {
        if (raw.isEmpty()) return false
        return UNSAFE_PROBE_REGEX.containsMatchIn(raw) || raw.contains('\u0000')
    }

    private fun stripUnsafeMarkupAndBidi(raw: String): String {
        var text = raw.replace("\u0000", "")
        repeat(2) {
            text = HTML_COMMENT_REGEX.replace(text, "")
            text = SCRIPT_BLOCK_REGEX.replace(text, "")
            text = HTML_TAG_REGEX.replace(text, "")
            text = DANGEROUS_SCHEME_REGEX.replace(text, "")
            text = INLINE_EVENT_REGEX.replace(text, "")
            text = CSS_EXPRESSION_REGEX.replace(text, "")
            text = HTML_ENTITY_HEX_REGEX.replace(text, "")
            text = NAMED_ANGLE_ENTITY_REGEX.replace(text, "")
        }
        return buildString(text.length) {
            for (ch in text) {
                val code = ch.code
                val isBidiOrZeroWidth = (code in 0x200B..0x200F) ||
                    (code in 0x202A..0x202E) ||
                    (code in 0x2060..0x206F) ||
                    code == 0xFEFF
                val isC1Control = code in 0x007F..0x009F
                if (!isBidiOrZeroWidth && !isC1Control && ch != '<' && ch != '>') {
                    append(ch)
                }
            }
        }
    }

    fun sanitizeSingleLine(raw: String, maxLen: Int): String {
        val safe = stripUnsafeMarkupAndBidi(raw)
        val cleaned = buildString(safe.length.coerceAtMost(maxLen)) {
            var prevSpace = false
            for (ch in safe) {
                if (ch.isISOControl() || ch.isWhitespace()) {
                    if (!prevSpace && isNotEmpty()) {
                        append(' ')
                        prevSpace = true
                    }
                } else {
                    append(ch)
                    prevSpace = false
                }
                if (length >= maxLen) break
            }
        }
        return cleaned.trim()
    }

    fun sanitizeMultiLine(raw: String, maxLen: Int): String {
        val normalized = stripUnsafeMarkupAndBidi(
            raw.replace("\r\n", "\n").replace("\r", "\n")
        )
        val cleaned = buildString(normalized.length.coerceAtMost(maxLen)) {
            var consecutiveNewlines = 0
            for (ch in normalized) {
                if (ch == '\n') {
                    if (consecutiveNewlines < 3 && isNotEmpty()) {
                        append('\n')
                        consecutiveNewlines++
                    }
                } else if (!ch.isISOControl()) {
                    append(ch)
                    consecutiveNewlines = 0
                }
                if (length >= maxLen) break
            }
        }
        return cleaned.trim()
    }

    fun validateQuoteInput(
        content: String,
        category: String,
        dateMillis: Long?,
        maxContentLength: Int = MAX_COMPOSE_CONTENT_LENGTH
    ): String? {
        if (containsUnsafeMarkup(content) || containsUnsafeMarkup(category)) {
            return "HTML tags, scripts, or unsafe links are not allowed. Use plain text only."
        }

        val probeClean = sanitizeMultiLine(content, maxContentLength + 1)
        if (probeClean.isEmpty()) {
            return "Please write your quote or kavithai before saving."
        }
        if (probeClean.length > maxContentLength) {
            val limitCompact = formatCompactCount(maxContentLength)
            return "Text must be $limitCompact ($maxContentLength) characters or fewer."
        }
        val normalizedCat = QuoteCategories.normalizeOrNull(category)
            ?: return "Please select a valid category from the dropdown list."
        if (normalizedCat.isEmpty()) {
            return "Please select a category."
        }
        if (dateMillis == null || dateMillis <= 0L) {
            return "Please select a valid date."
        }
        return null
    }

    fun buildCardPreview(rawContent: String): Pair<String, Boolean> {
        val text = rawContent.trim()
        if (text.isEmpty()) return "" to false
        if (text.length <= LIST_PREVIEW_CHAR_LIMIT) {
            return text to false
        }

        var cutIndex = LIST_PREVIEW_CHAR_LIMIT.coerceAtMost(text.length)

        while (cutIndex > 0 && cutIndex < text.length) {
            val nextChar = text[cutIndex]
            val nextType = Character.getType(nextChar)
            val isCombiningMark = nextType == Character.NON_SPACING_MARK.toInt() ||
                nextType == Character.COMBINING_SPACING_MARK.toInt() ||
                nextType == Character.ENCLOSING_MARK.toInt()
            if (Character.isLowSurrogate(nextChar) || isCombiningMark) {
                cutIndex--
            } else {
                break
            }
        }

        val rawSlice = text.substring(0, cutIndex)
        val lastBreak = rawSlice.lastIndexOfAny(charArrayOf(' ', '\n', '\t', ',', '.', ';', '!', '?'))
        var candidate = if (lastBreak >= LIST_PREVIEW_CHAR_LIMIT / 2) {
            rawSlice.substring(0, lastBreak)
        } else {
            rawSlice
        }.trimEnd('.', ',', ';', ':', '-', ' ', '\t', '\n')

        if (candidate.isEmpty()) {
            candidate = rawSlice.trimEnd()
        }
        return "$candidate..." to true
    }

    fun formatCompactCount(rawCount: Long): String {
        val count = rawCount.coerceAtLeast(0L)
        if (count < 1_000L) return count.toString()
        val units = arrayOf("K", "M", "B", "T")
        var scaled = count.toDouble()
        var unitIdx = -1
        while (scaled >= 1_000.0 && unitIdx < units.lastIndex) {
            scaled /= 1_000.0
            unitIdx++
        }
        if (scaled >= 999.95 && unitIdx < units.lastIndex) {
            scaled /= 1_000.0
            unitIdx++
        }
        val suffix = units[unitIdx]
        return if (scaled >= 10.0) {
            String.format(Locale.US, "%.0f%s", scaled, suffix)
        } else {
            val formatted = String.format(Locale.US, "%.1f", scaled).removeSuffix(".0")
            "$formatted$suffix"
        }
    }

    fun formatCompactCount(rawCount: Int): String = formatCompactCount(rawCount.toLong())

    fun isSafeRemoteJsonFileName(fileName: String): Boolean {
        if (fileName.isBlank() || fileName.contains("..") || fileName.contains('/') || fileName.contains('\\')) {
            return false
        }
        return SAFE_JSON_FILE_REGEX.matches(fileName)
    }

    fun sanitizeId(rawId: String, fallback: String): String {
        val trimmed = rawId.trim()
        return if (SAFE_ID_REGEX.matches(trimmed)) trimmed else fallback
    }

    fun encodePathSegment(segment: String): String =
        URLEncoder.encode(segment, StandardCharsets.UTF_8.name()).replace("+", "%20")

    fun decodePathSegment(encoded: String): String =
        runCatching { URLDecoder.decode(encoded, StandardCharsets.UTF_8.name()) }.getOrDefault(encoded)

    data class ResolvedWebDavEndpoints(
        val userRootUrl: String,
        val folderUrl: String,
        val resolvedUsername: String
    )

    fun validateAndResolveNextcloud(
        rawUrl: String,
        rawUsername: String,
        rawToken: String
    ): Result<Pair<NextcloudConfig, ResolvedWebDavEndpoints>> {
        val urlInput = rawUrl.trim()
        val userInput = rawUsername.trim()
        val tokenInput = rawToken.trim()

        if (urlInput.isEmpty()) {
            return Result.failure(IllegalArgumentException("Please enter your Nextcloud server or WebDAV URL."))
        }
        if (urlInput.length > MAX_URL_LENGTH) {
            return Result.failure(IllegalArgumentException("Server URL is too long (max $MAX_URL_LENGTH characters)."))
        }
        if (urlInput.any { it.isISOControl() || it.isWhitespace() }) {
            return Result.failure(IllegalArgumentException("Server URL must not contain spaces or control characters."))
        }
        if (!urlInput.startsWith("https://", ignoreCase = true)) {
            return Result.failure(IllegalArgumentException("Only secure HTTPS (https://) Nextcloud URLs are allowed."))
        }

        val uri = runCatching { URI(urlInput) }.getOrElse {
            return Result.failure(IllegalArgumentException("Please enter a valid HTTPS Nextcloud URL."))
        }
        if (!uri.scheme.equals("https", ignoreCase = true)) {
            return Result.failure(IllegalArgumentException("Only HTTPS connections are permitted."))
        }
        val host = uri.host?.trim().orEmpty()
        if (host.isEmpty() || !host.contains('.')) {
            return Result.failure(IllegalArgumentException("Please enter a valid Nextcloud domain name."))
        }
        if (!uri.userInfo.isNullOrEmpty()) {
            return Result.failure(IllegalArgumentException("Do not embed username or password inside the URL."))
        }
        if (!uri.query.isNullOrEmpty() || !uri.fragment.isNullOrEmpty()) {
            return Result.failure(IllegalArgumentException("Remove query parameters or fragments from the Nextcloud URL."))
        }

        if (tokenInput.isEmpty()) {
            return Result.failure(IllegalArgumentException("Please enter your Nextcloud App Password or API Token."))
        }
        if (tokenInput.length > MAX_TOKEN_LENGTH || tokenInput.any { it == '\r' || it == '\n' || it == '\u0000' }) {
            return Result.failure(IllegalArgumentException("Invalid App Password / API Token format."))
        }

        val portPart = if (uri.port != -1) ":${uri.port}" else ""
        val origin = "https://${host.lowercase(Locale.US)}$portPart"
        val cleanPath = (uri.rawPath ?: "").trimEnd('/')

        val davFilesMarker = "/remote.php/dav/files/"
        val legacyWebDavMarker = "/remote.php/webdav"

        val davIndex = cleanPath.indexOf(davFilesMarker, ignoreCase = true)
        val legacyIndex = cleanPath.indexOf(legacyWebDavMarker, ignoreCase = true)

        val resolvedUsername: String
        val userRootUrl: String

        if (davIndex >= 0) {
            val prefix = cleanPath.substring(0, davIndex)
            val afterMarker = cleanPath.substring(davIndex + davFilesMarker.length)
            val pathUserEncoded = afterMarker.substringBefore('/').trim()
            val decodedPathUser = decodePathSegment(pathUserEncoded)
            resolvedUsername = userInput.ifEmpty { decodedPathUser }
            if (resolvedUsername.isEmpty()) {
                return Result.failure(IllegalArgumentException("Please enter your Nextcloud username."))
            }
            if (resolvedUsername.length > MAX_USERNAME_LENGTH ||
                resolvedUsername.any { it.isISOControl() || it == '/' || it == '\\' || it == ':' }
            ) {
                return Result.failure(IllegalArgumentException("Nextcloud username contains invalid characters."))
            }
            userRootUrl = "$origin$prefix$davFilesMarker${encodePathSegment(resolvedUsername)}/"
        } else if (legacyIndex >= 0) {
            if (userInput.isEmpty()) {
                return Result.failure(IllegalArgumentException("Please enter your Nextcloud username."))
            }
            if (userInput.length > MAX_USERNAME_LENGTH ||
                userInput.any { it.isISOControl() || it == '/' || it == '\\' || it == ':' }
            ) {
                return Result.failure(IllegalArgumentException("Nextcloud username contains invalid characters."))
            }
            resolvedUsername = userInput
            val prefix = cleanPath.substring(0, legacyIndex)
            userRootUrl = "$origin$prefix$legacyWebDavMarker/"
        } else {
            if (userInput.isEmpty()) {
                return Result.failure(IllegalArgumentException("Please enter your Nextcloud username."))
            }
            if (userInput.length > MAX_USERNAME_LENGTH ||
                userInput.any { it.isISOControl() || it == '/' || it == '\\' || it == ':' }
            ) {
                return Result.failure(IllegalArgumentException("Nextcloud username contains invalid characters."))
            }
            resolvedUsername = userInput
            userRootUrl = "$origin$cleanPath$davFilesMarker${encodePathSegment(resolvedUsername)}/"
        }

        val folderUrl = "${userRootUrl}${encodePathSegment(FOLDER_NAME)}/"
        val normalizedServerUrl = "$origin$cleanPath"

        val config = NextcloudConfig(
            serverUrl = normalizedServerUrl,
            username = resolvedUsername,
            apiToken = tokenInput,
            folderName = FOLDER_NAME
        )
        val endpoints = ResolvedWebDavEndpoints(
            userRootUrl = userRootUrl,
            folderUrl = folderUrl,
            resolvedUsername = resolvedUsername
        )
        return Result.success(config to endpoints)
    }

    fun todayUtcMidnightMillis(): Long {
        val local = Calendar.getInstance()
        val utc = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(Calendar.YEAR, local.get(Calendar.YEAR))
            set(Calendar.MONTH, local.get(Calendar.MONTH))
            set(Calendar.DAY_OF_MONTH, local.get(Calendar.DAY_OF_MONTH))
        }
        return utc.timeInMillis
    }

    fun formatDate(dateMillis: Long): String {
        if (dateMillis <= 0L) return "Not set"
        val fmt = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())
        fmt.timeZone = TimeZone.getTimeZone("UTC")
        return fmt.format(Date(dateMillis))
    }

    fun formatRelativeSync(timestampMillis: Long): String {
        if (timestampMillis <= 0L) return "Not synced yet"
        val fmt = SimpleDateFormat("hh:mm a, dd MMM", Locale.getDefault())
        return fmt.format(Date(timestampMillis))
    }
}
