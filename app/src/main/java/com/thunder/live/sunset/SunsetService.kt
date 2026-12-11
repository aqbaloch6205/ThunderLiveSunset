package com.thunder.live.sunset

import android.app.KeyguardManager
import android.content.*
import android.os.*
import android.service.wallpaper.WallpaperService
import android.view.SurfaceHolder

class SunsetService : WallpaperService() {
    override fun onCreateEngine(): Engine = Sunset()

    private inner class Sunset : Engine() {
        private val scene = Scene()
        private val handler = Handler(Looper.getMainLooper())
        private var visible = false
        private val frame = Runnable { render() }
        private val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context, i: Intent) = when (i.action) {
                Intent.ACTION_SCREEN_OFF -> go(2f)
                Intent.ACTION_USER_PRESENT -> go(0f)
                else -> go(if (locked()) 1f else 0f)
            }
        }

        private fun locked() = getSystemService(KeyguardManager::class.java).isKeyguardLocked

        private fun go(t: Float) {
            scene.target = if (isPreview) 0f else t
            render()
        }

        override fun onCreate(holder: SurfaceHolder) {
            super.onCreate(holder)
            registerReceiver(receiver, IntentFilter().apply {
                addAction(Intent.ACTION_SCREEN_OFF)
                addAction(Intent.ACTION_SCREEN_ON)
                addAction(Intent.ACTION_USER_PRESENT)
            })
        }

        // hook for the ROM engine: command "com.thunder.live.STATE", x = 0 Home, 1 Lock, 2 AOD
        override fun onCommand(action: String, x: Int, y: Int, z: Int, extras: Bundle?, resultRequested: Boolean): Bundle? {
            when (action) {
                "com.thunder.live.STATE" -> go(x.coerceIn(0, 2).toFloat())
                "android.wallpaper.goingtosleep" -> go(2f)
                "android.wallpaper.wakingup" -> go(if (locked()) 1f else 0f)
            }
            return null
        }

        override fun onVisibilityChanged(v: Boolean) {
            visible = v
            if (v) go(if (locked()) 1f else 0f) else handler.removeCallbacks(frame)
        }

        private fun render() {
            handler.removeCallbacks(frame)
            if (!visible) return
            val h = surfaceHolder
            val c = h.lockHardwareCanvas() ?: return
            try { scene.draw(c, SystemClock.uptimeMillis()) } finally { h.unlockCanvasAndPost(c) }
            if (scene.moving) handler.postDelayed(frame, 8)
            else if (scene.target < 2f) handler.postDelayed(frame, 33)
        }

        override fun onSurfaceDestroyed(holder: SurfaceHolder) {
            visible = false
            handler.removeCallbacks(frame)
        }

        override fun onDestroy() {
            handler.removeCallbacks(frame)
            unregisterReceiver(receiver)
        }
    }
}
