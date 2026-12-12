package com.funnytoon.ai.render

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.funnytoon.ai.model.*
import kotlin.math.abs
import kotlin.math.sin
import kotlin.random.Random

/**
 * Draws one frame of a scene with plain Android Canvas.
 * The SAME code is used for the on-screen preview and for the MP4 export,
 * so what you see is exactly what you get.
 */
class SceneRenderer {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private val rect = RectF()

    private fun col(v: Long) = v.toInt()

    private fun fill(color: Int) {
        paint.style = Paint.Style.FILL; paint.shader = null; paint.color = color
    }

    private fun line(color: Int, width: Float) {
        paint.style = Paint.Style.STROKE; paint.shader = null; paint.color = color
        paint.strokeWidth = width; paint.strokeCap = Paint.Cap.ROUND
    }

    private fun gradient(c: Canvas, w: Float, h: Float, top: Int, bottom: Int) {
        paint.style = Paint.Style.FILL
        paint.shader = LinearGradient(0f, 0f, 0f, h, top, bottom, Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, w, h, paint)
        paint.shader = null
    }

    /** t = milliseconds since the scene started. */
    fun draw(c: Canvas, w: Float, h: Float, s: Scene, t: Int) {
        c.drawColor(Color.BLACK)
        val tp = if (s.transition == Transition.NONE) 1f else (t / 500f).coerceIn(0f, 1f)
        c.save()
        if (s.transition == Transition.SLIDE) c.translate(w * (1f - tp) * (1f - tp), 0f)

        drawBackground(c, w, h, s.bg, t)

        val groundY = h * 0.80f
        val both = s.left != null && s.right != null
        val r = if (both) w * 0.17f else w * 0.22f
        val cy = groundY - r * 1.8f
        val lx = if (both) w * 0.27f else w * 0.5f
        val rx = if (both) w * 0.73f else w * 0.5f
        val talking = s.dialogue.isNotBlank() && t > 200 && t < s.durationMs - 300

        s.left?.let { drawToon(c, it, lx, cy, r, s.anim, t, talking && s.speaker == 0) }
        s.right?.let { drawToon(c, it, rx, cy, r, s.anim, t + 150, talking && s.speaker == 1) }

        if (s.dialogue.isNotBlank() && t > 200) {
            val tipX = if (s.speaker == 0 && s.left != null) lx else if (s.right != null) rx else lx
            drawBubble(c, w, h, s.dialogue, tipX, cy - r * 1.15f, t)
        }
        if (s.caption.isNotBlank()) drawCaption(c, w, h, s.caption)
        c.restore()

        if (s.transition == Transition.FADE && tp < 1f) {
            fill(Color.BLACK)
            paint.alpha = ((1f - tp) * 255).toInt()
            c.drawRect(0f, 0f, w, h, paint)
        }
    }

    // ---------------------------------------------------------------- backgrounds
    private fun sun(c: Canvas, x: Float, y: Float, r: Float) {
        fill(col(0xFFFFEB3B)); c.drawCircle(x, y, r, paint)
    }

    private fun drawBackground(c: Canvas, w: Float, h: Float, bg: Bg, t: Int) {
        val ground = h * 0.80f
        when (bg) {
            Bg.SKY -> {
                gradient(c, w, h, col(0xFF4FC3F7), col(0xFFE1F5FE))
                sun(c, w * 0.8f, h * 0.2f, w * 0.09f)
                fill(Color.WHITE)
                for (i in 0 until 3) {
                    val x = ((w * (0.1f + 0.35f * i) + t * 0.03f) % (w + 300f)) - 150f
                    val y = h * (0.3f + 0.07f * i)
                    rect.set(x, y, x + w * 0.28f, y + w * 0.09f); c.drawOval(rect, paint)
                }
                fill(col(0xFF66BB6A)); c.drawRect(0f, ground, w, h, paint)
            }
            Bg.BEACH -> {
                gradient(c, w, h, col(0xFF81D4FA), col(0xFFE1F5FE))
                sun(c, w * 0.75f, h * 0.2f, w * 0.1f)
                fill(col(0xFF29B6F6)); c.drawRect(0f, h * 0.5f, w, h * 0.68f, paint)
                line(Color.WHITE, w * 0.008f)
                for (i in 0 until 4) {
                    val y = h * (0.54f + 0.035f * i) + sin((t / 400.0) + i).toFloat() * 6f
                    c.drawLine(w * 0.1f, y, w * 0.9f, y, paint)
                }
                fill(col(0xFFFFE082)); c.drawRect(0f, h * 0.68f, w, h, paint)
            }
            Bg.SPACE -> {
                gradient(c, w, h, col(0xFF1A237E), col(0xFF000000))
                val rnd = Random(7)
                repeat(45) {
                    val x = rnd.nextFloat() * w
                    val y = rnd.nextFloat() * h * 0.75f
                    val tw = 0.5f + 0.5f * sin((t / 300.0) + it).toFloat()
                    fill(Color.WHITE); paint.alpha = (120 + 120 * tw).toInt().coerceIn(0, 255)
                    c.drawCircle(x, y, w * 0.004f + tw * w * 0.003f, paint)
                }
                fill(col(0xFFFF7043)); c.drawCircle(w * 0.22f, h * 0.2f, w * 0.1f, paint)
                line(col(0xFFFFCC80), w * 0.012f)
                rect.set(w * 0.08f, h * 0.18f, w * 0.36f, h * 0.22f); c.drawOval(rect, paint)
                fill(col(0xFF9E9E9E)); c.drawRect(0f, ground, w, h, paint)
                fill(col(0xFF757575))
                c.drawCircle(w * 0.2f, ground + h * 0.06f, w * 0.05f, paint)
                c.drawCircle(w * 0.7f, ground + h * 0.1f, w * 0.07f, paint)
            }
            Bg.KITCHEN -> {
                fill(col(0xFFFFF3E0)); c.drawRect(0f, 0f, w, h, paint)
                line(col(0xFFFFE0B2), w * 0.005f)
                var x = 0f
                while (x < w) { c.drawLine(x, 0f, x, ground, paint); x += w * 0.1f }
                var y = 0f
                while (y < ground) { c.drawLine(0f, y, w, y, paint); y += w * 0.1f }
                fill(col(0xFF81D4FA)); c.drawRect(w * 0.6f, h * 0.1f, w * 0.9f, h * 0.28f, paint)
                line(col(0xFF8D6E63), w * 0.012f)
                c.drawRect(w * 0.6f, h * 0.1f, w * 0.9f, h * 0.28f, paint)
                fill(col(0xFF8D6E63)); c.drawRect(0f, ground - h * 0.06f, w, ground, paint)
                fill(col(0xFFBCAAA4)); c.drawRect(0f, ground, w, h, paint)
            }
            Bg.FOREST -> {
                gradient(c, w, h, col(0xFFA5D6A7), col(0xFFE8F5E9))
                for (i in 0 until 5) {
                    val x = w * (0.08f + 0.22f * i)
                    fill(col(0xFF795548)); c.drawRect(x - w * 0.02f, ground - h * 0.1f, x + w * 0.02f, ground, paint)
                    fill(col(0xFF2E7D32))
                    path.reset()
                    path.moveTo(x - w * 0.1f, ground - h * 0.08f)
                    path.lineTo(x, ground - h * (0.28f + 0.03f * (i % 2)))
                    path.lineTo(x + w * 0.1f, ground - h * 0.08f); path.close()
                    c.drawPath(path, paint)
                }
                fill(col(0xFF558B2F)); c.drawRect(0f, ground, w, h, paint)
            }
        }
    }

    // ---------------------------------------------------------------- characters
    fun drawToon(c: Canvas, toon: Toon, cx: Float, cy: Float, r: Float, anim: Anim, t: Int, talking: Boolean) {
        c.save()
        when (anim) {
            Anim.BOUNCE -> c.translate(0f, -abs(sin(t / 260.0)).toFloat() * r * 0.35f)
            Anim.SHAKE -> c.translate(sin(t / 45.0).toFloat() * r * 0.07f, 0f)
            Anim.WOBBLE -> c.rotate(sin(t / 280.0).toFloat() * 9f, cx, cy + r)
            Anim.GROW -> { val k = 1f + 0.1f * sin(t / 300.0).toFloat(); c.scale(k, k, cx, cy + r) }
            Anim.NONE -> {}
        }
        val skin = when (toon) {
            Toon.CAT -> col(0xFFFFA726); Toon.ROBOT -> col(0xFFB0BEC5); Toon.DUCK -> col(0xFFFFEE58)
            Toon.MONSTER -> col(0xFFAB47BC); Toon.ALIEN -> col(0xFF66BB6A)
        }
        val dark = col(0xFF37474F)
        val stroke = r * 0.05f

        // body
        rect.set(cx - r * 0.6f, cy + r * 0.8f, cx + r * 0.6f, cy + r * 1.9f)
        fill(skin); c.drawRoundRect(rect, r * 0.3f, r * 0.3f, paint)
        line(dark, stroke); c.drawRoundRect(rect, r * 0.3f, r * 0.3f, paint)

        // toon-specific parts behind the head
        when (toon) {
            Toon.CAT -> for (side in listOf(-1f, 1f)) {
                path.reset()
                path.moveTo(cx + side * r * 0.95f, cy - r * 0.2f)
                path.lineTo(cx + side * r * 0.8f, cy - r * 1.3f)
                path.lineTo(cx + side * r * 0.2f, cy - r * 0.85f); path.close()
                fill(skin); c.drawPath(path, paint); line(dark, stroke); c.drawPath(path, paint)
            }
            Toon.ROBOT -> {
                line(dark, stroke * 1.5f); c.drawLine(cx, cy - r, cx, cy - r * 1.35f, paint)
                fill(col(0xFFF44336)); c.drawCircle(cx, cy - r * 1.4f, r * 0.11f, paint)
            }
            Toon.MONSTER -> for (side in listOf(-1f, 1f)) {
                path.reset()
                path.moveTo(cx + side * r * 0.75f, cy - r * 0.55f)
                path.lineTo(cx + side * r * 0.6f, cy - r * 1.3f)
                path.lineTo(cx + side * r * 0.3f, cy - r * 0.9f); path.close()
                fill(Color.WHITE); c.drawPath(path, paint); line(dark, stroke); c.drawPath(path, paint)
            }
            Toon.ALIEN -> for (side in listOf(-1f, 1f)) {
                line(dark, stroke); c.drawLine(cx + side * r * 0.4f, cy - r * 0.9f, cx + side * r * 0.65f, cy - r * 1.4f, paint)
                fill(col(0xFFFFEB3B)); c.drawCircle(cx + side * r * 0.65f, cy - r * 1.42f, r * 0.12f, paint)
            }
            Toon.DUCK -> {
                fill(skin); c.drawCircle(cx, cy - r * 1.05f, r * 0.15f, paint)
            }
        }

        // head
        fill(skin)
        if (toon == Toon.ROBOT) {
            rect.set(cx - r, cy - r, cx + r, cy + r); c.drawRoundRect(rect, r * 0.25f, r * 0.25f, paint)
            line(dark, stroke); c.drawRoundRect(rect, r * 0.25f, r * 0.25f, paint)
        } else {
            c.drawCircle(cx, cy, r, paint); line(dark, stroke); c.drawCircle(cx, cy, r, paint)
        }

        // eyes
        val er = if (toon == Toon.ALIEN) r * 0.27f else r * 0.2f
        for (side in listOf(-1f, 1f)) {
            val ex = cx + side * r * 0.38f
            val ey = cy - r * 0.15f
            fill(Color.WHITE); c.drawCircle(ex, ey, er, paint)
            line(dark, stroke * 0.7f); c.drawCircle(ex, ey, er, paint)
            fill(Color.BLACK); c.drawCircle(ex - side * er * 0.15f, ey, er * 0.45f, paint)
        }

        // mouth / beak
        val open = (0.12f + 0.12f * abs(sin(t / 110.0)).toFloat()) * r
        if (toon == Toon.DUCK) {
            fill(col(0xFFFF9800))
            rect.set(cx - r * 0.38f, cy + r * 0.15f, cx + r * 0.38f, cy + r * 0.45f + if (talking) open else 0f)
            c.drawOval(rect, paint)
        } else if (talking) {
            fill(col(0xFFB71C1C))
            rect.set(cx - r * 0.3f, cy + r * 0.3f, cx + r * 0.3f, cy + r * 0.3f + open * 2f); c.drawOval(rect, paint)
        } else {
            line(dark, stroke * 1.2f)
            rect.set(cx - r * 0.35f, cy + r * 0.2f, cx + r * 0.35f, cy + r * 0.6f)
            c.drawArc(rect, 20f, 140f, false, paint)
        }
        if (toon == Toon.CAT) {
            line(dark, stroke * 0.6f)
            for (side in listOf(-1f, 1f)) {
                c.drawLine(cx + side * r * 0.45f, cy + r * 0.3f, cx + side * r * 1.15f, cy + r * 0.2f, paint)
                c.drawLine(cx + side * r * 0.45f, cy + r * 0.4f, cx + side * r * 1.15f, cy + r * 0.5f, paint)
            }
        }
        c.restore()
    }

    // ---------------------------------------------------------------- text
    private fun layoutFor(text: String, widthPx: Int, size: Float, color: Int): StaticLayout {
        textPaint.color = color; textPaint.textSize = size; textPaint.typeface = Typeface.DEFAULT_BOLD
        return StaticLayout.Builder.obtain(text, 0, text.length, textPaint, widthPx)
            .setAlignment(Layout.Alignment.ALIGN_CENTER).build()
    }

    private fun drawBubble(c: Canvas, w: Float, h: Float, text: String, tipX: Float, tipY: Float, t: Int) {
        val textW = (w * 0.68f).toInt()
        val layout = layoutFor(text, textW, w * 0.05f, Color.BLACK)
        val pad = w * 0.04f
        val bw = textW + pad * 2
        val bh = layout.height + pad * 2
        val left = (w - bw) / 2f
        val top = h * 0.07f
        val scale = ((t - 200) / 200f).coerceIn(0f, 1f)
        c.save()
        c.scale(scale, scale, w / 2f, top + bh / 2f)
        // shadow
        fill(0x40000000); rect.set(left + 5f, top + 6f, left + bw + 5f, top + bh + 6f)
        c.drawRoundRect(rect, pad * 1.5f, pad * 1.5f, paint)
        // tail + bubble
        val tailX = tipX.coerceIn(left + pad * 2, left + bw - pad * 2)
        path.reset()
        path.moveTo(tailX - pad, top + bh - 2f)
        path.lineTo(tipX, tipY.coerceAtLeast(top + bh + pad))
        path.lineTo(tailX + pad, top + bh - 2f); path.close()
        fill(Color.WHITE); c.drawPath(path, paint)
        rect.set(left, top, left + bw, top + bh); c.drawRoundRect(rect, pad * 1.5f, pad * 1.5f, paint)
        c.translate(left + pad, top + pad); layout.draw(c)
        c.restore()
    }

    private fun drawCaption(c: Canvas, w: Float, h: Float, text: String) {
        val tw = (w * 0.84f).toInt()
        val layout = layoutFor(text, tw, w * 0.055f, Color.WHITE)
        val pad = w * 0.025f
        val bottom = h * 0.90f
        val top = bottom - layout.height - pad * 2
        fill(col(0xB3000000)); rect.set((w - tw) / 2f - pad, top, (w + tw) / 2f + pad, bottom)
        c.drawRoundRect(rect, pad, pad, paint)
        c.save(); c.translate((w - tw) / 2f, top + pad); layout.draw(c); c.restore()
    }
}
