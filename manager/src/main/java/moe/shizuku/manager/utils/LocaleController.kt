package moe.shizuku.manager.utils

import android.os.Build
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import moe.shizuku.manager.ShizukuSettings
import rikka.material.app.LocaleDelegate
import java.util.Locale

object LocaleController {

    const val SYSTEM = "SYSTEM"

    fun currentTag(): String {
        val tag = ShizukuSettings.getPreferences()?.getString(ShizukuSettings.LANGUAGE, SYSTEM)
        return if (tag.isNullOrEmpty()) SYSTEM else tag
    }

    fun applyStoredLocale() {
        applyLocale(currentTag(), persist = false)
    }

    fun applyLocale(tag: String, persist: Boolean = true) {
        val normalized = if (tag.isBlank()) SYSTEM else tag
        if (persist) {
            ShizukuSettings.getPreferences()
                .edit()
                .putString(ShizukuSettings.LANGUAGE, normalized)
                .apply()
        }

        val locale = if (normalized == SYSTEM) {
            LocaleDelegate.systemLocale ?: systemLocale()
        } else {
            Locale.forLanguageTag(normalized.replace('_', '-'))
        }
        LocaleDelegate.defaultLocale = locale

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val appLocales = if (normalized == SYSTEM) {
                LocaleListCompat.getEmptyLocaleList()
            } else {
                LocaleListCompat.forLanguageTags(normalized.replace('_', '-'))
            }
            AppCompatDelegate.setApplicationLocales(appLocales)
        }
    }

    private fun systemLocale(): Locale {
        return android.content.res.Resources.getSystem().configuration.locales[0]
    }
}
