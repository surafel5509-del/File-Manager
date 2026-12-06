package com.xfile.app.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Lightweight persisted settings (SharedPreferences backed, no extra deps). */
class AppPreferences(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences("xfile_prefs", Context.MODE_PRIVATE)

    private val _themeMode = MutableStateFlow(themeModeInit())
    val themeMode: StateFlow<ThemeMode> = _themeMode.asStateFlow()

    private val _dynamicColor = MutableStateFlow(prefs.getBoolean(KEY_DYNAMIC, true))
    val dynamicColor: StateFlow<Boolean> = _dynamicColor.asStateFlow()

    private val _viewMode = MutableStateFlow(viewModeInit())
    val viewMode: StateFlow<ViewMode> = _viewMode.asStateFlow()

    private val _sortMode = MutableStateFlow(sortModeInit())
    val sortMode: StateFlow<SortMode> = _sortMode.asStateFlow()

    private val _showHidden = MutableStateFlow(prefs.getBoolean(KEY_HIDDEN, false))
    val showHidden: StateFlow<Boolean> = _showHidden.asStateFlow()

    private val _favorites = MutableStateFlow(favoritesInit())
    val favorites: StateFlow<Set<String>> = _favorites.asStateFlow()

    private val _onboardingDone = MutableStateFlow(prefs.getBoolean(KEY_ONBOARDED, false))
    val onboardingDone: StateFlow<Boolean> = _onboardingDone.asStateFlow()

    private val _limitedMode = MutableStateFlow(prefs.getBoolean(KEY_LIMITED, false))
    val limitedMode: StateFlow<Boolean> = _limitedMode.asStateFlow()

    private val _groupByDate = MutableStateFlow(prefs.getBoolean(KEY_GROUP_DATE, false))
    val groupByDate: StateFlow<Boolean> = _groupByDate.asStateFlow()

    private val _vaultPinHash = MutableStateFlow(prefs.getString(KEY_VAULT_PIN, null))
    val vaultPinHash: StateFlow<String?> = _vaultPinHash.asStateFlow()

    private val _safFolders = MutableStateFlow(safFoldersInit())
    val safFolders: StateFlow<Set<String>> = _safFolders.asStateFlow()

    private fun safFoldersInit(): Set<String> =
        prefs.getStringSet(KEY_SAF_FOLDERS, emptySet())?.toSet() ?: emptySet()

    private fun themeModeInit(): ThemeMode =
        runCatching { ThemeMode.valueOf(prefs.getString(KEY_THEME, ThemeMode.SYSTEM.name)!!) }.getOrDefault(ThemeMode.SYSTEM)

    private fun viewModeInit(): ViewMode =
        runCatching { ViewMode.valueOf(prefs.getString(KEY_VIEW, ViewMode.LIST.name)!!) }.getOrDefault(ViewMode.LIST)

    private fun sortModeInit(): SortMode =
        runCatching { SortMode.valueOf(prefs.getString(KEY_SORT, SortMode.NAME_ASC.name)!!) }.getOrDefault(SortMode.NAME_ASC)

    private fun favoritesInit(): Set<String> =
        prefs.getStringSet(KEY_FAVORITES, emptySet())?.toSet() ?: emptySet()

    fun setThemeMode(mode: ThemeMode) {
        _themeMode.value = mode
        prefs.edit().putString(KEY_THEME, mode.name).apply()
    }

    fun setDynamicColor(enabled: Boolean) {
        _dynamicColor.value = enabled
        prefs.edit().putBoolean(KEY_DYNAMIC, enabled).apply()
    }

    fun setViewMode(mode: ViewMode) {
        _viewMode.value = mode
        prefs.edit().putString(KEY_VIEW, mode.name).apply()
    }

    fun setSortMode(mode: SortMode) {
        _sortMode.value = mode
        prefs.edit().putString(KEY_SORT, mode.name).apply()
    }

    fun setShowHidden(show: Boolean) {
        _showHidden.value = show
        prefs.edit().putBoolean(KEY_HIDDEN, show).apply()
    }

    fun toggleFavorite(path: String) {
        val current = _favorites.value.toMutableSet()
        if (path in current) current.remove(path) else current.add(path)
        _favorites.value = current
        prefs.edit().putStringSet(KEY_FAVORITES, current).apply()
    }

    fun setOnboardingDone(done: Boolean) {
        _onboardingDone.value = done
        prefs.edit().putBoolean(KEY_ONBOARDED, done).apply()
    }

    fun setLimitedMode(limited: Boolean) {
        _limitedMode.value = limited
        prefs.edit().putBoolean(KEY_LIMITED, limited).apply()
    }

    fun clearFavorites() {
        _favorites.value = emptySet()
        prefs.edit().remove(KEY_FAVORITES).apply()
    }

    fun setGroupByDate(enabled: Boolean) {
        _groupByDate.value = enabled
        prefs.edit().putBoolean(KEY_GROUP_DATE, enabled).apply()
    }

    fun setVaultPinHash(hash: String?) {
        _vaultPinHash.value = hash
        if (hash == null) {
            prefs.edit().remove(KEY_VAULT_PIN).apply()
        } else {
            prefs.edit().putString(KEY_VAULT_PIN, hash).apply()
        }
    }

    fun addSafFolder(path: String) {
        val current = _safFolders.value.toMutableSet()
        current.add(path)
        _safFolders.value = current
        prefs.edit().putStringSet(KEY_SAF_FOLDERS, current).apply()
    }

    fun removeSafFolder(path: String) {
        val current = _safFolders.value.toMutableSet()
        current.remove(path)
        _safFolders.value = current
        prefs.edit().putStringSet(KEY_SAF_FOLDERS, current).apply()
    }

    companion object {
        private const val KEY_THEME = "theme_mode"
        private const val KEY_DYNAMIC = "dynamic_color"
        private const val KEY_VIEW = "view_mode"
        private const val KEY_SORT = "sort_mode"
        private const val KEY_HIDDEN = "show_hidden"
        private const val KEY_FAVORITES = "favorites"
        private const val KEY_ONBOARDED = "onboarding_done"
        private const val KEY_LIMITED = "limited_mode"
        private const val KEY_GROUP_DATE = "group_by_date"
        private const val KEY_VAULT_PIN = "vault_pin_hash"
        private const val KEY_SAF_FOLDERS = "saf_folders"
    }
}
