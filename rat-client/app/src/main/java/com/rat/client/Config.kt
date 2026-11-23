package com.rat.client

/**
 * ★★★ 改这里：你的 C2 服务器地址 ★★★
 */
object Config {
    const val SERVER_HOST = "your-server-ip"
    const val SERVER_PORT = 8080
    const val WS_URL = "ws://$SERVER_HOST:$SERVER_PORT"
}
