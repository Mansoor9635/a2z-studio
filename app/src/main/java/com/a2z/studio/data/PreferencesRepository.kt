package com.a2z.studio.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.a2z.studio.model.OutputFormat
import com.a2z.studio.model.SmartPreset
import com.a2z.studio.model.ThemeMode
import com.a2z.studio.model.ToolId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "a2z_prefs")

data class UserPrefs(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = false,
    val stripExifDefault: Boolean = true,
    val maxParallelJobs: Int = 0, // 0 = Auto (thermal + RAM aware)
    val hapticsEnabled: Boolean = true,
    val reducedMotionOverride: Boolean = false,
    val showTechnicalDetails: Boolean = false, // Hidden by default for normal users
    val pinnedTools: List<ToolId> = DEFAULT_PINNED
) {
    companion object {
        val DEFAULT_PINNED = listOf(
            ToolId.VIDEO_COMPRESS,
            ToolId.IMAGE_CONVERT,
            ToolId.PDF_MERGE,
            ToolId.VIDEO_EXTRACT_AUDIO,
            ToolId.ARCHIVE_CREATE
        )
    }
}

class PreferencesRepository(private val context: Context) {
    private object Keys {
        val THEME = stringPreferencesKey("theme_mode")
        val DYNAMIC = booleanPreferencesKey("dynamic_color")
        val STRIP_EXIF = booleanPreferencesKey("strip_exif")
        val PARALLEL = intPreferencesKey("max_parallel")
        val HAPTICS = booleanPreferencesKey("haptics_enabled")
        val REDUCED_MOTION = booleanPreferencesKey("reduced_motion")
        val SHOW_TECH = booleanPreferencesKey("show_technical_details")
        val PINNED = stringSetPreferencesKey("pinned_tools")
        fun lastPreset(toolId: ToolId) = stringPreferencesKey("last_preset_${toolId.name}")
        fun lastFormat(toolId: ToolId) = stringPreferencesKey("last_format_${toolId.name}")
    }

    val prefs: Flow<UserPrefs> = context.dataStore.data.map { p ->
        val theme = runCatching { ThemeMode.valueOf(p[Keys.THEME] ?: ThemeMode.SYSTEM.name) }.getOrDefault(ThemeMode.SYSTEM)
        val pinnedNames = p[Keys.PINNED]
        val pinned = if (pinnedNames == null) UserPrefs.DEFAULT_PINNED
        else pinnedNames.mapNotNull { name -> runCatching { ToolId.valueOf(name) }.getOrNull() }
        UserPrefs(
            themeMode = theme,
            dynamicColor = p[Keys.DYNAMIC] ?: false,
            stripExifDefault = p[Keys.STRIP_EXIF] ?: true,
            maxParallelJobs = (p[Keys.PARALLEL] ?: 0).coerceIn(0, 2),
            hapticsEnabled = p[Keys.HAPTICS] ?: true,
            reducedMotionOverride = p[Keys.REDUCED_MOTION] ?: false,
            showTechnicalDetails = p[Keys.SHOW_TECH] ?: false,
            pinnedTools = pinned.ifEmpty { UserPrefs.DEFAULT_PINNED }
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[Keys.THEME] = mode.name }
    }

    suspend fun setDynamicColor(enabled: Boolean) {
        context.dataStore.edit { it[Keys.DYNAMIC] = enabled }
    }

    suspend fun setStripExif(enabled: Boolean) {
        context.dataStore.edit { it[Keys.STRIP_EXIF] = enabled }
    }

    suspend fun setMaxParallel(value: Int) {
        context.dataStore.edit { it[Keys.PARALLEL] = value.coerceIn(0, 2) }
    }

    suspend fun setHaptics(enabled: Boolean) {
        context.dataStore.edit { it[Keys.HAPTICS] = enabled }
    }

    suspend fun setReducedMotion(enabled: Boolean) {
        context.dataStore.edit { it[Keys.REDUCED_MOTION] = enabled }
    }

    suspend fun setShowTechnicalDetails(enabled: Boolean) {
        context.dataStore.edit { it[Keys.SHOW_TECH] = enabled }
    }

    suspend fun togglePin(toolId: ToolId) {
        context.dataStore.edit { p ->
            val current = (p[Keys.PINNED] ?: UserPrefs.DEFAULT_PINNED.map { it.name }.toSet()).toMutableSet()
            if (!current.remove(toolId.name)) current.add(toolId.name)
            p[Keys.PINNED] = current
        }
    }

    suspend fun rememberChoice(toolId: ToolId, preset: SmartPreset, format: OutputFormat) {
        context.dataStore.edit { p ->
            p[Keys.lastPreset(toolId)] = preset.name
            p[Keys.lastFormat(toolId)] = format.name
        }
    }

    fun observeLastChoice(toolId: ToolId): Flow<Pair<SmartPreset?, OutputFormat?>> =
        context.dataStore.data.map { p ->
            val pr = p[Keys.lastPreset(toolId)]?.let { runCatching { SmartPreset.valueOf(it) }.getOrNull() }
            val fm = p[Keys.lastFormat(toolId)]?.let { runCatching { OutputFormat.valueOf(it) }.getOrNull() }
            pr to fm
        }
}
