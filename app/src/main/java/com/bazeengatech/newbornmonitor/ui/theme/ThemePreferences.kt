package com.bazeengatech.newbornmonitor.ui.theme

import android.content.Context
import androidx.core.content.edit

object ThemePreferences {
    private const val PREFS_NAME = "nursery_theme_prefs"
    private const val KEY_NIGHT_MODE_OVERRIDE = "night_mode_override"

    /** Returns null to follow system, true for 3 AM Night Mode, false for Day Nursery. */
    fun getNightModeOverride(context: Context): Boolean? {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return if (prefs.contains(KEY_NIGHT_MODE_OVERRIDE)) {
            prefs.getBoolean(KEY_NIGHT_MODE_OVERRIDE, false)
        } else {
            null
        }
    }

    fun setNightModeOverride(context: Context, isDark: Boolean) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit { putBoolean(KEY_NIGHT_MODE_OVERRIDE, isDark) }
    }
}
