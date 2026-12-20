package com.example.arrowescape.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.arrowescape.game.models.AnimationSpeed
import com.example.arrowescape.game.models.AppThemeMode
import com.example.arrowescape.game.models.FrameRatePreference
import com.example.arrowescape.game.models.GameSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "arrow_escape_settings")

class SettingsRepository(private val context: Context) {

    private object Keys {
        val SOUND_ENABLED = booleanPreferencesKey("sound_enabled")
        val MUSIC_ENABLED = booleanPreferencesKey("music_enabled")
        val HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")
        val ANIMATION_SPEED = stringPreferencesKey("animation_speed")
        val FRAME_RATE = stringPreferencesKey("frame_rate")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val REDUCED_MOTION = booleanPreferencesKey("reduced_motion")
        val SHOW_GRID_GUIDES = booleanPreferencesKey("show_grid_guides")
        val SHOW_PERF_OVERLAY = booleanPreferencesKey("show_perf_overlay")
        val LANGUAGE_CODE = stringPreferencesKey("language_code")
    }

    val settingsFlow: Flow<GameSettings> = context.settingsDataStore.data.map { prefs ->
        GameSettings(
            soundEnabled = prefs[Keys.SOUND_ENABLED] ?: true,
            musicEnabled = prefs[Keys.MUSIC_ENABLED] ?: false,
            hapticsEnabled = prefs[Keys.HAPTICS_ENABLED] ?: true,
            animationSpeed = prefs[Keys.ANIMATION_SPEED]
                ?.let { name -> AnimationSpeed.entries.firstOrNull { it.name == name } }
                ?: AnimationSpeed.NORMAL,
            frameRatePreference = prefs[Keys.FRAME_RATE]
                ?.let { name -> FrameRatePreference.entries.firstOrNull { it.name == name } }
                ?: FrameRatePreference.AUTO,
            themeMode = prefs[Keys.THEME_MODE]
                ?.let { name -> AppThemeMode.entries.firstOrNull { it.name == name } }
                ?: AppThemeMode.CLASSIC_NAVY,
            reducedMotion = prefs[Keys.REDUCED_MOTION] ?: false,
            showGridGuides = prefs[Keys.SHOW_GRID_GUIDES] ?: false,
            showPerfOverlay = prefs[Keys.SHOW_PERF_OVERLAY] ?: false,
            languageCode = prefs[Keys.LANGUAGE_CODE] ?: "en"
        )
    }

    suspend fun updateSettings(transform: (GameSettings) -> GameSettings) {
        context.settingsDataStore.edit { prefs ->
            val current = GameSettings(
                soundEnabled = prefs[Keys.SOUND_ENABLED] ?: true,
                musicEnabled = prefs[Keys.MUSIC_ENABLED] ?: false,
                hapticsEnabled = prefs[Keys.HAPTICS_ENABLED] ?: true,
                animationSpeed = prefs[Keys.ANIMATION_SPEED]
                    ?.let { name -> AnimationSpeed.entries.firstOrNull { it.name == name } }
                    ?: AnimationSpeed.NORMAL,
                frameRatePreference = prefs[Keys.FRAME_RATE]
                    ?.let { name -> FrameRatePreference.entries.firstOrNull { it.name == name } }
                    ?: FrameRatePreference.AUTO,
                themeMode = prefs[Keys.THEME_MODE]
                    ?.let { name -> AppThemeMode.entries.firstOrNull { it.name == name } }
                    ?: AppThemeMode.CLASSIC_NAVY,
                reducedMotion = prefs[Keys.REDUCED_MOTION] ?: false,
                showGridGuides = prefs[Keys.SHOW_GRID_GUIDES] ?: false,
                showPerfOverlay = prefs[Keys.SHOW_PERF_OVERLAY] ?: false,
                languageCode = prefs[Keys.LANGUAGE_CODE] ?: "en"
            )
            val updated = transform(current)
            prefs[Keys.SOUND_ENABLED] = updated.soundEnabled
            prefs[Keys.MUSIC_ENABLED] = updated.musicEnabled
            prefs[Keys.HAPTICS_ENABLED] = updated.hapticsEnabled
            prefs[Keys.ANIMATION_SPEED] = updated.animationSpeed.name
            prefs[Keys.FRAME_RATE] = updated.frameRatePreference.name
            prefs[Keys.THEME_MODE] = updated.themeMode.name
            prefs[Keys.REDUCED_MOTION] = updated.reducedMotion
            prefs[Keys.SHOW_GRID_GUIDES] = updated.showGridGuides
            prefs[Keys.SHOW_PERF_OVERLAY] = updated.showPerfOverlay
            prefs[Keys.LANGUAGE_CODE] = updated.languageCode
        }
    }
}
