package com.rat.client.module

import android.content.Context
import android.util.Base64
import android.util.Size
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import kotlinx.coroutines.suspendCancellableCoroutine
import org.json.JSONObject
import java.io.File
import kotlin.coroutines.resume

class CameraModule(private val ctx: Context) : Module {
    override fun commands() = listOf("cam_list", "cam_pic")

    override suspend fun handle(cmd: String, args: JSONObject): JSONObject {
        return when (cmd) {
            "cam_list" -> JSONObject().put("ok", true).put("data", JSONObject()
                .put("back", "0").put("front", "1"))
            "cam_pic" -> takePicture(args)
            else -> JSONObject().put("ok", false)
        }
    }

    private suspend fun takePicture(args: JSONObject): JSONObject =
        suspendCancellableCoroutine { cont ->
            try {
                val providerFuture = ProcessCameraProvider.getInstance(ctx)
                providerFuture.addListener({
                    try {
                        val provider = providerFuture.get()
                        val front = args.optString("cam", "back") == "front"
                        val selector = if (front)
                            CameraSelector.DEFAULT_FRONT_CAMERA
                        else
                            CameraSelector.DEFAULT_BACK_CAMERA

                        // 降分辨率 + 压缩，避免 base64 过大导致回传失败
                        val imageCapture = ImageCapture.Builder()
                            .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                            .setTargetResolution(Size(1280, 720))
                            .setJpegQuality(70)
                            .build()

                        val file = File(ctx.cacheDir, "shot_${System.currentTimeMillis()}.jpg")
                        val outOpts = ImageCapture.OutputFileOptions.Builder(file).build()

                        val owner = object : LifecycleOwner {
                            private val reg = LifecycleRegistry(this)
                            init { reg.currentState = Lifecycle.State.RESUMED }
                            override val lifecycle: Lifecycle get() = reg
                        }

                        provider.bindToLifecycle(owner, selector, imageCapture)
                        imageCapture.takePicture(outOpts,
                            ContextCompat.getMainExecutor(ctx),
                            object : ImageCapture.OnImageSavedCallback {
                                override fun onImageSaved(o: ImageCapture.OutputFileResults) {
                                    try {
                                        val b64 = Base64.encodeToString(file.readBytes(), Base64.NO_WRAP)
                                        provider.unbindAll()
                                        if (cont.isActive) {
                                            cont.resume(JSONObject().put("ok", true)
                                                .put("name", file.name)
                                                .put("size", file.length())
                                                .put("data", b64))
                                        }
                                    } catch (e: Exception) {
                                        try { provider.unbindAll() } catch (_: Throwable) {}
                                        if (cont.isActive) {
                                            cont.resume(JSONObject().put("ok", false)
                                                .put("error", e.message ?: "save error"))
                                        }
                                    }
                                }
                                override fun onError(e: ImageCaptureException) {
                                    try { provider.unbindAll() } catch (_: Throwable) {}
                                    if (cont.isActive) {
                                        cont.resume(JSONObject().put("ok", false)
                                            .put("error", e.message ?: "capture error"))
                                    }
                                }
                            })
                    } catch (e: Exception) {
                        if (cont.isActive) {
                            cont.resume(JSONObject().put("ok", false)
                                .put("error", e.message ?: "camera error"))
                        }
                    }
                }, ContextCompat.getMainExecutor(ctx))
            } catch (e: Exception) {
                if (cont.isActive) {
                    cont.resume(JSONObject().put("ok", false)
                        .put("error", e.message ?: "init error"))
                }
            }
        }
}
