package com.example.game.engine

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.opengl.GLES20
import android.opengl.GLUtils
import com.example.game.world.MatType
import kotlin.random.Random

/**
 * Generates crisp procedural textures on-device into GL texture objects:
 * zero external URLs, zero broken assets, instant initialization.
 */
class ProceduralTextures {
    var whiteTex = 0
    var asphaltTex = 0
    var concreteTex = 0
    var metalTex = 0
    var buildingTex = 0
    var crateTex = 0
    var softGlowTex = 0
    var shadowTex = 0

    fun init() {
        whiteTex = upload(makeSolid(255, 255, 255), repeat = true)
        asphaltTex = upload(makeAsphalt(), repeat = true)
        concreteTex = upload(makeConcrete(), repeat = true)
        metalTex = upload(makeMetal(), repeat = true)
        buildingTex = upload(makeBuildingFacade(), repeat = true)
        crateTex = upload(makeCrate(), repeat = true)
        softGlowTex = upload(makeRadialGlow(255, 255, 255, 0.9f), repeat = false)
        shadowTex = upload(makeRadialGlow(10, 14, 22, 0.72f), repeat = false)
    }

    fun forMaterial(mat: MatType): Int = when (mat) {
        MatType.ASPHALT -> asphaltTex
        MatType.CONCRETE -> concreteTex
        MatType.METAL -> metalTex
        MatType.BUILDING -> buildingTex
        MatType.CRATE -> crateTex
        else -> whiteTex
    }

    fun release() {
        val ids = intArrayOf(whiteTex, asphaltTex, concreteTex, metalTex, buildingTex, crateTex, softGlowTex, shadowTex)
        GLES20.glDeleteTextures(ids.size, ids, 0)
    }

    private fun upload(bitmap: Bitmap, repeat: Boolean): Int {
        val ids = IntArray(1)
        GLES20.glGenTextures(1, ids, 0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, ids[0])
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR_MIPMAP_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        val wrap = if (repeat) GLES20.GL_REPEAT else GLES20.GL_CLAMP_TO_EDGE
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, wrap)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, wrap)
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bitmap, 0)
        GLES20.glGenerateMipmap(GLES20.GL_TEXTURE_2D)
        bitmap.recycle()
        return ids[0]
    }

    private fun makeSolid(r: Int, g: Int, b: Int): Bitmap =
        Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.rgb(r, g, b))
        }

    private fun makeAsphalt(): Bitmap {
        val s = 256
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(185, 192, 200))
        val rnd = Random(42)
        val p = Paint()
        for (i in 0..3800) {
            val v = rnd.nextInt(140, 235)
            p.color = Color.argb(120, v, v + 4, v + 8)
            val x = rnd.nextFloat() * s
            val y = rnd.nextFloat() * s
            c.drawRect(x, y, x + 2.5f, y + 2.5f, p)
        }
        // Subtle expansion grid seams
        p.color = Color.argb(110, 90, 105, 120)
        p.strokeWidth = 2f
        c.drawLine(0f, s / 2f, s.toFloat(), s / 2f, p)
        c.drawLine(s / 2f, 0f, s / 2f, s.toFloat(), p)
        return bmp
    }

    private fun makeConcrete(): Bitmap {
        val s = 256
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(212, 218, 224))
        val rnd = Random(99)
        val p = Paint()
        for (i in 0..2400) {
            val v = rnd.nextInt(165, 240)
            p.color = Color.argb(95, v, v, v + 4)
            val x = rnd.nextFloat() * s
            val y = rnd.nextFloat() * s
            c.drawRect(x, y, x + 3.5f, y + 3.5f, p)
        }
        // Panel border lines & bolt holes
        p.style = Paint.Style.STROKE
        p.strokeWidth = 3f
        p.color = Color.argb(135, 110, 120, 130)
        c.drawRect(2f, 2f, s - 2f, s - 2f, p)
        c.drawLine(0f, s / 2f, s.toFloat(), s / 2f, p)
        c.drawLine(s / 2f, 0f, s / 2f, s.toFloat(), p)
        p.style = Paint.Style.FILL
        p.color = Color.argb(140, 80, 90, 100)
        for (x in listOf(18f, 110f, 146f, 238f)) {
            for (y in listOf(18f, 110f, 146f, 238f)) {
                c.drawCircle(x, y, 3f, p)
            }
        }
        return bmp
    }

    private fun makeMetal(): Bitmap {
        val s = 128
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(215, 222, 230))
        val p = Paint()
        // Brushed streaks
        val rnd = Random(7)
        for (y in 0 until s step 2) {
            val v = rnd.nextInt(185, 242)
            p.color = Color.argb(90, v, v + 3, v + 8)
            c.drawLine(0f, y.toFloat(), s.toFloat(), y.toFloat(), p)
        }
        // Industrial plate seam
        p.style = Paint.Style.STROKE
        p.strokeWidth = 3f
        p.color = Color.argb(150, 95, 110, 125)
        c.drawRect(2f, 2f, s - 2f, s - 2f, p)
        // Corner rivets
        p.style = Paint.Style.FILL
        p.color = Color.argb(170, 75, 88, 102)
        listOf(10f, s - 10f).forEach { rx ->
            listOf(10f, s - 10f).forEach { ry -> c.drawCircle(rx, ry, 3f, p) }
        }
        return bmp
    }

    private fun makeBuildingFacade(): Bitmap {
        val s = 256
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(125, 140, 160))
        val rnd = Random(1234)
        val p = Paint()
        val cols = 8
        val rows = 10
        val cw = s.toFloat() / cols
        val rh = s.toFloat() / rows
        for (r in 0 until rows) {
            for (col in 0 until cols) {
                val roll = rnd.nextFloat()
                p.color = when {
                    roll < 0.14f -> Color.rgb(120, 245, 255) // Lit cyan cyber office
                    roll < 0.24f -> Color.rgb(255, 200, 130) // Warm amber lit office
                    roll < 0.30f -> Color.rgb(235, 245, 255) // Cool white office
                    else -> Color.rgb(62, 74, 92) // Dark reflective glass
                }
                c.drawRect(col * cw + 4f, r * rh + 4f, (col + 1) * cw - 4f, (r + 1) * rh - 5f, p)
            }
        }
        return bmp
    }

    private fun makeCrate(): Bitmap {
        val s = 128
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(185, 195, 205))
        val p = Paint()
        p.style = Paint.Style.STROKE
        p.strokeWidth = 10f
        p.color = Color.rgb(95, 110, 125)
        c.drawRect(5f, 5f, s - 5f, s - 5f, p)
        // Cross brace
        p.strokeWidth = 6f
        c.drawLine(10f, 10f, s - 10f, s - 10f, p)
        c.drawLine(s - 10f, 10f, 10f, s - 10f, p)
        // Center lock plate
        p.style = Paint.Style.FILL
        p.color = Color.rgb(245, 175, 80)
        c.drawRect(44f, 52f, 84f, 76f, p)
        p.color = Color.rgb(60, 72, 84)
        c.drawRect(50f, 58f, 78f, 70f, p)
        return bmp
    }

    private fun makeRadialGlow(r: Int, g: Int, b: Int, peakAlpha: Float): Bitmap {
        val s = 64
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader = RadialGradient(
            s * 0.5f, s * 0.5f, s * 0.5f,
            intArrayOf(
                Color.argb((peakAlpha * 255).toInt(), r, g, b),
                Color.argb((peakAlpha * 110).toInt(), r, g, b),
                Color.argb(0, r, g, b),
            ),
            floatArrayOf(0f, 0.45f, 1f),
            Shader.TileMode.CLAMP,
        )
        c.drawCircle(s * 0.5f, s * 0.5f, s * 0.5f, p)
        return bmp
    }
}
