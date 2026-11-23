package com.rat.client.net

import android.os.Handler
import android.os.Looper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class Connection(
    private val dispatcher: Dispatcher,
    private val url: String,
    private val deviceId: String
) {
    private val client = OkHttpClient.Builder()
        .pingInterval(30, TimeUnit.SECONDS)
        .build()
    private var ws: WebSocket? = null

    fun start() {
        val req = Request.Builder().url(url).build()
        ws = client.newWebSocket(req, object : WebSocketListener() {
            override fun onOpen(w: WebSocket, r: Response) {
                val hello = JSONObject()
                    .put("hello", deviceId)
                    .put("info", JSONObject()
                        .put("brand", android.os.Build.BRAND)
                        .put("model", android.os.Build.MODEL)
                        .put("android", android.os.Build.VERSION.RELEASE))
                w.send(hello.toString())
            }
            override fun onMessage(w: WebSocket, text: String) {
                try {
                    val msg = JSONObject(text)
                    val id = msg.optString("id")
                    val cmd = msg.optString("cmd")
                    val args = msg.optJSONObject("args") ?: JSONObject()
                    CoroutineScope(Dispatchers.IO).launch {
                        val res = dispatcher.dispatch(cmd, args)
                        w.send(JSONObject().put("id", id)
                            .put("cmd", cmd).put("result", res).toString())
                    }
                } catch (_: Exception) {}
            }
            override fun onFailure(w: WebSocket, t: Throwable, r: Response?) {
                // 断线重连
                Handler(Looper.getMainLooper()).postDelayed({ start() }, 5000)
            }
        })
    }
}
