package moe.shizuku.manager.authorization

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import moe.shizuku.manager.utils.Logger.LOGGER
import java.security.MessageDigest

object SignatureVerifier {

    private const val PREF_NAME = "shizuku_ultra_sig_hashes"

    private fun prefs(context: Context) = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)

    @Suppress("DEPRECATION")
    fun computeSha256(context: Context, packageName: String): String? {
        return runCatching {
            val pm = context.packageManager
            val certBytes = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val info = pm.getPackageInfo(packageName, PackageManager.GET_SIGNING_CERTIFICATES)
                val signingInfo = info.signingInfo ?: return null
                val sigs = if (signingInfo.hasMultipleSigners()) {
                    signingInfo.apkContentsSigners
                } else {
                    signingInfo.signingCertificateHistory
                }
                sigs?.firstOrNull()?.toByteArray()
            } else {
                val info = pm.getPackageInfo(packageName, PackageManager.GET_SIGNATURES)
                info.signatures?.firstOrNull()?.toByteArray()
            } ?: return null

            val digest = MessageDigest.getInstance("SHA-256").digest(certBytes)
            digest.joinToString("") { "%02x".format(it) }
        }.getOrNull()
    }

    fun record(context: Context, packageName: String) {
        val hash = computeSha256(context, packageName) ?: return
        prefs(context).edit().putString(packageName, hash).apply()
    }

    fun remove(context: Context, packageName: String) {
        prefs(context).edit().remove(packageName).apply()
    }

    fun verifyAllGranted(context: Context): Int {
        var revoked = 0
        runCatching {
            val store = prefs(context)
            AuthorizationManager.getPackages().forEach { pi ->
                val ai = pi.applicationInfo ?: return@forEach
                val pkg = pi.packageName
                if (!AuthorizationManager.granted(pkg, ai.uid)) return@forEach
                val current = computeSha256(context, pkg) ?: return@forEach
                val saved = store.getString(pkg, null)
                if (saved == null) {
                    store.edit().putString(pkg, current).apply()
                } else if (saved != current) {
                    LOGGER.w("Signature changed for $pkg, revoking authorization")
                    AuthorizationManager.revoke(pkg, ai.uid)
                    store.edit().remove(pkg).apply()
                    revoked++
                }
            }
        }
        return revoked
    }
}
