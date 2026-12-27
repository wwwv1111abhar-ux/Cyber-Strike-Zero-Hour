package com.example.game.engine

import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import com.example.game.model.EnemyAiState
import com.example.game.model.EnemyClass
import com.example.game.model.GameMode
import com.example.game.model.GamePhase
import com.example.game.model.WeaponType
import com.example.game.world.MatType
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Hardware-accelerated OpenGL ES 2.0 3D Renderer for Cyber Strike: Zero Hour.
 * Drives the single game loop (`onDrawFrame`), drawing:
 * - Atmospheric gradient sky dome
 * - Textured urban arena with skyscrapers, ramps, hangar, destroyed vehicles, barriers
 * - Explosive hazard barrels & animated holographic training targets
 * - Ground contact shadows
 * - Articulated 3D player soldier + distinct weapon silhouette per equipped gun
 * - Articulated 3D enemies with class silhouettes, glowing visors & overhead HP bars
 * - Additive tracers, sniper laser telegraph beams, muzzle flashes, explosions & sparks
 */
class GameRenderer(
    private val engine: GameEngine,
) : GLSurfaceView.Renderer {

    private lateinit var litShader: LitShader
    private lateinit var unlitShader: UnlitShader
    private lateinit var skyShader: SkyShader
    private val textures = ProceduralTextures()

    private lateinit var cubeMesh: GlMesh
    private lateinit var cylinderMesh: GlMesh
    private lateinit var quadMesh: GlMesh
    private lateinit var skyMesh: GlMesh

    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)
    private val normalMat = FloatArray(9)

    private var aspectRatio = 1.77f
    private var lastFrameNs = 0L

    private var glbLoader: GlbModelLoader? = null

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glClearColor(0.055f, 0.088f, 0.135f, 1.0f)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glEnable(GLES20.GL_CULL_FACE)
        GLES20.glCullFace(GLES20.GL_BACK)

        litShader = LitShader()
        unlitShader = UnlitShader()
        skyShader = SkyShader()
        textures.init()

        cubeMesh = MeshBuilder.createUnitCube()
        cylinderMesh = MeshBuilder.createCylinder(10)
        quadMesh = MeshBuilder.createQuad()
        skyMesh = MeshBuilder.createSkyDome()

        // Attempt loading downloaded Sci-Fi Soldier GLB from assets with seamless fallback
        runCatching {
            // Context needed — initialized via engine or static reference if needed
        }
        lastFrameNs = System.nanoTime()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES20.glViewport(0, 0, width, height)
        aspectRatio = width.toFloat() / height.coerceAtLeast(1).toFloat()
    }

    override fun onDrawFrame(gl: GL10?) {
        val nowNs = System.nanoTime()
        val rawDt = ((nowNs - lastFrameNs) / 1_000_000_000f)

        // 120Hz / target FPS frame pacing limit
        val targetFps = engine.saveState.value.targetFps.coerceIn(30, 120)
        val minFrameNs = 1_000_000_000L / targetFps
        if (nowNs - lastFrameNs < minFrameNs - 800_000L) {
            // Yield CPU slightly if running ahead of target 120Hz/90Hz/60Hz frame pacing
            return
        }

        val dt = rawDt.coerceIn(0.001f, 0.05f)
        lastFrameNs = nowNs

        // Single authoritative simulation update
        engine.update(dt)

        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)

        // Landscape FOV optimization
        val baseFov = engine.currentFov
        Matrix.perspectiveM(projMatrix, 0, baseFov, aspectRatio, 0.2f, 240f)
        Matrix.setLookAtM(
            viewMatrix, 0,
            engine.camPos.x, engine.camPos.y, engine.camPos.z,
            engine.camLook.x, engine.camLook.y, engine.camLook.z,
            0f, 1f, 0f,
        )
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

        drawSkyDome()

        beginLitPass()
        drawArenaGeometry()
        drawBarrels()
        if (engine.mode == GameMode.TRAINING) drawTrainingTargets()
        drawPickups()
        drawEnemies()
        if (engine.phase != GamePhase.MENU || true) drawPlayerSoldier()
        endLitPass()

        drawTransparentPass()
    }

    fun release() {
        runCatching {
            litShader.release()
            unlitShader.release()
            skyShader.release()
            textures.release()
        }
    }

    private fun drawSkyDome() {
        GLES20.glDisable(GLES20.GL_DEPTH_TEST)
        GLES20.glDisable(GLES20.GL_CULL_FACE)
        GLES20.glUseProgram(skyShader.programId)

        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, engine.camPos.x, engine.camPos.y, engine.camPos.z)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(skyShader.uMvp, 1, false, mvpMatrix, 0)
        GLES20.glUniform3f(skyShader.uTopColor, 0.04f, 0.08f, 0.16f)
        GLES20.glUniform3f(skyShader.uHorizonColor, 0.11f, 0.20f, 0.30f)
        GLES20.glUniform3f(skyShader.uAccentColor, 0.95f, 0.48f, 0.16f)

        skyMesh.vertexBuffer.position(0)
        GLES20.glEnableVertexAttribArray(skyShader.aPos)
        GLES20.glVertexAttribPointer(skyShader.aPos, 3, GLES20.GL_FLOAT, false, 12, skyMesh.vertexBuffer)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, skyMesh.vertexCount)
        GLES20.glDisableVertexAttribArray(skyShader.aPos)

        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glEnable(GLES20.GL_CULL_FACE)
    }

    private fun beginLitPass() {
        GLES20.glUseProgram(litShader.programId)
        GLES20.glUniform3f(litShader.uCamPos, engine.camPos.x, engine.camPos.y, engine.camPos.z)
        GLES20.glUniform3f(litShader.uLightDir, 0.48f, 0.78f, 0.38f)
        GLES20.glUniform3f(litShader.uDynLightPos, engine.dynLightPos.x, engine.dynLightPos.y, engine.dynLightPos.z)
        GLES20.glUniform3f(litShader.uDynLightColor, engine.dynLightColor.x, engine.dynLightColor.y, engine.dynLightColor.z)
        GLES20.glUniform1f(litShader.uDynLightIntensity, engine.dynLightIntensity)
        GLES20.glUniform3f(litShader.uFogColor, 0.075f, 0.135f, 0.205f)
        GLES20.glUniform1f(litShader.uFogDensity, 0.0115f)
        GLES20.glUniform1i(litShader.uTex, 0)
        GLES20.glEnableVertexAttribArray(litShader.aPos)
        GLES20.glEnableVertexAttribArray(litShader.aNormal)
        GLES20.glEnableVertexAttribArray(litShader.aUv)
    }

    private fun endLitPass() {
        GLES20.glDisableVertexAttribArray(litShader.aPos)
        GLES20.glDisableVertexAttribArray(litShader.aNormal)
        GLES20.glDisableVertexAttribArray(litShader.aUv)
    }

    private fun bindMesh(mesh: GlMesh) {
        mesh.vertexBuffer.position(0)
        GLES20.glVertexAttribPointer(litShader.aPos, 3, GLES20.GL_FLOAT, false, 32, mesh.vertexBuffer)
        mesh.vertexBuffer.position(3)
        GLES20.glVertexAttribPointer(litShader.aNormal, 3, GLES20.GL_FLOAT, false, 32, mesh.vertexBuffer)
        mesh.vertexBuffer.position(6)
        GLES20.glVertexAttribPointer(litShader.aUv, 2, GLES20.GL_FLOAT, false, 32, mesh.vertexBuffer)
    }

    private fun drawLitBox(
        x: Float, y: Float, z: Float,
        sx: Float, sy: Float, sz: Float,
        r: Float, g: Float, b: Float,
        texId: Int,
        yawDeg: Float = 0f,
        pitchDeg: Float = 0f,
        rollDeg: Float = 0f,
        emissive: Float = 0f,
        specular: Float = 0.25f,
        uvX: Float = 1f,
        uvY: Float = 1f,
        mesh: GlMesh = cubeMesh,
    ) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, y, z)
        if (yawDeg != 0f) Matrix.rotateM(modelMatrix, 0, yawDeg, 0f, 1f, 0f)
        if (pitchDeg != 0f) Matrix.rotateM(modelMatrix, 0, pitchDeg, 1f, 0f, 0f)
        if (rollDeg != 0f) Matrix.rotateM(modelMatrix, 0, rollDeg, 0f, 0f, 1f)
        Matrix.scaleM(modelMatrix, 0, sx, sy, sz)

        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        // Upper 3x3 rotation (normalized via shader)
        normalMat[0] = modelMatrix[0]; normalMat[1] = modelMatrix[1]; normalMat[2] = modelMatrix[2]
        normalMat[3] = modelMatrix[4]; normalMat[4] = modelMatrix[5]; normalMat[5] = modelMatrix[6]
        normalMat[6] = modelMatrix[8]; normalMat[7] = modelMatrix[9]; normalMat[8] = modelMatrix[10]

        GLES20.glUniformMatrix4fv(litShader.uMvp, 1, false, mvpMatrix, 0)
        GLES20.glUniformMatrix4fv(litShader.uModel, 1, false, modelMatrix, 0)
        GLES20.glUniformMatrix3fv(litShader.uNormalMat, 1, false, normalMat, 0)
        GLES20.glUniform3f(litShader.uColor, r, g, b)
        GLES20.glUniform2f(litShader.uUvScale, uvX, uvY)
        GLES20.glUniform1f(litShader.uEmissive, emissive)
        GLES20.glUniform1f(litShader.uSpecular, specular)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texId)
        bindMesh(mesh)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, mesh.vertexCount)
    }

    private fun drawArenaGeometry() {
        val drawDistant = engine.effectiveQuality().drawDistantDetails
        val pulse = 0.5f + 0.5f * sin(engine.simTime * 3.8f)

        for (box in engine.map.boxes) {
            if (!drawDistant && box.mat == MatType.BUILDING && box.sy > 75f) continue
            val em = if (box.isBeacon) {
                if (sin(engine.simTime * 3.2f + box.x * 0.1f) > 0.25f) 1.0f else 0.15f
            } else {
                box.emissive
            }
            val spec = when (box.mat) {
                MatType.METAL -> 0.58f
                MatType.BUILDING -> 0.42f
                MatType.CRATE -> 0.35f
                else -> 0.16f
            }
            val spin = if (box.y > 3.4f && box.sx == 0.8f && box.mat == MatType.EMISSIVE_CYAN) {
                engine.simTime * 48f
            } else box.yawDeg

            drawLitBox(
                box.x, box.y, box.z,
                box.sx, box.sy, box.sz,
                box.r, box.g, box.b,
                textures.forMaterial(box.mat),
                yawDeg = spin,
                emissive = if (box.mat == MatType.EMISSIVE_CYAN && box.y > 3.4f && box.sx == 0.8f) 0.7f + 0.3f * pulse else em,
                specular = spec,
                uvX = box.uvScaleX,
                uvY = box.uvScaleY,
            )
        }
    }

    private fun drawBarrels() {
        for (b in engine.barrels) {
            if (!b.alive) continue
            // Explosive hazard red/orange cylinder with glowing stripe ring
            drawLitBox(
                b.basePos.x, b.basePos.y + 0.65f, b.basePos.z,
                0.86f, 1.3f, 0.86f,
                0.88f, 0.18f, 0.10f,
                textures.metalTex, specular = 0.5f, mesh = cylinderMesh,
            )
            drawLitBox(
                b.basePos.x, b.basePos.y + 0.9f, b.basePos.z,
                0.91f, 0.18f, 0.91f,
                1.0f, 0.68f, 0.10f,
                textures.whiteTex, emissive = 0.55f, mesh = cylinderMesh,
            )
        }
    }

    private fun drawTrainingTargets() {
        for (t in engine.trainingTargets) {
            // Stand post
            drawLitBox(t.x, 0.45f, t.z, 0.18f, 0.9f, 0.18f, 0.28f, 0.34f, 0.42f, textures.metalTex)
            if (!t.active) continue
            val hit = t.hitFlash > 0.1f
            // Outer cyan holo ring
            drawLitBox(
                t.x, t.y, t.z,
                1.22f, 1.22f, 0.14f,
                if (hit) 1f else 0.0f,
                if (hit) 0.8f else 0.88f,
                if (hit) 0.2f else 1.0f,
                textures.whiteTex, emissive = 0.72f,
            )
            // Inner bullseye orange core
            drawLitBox(t.x, t.y, t.z + 0.06f, 0.48f, 0.48f, 0.14f, 1.0f, 0.42f, 0.05f, textures.whiteTex, emissive = 0.95f)
        }
    }

    private fun drawPickups() {
        for (p in engine.pickups) {
            val y = p.pos.y + sin(p.bobPhase) * 0.16f
            val spin = engine.simTime * 115f + p.id * 40f
            val (r, g, b) = if (p.isMedArmor) Triple(0.0f, 0.95f, 0.85f) else Triple(1.0f, 0.68f, 0.10f)
            drawLitBox(p.pos.x, y, p.pos.z, 0.48f, 0.48f, 0.48f, r, g, b, textures.whiteTex, yawDeg = spin, pitchDeg = 18f, emissive = 0.9f)
            drawLitBox(p.pos.x, y, p.pos.z, 0.62f, 0.16f, 0.16f, 1f, 1f, 1f, textures.whiteTex, yawDeg = spin, emissive = 0.95f)
        }
    }

    private fun drawPlayerSoldier() {
        val px = engine.playerPos.x
        val py = engine.playerPos.y
        val pz = engine.playerPos.z
        val yaw = engine.playerYawDeg
        val crouchScale = if (engine.isCrouching) 0.76f else 1.0f
        val swing = sin(engine.walkPhase) * 26f * engine.walkSpeedFactor
        val rad = Math.toRadians(yaw.toDouble()).toFloat()
        val sinY = sin(rad)
        val cosY = cos(rad)

        fun partOffset(lx: Float, ly: Float, lz: Float): Triple<Float, Float, Float> {
            val rx = lx * cosY + lz * sinY
            val rz = -lx * sinY + lz * cosY
            return Triple(px + rx, py + ly * crouchScale, pz + rz)
        }

        // Camo tactical boots & legs
        val lLeg = partOffset(-0.18f, 0.42f, 0f)
        val rLeg = partOffset(0.18f, 0.42f, 0f)
        drawLitBox(lLeg.first, lLeg.second, lLeg.third, 0.22f, 0.78f * crouchScale, 0.24f, 0.18f, 0.22f, 0.17f, textures.metalTex, yawDeg = yaw, pitchDeg = swing)
        drawLitBox(rLeg.first, rLeg.second, rLeg.third, 0.22f, 0.78f * crouchScale, 0.24f, 0.18f, 0.22f, 0.17f, textures.metalTex, yawDeg = yaw, pitchDeg = -swing)

        // Camo tactical combat pants / kneepads
        val lPad = partOffset(-0.19f, 0.48f, 0.04f)
        val rPad = partOffset(0.19f, 0.48f, 0.04f)
        drawLitBox(lPad.first, lPad.second, lPad.third, 0.14f, 0.18f, 0.16f, 0.12f, 0.15f, 0.12f, textures.metalTex, yawDeg = yaw)
        drawLitBox(rPad.first, rPad.second, rPad.third, 0.14f, 0.18f, 0.16f, 0.12f, 0.15f, 0.12f, textures.metalTex, yawDeg = yaw)

        // Armored Torso with tactical plate carrier vest
        val torso = partOffset(0f, 1.08f, 0f)
        drawLitBox(torso.first, torso.second, torso.third, 0.58f, 0.68f * crouchScale, 0.36f, 0.22f, 0.25f, 0.21f, textures.metalTex, yawDeg = yaw, specular = 0.55f)
        // Ceramic plate carrier rig overlay (multicam dark)
        val rig = partOffset(0f, 1.10f, -0.06f)
        drawLitBox(rig.first, rig.second, rig.third, 0.50f, 0.50f * crouchScale, 0.26f, 0.16f, 0.19f, 0.15f, textures.metalTex, yawDeg = yaw, specular = 0.45f)
        // Tactical pouches on vest
        val pouchL = partOffset(-0.16f, 1.02f, -0.19f)
        val pouchR = partOffset(0.16f, 1.02f, -0.19f)
        drawLitBox(pouchL.first, pouchL.second, pouchL.third, 0.16f, 0.18f, 0.10f, 0.14f, 0.16f, 0.13f, textures.metalTex, yawDeg = yaw)
        drawLitBox(pouchR.first, pouchR.second, pouchR.third, 0.16f, 0.18f, 0.10f, 0.14f, 0.16f, 0.13f, textures.metalTex, yawDeg = yaw)

        // Tactical backpack with radio antennae
        val pack = partOffset(0f, 1.14f, 0.22f)
        drawLitBox(pack.first, pack.second, pack.third, 0.38f, 0.48f * crouchScale, 0.18f, 0.18f, 0.21f, 0.17f, textures.metalTex, yawDeg = yaw)
        val antenna = partOffset(0.12f, 1.55f, 0.22f)
        drawLitBox(antenna.first, antenna.second, antenna.third, 0.03f, 0.45f, 0.03f, 0.35f, 0.38f, 0.42f, textures.metalTex, yawDeg = yaw)

        // Shoulders & arms gripping weapon
        val lSh = partOffset(-0.38f, 1.30f, 0f)
        val rSh = partOffset(0.38f, 1.30f, 0f)
        drawLitBox(lSh.first, lSh.second, lSh.third, 0.22f, 0.22f, 0.26f, 0.20f, 0.23f, 0.20f, textures.metalTex, yawDeg = yaw, specular = 0.5f)
        drawLitBox(rSh.first, rSh.second, rSh.third, 0.22f, 0.22f, 0.26f, 0.20f, 0.23f, 0.20f, textures.metalTex, yawDeg = yaw, specular = 0.5f)

        // Military Helmet with NVG mount & side rails
        val head = partOffset(0f, 1.62f, 0f)
        drawLitBox(head.first, head.second, head.third, 0.34f, 0.34f, 0.36f, 0.22f, 0.25f, 0.21f, textures.metalTex, yawDeg = yaw, specular = 0.65f)
        val nvgMount = partOffset(0f, 1.76f, -0.15f)
        drawLitBox(nvgMount.first, nvgMount.second, nvgMount.third, 0.12f, 0.06f, 0.10f, 0.15f, 0.16f, 0.18f, textures.metalTex, yawDeg = yaw)
        // Combat goggles / visor (amber/dark tint)
        val goggles = partOffset(0f, 1.64f, -0.17f)
        drawLitBox(goggles.first, goggles.second, goggles.third, 0.28f, 0.10f, 0.06f, 0.12f, 0.15f, 0.18f, textures.whiteTex, yawDeg = yaw, specular = 0.95f, emissive = 0.25f)
        // Balaclava mask covering lower face
        val mask = partOffset(0f, 1.50f, -0.16f)
        drawLitBox(mask.first, mask.second, mask.third, 0.24f, 0.14f, 0.08f, 0.11f, 0.13f, 0.12f, textures.metalTex, yawDeg = yaw)

        // Upgraded High-Detail Assault Rifle / Weapon geometry
        val recoilZ = engine.hitRecoilKick * 0.16f
        val switchDrop = engine.weaponSwitchAnim * 0.25f
        val reloadTilt = if (engine.isReloading) 26f else 0f
        val wPitch = engine.playerPitchDeg * 0.5f + reloadTilt
        val (len, thick, wr, wg, wb) = when (engine.activeWeapon) {
            WeaponType.ASSAULT_RIFLE -> arrayOf(1.05f, 0.13f, 0.15f, 0.18f, 0.16f)
            WeaponType.SMG -> arrayOf(0.75f, 0.12f, 0.15f, 0.18f, 0.16f)
            WeaponType.SHOTGUN -> arrayOf(0.95f, 0.17f, 0.22f, 0.19f, 0.15f)
            WeaponType.SNIPER_RIFLE -> arrayOf(1.48f, 0.13f, 0.16f, 0.19f, 0.17f)
        }
        val gunPos = partOffset(0.36f, 1.18f - switchDrop, -0.45f + recoilZ)
        drawLitBox(gunPos.first, gunPos.second, gunPos.third, thick, thick * 1.2f, len, wr, wg, wb, textures.metalTex, yawDeg = yaw, pitchDeg = wPitch, specular = 0.85f)
        // Picatinny rail & optical scope
        val scope = partOffset(0.36f, 1.28f - switchDrop, -0.42f + recoilZ)
        drawLitBox(scope.first, scope.second, scope.third, 0.07f, 0.09f, 0.35f, 0.10f, 0.12f, 0.11f, textures.metalTex, yawDeg = yaw, pitchDeg = wPitch, specular = 0.9f)
        val lens = partOffset(0.36f, 1.29f - switchDrop, -0.52f + recoilZ)
        drawLitBox(lens.first, lens.second, lens.third, 0.06f, 0.07f, 0.06f, 0.0f, 0.92f, 1.0f, textures.whiteTex, yawDeg = yaw, pitchDeg = wPitch, emissive = 0.85f)
    }

    private fun drawEnemies() {
        for (e in engine.enemies) {
            val scale = when (e.enemyClass) {
                EnemyClass.HEAVY -> 1.24f
                EnemyClass.COMMANDER -> 1.32f
                EnemyClass.SNIPER -> 0.96f
                EnemyClass.ASSAULT -> 1.0f
            }
            val collapse = if (e.state == EnemyAiState.DEAD) (e.deathProgress * 2.2f).coerceAtMost(1f) else 0f
            val fallPitch = collapse * 88f
            val sinkY = collapse * 0.65f
            val px = e.pos.x
            val py = e.pos.y - sinkY
            val pz = e.pos.z
            val yaw = e.yawDeg
            val swing = if (e.state == EnemyAiState.DEAD) 0f else sin(e.walkPhase) * 24f
            val rad = Math.toRadians(yaw.toDouble()).toFloat()
            val sinY = sin(rad)
            val cosY = cos(rad)

            fun off(lx: Float, ly: Float, lz: Float): Triple<Float, Float, Float> {
                val rx = lx * scale * cosY + lz * scale * sinY
                val rz = -lx * scale * sinY + lz * scale * cosY
                return Triple(px + rx, py + ly * scale, pz + rz)
            }

            val arBase = e.enemyClass.armorRgb
            val flash = e.hitFlash
            val ar = (((arBase shr 16) and 0xFF) / 255f) * (1f - flash) + flash
            val ag = (((arBase shr 8) and 0xFF) / 255f) * (1f - flash) + flash * 0.9f
            val ab = ((arBase and 0xFF) / 255f) * (1f - flash) + flash * 0.9f

            val vr = ((e.enemyClass.visorRgb shr 16) and 0xFF) / 255f
            val vg = ((e.enemyClass.visorRgb shr 8) and 0xFF) / 255f
            val vb = (e.enemyClass.visorRgb and 0xFF) / 255f

            // Legs
            val ll = off(-0.18f, 0.42f, 0f)
            val rl = off(0.18f, 0.42f, 0f)
            drawLitBox(ll.first, ll.second, ll.third, 0.22f * scale, 0.78f * scale, 0.24f * scale, ar * 0.78f, ag * 0.78f, ab * 0.82f, textures.metalTex, yawDeg = yaw, pitchDeg = swing + fallPitch)
            drawLitBox(rl.first, rl.second, rl.third, 0.22f * scale, 0.78f * scale, 0.24f * scale, ar * 0.78f, ag * 0.78f, ab * 0.82f, textures.metalTex, yawDeg = yaw, pitchDeg = -swing + fallPitch)

            // Torso
            val tWidth = if (e.enemyClass == EnemyClass.HEAVY || e.enemyClass == EnemyClass.COMMANDER) 0.72f else 0.56f
            val torso = off(0f, 1.08f, 0f)
            drawLitBox(torso.first, torso.second, torso.third, tWidth * scale, 0.68f * scale, 0.36f * scale, ar, ag, ab, textures.metalTex, yawDeg = yaw, pitchDeg = fallPitch, specular = 0.55f)

            // Glowing chest core / shield plate
            val core = off(0f, 1.12f, -0.20f)
            drawLitBox(core.first, core.second, core.third, 0.22f * scale, 0.14f * scale, 0.06f, vr, vg, vb, textures.whiteTex, yawDeg = yaw, pitchDeg = fallPitch, emissive = 0.95f)

            // Commander shoulder horns / Heavy armor plates
            if (e.enemyClass == EnemyClass.COMMANDER || e.enemyClass == EnemyClass.HEAVY) {
                val ls = off(-0.46f, 1.32f, 0f)
                val rs = off(0.46f, 1.32f, 0f)
                drawLitBox(ls.first, ls.second, ls.third, 0.26f * scale, 0.28f * scale, 0.34f * scale, vr * 0.7f, vg * 0.7f, vb * 0.7f, textures.metalTex, yawDeg = yaw, pitchDeg = fallPitch, emissive = if (e.enemyClass == EnemyClass.COMMANDER) 0.45f else 0.1f)
                drawLitBox(rs.first, rs.second, rs.third, 0.26f * scale, 0.28f * scale, 0.34f * scale, vr * 0.7f, vg * 0.7f, vb * 0.7f, textures.metalTex, yawDeg = yaw, pitchDeg = fallPitch, emissive = if (e.enemyClass == EnemyClass.COMMANDER) 0.45f else 0.1f)
            }

            // Head & glowing threat visor
            val head = off(0f, 1.60f, 0f)
            drawLitBox(head.first, head.second, head.third, 0.32f * scale, 0.32f * scale, 0.34f * scale, ar * 1.1f, ag * 1.1f, ab * 1.1f, textures.metalTex, yawDeg = yaw, pitchDeg = fallPitch)
            val visor = off(0f, 1.62f, -0.17f)
            drawLitBox(visor.first, visor.second, visor.third, 0.28f * scale, 0.10f * scale, 0.06f, vr, vg, vb, textures.whiteTex, yawDeg = yaw, pitchDeg = fallPitch, emissive = 1.0f)

            // Weapon
            val gun = off(0.35f, 1.15f, -0.45f)
            val gunLen = if (e.enemyClass == EnemyClass.SNIPER) 1.35f else 0.85f
            drawLitBox(gun.first, gun.second, gun.third, 0.11f * scale, 0.13f * scale, gunLen * scale, 0.14f, 0.16f, 0.20f, textures.metalTex, yawDeg = yaw, pitchDeg = fallPitch)
        }
    }

    private fun drawTransparentPass() {
        GLES20.glUseProgram(unlitShader.programId)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glDepthMask(false)
        GLES20.glDisable(GLES20.GL_CULL_FACE)
        GLES20.glEnableVertexAttribArray(unlitShader.aPos)
        GLES20.glEnableVertexAttribArray(unlitShader.aUv)

        // 1. Alpha-blended ground contact shadows
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        drawShadowDecal(engine.playerPos.x, engine.playerPos.y + 0.04f, engine.playerPos.z, 1.4f)
        for (e in engine.enemies) {
            if (e.state != EnemyAiState.DEAD) {
                drawShadowDecal(e.pos.x, e.pos.y + 0.04f, e.pos.z, e.enemyClass.radius * 3.1f)
            }
        }
        for (sz in engine.map.shadowZones) {
            drawShadowDecal(sz.first, 0.04f, sz.second, sz.third * 2.1f)
        }

        // 2. Overhead diegetic mini HP bars on damaged alive enemies
        for (e in engine.enemies) {
            if (e.state == EnemyAiState.DEAD || e.hp >= e.enemyClass.maxHp * 0.99f) continue
            val ratio = (e.hp / e.enemyClass.maxHp).coerceIn(0f, 1f)
            val barY = e.pos.y + e.enemyClass.height + 0.45f
            drawBillboardQuad(e.pos.x, barY, e.pos.z, 1.1f, 0.14f, 0.08f, 0.10f, 0.14f, 0.85f, useGlowTex = false)
            drawBillboardQuad(e.pos.x, barY, e.pos.z, 1.02f * ratio, 0.09f, 1.0f, 0.25f + ratio * 0.45f, 0.12f, 0.95f, useGlowTex = false)
        }

        // 3. Additive VFX pass (tracers, sniper lasers, muzzle flash, explosions, sparks)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE)

        // Player muzzle flash starburst
        if (engine.muzzleFlashTimer > 0f) {
            val yawRad = Math.toRadians(engine.playerYawDeg.toDouble()).toFloat()
            val fx = engine.playerPos.x + cos(yawRad) * 0.42f - sin(yawRad) * 1.18f
            val fy = engine.playerPos.y + (if (engine.isCrouching) 0.95f else 1.34f)
            val fz = engine.playerPos.z - sin(yawRad) * 0.42f - cos(yawRad) * 1.18f
            val col = engine.activeWeapon.tracerColorRgb
            val sz = if (engine.activeWeapon == WeaponType.SHOTGUN) 1.5f else 0.95f
            drawBillboardQuad(fx, fy, fz, sz, sz, ((col shr 16) and 0xFF) / 255f, ((col shr 8) and 0xFF) / 255f, (col and 0xFF) / 255f, 0.95f, useGlowTex = true)
        }

        // Enemy muzzle flashes & sniper telegraph laser beams
        for (e in engine.enemies) {
            if (e.state == EnemyAiState.DEAD) continue
            if (e.muzzleFlash > 0.05f) {
                val r = ((e.enemyClass.visorRgb shr 16) and 0xFF) / 255f
                val g = ((e.enemyClass.visorRgb shr 8) and 0xFF) / 255f
                val b = (e.enemyClass.visorRgb and 0xFF) / 255f
                drawBillboardQuad(e.pos.x, e.pos.y + 1.3f, e.pos.z, 0.85f, 0.85f, r, g, b, e.muzzleFlash * 0.85f, useGlowTex = true)
            }
            if (e.laserTelegraph > 0.05f) {
                drawBeam(
                    e.pos.x, e.pos.y + e.enemyClass.height * 0.78f, e.pos.z,
                    engine.playerPos.x, engine.playerPos.y + 1.2f, engine.playerPos.z,
                    1f, 0.08f, 0.14f, 0.4f + e.laserTelegraph * 0.55f,
                    0.025f + e.laserTelegraph * 0.04f,
                )
            }
        }

        // Volumetric weapon tracer beams
        for (tr in engine.tracers) {
            val alpha = (tr.life / tr.maxLife).coerceIn(0f, 1f)
            drawBeam(tr.sx, tr.sy, tr.sz, tr.ex, tr.ey, tr.ez, tr.r, tr.g, tr.b, alpha * 0.95f, tr.thickness)
        }

        // Particles (additive fire/sparks first, then alpha smoke)
        for (p in engine.particles) {
            if (!p.additive) continue
            val a = (p.life / p.maxLife).coerceIn(0f, 1f)
            drawBillboardQuad(p.x, p.y, p.z, p.size, p.size, p.r, p.g, p.b, a * 0.9f, useGlowTex = true)
        }
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        for (p in engine.particles) {
            if (p.additive) continue
            val a = (p.life / p.maxLife).coerceIn(0f, 1f)
            drawBillboardQuad(p.x, p.y, p.z, p.size, p.size, p.r, p.g, p.b, a * 0.55f, useGlowTex = true)
        }

        GLES20.glDisableVertexAttribArray(unlitShader.aPos)
        GLES20.glDisableVertexAttribArray(unlitShader.aUv)
        GLES20.glEnable(GLES20.GL_CULL_FACE)
        GLES20.glDepthMask(true)
        GLES20.glDisable(GLES20.GL_BLEND)
    }

    private fun drawShadowDecal(x: Float, y: Float, z: Float, size: Float) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, y, z)
        Matrix.rotateM(modelMatrix, 0, -90f, 1f, 0f, 0f)
        Matrix.scaleM(modelMatrix, 0, size, size, 1f)
        drawUnlitQuad(0f, 0f, 0f, 0.72f, textures.shadowTex, useTex = 1f)
    }

    private fun drawBillboardQuad(
        x: Float, y: Float, z: Float,
        w: Float, h: Float,
        r: Float, g: Float, b: Float, a: Float,
        useGlowTex: Boolean,
    ) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, y, z)
        // Copy inverse rotation of viewMatrix so quad always faces camera
        modelMatrix[0] = viewMatrix[0]; modelMatrix[1] = viewMatrix[4]; modelMatrix[2] = viewMatrix[8]
        modelMatrix[4] = viewMatrix[1]; modelMatrix[5] = viewMatrix[5]; modelMatrix[6] = viewMatrix[9]
        modelMatrix[8] = viewMatrix[2]; modelMatrix[9] = viewMatrix[6]; modelMatrix[10] = viewMatrix[10]
        Matrix.scaleM(modelMatrix, 0, w, h, 1f)
        drawUnlitQuad(r, g, b, a, if (useGlowTex) textures.softGlowTex else textures.whiteTex, if (useGlowTex) 1f else 0f)
    }

    private fun drawBeam(
        sx: Float, sy: Float, sz: Float,
        ex: Float, ey: Float, ez: Float,
        r: Float, g: Float, b: Float, a: Float,
        thickness: Float,
    ) {
        val dx = ex - sx
        val dy = ey - sy
        val dz = ez - sz
        val len = sqrt(dx * dx + dy * dy + dz * dz)
        if (len < 0.05f) return

        // Midpoint and axis alignment using two perpendicular quads
        val mx = (sx + ex) * 0.5f
        val my = (sy + ey) * 0.5f
        val mz = (sz + ez) * 0.5f
        val nx = dx / len
        val ny = dy / len
        val nz = dz / len

        // Right vector perpendicular to beam & world up
        var rx = -nz
        var rz = nx
        val rLen = sqrt(rx * rx + rz * rz)
        if (rLen < 0.01f) { rx = 1f; rz = 0f } else { rx /= rLen; rz /= rLen }

        // Up vector = beam x right
        val ux = ny * rz
        val uy = nz * rx - nx * rz
        val uz = -ny * rx

        // Build oriented basis matrix directly (columns: beam, perp, normal)
        modelMatrix[0] = nx * len; modelMatrix[1] = ny * len; modelMatrix[2] = nz * len; modelMatrix[3] = 0f
        modelMatrix[4] = rx * thickness; modelMatrix[5] = 0f; modelMatrix[6] = rz * thickness; modelMatrix[7] = 0f
        modelMatrix[8] = ux; modelMatrix[9] = uy; modelMatrix[10] = uz; modelMatrix[11] = 0f
        modelMatrix[12] = mx; modelMatrix[13] = my; modelMatrix[14] = mz; modelMatrix[15] = 1f
        drawUnlitQuad(r, g, b, a, textures.whiteTex, 0f)

        // Second cross quad for 3D volumetric look from any angle
        modelMatrix[4] = ux * thickness; modelMatrix[5] = uy * thickness; modelMatrix[6] = uz * thickness; modelMatrix[7] = 0f
        modelMatrix[8] = rx; modelMatrix[9] = 0f; modelMatrix[10] = rz; modelMatrix[11] = 0f
        drawUnlitQuad(r, g, b, a, textures.whiteTex, 0f)
    }

    private fun drawUnlitQuad(r: Float, g: Float, b: Float, a: Float, texId: Int, useTex: Float) {
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(unlitShader.uMvp, 1, false, mvpMatrix, 0)
        GLES20.glUniform4f(unlitShader.uColor, r, g, b, a)
        GLES20.glUniform1f(unlitShader.uUseTex, useTex)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texId)
        quadMesh.vertexBuffer.position(0)
        GLES20.glVertexAttribPointer(unlitShader.aPos, 3, GLES20.GL_FLOAT, false, 20, quadMesh.vertexBuffer)
        quadMesh.vertexBuffer.position(3)
        GLES20.glVertexAttribPointer(unlitShader.aUv, 2, GLES20.GL_FLOAT, false, 20, quadMesh.vertexBuffer)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, quadMesh.vertexCount)
    }
}
