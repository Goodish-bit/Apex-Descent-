package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.GameSettings
import com.example.domain.GraphicsQuality
import com.example.domain.SteerAssist
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.apexSettingsDataStore by preferencesDataStore(name = "apex_settings")

class SettingsStore(private val context: Context) {
    private object Keys {
        val DEFAULT_ASSIST = stringPreferencesKey("default_assist")
        val GRAPHICS_QUALITY = stringPreferencesKey("graphics_quality")
        val SFX_ENABLED = booleanPreferencesKey("sfx_enabled")
        val SFX_VOLUME = floatPreferencesKey("sfx_volume")
        val HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")
        val STEER_SENSITIVITY = floatPreferencesKey("steer_sensitivity")
    }

    val settingsFlow: Flow<GameSettings> = context.apexSettingsDataStore.data.map { prefs ->
        val assistRaw = prefs[Keys.DEFAULT_ASSIST]
        val gfxRaw = prefs[Keys.GRAPHICS_QUALITY]
        GameSettings(
            defaultAssist = SteerAssist.entries.firstOrNull { it.name == assistRaw } ?: SteerAssist.MANUAL,
            graphicsQuality = GraphicsQuality.entries.firstOrNull { it.name == gfxRaw } ?: GraphicsQuality.BALANCED,
            sfxEnabled = prefs[Keys.SFX_ENABLED] ?: true,
            sfxVolume = prefs[Keys.SFX_VOLUME] ?: 0.85f,
            hapticsEnabled = prefs[Keys.HAPTICS_ENABLED] ?: true,
            steerSensitivity = prefs[Keys.STEER_SENSITIVITY] ?: 1.0f
        )
    }

    suspend fun save(settings: GameSettings) {
        context.apexSettingsDataStore.edit { prefs ->
            prefs[Keys.DEFAULT_ASSIST] = settings.defaultAssist.name
            prefs[Keys.GRAPHICS_QUALITY] = settings.graphicsQuality.name
            prefs[Keys.SFX_ENABLED] = settings.sfxEnabled
            prefs[Keys.SFX_VOLUME] = settings.sfxVolume
            prefs[Keys.HAPTICS_ENABLED] = settings.hapticsEnabled
            prefs[Keys.STEER_SENSITIVITY] = settings.steerSensitivity
        }
    }
}
