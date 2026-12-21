package moe.shizuku.manager.shell

import android.content.Context
import android.content.Intent
import android.os.IBinder
import android.os.Parcel
import moe.shizuku.manager.ui.UiSettings
import moe.shizuku.manager.utils.Logger.LOGGER
import rikka.shizuku.Shizuku

object ShellBinderRequestHandler {

    fun handleRequest(context: Context, intent: Intent): Boolean {
        if (intent.action != "rikka.shizuku.intent.action.REQUEST_BINDER") {
            return false
        }

        val detail = intent.getStringExtra("package") ?: "rish client"
        if (!UiSettings.legacyRishEnabled) {
            LOGGER.w("REQUEST_BINDER rejected: legacy rish disabled")
            if (UiSettings.rishLogEnabled) {
                RishLogManager.append(context, "BLOCKED", "$detail (legacy rish disabled)")
            }
            return false
        }

        val binder = intent.getBundleExtra("data")?.getBinder("binder") ?: run {
            if (UiSettings.rishLogEnabled) {
                RishLogManager.append(context, "INVALID", "$detail (missing binder)")
            }
            return false
        }
        val shizukuBinder = Shizuku.getBinder()
        if (shizukuBinder == null) {
            LOGGER.w("Binder not received or Shizuku service not running")
        }

        val data = Parcel.obtain()
        return try {
            data.writeStrongBinder(shizukuBinder)
            data.writeString(context.applicationInfo.sourceDir)
            binder.transact(1, data, null, IBinder.FLAG_ONEWAY)
            if (UiSettings.rishLogEnabled) {
                val status = if (shizukuBinder != null) "ALLOWED" else "NO_BINDER"
                RishLogManager.append(context, status, detail)
            }
            true
        } catch (e: Throwable) {
            e.printStackTrace()
            if (UiSettings.rishLogEnabled) {
                RishLogManager.append(context, "ERROR", "$detail (${e.message ?: e.javaClass.simpleName})")
            }
            false
        } finally {
            data.recycle()
        }
    }
}
