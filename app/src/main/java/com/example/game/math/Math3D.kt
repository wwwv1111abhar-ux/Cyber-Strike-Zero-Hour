package com.example.game.math

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

data class Vec3(
    var x: Float = 0f,
    var y: Float = 0f,
    var z: Float = 0f,
) {
    fun copyOf(): Vec3 = Vec3(x, y, z)

    fun set(nx: Float, ny: Float, nz: Float): Vec3 {
        x = nx; y = ny; z = nz
        return this
    }

    fun set(other: Vec3): Vec3 {
        x = other.x; y = other.y; z = other.z
        return this
    }

    fun lengthSq(): Float = x * x + y * y + z * z

    fun length(): Float = sqrt(lengthSq())

    fun normalize(): Vec3 {
        val len = length()
        if (len > 1e-6f) {
            x /= len; y /= len; z /= len
        }
        return this
    }

    fun normalized(): Vec3 = copyOf().normalize()

    fun distanceTo(other: Vec3): Float {
        val dx = x - other.x
        val dy = y - other.y
        val dz = z - other.z
        return sqrt(dx * dx + dy * dy + dz * dz)
    }

    fun distanceXZ(other: Vec3): Float {
        val dx = x - other.x
        val dz = z - other.z
        return sqrt(dx * dx + dz * dz)
    }

    operator fun plus(other: Vec3) = Vec3(x + other.x, y + other.y, z + other.z)
    operator fun minus(other: Vec3) = Vec3(x - other.x, y - other.y, z - other.z)
    operator fun times(s: Float) = Vec3(x * s, y * s, z * s)
}

data class AABB(
    val minX: Float,
    val minY: Float,
    val minZ: Float,
    val maxX: Float,
    val maxY: Float,
    val maxZ: Float,
    val isWalkableTop: Boolean = false,
    val tag: String = "",
) {
    val centerX: Float get() = (minX + maxX) * 0.5f
    val centerY: Float get() = (minY + maxY) * 0.5f
    val centerZ: Float get() = (minZ + maxZ) * 0.5f
    val sizeX: Float get() = maxX - minX
    val sizeY: Float get() = maxY - minY
    val sizeZ: Float get() = maxZ - minZ

    fun containsXZ(px: Float, pz: Float, margin: Float = 0f): Boolean =
        px >= minX - margin && px <= maxX + margin && pz >= minZ - margin && pz <= maxZ + margin

    fun intersectsRay(
        ox: Float,
        oy: Float,
        oz: Float,
        dx: Float,
        dy: Float,
        dz: Float,
        maxDist: Float,
    ): RayHit? {
        var tMin = 0f
        var tMax = maxDist
        var nx = 0f
        var ny = 0f
        var nz = 0f

        // X slab
        if (abs(dx) < 1e-6f) {
            if (ox < minX || ox > maxX) return null
        } else {
            val inv = 1f / dx
            var t1 = (minX - ox) * inv
            var t2 = (maxX - ox) * inv
            var sign = -1f
            if (t1 > t2) {
                val tmp = t1; t1 = t2; t2 = tmp
                sign = 1f
            }
            if (t1 > tMin) {
                tMin = t1
                nx = sign; ny = 0f; nz = 0f
            }
            tMax = min(tMax, t2)
            if (tMin > tMax) return null
        }

        // Y slab
        if (abs(dy) < 1e-6f) {
            if (oy < minY || oy > maxY) return null
        } else {
            val inv = 1f / dy
            var t1 = (minY - oy) * inv
            var t2 = (maxY - oy) * inv
            var sign = -1f
            if (t1 > t2) {
                val tmp = t1; t1 = t2; t2 = tmp
                sign = 1f
            }
            if (t1 > tMin) {
                tMin = t1
                nx = 0f; ny = sign; nz = 0f
            }
            tMax = min(tMax, t2)
            if (tMin > tMax) return null
        }

        // Z slab
        if (abs(dz) < 1e-6f) {
            if (oz < minZ || oz > maxZ) return null
        } else {
            val inv = 1f / dz
            var t1 = (minZ - oz) * inv
            var t2 = (maxZ - oz) * inv
            var sign = -1f
            if (t1 > t2) {
                val tmp = t1; t1 = t2; t2 = tmp
                sign = 1f
            }
            if (t1 > tMin) {
                tMin = t1
                nx = 0f; ny = 0f; nz = sign
            }
            tMax = min(tMax, t2)
            if (tMin > tMax) return null
        }

        if (tMin < 0f || tMin > maxDist) return null
        return RayHit(
            distance = tMin,
            x = ox + dx * tMin,
            y = oy + dy * tMin,
            z = oz + dz * tMin,
            nx = nx,
            ny = ny,
            nz = nz,
        )
    }

    /** Push a vertical cylinder (pos, radius, height) out horizontally from this box. */
    fun pushOutCylinderXZ(pos: Vec3, radius: Float, height: Float, stepHeight: Float = 0.55f): Boolean {
        // Ignore if above or below box vertically
        if (pos.y + height <= minY + 0.02f) return false
        if (pos.y >= maxY - stepHeight) return false

        val closestX = max(minX, min(pos.x, maxX))
        val closestZ = max(minZ, min(pos.z, maxZ))
        val dx = pos.x - closestX
        val dz = pos.z - closestZ
        val distSq = dx * dx + dz * dz
        if (distSq >= radius * radius) return false

        if (distSq > 1e-6f) {
            val dist = sqrt(distSq)
            val push = radius - dist
            pos.x += (dx / dist) * push
            pos.z += (dz / dist) * push
        } else {
            // Center is inside AABB — push out along shallowest horizontal axis
            val penLeft = abs(pos.x - minX)
            val penRight = abs(maxX - pos.x)
            val penFront = abs(pos.z - minZ)
            val penBack = abs(maxZ - pos.z)
            val minPen = min(min(penLeft, penRight), min(penFront, penBack))
            when (minPen) {
                penLeft -> pos.x = minX - radius
                penRight -> pos.x = maxX + radius
                penFront -> pos.z = minZ - radius
                else -> pos.z = maxZ + radius
            }
        }
        return true
    }
}

data class RayHit(
    val distance: Float,
    val x: Float,
    val y: Float,
    val z: Float,
    val nx: Float,
    val ny: Float,
    val nz: Float,
)

object MathUtil {
    fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t
    fun clamp(v: Float, lo: Float, hi: Float): Float = max(lo, min(hi, v))

    fun lerpAngleDeg(from: Float, to: Float, t: Float): Float {
        var diff = (to - from) % 360f
        if (diff > 180f) diff -= 360f
        if (diff < -180f) diff += 360f
        return from + diff * t
    }

    /** Intersect ray with vertical capsule/cylinder centered at (cx, baseY..baseY+height, cz) */
    fun intersectRayCylinder(
        ox: Float,
        oy: Float,
        oz: Float,
        dx: Float,
        dy: Float,
        dz: Float,
        cx: Float,
        baseY: Float,
        cz: Float,
        radius: Float,
        height: Float,
        maxDist: Float,
    ): RayHit? {
        val lx = ox - cx
        val lz = oz - cz
        val a = dx * dx + dz * dz
        val b = 2f * (lx * dx + lz * dz)
        val c = lx * lx + lz * lz - radius * radius

        var bestT = Float.MAX_VALUE
        if (a > 1e-6f) {
            val disc = b * b - 4f * a * c
            if (disc >= 0f) {
                val sd = sqrt(disc)
                val t0 = (-b - sd) / (2f * a)
                val t1 = (-b + sd) / (2f * a)
                if (t0 >= 0f && t0 <= maxDist) {
                    val hy = oy + dy * t0
                    if (hy >= baseY && hy <= baseY + height) {
                        bestT = t0
                    }
                }
                if (bestT == Float.MAX_VALUE && t1 >= 0f && t1 <= maxDist) {
                    val hy = oy + dy * t1
                    if (hy >= baseY && hy <= baseY + height) {
                        bestT = t1
                    }
                }
            }
        }

        // Also check top cap (for headshots from elevated sniper perch)
        if (abs(dy) > 1e-6f) {
            val tTop = (baseY + height - oy) / dy
            if (tTop >= 0f && tTop <= maxDist && tTop < bestT) {
                val hx = ox + dx * tTop - cx
                val hz = oz + dz * tTop - cz
                if (hx * hx + hz * hz <= radius * radius) {
                    bestT = tTop
                }
            }
        }

        if (bestT > maxDist) return null
        val hx = ox + dx * bestT
        val hy = oy + dy * bestT
        val hz = oz + dz * bestT
        var nx = hx - cx
        var nz = hz - cz
        val nLen = sqrt(nx * nx + nz * nz)
        if (nLen > 1e-4f) {
            nx /= nLen; nz /= nLen
        } else {
            nx = 0f; nz = 1f
        }
        return RayHit(bestT, hx, hy, hz, nx, 0f, nz)
    }

    /** Intersect ray with sphere (used for training targets / barrels / headshot globes) */
    fun intersectRaySphere(
        ox: Float,
        oy: Float,
        oz: Float,
        dx: Float,
        dy: Float,
        dz: Float,
        cx: Float,
        cy: Float,
        cz: Float,
        radius: Float,
        maxDist: Float,
    ): RayHit? {
        val lx = ox - cx
        val ly = oy - cy
        val lz = oz - cz
        val b = lx * dx + ly * dy + lz * dz
        val c = lx * lx + ly * ly + lz * lz - radius * radius
        val disc = b * b - c
        if (disc < 0f) return null
        val t = -b - sqrt(disc)
        if (t < 0f || t > maxDist) return null
        val hx = ox + dx * t
        val hy = oy + dy * t
        val hz = oz + dz * t
        val invR = 1f / max(radius, 1e-4f)
        return RayHit(t, hx, hy, hz, (hx - cx) * invR, (hy - cy) * invR, (hz - cz) * invR)
    }
}
