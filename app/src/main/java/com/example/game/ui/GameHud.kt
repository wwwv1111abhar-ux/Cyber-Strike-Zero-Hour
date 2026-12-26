package com.example.game.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.game.model.EnemyClass
import com.example.game.model.GameMode
import com.example.game.model.HudSnapshot
import com.example.game.model.SaveData
import com.example.game.model.WeaponType
import com.example.ui.theme.ArmorBlue
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.HealthCritical
import com.example.ui.theme.HealthGreen
import com.example.ui.theme.HealthWarn
import com.example.ui.theme.HudScrim
import com.example.ui.theme.StrikeOrange
import com.example.ui.theme.TacticalBorder
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun GameHudOverlay(
    hud: HudSnapshot,
    save: SaveData,
    onPause: () -> Unit,
    onToggleMute: () -> Unit,
    onSwitchWeapon: (WeaponType) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier.fillMaxSize()) {
        // Damage hit flash radial edge vignette
        if (hud.damageFlashAlpha > 0.02f) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(Color.Transparent, HealthCritical.copy(alpha = hud.damageFlashAlpha * 0.52f)),
                        center = center,
                        radius = size.maxDimension * 0.65f,
                    )
                )
            }
        }

        // Sniper ADS scope vignette
        if (hud.isAiming && hud.activeWeapon == WeaponType.SNIPER_RIFLE) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val r = size.minDimension * 0.42f
                drawCircle(
                    color = Color.Black.copy(alpha = 0.85f),
                    radius = size.maxDimension,
                    style = Stroke(width = (size.maxDimension - r) * 2f),
                )
                drawCircle(color = CyberCyan.copy(alpha = 0.7f), radius = r, style = Stroke(width = 2.dp.toPx()))
                // Rangefinder ticks
                drawLine(CyberCyan.copy(alpha = 0.5f), Offset(center.x - r, center.y), Offset(center.x - 24f, center.y), 1.5f)
                drawLine(CyberCyan.copy(alpha = 0.5f), Offset(center.x + 24f, center.y), Offset(center.x + r, center.y), 1.5f)
                drawLine(CyberCyan.copy(alpha = 0.5f), Offset(center.x, center.y - r), Offset(center.x, center.y - 24f), 1.5f)
                drawLine(CyberCyan.copy(alpha = 0.5f), Offset(center.x, center.y + 24f), Offset(center.x, center.y + r), 1.5f)
            }
        }

        // Center Dynamic Crosshair + Hit Marker + Directional Threat Arcs
        TacticalCrosshair(hud = hud, modifier = Modifier.align(Alignment.Center))

        // Top Tactical Bar (2-row stacked layout tailored for narrow vertical screens)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                // Left: Health / Armor / Status
                VitalsCluster(hud = hud, save = save)

                // Right: Mini Radar + Mute + Pause
                Row(
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    TacticalRadar(hud = hud)
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        IconButton(
                            onClick = onPause,
                            modifier = Modifier
                                .testTag("hud_pause_button")
                                .clip(CutCornerShape(6.dp))
                                .background(HudScrim)
                                .border(1.dp, CyberCyan.copy(alpha = 0.5f), CutCornerShape(6.dp)),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Pause,
                                contentDescription = stringResource(R.string.cd_pause_game),
                                tint = CyberCyan,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                        IconButton(
                            onClick = onToggleMute,
                            modifier = Modifier
                                .testTag("hud_mute_button")
                                .clip(CutCornerShape(6.dp))
                                .background(HudScrim)
                                .border(1.dp, TacticalBorder, CutCornerShape(6.dp)),
                        ) {
                            Icon(
                                imageVector = if (save.muted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = stringResource(R.string.cd_mute_toggle),
                                tint = if (save.muted) StrikeOrange else TextPrimary,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }

            // Second compact row: Wave / Hostiles / Score / Kills
            ObjectiveCluster(
                hud = hud,
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )
        }

        // Animated Wave / Operation Banner
        if (hud.bannerAlpha > 0.02f) {
            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 158.dp)
                    .alpha(hud.bannerAlpha)
                    .background(HudScrim, CutCornerShape(8.dp))
                    .border(1.5.dp, StrikeOrange.copy(alpha = 0.85f), CutCornerShape(8.dp))
                    .padding(horizontal = 22.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = hud.bannerText,
                    style = MaterialTheme.typography.headlineSmall,
                    color = CyberCyan,
                    fontWeight = FontWeight.Bold,
                )
                if (hud.bannerSubtext.isNotEmpty()) {
                    Text(
                        text = hud.bannerSubtext,
                        style = MaterialTheme.typography.labelMedium,
                        color = StrikeOrange,
                    )
                }
            }
        }

        // Kill Feed (Top-left below second row)
        if (hud.killFeed.isNotEmpty()) {
            Column(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(start = 10.dp, top = 160.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                hud.killFeed.forEach { entry ->
                    val fade = (1f - (entry.ageSec / 3.2f)).coerceIn(0f, 1f)
                    val accent = when {
                        entry.isExplosion -> StrikeOrange
                        entry.isHeadshot -> Color(0xFFFFD600)
                        else -> CyberCyan
                    }
                    Text(
                        text = entry.text,
                        style = MaterialTheme.typography.labelSmall,
                        color = accent,
                        modifier = Modifier
                            .alpha(fade)
                            .background(HudScrim, CutCornerShape(4.dp))
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
            }
        }

        // Bottom full-width compact Weapon Deck & Ammo Counter (controls float cleanly above it)
        WeaponStrip(
            hud = hud,
            save = save,
            onSwitchWeapon = onSwitchWeapon,
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .padding(horizontal = 10.dp, vertical = 10.dp),
        )
    }
}

@Composable
private fun VitalsCluster(hud: HudSnapshot, save: SaveData) {
    val hpFrac = (hud.health / hud.maxHealth).coerceIn(0f, 1f)
    val hpColor = when {
        hpFrac > 0.5f -> HealthGreen
        hpFrac > 0.25f -> HealthWarn
        else -> HealthCritical
    }
    val armorFrac = (hud.armor / hud.maxArmor).coerceIn(0f, 1f)

    Column(
        modifier = Modifier
            .width(138.dp)
            .background(HudScrim, CutCornerShape(topStart = 8.dp, bottomEnd = 8.dp))
            .border(1.dp, TacticalBorder, CutCornerShape(topStart = 8.dp, bottomEnd = 8.dp))
            .padding(horizontal = 9.dp, vertical = 7.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "LVL ${save.level}",
                style = MaterialTheme.typography.labelSmall,
                color = CyberCyan,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = "${hud.currentFps} FPS • ${hud.activeQualityLabel}",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
                color = TextSecondary,
            )
        }
        // Armor bar
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            Icon(Icons.Filled.Shield, contentDescription = null, tint = ArmorBlue, modifier = Modifier.size(13.dp))
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(6.dp)
                    .background(Color(0xFF0A141E)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(armorFrac)
                        .height(6.dp)
                        .background(ArmorBlue),
                )
            }
            Text(
                text = hud.armor.toInt().toString(),
                style = MaterialTheme.typography.labelSmall,
                color = ArmorBlue,
                modifier = Modifier.width(24.dp),
            )
        }
        // Health bar
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            Icon(Icons.Filled.Favorite, contentDescription = null, tint = hpColor, modifier = Modifier.size(13.dp))
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(8.dp)
                    .background(Color(0xFF0A141E)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(hpFrac)
                        .height(8.dp)
                        .background(hpColor),
                )
            }
            Text(
                text = hud.health.toInt().toString(),
                style = MaterialTheme.typography.labelSmall,
                color = hpColor,
                modifier = Modifier.width(24.dp),
            )
        }
    }
}

@Composable
private fun ObjectiveCluster(hud: HudSnapshot, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .background(HudScrim, CutCornerShape(6.dp))
            .border(1.dp, TacticalBorder, CutCornerShape(6.dp))
            .padding(horizontal = 12.dp, vertical = 5.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (hud.mode == GameMode.TRAINING) {
            Text("HITS ${hud.trainingTargetsHit}", style = MaterialTheme.typography.labelMedium, color = CyberCyan)
            Text("STRK ${hud.trainingStreak}", style = MaterialTheme.typography.labelMedium, color = StrikeOrange)
        } else {
            val waveLabel = if (hud.totalWaves > 0) "W${hud.wave}/${hud.totalWaves}" else "W${hud.wave}"
            Text(waveLabel, style = MaterialTheme.typography.labelMedium, color = CyberCyan, fontWeight = FontWeight.Bold)
            Text("HOST ${hud.enemiesRemaining}", style = MaterialTheme.typography.labelMedium, color = StrikeOrange)
        }
        Text("SCORE ${hud.score}", style = MaterialTheme.typography.labelMedium, color = TextPrimary)
        Text("K:${hud.kills} HS:${hud.headshots}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
    }
}

@Composable
private fun TacticalRadar(hud: HudSnapshot) {
    Canvas(
        modifier = Modifier
            .size(66.dp)
            .clip(CutCornerShape(topStart = 12.dp, bottomEnd = 12.dp))
            .background(HudScrim)
            .border(1.dp, CyberCyan.copy(alpha = 0.55f), CutCornerShape(topStart = 12.dp, bottomEnd = 12.dp)),
    ) {
        val cx = size.width * 0.5f
        val cy = size.height * 0.5f
        val r = size.minDimension * 0.44f

        // Range rings & crosshair
        drawCircle(CyberCyan.copy(alpha = 0.22f), r, Offset(cx, cy), style = Stroke(1f))
        drawCircle(CyberCyan.copy(alpha = 0.14f), r * 0.5f, Offset(cx, cy), style = Stroke(1f))
        drawLine(CyberCyan.copy(alpha = 0.16f), Offset(cx, cy - r), Offset(cx, cy + r), 1f)
        drawLine(CyberCyan.copy(alpha = 0.16f), Offset(cx - r, cy), Offset(cx + r, cy), 1f)

        // Forward FOV cone
        drawArc(
            color = CyberCyan.copy(alpha = 0.12f),
            startAngle = -125f,
            sweepAngle = 70f,
            useCenter = true,
            topLeft = Offset(cx - r, cy - r),
            size = Size(r * 2f, r * 2f),
        )

        // Blips
        hud.radarBlips.forEach { blip ->
            val bx = cx + blip.relX * r
            val by = cy + blip.relZ * r
            val color = when {
                blip.isPickup -> Color(0xFF00E676)
                blip.isTarget -> CyberCyan
                blip.enemyClass == EnemyClass.COMMANDER -> Color(0xFFE040FB)
                blip.enemyClass == EnemyClass.HEAVY -> StrikeOrange
                else -> HealthCritical
            }
            val dotR = when {
                blip.enemyClass == EnemyClass.COMMANDER && !blip.isPickup -> 4.2f
                blip.isPickup -> 3.0f
                else -> 3.5f
            }
            drawCircle(color, dotR, Offset(bx, by))
        }

        // Player center pip
        drawCircle(CyberCyan, 3.8f, Offset(cx, cy))
    }
}

@Composable
private fun TacticalCrosshair(hud: HudSnapshot, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(160.dp)) {
        val cx = size.width * 0.5f
        val cy = size.height * 0.5f
        val gap = (if (hud.isAiming) 5f else 11f) * hud.crosshairSpread + 2f
        val len = if (hud.isAiming) 9f else 12f
        val chColor = if (hud.isAiming) CyberCyan else Color.White.copy(alpha = 0.88f)

        // Center dot
        drawCircle(if (hud.hitMarkerHeadshot && hud.hitMarkerAlpha > 0.1f) StrikeOrange else CyberCyan, 2.2f, Offset(cx, cy))
        // Crosshair ticks
        drawLine(chColor, Offset(cx - gap - len, cy), Offset(cx - gap, cy), 2.2f)
        drawLine(chColor, Offset(cx + gap, cy), Offset(cx + gap + len, cy), 2.2f)
        drawLine(chColor, Offset(cx, cy - gap - len), Offset(cx, cy - gap), 2.2f)
        drawLine(chColor, Offset(cx, cy + gap), Offset(cx, cy + gap + len), 2.2f)

        // Hit-marker X
        if (hud.hitMarkerAlpha > 0.05f) {
            val hmColor = when {
                hud.hitMarkerKill -> HealthCritical
                hud.hitMarkerHeadshot -> Color(0xFFFFD600)
                else -> Color.White
            }.copy(alpha = hud.hitMarkerAlpha)
            val d1 = 7f
            val d2 = 17f
            drawLine(hmColor, Offset(cx - d2, cy - d2), Offset(cx - d1, cy - d1), 3f)
            drawLine(hmColor, Offset(cx + d1, cy - d1), Offset(cx + d2, cy - d2), 3f)
            drawLine(hmColor, Offset(cx - d2, cy + d2), Offset(cx - d1, cy + d1), 3f)
            drawLine(hmColor, Offset(cx + d1, cy + d1), Offset(cx + d2, cy + d2), 3f)
        }

        // Directional damage arc
        if (hud.damageFlashAlpha > 0.08f) {
            val deg = Math.toDegrees(hud.damageAngleRad.toDouble()).toFloat() - 90f
            drawArc(
                color = HealthCritical.copy(alpha = hud.damageFlashAlpha * 0.9f),
                startAngle = deg - 22f,
                sweepAngle = 44f,
                useCenter = false,
                topLeft = Offset(cx - 56f, cy - 56f),
                size = Size(112f, 112f),
                style = Stroke(width = 5f),
            )
        }

        // Off-screen enemy chevrons
        hud.edgeIndicators.forEach { ind ->
            val r = 68f
            val ex = cx + sin(ind.angleRad) * r
            val ey = cy - cos(ind.angleRad) * r
            val col = if (ind.isUrgent) HealthCritical else StrikeOrange
            drawCircle(col.copy(alpha = 0.85f), if (ind.isUrgent) 5f else 3.8f, Offset(ex, ey))
        }
    }
}

@Composable
private fun WeaponStrip(
    hud: HudSnapshot,
    save: SaveData,
    onSwitchWeapon: (WeaponType) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .background(HudScrim, CutCornerShape(topStart = 10.dp, bottomEnd = 10.dp))
            .border(1.dp, TacticalBorder, CutCornerShape(topStart = 10.dp, bottomEnd = 10.dp))
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        // Active weapon name & ammo count spread across bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = hud.activeWeapon.displayName,
                style = MaterialTheme.typography.labelMedium,
                color = CyberCyan,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = if (hud.isReloading) "RELOADING" else "${hud.ammoInMag} / ${hud.ammoReserve}",
                style = MaterialTheme.typography.titleMedium,
                color = when {
                    hud.isReloading -> StrikeOrange
                    hud.ammoInMag == 0 -> HealthCritical
                    hud.ammoInMag <= hud.magCapacity / 4 -> StrikeOrange
                    else -> TextPrimary
                },
                fontWeight = FontWeight.Bold,
            )
        }
        if (hud.isReloading) {
            LinearProgressIndicator(
                progress = { hud.reloadProgress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp),
                color = StrikeOrange,
                trackColor = Color(0xFF1A2A3A),
            )
        }
        // Quick weapon switch chips (full-width balanced row, 48.dp touch targets)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            WeaponType.entries.forEach { w ->
                val unlocked = save.unlockedWeapons.contains(w)
                if (!unlocked) return@forEach
                val active = hud.activeWeapon == w
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .testTag("weapon_chip_${w.name.lowercase()}")
                        .minimumInteractiveComponentSize()
                        .clip(CutCornerShape(4.dp))
                        .background(if (active) CyberCyan.copy(alpha = 0.25f) else Color(0xFF0B141E))
                        .border(1.dp, if (active) CyberCyan else TacticalBorder, CutCornerShape(4.dp))
                        .clickable { onSwitchWeapon(w) }
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = w.shortName,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (active) CyberCyan else TextSecondary,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                    )
                }
            }
        }
    }
}
