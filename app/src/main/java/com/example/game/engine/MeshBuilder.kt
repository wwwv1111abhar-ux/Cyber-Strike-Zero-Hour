package com.example.game.engine

import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

class GlMesh(
    val vertexBuffer: FloatBuffer,
    val vertexCount: Int,
    val hasNormal: Boolean,
)

object MeshBuilder {
    /** Unit cube centered at origin (-0.5..0.5) with interleaved pos(3), normal(3), uv(2). */
    fun createUnitCube(): GlMesh {
        val data = floatArrayOf(
            // Front (+Z)
            -0.5f, -0.5f,  0.5f,  0f,  0f,  1f,  0f, 1f,
             0.5f, -0.5f,  0.5f,  0f,  0f,  1f,  1f, 1f,
             0.5f,  0.5f,  0.5f,  0f,  0f,  1f,  1f, 0f,
            -0.5f, -0.5f,  0.5f,  0f,  0f,  1f,  0f, 1f,
             0.5f,  0.5f,  0.5f,  0f,  0f,  1f,  1f, 0f,
            -0.5f,  0.5f,  0.5f,  0f,  0f,  1f,  0f, 0f,
            // Back (-Z)
             0.5f, -0.5f, -0.5f,  0f,  0f, -1f,  0f, 1f,
            -0.5f, -0.5f, -0.5f,  0f,  0f, -1f,  1f, 1f,
            -0.5f,  0.5f, -0.5f,  0f,  0f, -1f,  1f, 0f,
             0.5f, -0.5f, -0.5f,  0f,  0f, -1f,  0f, 1f,
            -0.5f,  0.5f, -0.5f,  0f,  0f, -1f,  1f, 0f,
             0.5f,  0.5f, -0.5f,  0f,  0f, -1f,  0f, 0f,
            // Right (+X)
             0.5f, -0.5f,  0.5f,  1f,  0f,  0f,  0f, 1f,
             0.5f, -0.5f, -0.5f,  1f,  0f,  0f,  1f, 1f,
             0.5f,  0.5f, -0.5f,  1f,  0f,  0f,  1f, 0f,
             0.5f, -0.5f,  0.5f,  1f,  0f,  0f,  0f, 1f,
             0.5f,  0.5f, -0.5f,  1f,  0f,  0f,  1f, 0f,
             0.5f,  0.5f,  0.5f,  1f,  0f,  0f,  0f, 0f,
            // Left (-X)
            -0.5f, -0.5f, -0.5f, -1f,  0f,  0f,  0f, 1f,
            -0.5f, -0.5f,  0.5f, -1f,  0f,  0f,  1f, 1f,
            -0.5f,  0.5f,  0.5f, -1f,  0f,  0f,  1f, 0f,
            -0.5f, -0.5f, -0.5f, -1f,  0f,  0f,  0f, 1f,
            -0.5f,  0.5f,  0.5f, -1f,  0f,  0f,  1f, 0f,
            -0.5f,  0.5f, -0.5f, -1f,  0f,  0f,  0f, 0f,
            // Top (+Y)
            -0.5f,  0.5f,  0.5f,  0f,  1f,  0f,  0f, 1f,
             0.5f,  0.5f,  0.5f,  0f,  1f,  0f,  1f, 1f,
             0.5f,  0.5f, -0.5f,  0f,  1f,  0f,  1f, 0f,
            -0.5f,  0.5f,  0.5f,  0f,  1f,  0f,  0f, 1f,
             0.5f,  0.5f, -0.5f,  0f,  1f,  0f,  1f, 0f,
            -0.5f,  0.5f, -0.5f,  0f,  1f,  0f,  0f, 0f,
            // Bottom (-Y)
            -0.5f, -0.5f, -0.5f,  0f, -1f,  0f,  0f, 1f,
             0.5f, -0.5f, -0.5f,  0f, -1f,  0f,  1f, 1f,
             0.5f, -0.5f,  0.5f,  0f, -1f,  0f,  1f, 0f,
            -0.5f, -0.5f, -0.5f,  0f, -1f,  0f,  0f, 1f,
             0.5f, -0.5f,  0.5f,  0f, -1f,  0f,  1f, 0f,
            -0.5f, -0.5f,  0.5f,  0f, -1f,  0f,  0f, 0f,
        )
        return GlMesh(toBuffer(data), 36, true)
    }

    /** Octagonal cylinder centered at origin, height 1 (-0.5..0.5), radius 0.5. */
    fun createCylinder(segments: Int = 10): GlMesh {
        val verts = ArrayList<Float>()
        val r = 0.5f
        for (i in 0 until segments) {
            val a0 = (i.toDouble() / segments) * 2.0 * PI
            val a1 = ((i + 1).toDouble() / segments) * 2.0 * PI
            val x0 = (cos(a0) * r).toFloat()
            val z0 = (sin(a0) * r).toFloat()
            val x1 = (cos(a1) * r).toFloat()
            val z1 = (sin(a1) * r).toFloat()
            val nx0 = cos(a0).toFloat()
            val nz0 = sin(a0).toFloat()
            val nx1 = cos(a1).toFloat()
            val nz1 = sin(a1).toFloat()
            val u0 = i.toFloat() / segments
            val u1 = (i + 1).toFloat() / segments

            // Side quad (2 tris)
            verts.addAll(listOf(x0, -0.5f, z0, nx0, 0f, nz0, u0, 1f))
            verts.addAll(listOf(x1, -0.5f, z1, nx1, 0f, nz1, u1, 1f))
            verts.addAll(listOf(x1,  0.5f, z1, nx1, 0f, nz1, u1, 0f))
            verts.addAll(listOf(x0, -0.5f, z0, nx0, 0f, nz0, u0, 1f))
            verts.addAll(listOf(x1,  0.5f, z1, nx1, 0f, nz1, u1, 0f))
            verts.addAll(listOf(x0,  0.5f, z0, nx0, 0f, nz0, u0, 0f))

            // Top cap
            verts.addAll(listOf(0f, 0.5f, 0f, 0f, 1f, 0f, 0.5f, 0.5f))
            verts.addAll(listOf(x1, 0.5f, z1, 0f, 1f, 0f, u1, 0f))
            verts.addAll(listOf(x0, 0.5f, z0, 0f, 1f, 0f, u0, 0f))

            // Bottom cap
            verts.addAll(listOf(0f, -0.5f, 0f, 0f, -1f, 0f, 0.5f, 0.5f))
            verts.addAll(listOf(x0, -0.5f, z0, 0f, -1f, 0f, u0, 1f))
            verts.addAll(listOf(x1, -0.5f, z1, 0f, -1f, 0f, u1, 1f))
        }
        return GlMesh(toBuffer(verts.toFloatArray()), verts.size / 8, true)
    }

    /** Billboard quad centered at origin (pos3 + uv2). */
    fun createQuad(): GlMesh {
        val data = floatArrayOf(
            -0.5f, -0.5f, 0f, 0f, 1f,
             0.5f, -0.5f, 0f, 1f, 1f,
             0.5f,  0.5f, 0f, 1f, 0f,
            -0.5f, -0.5f, 0f, 0f, 1f,
             0.5f,  0.5f, 0f, 1f, 0f,
            -0.5f,  0.5f, 0f, 0f, 0f,
        )
        return GlMesh(toBuffer(data), 6, false)
    }

    /** Sky dome inward-facing sphere (pos3 only). */
    fun createSkyDome(radius: Float = 160f, stacks: Int = 10, slices: Int = 18): GlMesh {
        val verts = ArrayList<Float>()
        for (i in 0 until stacks) {
            val lat0 = (i.toDouble() / stacks) * PI - PI / 2.0
            val lat1 = ((i + 1).toDouble() / stacks) * PI - PI / 2.0
            for (j in 0 until slices) {
                val lon0 = (j.toDouble() / slices) * 2.0 * PI
                val lon1 = ((j + 1).toDouble() / slices) * 2.0 * PI
                fun pt(lat: Double, lon: Double) = floatArrayOf(
                    (cos(lat) * cos(lon) * radius).toFloat(),
                    (sin(lat) * radius).toFloat(),
                    (cos(lat) * sin(lon) * radius).toFloat(),
                )
                val p00 = pt(lat0, lon0)
                val p01 = pt(lat0, lon1)
                val p10 = pt(lat1, lon0)
                val p11 = pt(lat1, lon1)
                verts.addAll(p00.toList())
                verts.addAll(p10.toList())
                verts.addAll(p11.toList())
                verts.addAll(p00.toList())
                verts.addAll(p11.toList())
                verts.addAll(p01.toList())
            }
        }
        return GlMesh(toBuffer(verts.toFloatArray()), verts.size / 3, false)
    }

    private fun toBuffer(arr: FloatArray): FloatBuffer =
        ByteBuffer.allocateDirect(arr.size * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
            .apply {
                put(arr)
                position(0)
            }
}
