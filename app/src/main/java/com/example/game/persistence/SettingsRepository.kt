package com.example.game.persistence

import android.content.Context
import android.content.SharedPreferences
import com.example.game.core.GameSettings
import com.example.game.core.GraphicsQuality
import com.example.game.core.PlayerSkin

class SettingsRepository(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("private_command_settings", Context.MODE_PRIVATE)

    fun loadSettings(): GameSettings {
        val gfx = runCatching {
            GraphicsQuality.valueOf(prefs.getString("graphics_quality", GraphicsQuality.HIGH.name)!!)
        }.getOrDefault(GraphicsQuality.HIGH)

        val skin = runCatching {
            PlayerSkin.valueOf(prefs.getString("player_skin", PlayerSkin.COBALT_COMMAND.name)!!)
        }.getOrDefault(PlayerSkin.COBALT_COMMAND)

        return GameSettings(
            graphicsQuality = gfx,
            resolutionScale = prefs.getFloat("resolution_scale", 1.0f).coerceIn(0.6f, 1.0f),
            targetFps = prefs.getInt("target_fps", 60).coerceIn(30, 60),
            masterVolume = prefs.getFloat("master_volume", 0.85f).coerceIn(0f, 1f),
            musicVolume = prefs.getFloat("music_volume", 0.45f).coerceIn(0f, 1f),
            sfxVolume = prefs.getFloat("sfx_volume", 0.85f).coerceIn(0f, 1f),
            uiVolume = prefs.getFloat("ui_volume", 0.75f).coerceIn(0f, 1f),
            cameraSensitivity = prefs.getFloat("camera_sensitivity", 1.0f).coerceIn(0.5f, 2.0f),
            zoomSensitivity = prefs.getFloat("zoom_sensitivity", 1.0f).coerceIn(0.5f, 2.0f),
            uiScale = prefs.getFloat("ui_scale", 1.0f).coerceIn(0.85f, 1.25f),
            leftHandedMode = prefs.getBoolean("left_handed_mode", false),
            minimapOnRight = prefs.getBoolean("minimap_on_right", false),
            hapticFeedback = prefs.getBoolean("haptic_feedback", true),
            playerSkin = skin,
            languageCode = prefs.getString("language_code", "en") ?: "en"
        )
    }

    fun saveSettings(s: GameSettings) {
        prefs.edit()
            .putString("graphics_quality", s.graphicsQuality.name)
            .putFloat("resolution_scale", s.resolutionScale)
            .putInt("target_fps", s.targetFps)
            .putFloat("master_volume", s.masterVolume)
            .putFloat("music_volume", s.musicVolume)
            .putFloat("sfx_volume", s.sfxVolume)
            .putFloat("ui_volume", s.uiVolume)
            .putFloat("camera_sensitivity", s.cameraSensitivity)
            .putFloat("zoom_sensitivity", s.zoomSensitivity)
            .putFloat("ui_scale", s.uiScale)
            .putBoolean("left_handed_mode", s.leftHandedMode)
            .putBoolean("minimap_on_right", s.minimapOnRight)
            .putBoolean("haptic_feedback", s.hapticFeedback)
            .putString("player_skin", s.playerSkin.name)
            .putString("language_code", s.languageCode)
            .apply()
    }

    fun loadCompletedChallenges(): Set<Int> {
        val raw = prefs.getString("completed_challenges", "") ?: ""
        return raw.split(",").mapNotNull { it.toIntOrNull() }.toSet()
    }

    fun markChallengeCompleted(challengeId: Int) {
        val updated = loadCompletedChallenges() + challengeId
        prefs.edit()
            .putString("completed_challenges", updated.sorted().joinToString(","))
            .apply()
    }
}
