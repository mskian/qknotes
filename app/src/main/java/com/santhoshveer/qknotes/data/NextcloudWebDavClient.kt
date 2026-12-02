package com.santhoshveer.qknotes.data

import android.util.Base64
import android.util.Xml
import com.santhoshveer.qknotes.model.NextcloudConfig
import com.santhoshveer.qknotes.model.QuoteCategories
import com.santhoshveer.qknotes.model.QuoteEntry
import com.santhoshveer.qknotes.util.InputValidator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import java.io.ByteArrayInputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException
import java.nio.charset.StandardCharsets
import java.util.zip.GZIPInputStream
import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.SSLException

class NextcloudWebDavClient {

    private data class RemoteFileDescriptor(
        val fileName: String,
        val etag: String,
        val contentLength: Long
    )

    suspend fun verifyAndEnsureFolder(config: NextcloudConfig): Result<InputValidator.ResolvedWebDavEndpoints> =
        withContext(Dispatchers.IO) {
            runCatching {
                val (validatedConfig, endpoints) = InputValidator.validateAndResolveNextcloud(
                    rawUrl = config.serverUrl,
                    rawUsername = config.username,
                    rawToken = config.apiToken
                ).getOrThrow()

                val authHeader = buildBasicAuthHeader(validatedConfig.username, validatedConfig.apiToken)

                val rootResp = executeWithTransientBackoff {
                    executeWebDavRequest(
                        urlString = endpoints.userRootUrl,
                        method = "PROPFIND",
                        authHeader = authHeader,
                        headers = mapOf(
                            "Depth" to "0",
                            "Content-Type" to "application/xml; charset=utf-8"
                        ),
                        bodyBytes = PROPFIND_MINIMAL_XML.toByteArray(StandardCharsets.UTF_8)
                    )
                }
                validateHttpSuccessOrThrow(rootResp.code, rootResp.body, context = "Nextcloud authentication")

                ensureFolderInternal(endpoints.folderUrl, authHeader)
                endpoints
            }.recoverCatching { throwable ->
                throw IllegalStateException(mapFriendlyNetworkError(throwable), throwable)
            }
        }

    suspend fun fetchAllEntries(
        config: NextcloudConfig,
        inMemorySnapshot: Map<String, QuoteEntry> = emptyMap()
    ): Result<Pair<InputValidator.ResolvedWebDavEndpoints, List<QuoteEntry>>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val (validatedConfig, endpoints) = InputValidator.validateAndResolveNextcloud(
                    rawUrl = config.serverUrl,
                    rawUsername = config.username,
                    rawToken = config.apiToken
                ).getOrThrow()

                val authHeader = buildBasicAuthHeader(validatedConfig.username, validatedConfig.apiToken)

                var listResp = executeWithTransientBackoff {
                    executeWebDavRequest(
                        urlString = endpoints.folderUrl,
                        method = "PROPFIND",
                        authHeader = authHeader,
                        headers = mapOf(
                            "Depth" to "1",
                            "Content-Type" to "application/xml; charset=utf-8"
                        ),
                        bodyBytes = PROPFIND_LIST_XML.toByteArray(StandardCharsets.UTF_8)
                    )
                }

                if (listResp.code == 404) {
                    ensureFolderInternal(endpoints.folderUrl, authHeader)
                    return@runCatching endpoints to emptyList()
                }
                validateHttpSuccessOrThrow(listResp.code, listResp.body, context = "Listing QKnotes folder")

                val remoteFiles = parseRemoteFilesFromMultiStatus(listResp.body)
                    .distinctBy { it.fileName }
                    .filter { it.contentLength <= 0L || it.contentLength <= MAX_SINGLE_FILE_BYTES }
                    .sortedByDescending { it.fileName }
                    .take(MAX_REMOTE_FILES)

                if (remoteFiles.isEmpty()) {
                    return@runCatching endpoints to emptyList()
                }

                val unchangedEntries = mutableListOf<QuoteEntry>()
                val toDownload = mutableListOf<RemoteFileDescriptor>()

                for (descriptor in remoteFiles) {
                    val existing = inMemorySnapshot[descriptor.fileName]
                    if (existing != null &&
                        descriptor.etag.isNotBlank() &&
                        existing.remoteEtag == descriptor.etag
                    ) {
                        unchangedEntries.add(existing)
                    } else {
                        toDownload.add(descriptor)
                    }
                }

                val shouldPaceRequests = toDownload.size > PACING_THRESHOLD_FILES
                val semaphore = Semaphore(MAX_CONCURRENT_GETS)
                val fetchedEntries = if (toDownload.isEmpty()) {
                    emptyList()
                } else {
                    coroutineScope {
                        toDownload.mapIndexed { idx, descriptor ->
                            async {
                                semaphore.withPermit {
                                    if (shouldPaceRequests && idx > 0) {
                                        delay(INTER_REQUEST_PACING_MS)
                                    }
                                    fetchSingleEntryOrNull(
                                        folderUrl = endpoints.folderUrl,
                                        descriptor = descriptor,
                                        authHeader = authHeader
                                    )
                                }
                            }
                        }.awaitAll().filterNotNull()
                    }
                }

                val merged = (unchangedEntries + fetchedEntries)
                    .distinctBy { it.fileName }
                    .sortedWith(
                        compareByDescending<QuoteEntry> { it.dateMillis }
                            .thenByDescending { it.createdAtMillis }
                    )
                endpoints to merged
            }.recoverCatching { throwable ->
                throw IllegalStateException(mapFriendlyNetworkError(throwable), throwable)
            }
        }

    suspend fun upsertEntry(config: NextcloudConfig, entry: QuoteEntry): Result<QuoteEntry> =
        withContext(Dispatchers.IO) {
            runCatching {
                require(InputValidator.isSafeRemoteJsonFileName(entry.fileName)) {
                    "Unsafe target file name."
                }
                val (validatedConfig, endpoints) = InputValidator.validateAndResolveNextcloud(
                    rawUrl = config.serverUrl,
                    rawUsername = config.username,
                    rawToken = config.apiToken
                ).getOrThrow()

                val authHeader = buildBasicAuthHeader(validatedConfig.username, validatedConfig.apiToken)
                val payloadJson = JSONObject().apply {
                    put("id", entry.id)
                    put("content", entry.content)
                    put("category", entry.category)
                    put("dateMillis", entry.dateMillis)
                    put("createdAtMillis", entry.createdAtMillis)
                    put("updatedAtMillis", entry.updatedAtMillis)
                }.toString(2)
                val bodyBytes = payloadJson.toByteArray(StandardCharsets.UTF_8)
                val targetUrl = "${endpoints.folderUrl}${InputValidator.encodePathSegment(entry.fileName)}"

                val baseHeaders = mapOf(
                    "Content-Type" to "application/json; charset=utf-8",
                    "X-Expected-Entity-Length" to bodyBytes.size.toString()
                )

                var putResp = executeMutatingWithRecovery(
                    urlString = targetUrl,
                    method = "PUT",
                    authHeader = authHeader,
                    baseHeaders = baseHeaders,
                    bodyBytes = bodyBytes
                )

                if (putResp.code == 404 || putResp.code == 409) {
                    ensureFolderInternal(endpoints.folderUrl, authHeader)
                    putResp = executeMutatingWithRecovery(
                        urlString = targetUrl,
                        method = "PUT",
                        authHeader = authHeader,
                        baseHeaders = baseHeaders,
                        bodyBytes = bodyBytes
                    )
                }

                if (putResp.code !in setOf(200, 201, 204)) {
                    validateHttpSuccessOrThrow(putResp.code, putResp.body, context = "Saving quote to Nextcloud")
                }
                entry.copy(remoteEtag = putResp.etag.ifBlank { entry.remoteEtag })
            }.recoverCatching { throwable ->
                throw IllegalStateException(mapFriendlyNetworkError(throwable), throwable)
            }
        }

    suspend fun deleteEntry(config: NextcloudConfig, fileName: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                require(InputValidator.isSafeRemoteJsonFileName(fileName)) {
                    "Invalid file reference."
                }
                val (validatedConfig, endpoints) = InputValidator.validateAndResolveNextcloud(
                    rawUrl = config.serverUrl,
                    rawUsername = config.username,
                    rawToken = config.apiToken
                ).getOrThrow()

                val authHeader = buildBasicAuthHeader(validatedConfig.username, validatedConfig.apiToken)
                val targetUrl = "${endpoints.folderUrl}${InputValidator.encodePathSegment(fileName)}"

                val delResp = executeMutatingWithRecovery(
                    urlString = targetUrl,
                    method = "DELETE",
                    authHeader = authHeader,
                    baseHeaders = emptyMap(),
                    bodyBytes = null
                )

                if (delResp.code !in setOf(200, 204, 404)) {
                    validateHttpSuccessOrThrow(delResp.code, delResp.body, context = "Deleting quote from Nextcloud")
                }
            }.recoverCatching { throwable ->
                throw IllegalStateException(mapFriendlyNetworkError(throwable), throwable)
            }
        }

    private suspend fun executeWithTransientBackoff(
        block: () -> RawWebDavResponse
    ): RawWebDavResponse {
        val first = block()
        if (first.code != 429 && first.code != 503) return first
        val waitMs = first.retryAfterMs.coerceIn(700L, MAX_RETRY_AFTER_MS)
        delay(waitMs)
        return block()
    }

    private suspend fun executeMutatingWithRecovery(
        urlString: String,
        method: String,
        authHeader: String,
        baseHeaders: Map<String, String>,
        bodyBytes: ByteArray?
    ): RawWebDavResponse {
        val ownerHeaders = baseHeaders + ("X-User-Lock" to "1")
        var resp = executeWithTransientBackoff {
            executeWebDavRequest(
                urlString = urlString,
                method = method,
                authHeader = authHeader,
                headers = ownerHeaders,
                bodyBytes = bodyBytes
            )
        }
        if (resp.code != 423) return resp

        delay(650L)
        resp = executeWebDavRequest(
            urlString = urlString,
            method = method,
            authHeader = authHeader,
            headers = ownerHeaders,
            bodyBytes = bodyBytes
        )
        if (resp.code != 423) return resp

        val discoveredToken = attemptUnlockResource(urlString, authHeader)
        delay(750L)
        val retryHeaders = buildMap {
            putAll(ownerHeaders)
            if (!discoveredToken.isNullOrBlank()) {
                put("If", "(<$discoveredToken>)")
                put("Lock-Token", "<$discoveredToken>")
            }
        }
        resp = executeWebDavRequest(
            urlString = urlString,
            method = method,
            authHeader = authHeader,
            headers = retryHeaders,
            bodyBytes = bodyBytes
        )
        if (resp.code != 423) return resp

        delay(1_200L)
        return executeWebDavRequest(
            urlString = urlString,
            method = method,
            authHeader = authHeader,
            headers = retryHeaders,
            bodyBytes = bodyBytes
        )
    }

    private fun attemptUnlockResource(targetUrl: String, authHeader: String): String? {
        var lockToken: String? = null
        runCatching {
            val propResp = executeWebDavRequest(
                urlString = targetUrl,
                method = "PROPFIND",
                authHeader = authHeader,
                headers = mapOf(
                    "Depth" to "0",
                    "Content-Type" to "application/xml; charset=utf-8"
                ),
                bodyBytes = PROPFIND_LOCK_XML.toByteArray(StandardCharsets.UTF_8)
            )
            if (propResp.code in 200..299 && propResp.body.isNotBlank()) {
                lockToken = extractLockTokenFromXml(propResp.body)
            }
        }

        for (lockType in listOf("0", "1")) {
            runCatching {
                executeWebDavRequest(
                    urlString = targetUrl,
                    method = "UNLOCK",
                    authHeader = authHeader,
                    headers = mapOf(
                        "X-User-Lock" to "1",
                        "X-User-Lock-Type" to lockType
                    )
                )
            }
        }

        if (!lockToken.isNullOrBlank()) {
            runCatching {
                executeWebDavRequest(
                    urlString = targetUrl,
                    method = "UNLOCK",
                    authHeader = authHeader,
                    headers = mapOf("Lock-Token" to "<$lockToken>")
                )
            }
        }

        return lockToken
    }

    private fun extractLockTokenFromXml(xmlBody: String): String? {
        return runCatching {
            val parser = Xml.newPullParser().apply {
                setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, true)
                setInput(ByteArrayInputStream(xmlBody.toByteArray(StandardCharsets.UTF_8)), "UTF-8")
            }
            var eventType = parser.eventType
            var insideLockToken = false
            var insideTokenHref = false
            var insideNcLockToken = false
            while (eventType != XmlPullParser.END_DOCUMENT) {
                when (eventType) {
                    XmlPullParser.START_TAG -> {
                        val name = parser.name.orEmpty()
                        when {
                            name.equals("locktoken", ignoreCase = true) -> insideLockToken = true
                            name.equals("href", ignoreCase = true) && insideLockToken -> insideTokenHref = true
                            name.equals("lock-token", ignoreCase = true) -> insideNcLockToken = true
                        }
                    }
                    XmlPullParser.TEXT -> {
                        if (insideTokenHref || insideNcLockToken) {
                            val token = parser.text?.trim().orEmpty()
                            if (token.isNotEmpty()) return@runCatching token
                        }
                    }
                    XmlPullParser.END_TAG -> {
                        val name = parser.name.orEmpty()
                        when {
                            name.equals("href", ignoreCase = true) -> insideTokenHref = false
                            name.equals("locktoken", ignoreCase = true) -> insideLockToken = false
                            name.equals("lock-token", ignoreCase = true) -> insideNcLockToken = false
                        }
                    }
                }
                eventType = parser.next()
            }
            null
        }.getOrNull()
    }

    private fun extractSabreErrorMessage(xmlBody: String): String? {
        if (xmlBody.isBlank() || !xmlBody.contains('<')) return null
        return runCatching {
            val parser = Xml.newPullParser().apply {
                setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, true)
                setInput(ByteArrayInputStream(xmlBody.toByteArray(StandardCharsets.UTF_8)), "UTF-8")
            }
            var eventType = parser.eventType
            var insideMessage = false
            while (eventType != XmlPullParser.END_DOCUMENT) {
                when (eventType) {
                    XmlPullParser.START_TAG -> {
                        if (parser.name.equals("message", ignoreCase = true)) {
                            insideMessage = true
                        }
                    }
                    XmlPullParser.TEXT -> {
                        if (insideMessage) {
                            val clean = InputValidator.sanitizeSingleLine(parser.text.orEmpty(), 160)
                            if (clean.isNotEmpty()) return@runCatching clean
                        }
                    }
                    XmlPullParser.END_TAG -> {
                        if (parser.name.equals("message", ignoreCase = true)) {
                            insideMessage = false
                        }
                    }
                }
                eventType = parser.next()
            }
            null
        }.getOrNull()
    }

    private fun ensureFolderInternal(folderUrl: String, authHeader: String) {
        val checkResp = executeWebDavRequest(
            urlString = folderUrl,
            method = "PROPFIND",
            authHeader = authHeader,
            headers = mapOf(
                "Depth" to "0",
                "Content-Type" to "application/xml; charset=utf-8"
            ),
            bodyBytes = PROPFIND_MINIMAL_XML.toByteArray(StandardCharsets.UTF_8)
        )
        if (checkResp.code == 404) {
            val mkcolResp = executeWebDavRequest(
                urlString = folderUrl,
                method = "MKCOL",
                authHeader = authHeader
            )
            if (mkcolResp.code !in setOf(200, 201, 204, 405)) {
                validateHttpSuccessOrThrow(mkcolResp.code, mkcolResp.body, context = "Creating QKnotes folder")
            }
        } else {
            validateHttpSuccessOrThrow(checkResp.code, checkResp.body, context = "Checking QKnotes folder")
        }
    }

    private suspend fun fetchSingleEntryOrNull(
        folderUrl: String,
        descriptor: RemoteFileDescriptor,
        authHeader: String
    ): QuoteEntry? {
        val fileName = descriptor.fileName
        if (!InputValidator.isSafeRemoteJsonFileName(fileName)) return null
        return runCatching {
            val fileUrl = "$folderUrl${InputValidator.encodePathSegment(fileName)}"
            val resp = executeWithTransientBackoff {
                executeWebDavRequest(
                    urlString = fileUrl,
                    method = "GET",
                    authHeader = authHeader,
                    headers = mapOf("Accept" to "application/json")
                )
            }
            if (resp.code != 200 || resp.body.isBlank()) return@runCatching null
            if (resp.body.length > MAX_SINGLE_FILE_CHARS) return@runCatching null

            val obj = JSONObject(resp.body)
            val fallbackId = fileName.removeSuffix(".json")
            val id = InputValidator.sanitizeId(obj.optString("id", fallbackId), fallbackId)
            val rawContent = obj.optString("content", "")
            val cleanContent = InputValidator.sanitizeMultiLine(rawContent, InputValidator.MAX_CONTENT_LENGTH)
            if (cleanContent.isEmpty()) return@runCatching null

            val rawCategory = obj.optString("category", QuoteCategories.ALL_CATEGORIES.first())
            val cleanCategory = InputValidator.sanitizeSingleLine(rawCategory, InputValidator.MAX_CATEGORY_LENGTH)
                .ifEmpty { QuoteCategories.ALL_CATEGORIES.first() }

            val now = System.currentTimeMillis()
            val createdAt = obj.optLong("createdAtMillis", now).takeIf { it > 0L } ?: now
            val updatedAt = obj.optLong("updatedAtMillis", createdAt).takeIf { it > 0L } ?: createdAt
            val dateMillis = obj.optLong("dateMillis", InputValidator.todayUtcMidnightMillis())
                .takeIf { it > 0L } ?: InputValidator.todayUtcMidnightMillis()

            QuoteEntry(
                id = id,
                fileName = fileName,
                content = cleanContent,
                category = cleanCategory,
                dateMillis = dateMillis,
                createdAtMillis = createdAt,
                updatedAtMillis = updatedAt,
                remoteEtag = resp.etag.ifBlank { descriptor.etag }
            )
        }.getOrNull()
    }

    private fun parseRemoteFilesFromMultiStatus(xmlBody: String): List<RemoteFileDescriptor> {
        if (xmlBody.isBlank()) return emptyList()
        val results = mutableListOf<RemoteFileDescriptor>()
        runCatching {
            val parser = Xml.newPullParser().apply {
                setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, true)
                setInput(ByteArrayInputStream(xmlBody.toByteArray(StandardCharsets.UTF_8)), "UTF-8")
            }
            var eventType = parser.eventType
            var currentTag = ""
            var currentHref = ""
            var currentEtag = ""
            var currentLength = 0L

            while (eventType != XmlPullParser.END_DOCUMENT) {
                when (eventType) {
                    XmlPullParser.START_TAG -> {
                        val name = parser.name.orEmpty()
                        currentTag = name
                        if (name.equals("response", ignoreCase = true)) {
                            currentHref = ""
                            currentEtag = ""
                            currentLength = 0L
                        }
                    }
                    XmlPullParser.TEXT -> {
                        val text = parser.text?.trim().orEmpty()
                        if (text.isNotEmpty()) {
                            when {
                                currentTag.equals("href", ignoreCase = true) -> currentHref = text
                                currentTag.equals("getetag", ignoreCase = true) -> currentEtag = normalizeEtag(text)
                                currentTag.equals("getcontentlength", ignoreCase = true) -> {
                                    currentLength = text.toLongOrNull() ?: 0L
                                }
                            }
                        }
                    }
                    XmlPullParser.END_TAG -> {
                        val name = parser.name.orEmpty()
                        if (name.equals("response", ignoreCase = true)) {
                            if (currentHref.isNotEmpty() && !currentHref.endsWith("/")) {
                                val rawLastSegment = currentHref.substringAfterLast('/')
                                val decodedName = InputValidator.decodePathSegment(rawLastSegment)
                                if (InputValidator.isSafeRemoteJsonFileName(decodedName)) {
                                    results.add(
                                        RemoteFileDescriptor(
                                            fileName = decodedName,
                                            etag = currentEtag,
                                            contentLength = currentLength
                                        )
                                    )
                                }
                            }
                        }
                        currentTag = ""
                    }
                }
                eventType = parser.next()
            }
        }
        return results
    }

    private fun normalizeEtag(raw: String?): String =
        raw?.trim()?.removePrefix("W/")?.trim('"')?.trim().orEmpty()

    private data class RawWebDavResponse(
        val code: Int,
        val body: String,
        val etag: String = "",
        val retryAfterMs: Long = 1_000L
    )

    private fun executeWebDavRequest(
        urlString: String,
        method: String,
        authHeader: String,
        headers: Map<String, String> = emptyMap(),
        bodyBytes: ByteArray? = null
    ): RawWebDavResponse {
        val url = URL(urlString)
        require(url.protocol.equals("https", ignoreCase = true)) {
            "Blocked non-HTTPS connection attempt."
        }

        val connection = (url.openConnection() as? HttpsURLConnection)
            ?: throw SSLException("Unable to establish HTTPS connection.")

        try {
            connection.instanceFollowRedirects = false
            connection.connectTimeout = CONNECT_TIMEOUT_MS
            connection.readTimeout = READ_TIMEOUT_MS
            connection.useCaches = false
            connection.setRequestProperty("Authorization", authHeader)
            connection.setRequestProperty("User-Agent", "QKnotes-Android/1.0.0")
            connection.setRequestProperty("Accept-Encoding", "gzip")
            connection.setRequestProperty("Connection", "close")
            connection.setRequestProperty("Cache-Control", "no-cache")
            headers.forEach { (k, v) -> connection.setRequestProperty(k, v) }

            setWebDavRequestMethod(connection, method)

            if (bodyBytes != null) {
                connection.doOutput = true
                connection.setFixedLengthStreamingMode(bodyBytes.size)
                connection.outputStream.use { out ->
                    out.write(bodyBytes)
                    out.flush()
                }
            }

            val code = connection.responseCode
            val etag = normalizeEtag(connection.getHeaderField("ETag"))
            val retryAfterSeconds = connection.getHeaderField("Retry-After")?.trim()?.toLongOrNull()
            val retryAfterMs = if (retryAfterSeconds != null && retryAfterSeconds > 0L) {
                (retryAfterSeconds * 1_000L).coerceAtMost(MAX_RETRY_AFTER_MS)
            } else {
                1_000L
            }

            val rawStream = if (code in 200..299) connection.inputStream else connection.errorStream
            val isGzip = connection.contentEncoding.equals("gzip", ignoreCase = true)
            val decodedStream = if (rawStream != null && isGzip) {
                runCatching { GZIPInputStream(rawStream) }.getOrDefault(rawStream)
            } else {
                rawStream
            }

            val text = decodedStream?.bufferedReader(StandardCharsets.UTF_8)?.use { reader ->
                val buffer = CharArray(8192)
                val sb = StringBuilder()
                var total = 0
                while (true) {
                    val read = reader.read(buffer)
                    if (read <= 0) break
                    total += read
                    if (total > MAX_RESPONSE_CHARS) break
                    sb.append(buffer, 0, read)
                }
                sb.toString()
            }.orEmpty()

            return RawWebDavResponse(
                code = code,
                body = text,
                etag = etag,
                retryAfterMs = retryAfterMs
            )
        } finally {
            connection.disconnect()
        }
    }

    private fun setWebDavRequestMethod(connection: HttpsURLConnection, method: String) {
        try {
            connection.requestMethod = method
        } catch (_: Exception) {
            try {
                val delegateField = connection.javaClass.getDeclaredField("delegate").apply {
                    isAccessible = true
                }
                val delegate = delegateField.get(connection)
                val methodField = HttpURLConnection::class.java.getDeclaredField("method").apply {
                    isAccessible = true
                }
                methodField.set(delegate, method)
                methodField.set(connection, method)
            } catch (e: Exception) {
                throw IOException("WebDAV method $method unsupported on this device.", e)
            }
        }
    }

    private fun buildBasicAuthHeader(username: String, token: String): String {
        val raw = "$username:$token".toByteArray(StandardCharsets.UTF_8)
        return try {
            "Basic " + Base64.encodeToString(raw, Base64.NO_WRAP)
        } finally {
            raw.fill(0)
        }
    }

    private fun validateHttpSuccessOrThrow(code: Int, responseBody: String, context: String) {
        if (code in 200..299) return
        val serverMsg = extractSabreErrorMessage(responseBody)
        val message = when (code) {
            301, 302, 307, 308 -> "$context failed: server redirected request. Check your exact HTTPS Nextcloud URL."
            401 -> "$context failed (401): invalid Nextcloud username or App Password / API Token."
            403 -> "$context failed (403): permission denied on Nextcloud folder."
            404 -> "$context failed (404): Nextcloud WebDAV endpoint not found. Check server URL and username."
            423 -> {
                if (!serverMsg.isNullOrBlank()) {
                    "$context failed (423): $serverMsg"
                } else {
                    "$context failed (423): File is locked on Nextcloud server. Unlock it in Nextcloud or retry shortly."
                }
            }
            429 -> "$context failed (429): Nextcloud rate limit reached. Wait a moment and retry."
            503 -> "$context failed (503): Nextcloud server is busy. Please try again shortly."
            in 500..599 -> "$context failed ($code): Nextcloud server error. Try again shortly."
            else -> "$context failed with HTTP $code."
        }
        throw IOException(message)
    }

    private fun mapFriendlyNetworkError(t: Throwable): String {
        val msg = t.message.orEmpty()
        return when {
            t is UnknownHostException -> "Unable to reach Nextcloud host. Check your internet connection or server domain."
            t is SocketTimeoutException -> "Nextcloud request timed out. Check server speed and try again."
            t is SSLException -> "TLS/SSL certificate verification failed. Ensure your Nextcloud uses a valid HTTPS certificate."
            msg.isNotBlank() -> msg
            else -> "Nextcloud sync failed due to a network error."
        }
    }

    companion object {
        private const val CONNECT_TIMEOUT_MS = 12_000
        private const val READ_TIMEOUT_MS = 20_000
        private const val MAX_CONCURRENT_GETS = 2
        private const val PACING_THRESHOLD_FILES = 5
        private const val INTER_REQUEST_PACING_MS = 45L
        private const val MAX_RETRY_AFTER_MS = 3_000L
        private const val MAX_REMOTE_FILES = 500
        private const val MAX_SINGLE_FILE_BYTES = 65_536L
        private const val MAX_SINGLE_FILE_CHARS = 65_536
        private const val MAX_RESPONSE_CHARS = 1_048_576

        private val PROPFIND_MINIMAL_XML = buildString {
            appendLine("<?xml version=\"1.0\" encoding=\"utf-8\"?>")
            appendLine("<d:propfind xmlns:d=\"DAV:\">")
            appendLine("  <d:prop>")
            appendLine("    <d:resourcetype/>")
            appendLine("  </d:prop>")
            append("</d:propfind>")
        }

        private val PROPFIND_LIST_XML = buildString {
            appendLine("<?xml version=\"1.0\" encoding=\"utf-8\"?>")
            appendLine("<d:propfind xmlns:d=\"DAV:\">")
            appendLine("  <d:prop>")
            appendLine("    <d:getetag/>")
            appendLine("    <d:getlastmodified/>")
            appendLine("    <d:getcontentlength/>")
            appendLine("    <d:resourcetype/>")
            appendLine("  </d:prop>")
            append("</d:propfind>")
        }

        private val PROPFIND_LOCK_XML = buildString {
            appendLine("<?xml version=\"1.0\" encoding=\"utf-8\"?>")
            appendLine("<d:propfind xmlns:d=\"DAV:\" xmlns:nc=\"http://nextcloud.org/ns\">")
            appendLine("  <d:prop>")
            appendLine("    <d:lockdiscovery/>")
            appendLine("    <nc:lock/>")
            appendLine("    <nc:lock-owner-type/>")
            appendLine("    <nc:lock-token/>")
            appendLine("  </d:prop>")
            append("</d:propfind>")
        }
    }
}
