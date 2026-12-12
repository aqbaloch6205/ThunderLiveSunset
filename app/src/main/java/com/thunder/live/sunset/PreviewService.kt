package com.thunder.live.sunset

import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.Message
import android.os.Messenger
import android.os.SystemClock
import android.view.Display
import android.view.SurfaceControlViewHost
import android.view.View
import android.view.WindowManager

/**
 * Preview contract for Thunder Styles ("com.thunder.live.PREVIEW"): Styles sends ATTACH (host token, size, display) and gets
 * a SurfacePackage with the live scene back, so the scene plays inside Styles' own preview. STATE = 0 Home, 1 Lock, 2 AOD.
 * Every Thunder live wallpaper can copy this file and only change what it draws.
 */
class PreviewService : Service() {
    private var host: SurfaceControlViewHost? = null
    private val scene = Scene().apply { pos = 0f; target = 0f }

    private val handler = Handler(Looper.getMainLooper()) { m ->
        when (m.what) {
            ATTACH -> attach(m)
            STATE -> scene.target = m.arg1.coerceIn(0, 2).toFloat()
            DETACH -> release()
        }
        true
    }
    private val messenger = Messenger(handler)

    override fun onBind(intent: Intent): IBinder = messenger.binder

    override fun onUnbind(intent: Intent?): Boolean {
        release()
        return false
    }

    override fun onDestroy() {
        release()
        super.onDestroy()
    }

    private fun attach(m: Message) {
        release()
        try {
            val d: Bundle = m.data
            val token = d.getBinder("token") ?: return
            val w = d.getInt("w")
            val h = d.getInt("h")
            val dm = getSystemService(DisplayManager::class.java)
            val display = dm.getDisplay(d.getInt("display")) ?: dm.getDisplay(Display.DEFAULT_DISPLAY)
            val ctx: Context = createDisplayContext(display)
            val view = object : View(ctx) {
                override fun onDraw(canvas: Canvas) {
                    scene.draw(canvas, SystemClock.uptimeMillis())
                    postInvalidateOnAnimation()
                }
            }
            val v = SurfaceControlViewHost(ctx, display, token)
            // not touchable: touches fall through to Styles' own preview (tap to hide the panel)
            v.setView(view, WindowManager.LayoutParams(
                w, h, WindowManager.LayoutParams.TYPE_APPLICATION,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
                PixelFormat.TRANSLUCENT
            ))
            host = v
            val r = Message.obtain(null, PACKAGE)
            r.data = Bundle().apply { putParcelable("pkg", v.surfacePackage) }
            m.replyTo?.send(r)
        } catch (t: Throwable) {
            android.util.Log.e("ThunderSunset", "preview attach failed", t)
        }
    }

    private fun release() {
        host?.release()
        host = null
    }

    companion object {
        const val ATTACH = 1
        const val STATE = 2
        const val DETACH = 3
        const val PACKAGE = 10
    }
}
