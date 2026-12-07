package com.merubrowser.app.util

import com.merubrowser.app.model.AppUpdateState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

object AppUpdateChecker {

    private val repoSlugRegex = Regex("^[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+$")

    fun normalizeRepoSlug(raw: String): String {
        val trimmed = raw.trim()
            .removePrefix("https://github.com/")
            .removePrefix("http://github.com/")
            .removePrefix("github.com/")
            .trim('/')
        return trimmed
    }

    fun isValidRepoSlug(slug: String): Boolean {
        return repoSlugRegex.matches(slug.trim())
    }

    suspend fun checkLatestRelease(
        repoSlug: String,
        currentVersion: String
    ): AppUpdateState = withContext(Dispatchers.IO) {
        val normalizedSlug = normalizeRepoSlug(repoSlug)
        if (!isValidRepoSlug(normalizedSlug)) {
            return@withContext AppUpdateState(
                currentVersion = currentVersion,
                repoSlug = normalizedSlug,
                isChecking = false,
                errorMessage = "Enter a valid GitHub repository (owner/repo)",
                lastCheckedAt = System.currentTimeMillis()
            )
        }

        runCatching {
            val endpoint = "https://api.github.com/repos/$normalizedSlug/releases/latest"
            val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 8_000
                readTimeout = 8_000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "MeruBrowser/$currentVersion")
            }

            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            conn.disconnect()

            if (code == 404) {
                return@withContext AppUpdateState(
                    currentVersion = currentVersion,
                    repoSlug = normalizedSlug,
                    isChecking = false,
                    releasePageUrl = "https://github.com/$normalizedSlug/releases",
                    errorMessage = "No published GitHub release found for $normalizedSlug",
                    lastCheckedAt = System.currentTimeMillis()
                )
            }
            if (code !in 200..299) {
                return@withContext AppUpdateState(
                    currentVersion = currentVersion,
                    repoSlug = normalizedSlug,
                    isChecking = false,
                    releasePageUrl = "https://github.com/$normalizedSlug/releases",
                    errorMessage = "GitHub API returned HTTP $code",
                    lastCheckedAt = System.currentTimeMillis()
                )
            }

            val json = JSONObject(body)
            val tagName = json.optString("tag_name").trim()
            val releaseName = json.optString("name").trim().ifBlank { tagName }
            val releaseBody = json.optString("body").trim()
            val htmlUrl = json.optString("html_url").trim()
                .ifBlank { "https://github.com/$normalizedSlug/releases" }

            var apkUrl: String? = null
            var apkName: String? = null
            val assets = json.optJSONArray("assets")
            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val asset = assets.optJSONObject(i) ?: continue
                    val name = asset.optString("name")
                    val download = asset.optString("browser_download_url")
                    if (name.endsWith(".apk", ignoreCase = true) && UrlResolver.isSafeHttpUrl(download)) {
                        val isPreferred = name.contains("arm64", ignoreCase = true) ||
                            name.contains("universal", ignoreCase = true) ||
                            name.contains("release", ignoreCase = true)
                        if (apkUrl == null || isPreferred) {
                            apkUrl = download
                            apkName = name
                        }
                    }
                }
            }

            val newer = isNewerVersion(tagName, currentVersion)
            AppUpdateState(
                currentVersion = currentVersion,
                repoSlug = normalizedSlug,
                isChecking = false,
                latestVersion = tagName.ifBlank { null },
                releaseTitle = releaseName.ifBlank { null },
                releaseNotes = releaseBody.ifBlank { null },
                releasePageUrl = htmlUrl,
                apkDownloadUrl = apkUrl,
                apkFileName = apkName,
                updateAvailable = newer,
                errorMessage = null,
                lastCheckedAt = System.currentTimeMillis()
            )
        }.getOrElse { err ->
            AppUpdateState(
                currentVersion = currentVersion,
                repoSlug = normalizedSlug,
                isChecking = false,
                releasePageUrl = "https://github.com/$normalizedSlug/releases",
                errorMessage = err.message ?: "Unable to reach GitHub Releases",
                lastCheckedAt = System.currentTimeMillis()
            )
        }
    }

    fun isNewerVersion(latestTag: String, currentVersion: String): Boolean {
        val latest = parseSemver(latestTag) ?: return false
        val current = parseSemver(currentVersion) ?: return false
        val maxLen = maxOf(latest.size, current.size)
        for (i in 0 until maxLen) {
            val l = latest.getOrElse(i) { 0 }
            val c = current.getOrElse(i) { 0 }
            if (l != c) return l > c
        }
        return false
    }

    private fun parseSemver(raw: String): List<Int>? {
        val cleaned = raw.trim()
            .removePrefix("v")
            .removePrefix("V")
            .substringBefore("-")
            .substringBefore("+")
        if (cleaned.isBlank()) return null
        val parts = cleaned.split(".").map { it.toIntOrNull() }
        if (parts.any { it == null }) return null
        return parts.filterNotNull()
    }
}
