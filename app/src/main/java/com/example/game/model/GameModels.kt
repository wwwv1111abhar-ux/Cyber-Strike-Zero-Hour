package com.example.game.model

enum class GameMode(val label: String, val subtitle: String) {
    SURVIVAL("SURVIVAL", "ENDLESS WAVES"),
    CAMPAIGN("CAMPAIGN", "3 OPERATIONS"),
    TRAINING("TRAINING", "RANGE & DRILLS"),
}

enum class GamePhase {
    MENU,
    PLAYING,
    PAUSED,
    VICTORY,
    DEFEAT,
    ARMORY,
    SETTINGS,
}

enum class GraphicsQuality(val label: String, val maxParticles: Int, val drawDistantDetails: Boolean) {
    AUTO("AUTO", 160, true),
    LOW("LOW", 60, false),
    MEDIUM("MEDIUM", 110, true),
    HIGH("HIGH", 190, true),
    ULTRA("ULTRA", 280, true),
}

enum class WeaponType(
    val displayName: String,
    val shortName: String,
    val role: String,
    val baseDamage: Float,
    val fireRateRpm: Float,
    val baseMagSize: Int,
    val reserveMax: Int,
    val baseReloadSec: Float,
    val spreadDeg: Float,
    val adsSpreadDeg: Float,
    val recoilPitchDeg: Float,
    val recoilYawDeg: Float,
    val pellets: Int,
    val headshotMult: Float,
    val range: Float,
    val unlockCost: Int,
    val tracerColorRgb: Int,
    val isAutomatic: Boolean,
    val adsFov: Float,
    val moveSpeedMult: Float,
) {
    ASSAULT_RIFLE(
        displayName = "VX-9 VANGUARD",
        shortName = "AR",
        role = "TACTICAL AUTO",
        baseDamage = 28f,
        fireRateRpm = 620f,
        baseMagSize = 30,
        reserveMax = 180,
        baseReloadSec = 1.55f,
        spreadDeg = 1.6f,
        adsSpreadDeg = 0.45f,
        recoilPitchDeg = 0.72f,
        recoilYawDeg = 0.35f,
        pellets = 1,
        headshotMult = 2.1f,
        range = 110f,
        unlockCost = 0,
        tracerColorRgb = 0x00E5FF,
        isAutomatic = true,
        adsFov = 46f,
        moveSpeedMult = 1.0f,
    ),
    SMG(
        displayName = "SPECTRE-MP",
        shortName = "SMG",
        role = "CLOSE QUARTERS",
        baseDamage = 18f,
        fireRateRpm = 940f,
        baseMagSize = 40,
        reserveMax = 240,
        baseReloadSec = 1.25f,
        spreadDeg = 2.8f,
        adsSpreadDeg = 1.1f,
        recoilPitchDeg = 0.48f,
        recoilYawDeg = 0.42f,
        pellets = 1,
        headshotMult = 1.85f,
        range = 65f,
        unlockCost = 0,
        tracerColorRgb = 0x40FFD4,
        isAutomatic = true,
        adsFov = 52f,
        moveSpeedMult = 1.1f,
    ),
    SHOTGUN(
        displayName = "BREACHER-12",
        shortName = "SG",
        role = "HEAVY BREACH",
        baseDamage = 19f,
        fireRateRpm = 88f,
        baseMagSize = 8,
        reserveMax = 48,
        baseReloadSec = 2.0f,
        spreadDeg = 6.2f,
        adsSpreadDeg = 4.0f,
        recoilPitchDeg = 2.8f,
        recoilYawDeg = 0.9f,
        pellets = 8,
        headshotMult = 1.65f,
        range = 34f,
        unlockCost = 450,
        tracerColorRgb = 0xFF9100,
        isAutomatic = false,
        adsFov = 54f,
        moveSpeedMult = 0.96f,
    ),
    SNIPER_RIFLE(
        displayName = "RAIL-ZERO .50",
        shortName = "SR",
        role = "PRECISION RAIL",
        baseDamage = 115f,
        fireRateRpm = 48f,
        baseMagSize = 5,
        reserveMax = 30,
        baseReloadSec = 2.2f,
        spreadDeg = 3.2f,
        adsSpreadDeg = 0.08f,
        recoilPitchDeg = 3.6f,
        recoilYawDeg = 0.5f,
        pellets = 1,
        headshotMult = 2.8f,
        range = 160f,
        unlockCost = 850,
        tracerColorRgb = 0x7DF9FF,
        isAutomatic = false,
        adsFov = 25f,
        moveSpeedMult = 0.9f,
    ),
}

enum class EnemyClass(
    val label: String,
    val maxHp: Float,
    val moveSpeed: Float,
    val damage: Float,
    val fireIntervalSec: Float,
    val preferredRange: Float,
    val height: Float,
    val radius: Float,
    val scoreValue: Int,
    val xpValue: Int,
    val creditValue: Int,
    val visorRgb: Int,
    val armorRgb: Int,
) {
    ASSAULT(
        label = "STRIKER",
        maxHp = 85f,
        moveSpeed = 4.2f,
        damage = 9f,
        fireIntervalSec = 0.85f,
        preferredRange = 16f,
        height = 1.82f,
        radius = 0.45f,
        scoreValue = 120,
        xpValue = 35,
        creditValue = 25,
        visorRgb = 0xFF3D3D,
        armorRgb = 0x2F3944,
    ),
    HEAVY(
        label = "JUGGERNAUT",
        maxHp = 220f,
        moveSpeed = 2.8f,
        damage = 14f,
        fireIntervalSec = 0.6f,
        preferredRange = 12f,
        height = 2.08f,
        radius = 0.62f,
        scoreValue = 280,
        xpValue = 75,
        creditValue = 55,
        visorRgb = 0xFF9100,
        armorRgb = 0x45352E,
    ),
    SNIPER(
        label = "DEADEYE",
        maxHp = 65f,
        moveSpeed = 3.4f,
        damage = 34f,
        fireIntervalSec = 2.5f,
        preferredRange = 34f,
        height = 1.82f,
        radius = 0.42f,
        scoreValue = 220,
        xpValue = 65,
        creditValue = 45,
        visorRgb = 0xFF1744,
        armorRgb = 0x1E2D38,
    ),
    COMMANDER(
        label = "OMEGA LEAD",
        maxHp = 380f,
        moveSpeed = 4.6f,
        damage = 15f,
        fireIntervalSec = 0.45f,
        preferredRange = 18f,
        height = 2.22f,
        radius = 0.60f,
        scoreValue = 550,
        xpValue = 160,
        creditValue = 130,
        visorRgb = 0xE040FB,
        armorRgb = 0x2A1F3D,
    ),
}

enum class EnemyAiState {
    PATROL,
    ENGAGE,
    SEEK_COVER,
    IN_COVER,
    RELOADING,
    DEAD,
}

data class CampaignMission(
    val id: Int,
    val code: String,
    val title: String,
    val objective: String,
    val waves: List<Map<EnemyClass, Int>>,
    val rewardCredits: Int,
    val rewardXp: Int,
)

val CampaignMissions = listOf(
    CampaignMission(
        id = 1,
        code = "OP-01",
        title = "SECTOR BREACH",
        objective = "Clear checkpoint hostiles across 2 waves",
        waves = listOf(
            mapOf(EnemyClass.ASSAULT to 4),
            mapOf(EnemyClass.ASSAULT to 4, EnemyClass.SNIPER to 1),
        ),
        rewardCredits = 280,
        rewardXp = 220,
    ),
    CampaignMission(
        id = 2,
        code = "OP-02",
        title = "OVERPASS LOCKDOWN",
        objective = "Neutralize heavy armor & recon snipers",
        waves = listOf(
            mapOf(EnemyClass.ASSAULT to 4, EnemyClass.HEAVY to 1),
            mapOf(EnemyClass.ASSAULT to 3, EnemyClass.HEAVY to 1, EnemyClass.SNIPER to 2),
        ),
        rewardCredits = 420,
        rewardXp = 340,
    ),
    CampaignMission(
        id = 3,
        code = "OP-03",
        title = "ZERO HOUR",
        objective = "Eliminate Omega Commander & elite guard",
        waves = listOf(
            mapOf(EnemyClass.ASSAULT to 4, EnemyClass.SNIPER to 2, EnemyClass.HEAVY to 1),
            mapOf(EnemyClass.COMMANDER to 1, EnemyClass.HEAVY to 2, EnemyClass.ASSAULT to 3),
        ),
        rewardCredits = 700,
        rewardXp = 550,
    ),
)

data class WeaponUpgradeLevels(
    val damageLevel: Int = 0, // 0..4
    val magLevel: Int = 0,    // 0..4
    val reloadLevel: Int = 0, // 0..4
) {
    fun damageMultiplier(): Float = 1f + damageLevel * 0.14f
    fun magBonusRatio(): Float = 1f + magLevel * 0.2f
    fun reloadMultiplier(): Float = 1f - reloadLevel * 0.09f

    fun upgradeCost(tier: Int): Int = 120 + tier * 110
}

data class SaveData(
    val xp: Int = 0,
    val credits: Int = 300,
    val highScore: Int = 0,
    val bestWave: Int = 0,
    val totalKills: Int = 0,
    val unlockedWeapons: Set<WeaponType> = setOf(WeaponType.ASSAULT_RIFLE, WeaponType.SMG),
    val upgrades: Map<WeaponType, WeaponUpgradeLevels> = emptyMap(),
    val completedMissions: Set<Int> = emptySet(),
    val sfxVolume: Float = 0.85f,
    val musicVolume: Float = 0.45f,
    val muted: Boolean = false,
    val lookSensitivity: Float = 1.0f,
    val invertY: Boolean = false,
    val autoFire: Boolean = false,
    val targetFps: Int = 120, // 30, 60, 90, 120
    val graphicsQuality: GraphicsQuality = GraphicsQuality.AUTO,
) {
    val level: Int get() = (xp / 350) + 1
    val xpIntoLevel: Int get() = xp % 350
    val xpForNextLevel: Int get() = 350

    fun getUpgrades(weapon: WeaponType): WeaponUpgradeLevels =
        upgrades[weapon] ?: WeaponUpgradeLevels()

    fun effectiveDamage(weapon: WeaponType): Float =
        weapon.baseDamage * getUpgrades(weapon).damageMultiplier()

    fun effectiveMagSize(weapon: WeaponType): Int =
        (weapon.baseMagSize * getUpgrades(weapon).magBonusRatio()).toInt().coerceAtLeast(weapon.baseMagSize)

    fun effectiveReloadSec(weapon: WeaponType): Float =
        (weapon.baseReloadSec * getUpgrades(weapon).reloadMultiplier()).coerceAtLeast(0.6f)
}

data class RadarBlip(
    val relX: Float, // -1..1 rotated to player facing
    val relZ: Float, // -1..1 rotated to player facing (negative is forward)
    val enemyClass: EnemyClass,
    val isPickup: Boolean = false,
    val isTarget: Boolean = false,
)

data class EdgeIndicator(
    val angleRad: Float,
    val distance: Float,
    val isUrgent: Boolean,
)

data class KillFeedEntry(
    val id: Long,
    val text: String,
    val isHeadshot: Boolean,
    val isExplosion: Boolean,
    val ageSec: Float,
)

data class MatchSummary(
    val mode: GameMode,
    val missionTitle: String?,
    val victory: Boolean,
    val score: Int,
    val isNewBest: Boolean,
    val waveReached: Int,
    val kills: Int,
    val headshots: Int,
    val shotsFired: Int,
    val shotsHit: Int,
    val xpEarned: Int,
    val creditsEarned: Int,
    val leveledUp: Boolean,
) {
    val accuracyPercent: Int
        get() = if (shotsFired == 0) 0 else ((shotsHit.toFloat() / shotsFired) * 100f).toInt().coerceIn(0, 100)
}

data class HudSnapshot(
    val phase: GamePhase = GamePhase.MENU,
    val mode: GameMode = GameMode.SURVIVAL,
    val selectedMissionId: Int = 1,
    val health: Float = 100f,
    val maxHealth: Float = 100f,
    val armor: Float = 75f,
    val maxArmor: Float = 75f,
    val activeWeapon: WeaponType = WeaponType.ASSAULT_RIFLE,
    val ammoInMag: Int = 30,
    val ammoReserve: Int = 180,
    val magCapacity: Int = 30,
    val isReloading: Boolean = false,
    val reloadProgress: Float = 0f,
    val isAiming: Boolean = false,
    val isSprinting: Boolean = false,
    val isCrouching: Boolean = false,
    val isGrounded: Boolean = true,
    val score: Int = 0,
    val kills: Int = 0,
    val headshots: Int = 0,
    val wave: Int = 1,
    val totalWaves: Int = 0, // 0 = endless
    val enemiesRemaining: Int = 0,
    val objectiveText: String = "",
    val crosshairSpread: Float = 1f,
    val hitMarkerAlpha: Float = 0f,
    val hitMarkerHeadshot: Boolean = false,
    val hitMarkerKill: Boolean = false,
    val damageFlashAlpha: Float = 0f,
    val damageAngleRad: Float = 0f,
    val bannerText: String = "",
    val bannerSubtext: String = "",
    val bannerAlpha: Float = 0f,
    val trainingTargetsHit: Int = 0,
    val trainingStreak: Int = 0,
    val currentFps: Int = 60,
    val activeQualityLabel: String = "HIGH",
    val radarBlips: List<RadarBlip> = emptyList(),
    val edgeIndicators: List<EdgeIndicator> = emptyList(),
    val killFeed: List<KillFeedEntry> = emptyList(),
    val matchSummary: MatchSummary? = null,
    val waveBreatherSec: Float = 0f,
    val playerPosText: String = "",
)
