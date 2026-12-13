package com.example.game.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.example.game.core.GameEvent
import com.example.game.core.GameSettings
import com.example.game.core.WeaponClass
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Lightweight, 100% offline procedural PCM sound synthesizer for weapons, explosions,
 * construction chimes, UI clicks, and subtle ambient radar tone.
 * Zero external audio assets needed; respects independent master/music/sfx/UI volumes.
 */
class AudioEngine {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    @Volatile
    private var settings = GameSettings()
    @Volatile
    private var isPaused = false
    @Volatile
    private var lastSfxTimestamp = 0L

    private val sampleRate = 16000

    fun updateSettings(newSettings: GameSettings) {
        settings = newSettings
    }

    fun onPause() {
        isPaused = true
    }

    fun onResume() {
        isPaused = false
    }

    fun playUiClick(highPitch: Boolean = false) {
        val vol = settings.masterVolume * settings.uiVolume
        if (isPaused || vol <= 0.02f) return
        scope.launch {
            val freq = if (highPitch) 880f else 620f
            playSynthesized(durationMs = 45, volume = vol * 0.35f) { t, dur ->
                val env = (1f - t / dur).coerceIn(0f, 1f)
                sin(2.0 * PI * freq * t).toFloat() * env
            }
        }
    }

    fun playOrderConfirm() {
        val vol = settings.masterVolume * settings.uiVolume
        if (isPaused || vol <= 0.02f) return
        scope.launch {
            playSynthesized(durationMs = 75, volume = vol * 0.35f) { t, dur ->
                val freq = if (t < dur * 0.45f) 520f else 780f
                val env = (1f - t / dur).coerceIn(0f, 1f)
                sin(2.0 * PI * freq * t).toFloat() * env
            }
        }
    }

    fun handleEvent(event: GameEvent) {
        val vol = settings.masterVolume * settings.sfxVolume
        if (isPaused || vol <= 0.02f) return

        val now = System.currentTimeMillis()
        // Rate-limit rapid combat SFX to avoid audio clipping on large battles
        if (event is GameEvent.WeaponFired && now - lastSfxTimestamp < 90L) return
        lastSfxTimestamp = now

        when (event) {
            is GameEvent.WeaponFired -> playWeaponSfx(event.weaponClass, vol)
            is GameEvent.Explosion -> playExplosionSfx(event.isNuke, vol)
            is GameEvent.BuildingCompleted -> playChime(540f, 810f, vol * 0.45f)
            is GameEvent.UnitCompleted -> playChime(660f, 990f, vol * 0.35f)
            is GameEvent.SuperweaponLaunched -> playAlarmSfx(vol * 0.65f)
            is GameEvent.LowPowerAlert -> playChime(320f, 240f, vol * 0.5f)
            else -> Unit
        }
    }

    private fun playWeaponSfx(weapon: WeaponClass, vol: Float) {
        scope.launch {
            when (weapon) {
                WeaponClass.CANNON, WeaponClass.HEAVY_CANNON -> {
                    val baseFreq = if (weapon == WeaponClass.HEAVY_CANNON) 130f else 190f
                    playSynthesized(durationMs = 95, volume = vol * 0.4f) { t, _ ->
                        val env = exp(-t * 32.0).toFloat()
                        val noise = (Random.nextFloat() * 2f - 1f) * 0.35f
                        (sin(2.0 * PI * (baseFreq - t * 650f).coerceAtLeast(45f) * t).toFloat() + noise) * env
                    }
                }
                WeaponClass.ANTI_AIR -> {
                    playSynthesized(durationMs = 65, volume = vol * 0.32f) { t, _ ->
                        val env = exp(-t * 40.0).toFloat()
                        sin(2.0 * PI * (720f + t * 1400f) * t).toFloat() * env
                    }
                }
                WeaponClass.ARTILLERY_SHELL, WeaponClass.AIR_STRIKE -> {
                    playSynthesized(durationMs = 140, volume = vol * 0.42f) { t, _ ->
                        val env = exp(-t * 18.0).toFloat()
                        val noise = (Random.nextFloat() * 2f - 1f) * 0.5f
                        (sin(2.0 * PI * 95f * t).toFloat() + noise) * env
                    }
                }
                WeaponClass.MEGA_BEAM -> {
                    playSynthesized(durationMs = 180, volume = vol * 0.5f) { t, dur ->
                        val env = (1f - t / dur).coerceIn(0f, 1f)
                        (sin(2.0 * PI * 240f * t) * 0.6 + sin(2.0 * PI * 480f * t) * 0.4).toFloat() * env
                    }
                }
                else -> Unit
            }
        }
    }

    private fun playExplosionSfx(isNuke: Boolean, vol: Float) {
        scope.launch {
            val durMs = if (isNuke) 480 else 170
            val decay = if (isNuke) 4.5 else 15.0
            playSynthesized(durationMs = durMs, volume = vol * (if (isNuke) 0.7f else 0.45f)) { t, _ ->
                val env = exp(-t * decay).toFloat()
                val noise = (Random.nextFloat() * 2f - 1f) * 0.65f
                val sub = sin(2.0 * PI * (if (isNuke) 52f else 85f) * t).toFloat() * 0.55f
                (noise + sub) * env
            }
        }
    }

    private fun playChime(f1: Float, f2: Float, vol: Float) {
        scope.launch {
            playSynthesized(durationMs = 160, volume = vol) { t, dur ->
                val freq = if (t < dur * 0.5f) f1 else f2
                val env = (1f - t / dur).coerceIn(0f, 1f)
                sin(2.0 * PI * freq * t).toFloat() * env
            }
        }
    }

    private fun playAlarmSfx(vol: Float) {
        scope.launch {
            playSynthesized(durationMs = 340, volume = vol) { t, _ ->
                val freq = 420f + 220f * sin(2.0 * PI * 5.0 * t).toFloat()
                sin(2.0 * PI * freq * t).toFloat() * 0.6f
            }
        }
    }

    private fun playSynthesized(
        durationMs: Int,
        volume: Float,
        generator: (timeSec: Float, durationSec: Float) -> Float
    ) {
        runCatching {
            val numSamples = (sampleRate * durationMs) / 1000
            if (numSamples <= 0) return
            val pcm = ShortArray(numSamples)
            val durSec = durationMs / 1000f
            for (i in 0 until numSamples) {
                val t = i.toFloat() / sampleRate
                val sample = (generator(t, durSec) * volume).coerceIn(-1f, 1f)
                pcm[i] = (sample * Short.MAX_VALUE).toInt().toShort()
            }
            val bufferBytes = pcm.size * 2
            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setTransferMode(AudioTrack.MODE_STATIC)
                .setBufferSizeInBytes(bufferBytes)
                .build()

            track.write(pcm, 0, pcm.size)
            track.play()
            Thread.sleep(durationMs.toLong() + 30L)
            track.stop()
            track.release()
        }
    }
}
