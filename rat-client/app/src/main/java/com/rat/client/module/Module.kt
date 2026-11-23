package com.rat.client.module

import org.json.JSONObject

interface Module {
    fun commands(): List<String>
    suspend fun handle(cmd: String, args: JSONObject): JSONObject
}
