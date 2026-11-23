package com.rat.client.module

import android.content.Context
import android.os.Build
import android.provider.Settings
import org.json.JSONObject

class InfoModule(private val ctx: Context) : Module {
    override fun commands() = listOf("info")
    override suspend fun handle(cmd: String, args: JSONObject): JSONObject {
        return JSONObject().put("ok", true).put("data", JSONObject()
            .put("model", Build.MODEL)
            .put("brand", Build.BRAND)
            .put("device", Build.DEVICE)
            .put("android", Build.VERSION.RELEASE)
            .put("sdk", Build.VERSION.SDK_INT)
            .put("androidId", Settings.Secure.getString(
                ctx.contentResolver, Settings.Secure.ANDROID_ID)))
    }
}
