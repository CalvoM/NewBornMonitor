package com.bazeengatech.newbornmonitor

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.bazeengatech.newbornmonitor.ui.theme.NewbornMonitorTheme
import com.bazeengatech.newbornmonitor.ui.theme.ThemePreferences

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val systemDark = isSystemInDarkTheme()
            var nightModeOverride by remember {
                mutableStateOf(ThemePreferences.getNightModeOverride(this))
            }
            val isDarkTheme = nightModeOverride ?: systemDark

            NewbornMonitorTheme(darkTheme = isDarkTheme) {
                NewBornMonitorApp(
                    isDarkTheme = isDarkTheme,
                    onToggleNightMode = {
                        val next = !isDarkTheme
                        nightModeOverride = next
                        ThemePreferences.setNightModeOverride(this, next)
                    }
                )
            }
        }
    }
}
