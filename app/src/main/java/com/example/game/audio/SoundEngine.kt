package com.example.game.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.example.game.model.WeaponType
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Procedural Web-Audio-style synthesizer running on Android AudioTrack.
 * Generates punchy sci-fi gunshots, reloads, hits, explosions, footsteps,
 * victory/defeat stings, and an atmospheric cyber-tactical ambient pulse
 * completely offline with zero external audio asset dependencies.
 */
class SoundEngine {
    private val sampleRate = 22050
    private val executor = Executors.newSingleThreadExecutor()

    @Volatile private var sfxVolume = 0.85f
    @Volatile private var musicVolume = 0.45f
    @Volatile private var muted = false
    @Volatile private var released = false

    private val rifleSfx by lazy { buildGunshot(duration = 0.16f, baseFreq = 190f, noiseMix = 0.72f, decay = 22f, crack = true) }
    private val smgSfx by lazy { buildGunshot(duration = 0.09f, baseFreq = 260f, noiseMix = 0.65f, decay = 32f, crack = false) }
    private val shotgunSfx by lazy { buildGunshot(duration = 0.34f, baseFreq = 88f, noiseMix = 0.90f, decay = 11f, crack = true) }
    private val sniperSfx by lazy { buildRailgun() }
    private val enemyShotSfx by lazy { buildGunshot(duration = 0.11f, baseFreq = 320f, noiseMix = 0.55f, decay = 26f, crack = false) }
    private val explosionSfx by lazy { buildExplosion() }
    private val reloadStartSfx by lazy { buildMechanicalClick(freqA = 620f, freqB = 410f, dur = 0.12f) }
    private val reloadDoneSfx by lazy { buildMechanicalClick(freqA = 500f, freqB = 980f, dur = 0.14f) }
    private val hitSfx by lazy { buildTone(freq = 1680f, dur = 0.055f, decay = 48f, amp = 0.38f) }
    private val headshotSfx by lazy { buildDoubleTone(f1 = 2100f, f2 = 2950f, dur = 0.11f, amp = 0.48f) }
    private val killSfx by lazy { buildDoubleTone(f1 = 880f, f2 = 1320f, dur = 0.18f, amp = 0.42f) }
    private val pickupSfx by lazy { buildDoubleTone(f1 = 560f, f2 = 1120f, dur = 0.16f, amp = 0.36f) }
    private val stepSfx by lazy { buildFootstep() }
    private val playerHurtSfx by lazy { buildGunshot(duration = 0.14f, baseFreq = 115f, noiseMix = 0.5f, decay = 18f, crack = false) }
    private val victorySfx by lazy { buildChord(floatArrayOf(261.6f, 329.6f, 392f, 523.2f), 0.85f) }
    private val defeatSfx by lazy { buildChord(floatArrayOf(196f, 185f, 146.8f), 0.85f) }
    private val waveSfx by lazy { buildDoubleTone(f1 = 440f, f2 = 660f, dur = 0.32f, amp = 0.35f) }

    private var ambientTrack: AudioTrack? = null
    private val activeTracks = mutableListOf<AudioTrack>()

    fun updateSettings(sfx: Float, music: Float, isMuted: Boolean) {
        sfxVolume = sfx.coerceIn(0f, 1f)
        musicVolume = music.coerceIn(0f, 1f)
        muted = isMuted
        ambientTrack?.let { track ->
            val gain = if (muted) 0f else musicVolume * 0.42f
            runCatching { track.setVolume(gain) }
        }
    }

    fun startAmbientMusic() {
        if (released) return
        executor.execute {
            if (ambientTrack != null || released) return@execute
            runCatching {
                val pcm = buildAmbientLoop()
                val attrs = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
                val format = AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(sampleRate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
                val track = AudioTrack.Builder()
                    .setAudioAttributes(attrs)
                    .setAudioFormat(format)
                    .setBufferSizeInBytes(pcm.size * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()
                track.write(pcm, 0, pcm.size)
                track.setLoopPoints(0, pcm.size, -1)
                val gain = if (muted) 0f else musicVolume * 0.42f
                track.setVolume(gain)
                track.play()
                ambientTrack = track
            }
        }
    }

    fun pauseAmbient() {
        runCatching { ambientTrack?.pause() }
    }

    fun resumeAmbient() {
        if (released) return
        runCatching {
            val t = ambientTrack
            if (t == null) {
                startAmbientMusic()
            } else {
                t.setVolume(if (muted) 0f else musicVolume * 0.42f)
                t.play()
            }
        }
    }

    fun playWeaponFire(weapon: WeaponType) {
        val pcm = when (weapon) {
            WeaponType.ASSAULT_RIFLE -> rifleSfx
            WeaponType.SMG -> smgSfx
            WeaponType.SHOTGUN -> shotgunSfx
            WeaponType.SNIPER_RIFLE -> sniperSfx
        }
        playPcm(pcm, 0.9f)
    }

    fun playEnemyFire() = playPcm(enemyShotSfx, 0.35f)
    fun playExplosion() = playPcm(explosionSfx, 1.0f)
    fun playReloadStart() = playPcm(reloadStartSfx, 0.65f)
    fun playReloadDone() = playPcm(reloadDoneSfx, 0.72f)
    fun playHit(headshot: Boolean) = playPcm(if (headshot) headshotSfx else hitSfx, if (headshot) 0.75f else 0.55f)
    fun playKill() = playPcm(killSfx, 0.65f)
    fun playPickup() = playPcm(pickupSfx, 0.6f)
    fun playFootstep(sprinting: Boolean) = playPcm(stepSfx, if (sprinting) 0.28f else 0.16f)
    fun playPlayerHurt() = playPcm(playerHurtSfx, 0.58f)
    fun playWaveStart() = playPcm(waveSfx, 0.55f)
    fun playVictory() = playPcm(victorySfx, 0.7f)
    fun playDefeat() = playPcm(defeatSfx, 0.7f)

    private fun playPcm(pcm: ShortArray, gainScale: Float) {
        if (muted || sfxVolume <= 0.01f || released) return
        val gain = (sfxVolume * gainScale).coerceIn(0f, 1f)
        executor.execute {
            if (released || muted) return@execute
            runCatching {
                // Reclaim finished tracks
                val iter = activeTracks.iterator()
                while (iter.hasNext()) {
                    val t = iter.next()
                    if (t.playState != AudioTrack.PLAYSTATE_PLAYING) {
                        runCatching { t.release() }
                        iter.remove()
                    }
                }
                if (activeTracks.size >= 8) {
                    val oldest = activeTracks.removeAt(0)
                    runCatching { oldest.release() }
                }

                val attrs = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
                val format = AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(sampleRate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
                val track = AudioTrack.Builder()
                    .setAudioAttributes(attrs)
                    .setAudioFormat(format)
                    .setBufferSizeInBytes(pcm.size * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()
                track.write(pcm, 0, pcm.size)
                track.setVolume(gain)
                track.play()
                activeTracks.add(track)
            }
        }
    }

    fun release() {
        released = true
        executor.execute {
            runCatching { ambientTrack?.release() }
            ambientTrack = null
            activeTracks.forEach { runCatching { it.release() } }
            activeTracks.clear()
        }
        executor.shutdown()
    }

    // --- Procedural PCM Builders ---

    private fun buildGunshot(
        duration: Float,
        baseFreq: Float,
        noiseMix: Float,
        decay: Float,
        crack: Boolean,
    ): ShortArray {
        val count = (sampleRate * duration).toInt()
        val out = ShortArray(count)
        var lp = 0f
        for (i in 0 until count) {
            val t = i.toFloat() / sampleRate
            val env = exp(-decay * t)
            val noise = Random.nextFloat() * 2f - 1f
            lp += 0.35f * (noise - lp)
            val freq = baseFreq * exp(-18f * t) + 42f
            val body = sin(2.0 * PI * freq * t).toFloat() * exp(-decay * 0.7f * t)
            val transient = if (crack && t < 0.012f) noise * (1f - t / 0.012f) * 0.9f else 0f
            val s = (lp * noiseMix + body * (1f - noiseMix) + transient) * env * 0.85f
            out[i] = (s.coerceIn(-1f, 1f) * 32767f).toInt().toShort()
        }
        return out
    }

    private fun buildRailgun(): ShortArray {
        val dur = 0.42f
        val count = (sampleRate * dur).toInt()
        val out = ShortArray(count)
        var phase = 0.0
        for (i in 0 until count) {
            val t = i.toFloat() / sampleRate
            val freq = 980f * exp(-9.5f * t) + 52f
            phase += 2.0 * PI * freq / sampleRate
            val zap = sin(phase).toFloat() * exp(-8f * t)
            val noise = (Random.nextFloat() * 2f - 1f) * exp(-14f * t) * 0.65f
            val sub = sin(2.0 * PI * 62.0 * t).toFloat() * exp(-5.5f * t) * 0.5f
            val s = (zap * 0.65f + noise + sub).coerceIn(-1f, 1f)
            out[i] = (s * 32767f).toInt().toShort()
        }
        return out
    }

    private fun buildExplosion(): ShortArray {
        val dur = 0.75f
        val count = (sampleRate * dur).toInt()
        val out = ShortArray(count)
        var lp = 0f
        for (i in 0 until count) {
            val t = i.toFloat() / sampleRate
            val env = exp(-4.2f * t)
            val noise = Random.nextFloat() * 2f - 1f
            lp += 0.14f * (noise - lp)
            val rumble = sin(2.0 * PI * (48f * exp(-2.5f * t) + 28f) * t).toFloat() * 0.55f
            val s = (lp * 1.15f + rumble) * env * 0.9f
            out[i] = (s.coerceIn(-1f, 1f) * 32767f).toInt().toShort()
        }
        return out
    }

    private fun buildMechanicalClick(freqA: Float, freqB: Float, dur: Float): ShortArray {
        val count = (sampleRate * dur).toInt()
        val out = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toFloat() / sampleRate
            val half = dur * 0.5f
            val s = if (t < half) {
                sin(2.0 * PI * freqA * t).toFloat() * exp(-45f * t) * 0.5f
            } else {
                val t2 = t - half
                sin(2.0 * PI * freqB * t2).toFloat() * exp(-42f * t2) * 0.6f
            }
            out[i] = (s.coerceIn(-1f, 1f) * 32767f).toInt().toShort()
        }
        return out
    }

    private fun buildTone(freq: Float, dur: Float, decay: Float, amp: Float): ShortArray {
        val count = (sampleRate * dur).toInt()
        val out = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toFloat() / sampleRate
            val s = sin(2.0 * PI * freq * t).toFloat() * exp(-decay * t) * amp
            out[i] = (s.coerceIn(-1f, 1f) * 32767f).toInt().toShort()
        }
        return out
    }

    private fun buildDoubleTone(f1: Float, f2: Float, dur: Float, amp: Float): ShortArray {
        val count = (sampleRate * dur).toInt()
        val out = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toFloat() / sampleRate
            val f = if (t < dur * 0.42f) f1 else f2
            val localT = if (t < dur * 0.42f) t else t - dur * 0.42f
            val s = sin(2.0 * PI * f * t).toFloat() * exp(-14f * localT) * amp
            out[i] = (s.coerceIn(-1f, 1f) * 32767f).toInt().toShort()
        }
        return out
    }

    private fun buildFootstep(): ShortArray {
        val dur = 0.065f
        val count = (sampleRate * dur).toInt()
        val out = ShortArray(count)
        var lp = 0f
        for (i in 0 until count) {
            val t = i.toFloat() / sampleRate
            val n = Random.nextFloat() * 2f - 1f
            lp += 0.22f * (n - lp)
            val s = lp * exp(-55f * t) * 0.8f
            out[i] = (s.coerceIn(-1f, 1f) * 32767f).toInt().toShort()
        }
        return out
    }

    private fun buildChord(freqs: FloatArray, dur: Float): ShortArray {
        val count = (sampleRate * dur).toInt()
        val out = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toFloat() / sampleRate
            val env = exp(-2.2f * t) * (1f - exp(-28f * t))
            var sum = 0f
            freqs.forEach { f -> sum += sin(2.0 * PI * f * t).toFloat() }
            val s = (sum / freqs.size) * env * 0.65f
            out[i] = (s.coerceIn(-1f, 1f) * 32767f).toInt().toShort()
        }
        return out
    }

    /** 4-second seamless dark synthwave tactical drone + subtle heartbeat pulse */
    private fun buildAmbientLoop(): ShortArray {
        val dur = 4.0f
        val count = (sampleRate * dur).toInt()
        val out = ShortArray(count)
        val freqs = floatArrayOf(55f, 82.41f, 110f) // A1, E2, A2 dark military drone
        for (i in 0 until count) {
            val t = i.toFloat() / sampleRate
            val pulse = 0.55f + 0.45f * sin(2.0 * PI * 1.0 * t).toFloat().let { it * it }
            val sub = sin(2.0 * PI * freqs[0] * t).toFloat() * 0.36f * pulse
            val fifth = sin(2.0 * PI * freqs[1] * t).toFloat() * 0.14f
            val shimmer = sin(2.0 * PI * freqs[2] * t + sin(2.0 * PI * 0.25 * t) * 1.5).toFloat() * 0.08f
            val wind = sin(2.0 * PI * 0.5 * t).toFloat() * (Random.nextFloat() * 2f - 1f) * 0.015f
            val s = (sub + fifth + shimmer + wind).coerceIn(-1f, 1f)
            out[i] = (s * 18000f).toInt().toShort()
        }
        return out
    }
}
