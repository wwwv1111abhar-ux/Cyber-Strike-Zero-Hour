package com.example

import com.example.game.math.AABB
import com.example.game.math.MathUtil
import com.example.game.math.Vec3
import com.example.game.model.CampaignMissions
import com.example.game.model.SaveData
import com.example.game.model.WeaponType
import com.example.game.model.WeaponUpgradeLevels
import com.example.game.world.ArenaMap
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CyberStrikeUnitTest {

    @Test
    fun rayVsAabbDetectsHitAndMiss() {
        val box = AABB(-1f, 0f, -1f, 1f, 2f, 1f)
        val hit = box.intersectsRay(0f, 1f, 5f, 0f, 0f, -1f, 20f)
        assertNotNull(hit)
        assertEquals(4f, hit!!.distance, 0.01f)
        assertEquals(1f, hit.nz, 0.01f)

        val miss = box.intersectsRay(5f, 1f, 5f, 0f, 0f, -1f, 20f)
        assertNull(miss)
    }

    @Test
    fun cylinderPushOutResolvesOverlap() {
        val box = AABB(-2f, 0f, -2f, 2f, 2f, 2f)
        val pos = Vec3(1.8f, 0f, 0f)
        val collided = box.pushOutCylinderXZ(pos, radius = 0.5f, height = 1.8f)
        assertTrue(collided)
        assertTrue(pos.x >= 2.49f)
    }

    @Test
    fun rayVsCylinderDetectsHeadshotZone() {
        val hit = MathUtil.intersectRayCylinder(
            ox = 0f, oy = 1.65f, oz = 6f,
            dx = 0f, dy = 0f, dz = -1f,
            cx = 0f, baseY = 0f, cz = 0f,
            radius = 0.45f, height = 1.82f, maxDist = 20f,
        )
        assertNotNull(hit)
        val isHeadshot = (hit!!.y - 0f) >= 1.82f * 0.72f
        assertTrue(isHeadshot)
    }

    @Test
    fun arenaLineOfSightBlockedByCentralPlatform() {
        val map = ArenaMap()
        // Through central solid elevated checkpoint platform at y=0.9
        assertFalse(map.hasLineOfSight(Vec3(0f, 0.9f, 12f), Vec3(0f, 0.9f, -12f)))
        // Clear line over open street above platform
        assertTrue(map.hasLineOfSight(Vec3(0f, 3.8f, 12f), Vec3(0f, 3.8f, -12f)))
        // Ramp height rises smoothly from 0 to 1.8
        val midRampY = map.getFloorHeightAt(-8.75f, 0f, 1.0f)
        assertTrue(midRampY > 0.7f && midRampY < 1.1f)
    }

    @Test
    fun weaponUpgradeScalingAndCampaignValidity() {
        val save = SaveData(
            upgrades = mapOf(
                WeaponType.ASSAULT_RIFLE to WeaponUpgradeLevels(damageLevel = 2, magLevel = 2, reloadLevel = 2)
            )
        )
        assertTrue(save.effectiveDamage(WeaponType.ASSAULT_RIFLE) > WeaponType.ASSAULT_RIFLE.baseDamage)
        assertTrue(save.effectiveMagSize(WeaponType.ASSAULT_RIFLE) > WeaponType.ASSAULT_RIFLE.baseMagSize)
        assertTrue(save.effectiveReloadSec(WeaponType.ASSAULT_RIFLE) < WeaponType.ASSAULT_RIFLE.baseReloadSec)
        assertEquals(3, CampaignMissions.size)
        CampaignMissions.forEach { assertTrue(it.waves.isNotEmpty()) }
    }
}
