package com.bazeengatech.newbornmonitor

import android.content.Intent
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.lifecycleScope
import com.bazeengatech.newbornmonitor.ui.theme.NewbornMonitorTheme
import com.bazeengatech.newbornmonitor.ui.theme.ThemePreferences
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    private var pendingDeepLink by mutableStateOf<AppDeepLink?>(null)
    private var availableUpdate by mutableStateOf<AvailableAppUpdate?>(null)
    private var dismissedUpdateVersionCode: Int? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        dismissedUpdateVersionCode = savedInstanceState?.getInt(KEY_DISMISSED_UPDATE_VERSION)?.takeIf { it > 0 }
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
                    onConsumeDeepLink = { pendingDeepLink = null },
                    availableUpdate = availableUpdate,
                    onDismissUpdate = {
                        dismissedUpdateVersionCode = availableUpdate?.versionCode
                        availableUpdate = null
                    }
                )
            }
        }
        checkForUpdates()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        dismissedUpdateVersionCode?.let { outState.putInt(KEY_DISMISSED_UPDATE_VERSION, it) }
        super.onSaveInstanceState(outState)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleCloudAuthIntent(intent)
        parseDeepLink(intent)?.let { pendingDeepLink = it }
    }

    private fun checkForUpdates() {
        if (BuildConfig.DEBUG) return

        lifecycleScope.launch {
            try {
                val release = withContext(Dispatchers.IO) {
                    GitHubReleaseChecker.fetchLatestRelease()
                }
                if (
                    release != null &&
                    release.versionCode > BuildConfig.VERSION_CODE &&
                    release.versionCode != dismissedUpdateVersionCode
                ) {
                    availableUpdate = release
                }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (failure: Exception) {
                Log.w(TAG, "Unable to check for a GitHub app update", failure)
            }
        }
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

    private companion object {
        const val TAG = "MainActivity"
        const val KEY_DISMISSED_UPDATE_VERSION = "dismissed_update_version"
    }
}
