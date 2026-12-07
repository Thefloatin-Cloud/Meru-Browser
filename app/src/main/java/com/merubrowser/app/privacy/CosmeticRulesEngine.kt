package com.merubrowser.app.privacy

import android.content.Context
import com.merubrowser.app.R
import com.merubrowser.app.model.PrivacySettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class CosmeticRulesEngine(context: Context) {

    @Volatile
    private var genericAdSelectors: List<String> = emptyList()

    @Volatile
    private var hostAdSelectors: Map<String, List<String>> = emptyMap()

    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val strictAnnoyanceSelectors = listOf(
        "[id*=\"cookie-banner\"]",
        "[class*=\"cookie-banner\"]",
        "[id*=\"consent-banner\"]",
        "[class*=\"sponsored-content\"]",
        "[data-ad-slot]",
        "[data-google-query-id]"
    )

    // Host-scoped AI summary / overview selectors so generic obfuscated classes
    // never hide organic Google Search dropdowns ("People also ask", accordions, etc.).
    private val googleAiSummarySelectors = listOf(
        "[data-attrid*=\"ai_overview\"]",
        "[data-attrid=\"SGE\"]",
        "[data-async-type=\"folsrch\"]",
        "[data-sge-container]"
    )

    private val bingAiSummarySelectors = listOf(
        "#b_sydConvCont",
        ".b_ans.b_ai_answer",
        "cib-serp"
    )

    private val ddgAiSummarySelectors = listOf(
        "[data-testid=\"ai-assist\"]",
        ".module--ai-chat"
    )

    private val braveAiSummarySelectors = listOf(
        "#llm-snippet",
        ".summarizer-card"
    )

    init {
        val appContext = context.applicationContext
        ioScope.launch {
            loadBaselineCosmetics(appContext)
        }
    }

    private fun loadBaselineCosmetics(context: Context) {
        val parsedGeneric = mutableListOf<String>()
        val parsedHost = mutableMapOf<String, MutableList<String>>()
        try {
            context.resources.openRawResource(R.raw.omni_baseline).bufferedReader().useLines { lines ->
                lines.forEach { rawLine ->
                    val line = rawLine.trim()
                    if (line.isEmpty() || line.startsWith("!") || line.startsWith("[")) return@forEach
                    when {
                        line.startsWith("##") -> {
                            val sel = line.removePrefix("##").trim()
                            if (sel.isNotEmpty()) parsedGeneric.add(sel)
                        }
                        line.contains("##") -> {
                            val idx = line.indexOf("##")
                            val domains = line.substring(0, idx).trim()
                            val sel = line.substring(idx + 2).trim()
                            if (domains.isNotEmpty() && sel.isNotEmpty()) {
                                domains.split(",").forEach { host ->
                                    val clean = host.trim().lowercase().removePrefix("www.")
                                    if (clean.isNotEmpty()) {
                                        parsedHost.getOrPut(clean) { mutableListOf() }.add(sel)
                                    }
                                }
                            }
                        }
                    }
                }
            }
            genericAdSelectors = parsedGeneric.toList()
            hostAdSelectors = parsedHost.mapValues { (_, list) -> list.toList() }
        } catch (_: Exception) {
            // Keep baseline selectors empty if raw resource cannot be read
        }
    }

    fun isSiteShieldsUp(pageHost: String, settings: PrivacySettings): Boolean {
        if (!settings.etpEnabled) return false
        val cleanHost = pageHost.trim().lowercase().removePrefix("www.")
        if (cleanHost.isEmpty()) return true
        val override = settings.siteOverrides.firstOrNull {
            val h = it.host.lowercase().removePrefix("www.")
            cleanHost == h || cleanHost.endsWith(".$h")
        }
        return override?.shieldsUp ?: true
    }

    fun shouldSpoofChromeUa(pageHost: String, settings: PrivacySettings): Boolean {
        val cleanHost = pageHost.trim().lowercase().removePrefix("www.")
        if (cleanHost.isEmpty()) return false
        val override = settings.siteOverrides.firstOrNull {
            val h = it.host.lowercase().removePrefix("www.")
            cleanHost == h || cleanHost.endsWith(".$h")
        }
        return override?.spoofChromeUa == true
    }

    fun buildCosmeticCss(pageHost: String, settings: PrivacySettings): String {
        val selectors = mutableListOf<String>()
        val cleanHost = pageHost.trim().lowercase().removePrefix("www.")
        if (isSiteShieldsUp(pageHost, settings)) {
            selectors.addAll(genericAdSelectors)
            if (settings.strictBlocking) {
                selectors.addAll(strictAnnoyanceSelectors)
            }
            if (cleanHost.isNotEmpty()) {
                val hostSnapshot = hostAdSelectors
                hostSnapshot.forEach { (domain, rules) ->
                    if (cleanHost == domain || cleanHost.endsWith(".$domain")) {
                        selectors.addAll(rules)
                    }
                }
            }
        }
        if (settings.blockAiSummaries && cleanHost.isNotEmpty()) {
            when {
                isGoogleSearchHost(cleanHost) -> selectors.addAll(googleAiSummarySelectors)
                cleanHost == "bing.com" || cleanHost.endsWith(".bing.com") -> selectors.addAll(bingAiSummarySelectors)
                cleanHost == "duckduckgo.com" || cleanHost.endsWith(".duckduckgo.com") -> selectors.addAll(ddgAiSummarySelectors)
                cleanHost == "search.brave.com" -> selectors.addAll(braveAiSummarySelectors)
            }
        }
        if (selectors.isEmpty()) return ""
        return selectors.distinct().joinToString(",") + "{display:none !important;}"
    }

    private fun isGoogleSearchHost(cleanHost: String): Boolean {
        return cleanHost == "google.com" ||
            cleanHost.startsWith("google.") ||
            cleanHost.contains(".google.")
    }
}
