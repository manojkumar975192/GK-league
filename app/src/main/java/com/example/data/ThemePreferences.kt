package com.example.data

import android.content.Context
import android.os.Build
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private val Context.themeDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "gk_league_theme_prefs"
)

enum class ThemeMode(
    val storageKey: String,
    val labelTa: String,
    val labelEn: String
) {
    SYSTEM(storageKey = "system", labelTa = "கணினி", labelEn = "System"),
    LIGHT(storageKey = "light", labelTa = "ஒளி", labelEn = "Light"),
    DARK(storageKey = "dark", labelTa = "இருள்", labelEn = "Dark");

    companion object {
        fun fromKey(key: String?): ThemeMode {
            return entries.firstOrNull { it.storageKey == key } ?: LIGHT
        }
    }
}

enum class AppColorPalette(
    val storageKey: String,
    val titleTa: String,
    val titleEn: String,
    val subtitleTa: String
) {
    INDIGO_LAVENDER(
        storageKey = "indigo_lavender",
        titleTa = "இண்டிகோ லாவெண்டர்",
        titleEn = "Indigo Lavender",
        subtitleTa = "இயல்புநிலை • ஆழமான நீலம் & புதினா"
    ),
    EMERALD_SCHOLAR(
        storageKey = "emerald_scholar",
        titleTa = "மரகதப் படிப்பு",
        titleEn = "Emerald Scholar",
        subtitleTa = "பசுமை அமைதி & தங்க ஒளி"
    ),
    ROYAL_SAFFRON(
        storageKey = "royal_saffron",
        titleTa = "அரச குங்குமம்",
        titleEn = "Royal Saffron",
        subtitleTa = "ஆற்றல் மிகுந்த ஆரஞ்சு & மரூன்"
    ),
    OCEANIC_TEAL(
        storageKey = "oceanic_teal",
        titleTa = "ஆழ்கடல் நீலம்",
        titleEn = "Oceanic Teal",
        subtitleTa = "குளிர்ச்சியான டீல் & பவள நிறம்"
    ),
    BERRY_VIOLET(
        storageKey = "berry_violet",
        titleTa = "பெர்ரி ஊதா",
        titleEn = "Berry Violet",
        subtitleTa = "நவீன ஊதா & ரோஸ் கோல்ட்"
    );

    companion object {
        fun fromKey(key: String?): AppColorPalette {
            return entries.firstOrNull { it.storageKey == key } ?: INDIGO_LAVENDER
        }
    }
}

data class AppThemeSettings(
    val themeMode: ThemeMode = ThemeMode.LIGHT,
    val palette: AppColorPalette = AppColorPalette.INDIGO_LAVENDER,
    val useDynamicColor: Boolean = false
) {
    val isDefault: Boolean
        get() = themeMode == ThemeMode.LIGHT &&
            palette == AppColorPalette.INDIGO_LAVENDER &&
            !useDynamicColor

    companion object {
        fun supportsDynamicColor(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    }
}

class ThemePreferencesRepository(context: Context) {
    private val appContext = context.applicationContext
    private val dataStore = appContext.themeDataStore

    // Fast synchronous mirror used strictly to seed the initial StateFlow value on frame 0
    // so there is zero light/dark flash on cold startup while DataStore remains the source of truth.
    private val quickBootPrefs = appContext.getSharedPreferences(
        "gk_league_theme_boot_cache",
        Context.MODE_PRIVATE
    )

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val COLOR_PALETTE = stringPreferencesKey("color_palette")
        val USE_DYNAMIC_COLOR = booleanPreferencesKey("use_dynamic_color")
    }

    fun readInitialSnapshot(): AppThemeSettings {
        return AppThemeSettings(
            themeMode = ThemeMode.fromKey(quickBootPrefs.getString(KEY_MODE, null)),
            palette = AppColorPalette.fromKey(quickBootPrefs.getString(KEY_PALETTE, null)),
            useDynamicColor = quickBootPrefs.getBoolean(KEY_DYNAMIC, false) &&
                AppThemeSettings.supportsDynamicColor()
        )
    }

    val themeSettingsFlow: Flow<AppThemeSettings> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            val mode = ThemeMode.fromKey(prefs[Keys.THEME_MODE])
            val palette = AppColorPalette.fromKey(prefs[Keys.COLOR_PALETTE])
            val dynamic = (prefs[Keys.USE_DYNAMIC_COLOR] ?: false) &&
                AppThemeSettings.supportsDynamicColor()
            AppThemeSettings(
                themeMode = mode,
                palette = palette,
                useDynamicColor = dynamic
            )
        }

    suspend fun setThemeMode(mode: ThemeMode) {
        quickBootPrefs.edit().putString(KEY_MODE, mode.storageKey).apply()
        dataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = mode.storageKey
        }
    }

    suspend fun setPalette(palette: AppColorPalette) {
        quickBootPrefs.edit()
            .putString(KEY_PALETTE, palette.storageKey)
            .putBoolean(KEY_DYNAMIC, false)
            .apply()
        dataStore.edit { prefs ->
            prefs[Keys.COLOR_PALETTE] = palette.storageKey
            prefs[Keys.USE_DYNAMIC_COLOR] = false
        }
    }

    suspend fun setDynamicColorEnabled(enabled: Boolean) {
        val effective = enabled && AppThemeSettings.supportsDynamicColor()
        quickBootPrefs.edit().putBoolean(KEY_DYNAMIC, effective).apply()
        dataStore.edit { prefs ->
            prefs[Keys.USE_DYNAMIC_COLOR] = effective
        }
    }

    suspend fun resetToDefault() {
        quickBootPrefs.edit()
            .putString(KEY_MODE, ThemeMode.LIGHT.storageKey)
            .putString(KEY_PALETTE, AppColorPalette.INDIGO_LAVENDER.storageKey)
            .putBoolean(KEY_DYNAMIC, false)
            .apply()
        dataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = ThemeMode.LIGHT.storageKey
            prefs[Keys.COLOR_PALETTE] = AppColorPalette.INDIGO_LAVENDER.storageKey
            prefs[Keys.USE_DYNAMIC_COLOR] = false
        }
    }

    companion object {
        private const val KEY_MODE = "theme_mode"
        private const val KEY_PALETTE = "color_palette"
        private const val KEY_DYNAMIC = "use_dynamic_color"
    }
}

class ThemePreferencesViewModel(
    private val repository: ThemePreferencesRepository
) : ViewModel() {

    val themeSettings: StateFlow<AppThemeSettings> = repository.themeSettingsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = repository.readInitialSnapshot()
    )

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            repository.setThemeMode(mode)
        }
    }

    fun setPalette(palette: AppColorPalette) {
        viewModelScope.launch {
            repository.setPalette(palette)
        }
    }

    fun setDynamicColorEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.setDynamicColorEnabled(enabled)
        }
    }

    fun resetToDefault() {
        viewModelScope.launch {
            repository.resetToDefault()
        }
    }

    class Factory(private val context: Context) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ThemePreferencesViewModel(ThemePreferencesRepository(context.applicationContext)) as T
        }
    }
}
