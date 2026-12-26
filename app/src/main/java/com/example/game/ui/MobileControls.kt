package com.example.game.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DirectionsRun
import androidx.compose.material.icons.filled.FilterCenterFocus
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.game.model.HudSnapshot
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.HudScrim
import com.example.ui.theme.StrikeOrange
import com.example.ui.theme.TacticalBorder
import com.example.ui.theme.TextPrimary
import kotlin.math.sqrt

/**
 * Multi-touch Android shooter controls:
 * - Full right-half drag area for smooth camera aiming
 * - Left virtual thumbstick for 360-degree movement (auto-sprint on outer ring)
 * - Right tactile FIRE button that ALSO allows dragging to aim while holding fire!
 * - Responsive ADS (AIM), RELOAD, JUMP, CROUCH, SPRINT, and weapon cycle buttons
 */
@Composable
fun MobileControlsOverlay(
    hud: HudSnapshot,
    onMoveChange: (Float, Float) -> Unit,
    onLookDelta: (Float, Float) -> Unit,
    onFireChanged: (Boolean) -> Unit,
    onToggleAim: () -> Unit,
    onReload: () -> Unit,
    onJump: () -> Unit,
    onToggleSprint: () -> Unit,
    onToggleCrouch: () -> Unit,
    onCycleWeapon: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier.fillMaxSize()) {
        // Right-half invisible look-drag pad (sits behind buttons so taps still hit buttons!)
        Box(
            modifier = Modifier
                .fillMaxWidth(0.62f)
                .fillMaxHeight()
                .align(Alignment.CenterEnd)
                .testTag("camera_look_pad")
                .pointerInput(Unit) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        onLookDelta(dragAmount.x, dragAmount.y)
                    }
                },
        )

        // Left secondary tactical action chips neatly tucked above the joystick
        Row(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 14.dp, bottom = 244.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            TacticalToggleChip(
                label = stringResource(R.string.action_sprint),
                active = hud.isSprinting,
                accent = CyberCyan,
                icon = Icons.Filled.DirectionsRun,
                testTag = "btn_sprint",
                onClick = onToggleSprint,
            )
            TacticalToggleChip(
                label = stringResource(R.string.action_crouch),
                active = hud.isCrouching,
                accent = StrikeOrange,
                icon = Icons.Filled.KeyboardArrowDown,
                testTag = "btn_crouch",
                onClick = onToggleCrouch,
            )
        }

        // Left Virtual Movement Joystick (portrait thumb zone above bottom weapon deck)
        VirtualJoystick(
            isSprinting = hud.isSprinting,
            onMoveChange = onMoveChange,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 14.dp, bottom = 108.dp),
        )

        // Right Combat Action Cluster (Aim, Reload, Jump, Cycle, big FIRE)
        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 14.dp, bottom = 110.dp),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ActionIconButton(
                    icon = Icons.Filled.SwapHoriz,
                    contentDesc = stringResource(R.string.cd_switch_weapon),
                    active = false,
                    accent = TextPrimary,
                    testTag = "btn_cycle_weapon",
                    onClick = onCycleWeapon,
                )
                ActionIconButton(
                    icon = Icons.Filled.Refresh,
                    contentDesc = stringResource(R.string.action_reload),
                    active = hud.isReloading,
                    accent = StrikeOrange,
                    testTag = "btn_reload",
                    onClick = onReload,
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ActionIconButton(
                        icon = Icons.Filled.FilterCenterFocus,
                        contentDesc = stringResource(R.string.action_aim),
                        active = hud.isAiming,
                        accent = CyberCyan,
                        testTag = "btn_aim",
                        onClick = onToggleAim,
                    )
                    ActionIconButton(
                        icon = Icons.Filled.KeyboardArrowUp,
                        contentDesc = stringResource(R.string.action_jump),
                        active = !hud.isGrounded,
                        accent = CyberCyan,
                        testTag = "btn_jump",
                        onClick = onJump,
                    )
                }

                // Big tactile FIRE button (supports drag-to-aim while firing!)
                FireTriggerButton(
                    onFireChanged = onFireChanged,
                    onLookDelta = onLookDelta,
                )
            }
        }
    }
}

@Composable
private fun VirtualJoystick(
    isSprinting: Boolean,
    onMoveChange: (Float, Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    var knobOffset by remember { mutableStateOf(Offset.Zero) }
    var active by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .size(124.dp)
            .testTag("virtual_joystick")
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    active = true
                    val center = Offset(size.width * 0.5f, size.height * 0.5f)
                    val maxR = size.width * 0.36f
                    fun update(pos: Offset) {
                        val delta = pos - center
                        val dist = sqrt(delta.x * delta.x + delta.y * delta.y)
                        val clamped = if (dist > maxR) delta * (maxR / dist) else delta
                        knobOffset = clamped
                        onMoveChange(clamped.x / maxR, clamped.y / maxR)
                    }
                    update(down.position)
                    do {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id }
                        if (change != null && change.pressed) {
                            update(change.position)
                            change.consume()
                        } else {
                            break
                        }
                    } while (true)
                    active = false
                    knobOffset = Offset.Zero
                    onMoveChange(0f, 0f)
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val c = center
            val outerR = size.minDimension * 0.45f
            val ringCol = if (isSprinting) StrikeOrange else CyberCyan
            drawCircle(HudScrim, outerR, c)
            drawCircle(ringCol.copy(alpha = if (active) 0.8f else 0.42f), outerR, c, style = Stroke(2.5.dp.toPx()))
            drawCircle(CyberCyan.copy(alpha = 0.16f), outerR * 0.5f, c, style = Stroke(1.dp.toPx()))
            // Directional arrows
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(ringCol.copy(alpha = 0.85f), ringCol.copy(alpha = 0.3f)),
                    center = c + knobOffset,
                    radius = 28.dp.toPx(),
                ),
                radius = 22.dp.toPx(),
                center = c + knobOffset,
            )
            drawCircle(Color.White.copy(alpha = 0.7f), 22.dp.toPx(), c + knobOffset, style = Stroke(1.5.dp.toPx()))
        }
    }
}

@Composable
private fun FireTriggerButton(
    onFireChanged: (Boolean) -> Unit,
    onLookDelta: (Float, Float) -> Unit,
) {
    var pressed by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .size(84.dp)
            .testTag("btn_fire")
            .clip(CircleShape)
            .background(
                Brush.radialGradient(
                    colors = if (pressed) {
                        listOf(StrikeOrange, Color(0xFFB24B00))
                    } else {
                        listOf(StrikeOrange.copy(alpha = 0.82f), Color(0xAA4A1C00))
                    }
                )
            )
            .border(2.5.dp, if (pressed) Color.White else StrikeOrange, CircleShape)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    var lastPos = down.position
                    pressed = true
                    onFireChanged(true)
                    do {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id }
                        if (change != null && change.pressed) {
                            val d = change.position - lastPos
                            lastPos = change.position
                            // Allow micro drag-to-aim while holding trigger!
                            if (d.getDistance() > 0.5f) onLookDelta(d.x * 1.15f, d.y * 1.15f)
                            change.consume()
                        } else {
                            break
                        }
                    } while (true)
                    pressed = false
                    onFireChanged(false)
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = stringResource(R.string.action_fire),
            style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp),
            color = Color.White,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
private fun ActionIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDesc: String,
    active: Boolean,
    accent: Color,
    testTag: String,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(50.dp)
            .testTag(testTag)
            .clip(CutCornerShape(8.dp))
            .background(if (active) accent.copy(alpha = 0.3f) else HudScrim)
            .border(1.5.dp, if (active) accent else TacticalBorder, CutCornerShape(8.dp))
            .clickable { onClick() },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDesc,
            tint = if (active) Color.White else accent,
            modifier = Modifier.size(24.dp),
        )
    }
}

@Composable
private fun TacticalToggleChip(
    label: String,
    active: Boolean,
    accent: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    testTag: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .size(width = 76.dp, height = 48.dp)
            .testTag(testTag)
            .clip(CutCornerShape(6.dp))
            .background(if (active) accent.copy(alpha = 0.3f) else HudScrim)
            .border(1.dp, if (active) accent else TacticalBorder, CutCornerShape(6.dp))
            .clickable { onClick() }
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterHorizontally),
    ) {
        Icon(icon, contentDescription = null, tint = if (active) accent else TextPrimary, modifier = Modifier.size(16.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (active) accent else TextPrimary,
            fontWeight = FontWeight.Bold,
        )
    }
}
