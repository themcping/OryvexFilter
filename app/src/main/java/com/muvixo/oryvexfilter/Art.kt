package com.muvixo.oryvexfilter

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.ColorMatrixColorFilter
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.SweepGradient
import android.os.SystemClock
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.graphics.drawable.Drawable
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.DataInputStream
import java.io.IOException
import java.io.InputStream
import java.util.Random
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

object Art {
    var land: Array<FloatArray>? = null

    @Throws(IOException::class)
    fun load(input: InputStream) {
        DataInputStream(BufferedInputStream(input)).use { data ->
            val count = data.readInt()
            land = Array(count) {
                floatArrayOf(
                    data.readShort() / 30000f,
                    data.readShort() / 30000f,
                    data.readUnsignedByte() / 255f
                )
            }
        }
    }

    /** Deep midnight-blue aurora card background for the Hero section. */
    class Sky : Drawable() {
        private val p = Paint(Paint.ANTI_ALIAS_FLAG)

        override fun setAlpha(a: Int) {
            p.alpha = a
        }

        override fun setColorFilter(f: ColorFilter?) {
            p.colorFilter = f
        }

        @Deprecated("Deprecated in Android API")
        override fun getOpacity(): Int = PixelFormat.TRANSLUCENT

        override fun draw(c: Canvas) {
            val w = bounds.width().toFloat()
            val h = bounds.height().toFloat()
            if (w < 1f || h < 1f) return
            val radius = minOf(h * .14f, w * .07f)
            val mask = Path().apply {
                addRoundRect(RectF(0f, 0f, w, h), radius, radius, Path.Direction.CW)
            }
            c.save()
            c.clipPath(mask)
            p.style = Paint.Style.FILL
            p.shader = LinearGradient(
                0f, h, w, 0f,
                intArrayOf(0xff0b132b.toInt(), 0xff0f172a.toInt(), 0xff0c2438.toInt()),
                null, Shader.TileMode.CLAMP
            )
            c.drawRect(0f, 0f, w, h, p)
            p.shader = null

            val r = Random(285)
            for (i in 0 until 90) {
                p.color = if (i % 4 == 0) 0x7722d3ee else 0x38818cf8
                c.drawCircle(w * r.nextFloat(), h * r.nextFloat(), w * .0016f, p)
            }

            p.style = Paint.Style.STROKE
            p.strokeWidth = w * .0015f
            for (i in 0 until 18) {
                val d = i / 18f
                val wave = Path().apply {
                    moveTo(0f, h * (.54f + d * .36f))
                    cubicTo(
                        w * .36f, h * (1.52f - .7f * d),
                        w * .62f, h * (.46f + .78f * d),
                        w, h * (1.12f - .46f * d)
                    )
                }
                p.shader = LinearGradient(0f, 0f, w, 0f, 0x666366f1, 0x3822d3ee, Shader.TileMode.CLAMP)
                c.drawPath(wave, p)
            }
            p.shader = null
            p.color = 0x4422d3ee
            p.strokeWidth = w * .004f
            c.drawPath(mask, p)
            c.restore()
        }
    }

    /** Live pulsing radar dot used next to the active probing title. */
    class PulseDot(ctx: Context, private val color: Int) : View(ctx) {
        private val p = Paint(Paint.ANTI_ALIAS_FLAG)

        override fun onDraw(c: Canvas) {
            val s = minOf(width, height).toFloat()
            if (s <= 0f) return
            val cx = width * 0.5f
            val cy = height * 0.5f
            val phase = (SystemClock.uptimeMillis() % 1400L) / 1400f
            val ringR = s * (0.20f + 0.30f * phase)
            p.style = Paint.Style.FILL
            p.color = (color and 0x00ffffff) or (((1f - phase) * 140).toInt() shl 24)
            c.drawCircle(cx, cy, ringR, p)
            p.color = color
            c.drawCircle(cx, cy, s * 0.22f, p)
            if (ValueAnimator.areAnimatorsEnabled()) postInvalidateOnAnimation()
        }
    }

    /** 60/120fps animated radar globe with expanding sonar pulses, orbital satellite, and breathing glow. */
    class Earth(ctx: Context, private val busy: Boolean, score: Int) : View(ctx) {
        private val p = Paint(Paint.ANTI_ALIAS_FLAG)
        private val tint = Paint(Paint.ANTI_ALIAS_FLAG)
        private var cache: Bitmap? = null
        private val lit = !busy && score == 3

        init {
            if (!lit) {
                val col = when {
                    busy -> MainActivity.BLUE
                    score < 0 -> 0xff64748b.toInt()
                    score == 0 -> MainActivity.ROSE
                    else -> MainActivity.AMBER
                }
                tint.colorFilter = ColorMatrixColorFilter(
                    floatArrayOf(
                        0f, Color.red(col) / 255f, 0f, 0f, 0f,
                        0f, Color.green(col) / 255f, 0f, 0f, 0f,
                        0f, Color.blue(col) / 255f, 0f, 0f, 0f,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
                tint.alpha = if (busy) 232 else if (score < 0) 164 else 215
            }
            contentDescription = when {
                busy -> "Probing network"
                lit -> "All three target sites responded"
                score < 0 -> "No valid probe result yet"
                else -> "Partial or blocked reachability"
            }
            if (land == null) {
                try {
                    load(ctx.assets.open("globe.dat"))
                } catch (_: IOException) {
                }
            }
        }

        private fun glow(c: Canvas, x: Float, y: Float, r: Float, col: Int) {
            p.style = Paint.Style.FILL
            p.shader = RadialGradient(x, y, r, col, col and 0xffffff, Shader.TileMode.CLAMP)
            c.drawCircle(x, y, r, p)
            p.shader = null
        }

        private fun node(c: Canvas, x: Float, y: Float, r: Float) {
            if (!lit) {
                p.style = Paint.Style.FILL
                p.color = 0xc8e0f2fe.toInt()
                c.drawCircle(x, y, r * 1.2f, p)
                return
            }
            glow(c, x, y, 10 * r, 0xff22d3ee.toInt())
            p.color = 0xfff0fdff.toInt()
            c.drawCircle(x, y, r * 1.6f, p)
        }

        private fun build(c: Canvas, w: Int) {
            c.scale(w / 200f, w / 200f)
            c.translate(100f, 100f)
            if (lit) glow(c, 0f, 0f, 100f, 0xff22d3ee.toInt())
            p.shader = RadialGradient(
                -28f, -48f, 127f,
                intArrayOf(0xff1e3a8a.toInt(), 0xff0f294a.toInt(), 0xff070b14.toInt()),
                null, Shader.TileMode.CLAMP
            )
            c.drawCircle(0f, 0f, 75f, p)
            p.shader = null
            p.style = Paint.Style.STROKE
            p.strokeWidth = .44f
            p.color = 0x5238bdf8
            c.save()
            c.rotate(-13f)
            for (j in -3..3) {
                val l = j * 18f
                val dx = sqrt((75f * 75f - l * l).toDouble()).toFloat()
                c.drawOval(-dx, l - dx * .18f, dx, l + dx * .18f, p)
            }
            for (i in 1..4) c.drawOval(-i * 17f, -75f, i * 17f, 75f, p)
            c.restore()

            p.style = Paint.Style.FILL
            land?.forEach { a ->
                p.color = Color.rgb(
                    (34 + 68 * a[2]).toInt(),
                    (175 + 65 * a[2] - 20 * a[1]).toInt(),
                    (228 + 20 * a[1]).toInt()
                )
                p.alpha = (108 + 102 * a[2] - 28 * a[1]).toInt()
                c.drawCircle(a[0] * 75f, a[1] * 75f, .45f + .11f * a[2], p)
            }

            p.style = Paint.Style.STROKE
            p.color = 0xaa22d3ee.toInt()
            p.strokeWidth = .88f
            c.drawCircle(0f, 0f, 75f, p)
            p.color = 0x49818cf8
            p.strokeWidth = .48f
            c.drawCircle(0f, 0f, 78f, p)

            c.save()
            c.rotate(-23f)
            p.color = 0xbd67e8f9.toInt()
            p.strokeWidth = .92f
            c.drawArc(-101f, -29f, 101f, 29f, -44f, 268f, false, p)
            node(c, -87f, 14f, 1.5f)
            node(c, 94f, 10f, 1.2f)
            c.restore()

            val links = arrayOf(
                floatArrayOf(-55f, -21f, 5f, -75f, 45f, -19f),
                floatArrayOf(-55f, -21f, -45f, -59f, 8f, -13f),
                floatArrayOf(8f, -13f, 25f, -52f, 63f, 4f),
                floatArrayOf(-29f, 36f, -39f, -19f, 8f, -13f),
                floatArrayOf(45f, -19f, 36f, 3f, 40f, 46f),
                floatArrayOf(8f, -13f, -10f, 5f, -6f, 61f)
            )
            for (a in links) {
                val path = Path().apply {
                    moveTo(a[0], a[1])
                    quadTo(a[2], a[3], a[4], a[5])
                }
                p.style = Paint.Style.STROKE
                p.color = 0xd2a5f3fc.toInt()
                p.strokeWidth = .88f
                c.drawPath(path, p)
                node(c, a[0], a[1], 1.35f)
                node(c, a[4], a[5], 1.35f)
            }
        }

        override fun onDraw(c: Canvas) {
            val size = minOf(width, height)
            if (size <= 0) return
            if (cache == null || cache!!.width != size) {
                val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
                build(Canvas(bmp), size)
                cache = bmp
            }
            c.save()
            c.translate((width - size) * .5f, (height - size) * .5f)
            c.drawBitmap(cache!!, 0f, 0f, tint)

            if (ValueAnimator.areAnimatorsEnabled()) {
                val now = SystemClock.uptimeMillis()
                c.scale(size / 200f, size / 200f)
                c.translate(100f, 100f)

                if (busy) {
                    // Expanding dual sonar pulse rings
                    for (ring in 0..1) {
                        val phase = ((now + ring * 900L) % 1800L) / 1800f
                        val r = 74f + phase * 24f
                        p.style = Paint.Style.STROKE
                        p.strokeWidth = 1.6f * (1f - phase)
                        p.color = (MainActivity.MINT and 0x00ffffff) or (((1f - phase) * 180).toInt() shl 24)
                        c.drawCircle(0f, 0f, r, p)
                    }
                    // Smooth sweeping radar sector + leading bright dot
                    val angle = (now % 2200L) * (360f / 2200f)
                    c.save()
                    c.rotate(angle)
                    p.style = Paint.Style.FILL
                    p.shader = SweepGradient(
                        0f, 0f,
                        intArrayOf(0x0022d3ee, 0x0022d3ee, 0x5522d3ee),
                        floatArrayOf(0f, 0.72f, 1f)
                    )
                    c.drawCircle(0f, 0f, 75f, p)
                    p.shader = null
                    p.style = Paint.Style.STROKE
                    p.strokeWidth = 2.4f
                    p.strokeCap = Paint.Cap.ROUND
                    p.color = MainActivity.MINT
                    c.drawArc(-82f, -82f, 82f, 82f, -92f, 92f, false, p)
                    glow(c, 82f, 0f, 8f, MainActivity.MINT)
                    p.style = Paint.Style.FILL
                    p.color = 0xfff0fdff.toInt()
                    c.drawCircle(82f, 0f, 2.5f, p)
                    c.restore()
                    postInvalidateOnAnimation()
                } else if (lit) {
                    // Gentle breathing cyan aura + orbiting satellite dot when unfiltered
                    val breath = 0.5f + 0.5f * sin((now % 3200L) / 3200.0 * Math.PI * 2.0).toFloat()
                    p.style = Paint.Style.STROKE
                    p.strokeWidth = 1.5f + breath * 1.2f
                    p.color = (MainActivity.MINT and 0x00ffffff) or ((70 + breath * 110).toInt() shl 24)
                    c.drawCircle(0f, 0f, 78f + breath * 3.5f, p)

                    val orb = (now % 5200L) / 5200.0 * Math.PI * 2.0
                    c.save()
                    c.rotate(-23f)
                    val sx = (cos(orb) * 96.0).toFloat()
                    val sy = (sin(orb) * 27.0).toFloat()
                    glow(c, sx, sy, 8f, MainActivity.MINT)
                    p.style = Paint.Style.FILL
                    p.color = 0xffffffff.toInt()
                    c.drawCircle(sx, sy, 2.2f, p)
                    c.restore()
                    postInvalidateOnAnimation()
                }
            }
            c.restore()
        }
    }

    /** Crisp custom vector icons drawn directly to Canvas. */
    class Icon(ctx: Context, private val index: Int, private val color: Int) : View(ctx) {
        private val p = Paint(Paint.ANTI_ALIAS_FLAG)
        private val path = Path()

        override fun onDraw(c: Canvas) {
            val s = minOf(width, height).toFloat()
            c.translate((width - s) / 2f, (height - s) / 2f)
            c.scale(s / 24f, s / 24f)
            p.reset()
            p.isAntiAlias = true
            p.color = color
            p.strokeWidth = 1.85f
            p.style = Paint.Style.STROKE
            p.strokeCap = Paint.Cap.ROUND
            p.strokeJoin = Paint.Join.ROUND
            path.reset()

            when (index) {
                0 -> {
                    path.moveTo(3f, 10f)
                    path.lineTo(12f, 3f)
                    path.lineTo(21f, 10f)
                    path.lineTo(21f, 19f)
                    path.quadTo(21f, 21f, 19f, 21f)
                    path.lineTo(5f, 21f)
                    path.quadTo(3f, 21f, 3f, 19f)
                    path.close()
                    c.drawPath(path, p)
                    c.drawLine(9f, 16f, 15f, 16f, p)
                }
                1 -> {
                    c.drawArc(3f, 3f, 21f, 21f, -147f, 306f, false, p)
                    c.drawLine(2f, 3f, 2f, 8f, p)
                    c.drawLine(2f, 8f, 7f, 8f, p)
                    c.drawLine(12f, 7f, 12f, 12f, p)
                    c.drawLine(12f, 12f, 15f, 14f, p)
                }
                13 -> {
                    c.drawCircle(12f, 12f, 9f, p)
                    c.drawLine(12f, 11f, 12f, 16f, p)
                    c.drawPoint(12f, 7f, p)
                }
                2 -> {
                    c.drawLine(4f, 20f, 4f, 13f, p)
                    c.drawLine(9f, 20f, 9f, 5f, p)
                    c.drawLine(14f, 20f, 14f, 11f, p)
                    c.drawLine(19f, 20f, 19f, 3f, p)
                }
                3 -> {
                    for (i in 0 until 3) {
                        val y = 5f + 7f * i
                        val x = if (i == 1) 16f else 8f
                        c.drawLine(2f, y, x - 2.5f, y, p)
                        c.drawLine(x + 2.5f, y, 22f, y, p)
                        c.drawCircle(x, y, 2.4f, p)
                    }
                }
                4 -> {
                    p.style = Paint.Style.STROKE
                    p.strokeWidth = 1.7f
                    p.shader = LinearGradient(2f, 2f, 22f, 22f, 0xff22d3ee.toInt(), 0xff6366f1.toInt(), Shader.TileMode.CLAMP)
                    path.moveTo(12f, 2.5f)
                    path.lineTo(20f, 6f)
                    path.lineTo(20f, 12.5f)
                    path.quadTo(20f, 18.5f, 12f, 21.5f)
                    path.quadTo(4f, 18.5f, 4f, 12.5f)
                    path.lineTo(4f, 6f)
                    path.close()
                    c.drawPath(path, p)
                    c.drawCircle(12f, 11.8f, 4.2f, p)
                    p.shader = null
                    p.style = Paint.Style.FILL
                    p.color = 0xff22d3ee.toInt()
                    c.drawCircle(12f, 11.8f, 1.9f, p)
                }
                7 -> {
                    p.style = Paint.Style.FILL
                    p.color = 0xff39aff2.toInt()
                    c.drawCircle(12f, 12f, 11f, p)
                    p.color = Color.WHITE
                    path.moveTo(4.7f, 11.9f)
                    path.lineTo(19f, 6f)
                    path.lineTo(16.2f, 18.5f)
                    path.lineTo(10f, 14f)
                    path.lineTo(16f, 8.7f)
                    path.lineTo(8.4f, 13f)
                    path.close()
                    c.drawPath(path, p)
                }
                8 -> {
                    p.style = Paint.Style.FILL
                    p.color = 0xffff394d.toInt()
                    c.drawRoundRect(1f, 4f, 23f, 20f, 5f, 5f, p)
                    p.color = Color.WHITE
                    path.moveTo(10f, 8f)
                    path.lineTo(16f, 12f)
                    path.lineTo(10f, 16f)
                    path.close()
                    c.drawPath(path, p)
                }
                9 -> {
                    p.style = Paint.Style.FILL
                    p.shader = LinearGradient(
                        2f, 23f, 18f, 0f,
                        intArrayOf(0xffffc24a.toInt(), 0xfff53267.toInt(), 0xff8a43ea.toInt()),
                        null, Shader.TileMode.CLAMP
                    )
                    c.drawRoundRect(2f, 2f, 22f, 22f, 6f, 6f, p)
                    p.shader = null
                    p.style = Paint.Style.STROKE
                    p.color = Color.WHITE
                    p.strokeWidth = 1.4f
                    c.drawRoundRect(5.2f, 5.2f, 18.8f, 18.8f, 4f, 4f, p)
                    c.drawCircle(12f, 12f, 3.25f, p)
                    p.strokeWidth = 2f
                    c.drawPoint(16f, 8f, p)
                }
                else -> {
                    c.drawLine(9f, 6f, 15f, 12f, p)
                    c.drawLine(15f, 12f, 9f, 18f, p)
                }
            }
        }
    }

    /** Interactive reachability trend chart with smooth scrubber glide animation. */
    class Trace(
        ctx: Context,
        private val rows: List<JSONObject>,
        private val f: Int,
        private val onPick: (Int) -> Unit
    ) : View(ctx) {
        private val n = minOf(24, rows.size)
        private var active = 0
        private var animatedIndex = 0f
        private var scrubberAnim: ValueAnimator? = null
        private val p = Paint(Paint.ANTI_ALIAS_FLAG)

        init {
            isClickable = true
            isFocusable = true
            contentDescription = "Reachability trend chart. Tap or press left and right to inspect probes."
        }

        private fun pad(): Float = resources.displayMetrics.density * 9f

        private fun xFor(pos: Float): Float =
            if (n == 1) width / 2f else width - pad() - pos * (width - pad() * 2f) / (n - 1)

        private fun x(i: Int): Float = xFor(i.toFloat())

        private fun y(s: Int): Float = pad() + (3 - maxOf(0, s)) * (height - pad() * 2f) / 3f

        private fun score(i: Int): Int = Analysis.score(rows[i], f)

        private fun pick(i: Int) {
            val next = i.coerceIn(0, n - 1)
            if (next == active) return
            active = next
            onPick(active)
            scrubberAnim?.cancel()
            if (ValueAnimator.areAnimatorsEnabled()) {
                scrubberAnim = ValueAnimator.ofFloat(animatedIndex, active.toFloat()).apply {
                    duration = 220L
                    interpolator = Anim.EASE_OUT
                    addUpdateListener {
                        animatedIndex = it.animatedValue as Float
                        invalidate()
                    }
                    start()
                }
            } else {
                animatedIndex = active.toFloat()
                invalidate()
            }
        }

        override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
            if (keyCode == KeyEvent.KEYCODE_DPAD_LEFT || keyCode == KeyEvent.KEYCODE_DPAD_RIGHT) {
                pick(active + if (keyCode == KeyEvent.KEYCODE_DPAD_LEFT) 1 else -1)
                return true
            }
            return super.onKeyDown(keyCode, event)
        }

        override fun onTouchEvent(e: MotionEvent): Boolean {
            if (e.actionMasked == MotionEvent.ACTION_DOWN || e.actionMasked == MotionEvent.ACTION_MOVE) {
                if (n > 1 && width > pad() * 2) {
                    val idx = ((width - pad() - e.x) * (n - 1) / (width - 2 * pad())).roundToInt()
                    pick(idx)
                }
            } else if (e.actionMasked == MotionEvent.ACTION_UP) {
                performClick()
            }
            return true
        }

        override fun performClick(): Boolean {
            super.performClick()
            return true
        }

        override fun onDraw(c: Canvas) {
            val d = pad() / 9f
            p.style = Paint.Style.STROKE
            p.strokeWidth = d * .65f
            p.color = 0x38334155
            p.pathEffect = DashPathEffect(floatArrayOf(4 * d, 4 * d), 0f)
            for (j in 0 until 4) c.drawLine(pad(), y(j), width - pad(), y(j), p)
            p.pathEffect = null

            for (i in n - 1 downTo 1) {
                val m = score(i)
                val b = score(i - 1)
                if (m < 0 || b < 0) continue
                val l = x(i)
                val r = x(i - 1)
                val k = (l + r) * .5f
                val curve = Path().apply {
                    moveTo(l, y(m))
                    cubicTo(k, y(m), k, y(b), r, y(b))
                }
                p.style = Paint.Style.STROKE
                p.strokeWidth = 2.2f * d
                p.color = Color.WHITE
                p.shader = LinearGradient(l, 0f, r, 0f, MainActivity.shade(m), MainActivity.shade(b), Shader.TileMode.CLAMP)
                c.drawPath(curve, p)

                curve.lineTo(r, height.toFloat())
                curve.lineTo(l, height.toFloat())
                curve.close()
                p.style = Paint.Style.FILL
                p.shader = LinearGradient(0f, 0f, 0f, height.toFloat(), 0x4422d3ee, 0x006366f1, Shader.TileMode.CLAMP)
                c.drawPath(curve, p)
            }

            p.shader = null
            p.style = Paint.Style.FILL
            val scrubX = xFor(animatedIndex)
            p.color = 0x9964748b.toInt()
            c.drawRect(scrubX - d * .4f, 0f, scrubX + d * .4f, height.toFloat(), p)

            for (i in 0 until n) {
                val s = score(i)
                val isSel = i == active
                val r = if (isSel) 4.8f else 2.6f
                if (isSel) {
                    p.color = 0x4422d3ee
                    c.drawCircle(x(i), y(s), 9.5f * d, p)
                }
                p.color = MainActivity.CARD
                c.drawCircle(x(i), y(s), (r + 1.3f) * d, p)
                p.color = MainActivity.shade(s)
                c.drawCircle(x(i), y(s), r * d, p)
            }
        }
    }
}
