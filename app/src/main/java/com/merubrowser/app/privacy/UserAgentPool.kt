package com.merubrowser.app.privacy

import com.merubrowser.app.model.PrivacySettings
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.random.Random

data class UserAgentProfile(
    val id: String,
    val label: String,
    val userAgent: String
)

object UserAgentPool {

    val profiles: List<UserAgentProfile> = listOf(
        UserAgentProfile(
            id = "pixel9_chrome",
            label = "Pixel 9 · Chrome 135",
            userAgent = "Mozilla/5.0 (Linux; Android 15; Pixel 9) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/135.0.0.0 Mobile Safari/537.36"
        ),
        UserAgentProfile(
            id = "s25_chrome",
            label = "Galaxy S25 · Chrome 134",
            userAgent = "Mozilla/5.0 (Linux; Android 15; SM-S931B) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/134.0.0.0 Mobile Safari/537.36"
        ),
        UserAgentProfile(
            id = "pixel8_firefox",
            label = "Android 14 · Firefox 137",
            userAgent = "Mozilla/5.0 (Android 14; Mobile; rv:137.0) Gecko/137.0 Firefox/137.0"
        ),
        UserAgentProfile(
            id = "s24_samsung",
            label = "Galaxy S24 · Samsung Internet 27",
            userAgent = "Mozilla/5.0 (Linux; Android 14; SM-S921B) AppleWebKit/537.36 (KHTML, like Gecko) SamsungBrowser/27.0 Chrome/125.0.0.0 Mobile Safari/537.36"
        ),
        UserAgentProfile(
            id = "android15_firefox",
            label = "Android 15 · Firefox 138",
            userAgent = "Mozilla/5.0 (Android 15; Mobile; rv:138.0) Gecko/138.0 Firefox/138.0"
        ),
        UserAgentProfile(
            id = "oneplus13_chrome",
            label = "OnePlus 13 · Chrome 135",
            userAgent = "Mozilla/5.0 (Linux; Android 15; CPH2655) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/135.0.0.0 Mobile Safari/537.36"
        ),
        UserAgentProfile(
            id = "generic_k_chrome",
            label = "Android 10 · Chrome 135 (Reduced)",
            userAgent = "Mozilla/5.0 (Linux; Android 10; K) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/135.0.0.0 Mobile Safari/537.36"
        ),
        UserAgentProfile(
            id = "pixel8a_edge",
            label = "Pixel 8a · Edge Mobile 134",
            userAgent = "Mozilla/5.0 (Linux; Android 14; Pixel 8a) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/134.0.0.0 Mobile Safari/537.36 EdgA/134.0.3124.85"
        )
    )

    fun todayDateKey(): String {
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    }

    fun profileById(id: String?): UserAgentProfile? {
        if (id.isNullOrBlank()) return null
        return profiles.firstOrNull { it.id == id }
    }

    fun activeProfile(privacy: PrivacySettings): UserAgentProfile {
        return profileById(privacy.activeRandomUaId) ?: profiles.first()
    }

    fun getActiveUserAgent(privacy: PrivacySettings): String {
        return activeProfile(privacy).userAgent
    }

    fun pickNextProfile(excludeId: String?): UserAgentProfile {
        val candidates = profiles.filterNot { it.id == excludeId }
        val pool = candidates.ifEmpty { profiles }
        return pool[Random.nextInt(pool.size)]
    }

    /**
     * Ensures the daily User-Agent profile is initialized and rotated once per calendar day
     * when randomizeUserAgent is enabled. Returns updated PrivacySettings if a change occurred.
     */
    fun ensureDailyRotation(privacy: PrivacySettings): PrivacySettings {
        if (!privacy.randomizeUserAgent) return privacy
        val today = todayDateKey()
        val currentValid = profileById(privacy.activeRandomUaId) != null
        if (currentValid && privacy.randomUaRotatedDate == today) {
            return privacy
        }
        val next = pickNextProfile(excludeId = privacy.activeRandomUaId)
        return privacy.copy(
            activeRandomUaId = next.id,
            randomUaRotatedDate = today
        )
    }

    fun rotateNow(privacy: PrivacySettings): PrivacySettings {
        val next = pickNextProfile(excludeId = privacy.activeRandomUaId)
        return privacy.copy(
            activeRandomUaId = next.id,
            randomUaRotatedDate = todayDateKey()
        )
    }
}
