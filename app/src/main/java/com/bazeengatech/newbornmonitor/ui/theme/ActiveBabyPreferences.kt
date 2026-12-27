package com.bazeengatech.newbornmonitor.ui.theme

import android.content.Context
import androidx.core.content.edit

object ActiveBabyPreferences {
    private const val PREFS_NAME = "nursery_active_baby_prefs"
    private const val KEY_ACTIVE_BABY_ID = "active_baby_id"

    fun getActiveBabyId(context: Context): Int? {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return if (prefs.contains(KEY_ACTIVE_BABY_ID)) {
            prefs.getInt(KEY_ACTIVE_BABY_ID, -1).takeIf { it > 0 }
        } else {
            null
        }
    }

    fun setActiveBabyId(context: Context, babyId: Int) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit { putInt(KEY_ACTIVE_BABY_ID, babyId) }
    }

    fun clearActiveBabyId(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit { remove(KEY_ACTIVE_BABY_ID) }
    }
}
