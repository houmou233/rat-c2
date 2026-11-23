package com.rat.client.net

import com.rat.client.module.Module
import org.json.JSONObject

class Dispatcher {
    private val modules = mutableMapOf<String, Module>()

    fun register(vararg mods: Module) {
        mods.forEach { m -> m.commands().forEach { modules[it] = m } }
    }

    suspend fun dispatch(cmd: String, args: JSONObject): JSONObject {
        val mod = modules[cmd]
            ?: return JSONObject().put("ok", false).put("error", "unknown: $cmd")
        return try {
            mod.handle(cmd, args)
        } catch (e: Exception) {
            JSONObject().put("ok", false).put("error", e.message ?: "err")
        }
    }
}
