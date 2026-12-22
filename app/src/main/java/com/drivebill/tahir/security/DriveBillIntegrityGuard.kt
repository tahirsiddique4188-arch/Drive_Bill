package com.drivebill.tahir.security

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import java.security.MessageDigest

object DriveBillIntegrityGuard {
    fun verify(context: Context): Boolean {
        val pkg = context.packageName
        if (!pkg.equals("com.drivebill.tahir", ignoreCase = true)) return false
        if (getSigningSha1(context).isBlank()) return false
        if (isDebuggerAttached(context)) return false
        if (isHookFrameworkPresent()) return false
        return true
    }

    private fun isDebuggerAttached(context: Context): Boolean {
        if (android.os.Debug.isDebuggerConnected() || android.os.Debug.waitingForDebugger()) return true
        val isDebugBuild = (context.applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) != 0
        return !com.drivebill.tahir.BuildConfig.DEBUG && isDebugBuild
    }

    private fun isHookFrameworkPresent(): Boolean {
        val suspicious = listOf("de.robv.android.xposed", "com.saurik.substrate", "frida")
        val stack = Throwable().stackTrace.joinToString(" ") { it.className.lowercase() }
        if (suspicious.any { stack.contains(it) }) return true
        val fridaPaths = listOf("/data/local/tmp/frida-server", "/data/local/tmp/re.frida.server")
        return fridaPaths.any { java.io.File(it).exists() }
    }

    @Suppress("DEPRECATION")
    fun getSigningSha1(context: Context): String {
        return try {
            val pm = context.packageManager
            val sigs = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val info = pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNING_CERTIFICATES)
                val s = info.signingInfo ?: return ""
                if (s.hasMultipleSigners()) s.apkContentsSigners else s.signingCertificateHistory
            } else {
                pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNATURES).signatures ?: emptyArray()
            }
            val cert = sigs.firstOrNull()?.toByteArray() ?: return ""
            MessageDigest.getInstance("SHA-1").digest(cert).joinToString(":") { "%02X".format(it) }
        } catch (_: Exception) {
            ""
        }
    }
}
