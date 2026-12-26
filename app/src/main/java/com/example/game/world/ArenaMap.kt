package com.example.game.world

import com.example.game.math.AABB
import com.example.game.math.Vec3

enum class MatType {
    ASPHALT,
    CONCRETE,
    METAL,
    BUILDING,
    CRATE,
    EMISSIVE_CYAN,
    EMISSIVE_ORANGE,
    EMISSIVE_RED,
    SOLID,
}

data class RenderBox(
    val x: Float,
    val y: Float, // center Y
    val z: Float,
    val sx: Float,
    val sy: Float,
    val sz: Float,
    val r: Float,
    val g: Float,
    val b: Float,
    val mat: MatType = MatType.CONCRETE,
    val emissive: Float = 0f,
    val yawDeg: Float = 0f,
    val uvScaleX: Float = 1f,
    val uvScaleY: Float = 1f,
    val isBeacon: Boolean = false,
)

data class RampZone(
    val minX: Float,
    val maxX: Float,
    val minZ: Float,
    val maxZ: Float,
    val baseY: Float,
    val topY: Float,
    val risesToward: RampDir,
)

enum class RampDir { POS_Z, NEG_Z, POS_X, NEG_X }

data class CoverNode(
    val pos: Vec3,
    val blocksFromDirX: Float,
    val blocksFromDirZ: Float,
)

class HazardBarrel(
    val id: Int,
    val basePos: Vec3,
    var hp: Float = 45f,
    var alive: Boolean = true,
    var respawnTimer: Float = 0f,
)

class TrainingTarget(
    val id: Int,
    val basePos: Vec3,
    var x: Float = basePos.x,
    var y: Float = basePos.y,
    var z: Float = basePos.z,
    val moveAmpX: Float = 0f,
    val moveSpeed: Float = 0f,
    var active: Boolean = true,
    var downTimer: Float = 0f,
    var hitFlash: Float = 0f,
)

/**
 * Futuristic urban combat sector ("SECTOR ZERO-9"):
 * - 84m x 84m walled playable combat arena ringed by towering neon-lit skyscrapers
 * - Central elevated military checkpoint platform with 2 climbable ramps
 * - Open-sided Tactical Command Hangar with overhead steel beams & ceiling lights
 * - Destroyed armored vehicles & hover-APCs with glowing hazard trim
 * - Concrete Jersey barriers, military crates, sandbag bunkers, glowing energy pylons
 * - Explosive red/orange hazard barrels scattered tactically near choke points
 * - North Firing Range with animated holographic targets (Training Mode)
 */
class ArenaMap {
    val halfSize = 42f
    val boxes = mutableListOf<RenderBox>()
    val colliders = mutableListOf<AABB>()
    val ramps = mutableListOf<RampZone>()
    val coverNodes = mutableListOf<CoverNode>()
    val patrolPoints = mutableListOf<Vec3>()
    val enemySpawnPoints = mutableListOf<Vec3>()
    val initialBarrels = mutableListOf<Vec3>()
    val trainingTargetSpecs = mutableListOf<Triple<Vec3, Float, Float>>() // pos, ampX, speed
    val radarWalls = mutableListOf<AABB>()
    val shadowZones = mutableListOf<Triple<Float, Float, Float>>() // x, z, radius

    init {
        buildFloorAndRoads()
        buildPerimeterAndSkyscrapers()
        buildCentralCheckpoint()
        buildCommandHangar()
        buildVehicles()
        buildCoverAndBarriers()
        buildLightingPylons()
        buildBarrels()
        buildAiNodes()
        buildTrainingRangeSpecs()
    }

    private fun addSolidBox(
        minX: Float,
        minY: Float,
        minZ: Float,
        maxX: Float,
        maxY: Float,
        maxZ: Float,
        r: Float,
        g: Float,
        b: Float,
        mat: MatType = MatType.CONCRETE,
        emissive: Float = 0f,
        uvScaleX: Float = 1f,
        uvScaleY: Float = 1f,
        addCollider: Boolean = true,
        isWalkableTop: Boolean = false,
        addToRadar: Boolean = true,
    ) {
        val sx = maxX - minX
        val sy = maxY - minY
        val sz = maxZ - minZ
        boxes.add(
            RenderBox(
                x = (minX + maxX) * 0.5f,
                y = (minY + maxY) * 0.5f,
                z = (minZ + maxZ) * 0.5f,
                sx = sx,
                sy = sy,
                sz = sz,
                r = r, g = g, b = b,
                mat = mat,
                emissive = emissive,
                uvScaleX = uvScaleX,
                uvScaleY = uvScaleY,
            )
        )
        if (addCollider) {
            val aabb = AABB(minX, minY, minZ, maxX, maxY, maxZ, isWalkableTop)
            colliders.add(aabb)
            if (addToRadar && maxY > 0.7f) radarWalls.add(aabb)
        }
    }

    private fun addDecorBox(
        cx: Float, cy: Float, cz: Float,
        sx: Float, sy: Float, sz: Float,
        r: Float, g: Float, b: Float,
        mat: MatType = MatType.METAL,
        emissive: Float = 0f,
        yawDeg: Float = 0f,
        isBeacon: Boolean = false,
        uvScaleX: Float = 1f,
        uvScaleY: Float = 1f,
    ) {
        boxes.add(
            RenderBox(cx, cy, cz, sx, sy, sz, r, g, b, mat, emissive, yawDeg, uvScaleX, uvScaleY, isBeacon)
        )
    }

    private fun buildFloorAndRoads() {
        // Main asphalt ground deck
        addDecorBox(0f, -0.25f, 0f, 130f, 0.5f, 130f, 0.24f, 0.28f, 0.34f, MatType.ASPHALT, uvScaleX = 16f, uvScaleY = 16f)

        // Glowing tactical cyan street guide lines (cross-axis)
        addDecorBox(0f, 0.02f, 0f, 0.28f, 0.04f, 80f, 0.0f, 0.85f, 1.0f, MatType.EMISSIVE_CYAN, emissive = 0.75f)
        addDecorBox(0f, 0.02f, 0f, 80f, 0.04f, 0.28f, 0.0f, 0.85f, 1.0f, MatType.EMISSIVE_CYAN, emissive = 0.75f)

        // Side lane amber dashed markings
        for (i in -36..36 step 12) {
            if (i == 0) continue
            addDecorBox(-8f, 0.02f, i.toFloat(), 0.22f, 0.04f, 4.5f, 1.0f, 0.52f, 0.08f, MatType.EMISSIVE_ORANGE, emissive = 0.55f)
            addDecorBox(8f, 0.02f, i.toFloat(), 0.22f, 0.04f, 4.5f, 1.0f, 0.52f, 0.08f, MatType.EMISSIVE_ORANGE, emissive = 0.55f)
            addDecorBox(i.toFloat(), 0.02f, -8f, 4.5f, 0.04f, 0.22f, 1.0f, 0.52f, 0.08f, MatType.EMISSIVE_ORANGE, emissive = 0.55f)
            addDecorBox(i.toFloat(), 0.02f, 8f, 4.5f, 0.04f, 0.22f, 1.0f, 0.52f, 0.08f, MatType.EMISSIVE_ORANGE, emissive = 0.55f)
        }

        // Raised concrete outer sidewalks
        addDecorBox(0f, 0.05f, -38f, 82f, 0.1f, 8f, 0.30f, 0.35f, 0.42f, MatType.CONCRETE, uvScaleX = 10f, uvScaleY = 1f)
        addDecorBox(0f, 0.05f, 38f, 82f, 0.1f, 8f, 0.30f, 0.35f, 0.42f, MatType.CONCRETE, uvScaleX = 10f, uvScaleY = 1f)
        addDecorBox(-38f, 0.05f, 0f, 8f, 0.1f, 68f, 0.30f, 0.35f, 0.42f, MatType.CONCRETE, uvScaleX = 1f, uvScaleY = 8f)
        addDecorBox(38f, 0.05f, 0f, 8f, 0.1f, 68f, 0.30f, 0.35f, 0.42f, MatType.CONCRETE, uvScaleX = 1f, uvScaleY = 8f)
    }

    private fun buildPerimeterAndSkyscrapers() {
        // Blast perimeter walls
        val h = 4.2f
        val s = halfSize
        addSolidBox(-s - 1.5f, 0f, -s - 1.5f, s + 1.5f, h, -s, 0.25f, 0.30f, 0.36f, MatType.CONCRETE, uvScaleX = 14f, uvScaleY = 1.2f, addToRadar = false)
        addSolidBox(-s - 1.5f, 0f, s, s + 1.5f, h, s + 1.5f, 0.25f, 0.30f, 0.36f, MatType.CONCRETE, uvScaleX = 14f, uvScaleY = 1.2f, addToRadar = false)
        addSolidBox(-s - 1.5f, 0f, -s, -s, h, s, 0.25f, 0.30f, 0.36f, MatType.CONCRETE, uvScaleX = 14f, uvScaleY = 1.2f, addToRadar = false)
        addSolidBox(s, 0f, -s, s + 1.5f, h, s, 0.25f, 0.30f, 0.36f, MatType.CONCRETE, uvScaleX = 14f, uvScaleY = 1.2f, addToRadar = false)

        // Glowing security trim strips along perimeter walls
        addDecorBox(0f, 3.8f, -s + 0.08f, s * 2f, 0.18f, 0.16f, 0.0f, 0.85f, 1.0f, MatType.EMISSIVE_CYAN, emissive = 0.85f)
        addDecorBox(0f, 3.8f, s - 0.08f, s * 2f, 0.18f, 0.16f, 1.0f, 0.45f, 0.05f, MatType.EMISSIVE_ORANGE, emissive = 0.85f)
        addDecorBox(-s + 0.08f, 3.8f, 0f, 0.16f, 0.18f, s * 2f, 0.0f, 0.85f, 1.0f, MatType.EMISSIVE_CYAN, emissive = 0.85f)
        addDecorBox(s - 0.08f, 3.8f, 0f, 0.16f, 0.18f, s * 2f, 1.0f, 0.45f, 0.05f, MatType.EMISSIVE_ORANGE, emissive = 0.85f)

        // Towering futuristic skyscrapers ringing the arena skyline
        data class TowerSpec(val x: Float, val z: Float, val w: Float, val d: Float, val h: Float, val tint: Int)
        val towers = listOf(
            TowerSpec(-58f, -54f, 18f, 18f, 56f, 0),
            TowerSpec(-32f, -62f, 20f, 16f, 74f, 1),
            TowerSpec(0f, -66f, 26f, 18f, 88f, 2),
            TowerSpec(32f, -60f, 18f, 16f, 64f, 0),
            TowerSpec(58f, -52f, 20f, 20f, 72f, 1),
            TowerSpec(-62f, -24f, 16f, 22f, 62f, 2),
            TowerSpec(-64f, 8f, 18f, 20f, 80f, 0),
            TowerSpec(-60f, 38f, 18f, 20f, 52f, 1),
            TowerSpec(62f, -20f, 18f, 22f, 70f, 1),
            TowerSpec(64f, 14f, 18f, 20f, 84f, 2),
            TowerSpec(60f, 42f, 18f, 18f, 58f, 0),
            TowerSpec(-34f, 62f, 22f, 16f, 66f, 2),
            TowerSpec(2f, 66f, 24f, 18f, 76f, 0),
            TowerSpec(34f, 62f, 20f, 16f, 54f, 1),
        )
        towers.forEach { t ->
            val (r, g, b) = when (t.tint) {
                0 -> Triple(0.24f, 0.30f, 0.39f)
                1 -> Triple(0.20f, 0.25f, 0.33f)
                else -> Triple(0.26f, 0.28f, 0.34f)
            }
            addDecorBox(t.x, t.h * 0.5f, t.z, t.w, t.h, t.d, r, g, b, MatType.BUILDING, uvScaleX = 2f, uvScaleY = (t.h / 14f))
            // Rooftop glowing corporate band
            val bandColor = if (t.tint == 1) Triple(1.0f, 0.48f, 0.08f) else Triple(0.0f, 0.88f, 1.0f)
            addDecorBox(t.x, t.h - 2.2f, t.z, t.w + 0.3f, 0.7f, t.d + 0.3f, bandColor.first, bandColor.second, bandColor.third, MatType.EMISSIVE_CYAN, emissive = 0.9f)
            // Rooftop antenna & blinking red beacon
            addDecorBox(t.x, t.h + 5f, t.z, 0.4f, 10f, 0.4f, 0.35f, 0.40f, 0.46f, MatType.METAL)
            addDecorBox(t.x, t.h + 10.3f, t.z, 0.9f, 0.9f, 0.9f, 1.0f, 0.16f, 0.12f, MatType.EMISSIVE_RED, emissive = 1.0f, isBeacon = true)
        }
    }

    private fun buildCentralCheckpoint() {
        // Elevated central tactical deck (height 1.8m) with walkable top
        addSolidBox(-6f, 0f, -5.5f, 6f, 1.8f, 5.5f, 0.34f, 0.39f, 0.46f, MatType.CONCRETE, uvScaleX = 3f, uvScaleY = 1f, isWalkableTop = true)
        // Cyan deck edge light bars
        addDecorBox(0f, 1.75f, 5.55f, 12f, 0.16f, 0.16f, 0.0f, 0.9f, 1.0f, MatType.EMISSIVE_CYAN, emissive = 0.9f)
        addDecorBox(0f, 1.75f, -5.55f, 12f, 0.16f, 0.16f, 0.0f, 0.9f, 1.0f, MatType.EMISSIVE_CYAN, emissive = 0.9f)

        // Two opposing climbable ramps (West -> platform, East -> platform)
        ramps.add(RampZone(minX = -11.5f, maxX = -6f, minZ = -2.2f, maxZ = 2.2f, baseY = 0f, topY = 1.8f, risesToward = RampDir.POS_X))
        ramps.add(RampZone(minX = 6f, maxX = 11.5f, minZ = -2.2f, maxZ = 2.2f, baseY = 0f, topY = 1.8f, risesToward = RampDir.NEG_X))
        // Visual stair-stepped ramp geometry (7 clean steps each side)
        for (i in 0..6) {
            val frac = (i + 1) / 7f
            val h = 1.8f * frac
            val lx = -11.5f + i * (5.5f / 7f)
            addDecorBox(lx + 0.4f, h * 0.5f, 0f, 0.85f, h, 4.4f, 0.28f, 0.33f, 0.40f, MatType.METAL)
            val rx = 11.5f - i * (5.5f / 7f)
            addDecorBox(rx - 0.4f, h * 0.5f, 0f, 0.85f, h, 4.4f, 0.28f, 0.33f, 0.40f, MatType.METAL)
        }

        // Low parapet cover walls atop the central platform
        addSolidBox(-5.2f, 1.8f, 4.5f, -1.6f, 2.95f, 5.3f, 0.38f, 0.42f, 0.48f, MatType.METAL, addToRadar = false)
        addSolidBox(1.6f, 1.8f, 4.5f, 5.2f, 2.95f, 5.3f, 0.38f, 0.42f, 0.48f, MatType.METAL, addToRadar = false)
        addSolidBox(-5.2f, 1.8f, -5.3f, -1.6f, 2.95f, -4.5f, 0.38f, 0.42f, 0.48f, MatType.METAL, addToRadar = false)
        addSolidBox(1.6f, 1.8f, -5.3f, 5.2f, 2.95f, -4.5f, 0.38f, 0.42f, 0.48f, MatType.METAL, addToRadar = false)

        // Central holographic command beacon spire
        addSolidBox(-0.55f, 1.8f, -0.55f, 0.55f, 3.3f, 0.55f, 0.20f, 0.26f, 0.34f, MatType.METAL, addToRadar = false)
        addDecorBox(0f, 3.7f, 0f, 0.8f, 0.8f, 0.8f, 0.0f, 0.92f, 1.0f, MatType.EMISSIVE_CYAN, emissive = 1.0f, yawDeg = 45f)
    }

    private fun buildCommandHangar() {
        // West interior combat bunker / open command hangar
        val hx = -25f
        val hz = 0f
        // 4 sturdy steel support pillars
        addSolidBox(hx - 6.5f, 0f, hz - 9f, hx - 5.2f, 5.8f, hz - 7.7f, 0.28f, 0.33f, 0.39f, MatType.METAL)
        addSolidBox(hx + 5.2f, 0f, hz - 9f, hx + 6.5f, 5.8f, hz - 7.7f, 0.28f, 0.33f, 0.39f, MatType.METAL)
        addSolidBox(hx - 6.5f, 0f, hz + 7.7f, hx - 5.2f, 5.8f, hz + 9f, 0.28f, 0.33f, 0.39f, MatType.METAL)
        addSolidBox(hx + 5.2f, 0f, hz + 7.7f, hx + 6.5f, 5.8f, hz + 9f, 0.28f, 0.33f, 0.39f, MatType.METAL)
        // Back wall partially enclosing west side
        addSolidBox(hx - 6.8f, 0f, hz - 8.5f, hx - 5.8f, 5.5f, hz + 8.5f, 0.24f, 0.29f, 0.35f, MatType.CONCRETE, uvScaleX = 4f, uvScaleY = 1.5f)
        // Roof canopy (overhead cover & cinematic interior lighting)
        addDecorBox(hx, 5.95f, hz, 14f, 0.55f, 19f, 0.22f, 0.27f, 0.34f, MatType.METAL, uvScaleX = 4f, uvScaleY = 5f)
        // Warm amber interior ceiling strips
        addDecorBox(hx, 5.58f, hz - 4f, 8f, 0.14f, 0.5f, 1.0f, 0.65f, 0.18f, MatType.EMISSIVE_ORANGE, emissive = 0.95f)
        addDecorBox(hx, 5.58f, hz + 4f, 8f, 0.14f, 0.5f, 0.0f, 0.90f, 1.0f, MatType.EMISSIVE_CYAN, emissive = 0.95f)
        // Interior tactical server racks / cover blocks
        addSolidBox(hx - 1.5f, 0f, hz - 3.6f, hx + 1.8f, 1.9f, hz - 2.2f, 0.19f, 0.25f, 0.32f, MatType.CRATE)
        addSolidBox(hx - 1.5f, 0f, hz + 2.2f, hx + 1.8f, 1.9f, hz + 3.6f, 0.19f, 0.25f, 0.32f, MatType.CRATE)

        // East fortified military checkpoint building
        val ex = 26f
        val ez = -2f
        addSolidBox(ex - 4.5f, 0f, ez - 7f, ex + 4.5f, 4.6f, ez - 6f, 0.28f, 0.32f, 0.38f, MatType.CONCRETE, uvScaleX = 2.5f, uvScaleY = 1.2f)
        addSolidBox(ex + 3.6f, 0f, ez - 6f, ex + 4.6f, 4.6f, ez + 6f, 0.28f, 0.32f, 0.38f, MatType.CONCRETE, uvScaleX = 2.5f, uvScaleY = 1.2f)
        addSolidBox(ex - 4.5f, 0f, ez + 6f, ex + 4.5f, 4.6f, ez + 7f, 0.28f, 0.32f, 0.38f, MatType.CONCRETE, uvScaleX = 2.5f, uvScaleY = 1.2f)
        addDecorBox(ex, 4.75f, ez, 10f, 0.45f, 14f, 0.22f, 0.27f, 0.33f, MatType.METAL)
        addDecorBox(ex - 4.55f, 4.25f, ez, 0.2f, 0.25f, 13f, 1.0f, 0.48f, 0.06f, MatType.EMISSIVE_ORANGE, emissive = 0.9f)
        // Interior cover crate
        addSolidBox(ex - 1.5f, 0f, ez - 1.2f, ex + 1.0f, 1.35f, ez + 1.2f, 0.34f, 0.30f, 0.24f, MatType.CRATE)
    }

    private fun buildVehicles() {
        // Destroyed armored hover-APC #1 (South-West quadrant)
        addDestroyedVehicle(cx = -14f, cz = 18f, yaw = 22f, r = 0.25f, g = 0.31f, b = 0.30f)
        // Destroyed armored hover-APC #2 (North-East quadrant)
        addDestroyedVehicle(cx = 16f, cz = -18f, yaw = -32f, r = 0.30f, g = 0.28f, b = 0.26f)
        // Military transport truck wreck (South-East quadrant)
        addDestroyedVehicle(cx = 19f, cz = 20f, yaw = 14f, r = 0.26f, g = 0.29f, b = 0.34f)
        // Forward scout buggy wreck (North-West quadrant)
        addDestroyedVehicle(cx = -16f, cz = -20f, yaw = -18f, r = 0.28f, g = 0.33f, b = 0.38f)
    }

    private fun addDestroyedVehicle(cx: Float, cz: Float, yaw: Float, r: Float, g: Float, b: Float) {
        // Axis-aligned collision footprint
        addSolidBox(cx - 2.3f, 0f, cz - 1.35f, cx + 2.3f, 1.65f, cz + 1.35f, r, g, b, MatType.METAL, addCollider = true)
        // Upper turret / cab
        addDecorBox(cx - 0.3f, 2.0f, cz, 2.1f, 0.9f, 1.65f, r * 0.85f, g * 0.85f, b * 0.9f, MatType.METAL, yawDeg = yaw)
        // Broken hazard rear glow bar
        addDecorBox(cx + 2.15f, 1.15f, cz, 0.18f, 0.28f, 1.9f, 1.0f, 0.35f, 0.05f, MatType.EMISSIVE_ORANGE, emissive = 0.85f)
        // Headlight remnants
        addDecorBox(cx - 2.15f, 1.1f, cz - 0.7f, 0.18f, 0.24f, 0.45f, 0.0f, 0.88f, 1.0f, MatType.EMISSIVE_CYAN, emissive = 0.9f)
        shadowZones.add(Triple(cx, cz, 2.9f))
    }

    private fun buildCoverAndBarriers() {
        // Jersey concrete barriers creating clean tactical lanes
        val barrierCoords = listOf(
            Triple(-11f, 11f, true),
            Triple(11f, 11f, true),
            Triple(-11f, -11f, true),
            Triple(11f, -11f, true),
            Triple(0f, 15.5f, true),
            Triple(0f, -15.5f, true),
            Triple(-6f, 27f, true),
            Triple(6f, 27f, true),
            Triple(-22f, 26f, false),
            Triple(22f, 26f, false),
            Triple(-22f, -26f, false),
            Triple(22f, -26f, false),
        )
        barrierCoords.forEach { (x, z, wideX) ->
            val hw = if (wideX) 2.2f else 0.55f
            val hd = if (wideX) 0.55f else 2.2f
            addSolidBox(x - hw, 0f, z - hd, x + hw, 1.25f, z + hd, 0.40f, 0.45f, 0.50f, MatType.CONCRETE)
            // Warning hazard stripe on top
            addDecorBox(x, 1.28f, z, hw * 1.8f, 0.1f, hd * 1.6f, 1.0f, 0.55f, 0.08f, MatType.EMISSIVE_ORANGE, emissive = 0.45f)
        }

        // Stacked tactical cyber-supply crates
        val crateClusters = listOf(
            Triple(-3f, 22f, 1.4f),
            Triple(3.5f, 22f, 1.4f),
            Triple(-16f, 6f, 1.6f),
            Triple(16f, 7f, 1.6f),
            Triple(15f, -9f, 1.5f),
            Triple(-15f, -9f, 1.5f),
        )
        crateClusters.forEach { (x, z, sz) ->
            addSolidBox(x - sz * 0.5f, 0f, z - sz * 0.5f, x + sz * 0.5f, sz, z + sz * 0.5f, 0.25f, 0.34f, 0.42f, MatType.CRATE)
            addDecorBox(x, sz + 0.06f, z, sz * 0.8f, 0.08f, sz * 0.8f, 0.0f, 0.82f, 1.0f, MatType.EMISSIVE_CYAN, emissive = 0.35f)
        }
    }

    private fun buildLightingPylons() {
        val pylons = listOf(
            Pair(-18f, 12f), Pair(18f, 12f),
            Pair(-18f, -12f), Pair(18f, -12f),
            Pair(-32f, 28f), Pair(32f, 28f),
            Pair(-32f, -28f), Pair(32f, -28f),
        )
        pylons.forEachIndexed { idx, (x, z) ->
            addSolidBox(x - 0.3f, 0f, z - 0.3f, x + 0.3f, 6.2f, z + 0.3f, 0.22f, 0.27f, 0.33f, MatType.METAL, addToRadar = false)
            val isCyan = idx % 2 == 0
            addDecorBox(
                x, 6.4f, z, 1.2f, 0.45f, 1.2f,
                if (isCyan) 0.0f else 1.0f,
                if (isCyan) 0.92f else 0.52f,
                if (isCyan) 1.0f else 0.08f,
                if (isCyan) MatType.EMISSIVE_CYAN else MatType.EMISSIVE_ORANGE,
                emissive = 1.0f,
            )
        }
    }

    private fun buildBarrels() {
        initialBarrels.addAll(
            listOf(
                Vec3(-8.5f, 0f, 12.2f),
                Vec3(8.5f, 0f, 12.2f),
                Vec3(-13f, 0f, -15f),
                Vec3(13f, 0f, -14.5f),
                Vec3(-21f, 0f, 3f),
                Vec3(20.5f, 0f, -6f),
                Vec3(0f, 0f, -13.5f),
                Vec3(16.5f, 0f, 17f),
            )
        )
    }

    private fun buildAiNodes() {
        // Cover nodes positioned on safe sides of major barriers/crates
        val nodes = listOf(
            CoverNode(Vec3(-11f, 0f, 9.2f), 0f, 1f),
            CoverNode(Vec3(-11f, 0f, 12.8f), 0f, -1f),
            CoverNode(Vec3(11f, 0f, 9.2f), 0f, 1f),
            CoverNode(Vec3(11f, 0f, 12.8f), 0f, -1f),
            CoverNode(Vec3(-11f, 0f, -9.2f), 0f, -1f),
            CoverNode(Vec3(11f, 0f, -9.2f), 0f, -1f),
            CoverNode(Vec3(0f, 0f, 13.7f), 0f, 1f),
            CoverNode(Vec3(0f, 0f, -13.7f), 0f, -1f),
            CoverNode(Vec3(-16f, 0f, 8.2f), 0f, -1f),
            CoverNode(Vec3(16f, 0f, 9.2f), 0f, -1f),
            CoverNode(Vec3(-21f, 0f, -3f), -1f, 0f),
            CoverNode(Vec3(22f, 0f, -2f), 1f, 0f),
            CoverNode(Vec3(-14f, 0f, 15.5f), 0f, 1f),
            CoverNode(Vec3(16f, 0f, -15.5f), 0f, -1f),
            CoverNode(Vec3(-6f, 0f, 25f), 0f, 1f),
            CoverNode(Vec3(6f, 0f, 25f), 0f, 1f),
        )
        coverNodes.addAll(nodes)

        patrolPoints.addAll(
            listOf(
                Vec3(0f, 0f, -22f),
                Vec3(-22f, 0f, -18f),
                Vec3(22f, 0f, -18f),
                Vec3(-20f, 0f, 18f),
                Vec3(20f, 0f, 18f),
                Vec3(-14f, 0f, 0f),
                Vec3(14f, 0f, 0f),
                Vec3(0f, 0f, 12f),
            )
        )

        enemySpawnPoints.addAll(
            listOf(
                Vec3(-28f, 0f, -28f),
                Vec3(28f, 0f, -28f),
                Vec3(0f, 0f, -33f),
                Vec3(-33f, 0f, -10f),
                Vec3(33f, 0f, -12f),
                Vec3(-30f, 0f, 18f),
                Vec3(30f, 0f, 16f),
                Vec3(-12f, 0f, -32f),
                Vec3(12f, 0f, -32f),
            )
        )
    }

    private fun buildTrainingRangeSpecs() {
        trainingTargetSpecs.addAll(
            listOf(
                Triple(Vec3(-6f, 1.55f, -19f), 0f, 0f),
                Triple(Vec3(0f, 1.55f, -21f), 4.5f, 1.3f),
                Triple(Vec3(6f, 1.55f, -19f), 0f, 0f),
                Triple(Vec3(-12f, 2.2f, -29f), 3.0f, 1.8f),
                Triple(Vec3(0f, 2.6f, -31f), 6.5f, 1.1f),
                Triple(Vec3(12f, 2.2f, -29f), 3.0f, 1.6f),
            )
        )
    }

    fun getFloorHeightAt(x: Float, z: Float, currentY: Float): Float {
        var best = 0f
        // Walkable box tops (central elevated platform)
        for (c in colliders) {
            if (!c.isWalkableTop) continue
            if (x >= c.minX - 0.15f && x <= c.maxX + 0.15f && z >= c.minZ - 0.15f && z <= c.maxZ + 0.15f) {
                if (c.maxY <= currentY + 0.65f && c.maxY > best) {
                    best = c.maxY
                }
            }
        }
        // Ramps
        for (r in ramps) {
            if (x >= r.minX && x <= r.maxX && z >= r.minZ && z <= r.maxZ) {
                val frac = when (r.risesToward) {
                    RampDir.POS_X -> (x - r.minX) / (r.maxX - r.minX)
                    RampDir.NEG_X -> (r.maxX - x) / (r.maxX - r.minX)
                    RampDir.POS_Z -> (z - r.minZ) / (r.maxZ - r.minZ)
                    RampDir.NEG_Z -> (r.maxZ - z) / (r.maxZ - r.minZ)
                }.coerceIn(0f, 1f)
                val y = r.baseY + (r.topY - r.baseY) * frac
                if (y <= currentY + 0.75f && y > best) {
                    best = y
                }
            }
        }
        return best
    }

    fun hasLineOfSight(a: Vec3, b: Vec3): Boolean {
        val dx = b.x - a.x
        val dy = b.y - a.y
        val dz = b.z - a.z
        val dist = kotlin.math.sqrt(dx * dx + dy * dy + dz * dz)
        if (dist < 0.05f) return true
        val inv = 1f / dist
        val ndx = dx * inv
        val ndy = dy * inv
        val ndz = dz * inv
        for (c in colliders) {
            val hit = c.intersectsRay(a.x, a.y, a.z, ndx, ndy, ndz, dist - 0.15f)
            if (hit != null) return false
        }
        return true
    }
}
