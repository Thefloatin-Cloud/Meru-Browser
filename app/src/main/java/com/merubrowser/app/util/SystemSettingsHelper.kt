package com.merubrowser.app.util

import android.app.LocaleManager
import android.app.role.RoleManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.LocaleList
import android.provider.Settings
import com.merubrowser.app.model.MeruAppIconStyle
import java.util.Locale

data class AppLanguageOption(
    val tag: String,
    val displayName: String,
    val nativeLabel: String
)

object SystemSettingsHelper {

    val supportedLanguages: List<AppLanguageOption> = listOf(
        AppLanguageOption("", "System Default", "Follow Android language"),
        AppLanguageOption("en", "English", "English"),
        AppLanguageOption("es", "Spanish", "Español"),
        AppLanguageOption("fr", "French", "Français"),
        AppLanguageOption("de", "German", "Deutsch"),
        AppLanguageOption("hi", "Hindi", "हिन्दी"),
        AppLanguageOption("ja", "Japanese", "日本語"),
        AppLanguageOption("ko", "Korean", "한국어"),
        AppLanguageOption("pt", "Portuguese", "Português"),
        AppLanguageOption("zh-Hans", "Chinese (Simplified)", "简体中文")
    )

    fun languageLabelForTag(tag: String): String {
        if (tag.isBlank()) return "System Default"
        supportedLanguages.firstOrNull { it.tag.equals(tag, ignoreCase = true) }?.let {
            return it.displayName
        }
        val locale = Locale.forLanguageTag(tag)
        return locale.getDisplayName(locale).replaceFirstChar { it.uppercase() }.ifBlank { tag }
    }

    private fun isActivityAliasPresent(pm: PackageManager, component: ComponentName): Boolean {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getActivityInfo(
                    component,
                    PackageManager.ComponentInfoFlags.of(PackageManager.MATCH_DISABLED_COMPONENTS.toLong())
                )
            } else {
                @Suppress("DEPRECATION")
                pm.getActivityInfo(component, PackageManager.MATCH_DISABLED_COMPONENTS)
            }
            true
        }.getOrDefault(false)
    }

    fun getActiveAppIconStyle(context: Context, fallback: MeruAppIconStyle): MeruAppIconStyle {
        return runCatching {
            val pm = context.packageManager
            for (style in MeruAppIconStyle.entries) {
                val component = ComponentName(context, style.aliasClassName)
                if (!isActivityAliasPresent(pm, component)) continue
                val state = runCatching {
                    pm.getComponentEnabledSetting(component)
                }.getOrDefault(PackageManager.COMPONENT_ENABLED_STATE_DEFAULT)
                if (state == PackageManager.COMPONENT_ENABLED_STATE_ENABLED) {
                    return@runCatching style
                }
            }
            fallback
        }.getOrDefault(fallback)
    }

    /**
     * Switches launcher icon via Android activity-alias safely:
     * 1) Verifies the target alias exists in the manifest before enabling it.
     * 2) Enables the target alias first (with DONT_KILL_APP) so the app never has zero launcher aliases.
     * 3) Disables each other present alias independently (with DONT_KILL_APP) so one error never aborts cleanup.
     */
    fun applyAppIconStyle(context: Context, target: MeruAppIconStyle): Boolean {
        return runCatching {
            val pm = context.packageManager
            val targetComponent = ComponentName(context, target.aliasClassName)
            if (!isActivityAliasPresent(pm, targetComponent)) {
                return@runCatching false
            }
            pm.setComponentEnabledSetting(
                targetComponent,
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                PackageManager.DONT_KILL_APP
            )
            MeruAppIconStyle.entries
                .filter { it != target }
                .forEach { other ->
                    runCatching {
                        val otherComponent = ComponentName(context, other.aliasClassName)
                        if (isActivityAliasPresent(pm, otherComponent)) {
                            pm.setComponentEnabledSetting(
                                otherComponent,
                                PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                                PackageManager.DONT_KILL_APP
                            )
                        }
                    }
                }
            true
        }.getOrDefault(false)
    }

    fun isDefaultBrowser(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roleManager = context.getSystemService(RoleManager::class.java)
            if (roleManager != null && roleManager.isRoleAvailable(RoleManager.ROLE_BROWSER)) {
                return runCatching { roleManager.isRoleHeld(RoleManager.ROLE_BROWSER) }.getOrDefault(false)
            }
        }
        val browserIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com")).apply {
            addCategory(Intent.CATEGORY_BROWSABLE)
        }
        val resolved = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.resolveActivity(
                    browserIntent,
                    PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong())
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.resolveActivity(browserIntent, PackageManager.MATCH_DEFAULT_ONLY)
            }
        }.getOrNull()
        return resolved?.activityInfo?.packageName == context.packageName
    }

    fun createDefaultBrowserPickerIntent(context: Context): Intent {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roleManager = context.getSystemService(RoleManager::class.java)
            if (roleManager != null && roleManager.isRoleAvailable(RoleManager.ROLE_BROWSER)) {
                return roleManager.createRequestRoleIntent(RoleManager.ROLE_BROWSER)
            }
        }
        return Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS)
    }

    fun getCurrentAppLanguageTag(context: Context, fallbackTag: String): String {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val lm = context.getSystemService(LocaleManager::class.java)
            val locales = runCatching { lm?.applicationLocales }.getOrNull()
            if (locales != null) {
                return if (locales.isEmpty) "" else locales[0].toLanguageTag()
            }
        }
        return fallbackTag
    }

    fun applyAppLanguage(context: Context, languageTag: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching {
                val lm = context.getSystemService(LocaleManager::class.java)
                val targetList = if (languageTag.isBlank()) {
                    LocaleList.getEmptyLocaleList()
                } else {
                    LocaleList.forLanguageTags(languageTag)
                }
                lm?.applicationLocales = targetList
            }
        } else {
            runCatching {
                val locale = if (languageTag.isBlank()) {
                    Locale.getDefault()
                } else {
                    Locale.forLanguageTag(languageTag)
                }
                Locale.setDefault(locale)
                val config = context.resources.configuration
                config.setLocale(locale)
                @Suppress("DEPRECATION")
                context.resources.updateConfiguration(config, context.resources.displayMetrics)
            }
        }
    }

    fun openSystemAppLanguageSettings(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val intent = Intent(Settings.ACTION_APP_LOCALE_SETTINGS).apply {
                data = Uri.fromParts("package", context.packageName, null)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (runCatching { context.startActivity(intent); true }.getOrDefault(false)) {
                return true
            }
        }
        val fallback = Intent(Settings.ACTION_LOCALE_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching { context.startActivity(fallback); true }.getOrDefault(false)
    }
}
