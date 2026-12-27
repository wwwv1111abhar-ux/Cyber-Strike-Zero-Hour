package com.example.game.engine

import android.content.Context
import com.example.game.audio.SoundEngine
import com.example.game.math.MathUtil
import com.example.game.math.RayHit
import com.example.game.math.Vec3
import com.example.game.model.CampaignMissions
import com.example.game.model.EdgeIndicator
import com.example.game.model.EnemyAiState
import com.example.game.model.EnemyClass
import com.example.game.model.GameMode
import com.example.game.model.GamePhase
import com.example.game.model.GraphicsQuality
import com.example.game.model.HudSnapshot
import com.example.game.model.KillFeedEntry
import com.example.game.model.MatchSummary
import com.example.game.model.RadarBlip
import com.example.game.model.SaveData
import com.example.game.model.WeaponType
import com.example.game.storage.SaveManager
import com.example.game.world.ArenaMap
import com.example.game.world.HazardBarrel
import com.example.game.world.TrainingTarget
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

class EnemyEntity(
    val id: Int,
    val enemyClass: EnemyClass,
    val pos: Vec3,
    var yawDeg: Float = 0f,
    var hp: Float = enemyClass.maxHp,
    var state: EnemyAiState = EnemyAiState.PATROL,
    var stateTimer: Float = 1.2f,
    var fireCooldown: Float = Random.nextFloat() * 0.6f + 0.4f,
    var ammo: Int = if (enemyClass == EnemyClass.HEAVY) 18 else 12,
    var hitFlash: Float = 0f,
    var deathProgress: Float = 0f,
    var walkPhase: Float = Random.nextFloat() * 6.28f,
    var strafeSign: Float = if (Random.nextBoolean()) 1f else -1f,
    var targetPos: Vec3 = pos.copyOf(),
    var laserTelegraph: Float = 0f, // Sniper charge telegraph 0..1
    var muzzleFlash: Float = 0f,
    var hasLos: Boolean = false,
)

class TracerBeam(
    val sx: Float, val sy: Float, val sz: Float,
    val ex: Float, val ey: Float, val ez: Float,
    val r: Float, val g: Float, val b: Float,
    var life: Float,
    val maxLife: Float,
    val thickness: Float = 0.055f,
)

class ParticleVfx(
    var x: Float, var y: Float, var z: Float,
    var vx: Float, var vy: Float, var vz: Float,
    val r: Float, val g: Float, val b: Float,
    var size: Float,
    var life: Float,
    val maxLife: Float,
    val additive: Boolean = true,
    val gravity: Float = 0f,
    val growRate: Float = 0f,
)

class PickupEntity(
    val id: Int,
    val pos: Vec3,
    val isMedArmor: Boolean, // true = armor/health cell, false = ammo pack
    var bobPhase: Float = Random.nextFloat() * 6.28f,
    var life: Float = 26f,
)

/**
 * Single authoritative game simulation engine for Cyber Strike: Zero Hour.
 * Updated exclusively from the GLSurfaceView render loop with clamped fixed delta time.
 */
class GameEngine(
    private val context: Context,
    private val saveManager: SaveManager,
    private val sound: SoundEngine,
) {
    val map = ArenaMap()
    val glbLoader = GlbModelLoader(context, "sci-fi-soldier.glb")

    // Lock protecting cross-thread snapshot/input access
    private val stateLock = Any()

    private val _hudState = MutableStateFlow(HudSnapshot())
    val hudState: StateFlow<HudSnapshot> = _hudState.asStateFlow()

    private val _saveState = MutableStateFlow(saveManager.load())
    val saveState: StateFlow<SaveData> = _saveState.asStateFlow()

    // Core phase / mode
    @Volatile var phase: GamePhase = GamePhase.MENU
        private set
    @Volatile var mode: GameMode = GameMode.SURVIVAL
        private set
    @Volatile var selectedMissionId: Int = 1
        private set

    // Player state
    val playerPos = Vec3(0f, 0f, 24f)
    var playerVelY = 0f
    var playerYawDeg = 0f // 0 looks toward -Z
    var playerPitchDeg = -6f
    var playerHealth = 100f
    val maxHealth = 100f
    var playerArmor = 75f
    val maxArmor = 75f
    var armorRegenDelay = 0f
    var isGrounded = true
    var isCrouching = false
    var isSprinting = false
    var isAiming = false
    var walkPhase = 0f
    var walkSpeedFactor = 0f
    var footstepTimer = 0f
    var hitRecoilKick = 0f
    var weaponSwitchAnim = 0f
    var currentFov = 62f

    // Camera computed each frame for renderer
    val camPos = Vec3(0f, 4f, 32f)
    val camLook = Vec3(0f, 1.5f, 18f)
    var camShake = 0f
    var menuOrbitAngle = 0f

    // Dynamic world point light (muzzle flashes / explosions)
    val dynLightPos = Vec3(0f, 2f, 0f)
    val dynLightColor = Vec3(0f, 0.9f, 1f)
    var dynLightIntensity = 0f

    // Weapons
    var activeWeapon: WeaponType = WeaponType.ASSAULT_RIFLE
    private val magCounts = mutableMapOf<WeaponType, Int>()
    private val reserveCounts = mutableMapOf<WeaponType, Int>()
    var fireCooldown = 0f
    var isReloading = false
    var reloadTimer = 0f
    var reloadDuration = 1.5f
    var muzzleFlashTimer = 0f
    var triggerHeld = false
    var triggerJustPressed = false

    // Input state (updated from UI/touch/keyboard thread)
    @Volatile private var inputMoveX = 0f
    @Volatile private var inputMoveZ = 0f
    @Volatile private var pendingLookYaw = 0f
    @Volatile private var pendingLookPitch = 0f
    @Volatile private var inputSprintToggle = false
    @Volatile private var inputCrouchToggle = false
    @Volatile private var inputAimToggle = false
    @Volatile private var inputJumpQueued = false
    @Volatile private var inputReloadQueued = false
    @Volatile private var inputFireHeld = false
    @Volatile private var inputFireSingle = false

    // World entities
    val enemies = mutableListOf<EnemyEntity>()
    val tracers = mutableListOf<TracerBeam>()
    val particles = mutableListOf<ParticleVfx>()
    val pickups = mutableListOf<PickupEntity>()
    val barrels = mutableListOf<HazardBarrel>()
    val trainingTargets = mutableListOf<TrainingTarget>()

    private var nextEntityId = 1
    private var nextFeedId = 1L
    private val killFeed = mutableListOf<KillFeedEntry>()

    // Match stats
    var score = 0
    var kills = 0
    var headshots = 0
    var shotsFired = 0
    var shotsHit = 0
    var sessionXp = 0
    var sessionCredits = 0
    var wave = 1
    var totalWaves = 0
    var waveBreather = 0f
    var trainingHits = 0
    var trainingStreak = 0
    var lastSummary: MatchSummary? = null

    // Feedback timers
    var crosshairSpread = 1f
    var hitMarkerAlpha = 0f
    var hitMarkerHeadshot = false
    var hitMarkerKill = false
    var damageFlashAlpha = 0f
    var damageAngleRad = 0f
    var bannerText = ""
    var bannerSubtext = ""
    var bannerTimer = 0f
    var bannerDuration = 2.4f

    // Adaptive quality & FPS monitor
    var simTime = 0f
    private var hudPushTimer = 0f
    private var fpsAccum = 0f
    private var fpsFrames = 0
    var currentFps = 60
    private var autoQualityTier = GraphicsQuality.HIGH
    private var lowFpsSeconds = 0f

    init {
        sound.updateSettings(_saveState.value.sfxVolume, _saveState.value.musicVolume, _saveState.value.muted)
        resetBarrels()
        resetTrainingTargets()
    }

    // --- Public UI Controls ---

    fun setMode(newMode: GameMode) {
        synchronized(stateLock) { mode = newMode }
        pushHudSnapshot()
    }

    fun selectMission(id: Int) {
        synchronized(stateLock) { selectedMissionId = id }
        pushHudSnapshot()
    }

    fun openArmory() {
        synchronized(stateLock) { phase = GamePhase.ARMORY }
        pushHudSnapshot()
    }

    fun openSettings() {
        synchronized(stateLock) { phase = GamePhase.SETTINGS }
        pushHudSnapshot()
    }

    fun returnToMenu() {
        synchronized(stateLock) {
            phase = GamePhase.MENU
            inputFireHeld = false
            triggerHeld = false
        }
        pushHudSnapshot()
    }

    fun startMatch(targetMode: GameMode = mode, missionId: Int = selectedMissionId) {
        synchronized(stateLock) {
            mode = targetMode
            selectedMissionId = missionId
            phase = GamePhase.PLAYING

            // Reset player
            playerPos.set(0f, 0f, 24f)
            playerVelY = 0f
            playerYawDeg = 0f
            playerPitchDeg = -5f
            playerHealth = maxHealth
            playerArmor = maxArmor
            armorRegenDelay = 0f
            isGrounded = true
            isCrouching = false
            inputCrouchToggle = false
            isSprinting = false
            inputSprintToggle = false
            isAiming = false
            inputAimToggle = false
            inputFireHeld = false
            triggerHeld = false
            hitRecoilKick = 0f
            camShake = 0f
            currentFov = 62f

            // Reset weapons from save
            val save = _saveState.value
            if (!save.unlockedWeapons.contains(activeWeapon)) {
                activeWeapon = WeaponType.ASSAULT_RIFLE
            }
            for (w in WeaponType.entries) {
                magCounts[w] = save.effectiveMagSize(w)
                reserveCounts[w] = w.reserveMax
            }
            isReloading = false
            reloadTimer = 0f
            fireCooldown = 0f

            // Clear entities
            enemies.clear()
            tracers.clear()
            particles.clear()
            pickups.clear()
            killFeed.clear()
            resetBarrels()
            resetTrainingTargets()

            // Reset stats
            score = 0
            kills = 0
            headshots = 0
            shotsFired = 0
            shotsHit = 0
            sessionXp = 0
            sessionCredits = 0
            wave = 1
            waveBreather = 0f
            trainingHits = 0
            trainingStreak = 0
            lastSummary = null
            damageFlashAlpha = 0f
            hitMarkerAlpha = 0f

            when (mode) {
                GameMode.SURVIVAL -> {
                    totalWaves = 0
                    spawnSurvivalWave(1)
                    showBanner("WAVE 01", "HOSTILES INBOUND", 2.4f)
                    sound.playWaveStart()
                }
                GameMode.CAMPAIGN -> {
                    val mission = CampaignMissions.find { it.id == missionId } ?: CampaignMissions.first()
                    totalWaves = mission.waves.size
                    spawnWaveComposition(mission.waves[0])
                    showBanner(mission.code, mission.title, 2.8f)
                    sound.playWaveStart()
                }
                GameMode.TRAINING -> {
                    totalWaves = 0
                    showBanner("TRAINING RANGE", "LIVE FIRE AUTHORIZED", 2.6f)
                }
            }
        }
        pushHudSnapshot()
    }

    fun pauseGame() {
        synchronized(stateLock) {
            if (phase == GamePhase.PLAYING) {
                phase = GamePhase.PAUSED
                inputFireHeld = false
                triggerHeld = false
            }
        }
        pushHudSnapshot()
    }

    fun resumeGame() {
        synchronized(stateLock) {
            if (phase == GamePhase.PAUSED) {
                phase = GamePhase.PLAYING
            }
        }
        pushHudSnapshot()
    }

    fun setMoveInput(x: Float, z: Float) {
        inputMoveX = MathUtil.clamp(x, -1f, 1f)
        inputMoveZ = MathUtil.clamp(z, -1f, 1f)
    }

    fun addLookDelta(dxPx: Float, dyPx: Float) {
        val sens = _saveState.value.lookSensitivity * 3.2f * (if (isAiming) 0.55f else 1.0f)
        val invert = if (_saveState.value.invertY) -1f else 1f
        synchronized(stateLock) {
            pendingLookYaw += dxPx * 0.42f * sens
            pendingLookPitch += dyPx * 0.35f * sens * invert
        }
    }

    fun setFireHeld(held: Boolean) {
        if (held && !inputFireHeld) inputFireSingle = true
        inputFireHeld = held
    }

    fun toggleAim() {
        inputAimToggle = !inputAimToggle
    }

    fun setAim(aiming: Boolean) {
        inputAimToggle = aiming
    }

    fun toggleSprint() {
        inputSprintToggle = !inputSprintToggle
        if (inputSprintToggle) inputCrouchToggle = false
    }

    fun toggleCrouch() {
        inputCrouchToggle = !inputCrouchToggle
        if (inputCrouchToggle) inputSprintToggle = false
    }

    fun queueJump() {
        inputJumpQueued = true
    }

    fun queueReload() {
        inputReloadQueued = true
    }

    fun switchWeapon(weapon: WeaponType) {
        synchronized(stateLock) {
            if (!_saveState.value.unlockedWeapons.contains(weapon)) return
            if (activeWeapon == weapon) return
            activeWeapon = weapon
            isReloading = false
            reloadTimer = 0f
            fireCooldown = 0.18f
            weaponSwitchAnim = 1f
            sound.playReloadStart()
        }
        pushHudSnapshot()
    }

    fun cycleWeapon() {
        val unlocked = WeaponType.entries.filter { _saveState.value.unlockedWeapons.contains(it) }
        if (unlocked.size <= 1) return
        val idx = unlocked.indexOf(activeWeapon)
        switchWeapon(unlocked[(idx + 1) % unlocked.size])
    }

    // --- Armory & Save Mutations ---

    fun unlockWeapon(weapon: WeaponType): Boolean {
        val cur = _saveState.value
        if (cur.unlockedWeapons.contains(weapon) || cur.credits < weapon.unlockCost) return false
        val updated = cur.copy(
            credits = cur.credits - weapon.unlockCost,
            unlockedWeapons = cur.unlockedWeapons + weapon,
        )
        _saveState.value = updated
        saveManager.save(updated)
        sound.playPickup()
        return true
    }

    fun upgradeWeaponStat(weapon: WeaponType, stat: String): Boolean {
        val cur = _saveState.value
        if (!cur.unlockedWeapons.contains(weapon)) return false
        val u = cur.getUpgrades(weapon)
        val (tier, next) = when (stat) {
            "dmg" -> u.damageLevel to u.copy(damageLevel = u.damageLevel + 1)
            "mag" -> u.magLevel to u.copy(magLevel = u.magLevel + 1)
            else -> u.reloadLevel to u.copy(reloadLevel = u.reloadLevel + 1)
        }
        if (tier >= 4) return false
        val cost = u.upgradeCost(tier)
        if (cur.credits < cost) return false
        val newMap = cur.upgrades.toMutableMap()
        newMap[weapon] = next
        val updated = cur.copy(credits = cur.credits - cost, upgrades = newMap)
        _saveState.value = updated
        saveManager.save(updated)
        sound.playReloadDone()
        return true
    }

    fun updateSettings(
        sfxVolume: Float = _saveState.value.sfxVolume,
        musicVolume: Float = _saveState.value.musicVolume,
        muted: Boolean = _saveState.value.muted,
        lookSensitivity: Float = _saveState.value.lookSensitivity,
        invertY: Boolean = _saveState.value.invertY,
        autoFire: Boolean = _saveState.value.autoFire,
        targetFps: Int = _saveState.value.targetFps,
        quality: GraphicsQuality = _saveState.value.graphicsQuality,
    ) {
        val updated = _saveState.value.copy(
            sfxVolume = sfxVolume.coerceIn(0f, 1f),
            musicVolume = musicVolume.coerceIn(0f, 1f),
            muted = muted,
            lookSensitivity = lookSensitivity.coerceIn(0.35f, 2.5f),
            invertY = invertY,
            autoFire = autoFire,
            targetFps = targetFps,
            graphicsQuality = quality,
        )
        _saveState.value = updated
        saveManager.save(updated)
        sound.updateSettings(updated.sfxVolume, updated.musicVolume, updated.muted)
    }

    fun resetProgress() {
        val fresh = saveManager.reset()
        _saveState.value = fresh
        activeWeapon = WeaponType.ASSAULT_RIFLE
        sound.updateSettings(fresh.sfxVolume, fresh.musicVolume, fresh.muted)
    }

    fun effectiveQuality(): GraphicsQuality {
        val setting = _saveState.value.graphicsQuality
        return if (setting == GraphicsQuality.AUTO) autoQualityTier else setting
    }

    // --- Main Simulation Step (called from GL thread) ---

    fun update(rawDt: Float) {
        val dt = rawDt.coerceIn(0.001f, 0.05f)
        simTime += dt

        // FPS & Adaptive Quality monitoring
        fpsAccum += rawDt
        fpsFrames++
        if (fpsAccum >= 0.5f) {
            currentFps = (fpsFrames / fpsAccum).toInt().coerceIn(1, 144)
            fpsAccum = 0f
            fpsFrames = 0
            if (_saveState.value.graphicsQuality == GraphicsQuality.AUTO && phase == GamePhase.PLAYING) {
                if (currentFps < 38) {
                    lowFpsSeconds += 0.5f
                    if (lowFpsSeconds >= 2.0f) {
                        autoQualityTier = when (autoQualityTier) {
                            GraphicsQuality.HIGH -> GraphicsQuality.MEDIUM
                            else -> GraphicsQuality.LOW
                        }
                        lowFpsSeconds = 0f
                    }
                } else if (currentFps > 54) {
                    lowFpsSeconds = 0f
                }
            }
        }

        synchronized(stateLock) {
            if (phase != GamePhase.PLAYING) {
                // Smooth cinematic arena camera orbit in Menu / Armory / Settings
                menuOrbitAngle += dt * 7.5f
                val rad = Math.toRadians(menuOrbitAngle.toDouble())
                camPos.set(
                    (sin(rad) * 29.0).toFloat(),
                    10.5f + sin(simTime * 0.4f) * 1.4f,
                    (cos(rad) * 29.0).toFloat(),
                )
                camLook.set(0f, 2.2f, 0f)
                // Gentle floating VFX in menu
                if (particles.size < 18 && Random.nextFloat() < dt * 5f) {
                    particles.add(
                        ParticleVfx(
                            x = Random.nextFloat() * 40f - 20f,
                            y = Random.nextFloat() * 6f + 0.6f,
                            z = Random.nextFloat() * 40f - 20f,
                            vx = Random.nextFloat() * 0.6f - 0.3f,
                            vy = Random.nextFloat() * 0.8f + 0.3f,
                            vz = Random.nextFloat() * 0.6f - 0.3f,
                            r = if (Random.nextBoolean()) 0f else 1f,
                            g = if (Random.nextBoolean()) 0.9f else 0.55f,
                            b = 1f,
                            size = 0.28f,
                            life = 2.5f,
                            maxLife = 2.5f,
                        )
                    )
                }
                updateVfx(dt)
                return
            }

            updatePlayer(dt)
            updateCamera(dt)
            updateWeapons(dt)
            updateBarrels(dt)
            if (mode == GameMode.TRAINING) {
                updateTrainingTargets(dt)
            } else {
                updateEnemies(dt)
                updateWaveFlow(dt)
            }
            updatePickups(dt)
            updateVfx(dt)
            updateTimers(dt)
        }

        hudPushTimer += dt
        if (hudPushTimer >= 0.045f) { // ~22 Hz smooth UI updates
            hudPushTimer = 0f
            pushHudSnapshot()
        }
    }

    private fun updatePlayer(dt: Float) {
        // Apply look input
        playerYawDeg = (playerYawDeg - pendingLookYaw) % 360f
        playerPitchDeg = MathUtil.clamp(playerPitchDeg - pendingLookPitch, -42f, 48f)
        pendingLookYaw = 0f
        pendingLookPitch = 0f

        isAiming = inputAimToggle
        isCrouching = inputCrouchToggle && !isAiming
        val moveMag = sqrt(inputMoveX * inputMoveX + inputMoveZ * inputMoveZ).coerceAtMost(1f)
        // Auto-sprint if joystick pushed past 92% or sprint toggle is active while moving forward
        isSprinting = !isAiming && !isCrouching && moveMag > 0.2f && (inputSprintToggle || (moveMag > 0.94f && inputMoveZ < -0.5f))

        val baseSpeed = when {
            isAiming -> 4.3f
            isCrouching -> 4.0f
            isSprinting -> 10.2f
            else -> 7.0f
        } * activeWeapon.moveSpeedMult

        val yawRad = Math.toRadians(playerYawDeg.toDouble())
        val forwardX = -sin(yawRad).toFloat()
        val forwardZ = -cos(yawRad).toFloat()
        val rightX = cos(yawRad).toFloat()
        val rightZ = -sin(yawRad).toFloat()

        // inputMoveZ negative = forward (stick up / W)
        val wishX = rightX * inputMoveX + forwardX * (-inputMoveZ)
        val wishZ = rightZ * inputMoveX + forwardZ * (-inputMoveZ)
        val wishLen = sqrt(wishX * wishX + wishZ * wishZ)
        val nx = if (wishLen > 1e-4f) wishX / wishLen * moveMag else 0f
        val nz = if (wishLen > 1e-4f) wishZ / wishLen * moveMag else 0f

        playerPos.x += nx * baseSpeed * dt
        playerPos.z += nz * baseSpeed * dt

        // Arena collision push-out with sliding
        val playerRadius = 0.55f
        val playerHeight = if (isCrouching) 1.28f else 1.85f
        for (c in map.colliders) {
            c.pushOutCylinderXZ(playerPos, playerRadius, playerHeight)
        }
        val bound = map.halfSize - 0.8f
        playerPos.x = MathUtil.clamp(playerPos.x, -bound, bound)
        playerPos.z = MathUtil.clamp(playerPos.z, -bound, bound)

        // Vertical physics & ramp stepping
        val floorY = map.getFloorHeightAt(playerPos.x, playerPos.z, playerPos.y)
        if (inputJumpQueued && isGrounded) {
            playerVelY = 7.4f
            isGrounded = false
            isCrouching = false
            inputCrouchToggle = false
            sound.playFootstep(true)
        }
        inputJumpQueued = false

        playerVelY -= 19.5f * dt
        playerPos.y += playerVelY * dt
        if (playerPos.y <= floorY) {
            playerPos.y = floorY
            playerVelY = 0f
            isGrounded = true
        } else if (playerPos.y - floorY < 0.25f && playerVelY <= 0f) {
            playerPos.y = floorY
            playerVelY = 0f
            isGrounded = true
        }

        // Walk cycle & footsteps
        walkSpeedFactor = MathUtil.lerp(walkSpeedFactor, if (isGrounded) moveMag else 0f, dt * 10f)
        if (walkSpeedFactor > 0.1f) {
            walkPhase += dt * (if (isSprinting) 13.5f else 9.0f) * walkSpeedFactor
            footstepTimer -= dt
            if (footstepTimer <= 0f && isGrounded) {
                footstepTimer = if (isSprinting) 0.28f else 0.42f
                sound.playFootstep(isSprinting)
            }
        }

        // Regenerating armor after staying out of fire
        if (armorRegenDelay > 0f) {
            armorRegenDelay -= dt
        } else if (playerArmor < maxArmor) {
            playerArmor = (playerArmor + 14f * dt).coerceAtMost(maxArmor)
        }
    }

    private fun updateCamera(dt: Float) {
        val targetFov = if (isAiming) activeWeapon.adsFov else 62f + (if (isSprinting) 6f else 0f)
        currentFov = MathUtil.lerp(currentFov, targetFov, dt * 10f)

        val yawRad = Math.toRadians(playerYawDeg.toDouble())
        val pitchRad = Math.toRadians(playerPitchDeg.toDouble())
        val lookDirX = -sin(yawRad).toFloat() * cos(pitchRad).toFloat()
        val lookDirY = sin(pitchRad).toFloat()
        val lookDirZ = -cos(yawRad).toFloat() * cos(pitchRad).toFloat()

        val rightX = cos(yawRad).toFloat()
        val rightZ = -sin(yawRad).toFloat()

        val eyeY = playerPos.y + if (isCrouching) 1.15f else 1.62f
        val shoulderOffset = if (isAiming) 0.85f else 0.92f
        val desiredDist = if (isAiming) 2.25f else 4.65f

        val pivotX = playerPos.x + rightX * shoulderOffset
        val pivotY = eyeY + (if (isAiming) 0.08f else 0.35f)
        val pivotZ = playerPos.z + rightZ * shoulderOffset

        // Raycast backwards from shoulder pivot to avoid wall clipping
        val backDirX = -lookDirX
        val backDirY = -lookDirY
        val backDirZ = -lookDirZ
        var safeDist = desiredDist
        for (c in map.colliders) {
            val hit = c.intersectsRay(pivotX, pivotY, pivotZ, backDirX, backDirY, backDirZ, desiredDist)
            if (hit != null && hit.distance - 0.35f < safeDist) {
                safeDist = (hit.distance - 0.35f).coerceAtLeast(0.75f)
            }
        }

        val shakeX = if (camShake > 0.01f) (Random.nextFloat() * 2f - 1f) * camShake * 0.16f else 0f
        val shakeY = if (camShake > 0.01f) (Random.nextFloat() * 2f - 1f) * camShake * 0.16f else 0f

        camPos.set(
            pivotX + backDirX * safeDist + shakeX,
            (pivotY + backDirY * safeDist + shakeY).coerceAtLeast(0.45f),
            pivotZ + backDirZ * safeDist,
        )
        camLook.set(
            pivotX + lookDirX * 28f,
            pivotY + lookDirY * 28f,
            pivotZ + lookDirZ * 28f,
        )
    }

    private fun updateWeapons(dt: Float) {
        if (fireCooldown > 0f) fireCooldown -= dt
        if (muzzleFlashTimer > 0f) muzzleFlashTimer -= dt
        if (hitRecoilKick > 0f) hitRecoilKick = (hitRecoilKick - dt * 5.2f).coerceAtLeast(0f)
        if (weaponSwitchAnim > 0f) weaponSwitchAnim = (weaponSwitchAnim - dt * 3.8f).coerceAtLeast(0f)

        val save = _saveState.value
        val w = activeWeapon
        val magCap = save.effectiveMagSize(w)

        // Handle reload request / completion
        if (inputReloadQueued && !isReloading) {
            inputReloadQueued = false
            val curMag = magCounts[w] ?: magCap
            val curRes = reserveCounts[w] ?: 0
            if (curMag < magCap && curRes > 0) {
                isReloading = true
                reloadDuration = save.effectiveReloadSec(w)
                reloadTimer = reloadDuration
                sound.playReloadStart()
            }
        } else {
            inputReloadQueued = false
        }

        if (isReloading) {
            reloadTimer -= dt
            if (reloadTimer <= 0f) {
                val curMag = magCounts[w] ?: 0
                val curRes = reserveCounts[w] ?: 0
                val need = magCap - curMag
                val take = need.coerceAtMost(curRes)
                magCounts[w] = curMag + take
                reserveCounts[w] = if (mode == GameMode.TRAINING) w.reserveMax else curRes - take
                isReloading = false
                sound.playReloadDone()
            }
            return
        }

        // Auto-fire checks if crosshair is right on an enemy or training target
        val autoTrigger = save.autoFire && hasAimTargetUnderCrosshair()
        val wantsFire = inputFireHeld || inputFireSingle || autoTrigger
        triggerHeld = wantsFire
        triggerJustPressed = inputFireSingle
        inputFireSingle = false

        if (wantsFire && fireCooldown <= 0f) {
            val canShoot = w.isAutomatic || triggerJustPressed || autoTrigger
            if (!canShoot) return
            val curMag = magCounts[w] ?: 0
            if (curMag <= 0) {
                // Auto start reload
                val curRes = reserveCounts[w] ?: 0
                if (curRes > 0) {
                    isReloading = true
                    reloadDuration = save.effectiveReloadSec(w)
                    reloadTimer = reloadDuration
                    sound.playReloadStart()
                }
                return
            }
            fireWeapon(w)
        }
    }

    private fun hasAimTargetUnderCrosshair(): Boolean {
        val dir = Vec3(camLook.x - camPos.x, camLook.y - camPos.y, camLook.z - camPos.z).normalize()
        for (e in enemies) {
            if (e.state == EnemyAiState.DEAD) continue
            val hit = MathUtil.intersectRayCylinder(
                camPos.x, camPos.y, camPos.z, dir.x, dir.y, dir.z,
                e.pos.x, e.pos.y, e.pos.z, e.enemyClass.radius + 0.14f, e.enemyClass.height, 85f,
            )
            if (hit != null && map.hasLineOfSight(camPos, Vec3(hit.x, hit.y, hit.z))) return true
        }
        if (mode == GameMode.TRAINING) {
            for (t in trainingTargets) {
                if (!t.active) continue
                if (MathUtil.intersectRaySphere(camPos.x, camPos.y, camPos.z, dir.x, dir.y, dir.z, t.x, t.y, t.z, 0.85f, 85f) != null) {
                    return true
                }
            }
        }
        return false
    }

    private fun fireWeapon(w: WeaponType) {
        val save = _saveState.value
        magCounts[w] = ((magCounts[w] ?: 1) - 1).coerceAtLeast(0)
        fireCooldown = 60f / w.fireRateRpm
        shotsFired++
        muzzleFlashTimer = 0.06f
        hitRecoilKick = 1.0f
        camShake = (camShake + (if (w == WeaponType.SHOTGUN || w == WeaponType.SNIPER_RIFLE) 0.55f else 0.16f)).coerceAtMost(1.2f)
        crosshairSpread = (crosshairSpread + (if (w == WeaponType.SHOTGUN) 1.35f else 0.45f)).coerceAtMost(2.8f)

        sound.playWeaponFire(w)

        // Muzzle world origin (right-front of soldier)
        val yawRad = Math.toRadians(playerYawDeg.toDouble())
        val fwdX = -sin(yawRad).toFloat()
        val fwdZ = -cos(yawRad).toFloat()
        val rgtX = cos(yawRad).toFloat()
        val rgtZ = -sin(yawRad).toFloat()
        val muzzleX = playerPos.x + rgtX * 0.42f + fwdX * 0.9f
        val muzzleY = playerPos.y + (if (isCrouching) 0.95f else 1.34f)
        val muzzleZ = playerPos.z + rgtZ * 0.42f + fwdZ * 0.9f

        val tr = ((w.tracerColorRgb shr 16) and 0xFF) / 255f
        val tg = ((w.tracerColorRgb shr 8) and 0xFF) / 255f
        val tb = (w.tracerColorRgb and 0xFF) / 255f

        dynLightPos.set(muzzleX, muzzleY, muzzleZ)
        dynLightColor.set(tr, tg, tb)
        dynLightIntensity = if (w == WeaponType.SNIPER_RIFLE || w == WeaponType.SHOTGUN) 2.8f else 1.6f

        val aimDir = Vec3(camLook.x - camPos.x, camLook.y - camPos.y, camLook.z - camPos.z).normalize()
        val spreadDeg = if (isAiming) w.adsSpreadDeg else w.spreadDeg
        val dmgPerPellet = save.effectiveDamage(w)
        var anyHit = false
        var anyHead = false
        var anyKill = false

        repeat(w.pellets) {
            val spreadRad = Math.toRadians(spreadDeg.toDouble()).toFloat()
            val rx = aimDir.x + (Random.nextFloat() * 2f - 1f) * spreadRad
            val ry = aimDir.y + (Random.nextFloat() * 2f - 1f) * spreadRad
            val rz = aimDir.z + (Random.nextFloat() * 2f - 1f) * spreadRad
            val d = Vec3(rx, ry, rz).normalize()

            var bestDist = w.range
            var hitPoint = Vec3(camPos.x + d.x * bestDist, camPos.y + d.y * bestDist, camPos.z + d.z * bestDist)
            var hitNormal = Vec3(-d.x, -d.y, -d.z)
            var hitEnemy: EnemyEntity? = null
            var hitBarrel: HazardBarrel? = null
            var hitTarget: TrainingTarget? = null
            var isHeadshot = false

            // 1. Check Arena geometry
            for (c in map.colliders) {
                val h = c.intersectsRay(camPos.x, camPos.y, camPos.z, d.x, d.y, d.z, bestDist)
                if (h != null && h.distance < bestDist) {
                    bestDist = h.distance
                    hitPoint.set(h.x, h.y, h.z)
                    hitNormal.set(h.nx, h.ny, h.nz)
                }
            }

            // 2. Check explosive barrels
            for (b in barrels) {
                if (!b.alive) continue
                val h = MathUtil.intersectRayCylinder(
                    camPos.x, camPos.y, camPos.z, d.x, d.y, d.z,
                    b.basePos.x, b.basePos.y, b.basePos.z, 0.56f, 1.35f, bestDist,
                )
                if (h != null && h.distance < bestDist) {
                    bestDist = h.distance
                    hitPoint.set(h.x, h.y, h.z)
                    hitNormal.set(h.nx, h.ny, h.nz)
                    hitBarrel = b
                    hitEnemy = null
                    hitTarget = null
                }
            }

            // 3. Check enemies
            for (e in enemies) {
                if (e.state == EnemyAiState.DEAD) continue
                val h = MathUtil.intersectRayCylinder(
                    camPos.x, camPos.y, camPos.z, d.x, d.y, d.z,
                    e.pos.x, e.pos.y, e.pos.z, e.enemyClass.radius + 0.08f, e.enemyClass.height, bestDist,
                )
                if (h != null && h.distance < bestDist) {
                    bestDist = h.distance
                    hitPoint.set(h.x, h.y, h.z)
                    hitNormal.set(h.nx, h.ny, h.nz)
                    hitEnemy = e
                    hitBarrel = null
                    hitTarget = null
                    isHeadshot = (h.y - e.pos.y) >= e.enemyClass.height * 0.72f
                }
            }

            // 4. Check training targets
            if (mode == GameMode.TRAINING) {
                for (t in trainingTargets) {
                    if (!t.active) continue
                    val h = MathUtil.intersectRaySphere(
                        camPos.x, camPos.y, camPos.z, d.x, d.y, d.z,
                        t.x, t.y, t.z, 0.78f, bestDist,
                    )
                    if (h != null && h.distance < bestDist) {
                        bestDist = h.distance
                        hitPoint.set(h.x, h.y, h.z)
                        hitNormal.set(h.nx, h.ny, h.nz)
                        hitTarget = t
                        hitEnemy = null
                        hitBarrel = null
                        isHeadshot = h.distance > 0f && abs(h.y - t.y) < 0.25f && abs(h.x - t.x) < 0.25f
                    }
                }
            }

            // Spawn tracer beam
            tracers.add(
                TracerBeam(
                    muzzleX, muzzleY, muzzleZ,
                    hitPoint.x, hitPoint.y, hitPoint.z,
                    tr, tg, tb,
                    life = if (w == WeaponType.SNIPER_RIFLE) 0.22f else 0.075f,
                    maxLife = if (w == WeaponType.SNIPER_RIFLE) 0.22f else 0.075f,
                    thickness = if (w == WeaponType.SNIPER_RIFLE) 0.095f else 0.048f,
                )
            )

            // Apply damage / impact FX
            when {
                hitEnemy != null -> {
                    anyHit = true
                    if (isHeadshot) anyHead = true
                    val finalDmg = dmgPerPellet * (if (isHeadshot) w.headshotMult else 1f)
                    val killed = damageEnemy(hitEnemy, finalDmg, isHeadshot, isExplosion = false)
                    if (killed) anyKill = true
                    spawnImpactSparks(hitPoint, hitNormal, if (isHeadshot) 1f else 0.2f, if (isHeadshot) 0.85f else 0.9f, 0.1f, 7)
                }
                hitBarrel != null -> {
                    anyHit = true
                    hitBarrel.hp -= dmgPerPellet
                    spawnImpactSparks(hitPoint, hitNormal, 1f, 0.55f, 0.1f, 6)
                    if (hitBarrel.hp <= 0f) detonateBarrel(hitBarrel)
                }
                hitTarget != null -> {
                    anyHit = true
                    if (isHeadshot) anyHead = true
                    hitTarget.active = false
                    hitTarget.downTimer = 2.6f
                    hitTarget.hitFlash = 1f
                    trainingHits++
                    trainingStreak++
                    score += if (isHeadshot) 100 else 50
                    spawnImpactSparks(hitPoint, hitNormal, 0f, 1f, 0.95f, 8)
                }
                else -> {
                    // Wall / ground dust sparks
                    spawnImpactSparks(hitPoint, hitNormal, 0.95f, 0.85f, 0.65f, 4)
                }
            }
        }

        if (anyHit) {
            shotsHit++
            hitMarkerAlpha = 1f
            hitMarkerHeadshot = anyHead
            hitMarkerKill = anyKill
            if (anyKill) sound.playKill() else sound.playHit(anyHead)
        } else if (mode == GameMode.TRAINING) {
            trainingStreak = 0
        }

        // Recoil climb
        playerPitchDeg = MathUtil.clamp(playerPitchDeg + w.recoilPitchDeg * (if (isAiming) 0.6f else 1f), -42f, 48f)
        playerYawDeg += (Random.nextFloat() * 2f - 1f) * w.recoilYawDeg
    }

    private fun damageEnemy(e: EnemyEntity, dmg: Float, isHeadshot: Boolean, isExplosion: Boolean): Boolean {
        if (e.state == EnemyAiState.DEAD) return false
        e.hp -= dmg
        e.hitFlash = 1f
        if (e.state == EnemyAiState.PATROL) {
            e.state = EnemyAiState.ENGAGE
        }
        if (e.hp <= 0f) {
            e.hp = 0f
            e.state = EnemyAiState.DEAD
            e.deathProgress = 0f
            kills++
            if (isHeadshot) headshots++
            val bonus = if (isHeadshot) 45 else 0
            val pts = e.enemyClass.scoreValue + bonus
            score += pts
            sessionXp += e.enemyClass.xpValue + (if (isHeadshot) 12 else 0)
            sessionCredits += e.enemyClass.creditValue + (if (isHeadshot) 10 else 0)

            val label = when {
                isExplosion -> "BLAST KILL • ${e.enemyClass.label}"
                isHeadshot -> "HEADSHOT • ${e.enemyClass.label}"
                else -> "ELIMINATED • ${e.enemyClass.label}"
            }
            addKillFeed(label, isHeadshot, isExplosion)

            // Spawn pickup drop chance
            if (Random.nextFloat() < 0.58f) {
                pickups.add(
                    PickupEntity(
                        id = nextEntityId++,
                        pos = Vec3(e.pos.x, e.pos.y + 0.55f, e.pos.z),
                        isMedArmor = (playerHealth < 70f || playerArmor < 40f) && Random.nextFloat() < 0.65f,
                    )
                )
            }
            // Energy dissolve burst
            spawnImpactSparks(Vec3(e.pos.x, e.pos.y + 1.0f, e.pos.z), Vec3(0f, 1f, 0f), 1f, 0.35f, 0.12f, 12)
            return true
        }
        // Smart cover seeking when wounded
        if (e.hp < e.enemyClass.maxHp * 0.45f && e.state == EnemyAiState.ENGAGE && Random.nextFloat() < 0.55f) {
            findBestCover(e)?.let { node ->
                e.targetPos.set(node.pos)
                e.state = EnemyAiState.SEEK_COVER
                e.stateTimer = 3.2f
            }
        }
        return false
    }

    private fun detonateBarrel(b: HazardBarrel) {
        if (!b.alive) return
        b.alive = false
        b.respawnTimer = if (mode == GameMode.TRAINING) 6f else 28f
        sound.playExplosion()
        camShake = (camShake + 1.0f).coerceAtMost(1.5f)
        dynLightPos.set(b.basePos.x, b.basePos.y + 1.5f, b.basePos.z)
        dynLightColor.set(1f, 0.5f, 0.1f)
        dynLightIntensity = 6.5f

        val maxP = effectiveQuality().maxParticles
        // Fireball + rising smoke puffs
        val count = if (particles.size < maxP) 26 else 10
        for (i in 0 until count) {
            val isFire = i < count * 0.65f
            val ang = Random.nextFloat() * 6.283f
            val spd = Random.nextFloat() * (if (isFire) 7.5f else 3.2f) + 1.2f
            particles.add(
                ParticleVfx(
                    x = b.basePos.x,
                    y = b.basePos.y + 0.9f,
                    z = b.basePos.z,
                    vx = cos(ang) * spd,
                    vy = Random.nextFloat() * (if (isFire) 6.5f else 4.2f) + 1.8f,
                    vz = sin(ang) * spd,
                    r = if (isFire) 1f else 0.25f,
                    g = if (isFire) Random.nextFloat() * 0.45f + 0.35f else 0.27f,
                    b = if (isFire) 0.08f else 0.30f,
                    size = if (isFire) 1.15f else 1.5f,
                    life = if (isFire) 0.65f else 1.35f,
                    maxLife = if (isFire) 0.65f else 1.35f,
                    additive = isFire,
                    gravity = if (isFire) -5f else 1.6f,
                    growRate = if (isFire) 2.2f else 1.4f,
                )
            )
        }

        // AoE splash damage to enemies
        val radius = 8.2f
        for (e in enemies) {
            if (e.state == EnemyAiState.DEAD) continue
            val d = e.pos.distanceTo(b.basePos)
            if (d < radius) {
                val dmg = 165f * (1f - d / radius)
                damageEnemy(e, dmg, isHeadshot = false, isExplosion = true)
            }
        }
        // Self splash (reduced)
        val pd = playerPos.distanceTo(b.basePos)
        if (pd < radius * 0.72f) {
            applyPlayerDamage(28f * (1f - pd / (radius * 0.72f)), b.basePos)
        }
        // Chain reaction with nearby barrels
        for (other in barrels) {
            if (other.alive && other.id != b.id && other.basePos.distanceTo(b.basePos) < 6.5f) {
                other.hp = 0f
                detonateBarrel(other)
            }
        }
    }

    private fun updateEnemies(dt: Float) {
        val iter = enemies.iterator()
        while (iter.hasNext()) {
            val e = iter.next()
            if (e.hitFlash > 0f) e.hitFlash = (e.hitFlash - dt * 5f).coerceAtLeast(0f)
            if (e.muzzleFlash > 0f) e.muzzleFlash = (e.muzzleFlash - dt * 10f).coerceAtLeast(0f)

            if (e.state == EnemyAiState.DEAD) {
                e.deathProgress = (e.deathProgress + dt * 1.4f).coerceAtMost(2.5f)
                if (e.deathProgress >= 2.5f) iter.remove()
                continue
            }

            val toPlayerX = playerPos.x - e.pos.x
            val toPlayerZ = playerPos.z - e.pos.z
            val dist = sqrt(toPlayerX * toPlayerX + toPlayerZ * toPlayerZ).coerceAtLeast(0.01f)
            val desiredYaw = Math.toDegrees(atan2(-toPlayerX.toDouble(), -toPlayerZ.toDouble())).toFloat()

            val eyeFrom = Vec3(e.pos.x, e.pos.y + e.enemyClass.height * 0.78f, e.pos.z)
            val eyeTo = Vec3(playerPos.x, playerPos.y + 1.2f, playerPos.z)
            e.hasLos = dist < 56f && map.hasLineOfSight(eyeFrom, eyeTo)

            e.stateTimer -= dt
            e.fireCooldown -= dt

            when (e.state) {
                EnemyAiState.PATROL -> {
                    if (e.hasLos || dist < 18f) {
                        e.state = EnemyAiState.ENGAGE
                        e.stateTimer = 3.5f
                    } else {
                        moveToward(e, e.targetPos, e.enemyClass.moveSpeed * 0.55f, dt)
                        if (e.pos.distanceXZ(e.targetPos) < 1.6f || e.stateTimer <= 0f) {
                            e.targetPos.set(map.patrolPoints.random())
                            e.stateTimer = 4.5f
                        }
                    }
                }
                EnemyAiState.SEEK_COVER -> {
                    e.laserTelegraph = 0f
                    moveToward(e, e.targetPos, e.enemyClass.moveSpeed * 1.12f, dt)
                    if (e.pos.distanceXZ(e.targetPos) < 1.4f || e.stateTimer <= 0f) {
                        e.state = EnemyAiState.IN_COVER
                        e.stateTimer = 1.6f
                    }
                }
                EnemyAiState.IN_COVER -> {
                    e.yawDeg = MathUtil.lerpAngleDeg(e.yawDeg, desiredYaw, dt * 6f)
                    if (e.stateTimer <= 0f) {
                        e.state = EnemyAiState.ENGAGE
                        e.stateTimer = 4f
                        e.ammo = if (e.enemyClass == EnemyClass.HEAVY) 18 else 12
                    }
                }
                EnemyAiState.RELOADING -> {
                    e.laserTelegraph = 0f
                    e.yawDeg = MathUtil.lerpAngleDeg(e.yawDeg, desiredYaw, dt * 4f)
                    if (e.stateTimer <= 0f) {
                        e.ammo = if (e.enemyClass == EnemyClass.HEAVY) 18 else 12
                        e.state = EnemyAiState.ENGAGE
                        e.stateTimer = 3.5f
                    }
                }
                EnemyAiState.ENGAGE -> {
                    e.yawDeg = MathUtil.lerpAngleDeg(e.yawDeg, desiredYaw, dt * 7f)
                    // Tactical movement: hold preferred range & strafe
                    val dirX = toPlayerX / dist
                    val dirZ = toPlayerZ / dist
                    val rightX = -dirZ * e.strafeSign
                    val rightZ = dirX * e.strafeSign
                    var mx = 0f
                    var mz = 0f
                    if (!e.hasLos || dist > e.enemyClass.preferredRange + 4f) {
                        mx += dirX
                        mz += dirZ
                    } else if (dist < e.enemyClass.preferredRange - 4.5f) {
                        mx -= dirX * 0.7f
                        mz -= dirZ * 0.7f
                    }
                    if (e.hasLos) {
                        mx += rightX * 0.75f
                        mz += rightZ * 0.75f
                    }
                    if (Random.nextFloat() < dt * 0.45f) e.strafeSign = -e.strafeSign

                    val len = sqrt(mx * mx + mz * mz)
                    if (len > 0.05f) {
                        e.pos.x += (mx / len) * e.enemyClass.moveSpeed * dt
                        e.pos.z += (mz / len) * e.enemyClass.moveSpeed * dt
                        e.walkPhase += dt * 7.5f
                    }

                    // Shooting logic (Snipers telegraph a glowing laser first!)
                    if (e.hasLos) {
                        if (e.enemyClass == EnemyClass.SNIPER) {
                            if (e.fireCooldown <= 0.85f) {
                                e.laserTelegraph = (1f - (e.fireCooldown / 0.85f)).coerceIn(0f, 1f)
                            } else {
                                e.laserTelegraph = 0f
                            }
                        }
                        if (e.fireCooldown <= 0f) {
                            fireEnemyWeapon(e, eyeFrom, eyeTo, dist)
                            e.laserTelegraph = 0f
                            e.ammo--
                            if (e.ammo <= 0) {
                                e.state = EnemyAiState.RELOADING
                                e.stateTimer = 1.8f
                            } else {
                                e.fireCooldown = e.enemyClass.fireIntervalSec * (0.85f + Random.nextFloat() * 0.3f)
                            }
                        }
                    } else {
                        e.laserTelegraph = 0f
                    }
                }
                EnemyAiState.DEAD -> Unit
            }

            // Keep enemies outside obstacles & inside arena
            for (c in map.colliders) {
                c.pushOutCylinderXZ(e.pos, e.enemyClass.radius, e.enemyClass.height)
            }
            // Keep enemies separated from each other
            for (other in enemies) {
                if (other.id == e.id || other.state == EnemyAiState.DEAD) continue
                val sx = e.pos.x - other.pos.x
                val sz = e.pos.z - other.pos.z
                val sd = sqrt(sx * sx + sz * sz)
                val minSep = e.enemyClass.radius + other.enemyClass.radius + 0.35f
                if (sd < minSep && sd > 1e-3f) {
                    val push = (minSep - sd) * 0.5f
                    e.pos.x += (sx / sd) * push
                    e.pos.z += (sz / sd) * push
                }
            }
            val b = map.halfSize - 1.0f
            e.pos.x = MathUtil.clamp(e.pos.x, -b, b)
            e.pos.z = MathUtil.clamp(e.pos.z, -b, b)
            e.pos.y = map.getFloorHeightAt(e.pos.x, e.pos.z, e.pos.y)
        }
    }

    private fun moveToward(e: EnemyEntity, target: Vec3, speed: Float, dt: Float) {
        val dx = target.x - e.pos.x
        val dz = target.z - e.pos.z
        val dist = sqrt(dx * dx + dz * dz)
        if (dist < 0.25f) return
        e.pos.x += (dx / dist) * speed * dt
        e.pos.z += (dz / dist) * speed * dt
        val desiredYaw = Math.toDegrees(atan2(-dx.toDouble(), -dz.toDouble())).toFloat()
        e.yawDeg = MathUtil.lerpAngleDeg(e.yawDeg, desiredYaw, dt * 6f)
        e.walkPhase += dt * 7f
    }

    private fun findBestCover(e: EnemyEntity): com.example.game.world.CoverNode? {
        var best: com.example.game.world.CoverNode? = null
        var bestScore = Float.MAX_VALUE
        for (node in map.coverNodes) {
            val dEnemy = e.pos.distanceXZ(node.pos)
            val dPlayer = playerPos.distanceXZ(node.pos)
            if (dPlayer < 7f || dEnemy > 24f) continue
            val blocked = !map.hasLineOfSight(Vec3(node.pos.x, node.pos.y + 1.1f, node.pos.z), Vec3(playerPos.x, playerPos.y + 1.2f, playerPos.z))
            val scoreVal = dEnemy + (if (blocked) -6f else 8f)
            if (scoreVal < bestScore) {
                bestScore = scoreVal
                best = node
            }
        }
        return best
    }

    private fun fireEnemyWeapon(e: EnemyEntity, from: Vec3, playerEye: Vec3, dist: Float) {
        e.muzzleFlash = 1f
        sound.playEnemyFire()

        // Accuracy scales gently by class & distance
        val hitChance = when (e.enemyClass) {
            EnemyClass.SNIPER -> 0.72f
            EnemyClass.COMMANDER -> 0.65f
            EnemyClass.HEAVY -> 0.48f
            EnemyClass.ASSAULT -> 0.50f
        } * (1f - (dist / 95f).coerceAtMost(0.45f))

        val isHit = Random.nextFloat() < hitChance
        val endPt = if (isHit) {
            Vec3(playerEye.x, playerEye.y - 0.1f, playerEye.z)
        } else {
            Vec3(
                playerEye.x + (Random.nextFloat() * 2f - 1f) * 1.4f,
                playerEye.y + (Random.nextFloat() * 2f - 1f) * 0.9f,
                playerEye.z + (Random.nextFloat() * 2f - 1f) * 1.4f,
            )
        }

        val vr = ((e.enemyClass.visorRgb shr 16) and 0xFF) / 255f
        val vg = ((e.enemyClass.visorRgb shr 8) and 0xFF) / 255f
        val vb = (e.enemyClass.visorRgb and 0xFF) / 255f

        tracers.add(
            TracerBeam(
                from.x, from.y, from.z, endPt.x, endPt.y, endPt.z,
                vr, vg, vb, life = 0.095f, maxLife = 0.095f,
                thickness = if (e.enemyClass == EnemyClass.SNIPER) 0.08f else 0.045f,
            )
        )

        if (isHit) {
            applyPlayerDamage(e.enemyClass.damage, e.pos)
        }
    }

    private fun applyPlayerDamage(dmg: Float, sourcePos: Vec3) {
        if (mode == GameMode.TRAINING) return
        armorRegenDelay = 4.2f
        val absorbed = dmg.coerceAtMost(playerArmor)
        playerArmor -= absorbed
        val rem = dmg - absorbed
        if (rem > 0f) {
            playerHealth = (playerHealth - rem).coerceAtLeast(0f)
        }
        damageFlashAlpha = (damageFlashAlpha + 0.65f).coerceAtMost(1f)
        camShake = (camShake + 0.35f).coerceAtMost(1.2f)

        // Compute directional damage angle relative to player facing
        val worldAngle = atan2((sourcePos.x - playerPos.x).toDouble(), -(sourcePos.z - playerPos.z).toDouble()).toFloat()
        damageAngleRad = worldAngle - Math.toRadians(playerYawDeg.toDouble()).toFloat()

        sound.playPlayerHurt()

        if (playerHealth <= 0f) {
            finishMatch(victory = false)
        }
    }

    private fun updateWaveFlow(dt: Float) {
        val aliveCount = enemies.count { it.state != EnemyAiState.DEAD }
        if (aliveCount > 0) return

        if (waveBreather <= 0f) {
            // Check campaign mission victory
            if (mode == GameMode.CAMPAIGN && wave >= totalWaves) {
                finishMatch(victory = true)
                return
            }
            // Start brief tactical breather & reward wave clear
            waveBreather = 2.8f
            val waveBonusXp = 55 + wave * 18
            val waveBonusCredits = 45 + wave * 15
            sessionXp += waveBonusXp
            sessionCredits += waveBonusCredits
            score += wave * 150
            playerArmor = maxArmor
            playerHealth = (playerHealth + 25f).coerceAtMost(maxHealth)
            showBanner("WAVE 0$wave CLEARED", "+$waveBonusCredits CR  •  +$waveBonusXp XP", 2.2f)
        } else {
            waveBreather -= dt
            if (waveBreather <= 0f) {
                wave++
                if (mode == GameMode.SURVIVAL) {
                    spawnSurvivalWave(wave)
                    showBanner("WAVE ${wave.toString().padStart(2, '0')}", "ESCALATING HOSTILES", 2.4f)
                } else {
                    val mission = CampaignMissions.find { it.id == selectedMissionId } ?: CampaignMissions.first()
                    spawnWaveComposition(mission.waves[(wave - 1).coerceAtMost(mission.waves.lastIndex)])
                    showBanner("WAVE ${wave.toString().padStart(2, '0')} / ${totalWaves.toString().padStart(2, '0')}", mission.title, 2.4f)
                }
                sound.playWaveStart()
            }
        }
    }

    private fun spawnSurvivalWave(w: Int) {
        val comp = mutableMapOf<EnemyClass, Int>()
        comp[EnemyClass.ASSAULT] = 2 + (w * 1.2f).toInt().coerceAtMost(8)
        if (w >= 2) comp[EnemyClass.HEAVY] = (w / 2).coerceAtMost(3)
        if (w >= 3) comp[EnemyClass.SNIPER] = ((w - 1) / 2).coerceAtMost(3)
        if (w >= 4 && w % 2 == 0) comp[EnemyClass.COMMANDER] = 1 + (w / 8)
        spawnWaveComposition(comp)
    }

    private fun spawnWaveComposition(comp: Map<EnemyClass, Int>) {
        val spawns = map.enemySpawnPoints.shuffled()
        var idx = 0
        comp.forEach { (cls, count) ->
            repeat(count) {
                val base = spawns[idx % spawns.size]
                idx++
                val jitterX = (Random.nextFloat() * 2f - 1f) * 2.2f
                val jitterZ = (Random.nextFloat() * 2f - 1f) * 2.2f
                val pos = Vec3(
                    MathUtil.clamp(base.x + jitterX, -map.halfSize + 2f, map.halfSize - 2f),
                    0f,
                    MathUtil.clamp(base.z + jitterZ, -map.halfSize + 2f, map.halfSize - 2f),
                )
                enemies.add(
                    EnemyEntity(
                        id = nextEntityId++,
                        enemyClass = cls,
                        pos = pos,
                        targetPos = map.patrolPoints.random().copyOf(),
                        state = EnemyAiState.PATROL,
                        stateTimer = 0.8f + Random.nextFloat() * 1.4f,
                    )
                )
            }
        }
    }

    private fun finishMatch(victory: Boolean) {
        if (phase != GamePhase.PLAYING) return
        phase = if (victory) GamePhase.VICTORY else GamePhase.DEFEAT
        inputFireHeld = false
        triggerHeld = false

        val prev = _saveState.value
        val prevLevel = prev.level
        var missionRewardXp = 0
        var missionRewardCr = 0
        var missionTitle: String? = null
        var newCompleted = prev.completedMissions

        if (mode == GameMode.CAMPAIGN) {
            val mission = CampaignMissions.find { it.id == selectedMissionId }
            missionTitle = mission?.title
            if (victory && mission != null) {
                missionRewardXp = mission.rewardXp
                missionRewardCr = mission.rewardCredits
                newCompleted = prev.completedMissions + mission.id
            }
        }

        val totalXpEarned = sessionXp + missionRewardXp
        val totalCreditsEarned = sessionCredits + missionRewardCr
        val isNewBest = score > prev.highScore

        val updated = prev.copy(
            xp = prev.xp + totalXpEarned,
            credits = prev.credits + totalCreditsEarned,
            highScore = maxOf(prev.highScore, score),
            bestWave = maxOf(prev.bestWave, if (mode == GameMode.SURVIVAL) wave else prev.bestWave),
            totalKills = prev.totalKills + kills,
            completedMissions = newCompleted,
        )
        _saveState.value = updated
        saveManager.save(updated)

        lastSummary = MatchSummary(
            mode = mode,
            missionTitle = missionTitle,
            victory = victory,
            score = score,
            isNewBest = isNewBest,
            waveReached = wave,
            kills = kills,
            headshots = headshots,
            shotsFired = shotsFired,
            shotsHit = shotsHit,
            xpEarned = totalXpEarned,
            creditsEarned = totalCreditsEarned,
            leveledUp = updated.level > prevLevel,
        )

        if (victory) sound.playVictory() else sound.playDefeat()
        pushHudSnapshot()
    }

    private fun updateBarrels(dt: Float) {
        for (b in barrels) {
            if (!b.alive) {
                b.respawnTimer -= dt
                if (b.respawnTimer <= 0f) {
                    b.alive = true
                    b.hp = 45f
                }
            }
        }
    }

    private fun updateTrainingTargets(dt: Float) {
        for (t in trainingTargets) {
            if (t.hitFlash > 0f) t.hitFlash = (t.hitFlash - dt * 4f).coerceAtLeast(0f)
            if (t.moveAmpX > 0f) {
                t.x = t.basePos.x + sin(simTime * t.moveSpeed + t.id) * t.moveAmpX
            }
            if (!t.active) {
                t.downTimer -= dt
                if (t.downTimer <= 0f) t.active = true
            }
        }
    }

    private fun updatePickups(dt: Float) {
        val iter = pickups.iterator()
        while (iter.hasNext()) {
            val p = iter.next()
            p.bobPhase += dt * 3.5f
            p.life -= dt
            if (p.life <= 0f) {
                iter.remove()
                continue
            }
            val dist = playerPos.distanceXZ(p.pos)
            if (dist < 4.5f) {
                // Gentle magnetic pull toward player
                val pull = dt * 9f
                p.pos.x += (playerPos.x - p.pos.x) * pull
                p.pos.z += (playerPos.z - p.pos.z) * pull
            }
            if (dist < 1.35f) {
                if (p.isMedArmor) {
                    playerHealth = (playerHealth + 22f).coerceAtMost(maxHealth)
                    playerArmor = (playerArmor + 35f).coerceAtMost(maxArmor)
                    addKillFeed("+HP / ARMOR CELL", isHeadshot = false, isExplosion = false)
                } else {
                    for (w in WeaponType.entries) {
                        val cur = reserveCounts[w] ?: 0
                        reserveCounts[w] = (cur + (w.baseMagSize * 1.4f).toInt()).coerceAtMost(w.reserveMax)
                    }
                    addKillFeed("+AMMO PACK", isHeadshot = false, isExplosion = false)
                }
                sound.playPickup()
                iter.remove()
            }
        }
    }

    private fun updateVfx(dt: Float) {
        val ti = tracers.iterator()
        while (ti.hasNext()) {
            val tr = ti.next()
            tr.life -= dt
            if (tr.life <= 0f) ti.remove()
        }
        val pi = particles.iterator()
        while (pi.hasNext()) {
            val p = pi.next()
            p.life -= dt
            if (p.life <= 0f) {
                pi.remove()
                continue
            }
            p.vy += p.gravity * dt
            p.x += p.vx * dt
            p.y += p.vy * dt
            p.z += p.vz * dt
            p.size += p.growRate * dt
        }
    }

    private fun updateTimers(dt: Float) {
        if (camShake > 0f) camShake = (camShake - dt * 3.8f).coerceAtLeast(0f)
        if (dynLightIntensity > 0f) dynLightIntensity = (dynLightIntensity - dt * 16f).coerceAtLeast(0f)
        if (crosshairSpread > 1f) crosshairSpread = MathUtil.lerp(crosshairSpread, 1f, dt * 8f)
        if (hitMarkerAlpha > 0f) hitMarkerAlpha = (hitMarkerAlpha - dt * 4.5f).coerceAtLeast(0f)
        if (damageFlashAlpha > 0f) damageFlashAlpha = (damageFlashAlpha - dt * 2.4f).coerceAtLeast(0f)
        if (bannerTimer > 0f) bannerTimer = (bannerTimer - dt).coerceAtLeast(0f)

        val fi = killFeed.iterator()
        while (fi.hasNext()) {
            val k = fi.next()
            val updatedAge = k.ageSec + dt
            if (updatedAge > 3.2f) fi.remove()
        }
        for (i in killFeed.indices) {
            killFeed[i] = killFeed[i].copy(ageSec = killFeed[i].ageSec + dt)
        }
    }

    private fun spawnImpactSparks(pt: Vec3, n: Vec3, r: Float, g: Float, b: Float, count: Int) {
        if (particles.size >= effectiveQuality().maxParticles) return
        repeat(count) {
            particles.add(
                ParticleVfx(
                    x = pt.x, y = pt.y, z = pt.z,
                    vx = n.x * 2.5f + (Random.nextFloat() * 2f - 1f) * 3.5f,
                    vy = n.y * 2.5f + Random.nextFloat() * 3.5f,
                    vz = n.z * 2.5f + (Random.nextFloat() * 2f - 1f) * 3.5f,
                    r = r, g = g, b = b,
                    size = Random.nextFloat() * 0.16f + 0.08f,
                    life = 0.28f + Random.nextFloat() * 0.18f,
                    maxLife = 0.45f,
                    gravity = -9.5f,
                )
            )
        }
    }

    private fun addKillFeed(text: String, isHeadshot: Boolean, isExplosion: Boolean) {
        killFeed.add(0, KillFeedEntry(nextFeedId++, text, isHeadshot, isExplosion, 0f))
        if (killFeed.size > 3) killFeed.removeAt(killFeed.lastIndex)
    }

    private fun showBanner(title: String, sub: String, duration: Float) {
        bannerText = title
        bannerSubtext = sub
        bannerDuration = duration
        bannerTimer = duration
    }

    private fun resetBarrels() {
        barrels.clear()
        map.initialBarrels.forEachIndexed { i, p ->
            barrels.add(HazardBarrel(i, p.copyOf()))
        }
    }

    private fun resetTrainingTargets() {
        trainingTargets.clear()
        map.trainingTargetSpecs.forEachIndexed { i, (p, amp, spd) ->
            trainingTargets.add(TrainingTarget(i, p.copyOf(), p.x, p.y, p.z, amp, spd))
        }
    }

    fun pushHudSnapshot() {
        val snap: HudSnapshot
        synchronized(stateLock) {
            val save = _saveState.value
            val radarRange = 36f
            val yawRad = Math.toRadians(playerYawDeg.toDouble()).toFloat()
            val cosY = cos(yawRad)
            val sinY = sin(yawRad)
            val blips = ArrayList<RadarBlip>(enemies.size + pickups.size)
            val edge = ArrayList<EdgeIndicator>()

            for (e in enemies) {
                if (e.state == EnemyAiState.DEAD) continue
                val wx = e.pos.x - playerPos.x
                val wz = e.pos.z - playerPos.z
                val rx = wx * cosY - wz * sinY
                val rz = wx * sinY + wz * cosY
                val dist = sqrt(wx * wx + wz * wz)
                val nx = (rx / radarRange).coerceIn(-0.92f, 0.92f)
                val nz = (rz / radarRange).coerceIn(-0.92f, 0.92f)
                blips.add(RadarBlip(nx, nz, e.enemyClass))
                // Edge indicator when enemy is behind/to the side outside narrow front arc
                if (rz > 0f || abs(rx) > abs(rz) * 0.72f) {
                    edge.add(EdgeIndicator(atan2(rx.toDouble(), -rz.toDouble()).toFloat(), dist, e.laserTelegraph > 0.1f || dist < 14f))
                }
            }
            for (p in pickups) {
                val wx = p.pos.x - playerPos.x
                val wz = p.pos.z - playerPos.z
                val rx = (wx * cosY - wz * sinY) / radarRange
                val rz = (wx * sinY + wz * cosY) / radarRange
                if (abs(rx) < 0.95f && abs(rz) < 0.95f) {
                    blips.add(RadarBlip(rx, rz, EnemyClass.ASSAULT, isPickup = true))
                }
            }
            if (mode == GameMode.TRAINING) {
                for (t in trainingTargets) {
                    if (!t.active) continue
                    val wx = t.x - playerPos.x
                    val wz = t.z - playerPos.z
                    val rx = (wx * cosY - wz * sinY) / radarRange
                    val rz = (wx * sinY + wz * cosY) / radarRange
                    if (abs(rx) < 0.95f && abs(rz) < 0.95f) {
                        blips.add(RadarBlip(rx, rz, EnemyClass.ASSAULT, isTarget = true))
                    }
                }
            }

            val objText = when (mode) {
                GameMode.SURVIVAL -> if (waveBreather > 0f) "REGROUP • NEXT WAVE IN ${waveBreather.toInt() + 1}s" else "ELIMINATE HOSTILES"
                GameMode.CAMPAIGN -> {
                    val m = CampaignMissions.find { it.id == selectedMissionId } ?: CampaignMissions.first()
                    if (waveBreather > 0f) "WAVE CLEAR • ADVANCING" else m.objective.uppercase()
                }
                GameMode.TRAINING -> "HIT TARGETS • STREAK: $trainingStreak"
            }

            val bannerAlpha = if (bannerTimer > 0f) {
                val progress = bannerTimer / bannerDuration
                when {
                    progress > 0.85f -> (1f - progress) / 0.15f
                    progress < 0.25f -> progress / 0.25f
                    else -> 1f
                }.coerceIn(0f, 1f)
            } else 0f

            val magCap = save.effectiveMagSize(activeWeapon)
            snap = HudSnapshot(
                phase = phase,
                mode = mode,
                selectedMissionId = selectedMissionId,
                health = playerHealth,
                maxHealth = maxHealth,
                armor = playerArmor,
                maxArmor = maxArmor,
                activeWeapon = activeWeapon,
                ammoInMag = magCounts[activeWeapon] ?: magCap,
                ammoReserve = reserveCounts[activeWeapon] ?: activeWeapon.reserveMax,
                magCapacity = magCap,
                isReloading = isReloading,
                reloadProgress = if (isReloading && reloadDuration > 0f) (1f - reloadTimer / reloadDuration).coerceIn(0f, 1f) else 0f,
                isAiming = isAiming,
                isSprinting = isSprinting,
                isCrouching = isCrouching,
                isGrounded = isGrounded,
                score = score,
                kills = kills,
                headshots = headshots,
                wave = wave,
                totalWaves = totalWaves,
                enemiesRemaining = enemies.count { it.state != EnemyAiState.DEAD },
                objectiveText = objText,
                crosshairSpread = crosshairSpread,
                hitMarkerAlpha = hitMarkerAlpha,
                hitMarkerHeadshot = hitMarkerHeadshot,
                hitMarkerKill = hitMarkerKill,
                damageFlashAlpha = damageFlashAlpha,
                damageAngleRad = damageAngleRad,
                bannerText = bannerText,
                bannerSubtext = bannerSubtext,
                bannerAlpha = bannerAlpha,
                trainingTargetsHit = trainingHits,
                trainingStreak = trainingStreak,
                currentFps = currentFps,
                activeQualityLabel = effectiveQuality().label,
                radarBlips = blips,
                edgeIndicators = edge.take(5),
                killFeed = killFeed.toList(),
                matchSummary = lastSummary,
                waveBreatherSec = waveBreather,
                playerPosText = "${playerPos.x.toInt()}E ${(-playerPos.z).toInt()}N",
            )
        }
        _hudState.value = snap
    }
}
