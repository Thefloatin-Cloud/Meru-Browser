package com.merubrowser.app.sync

import android.util.Base64
import com.merubrowser.app.data.MeruRepository
import com.merubrowser.app.model.EncryptedSyncEnvelope
import com.merubrowser.app.model.SyncSnapshotPayload
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

object MeruCryptoSyncEngine {

    private const val SALT_BYTES = 16
    private const val IV_BYTES = 12
    private const val KEY_BITS = 256
    private const val GCM_TAG_BITS = 128
    private const val PBKDF2_ITERATIONS = 120_000
    private const val GIST_FILENAME = "meru-sync-vault.meru.json"

    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        encodeDefaults = true
        prettyPrint = true
    }

    fun encryptSnapshot(snapshot: SyncSnapshotPayload, passphrase: String): String {
        require(passphrase.length >= 6) { "Passphrase must be at least 6 characters" }
        val plaintext = json.encodeToString(snapshot).toByteArray(Charsets.UTF_8)

        val random = SecureRandom()
        val salt = ByteArray(SALT_BYTES).also(random::nextBytes)
        val iv = ByteArray(IV_BYTES).also(random::nextBytes)

        val key = deriveKey(passphrase, salt, PBKDF2_ITERATIONS)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        val ciphertext = cipher.doFinal(plaintext)

        val envelope = EncryptedSyncEnvelope(
            iterations = PBKDF2_ITERATIONS,
            saltB64 = Base64.encodeToString(salt, Base64.NO_WRAP),
            ivB64 = Base64.encodeToString(iv, Base64.NO_WRAP),
            ciphertextB64 = Base64.encodeToString(ciphertext, Base64.NO_WRAP)
        )
        return json.encodeToString(envelope)
    }

    fun decryptSnapshot(envelopeJson: String, passphrase: String): SyncSnapshotPayload {
        require(passphrase.isNotEmpty()) { "Enter your vault passphrase" }
        val envelope = json.decodeFromString<EncryptedSyncEnvelope>(envelopeJson)
        val salt = Base64.decode(envelope.saltB64, Base64.DEFAULT)
        val iv = Base64.decode(envelope.ivB64, Base64.DEFAULT)
        val ciphertext = Base64.decode(envelope.ciphertextB64, Base64.DEFAULT)

        val key = deriveKey(passphrase, salt, envelope.iterations.coerceIn(10_000, 600_000))
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        val plaintext = try {
            cipher.doFinal(ciphertext)
        } catch (_: Exception) {
            throw IllegalArgumentException("Decryption failed — incorrect passphrase or corrupted vault file")
        }
        val migratedJson = MeruRepository.migrateSyncSnapshotJson(String(plaintext, Charsets.UTF_8))
        return json.decodeFromString<SyncSnapshotPayload>(migratedJson)
    }

    private fun deriveKey(passphrase: String, salt: ByteArray, iterations: Int): SecretKeySpec {
        val spec = PBEKeySpec(passphrase.toCharArray(), salt, iterations, KEY_BITS)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val keyBytes = factory.generateSecret(spec).encoded
        spec.clearPassword()
        return SecretKeySpec(keyBytes, "AES")
    }

    suspend fun pushWebDav(
        endpointUrl: String,
        username: String,
        password: String,
        encryptedPayload: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val conn = (URL(endpointUrl.trim()).openConnection() as HttpURLConnection).apply {
                requestMethod = "PUT"
                connectTimeout = 15_000
                readTimeout = 15_000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                if (username.isNotBlank() || password.isNotBlank()) {
                    val basic = Base64.encodeToString(
                        "$username:$password".toByteArray(Charsets.UTF_8),
                        Base64.NO_WRAP
                    )
                    setRequestProperty("Authorization", "Basic $basic")
                }
            }
            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { it.write(encryptedPayload) }
            val code = conn.responseCode
            conn.disconnect()
            if (code !in 200..299) {
                error("WebDAV upload failed (HTTP $code)")
            }
        }
    }

    suspend fun pullWebDav(
        endpointUrl: String,
        username: String,
        password: String
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val conn = (URL(endpointUrl.trim()).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 15_000
                readTimeout = 15_000
                if (username.isNotBlank() || password.isNotBlank()) {
                    val basic = Base64.encodeToString(
                        "$username:$password".toByteArray(Charsets.UTF_8),
                        Base64.NO_WRAP
                    )
                    setRequestProperty("Authorization", "Basic $basic")
                }
            }
            val code = conn.responseCode
            if (code !in 200..299) {
                conn.disconnect()
                error("WebDAV download failed (HTTP $code)")
            }
            val body = BufferedReader(InputStreamReader(conn.inputStream, Charsets.UTF_8)).use {
                it.readText()
            }
            conn.disconnect()
            body
        }
    }

    suspend fun pushGitHubGist(
        token: String,
        existingGistId: String,
        encryptedPayload: String
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            require(token.isNotBlank()) { "GitHub personal access token is required" }
            val isUpdate = existingGistId.isNotBlank()
            val url = if (isUpdate) {
                "https://api.github.com/gists/${existingGistId.trim()}"
            } else {
                "https://api.github.com/gists"
            }
            val requestBody = buildJsonObject {
                put("description", "Meru Browser Encrypted Sync Vault (AES-256-GCM)")
                if (!isUpdate) put("public", false)
                put(
                    "files",
                    buildJsonObject {
                        put(
                            GIST_FILENAME,
                            buildJsonObject { put("content", encryptedPayload) }
                        )
                    }
                )
            }.toString()

            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = if (isUpdate) "PATCH" else "POST"
                connectTimeout = 15_000
                readTimeout = 15_000
                doOutput = true
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("Authorization", "Bearer ${token.trim()}")
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                setRequestProperty("User-Agent", "MeruBrowser-Android")
            }
            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { it.write(requestBody) }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.let { BufferedReader(InputStreamReader(it, Charsets.UTF_8)).use(BufferedReader::readText) }.orEmpty()
            conn.disconnect()
            if (code !in 200..299) {
                error("GitHub Gist push failed (HTTP $code)")
            }
            val parsed = json.parseToJsonElement(body).jsonObject
            parsed["id"]?.jsonPrimitive?.content ?: existingGistId
        }
    }

    suspend fun pullGitHubGist(
        token: String,
        gistId: String
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            require(token.isNotBlank()) { "GitHub personal access token is required" }
            require(gistId.isNotBlank()) { "Gist ID is required" }
            val conn = (URL("https://api.github.com/gists/${gistId.trim()}").openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 15_000
                readTimeout = 15_000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("Authorization", "Bearer ${token.trim()}")
                setRequestProperty("User-Agent", "MeruBrowser-Android")
            }
            val code = conn.responseCode
            if (code !in 200..299) {
                conn.disconnect()
                error("GitHub Gist pull failed (HTTP $code)")
            }
            val body = BufferedReader(InputStreamReader(conn.inputStream, Charsets.UTF_8)).use(BufferedReader::readText)
            conn.disconnect()
            val filesObj = json.parseToJsonElement(body).jsonObject["files"]?.jsonObject
                ?: error("Gist contains no files")
            val targetFile: JsonObject = filesObj[GIST_FILENAME]?.jsonObject
                ?: filesObj.values.firstOrNull()?.jsonObject
                ?: error("Vault file not found in Gist")
            targetFile["content"]?.jsonPrimitive?.content ?: error("Vault file is empty")
        }
    }
}
