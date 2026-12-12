package com.thunder.live.sunset

import android.graphics.*
import kotlin.math.*

/**
 * pos: 0 = Home, 1 = Lock, 2 = AOD. A spring moves it, so every change overshoots like a rubber band.
 * full: only matters at AOD. 0 = Normal AOD (OEM style: black screen, thin outlines, a small jet low and to the side, the
 * top third left empty for the clock). 1 = Full-screen AOD (the whole artwork, dimmed, the clock sits on top of the sky).
 */
class Scene {
    var pos = 1f
    var target = 1f
    var fullTarget = 0f
    private var full = 0f
    private var vel = 0f
    private var fvel = 0f
    private var last = 0L
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)

    val moving get() = abs(target - pos) > .001f || abs(vel) > .01f || abs(fullTarget - full) > .001f || abs(fvel) > .01f

    private fun step(now: Long) {
        var dt = if (last == 0L) .016f else min((now - last) / 1000f, .05f)
        last = now
        while (dt > 0f) {
            val h = min(dt, .008f)
            vel += (90f * (target - pos) - 12f * vel) * h
            pos += vel * h
            fvel += (60f * (fullTarget - full) - 11f * fvel) * h
            full += fvel * h
            dt -= h
        }
        if (!moving) { pos = target; vel = 0f; full = fullTarget; fvel = 0f }
    }

    // value at Home / Lock / AOD; going past the ends gives the stretch. cFull = the AOD value when the AOD is full screen.
    private fun key(a: Float, b: Float, c: Float, cFull: Float = c): Float {
        val aod = c + (cFull - c) * full.coerceIn(0f, 1f)
        return if (pos < 1f) a + (b - a) * pos else b + (aod - b) * (pos - 1f)
    }

    private fun mix(a: Int, b: Int, t: Float): Int {
        val f = t.coerceIn(0f, 1f)
        fun m(x: Int, y: Int) = (x + (y - x) * f).toInt()
        return Color.rgb(m(Color.red(a), Color.red(b)), m(Color.green(a), Color.green(b)), m(Color.blue(a), Color.blue(b)))
    }
    /** What a colour becomes at AOD: black for Normal AOD, the same colour dimmed for Full-screen AOD. */
    private fun aodColor(c: Int) = mix(Color.BLACK, mix(Color.BLACK, c, .42f), full)
    private fun col(a: Int, b: Int) = if (pos < 1f) mix(a, b, pos) else mix(b, aodColor(b), pos - 1f)

    fun draw(c: Canvas, now: Long) {
        step(now)
        val w = c.width.toFloat()
        val h = c.height.toFloat()
        val aod = (pos - 1f).coerceIn(0f, 1f)
        val fl = full.coerceIn(0f, 1f)

        p.style = Paint.Style.FILL
        p.shader = LinearGradient(0f, 0f, 0f, h * .72f,
            intArrayOf(col(0xFF1B2350.toInt(), 0xFF0B1030.toInt()), col(0xFFB4486B.toInt(), 0xFF5B2A5E.toInt()), col(0xFFFFB259.toInt(), 0xFFE8663D.toInt())),
            null, Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, w, h, p)

        // sun sinks from Home to AOD
        val sx = w * .68f
        val sy = h * key(.50f, .60f, .74f, .70f)
        p.shader = RadialGradient(sx, sy, w * .45f, intArrayOf(0xCCFFD27A.toInt(), 0x00FF8A3D), null, Shader.TileMode.CLAMP)
        // the sun is gone at Normal AOD and a dim glow at Full-screen AOD
        val sunA = 1f - aod * (1f - .35f * fl)
        p.alpha = (255 * sunA).toInt()
        c.drawCircle(sx, sy, w * .45f, p)
        p.shader = null
        p.color = 0xFFFFE3A8.toInt()
        p.alpha = (255 * sunA).toInt()
        c.drawCircle(sx, sy, w * .11f, p)

        val zoom = key(1f, 1.06f, 1f)
        ridge(c, w, h, zoom, .62f, .10f, 1.3f, col(0xFF8A3F62.toInt(), 0xFF3F2149.toInt()), aod, 50)
        ridge(c, w, h, zoom, .71f, .09f, 4.1f, col(0xFF4C234A.toInt(), 0xFF231334.toInt()), aod, 80)
        ridge(c, w, h, zoom, .82f, .07f, 2.2f, col(0xFF190D24.toInt(), 0xFF0C0716.toInt()), aod, 120)

        // JF-17: Home = cruising mid sky, Lock = big pass below the clock, AOD = small and high
        // Normal AOD: small, low and to the right, so the top third stays empty for the clock. Full AOD: mid sky, dimmed.
        val bob = sin(now / 900.0).toFloat() * h * .004f * (1f - aod * (1f - fl))
        jet(c, w * key(.42f, .52f, .62f, .50f), h * key(.36f, .44f, .58f, .50f) + bob, w * key(.62f, .86f, .34f, .50f), key(-8f, -16f, 0f, -6f), aod)
    }

    private fun ridge(c: Canvas, w: Float, h: Float, zoom: Float, base: Float, amp: Float, seed: Float, color: Int, aod: Float, rim: Int) {
        val path = Path()
        for (i in 0..48) {
            val u = i / 48f
            val n = abs(sin(u * 5.3f + seed)) * .7f + abs(sin(u * 13.7f + seed * 2)) * .22f + abs(sin(u * 31f + seed)) * .08f
            val x = w / 2 + (u - .5f) * w * zoom
            val y = h * (base - amp * n)
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        if (aod > 0f) {
            p.style = Paint.Style.STROKE; p.strokeWidth = w * .003f
            p.color = 0xFFFF9A52.toInt(); p.alpha = (rim * aod * (1f - full.coerceIn(0f, 1f))).toInt()
            c.drawPath(path, p)
            p.style = Paint.Style.FILL
        }
        path.lineTo(w * (.5f + zoom / 2), h); path.lineTo(w * (.5f - zoom / 2), h); path.close()
        p.color = mix(color, aodColor(color), aod)
        c.drawPath(path, p)
    }

    // side view, nose to the right, in units of its own length
    private val body = shape(.50f,0f, .36f,-.035f, .27f,-.075f, .17f,-.078f, .10f,-.045f, -.24f,-.045f, -.37f,-.19f, -.45f,-.19f,
        -.40f,-.04f, -.49f,-.025f, -.49f,.035f, -.30f,.05f, .02f,.065f, .20f,.05f, .38f,.025f)
    private val wing = shape(.12f,.01f, -.16f,.14f, -.25f,.14f, -.20f,.015f)
    private val tail = shape(-.30f,.02f, -.44f,.10f, -.50f,.10f, -.44f,.02f)

    private fun shape(vararg v: Float) = Path().apply {
        moveTo(v[0], v[1])
        for (i in 2 until v.size step 2) lineTo(v[i], v[i + 1])
        close()
    }

    private fun jet(c: Canvas, x: Float, y: Float, len: Float, angle: Float, aod: Float) {
        c.save()
        c.translate(x, y); c.rotate(angle); c.scale(len, len)
        p.shader = LinearGradient(-.5f, 0f, -1.5f, 0f, 0x88FFE0C0.toInt(), 0x00FFE0C0, Shader.TileMode.CLAMP)
        p.alpha = (255 * (1f - aod)).toInt()    // no contrail at AOD
        c.drawRect(-1.5f, -.008f, -.49f, .012f, p)
        p.shader = null
        for (s in listOf(body, wing, tail)) {
            p.style = Paint.Style.FILL; p.color = mix(0xFF140B1E.toInt(), aodColor(0xFF140B1E.toInt()), aod)
            c.drawPath(s, p)
            p.style = Paint.Style.STROKE; p.strokeWidth = .005f
            p.color = 0xFFFFB070.toInt(); p.alpha = (110 + 50 * aod).toInt()
            c.drawPath(s, p)
        }
        p.style = Paint.Style.FILL
        c.restore()
    }
}
