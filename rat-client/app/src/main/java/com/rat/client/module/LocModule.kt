package com.rat.client.module

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Looper
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

/**
 * 定位模块——防崩版
 * 用 IO 线程阻塞等待 + 全 catch Throwable，避免协程续体在主线程 resume 导致崩溃
 */
class LocModule(private val ctx: Context) : Module {
    override fun commands() = listOf("loc")

    override suspend fun handle(cmd: String, args: JSONObject): JSONObject {
        return try {
            withContext(Dispatchers.IO) { doLoc() }
        } catch (t: Throwable) {
            JSONObject().put("ok", false).put("error", "loc: ${t.message ?: t.javaClass.simpleName}")
        }
    }

    private fun doLoc(): JSONObject {
        val fine = ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_FINE_LOCATION) ==
                PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_COARSE_LOCATION) ==
                PackageManager.PERMISSION_GRANTED
        if (!fine && !coarse) {
            return JSONObject().put("ok", false).put("error", "no location permission")
        }

        val lm = ctx.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            ?: return JSONObject().put("ok", false).put("error", "no LocationManager")

        // 1. 先读缓存（网络优先，室内也能出）
        for (p in listOf(
            LocationManager.NETWORK_PROVIDER,
            LocationManager.GPS_PROVIDER,
            LocationManager.PASSIVE_PROVIDER
        )) {
            try {
                val l = lm.getLastKnownLocation(p)
                if (l != null) return okJson(l, p)
            } catch (_: Throwable) {}
        }

        // 2. 主动请求，所有 provider 同时（GPS + 网络一起要，谁先来用谁）
        val enabled = try { lm.getProviders(true) } catch (_: Throwable) { emptyList<String>() }
        val targets = enabled.filter {
            it == LocationManager.GPS_PROVIDER || it == LocationManager.NETWORK_PROVIDER
        }
        if (targets.isEmpty()) {
            val gpsOn = try { lm.isProviderEnabled(LocationManager.GPS_PROVIDER) } catch (_: Throwable) { false }
            val netOn = try { lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER) } catch (_: Throwable) { false }
            return JSONObject().put("ok", false)
                .put("error", "location service off, gps=$gpsOn net=$netOn")
        }

        val latch = CountDownLatch(1)
        val ref = AtomicReference<Location?>(null)
        val refProvider = AtomicReference<String>("")

        val listener = object : LocationListener {
            override fun onLocationChanged(l: Location) {
                ref.compareAndSet(null, l)
                refProvider.set(l.provider ?: "unknown")
                latch.countDown()
            }
            override fun onStatusChanged(p: String?, s: Int, e: Bundle?) {}
            override fun onProviderEnabled(p: String) {}
            override fun onProviderDisabled(p: String) {}
        }

        try {
            for (t in targets) {
                try {
                    lm.requestLocationUpdates(t, 1000L, 0f, listener, Looper.getMainLooper())
                } catch (_: Throwable) {}
            }
            // IO 线程阻塞等待，最多 45 秒
            latch.await(45, TimeUnit.SECONDS)
        } catch (_: Throwable) {
        } finally {
            try { lm.removeUpdates(listener) } catch (_: Throwable) {}
        }

        val loc = ref.get()
        if (loc != null) return okJson(loc, refProvider.get())

        val gpsOn = try { lm.isProviderEnabled(LocationManager.GPS_PROVIDER) } catch (_: Throwable) { false }
        val netOn = try { lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER) } catch (_: Throwable) { false }
        return JSONObject().put("ok", false)
            .put("error", "timeout 45s, gps=$gpsOn net=$netOn, providers=$targets")
    }

    private fun okJson(l: Location, p: String): JSONObject =
        JSONObject().put("ok", true).put("data", JSONObject()
            .put("lat", l.latitude)
            .put("lng", l.longitude)
            .put("acc", l.accuracy)
            .put("provider", p)
            .put("time", l.time))
}
