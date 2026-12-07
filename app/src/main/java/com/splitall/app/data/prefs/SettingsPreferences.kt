package com.splitall.app.data.prefs

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

enum class ThemeMode { SYSTEM, LIGHT, DARK }

class SettingsPreferences(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences("splitall_prefs", Context.MODE_PRIVATE)

    private val _themeMode = MutableStateFlow(readThemeMode())
    val themeMode: StateFlow<ThemeMode> = _themeMode

    private val _defaultCurrency = MutableStateFlow(readDefaultCurrency())
    val defaultCurrency: StateFlow<String> = _defaultCurrency

    fun setThemeMode(mode: ThemeMode) {
        prefs.edit().putString(KEY_THEME, mode.name).apply()
        _themeMode.value = mode
    }

    fun setDefaultCurrency(code: String) {
        prefs.edit().putString(KEY_CURRENCY, code).apply()
        _defaultCurrency.value = code
    }

    private fun readThemeMode(): ThemeMode =
        try {
            ThemeMode.valueOf(prefs.getString(KEY_THEME, null) ?: ThemeMode.SYSTEM.name)
        } catch (_: IllegalArgumentException) {
            ThemeMode.SYSTEM
        }

    private fun readDefaultCurrency(): String =
        prefs.getString(KEY_CURRENCY, null) ?: "EUR"

    companion object {
        private const val KEY_THEME = "theme_mode"
        private const val KEY_CURRENCY = "default_currency"
    }
}
