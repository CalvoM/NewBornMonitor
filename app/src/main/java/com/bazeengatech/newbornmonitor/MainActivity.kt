package com.bazeengatech.newbornmonitor

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.lifecycleScope
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.bazeengatech.newbornmonitor.ui.theme.NewbornMonitorTheme
import com.bazeengatech.newbornmonitor.ui.theme.ThemePreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    private var pendingDeepLink by mutableStateOf<AppDeepLink?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleCloudAuthIntent(intent)
        pendingDeepLink = parseDeepLink(intent)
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
                    },
                    pendingDeepLink = pendingDeepLink,
                    onConsumeDeepLink = { pendingDeepLink = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleCloudAuthIntent(intent)
        parseDeepLink(intent)?.let { pendingDeepLink = it }
    }

    private fun handleCloudAuthIntent(intent: Intent?) {
        val uri = intent?.data ?: return
        if (uri.scheme != "newbornmonitor" || uri.host != "auth" || uri.path != "/callback") return
        val code = uri.getQueryParameter("code") ?: return
        lifecycleScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    val settings = CloudSyncPreferences.get(this@MainActivity)
                    CloudSyncApi(settings.apiBaseUrl).exchange(code)
                }
            }.onSuccess { session ->
                CloudSyncPreferences.saveSession(this@MainActivity, session.email, session.accessToken)
                BackendSyncScheduler.enqueue(this@MainActivity)
            }
        }
    }

    private fun parseDeepLink(intent: Intent?): AppDeepLink? {
        if (intent == null) return null
        val feedingBabyId = intent.getIntExtra(StopWatchService.EXTRA_OPEN_FEEDING_BABY_ID, -1)
        if (feedingBabyId > 0) return AppDeepLink.FeedingTimer(feedingBabyId)

        val sleepingBabyId = intent.getIntExtra(StopWatchService.EXTRA_OPEN_SLEEPING_BABY_ID, -1)
        if (sleepingBabyId > 0) return AppDeepLink.SleepingTimer(sleepingBabyId)

        val diaperBabyId = intent.getIntExtra(DiaperChangeWidgetProvider.EXTRA_OPEN_DIAPER_BABY_ID, -1)
        if (diaperBabyId > 0) {
            val editRecordId = intent.getIntExtra(DiaperChangeWidgetProvider.EXTRA_EDIT_DIAPER_RECORD_ID, -1)
            return AppDeepLink.Diaper(babyId = diaperBabyId, editRecordId = editRecordId)
        }
        return null
    }
}
