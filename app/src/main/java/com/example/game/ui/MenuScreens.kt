package com.example.game.ui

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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.game.model.CampaignMissions
import com.example.game.model.GameMode
import com.example.game.model.GraphicsQuality
import com.example.game.model.HudSnapshot
import com.example.game.model.SaveData
import com.example.game.model.WeaponType
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.HealthCritical
import com.example.ui.theme.HealthGreen
import com.example.ui.theme.HudScrim
import com.example.ui.theme.HudScrimDeep
import com.example.ui.theme.StrikeOrange
import com.example.ui.theme.TacticalBorder
import com.example.ui.theme.TacticalSurface
import com.example.ui.theme.TacticalVoid
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun MainMenuOverlay(
    hud: HudSnapshot,
    save: SaveData,
    onSelectMode: (GameMode) -> Unit,
    onSelectMission: (Int) -> Unit,
    onDeploy: () -> Unit,
    onOpenArmory: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0x8804080E), Color(0x55040A12), Color(0xD8050B12))
                )
            ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp)
                .align(Alignment.Center)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Top Operator Telemetry Strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    modifier = Modifier
                        .background(HudScrim, CutCornerShape(6.dp))
                        .border(1.dp, TacticalBorder, CutCornerShape(6.dp))
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                ) {
                    Text(
                        text = "OPERATOR LVL ${save.level}",
                        style = MaterialTheme.typography.labelMedium,
                        color = CyberCyan,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.height(2.dp))
                    LinearProgressIndicator(
                        progress = { save.xpIntoLevel.toFloat() / save.xpForNextLevel },
                        modifier = Modifier
                            .width(110.dp)
                            .height(4.dp),
                        color = CyberCyan,
                        trackColor = Color(0xFF1A2A3A),
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .background(HudScrim, CutCornerShape(6.dp))
                            .border(1.dp, StrikeOrange.copy(alpha = 0.65f), CutCornerShape(6.dp))
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                    ) {
                        Text(
                            text = "${save.credits} CR",
                            style = MaterialTheme.typography.labelLarge,
                            color = StrikeOrange,
                        )
                    }
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier
                            .testTag("menu_settings_button")
                            .size(40.dp)
                            .clip(CutCornerShape(6.dp))
                            .background(HudScrim)
                            .border(1.dp, TacticalBorder, CutCornerShape(6.dp)),
                    ) {
                        Icon(
                            Icons.Filled.Settings,
                            contentDescription = stringResource(R.string.cd_settings),
                            tint = TextPrimary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }

            // Iconic Game Title
            Column(horizontalAlignment = Alignment.Start) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(modifier = Modifier.width(28.dp).height(2.5.dp).background(StrikeOrange))
                    Text(
                        text = "SECTOR ZERO-9 // TACTICAL FPS/TPS",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                        color = StrikeOrange,
                    )
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = stringResource(R.string.title_cyber_strike),
                    style = MaterialTheme.typography.displayLarge.copy(fontSize = 36.sp),
                    color = TextPrimary,
                )
                Text(
                    text = stringResource(R.string.subtitle_zero_hour),
                    style = MaterialTheme.typography.displayMedium.copy(fontSize = 20.sp),
                    color = CyberCyan,
                )
            }

            // Mode Selection Cards
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("SELECT OPERATION", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    GameMode.entries.forEach { m ->
                        val selected = hud.mode == m
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .testTag("mode_card_${m.name.lowercase()}")
                                .clip(CutCornerShape(topStart = 8.dp, bottomEnd = 8.dp))
                                .background(if (selected) CyberCyan.copy(alpha = 0.2f) else HudScrim)
                                .border(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) CyberCyan else TacticalBorder,
                                    shape = CutCornerShape(topStart = 8.dp, bottomEnd = 8.dp),
                                )
                                .clickable { onSelectMode(m) }
                                .padding(horizontal = 8.dp, vertical = 10.dp),
                        ) {
                            Text(
                                text = m.label,
                                style = MaterialTheme.typography.titleMedium.copy(fontSize = 13.sp),
                                color = if (selected) CyberCyan else TextPrimary,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = m.subtitle,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
                                color = if (selected) TextPrimary else TextMuted,
                            )
                        }
                    }
                }

                // Campaign Mission Picker
                if (hud.mode == GameMode.CAMPAIGN) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        CampaignMissions.forEach { mission ->
                            val sel = hud.selectedMissionId == mission.id
                            val done = save.completedMissions.contains(mission.id)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("mission_card_${mission.id}")
                                    .clip(CutCornerShape(6.dp))
                                    .background(if (sel) StrikeOrange.copy(alpha = 0.18f) else HudScrim)
                                    .border(1.dp, if (sel) StrikeOrange else TacticalBorder, CutCornerShape(6.dp))
                                    .clickable { onSelectMission(mission.id) }
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${mission.code} • ${mission.title}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (sel) StrikeOrange else TextPrimary,
                                    )
                                    Text(
                                        text = mission.objective,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 11.sp),
                                        color = TextSecondary,
                                    )
                                }
                                if (done) {
                                    Icon(Icons.Filled.CheckCircle, contentDescription = "Completed", tint = HealthGreen, modifier = Modifier.size(18.dp))
                                } else {
                                    Text("+${mission.rewardCredits} CR", style = MaterialTheme.typography.labelSmall, color = StrikeOrange)
                                }
                            }
                        }
                    }
                }
            }

            // Primary Action Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = onDeploy,
                    modifier = Modifier
                        .weight(1.45f)
                        .height(50.dp)
                        .testTag("deploy_button"),
                    shape = CutCornerShape(topStart = 10.dp, bottomEnd = 10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = CyberCyan, contentColor = TacticalVoid),
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.action_deploy),
                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 16.sp),
                        fontWeight = FontWeight.Bold,
                    )
                }

                OutlinedButton(
                    onClick = onOpenArmory,
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("armory_button"),
                    shape = CutCornerShape(topStart = 10.dp, bottomEnd = 10.dp),
                    border = androidx.compose.foundation.BorderStroke(1.5.dp, StrikeOrange),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = HudScrim,
                        contentColor = StrikeOrange,
                    ),
                ) {
                    Icon(Icons.Filled.Build, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(stringResource(R.string.action_armory), style = MaterialTheme.typography.labelLarge)
                }
            }

            // Best Record Strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(HudScrim, CutCornerShape(6.dp))
                    .border(1.dp, TacticalBorder, CutCornerShape(6.dp))
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                StatChip("HIGH SCORE", "${save.highScore}", CyberCyan)
                StatChip("BEST WAVE", "${save.bestWave}", StrikeOrange)
                StatChip("TOTAL KILLS", "${save.totalKills}", TextPrimary)
            }
        }
    }
}

@Composable
private fun StatChip(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp), color = TextMuted)
        Text(value, style = MaterialTheme.typography.labelLarge, color = color)
    }
}

@Composable
fun ArmoryScreenOverlay(
    save: SaveData,
    onUnlock: (WeaponType) -> Unit,
    onUpgrade: (WeaponType, String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(HudScrimDeep)
            .padding(horizontal = 18.dp, vertical = 14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("armory_back_button")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.cd_back), tint = CyberCyan)
                }
                Text("ARMORY", style = MaterialTheme.typography.headlineSmall, color = TextPrimary)
            }
            Text("${save.credits} CR", style = MaterialTheme.typography.labelLarge, color = StrikeOrange)
        }

        Spacer(Modifier.height(10.dp))

        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 580.dp)
                .align(Alignment.CenterHorizontally)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            WeaponType.entries.forEach { w ->
                val unlocked = save.unlockedWeapons.contains(w)
                val up = save.getUpgrades(w)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(TacticalSurface, CutCornerShape(topStart = 10.dp, bottomEnd = 10.dp))
                        .border(1.dp, if (unlocked) CyberCyan.copy(alpha = 0.55f) else TacticalBorder, CutCornerShape(topStart = 10.dp, bottomEnd = 10.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text(w.displayName, style = MaterialTheme.typography.titleMedium, color = if (unlocked) CyberCyan else TextSecondary)
                            Text(w.role, style = MaterialTheme.typography.labelSmall, color = StrikeOrange)
                        }
                        if (!unlocked) {
                            val canBuy = save.credits >= w.unlockCost
                            Button(
                                onClick = { onUnlock(w) },
                                enabled = canBuy,
                                shape = CutCornerShape(6.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = StrikeOrange, contentColor = TacticalVoid),
                                modifier = Modifier.testTag("unlock_${w.name.lowercase()}"),
                            ) {
                                Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("${w.unlockCost} CR", style = MaterialTheme.typography.labelMedium)
                            }
                        } else {
                            Text("ACTIVE", style = MaterialTheme.typography.labelSmall, color = HealthGreen)
                        }
                    }

                    // Live Weapon Stat Bars
                    StatBar("DAMAGE", save.effectiveDamage(w) / 170f, "${save.effectiveDamage(w).toInt()}", StrikeOrange)
                    StatBar("FIRE RATE", w.fireRateRpm / 1000f, "${w.fireRateRpm.toInt()} RPM", CyberCyan)
                    StatBar("MAGAZINE", save.effectiveMagSize(w) / 72f, "${save.effectiveMagSize(w)}", HealthGreen)

                    if (unlocked) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            UpgradeBtn("DMG", up.damageLevel, up.upgradeCost(up.damageLevel), save.credits) { onUpgrade(w, "dmg") }
                            UpgradeBtn("MAG", up.magLevel, up.upgradeCost(up.magLevel), save.credits) { onUpgrade(w, "mag") }
                            UpgradeBtn("RLD", up.reloadLevel, up.upgradeCost(up.reloadLevel), save.credits) { onUpgrade(w, "rel") }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatBar(label: String, frac: Float, textVal: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = TextMuted, modifier = Modifier.width(68.dp))
        Box(modifier = Modifier.weight(1f).height(6.dp).background(Color(0xFF0A141E))) {
            Box(modifier = Modifier.fillMaxWidth(frac.coerceIn(0.05f, 1f)).height(6.dp).background(color))
        }
        Text(textVal, style = MaterialTheme.typography.labelSmall, color = TextPrimary, modifier = Modifier.width(56.dp))
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.UpgradeBtn(
    label: String,
    tier: Int,
    cost: Int,
    credits: Int,
    onClick: () -> Unit,
) {
    val maxed = tier >= 4
    val enabled = !maxed && credits >= cost
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.weight(1f).height(48.dp),
        shape = CutCornerShape(6.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, if (maxed) HealthGreen else if (enabled) CyberCyan else TacticalBorder),
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("$label T$tier", style = MaterialTheme.typography.labelSmall, color = if (maxed) HealthGreen else TextPrimary)
            Text(
                if (maxed) "MAX" else "$cost CR",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                color = if (maxed) HealthGreen else StrikeOrange,
            )
        }
    }
}

@Composable
fun SettingsScreenOverlay(
    save: SaveData,
    onUpdate: (
        sfx: Float,
        music: Float,
        muted: Boolean,
        sens: Float,
        invertY: Boolean,
        autoFire: Boolean,
        targetFps: Int,
        quality: GraphicsQuality,
    ) -> Unit,
    onResetProgress: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showResetConfirm by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(HudScrimDeep)
            .padding(horizontal = 18.dp, vertical = 14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("settings_back_button")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.cd_back), tint = CyberCyan)
            }
            Text("SETTINGS", style = MaterialTheme.typography.headlineSmall, color = TextPrimary)
        }

        Spacer(Modifier.height(10.dp))

        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 520.dp)
                .align(Alignment.CenterHorizontally)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            SettingSlider("SFX VOLUME", save.sfxVolume) {
                onUpdate(it, save.musicVolume, save.muted, save.lookSensitivity, save.invertY, save.autoFire, save.targetFps, save.graphicsQuality)
            }
            SettingSlider("MUSIC VOLUME", save.musicVolume) {
                onUpdate(save.sfxVolume, it, save.muted, save.lookSensitivity, save.invertY, save.autoFire, save.targetFps, save.graphicsQuality)
            }
            SettingSlider("LOOK SENSITIVITY", save.lookSensitivity, 0.5f..4.0f, "${"%.1f".format(save.lookSensitivity)}x") {
                onUpdate(save.sfxVolume, save.musicVolume, save.muted, it, save.invertY, save.autoFire, save.targetFps, save.graphicsQuality)
            }

            // Graphics Quality
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(TacticalSurface, CutCornerShape(8.dp))
                    .border(1.dp, TacticalBorder, CutCornerShape(8.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("GRAPHICS QUALITY", style = MaterialTheme.typography.labelLarge, color = CyberCyan)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    GraphicsQuality.entries.forEach { q ->
                        val active = save.graphicsQuality == q
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(CutCornerShape(6.dp))
                                .background(if (active) CyberCyan.copy(alpha = 0.25f) else TacticalVoid)
                                .border(1.dp, if (active) CyberCyan else TacticalBorder, CutCornerShape(6.dp))
                                .clickable {
                                    onUpdate(save.sfxVolume, save.musicVolume, save.muted, save.lookSensitivity, save.invertY, save.autoFire, save.targetFps, q)
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(q.label, style = MaterialTheme.typography.labelSmall, color = if (active) CyberCyan else TextSecondary)
                        }
                    }
                }
            }

            SettingSwitch("AUTO-FIRE ON TARGET", save.autoFire) {
                onUpdate(save.sfxVolume, save.musicVolume, save.muted, save.lookSensitivity, save.invertY, it, save.targetFps, save.graphicsQuality)
            }
            SettingSwitch("INVERT Y LOOK", save.invertY) {
                onUpdate(save.sfxVolume, save.musicVolume, save.muted, save.lookSensitivity, it, save.autoFire, save.targetFps, save.graphicsQuality)
            }
            SettingSwitch("MUTE ALL AUDIO", save.muted) {
                onUpdate(save.sfxVolume, save.musicVolume, it, save.lookSensitivity, save.invertY, save.autoFire, save.targetFps, save.graphicsQuality)
            }

            OutlinedButton(
                onClick = { showResetConfirm = true },
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape = CutCornerShape(6.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, HealthCritical),
            ) {
                Text("RESET SAVE PROGRESS", color = HealthCritical, style = MaterialTheme.typography.labelLarge)
            }
        }
    }

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            title = { Text("Reset Progress?") },
            text = { Text("This clears all XP, credits, weapon unlocks, upgrades, and high scores.") },
            confirmButton = {
                TextButton(onClick = {
                    showResetConfirm = false
                    onResetProgress()
                }) { Text("RESET", color = HealthCritical) }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirm = false }) { Text("CANCEL") }
            },
        )
    }
}

@Composable
private fun SettingSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float> = 0f..1f,
    valueText: String = "${(value * 100).toInt()}%",
    onValueChange: (Float) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(TacticalSurface, CutCornerShape(8.dp))
            .border(1.dp, TacticalBorder, CutCornerShape(8.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.labelLarge, color = CyberCyan)
            Text(valueText, style = MaterialTheme.typography.labelLarge, color = StrikeOrange)
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(thumbColor = CyberCyan, activeTrackColor = CyberCyan, inactiveTrackColor = TacticalBorder),
        )
    }
}

@Composable
private fun SettingSwitch(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(TacticalSurface, CutCornerShape(8.dp))
            .border(1.dp, TacticalBorder, CutCornerShape(8.dp))
            .padding(horizontal = 14.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = TextPrimary)
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(checkedThumbColor = TacticalVoid, checkedTrackColor = CyberCyan),
        )
    }
}

@Composable
fun PauseOverlay(
    onResume: () -> Unit,
    onRestart: () -> Unit,
    onSettings: () -> Unit,
    onQuit: () -> Unit,
) {
    Box(
        modifier = Modifier.fillMaxSize().background(Color(0xBB04080E)),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .width(290.dp)
                .background(TacticalSurface, CutCornerShape(topStart = 14.dp, bottomEnd = 14.dp))
                .border(1.5.dp, CyberCyan, CutCornerShape(topStart = 14.dp, bottomEnd = 14.dp))
                .padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("PAUSED", style = MaterialTheme.typography.displayMedium, color = CyberCyan)
            Button(
                onClick = onResume,
                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("pause_resume_button"),
                shape = CutCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(containerColor = CyberCyan, contentColor = TacticalVoid),
            ) { Text(stringResource(R.string.action_resume), style = MaterialTheme.typography.labelLarge) }
            OutlinedButton(
                onClick = onRestart,
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("pause_restart_button"),
                shape = CutCornerShape(8.dp),
            ) { Text(stringResource(R.string.action_restart), color = StrikeOrange, style = MaterialTheme.typography.labelLarge) }
            OutlinedButton(
                onClick = onSettings,
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape = CutCornerShape(8.dp),
            ) { Text(stringResource(R.string.action_settings), color = TextPrimary, style = MaterialTheme.typography.labelLarge) }
            OutlinedButton(
                onClick = onQuit,
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("pause_quit_button"),
                shape = CutCornerShape(8.dp),
            ) { Text(stringResource(R.string.action_quit_menu), color = TextSecondary, style = MaterialTheme.typography.labelLarge) }
        }
    }
}

@Composable
fun MatchResultOverlay(
    hud: HudSnapshot,
    onPlayAgain: () -> Unit,
    onOpenArmory: () -> Unit,
    onMenu: () -> Unit,
) {
    val summary = hud.matchSummary ?: return
    val accent = if (summary.victory) HealthGreen else StrikeOrange

    Box(
        modifier = Modifier.fillMaxSize().background(Color(0xCA04080E)),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 360.dp)
                .fillMaxWidth(0.88f)
                .background(TacticalSurface, CutCornerShape(topStart = 16.dp, bottomEnd = 16.dp))
                .border(2.dp, accent, CutCornerShape(topStart = 16.dp, bottomEnd = 16.dp))
                .padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                if (summary.victory) Icons.Filled.EmojiEvents else Icons.Filled.Shield,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(40.dp),
            )
            Text(
                text = if (summary.victory) "MISSION COMPLETE" else "KIA • ZERO HOUR",
                style = MaterialTheme.typography.headlineSmall,
                color = accent,
            )
            if (summary.isNewBest) {
                Text("NEW HIGH SCORE", style = MaterialTheme.typography.labelMedium, color = CyberCyan)
            }
            if (summary.leveledUp) {
                Text("OPERATOR LEVEL UP!", style = MaterialTheme.typography.labelMedium, color = Color(0xFFFFD600))
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(TacticalVoid, CutCornerShape(8.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                SummaryRow("SCORE", "${summary.score}", CyberCyan)
                SummaryRow("WAVE REACHED", "${summary.waveReached}", TextPrimary)
                SummaryRow("KILLS / HEADSHOTS", "${summary.kills} / ${summary.headshots}", StrikeOrange)
                SummaryRow("ACCURACY", "${summary.accuracyPercent}%", TextPrimary)
                SummaryRow("REWARDS", "+${summary.xpEarned} XP  •  +${summary.creditsEarned} CR", HealthGreen)
            }

            Button(
                onClick = onPlayAgain,
                modifier = Modifier.fillMaxWidth().height(52.dp).testTag("result_replay_button"),
                shape = CutCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(containerColor = CyberCyan, contentColor = TacticalVoid),
            ) { Text(if (summary.victory) "DEPLOY AGAIN" else "RETRY OPERATION", style = MaterialTheme.typography.labelLarge) }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onOpenArmory, modifier = Modifier.weight(1f).height(48.dp), shape = CutCornerShape(8.dp)) {
                    Text("ARMORY", color = StrikeOrange, style = MaterialTheme.typography.labelMedium)
                }
                OutlinedButton(onClick = onMenu, modifier = Modifier.weight(1f).height(48.dp), shape = CutCornerShape(8.dp)) {
                    Text("MENU", color = TextPrimary, style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
private fun SummaryRow(label: String, value: String, color: Color) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = TextMuted)
        Text(value, style = MaterialTheme.typography.labelMedium, color = color, fontWeight = FontWeight.Bold)
    }
}
