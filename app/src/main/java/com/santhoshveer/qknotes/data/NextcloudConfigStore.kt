package com.santhoshveer.qknotes.data

import android.content.Context
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyPermanentlyInvalidatedException
import android.security.keystore.KeyProperties
import android.util.Base64
import com.santhoshveer.qknotes.model.NextcloudConfig
import com.santhoshveer.qknotes.model.ThemeMode
import com.santhoshveer.qknotes.util.InputValidator
import org.json.JSONObject
import java.nio.charset.StandardCharsets
import java.security.GeneralSecurityException
import java.security.KeyStore
import java.security.ProviderException
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

class NextcloudConfigStore(context: Context) {

    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val storeLock = Any()
    private val aadBytes: ByteArray =
        "$ENVELOPE_VERSION:${appContext.packageName}:$KEYSTORE_ALIAS".toByteArray(StandardCharsets.UTF_8)

    fun saveConfig(config: NextcloudConfig): Result<Unit> = synchronized(storeLock) {
        runCatching {
            val (validated, _) = InputValidator.validateAndResolveNextcloud(
                rawUrl = config.serverUrl,
                rawUsername = config.username,
                rawToken = config.apiToken
            ).getOrThrow()

            val jsonString = JSONObject().apply {
                put("v", 2)
                put("serverUrl", validated.serverUrl)
                put("username", validated.username)
                put("apiToken", validated.apiToken)
                put("folderName", InputValidator.FOLDER_NAME)
            }.toString()

            val encryptedPayload = try {
                encryptV2(jsonString)
            } catch (_: KeyPermanentlyInvalidatedException) {
                deleteKeystoreKey()
                encryptV2(jsonString)
            } catch (_: GeneralSecurityException) {
                deleteKeystoreKey()
                encryptV2(jsonString)
            }

            val saved = prefs.edit()
                .putString(KEY_ENCRYPTED_CONFIG, encryptedPayload)
                .commit()
            if (!saved) {
                error("Failed to commit encrypted Nextcloud credentials.")
            }
        }
    }

    fun loadConfig(): NextcloudConfig? = synchronized(storeLock) {
        val raw = prefs.getString(KEY_ENCRYPTED_CONFIG, null) ?: return null
        if (raw.isBlank() || raw.length > MAX_ENVELOPE_CHARS) {
            purgeCorruptedCredentials()
            return null
        }

        val decryptedJson = try {
            decryptEnvelope(raw)
        } catch (_: AEADBadTagException) {
            purgeCorruptedCredentials()
            return null
        } catch (_: KeyPermanentlyInvalidatedException) {
            purgeCorruptedCredentials()
            return null
        } catch (_: GeneralSecurityException) {
            purgeCorruptedCredentials()
            return null
        } catch (_: IllegalArgumentException) {
            purgeCorruptedCredentials()
            return null
        }

        val parsed = runCatching {
            val obj = JSONObject(decryptedJson)
            val serverUrl = obj.optString("serverUrl", "").trim()
            val username = obj.optString("username", "").trim()
            val apiToken = obj.optString("apiToken", "").trim()
            val validated = InputValidator.validateAndResolveNextcloud(serverUrl, username, apiToken).getOrNull()?.first
            validated
        }.getOrNull()

        if (parsed == null) {
            purgeCorruptedCredentials()
            return null
        }

        if (!raw.startsWith("$ENVELOPE_VERSION:")) {
            runCatching { saveConfig(parsed) }
        }
        return parsed
    }

    fun clearCredentialsOnly() = synchronized(storeLock) {
        prefs.edit()
            .remove(KEY_ENCRYPTED_CONFIG)
            .commit()
        deleteKeystoreKey()
    }

    fun getThemeMode(): ThemeMode =
        ThemeMode.fromKey(prefs.getString(KEY_THEME_MODE, ThemeMode.SYSTEM.key))

    fun setThemeMode(mode: ThemeMode) {
        prefs.edit().putString(KEY_THEME_MODE, mode.key).apply()
    }

    fun isDynamicColorEnabled(): Boolean =
        prefs.getBoolean(KEY_DYNAMIC_COLOR, true)

    fun setDynamicColorEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_DYNAMIC_COLOR, enabled).apply()
    }

    fun isHideNextcloudDetailsEnabled(): Boolean =
        prefs.getBoolean(KEY_HIDE_NC_DETAILS, false)

    fun setHideNextcloudDetailsEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_HIDE_NC_DETAILS, enabled).apply()
    }

    fun clearAllDataAndCache() = synchronized(storeLock) {
        prefs.edit().clear().commit()
        deleteKeystoreKey()
        runCatching { appContext.cacheDir?.deleteRecursively() }
        runCatching { appContext.codeCacheDir?.deleteRecursively() }
    }

    private fun purgeCorruptedCredentials() {
        prefs.edit().remove(KEY_ENCRYPTED_CONFIG).commit()
        deleteKeystoreKey()
    }

    private fun getOrCreateSecretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = runCatching {
            keyStore.getEntry(KEYSTORE_ALIAS, null) as? KeyStore.SecretKeyEntry
        }.getOrNull()
        if (existing != null) return existing.secretKey

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            try {
                return generateAes256GcmKey(useStrongBox = true)
            } catch (_: ProviderException) {

            } catch (_: GeneralSecurityException) {

            }
        }
        return generateAes256GcmKey(useStrongBox = false)
    }

    private fun generateAes256GcmKey(useStrongBox: Boolean): SecretKey {
        val keyGen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val builder = KeyGenParameterSpec.Builder(
            KEYSTORE_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(AES_KEY_BITS)
            .setRandomizedEncryptionRequired(true)

        if (useStrongBox && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            builder.setIsStrongBoxBacked(true)
        }
        keyGen.init(builder.build())
        return keyGen.generateKey()
    }

    private fun deleteKeystoreKey() {
        runCatching {
            val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            if (keyStore.containsAlias(KEYSTORE_ALIAS)) {
                keyStore.deleteEntry(KEYSTORE_ALIAS)
            }
        }
    }

    private fun encryptV2(plaintext: String): String {
        val plainBytes = plaintext.toByteArray(StandardCharsets.UTF_8)
        return try {
            val key = getOrCreateSecretKey()
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, key)
            val iv = cipher.iv
            require(iv != null && iv.size == GCM_IV_BYTES) { "Invalid GCM IV length." }
            cipher.updateAAD(aadBytes)
            val ciphertext = cipher.doFinal(plainBytes)
            require(ciphertext.size > GCM_TAG_BYTES) { "Invalid GCM ciphertext length." }
            val ivB64 = Base64.encodeToString(iv, Base64.NO_WRAP)
            val ctB64 = Base64.encodeToString(ciphertext, Base64.NO_WRAP)
            "$ENVELOPE_VERSION:$ivB64:$ctB64"
        } finally {
            plainBytes.fill(0)
        }
    }

    private fun decryptEnvelope(payload: String): String {
        val parts = payload.split(':')
        val useAad: Boolean
        val ivB64: String
        val ctB64: String

        when {
            parts.size == 3 && parts[0] == ENVELOPE_VERSION -> {
                useAad = true
                ivB64 = parts[1]
                ctB64 = parts[2]
            }
            parts.size == 2 -> {

                useAad = false
                ivB64 = parts[0]
                ctB64 = parts[1]
            }
            else -> throw IllegalArgumentException("Unsupported encrypted credential format.")
        }

        val iv = Base64.decode(ivB64, Base64.NO_WRAP)
        val ciphertext = Base64.decode(ctB64, Base64.NO_WRAP)
        require(iv.size == GCM_IV_BYTES) { "Invalid GCM IV size." }
        require(ciphertext.size > GCM_TAG_BYTES) { "Corrupted ciphertext size." }

        val key = getOrCreateSecretKey()
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        if (useAad) {
            cipher.updateAAD(aadBytes)
        }
        val plainBytes = cipher.doFinal(ciphertext)
        return try {
            String(plainBytes, StandardCharsets.UTF_8)
        } finally {
            plainBytes.fill(0)
        }
    }

    companion object {
        private const val PREFS_NAME = "qknotes_secure_prefs"
        private const val KEY_ENCRYPTED_CONFIG = "nc_encrypted_config_v1"
        private const val KEY_THEME_MODE = "ui_theme_mode"
        private const val KEY_DYNAMIC_COLOR = "ui_dynamic_color"
        private const val KEY_HIDE_NC_DETAILS = "ui_hide_nc_details"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEYSTORE_ALIAS = "qknotes_nc_aes256_gcm_v1"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val ENVELOPE_VERSION = "v2"
        private const val AES_KEY_BITS = 256
        private const val GCM_IV_BYTES = 12
        private const val GCM_TAG_BITS = 128
        private const val GCM_TAG_BYTES = 16
        private const val MAX_ENVELOPE_CHARS = 8192
    }
}
