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
    val defaultPreset: SmartPreset = SmartPreset.BALANCED,
    val maxParallelJobs: Int = 0, // 0 = Auto (thermal + RAM aware)
    val hapticsEnabled: Boolean = true,
    val reducedMotionOverride: Boolean = false,
    val showTechnicalDetails: Boolean = false, // Hidden by default for normal users
    val pinnedTools: List<ToolId> = DEFAULT_PINNED,
    val hasCustomPins: Boolean = false,
    val recentSearches: List<String> = emptyList()
) {
    companion object {
        val DEFAULT_PINNED = listOf(
            ToolId.IMAGE_COMPRESS,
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
        val DEFAULT_PRESET = stringPreferencesKey("default_preset")
        val PARALLEL = intPreferencesKey("max_parallel")
        val HAPTICS = booleanPreferencesKey("haptics_enabled")
        val REDUCED_MOTION = booleanPreferencesKey("reduced_motion")
        val SHOW_TECH = booleanPreferencesKey("show_technical_details")
        val PINNED_ORDERED = stringPreferencesKey("pinned_tools_ordered")
        val HAS_CUSTOM_PINS = booleanPreferencesKey("has_custom_pins")
        val RECENT_SEARCHES = stringPreferencesKey("recent_searches_v1")
        val PINNED = stringSetPreferencesKey("pinned_tools") // legacy fallback only
        fun lastPreset(toolId: ToolId) = stringPreferencesKey("last_preset_${toolId.name}")
        fun lastFormat(toolId: ToolId) = stringPreferencesKey("last_format_${toolId.name}")
    }

    private fun parseOrderedPins(orderedRaw: String?, legacySet: Set<String>?): List<ToolId> {
        val parsed = if (!orderedRaw.isNullOrBlank()) {
            orderedRaw.split(',').mapNotNull { runCatching { ToolId.valueOf(it.trim()) }.getOrNull() }
        } else if (legacySet != null) {
            legacySet.mapNotNull { runCatching { ToolId.valueOf(it) }.getOrNull() }
        } else {
            emptyList()
        }
        val result = parsed.distinct().toMutableList()
        UserPrefs.DEFAULT_PINNED.forEach { fallback ->
            if (result.size < 5 && fallback !in result) result.add(fallback)
        }
        return result.take(5)
    }

    private fun parseRecentSearches(raw: String?): List<String> =
        if (raw.isNullOrBlank()) emptyList()
        else raw.split('\n').map { it.trim() }.filter { it.isNotEmpty() }.distinct().take(6)

    val prefs: Flow<UserPrefs> = context.dataStore.data.map { p ->
        val theme = runCatching { ThemeMode.valueOf(p[Keys.THEME] ?: ThemeMode.SYSTEM.name) }.getOrDefault(ThemeMode.SYSTEM)
        val defPreset = runCatching { SmartPreset.valueOf(p[Keys.DEFAULT_PRESET] ?: SmartPreset.BALANCED.name) }
            .getOrDefault(SmartPreset.BALANCED)
            .takeIf { it != SmartPreset.TARGET_SIZE } ?: SmartPreset.BALANCED
        UserPrefs(
            themeMode = theme,
            dynamicColor = p[Keys.DYNAMIC] ?: false,
            stripExifDefault = p[Keys.STRIP_EXIF] ?: true,
            defaultPreset = defPreset,
            maxParallelJobs = (p[Keys.PARALLEL] ?: 0).coerceIn(0, 2),
            hapticsEnabled = p[Keys.HAPTICS] ?: true,
            reducedMotionOverride = p[Keys.REDUCED_MOTION] ?: false,
            showTechnicalDetails = p[Keys.SHOW_TECH] ?: false,
            pinnedTools = parseOrderedPins(p[Keys.PINNED_ORDERED], p[Keys.PINNED]),
            hasCustomPins = p[Keys.HAS_CUSTOM_PINS] ?: (!p[Keys.PINNED_ORDERED].isNullOrBlank()),
            recentSearches = parseRecentSearches(p[Keys.RECENT_SEARCHES])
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

    suspend fun setPinnedSlot(slotIndex: Int, toolId: ToolId) {
        context.dataStore.edit { p ->
            val list = parseOrderedPins(p[Keys.PINNED_ORDERED], p[Keys.PINNED]).toMutableList()
            val idx = slotIndex.coerceIn(0, 4)
            val existingIdx = list.indexOf(toolId)
            if (existingIdx >= 0 && existingIdx != idx) {
                // Swap slots so users never end up with duplicate tiles!
                list[existingIdx] = list[idx]
            }
            list[idx] = toolId
            p[Keys.PINNED_ORDERED] = list.joinToString(",") { it.name }
            p[Keys.HAS_CUSTOM_PINS] = true
        }
    }

    suspend fun swapPinnedSlots(a: Int, b: Int) {
        context.dataStore.edit { p ->
            val list = parseOrderedPins(p[Keys.PINNED_ORDERED], p[Keys.PINNED]).toMutableList()
            if (a in list.indices && b in list.indices && a != b) {
                val tmp = list[a]
                list[a] = list[b]
                list[b] = tmp
                p[Keys.PINNED_ORDERED] = list.joinToString(",") { it.name }
                p[Keys.HAS_CUSTOM_PINS] = true
            }
        }
    }

    suspend fun resetPinnedTools() {
        context.dataStore.edit { p ->
            p[Keys.PINNED_ORDERED] = UserPrefs.DEFAULT_PINNED.joinToString(",") { it.name }
            p[Keys.HAS_CUSTOM_PINS] = false
        }
    }

    suspend fun togglePin(toolId: ToolId) {
        context.dataStore.edit { p ->
            val list = parseOrderedPins(p[Keys.PINNED_ORDERED], p[Keys.PINNED]).toMutableList()
            val existingIdx = list.indexOf(toolId)
            if (existingIdx >= 0) {
                val replacement = UserPrefs.DEFAULT_PINNED.firstOrNull { it !in list }
                    ?: ToolId.entries.first { it !in list }
                list[existingIdx] = replacement
            } else {
                list[list.lastIndex] = toolId
            }
            p[Keys.PINNED_ORDERED] = list.joinToString(",") { it.name }
            p[Keys.HAS_CUSTOM_PINS] = true
        }
    }

    suspend fun recordSearch(query: String) {
        val clean = query.trim().replace('\n', ' ')
        if (clean.length < 2) return
        context.dataStore.edit { p ->
            val existing = parseRecentSearches(p[Keys.RECENT_SEARCHES])
                .filterNot { it.equals(clean, ignoreCase = true) }
            p[Keys.RECENT_SEARCHES] = (listOf(clean) + existing).take(6).joinToString("\n")
        }
    }

    suspend fun clearRecentSearches() {
        context.dataStore.edit { p -> p.remove(Keys.RECENT_SEARCHES) }
    }

    suspend fun setDefaultPreset(preset: SmartPreset) {
        val safe = if (preset == SmartPreset.TARGET_SIZE) SmartPreset.BALANCED else preset
        context.dataStore.edit { it[Keys.DEFAULT_PRESET] = safe.name }
    }

    suspend fun resetAllPreferences() {
        context.dataStore.edit { it.clear() }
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
