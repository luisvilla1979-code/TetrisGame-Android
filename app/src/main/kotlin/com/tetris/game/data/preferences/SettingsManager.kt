package com.tetris.game.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/**
 * Settings manager using DataStore for persistent storage.
 * Handles all game preferences and high score.
 */
class SettingsManager(private val context: Context) {
    
    companion object {
        private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "tetris_settings")
        
        private val MUSIC_ENABLED = booleanPreferencesKey("music_enabled")
        private val SFX_ENABLED = booleanPreferencesKey("sfx_enabled")
        private val VIBRATION_ENABLED = booleanPreferencesKey("vibration_enabled")
        private val HIGH_SCORE = intPreferencesKey("high_score")
        private val LAST_LEVEL = intPreferencesKey("last_level")
        private val TOTAL_LINES = intPreferencesKey("total_lines")
        private val TOTAL_SCORE = intPreferencesKey("total_score")
        private val SETTINGS_VERSION = intPreferencesKey("settings_version")
        private val REPEAT_SPEED = intPreferencesKey("repeat_speed")
    }
    
    private val settingsDataStore: DataStore<Preferences> = context.dataStore
    
    /**
     * Settings state data class.
     */
    data class SettingsState(
        val musicEnabled: Boolean = true,
        val sfxEnabled: Boolean = true,
        val vibrationEnabled: Boolean = true,
        val highScore: Int = 0,
        val lastLevel: Int = 1,
        val totalLines: Int = 0,
        val totalScore: Int = 0,
        val settingsVersion: Int = 1,
        val repeatSpeed: Int = 1
    )
    
    /**
     * Flow of settings state.
     */
    val settingsFlow: Flow<SettingsState> = settingsDataStore.data.map { preferences ->
        SettingsState(
            musicEnabled = preferences[MUSIC_ENABLED] ?: true,
            sfxEnabled = preferences[SFX_ENABLED] ?: true,
            vibrationEnabled = preferences[VIBRATION_ENABLED] ?: true,
            highScore = preferences[HIGH_SCORE] ?: 0,
            lastLevel = preferences[LAST_LEVEL] ?: 1,
            totalLines = preferences[TOTAL_LINES] ?: 0,
            totalScore = preferences[TOTAL_SCORE] ?: 0,
            settingsVersion = preferences[SETTINGS_VERSION] ?: 1,
            repeatSpeed = preferences[REPEAT_SPEED] ?: 1
        )
    }

    /**
     * Updates touch repeat speed: 0 = lenta, 1 = normal, 2 = rápida.
     */
    suspend fun setRepeatSpeed(speed: Int) {
        settingsDataStore.edit {
            it[REPEAT_SPEED] = speed.coerceIn(0, 2)
        }
    }
    
    /**
     * Updates music enabled setting.
     */
    suspend fun setMusicEnabled(enabled: Boolean) {
        settingsDataStore.edit {
            it[MUSIC_ENABLED] = enabled
        }
    }
    
    /**
     * Updates sound effects enabled setting.
     */
    suspend fun setSfxEnabled(enabled: Boolean) {
        settingsDataStore.edit {
            it[SFX_ENABLED] = enabled
        }
    }
    
    /**
     * Updates vibration enabled setting.
     */
    suspend fun setVibrationEnabled(enabled: Boolean) {
        settingsDataStore.edit {
            it[VIBRATION_ENABLED] = enabled
        }
    }
    
    /**
     * Updates high score.
     */
    suspend fun updateHighScore(score: Int) {
        settingsDataStore.edit {
            it[HIGH_SCORE] = if (score > (it[HIGH_SCORE] ?: 0)) score else it[HIGH_SCORE] ?: 0
        }
    }
    
    /**
     * Updates last level reached.
     */
    suspend fun updateLastLevel(level: Int) {
        settingsDataStore.edit {
            it[LAST_LEVEL] = level
        }
    }
    
    /**
     * Updates total lines cleared.
     */
    suspend fun updateTotalLines(lines: Int) {
        settingsDataStore.edit {
            val current = it[TOTAL_LINES] ?: 0
            it[TOTAL_LINES] = current + lines
        }
    }
    
    /**
     * Updates total score.
     */
    suspend fun updateTotalScore(score: Int) {
        settingsDataStore.edit {
            val current = it[TOTAL_SCORE] ?: 0
            it[TOTAL_SCORE] = current + score
        }
    }
    
    /**
     * Resets all settings to defaults.
     */
    suspend fun resetSettings() {
        settingsDataStore.edit {
            it.clear()
            it[MUSIC_ENABLED] = true
            it[SFX_ENABLED] = true
            it[VIBRATION_ENABLED] = true
            it[SETTINGS_VERSION] = 1
        }
    }
    
    /**
     * Gets high score.
     */
    suspend fun getHighScore(): Int {
        return settingsDataStore.data.first()[HIGH_SCORE] ?: 0
    }
    
    /**
     * Gets last level.
     */
    suspend fun getLastLevel(): Int {
        return settingsDataStore.data.first()[LAST_LEVEL] ?: 1
    }
    
    /**
     * Gets total lines.
     */
    suspend fun getTotalLines(): Int {
        return settingsDataStore.data.first()[TOTAL_LINES] ?: 0
    }
    
    /**
     * Gets total score.
     */
    suspend fun getTotalScore(): Int {
        return settingsDataStore.data.first()[TOTAL_SCORE] ?: 0
    }
    
    /**
     * Gets settings version.
     */
    suspend fun getSettingsVersion(): Int {
        return settingsDataStore.data.first()[SETTINGS_VERSION] ?: 1
    }
    
    /**
     * Updates all settings state.
     */
    suspend fun updateAllState(settings: SettingsState) {
        settingsDataStore.edit {
            it[MUSIC_ENABLED] = settings.musicEnabled
            it[SFX_ENABLED] = settings.sfxEnabled
            it[VIBRATION_ENABLED] = settings.vibrationEnabled
            it[HIGH_SCORE] = settings.highScore
            it[LAST_LEVEL] = settings.lastLevel
            it[TOTAL_LINES] = settings.totalLines
            it[TOTAL_SCORE] = settings.totalScore
            it[SETTINGS_VERSION] = settings.settingsVersion
            it[REPEAT_SPEED] = settings.repeatSpeed
        }
    }
}
