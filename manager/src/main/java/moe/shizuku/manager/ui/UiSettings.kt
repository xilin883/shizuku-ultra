package moe.shizuku.manager.ui

import android.os.Build
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import moe.shizuku.manager.ShizukuSettings
import moe.shizuku.manager.app.ThemeHelper

object UiSettings {
    private const val KEY_ENABLE_BLUR = "ui_enable_blur"
    private const val KEY_ENABLE_FLOATING_BOTTOM_BAR = "ui_enable_floating_bottom_bar"
    private const val KEY_ENABLE_NAV_BADGE = "ui_enable_nav_badge"
    private const val KEY_PAGE_SCALE = "ui_page_scale"
    private const val KEY_WEBVIEW_DEBUG = "ui_webview_debug"
    private const val KEY_ADB_ROOT = "root_adb_root"

    private val prefs get() = ShizukuSettings.getPreferences()

    var nightMode by mutableIntStateOf(ShizukuSettings.getNightMode())
        private set

    var useSystemColor by mutableStateOf(ThemeHelper.isUsingSystemColor())
        private set

    private val supportsModernEffects: Boolean
        get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    var enableBlur by mutableStateOf(prefs.getBoolean(KEY_ENABLE_BLUR, supportsModernEffects))
        private set

    var enableFloatingBottomBar by mutableStateOf(
        prefs.getBoolean(KEY_ENABLE_FLOATING_BOTTOM_BAR, supportsModernEffects)
    )
        private set

    var enableNavBadge by mutableStateOf(prefs.getBoolean(KEY_ENABLE_NAV_BADGE, true))
        private set

    var pageScale by mutableFloatStateOf(prefs.getFloat(KEY_PAGE_SCALE, 1.0f))
        private set

    var webViewDebug by mutableStateOf(prefs.getBoolean(KEY_WEBVIEW_DEBUG, false))
        private set

    var adbRootEnabled by mutableStateOf(prefs.getBoolean(KEY_ADB_ROOT, false))
        private set

    fun updateNightMode(mode: Int) {
        nightMode = mode
        prefs.edit().putInt(ShizukuSettings.NIGHT_MODE, mode).apply()
        AppCompatDelegate.setDefaultNightMode(mode)
    }

    fun updateUseSystemColor(enabled: Boolean) {
        useSystemColor = enabled
        prefs.edit().putBoolean(ThemeHelper.KEY_USE_SYSTEM_COLOR, enabled).apply()
    }

    fun updateEnableBlur(enabled: Boolean) {
        enableBlur = enabled
        prefs.edit().putBoolean(KEY_ENABLE_BLUR, enabled).apply()
    }

    fun updateEnableFloatingBottomBar(enabled: Boolean) {
        enableFloatingBottomBar = enabled
        prefs.edit().putBoolean(KEY_ENABLE_FLOATING_BOTTOM_BAR, enabled).apply()
    }

    fun updateEnableNavBadge(enabled: Boolean) {
        enableNavBadge = enabled
        prefs.edit().putBoolean(KEY_ENABLE_NAV_BADGE, enabled).apply()
    }

    fun updatePageScale(scale: Float) {
        val clamped = scale.coerceIn(0.8f, 1.1f)
        pageScale = clamped
        prefs.edit().putFloat(KEY_PAGE_SCALE, clamped).apply()
    }

    fun updateWebViewDebug(enabled: Boolean) {
        webViewDebug = enabled
        prefs.edit().putBoolean(KEY_WEBVIEW_DEBUG, enabled).apply()
    }

    fun updateAdbRootEnabled(enabled: Boolean) {
        adbRootEnabled = enabled
        prefs.edit().putBoolean(KEY_ADB_ROOT, enabled).apply()
    }
}
