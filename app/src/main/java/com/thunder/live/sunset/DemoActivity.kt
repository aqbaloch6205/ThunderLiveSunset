package com.thunder.live.sunset

import android.app.Activity
import android.app.WallpaperManager
import android.content.ComponentName
import android.content.Intent
import android.graphics.Canvas
import android.os.Bundle
import android.os.SystemClock
import android.view.View
import android.widget.Toast

/** Tap: Home -> Lock -> AOD -> Home. Long press: set as live wallpaper. */
class DemoActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val scene = Scene().apply { pos = 0f; target = 0f }
        val view = object : View(this) {
            override fun onDraw(canvas: Canvas) {
                scene.draw(canvas, SystemClock.uptimeMillis())
                postInvalidateOnAnimation()
            }
        }
        view.setOnClickListener { scene.target = (scene.target + 1f) % 3f }
        view.setOnLongClickListener {
            startActivity(Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER)
                .putExtra(WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT, ComponentName(this, SunsetService::class.java)))
            true
        }
        setContentView(view)
        Toast.makeText(this, "Tap: next state. Long press: set wallpaper", Toast.LENGTH_LONG).show()
    }
}
