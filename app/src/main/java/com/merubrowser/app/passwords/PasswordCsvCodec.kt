package com.merubrowser.app.passwords

import com.merubrowser.app.model.SavedLogin
import java.util.UUID

/**
 * Standard browser CSV serializer & parser (Chrome / Firefox / Bitwarden compatible):
 * Columns: name,url,username,password
 */
object PasswordCsvCodec {

    private const val MAX_CSV_CHARS = 5 * 1024 * 1024 // 5 MB safety cap
    private const val MAX_IMPORT_ROWS = 5_000

    fun exportToCsv(logins: List<SavedLogin>): String {
        val sb = StringBuilder()
        sb.append("name,url,username,password\r\n")
        for (login in logins) {
            val name = login.title.ifBlank { MeruPasswordVault.extractNormalizedHost(login.origin) }
            sb.append(escapeCsvField(name))
            sb.append(',')
            sb.append(escapeCsvField(login.origin))
            sb.append(',')
            sb.append(escapeCsvField(login.username))
            sb.append(',')
            sb.append(escapeCsvField(login.password))
            sb.append("\r\n")
        }
        return sb.toString()
    }

    fun parseCsv(rawText: String): List<SavedLogin> {
        require(rawText.length <= MAX_CSV_CHARS) { "CSV file is too large (max 5 MB)" }
        val cleaned = rawText.removePrefix("\uFEFF")
        val rows = parseRfc4180Rows(cleaned)
        if (rows.isEmpty()) return emptyList()

        val header = rows.first().map { it.trim().lowercase() }
        val urlIdx = header.indexOfFirst {
            it in setOf("url", "origin", "hostname", "website", "site", "login_uri", "uri")
        }
        val userIdx = header.indexOfFirst {
            it in setOf("username", "user", "login", "login_username", "email", "account")
        }
        val passIdx = header.indexOfFirst {
            it in setOf("password", "pass", "login_password", "secret")
        }
        val nameIdx = header.indexOfFirst {
            it in setOf("name", "title", "label")
        }

        val hasHeader = urlIdx >= 0 && passIdx >= 0
        val effectiveUrlIdx = if (hasHeader) urlIdx else 1
        val effectiveUserIdx = if (hasHeader) userIdx else 2
        val effectivePassIdx = if (hasHeader) passIdx else 3
        val effectiveNameIdx = if (hasHeader) nameIdx else 0
        val startRow = if (hasHeader) 1 else 0

        val results = mutableListOf<SavedLogin>()
        val now = System.currentTimeMillis()
        for (rowIndex in startRow until rows.size) {
            if (results.size >= MAX_IMPORT_ROWS) break
            val row = rows[rowIndex]
            val rawUrl = row.getOrNull(effectiveUrlIdx)?.trim().orEmpty()
            val password = row.getOrNull(effectivePassIdx).orEmpty()
            if (rawUrl.isEmpty() || password.isEmpty()) continue

            val origin = MeruPasswordVault.normalizeOrigin(rawUrl)
            if (origin.isEmpty()) continue
            val username = if (effectiveUserIdx >= 0) {
                row.getOrNull(effectiveUserIdx)?.trim().orEmpty()
            } else {
                ""
            }
            val title = if (effectiveNameIdx >= 0) {
                row.getOrNull(effectiveNameIdx)?.trim().orEmpty()
            } else {
                ""
            }.ifBlank { MeruPasswordVault.extractNormalizedHost(origin) }

            results.add(
                SavedLogin(
                    id = UUID.randomUUID().toString(),
                    origin = origin,
                    username = username,
                    password = password,
                    title = title,
                    createdAt = now,
                    updatedAt = now
                )
            )
        }
        return results
    }

    private fun escapeCsvField(value: String): String {
        val needsQuotes = value.any { it == ',' || it == '"' || it == '\n' || it == '\r' }
        if (!needsQuotes) return value
        return "\"${value.replace("\"", "\"\"")}\""
    }

    private fun parseRfc4180Rows(input: String): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        var currentRow = mutableListOf<String>()
        val field = StringBuilder()
        var inQuotes = false
        var i = 0
        val len = input.length

        while (i < len) {
            val c = input[i]
            if (inQuotes) {
                if (c == '"') {
                    if (i + 1 < len && input[i + 1] == '"') {
                        field.append('"')
                        i += 2
                        continue
                    } else {
                        inQuotes = false
                    }
                } else {
                    field.append(c)
                }
            } else {
                when (c) {
                    '"' -> inQuotes = true
                    ',' -> {
                        currentRow.add(field.toString())
                        field.clear()
                    }
                    '\r' -> {
                        if (i + 1 < len && input[i + 1] == '\n') i++
                        currentRow.add(field.toString())
                        field.clear()
                        if (currentRow.any { it.isNotEmpty() }) rows.add(currentRow)
                        currentRow = mutableListOf()
                    }
                    '\n' -> {
                        currentRow.add(field.toString())
                        field.clear()
                        if (currentRow.any { it.isNotEmpty() }) rows.add(currentRow)
                        currentRow = mutableListOf()
                    }
                    else -> field.append(c)
                }
            }
            i++
        }
        if (field.isNotEmpty() || currentRow.isNotEmpty()) {
            currentRow.add(field.toString())
            if (currentRow.any { it.isNotEmpty() }) rows.add(currentRow)
        }
        return rows
    }
}
