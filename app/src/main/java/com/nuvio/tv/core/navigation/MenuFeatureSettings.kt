package com.nuvio.tv.core.navigation

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class MenuFeatureState(
    val openOn: String = HOME,
    val enabled: List<String> = DEFAULT_PAGES,
    val order: List<String> = DEFAULT_PAGES
) {
    companion object {
        const val HOME = "home"
        const val SEARCH = "search"
        const val LIBRARY = "library"
        const val DISCOVER = "discover"
        const val DOWNLOADS = "downloads"

        val DEFAULT_PAGES = listOf(HOME, DISCOVER, SEARCH, LIBRARY, DOWNLOADS)
        val START_PAGES = listOf(HOME, SEARCH, LIBRARY, DISCOVER, DOWNLOADS)
    }

    fun normalized(): MenuFeatureState {
        val pages = DEFAULT_PAGES
        val nextEnabled = pages.filter { it in enabled }.ifEmpty { listOf(HOME) }
        val nextOrder = order.filter { it in pages }.distinct() + pages.filterNot { it in order }
        return copy(
            openOn = openOn.takeIf { it in nextEnabled } ?: HOME.takeIf { it in nextEnabled } ?: nextEnabled.first(),
            enabled = nextEnabled,
            order = nextOrder
        )
    }
}

object MenuFeatureSettings {
    private const val PREFS_NAME = "menu_features"
    private const val OPEN_ON = "open_on"
    private const val ENABLED = "enabled"
    private const val ORDER = "order"

    private val mutableState = MutableStateFlow(MenuFeatureState())
    private var observedPreferences: SharedPreferences? = null
    private val listener = SharedPreferences.OnSharedPreferenceChangeListener { preferences, _ ->
        mutableState.value = read(preferences)
    }

    fun observe(context: Context): StateFlow<MenuFeatureState> {
        val preferences = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        synchronized(this) {
            if (observedPreferences !== preferences) {
                observedPreferences?.unregisterOnSharedPreferenceChangeListener(listener)
                observedPreferences = preferences
                preferences.registerOnSharedPreferenceChangeListener(listener)
                mutableState.value = read(preferences)
            }
        }
        return mutableState.asStateFlow()
    }

    fun read(context: Context): MenuFeatureState =
        read(context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE))

    fun update(context: Context, transform: (MenuFeatureState) -> MenuFeatureState) {
        val preferences = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val next = transform(read(preferences)).normalized()
        check(
            preferences.edit()
                .putString(OPEN_ON, next.openOn)
                .putString(ENABLED, next.enabled.joinToString(","))
                .putString(ORDER, next.order.joinToString(","))
                .commit()
        ) { "Unable to save Menu & Features settings" }
        mutableState.value = next
    }

    private fun read(preferences: SharedPreferences): MenuFeatureState {
        fun list(key: String, fallback: List<String>): List<String> =
            preferences.getString(key, null)
                ?.split(',')
                ?.map(String::trim)
                ?.filter(String::isNotEmpty)
                ?: fallback

        return MenuFeatureState(
            openOn = preferences.getString(OPEN_ON, MenuFeatureState.HOME) ?: MenuFeatureState.HOME,
            enabled = list(ENABLED, MenuFeatureState.DEFAULT_PAGES),
            order = list(ORDER, MenuFeatureState.DEFAULT_PAGES)
        ).normalized()
    }
}
