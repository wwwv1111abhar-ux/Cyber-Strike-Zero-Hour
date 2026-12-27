package com.example

import android.os.Bundle
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.game.audio.SoundEngine
import com.example.game.engine.CyberStrikeGLView
import com.example.game.engine.GameEngine
import com.example.game.engine.GameRenderer
import com.example.game.model.GamePhase
import com.example.game.model.WeaponType
import com.example.game.storage.SaveManager
import com.example.game.ui.ArmoryScreenOverlay
import com.example.game.ui.GameHudOverlay
import com.example.game.ui.MainMenuOverlay
import com.example.game.ui.MatchResultOverlay
import com.example.game.ui.MobileControlsOverlay
import com.example.game.ui.PauseOverlay
import com.example.game.ui.SettingsScreenOverlay
import com.example.ui.theme.CyberStrikeTheme

class MainActivity : ComponentActivity() {
    private lateinit var soundEngine: SoundEngine
    private lateinit var saveManager: SaveManager
    private lateinit var gameEngine: GameEngine
    private lateinit var gameRenderer: GameRenderer
    private var glView: CyberStrikeGLView? = null

    // Hardware keyboard movement state for desktop / Chromebook play
    private val heldKeys = mutableSetOf<Int>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        // Hide system bars cleanly for immersive AAA shooter feel
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }

        saveManager = SaveManager(applicationContext)
        soundEngine = SoundEngine()
        gameEngine = GameEngine(applicationContext, saveManager, soundEngine)
        gameRenderer = GameRenderer(gameEngine)
        soundEngine.startAmbientMusic()

        setContent {
            CyberStrikeTheme {
                CyberStrikeRoot(
                    engine = gameEngine,
                    renderer = gameRenderer,
                    soundEngine = soundEngine,
                    onGlViewCreated = { glView = it },
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        glView?.onResume()
        soundEngine.resumeAmbient()
    }

    override fun onPause() {
        super.onPause()
        if (gameEngine.phase == GamePhase.PLAYING) {
            gameEngine.pauseGame()
        }
        glView?.onPause()
        soundEngine.pauseAmbient()
    }

    override fun onDestroy() {
        super.onDestroy()
        glView?.queueEvent { gameRenderer.release() }
        soundEngine.release()
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (gameEngine.phase == GamePhase.PLAYING) {
            heldKeys.add(keyCode)
            updateKeyboardMovement()
            when (keyCode) {
                KeyEvent.KEYCODE_SPACE -> { gameEngine.queueJump(); return true }
                KeyEvent.KEYCODE_R -> { gameEngine.queueReload(); return true }
                KeyEvent.KEYCODE_C -> { gameEngine.toggleCrouch(); return true }
                KeyEvent.KEYCODE_SHIFT_LEFT, KeyEvent.KEYCODE_SHIFT_RIGHT -> { gameEngine.toggleSprint(); return true }
                KeyEvent.KEYCODE_1 -> { gameEngine.switchWeapon(WeaponType.ASSAULT_RIFLE); return true }
                KeyEvent.KEYCODE_2 -> { gameEngine.switchWeapon(WeaponType.SMG); return true }
                KeyEvent.KEYCODE_3 -> { gameEngine.switchWeapon(WeaponType.SHOTGUN); return true }
                KeyEvent.KEYCODE_4 -> { gameEngine.switchWeapon(WeaponType.SNIPER_RIFLE); return true }
                KeyEvent.KEYCODE_F -> { gameEngine.setFireHeld(true); return true }
                KeyEvent.KEYCODE_E -> { gameEngine.toggleAim(); return true }
                KeyEvent.KEYCODE_ESCAPE -> { gameEngine.pauseGame(); return true }
            }
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent?): Boolean {
        heldKeys.remove(keyCode)
        updateKeyboardMovement()
        if (keyCode == KeyEvent.KEYCODE_F) {
            gameEngine.setFireHeld(false)
            return true
        }
        return super.onKeyUp(keyCode, event)
    }

    private fun updateKeyboardMovement() {
        var mx = 0f
        var mz = 0f
        if (heldKeys.contains(KeyEvent.KEYCODE_A) || heldKeys.contains(KeyEvent.KEYCODE_DPAD_LEFT)) mx -= 1f
        if (heldKeys.contains(KeyEvent.KEYCODE_D) || heldKeys.contains(KeyEvent.KEYCODE_DPAD_RIGHT)) mx += 1f
        if (heldKeys.contains(KeyEvent.KEYCODE_W) || heldKeys.contains(KeyEvent.KEYCODE_DPAD_UP)) mz -= 1f
        if (heldKeys.contains(KeyEvent.KEYCODE_S) || heldKeys.contains(KeyEvent.KEYCODE_DPAD_DOWN)) mz += 1f
        if (mx != 0f || mz != 0f || heldKeys.isEmpty()) {
            gameEngine.setMoveInput(mx, mz)
        }
    }
}

@Composable
private fun CyberStrikeRoot(
    engine: GameEngine,
    renderer: GameRenderer,
    soundEngine: SoundEngine,
    onGlViewCreated: (CyberStrikeGLView) -> Unit,
) {
    val hud by engine.hudState.collectAsStateWithLifecycle()
    val save by engine.saveState.collectAsStateWithLifecycle()

    // Handle system back navigation cleanly across sub-screens
    BackHandler(enabled = hud.phase != GamePhase.MENU) {
        when (hud.phase) {
            GamePhase.PLAYING -> engine.pauseGame()
            GamePhase.PAUSED -> engine.resumeGame()
            GamePhase.ARMORY, GamePhase.SETTINGS, GamePhase.VICTORY, GamePhase.DEFEAT -> engine.returnToMenu()
            GamePhase.MENU -> Unit
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // Full-bleed live 3D OpenGL ES Combat Arena (always rendered behind menu & HUD!)
        AndroidView(
            factory = { ctx ->
                CyberStrikeGLView(ctx, renderer).also(onGlViewCreated)
            },
            modifier = Modifier.fillMaxSize(),
        )

        // Safe-area UI layer (respects camera notches & gesture bars)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing),
        ) {
            when (hud.phase) {
                GamePhase.MENU -> MainMenuOverlay(
                    hud = hud,
                    save = save,
                    onSelectMode = { engine.setMode(it) },
                    onSelectMission = { engine.selectMission(it) },
                    onDeploy = { engine.startMatch() },
                    onOpenArmory = { engine.openArmory() },
                    onOpenSettings = { engine.openSettings() },
                )

                GamePhase.PLAYING -> {
                    MobileControlsOverlay(
                        hud = hud,
                        onMoveChange = { x, z -> engine.setMoveInput(x, z) },
                        onLookDelta = { dx, dy -> engine.addLookDelta(dx, dy) },
                        onFireChanged = { engine.setFireHeld(it) },
                        onToggleAim = { engine.toggleAim() },
                        onReload = { engine.queueReload() },
                        onJump = { engine.queueJump() },
                        onToggleSprint = { engine.toggleSprint() },
                        onToggleCrouch = { engine.toggleCrouch() },
                        onCycleWeapon = { engine.cycleWeapon() },
                    )
                    GameHudOverlay(
                        hud = hud,
                        save = save,
                        onPause = { engine.pauseGame() },
                        onToggleMute = { engine.updateSettings(muted = !save.muted) },
                        onSwitchWeapon = { engine.switchWeapon(it) },
                    )
                }

                GamePhase.PAUSED -> PauseOverlay(
                    onResume = { engine.resumeGame() },
                    onRestart = { engine.startMatch() },
                    onSettings = { engine.openSettings() },
                    onQuit = { engine.returnToMenu() },
                )

                GamePhase.ARMORY -> ArmoryScreenOverlay(
                    save = save,
                    onUnlock = { engine.unlockWeapon(it) },
                    onUpgrade = { w, stat -> engine.upgradeWeaponStat(w, stat) },
                    onBack = { engine.returnToMenu() },
                )

                GamePhase.SETTINGS -> SettingsScreenOverlay(
                    save = save,
                    onUpdate = { sfx, music, muted, sens, invY, autoFire, targetFps, q ->
                        engine.updateSettings(sfx, music, muted, sens, invY, autoFire, targetFps, q)
                    },
                    onResetProgress = { engine.resetProgress() },
                    onBack = { engine.returnToMenu() },
                )

                GamePhase.VICTORY, GamePhase.DEFEAT -> MatchResultOverlay(
                    hud = hud,
                    onPlayAgain = { engine.startMatch() },
                    onOpenArmory = { engine.openArmory() },
                    onMenu = { engine.returnToMenu() },
                )
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            soundEngine.pauseAmbient()
        }
    }
}
