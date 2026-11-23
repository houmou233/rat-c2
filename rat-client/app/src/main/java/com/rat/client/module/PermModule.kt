package com.rat.client.module

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import org.json.JSONObject

/** 权限诊断：把你关心的每个权限的授予状态打出来，一眼看缺哪个 */
class PermModule(private val ctx: Context) : Module {
    private val perms = listOf(
        "android.permission.ACCESS_FINE_LOCATION",
        "android.permission.ACCESS_COARSE_LOCATION",
        "android.permission.ACCESS_BACKGROUND_LOCATION",
        "android.permission.CAMERA",
        "android.permission.RECORD_AUDIO",
        "android.permission.READ_SMS",
        "android.permission.RECEIVE_SMS",
        "android.permission.READ_CALL_LOG",
        "android.permission.READ_CONTACTS",
        "android.permission.READ_PHONE_STATE",
        "android.permission.READ_EXTERNAL_STORAGE",
        "android.permission.WRITE_EXTERNAL_STORAGE",
        "android.permission.READ_MEDIA_IMAGES",
        "android.permission.READ_MEDIA_VIDEO",
    )

    override fun commands() = listOf("perm")

    override suspend fun handle(cmd: String, args: JSONObject): JSONObject {
        val you = JSONObject()
        val missing = mutableListOf<String>()
        for (p in perms) {
            val g = ContextCompat.checkSelfPermission(ctx, p) == PackageManager.PERMISSION_GRANTED
            you.put(p.substringAfterLast('.'), g)
            if (!g) missing.add(p.substringAfterLast('.'))
        }
        // 所有文件访问（特殊权限）
        try {
            if (Build.VERSION.SDK_INT >= 30) {
                val allFiles = android.os.Environment.isExternalStorageManager()
                you.put("ALL_FILES", allFiles)
                if (!allFiles && "ALL_FILES" !in missing) missing.add("ALL_FILES")
            }
        } catch (_: Throwable) {}
        // 无障碍是否开启
        val accOn = isAccessibilityEnabled()
        you.put("ACCESSIBILITY", accOn)
        if (!accOn) missing.add("ACCESSIBILITY")
        // 是否设备管理员
        try {
            val dpm = ctx.getSystemService(android.app.admin.DevicePolicyManager::class.java)
            val admin = android.content.ComponentName(ctx, com.rat.client.admin.AdminReceiver::class.java)
            you.put("DEVICE_ADMIN", dpm.isAdminActive(admin))
        } catch (_: Throwable) {}
        return JSONObject().put("ok", true).put("data", you).put("missing", missing)
    }

    private fun isAccessibilityEnabled(): Boolean {
        return try {
            val am = ctx.getSystemService(Context.ACCESSIBILITY_SERVICE)
                    as android.view.accessibility.AccessibilityManager
            am.getEnabledAccessibilityServiceList(
                android.accessibilityservice.AccessibilityServiceInfo.FEEDBACK_ALL_MASK
            ).any { it.resolveInfo.serviceInfo.packageName == ctx.packageName }
        } catch (_: Throwable) { false }
    }
}
