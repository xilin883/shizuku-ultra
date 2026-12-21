package moe.shizuku.manager.utils

import android.content.Context
import moe.shizuku.manager.authorization.AuthorizationManager
import moe.shizuku.manager.module.ModuleManager
import moe.shizuku.manager.ui.UiSettings
import org.json.JSONArray
import org.json.JSONObject
import rikka.shizuku.Shizuku

data class RestoreSummary(
    val settingsRestored: Boolean,
    val modulesRestored: Int,
    val appsRestored: Int
)

object BackupManager {

    private const val BACKUP_VERSION = 1

    fun exportJson(context: Context): String {
        val root = JSONObject()
        root.put("version", BACKUP_VERSION)
        root.put("timestamp", System.currentTimeMillis())

        val settings = JSONObject().apply {
            put("nightMode", UiSettings.nightMode)
            put("useSystemColor", UiSettings.useSystemColor)
            put("enableBlur", UiSettings.enableBlur)
            put("enableFloatingBottomBar", UiSettings.enableFloatingBottomBar)
            put("enableNavBadge", UiSettings.enableNavBadge)
            put("pageScale", UiSettings.pageScale.toDouble())
            put("webViewDebug", UiSettings.webViewDebug)
            put("tapjackingProtection", UiSettings.tapjackingProtection)
            put("statusNotification", UiSettings.statusNotification)
            put("legacyRishEnabled", UiSettings.legacyRishEnabled)
            put("rishLogEnabled", UiSettings.rishLogEnabled)
            put("restrictNewProcess", UiSettings.restrictNewProcess)
            put("verifyAppSignature", UiSettings.verifyAppSignature)
            put("verboseLogEnabled", UiSettings.verboseLogEnabled)
            put("developerMode", UiSettings.developerMode)
        }
        root.put("settings", settings)

        val modulesObj = JSONObject()
        ModuleManager.listModules(context).forEach { mod ->
            modulesObj.put(mod.id, mod.enabled)
        }
        root.put("modules", modulesObj)

        val grantedArray = JSONArray()
        if (runCatching { Shizuku.pingBinder() }.getOrDefault(false)) {
            runCatching {
                AuthorizationManager.getPackages().forEach { pi ->
                    val ai = pi.applicationInfo ?: return@forEach
                    if (AuthorizationManager.granted(pi.packageName, ai.uid)) {
                        grantedArray.put(pi.packageName)
                    }
                }
            }
        }
        root.put("authorizedPackages", grantedArray)

        return root.toString(2)
    }

    fun importJson(context: Context, jsonText: String): Result<RestoreSummary> {
        return runCatching {
            val root = JSONObject(jsonText)
            var settingsRestored = false

            root.optJSONObject("settings")?.let { s ->
                if (s.has("nightMode")) UiSettings.updateNightMode(s.optInt("nightMode", UiSettings.nightMode))
                if (s.has("useSystemColor")) UiSettings.updateUseSystemColor(s.optBoolean("useSystemColor"))
                if (s.has("enableBlur")) UiSettings.updateEnableBlur(s.optBoolean("enableBlur"))
                if (s.has("enableFloatingBottomBar")) UiSettings.updateEnableFloatingBottomBar(s.optBoolean("enableFloatingBottomBar"))
                if (s.has("enableNavBadge")) UiSettings.updateEnableNavBadge(s.optBoolean("enableNavBadge"))
                if (s.has("pageScale")) UiSettings.updatePageScale(s.optDouble("pageScale", 1.0).toFloat())
                if (s.has("webViewDebug")) UiSettings.updateWebViewDebug(s.optBoolean("webViewDebug"))
                if (s.has("tapjackingProtection")) UiSettings.updateTapjackingProtection(s.optBoolean("tapjackingProtection", true))
                if (s.has("statusNotification")) UiSettings.updateStatusNotification(s.optBoolean("statusNotification", true))
                if (s.has("legacyRishEnabled")) UiSettings.updateLegacyRishEnabled(s.optBoolean("legacyRishEnabled", true))
                if (s.has("rishLogEnabled")) UiSettings.updateRishLogEnabled(s.optBoolean("rishLogEnabled", false))
                if (s.has("restrictNewProcess")) UiSettings.updateRestrictNewProcess(s.optBoolean("restrictNewProcess", false))
                if (s.has("verifyAppSignature")) UiSettings.updateVerifyAppSignature(s.optBoolean("verifyAppSignature", true))
                if (s.has("verboseLogEnabled")) UiSettings.updateVerboseLogEnabled(s.optBoolean("verboseLogEnabled", false))
                if (s.has("developerMode")) UiSettings.updateDeveloperMode(s.optBoolean("developerMode", false))
                settingsRestored = true
            }

            var modulesRestored = 0
            root.optJSONObject("modules")?.let { modsJson ->
                val installed = ModuleManager.listModules(context)
                installed.forEach { mod ->
                    if (modsJson.has(mod.id)) {
                        ModuleManager.setModuleEnabled(mod, modsJson.optBoolean(mod.id, mod.enabled))
                        modulesRestored++
                    }
                }
            }

            var appsRestored = 0
            val grantedArray = root.optJSONArray("authorizedPackages")
            if (grantedArray != null && runCatching { Shizuku.pingBinder() }.getOrDefault(false)) {
                val targetSet = mutableSetOf<String>()
                for (i in 0 until grantedArray.length()) {
                    val pkg = grantedArray.optString(i).trim()
                    if (pkg.isNotEmpty()) targetSet.add(pkg)
                }
                if (targetSet.isNotEmpty()) {
                    runCatching {
                        AuthorizationManager.getPackages().forEach { pi ->
                            val ai = pi.applicationInfo ?: return@forEach
                            if (pi.packageName in targetSet && !AuthorizationManager.granted(pi.packageName, ai.uid)) {
                                AuthorizationManager.grant(pi.packageName, ai.uid)
                                appsRestored++
                            }
                        }
                    }
                }
            }

            RestoreSummary(
                settingsRestored = settingsRestored,
                modulesRestored = modulesRestored,
                appsRestored = appsRestored
            )
        }
    }
}
