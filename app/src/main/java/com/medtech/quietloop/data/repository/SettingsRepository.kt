package com.medtech.quietloop.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.medtech.quietloop.data.model.ActiveTrackState
import com.medtech.quietloop.data.model.AppThemeMode
import com.medtech.quietloop.data.model.SoundPreset
import com.medtech.quietloop.data.model.UserSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.quietLoopStore: DataStore<Preferences> by preferencesDataStore(
    name = "quiet_loop_prefs"
)

class SettingsRepository(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val FADE_OUT_SECONDS = intPreferencesKey("fade_out_seconds")
        val IS_PRO_UNLOCKED = booleanPreferencesKey("is_pro_unlocked")
        val REWARDED_EXPIRY_MS = longPreferencesKey("rewarded_expiry_ms")
        val CUSTOM_PRESETS_JSON = stringPreferencesKey("custom_presets_json")
    }

    val settingsFlow: Flow<UserSettings> = context.quietLoopStore.data.map { prefs ->
        val themeName = prefs[Keys.THEME_MODE] ?: AppThemeMode.AMOLED_BLACK.name
        UserSettings(
            themeMode = runCatching { AppThemeMode.valueOf(themeName) }
                .getOrDefault(AppThemeMode.AMOLED_BLACK),
            fadeOutSeconds = prefs[Keys.FADE_OUT_SECONDS] ?: 30,
            isProUnlocked = prefs[Keys.IS_PRO_UNLOCKED] ?: false,
            rewardedUnlockExpiryMillis = prefs[Keys.REWARDED_EXPIRY_MS] ?: 0L
        )
    }

    suspend fun getSettings(): UserSettings = settingsFlow.first()

    suspend fun setThemeMode(mode: AppThemeMode) {
        context.quietLoopStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setFadeOutSeconds(seconds: Int) {
        context.quietLoopStore.edit { it[Keys.FADE_OUT_SECONDS] = seconds.coerceIn(10, 60) }
    }

    suspend fun setProUnlocked(unlocked: Boolean) {
        context.quietLoopStore.edit { it[Keys.IS_PRO_UNLOCKED] = unlocked }
    }

    suspend fun grant24HourRewardedUnlock() {
        val expiry = System.currentTimeMillis() + 24L * 60L * 60L * 1000L
        context.quietLoopStore.edit { it[Keys.REWARDED_EXPIRY_MS] = expiry }
    }

    val customPresetsFlow: Flow<List<SoundPreset>> = context.quietLoopStore.data.map { prefs ->
        parsePresets(prefs[Keys.CUSTOM_PRESETS_JSON])
    }

    suspend fun saveCustomPreset(name: String, tracks: Map<String, Float>) {
        if (name.isBlank() || tracks.isEmpty()) return
        context.quietLoopStore.edit { prefs ->
            val current = parsePresets(prefs[Keys.CUSTOM_PRESETS_JSON]).toMutableList()
            val newPreset = SoundPreset(
                id = "custom_${System.currentTimeMillis()}",
                name = name.trim(),
                description = "${tracks.size} sound(s) mixed",
                tracks = tracks.map { (id, vol) -> ActiveTrackState(id, vol) },
                isBuiltIn = false
            )
            current.add(0, newPreset)
            prefs[Keys.CUSTOM_PRESETS_JSON] = serializePresets(current)
        }
    }

    suspend fun deleteCustomPreset(presetId: String) {
        context.quietLoopStore.edit { prefs ->
            val filtered = parsePresets(prefs[Keys.CUSTOM_PRESETS_JSON])
                .filterNot { it.id == presetId }
            prefs[Keys.CUSTOM_PRESETS_JSON] = serializePresets(filtered)
        }
    }

    private fun parsePresets(raw: String?): List<SoundPreset> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    val tracksArr = obj.getJSONArray("tracks")
                    val tracks = buildList {
                        for (j in 0 until tracksArr.length()) {
                            val t = tracksArr.getJSONObject(j)
                            add(ActiveTrackState(t.getString("id"), t.getDouble("vol").toFloat()))
                        }
                    }
                    add(
                        SoundPreset(
                            id = obj.getString("id"),
                            name = obj.getString("name"),
                            description = obj.optString("description", ""),
                            tracks = tracks,
                            isBuiltIn = false
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun serializePresets(presets: List<SoundPreset>): String {
        val array = JSONArray()
        presets.forEach { preset ->
            val obj = JSONObject().apply {
                put("id", preset.id)
                put("name", preset.name)
                put("description", preset.description)
                val tracksArr = JSONArray()
                preset.tracks.forEach { t ->
                    tracksArr.put(JSONObject().apply {
                        put("id", t.soundId)
                        put("vol", t.volume.toDouble())
                    })
                }
                put("tracks", tracksArr)
            }
            array.put(obj)
        }
        return array.toString()
    }
}
