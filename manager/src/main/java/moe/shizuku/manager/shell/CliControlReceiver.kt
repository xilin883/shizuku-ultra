package moe.shizuku.manager.shell

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import moe.shizuku.manager.authorization.AuthorizationManager
import moe.shizuku.manager.module.ModuleManager
import moe.shizuku.manager.ui.UiSettings
import moe.shizuku.manager.utils.Logger.LOGGER
import rikka.shizuku.Shizuku

class CliControlReceiver : BroadcastReceiver() {

    companion object {
        const val ACTION_CLI = "xilin.shizuku.ultra.action.CLI"
    }

    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != ACTION_CLI) return
        if (!UiSettings.developerMode) {
            LOGGER.w("CLI command ignored: developer mode is disabled")
            return
        }

        val cmd = intent.getStringExtra("cmd")?.trim() ?: return
        val pkg = intent.getStringExtra("pkg")?.trim()
        val moduleId = intent.getStringExtra("id")?.trim()

        val pending = goAsync()
        Thread {
            try {
                when (cmd) {
                    "status" -> {
                        val running = runCatching { Shizuku.pingBinder() }.getOrDefault(false)
                        val uid = if (running) runCatching { Shizuku.getUid() }.getOrDefault(-1) else -1
                        LOGGER.i("CLI status: running=$running uid=$uid restrictNewProcess=${UiSettings.restrictNewProcess}")
                        if (UiSettings.rishLogEnabled) {
                            RishLogManager.append(context, "CLI", "status running=$running uid=$uid")
                        }
                    }
                    "list_modules" -> {
                        val summary = ModuleManager.listModules(context)
                            .joinToString(", ") { "${it.id}=${if (it.enabled) "on" else "off"}" }
                        LOGGER.i("CLI modules: $summary")
                    }
                    "enable_module", "disable_module" -> {
                        if (moduleId.isNullOrEmpty()) return@Thread
                        val target = ModuleManager.listModules(context).firstOrNull { it.id == moduleId }
                        if (target != null) {
                            ModuleManager.setModuleEnabled(target, cmd == "enable_module")
                            LOGGER.i("CLI $cmd: $moduleId")
                        }
                    }
                    "grant", "revoke" -> {
                        if (pkg.isNullOrEmpty() || !runCatching { Shizuku.pingBinder() }.getOrDefault(false)) {
                            return@Thread
                        }
                        val pi = AuthorizationManager.getPackages().firstOrNull { it.packageName == pkg }
                        val ai = pi?.applicationInfo ?: return@Thread
                        if (cmd == "grant") {
                            AuthorizationManager.grant(pkg, ai.uid)
                        } else {
                            AuthorizationManager.revoke(pkg, ai.uid)
                        }
                        LOGGER.i("CLI $cmd: $pkg")
                    }
                    else -> {
                        LOGGER.w("CLI unknown cmd: $cmd")
                    }
                }
            } catch (tr: Throwable) {
                LOGGER.w(tr, "CLI error for cmd=$cmd")
            } finally {
                pending.finish()
            }
        }.start()
    }
}
