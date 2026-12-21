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
    private const val KEY_TAPJACKING_PROTECTION = "security_tapjacking_protection"
    private const val KEY_STATUS_NOTIFICATION = "ui_status_notification"
    private const val KEY_LEGACY_RISH_ENABLED = "rish_legacy_enabled"
    private const val KEY_RISH_LOG_ENABLED = "rish_log_enabled"
    private const val KEY_RESTRICT_NEW_PROCESS = "security_restrict_new_process"
    private const val KEY_VERIFY_APP_SIGNATURE = "security_verify_app_signature"
    private const val KEY_VERBOSE_LOG_ENABLED = "debug_verbose_log_enabled"
    private const val KEY_DEVELOPER_MODE = "debug_developer_mode"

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

    var tapjackingProtection by mutableStateOf(prefs.getBoolean(KEY_TAPJACKING_PROTECTION, true))
        private set

    var statusNotification by mutableStateOf(prefs.getBoolean(KEY_STATUS_NOTIFICATION, true))
        private set

    var legacyRishEnabled by mutableStateOf(prefs.getBoolean(KEY_LEGACY_RISH_ENABLED, true))
        private set

    var rishLogEnabled by mutableStateOf(prefs.getBoolean(KEY_RISH_LOG_ENABLED, false))
        private set

    var restrictNewProcess by mutableStateOf(prefs.getBoolean(KEY_RESTRICT_NEW_PROCESS, false))
        private set

    var verifyAppSignature by mutableStateOf(prefs.getBoolean(KEY_VERIFY_APP_SIGNATURE, true))
        private set

    var verboseLogEnabled by mutableStateOf(prefs.getBoolean(KEY_VERBOSE_LOG_ENABLED, false))
        private set

    var developerMode by mutableStateOf(prefs.getBoolean(KEY_DEVELOPER_MODE, false))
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

    fun updateTapjackingProtection(enabled: Boolean) {
        tapjackingProtection = enabled
        prefs.edit().putBoolean(KEY_TAPJACKING_PROTECTION, enabled).apply()
    }

    fun updateStatusNotification(enabled: Boolean) {
        statusNotification = enabled
        prefs.edit().putBoolean(KEY_STATUS_NOTIFICATION, enabled).apply()
    }

    fun updateLegacyRishEnabled(enabled: Boolean) {
        legacyRishEnabled = enabled
        prefs.edit().putBoolean(KEY_LEGACY_RISH_ENABLED, enabled).apply()
    }

    fun updateRishLogEnabled(enabled: Boolean) {
        rishLogEnabled = enabled
        prefs.edit().putBoolean(KEY_RISH_LOG_ENABLED, enabled).apply()
    }

    fun updateRestrictNewProcess(enabled: Boolean) {
        restrictNewProcess = enabled
        prefs.edit().putBoolean(KEY_RESTRICT_NEW_PROCESS, enabled).apply()
    }

    fun updateVerifyAppSignature(enabled: Boolean) {
        verifyAppSignature = enabled
        prefs.edit().putBoolean(KEY_VERIFY_APP_SIGNATURE, enabled).apply()
    }

    fun updateVerboseLogEnabled(enabled: Boolean) {
        verboseLogEnabled = enabled
        prefs.edit().putBoolean(KEY_VERBOSE_LOG_ENABLED, enabled).apply()
    }

    fun updateDeveloperMode(enabled: Boolean) {
        developerMode = enabled
        prefs.edit().putBoolean(KEY_DEVELOPER_MODE, enabled).apply()
    }
}
