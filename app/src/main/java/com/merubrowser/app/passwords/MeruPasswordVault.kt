package com.merubrowser.app.passwords

import android.content.Context
import android.os.Looper
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.merubrowser.app.model.SavedLogin
import com.merubrowser.app.util.UrlResolver
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.net.URI
import java.security.KeyStore
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Local password vault encrypted at rest with an Android Keystore AES-256-GCM key.
 * Plaintext credentials are never written to disk, preferences, or logs.
 */
class MeruPasswordVault(context: Context) {

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "meru_password_vault_aes256_v1"
        private const val CIPHER_TRANSFORMATION = "AES/GCM/NoPadding"
        private const val GCM_TAG_BITS = 128
        private const val VAULT_FILENAME = "passwords.vault.enc"
        private const val VAULT_TMP_FILENAME = "passwords.vault.enc.tmp"
        private const val MAX_STORED_LOGINS = 5_000

        /**
         * Normalizes any raw URL or hostname into a clean scheme://host[:port] origin.
         * Rejects non-HTTP(S) schemes such as javascript: or data:.
         */
        fun normalizeOrigin(raw: String): String {
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) return ""
            val withScheme = when {
                trimmed.startsWith("https://", ignoreCase = true) -> trimmed
                trimmed.startsWith("http://", ignoreCase = true) -> trimmed
                trimmed.contains("://") -> return ""
                else -> "https://$trimmed"
            }
            return runCatching {
                val uri = URI(withScheme)
                val scheme = uri.scheme?.lowercase() ?: return ""
                if (scheme != "https" && scheme != "http") return ""
                val host = uri.host?.trim()?.lowercase()?.takeIf { it.isNotEmpty() } ?: return ""
                if (host.any { it.isWhitespace() }) return ""
                val portPart = when {
                    uri.port <= 0 -> ""
                    scheme == "https" && uri.port == 443 -> ""
                    scheme == "http" && uri.port == 80 -> ""
                    else -> ":${uri.port}"
                }
                "$scheme://$host$portPart"
            }.getOrDefault("")
        }

        fun extractNormalizedHost(originOrDomain: String): String {
            val trimmed = originOrDomain.trim().lowercase()
            if (trimmed.isEmpty()) return ""
            val candidate = if (trimmed.contains("://")) trimmed else "https://$trimmed"
            val host = runCatching { URI(candidate).host?.lowercase().orEmpty() }
                .getOrDefault("")
                .ifBlank { UrlResolver.hostFromUrl(candidate).lowercase() }
            return host.removePrefix("www.")
        }

        /**
         * Strict host match for autofill: matches exact host or direct subdomain of the
         * same registrable base domain, avoiding naive substring matches.
         */
        fun hostsMatchForAutofill(requestedDomainOrOrigin: String, storedOrigin: String): Boolean {
            val reqHost = extractNormalizedHost(requestedDomainOrOrigin)
            val storedHost = extractNormalizedHost(storedOrigin)
            if (reqHost.isEmpty() || storedHost.isEmpty()) return false
            if (reqHost == storedHost) return true

            val reqBase = registrableBaseDomain(reqHost)
            val storedBase = registrableBaseDomain(storedHost)
            if (reqBase.isEmpty() || reqBase != storedBase) return false

            return reqHost == storedHost ||
                reqHost.endsWith(".$storedBase") && storedHost == storedBase ||
                storedHost.endsWith(".$reqBase") && reqHost == reqBase ||
                (reqHost.endsWith(".$reqBase") && storedHost.endsWith(".$storedBase"))
        }

        private fun registrableBaseDomain(host: String): String {
            if (host.contains(':') || host.all { it.isDigit() || it == '.' }) {
                return host
            }
            val labels = host.split('.').filter { it.isNotEmpty() }
            if (labels.size < 2) return ""
            val secondLevel = labels[labels.lastIndex - 1]
            val tld = labels.last()
            val multiPartSecondLevel = setOf("co", "com", "org", "net", "gov", "edu", "ac")
            return if (labels.size >= 3 && tld.length == 2 && secondLevel in multiPartSecondLevel) {
                labels.takeLast(3).joinToString(".")
            } else {
                labels.takeLast(2).joinToString(".")
            }
        }
    }

    @Serializable
    private data class EncryptedVaultEnvelope(
        val version: Int = 1,
        val cipher: String = "AES-256-GCM-AndroidKeyStore",
        val ivB64: String,
        val ciphertextB64: String
    )

    private val storageDir = File(context.applicationContext.filesDir, "meru_store").apply { mkdirs() }
    private val vaultFile = File(storageDir, VAULT_FILENAME)
    private val vaultTmpFile = File(storageDir, VAULT_TMP_FILENAME)
    private val writeLock = Any()
    private val loadLock = Any()

    @OptIn(ExperimentalCoroutinesApi::class)
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(1))

    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        encodeDefaults = true
        prettyPrint = false
    }

    @Volatile
    private var loadedFromDisk = false

    @Volatile
    private var clearedBeforeLoad = false

    private val _logins = MutableStateFlow<List<SavedLogin>>(emptyList())
    val logins: StateFlow<List<SavedLogin>> = _logins.asStateFlow()

    init {
        ioScope.launch {
            ensureLoadedFromDisk()
        }
    }

    private fun ensureLoadedFromDisk() {
        if (loadedFromDisk) return
        synchronized(loadLock) {
            if (loadedFromDisk) return
            val diskItems = loadEncryptedLogins()
            if (!clearedBeforeLoad && diskItems.isNotEmpty()) {
                _logins.update { current ->
                    if (current.isEmpty()) {
                        diskItems
                    } else {
                        val existingIds = current.map { it.id }.toHashSet()
                        (current + diskItems.filterNot { it.id in existingIds })
                            .sortedByDescending { maxOf(it.updatedAt, it.lastUsedAt) }
                            .take(MAX_STORED_LOGINS)
                    }
                }
            }
            loadedFromDisk = true
        }
    }

    @Synchronized
    private fun getOrCreateSecretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = runCatching { keyStore.getKey(KEY_ALIAS, null) as? SecretKey }.getOrNull()
        if (existing != null) return existing

        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setRandomizedEncryptionRequired(true)
            .build()
        keyGenerator.init(spec)
        return keyGenerator.generateKey()
    }

    private fun loadEncryptedLogins(): List<SavedLogin> {
        if (!vaultFile.exists()) return emptyList()
        return runCatching {
            val rawEnvelope = vaultFile.readText(Charsets.UTF_8)
            val envelope = json.decodeFromString<EncryptedVaultEnvelope>(rawEnvelope)
            val iv = Base64.decode(envelope.ivB64, Base64.DEFAULT)
            val ciphertext = Base64.decode(envelope.ciphertextB64, Base64.DEFAULT)
            val cipher = Cipher.getInstance(CIPHER_TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateSecretKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
            val plaintextBytes = cipher.doFinal(ciphertext)
            val payload = String(plaintextBytes, Charsets.UTF_8)
            plaintextBytes.fill(0)
            json.decodeFromString<List<SavedLogin>>(payload)
                .sortedByDescending { maxOf(it.updatedAt, it.lastUsedAt) }
        }.getOrDefault(emptyList())
    }

    private fun persistLoginsAsync(items: List<SavedLogin>) {
        val snapshot = items.take(MAX_STORED_LOGINS)
        ioScope.launch {
            ensureLoadedFromDisk()
            persistLoginsSync(if (loadedFromDisk) _logins.value.take(MAX_STORED_LOGINS) else snapshot)
        }
    }

    private fun persistLoginsSync(items: List<SavedLogin>) {
        synchronized(writeLock) {
            runCatching {
                val plaintextBytes = json.encodeToString(items).toByteArray(Charsets.UTF_8)
                val cipher = Cipher.getInstance(CIPHER_TRANSFORMATION)
                cipher.init(Cipher.ENCRYPT_MODE, getOrCreateSecretKey())
                val iv = cipher.iv
                val ciphertext = cipher.doFinal(plaintextBytes)
                plaintextBytes.fill(0)

                val envelope = EncryptedVaultEnvelope(
                    ivB64 = Base64.encodeToString(iv, Base64.NO_WRAP),
                    ciphertextB64 = Base64.encodeToString(ciphertext, Base64.NO_WRAP)
                )
                val encoded = json.encodeToString(envelope)
                vaultTmpFile.writeText(encoded, Charsets.UTF_8)
                if (!vaultTmpFile.renameTo(vaultFile)) {
                    vaultFile.writeText(encoded, Charsets.UTF_8)
                    vaultTmpFile.delete()
                }
            }
        }
    }

    fun findMatchesForDomain(domainOrOrigin: String): List<SavedLogin> {
        if (!loadedFromDisk && Looper.myLooper() != Looper.getMainLooper()) {
            ensureLoadedFromDisk()
        }
        val reqHost = extractNormalizedHost(domainOrOrigin)
        if (reqHost.isEmpty()) return emptyList()
        return _logins.value
            .filter { hostsMatchForAutofill(domainOrOrigin, it.origin) }
            .sortedWith(
                compareByDescending<SavedLogin> { extractNormalizedHost(it.origin) == reqHost }
                    .thenByDescending { it.lastUsedAt }
                    .thenByDescending { it.updatedAt }
            )
    }

    fun findExistingForOriginAndUsername(origin: String, username: String): SavedLogin? {
        val normalizedOrigin = normalizeOrigin(origin)
        val reqHost = extractNormalizedHost(normalizedOrigin.ifBlank { origin })
        if (reqHost.isEmpty()) return null
        val cleanUser = username.trim()
        return _logins.value.firstOrNull { entry ->
            extractNormalizedHost(entry.origin) == reqHost &&
                entry.username.trim().equals(cleanUser, ignoreCase = true)
        }
    }

    fun addOrUpdateLogin(
        id: String? = null,
        rawOrigin: String,
        username: String,
        password: String,
        title: String = "",
        formActionOrigin: String = "",
        httpRealm: String = ""
    ): SavedLogin? {
        val normalizedOrigin = normalizeOrigin(rawOrigin)
        if (normalizedOrigin.isEmpty() || password.isEmpty()) return null
        val cleanUser = username.trim()
        val hostTitle = title.trim().ifBlank { extractNormalizedHost(normalizedOrigin) }
        val now = System.currentTimeMillis()
        var savedEntry: SavedLogin? = null

        _logins.update { current ->
            val existingById = id?.let { targetId -> current.firstOrNull { it.id == targetId } }
            val existingByMatch = existingById ?: current.firstOrNull { entry ->
                extractNormalizedHost(entry.origin) == extractNormalizedHost(normalizedOrigin) &&
                    entry.username.trim().equals(cleanUser, ignoreCase = true)
            }
            val updated = if (existingByMatch != null) {
                existingByMatch.copy(
                    origin = normalizedOrigin,
                    formActionOrigin = formActionOrigin.ifBlank { existingByMatch.formActionOrigin },
                    httpRealm = httpRealm.ifBlank { existingByMatch.httpRealm },
                    username = cleanUser,
                    password = password,
                    title = hostTitle,
                    updatedAt = now
                )
            } else {
                SavedLogin(
                    id = id?.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString(),
                    origin = normalizedOrigin,
                    formActionOrigin = formActionOrigin,
                    httpRealm = httpRealm,
                    username = cleanUser,
                    password = password,
                    title = hostTitle,
                    createdAt = now,
                    updatedAt = now
                )
            }
            savedEntry = updated
            val next = (listOf(updated) + current.filterNot { it.id == updated.id })
                .take(MAX_STORED_LOGINS)
            persistLoginsAsync(next)
            next
        }
        return savedEntry
    }

    fun markUsed(id: String) {
        if (id.isBlank()) return
        val now = System.currentTimeMillis()
        _logins.update { current ->
            val next = current.map { entry ->
                if (entry.id == id) {
                    entry.copy(lastUsedAt = now, timesUsed = entry.timesUsed + 1)
                } else {
                    entry
                }
            }
            persistLoginsAsync(next)
            next
        }
    }

    fun deleteLogin(id: String) {
        _logins.update { current ->
            val next = current.filterNot { it.id == id }
            persistLoginsAsync(next)
            next
        }
    }

    fun clearAll() {
        clearedBeforeLoad = true
        _logins.value = emptyList()
        persistLoginsAsync(emptyList())
    }

    /**
     * Merges imported logins into the vault.
     * Returns Pair(addedCount, updatedCount).
     */
    fun importLogins(entries: List<SavedLogin>): Pair<Int, Int> {
        if (entries.isEmpty()) return 0 to 0
        var added = 0
        var updated = 0
        val now = System.currentTimeMillis()

        _logins.update { current ->
            val merged = LinkedHashMap<String, SavedLogin>()
            current.forEach { entry ->
                val key = "${extractNormalizedHost(entry.origin)}|${entry.username.trim().lowercase()}"
                merged[key] = entry
            }
            for (incoming in entries) {
                val normOrigin = normalizeOrigin(incoming.origin)
                if (normOrigin.isEmpty() || incoming.password.isEmpty()) continue
                val cleanUser = incoming.username.trim()
                val host = extractNormalizedHost(normOrigin)
                val key = "$host|${cleanUser.lowercase()}"
                val existing = merged[key]
                if (existing != null) {
                    if (existing.password != incoming.password ||
                        (incoming.title.isNotBlank() && existing.title != incoming.title)
                    ) {
                        merged[key] = existing.copy(
                            origin = normOrigin,
                            password = incoming.password,
                            title = incoming.title.trim().ifBlank { existing.title.ifBlank { host } },
                            updatedAt = now
                        )
                        updated++
                    }
                } else if (merged.size < MAX_STORED_LOGINS) {
                    merged[key] = SavedLogin(
                        id = UUID.randomUUID().toString(),
                        origin = normOrigin,
                        username = cleanUser,
                        password = incoming.password,
                        title = incoming.title.trim().ifBlank { host },
                        createdAt = now,
                        updatedAt = now
                    )
                    added++
                }
            }
            val next = merged.values.sortedByDescending { maxOf(it.updatedAt, it.lastUsedAt) }
            persistLoginsAsync(next)
            next
        }
        return added to updated
    }
}
