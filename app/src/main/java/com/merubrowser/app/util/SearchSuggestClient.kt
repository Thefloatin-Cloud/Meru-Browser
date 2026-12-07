package com.merubrowser.app.util

import android.net.Uri
import com.merubrowser.app.model.BookmarkItem
import com.merubrowser.app.model.HistoryItem
import com.merubrowser.app.model.PinnedSite
import com.merubrowser.app.model.SearchSuggestion
import com.merubrowser.app.model.SuggestionKind
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

object SearchSuggestClient {

    suspend fun fetchLiveSuggestions(
        query: String,
        engineId: String,
        limit: Int = 6
    ): List<String> = withContext(Dispatchers.IO) {
        val clean = query.trim()
        if (clean.length < 2 || UrlResolver.looksLikeUrl(clean)) return@withContext emptyList()

        val encoded = Uri.encode(clean)
        val endpoint = when (engineId) {
            "google" -> "https://suggestqueries.google.com/complete/search?client=firefox&q=$encoded"
            "brave" -> "https://search.brave.com/api/suggest?q=$encoded"
            "bing" -> "https://api.bing.com/osjson.aspx?query=$encoded"
            "ecosia" -> "https://ac.ecosia.org/autocomplete?q=$encoded&type=list"
            "qwant" -> "https://api.qwant.com/v3/suggest?q=$encoded"
            else -> "https://duckduckgo.com/ac/?q=$encoded&type=list"
        }

        runCatching {
            val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 3_500
                readTimeout = 3_500
                setRequestProperty("Accept", "application/json")
                setRequestProperty("User-Agent", "MeruBrowser/1.1")
            }
            val code = conn.responseCode
            if (code !in 200..299) {
                conn.disconnect()
                return@withContext emptyList()
            }
            val raw = conn.inputStream.bufferedReader().use { it.readText() }
            conn.disconnect()

            parseSuggestionPayload(raw, engineId)
                .map { it.trim() }
                .filter { it.isNotEmpty() && !it.equals(clean, ignoreCase = true) }
                .distinctBy { it.lowercase() }
                .take(limit)
        }.getOrDefault(emptyList())
    }

    private fun parseSuggestionPayload(raw: String, engineId: String): List<String> {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return emptyList()

        if (engineId == "qwant" && trimmed.startsWith("{")) {
            val root = JSONObject(trimmed)
            val items = root.optJSONObject("data")?.optJSONArray("items") ?: return emptyList()
            return buildList {
                for (i in 0 until items.length()) {
                    val value = items.optJSONObject(i)?.optString("value").orEmpty()
                    if (value.isNotBlank()) add(value)
                }
            }
        }

        if (trimmed.startsWith("[")) {
            val arr = JSONArray(trimmed)
            // OpenSearch format: [query, [suggestion1, suggestion2, ...]]
            if (arr.length() >= 2 && arr.optJSONArray(1) != null) {
                val list = arr.getJSONArray(1)
                return buildList {
                    for (i in 0 until list.length()) {
                        val s = list.optString(i)
                        if (s.isNotBlank()) add(s)
                    }
                }
            }
        }
        return emptyList()
    }

    fun buildSuggestions(
        rawQuery: String,
        engineId: String,
        pinnedSites: List<PinnedSite>,
        bookmarks: List<BookmarkItem>,
        history: List<HistoryItem>,
        liveQueries: List<String>
    ): List<SearchSuggestion> {
        val q = rawQuery.trim()
        val engine = UrlResolver.getEngine(engineId)
        val results = mutableListOf<SearchSuggestion>()
        val seenTargets = mutableSetOf<String>()

        if (q.isEmpty()) {
            // Show recent history and quick pins/bookmarks when search first opens
            history.take(5).forEach { h ->
                if (seenTargets.add(h.url.lowercase())) {
                    results.add(
                        SearchSuggestion(
                            id = "hist_${h.id}",
                            kind = SuggestionKind.HISTORY,
                            title = h.title,
                            subtitle = h.url,
                            targetValue = h.url
                        )
                    )
                }
            }
            bookmarks.take(4).forEach { b ->
                if (seenTargets.add(b.url.lowercase())) {
                    results.add(
                        SearchSuggestion(
                            id = "bm_${b.id}",
                            kind = SuggestionKind.BOOKMARK,
                            title = b.title,
                            subtitle = b.url,
                            targetValue = b.url
                        )
                    )
                }
            }
            return results
        }

        // 1. Primary Direct URL or Search action
        if (UrlResolver.looksLikeUrl(q)) {
            val resolved = UrlResolver.toNavigationUrl(q, engineId) ?: q
            seenTargets.add(resolved.lowercase())
            results.add(
                SearchSuggestion(
                    id = "direct_$resolved",
                    kind = SuggestionKind.DIRECT_URL,
                    title = q,
                    subtitle = "Open $resolved",
                    targetValue = resolved
                )
            )
        } else {
            seenTargets.add("q:${q.lowercase()}")
            results.add(
                SearchSuggestion(
                    id = "query_$q",
                    kind = SuggestionKind.WEB_QUERY,
                    title = q,
                    subtitle = "Search with ${engine.name}",
                    targetValue = q
                )
            )
        }

        // 2. Local Pinned Sites matches
        pinnedSites
            .filter {
                it.title.contains(q, ignoreCase = true) || it.url.contains(q, ignoreCase = true)
            }
            .take(3)
            .forEach { pin ->
                if (seenTargets.add(pin.url.lowercase())) {
                    results.add(
                        SearchSuggestion(
                            id = "pin_${pin.id}",
                            kind = SuggestionKind.PINNED_SITE,
                            title = pin.title,
                            subtitle = pin.url,
                            targetValue = pin.url
                        )
                    )
                }
            }

        // 3. Local Bookmarks matches
        bookmarks
            .filter {
                it.title.contains(q, ignoreCase = true) || it.url.contains(q, ignoreCase = true)
            }
            .take(4)
            .forEach { bm ->
                if (seenTargets.add(bm.url.lowercase())) {
                    results.add(
                        SearchSuggestion(
                            id = "bm_${bm.id}",
                            kind = SuggestionKind.BOOKMARK,
                            title = bm.title,
                            subtitle = bm.url,
                            targetValue = bm.url
                        )
                    )
                }
            }

        // 4. Local History matches
        history
            .filter {
                it.title.contains(q, ignoreCase = true) || it.url.contains(q, ignoreCase = true)
            }
            .take(4)
            .forEach { h ->
                if (seenTargets.add(h.url.lowercase())) {
                    results.add(
                        SearchSuggestion(
                            id = "hist_${h.id}",
                            kind = SuggestionKind.HISTORY,
                            title = h.title,
                            subtitle = h.url,
                            targetValue = h.url
                        )
                    )
                }
            }

        // 5. Live Search Autocomplete matches
        liveQueries.forEach { suggestion ->
            if (seenTargets.add("q:${suggestion.lowercase()}")) {
                results.add(
                    SearchSuggestion(
                        id = "live_$suggestion",
                        kind = SuggestionKind.WEB_QUERY,
                        title = suggestion,
                        subtitle = engine.name,
                        targetValue = suggestion
                    )
                )
            }
        }

        return results.take(12)
    }
}
