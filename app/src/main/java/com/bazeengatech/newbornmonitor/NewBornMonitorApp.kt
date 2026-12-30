package com.bazeengatech.newbornmonitor

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.rememberNavController
import com.bazeengatech.newbornmonitor.ui.components.NurseryTopAppBar
import com.bazeengatech.newbornmonitor.ui.theme.ActiveBabyPreferences
import com.mikepenz.markdown.m3.Markdown
import com.pouyaheydari.appupdater.compose.ui.AndroidAppUpdater
import com.pouyaheydari.appupdater.compose.ui.models.UpdaterDialogData
import com.pouyaheydari.appupdater.core.model.Theme
import com.pouyaheydari.appupdater.directdownload.data.DirectDownloadListItem

interface ScreenOptions {
    val appBarTitle: Int
}

@Composable
fun NewBornMonitorAppBar(
    modifier: Modifier = Modifier,
    title: String = "",
    navigateBack: () -> Unit = {}
) {
    NurseryTopAppBar(
        title = title,
        modifier = modifier,
        onNavigateBack = navigateBack
    )
}

sealed class AppDeepLink {
    data class Diaper(val babyId: Int, val editRecordId: Int = -1) : AppDeepLink()
    data class FeedingTimer(val babyId: Int) : AppDeepLink()
    data class SleepingTimer(val babyId: Int) : AppDeepLink()
}

@Composable
fun NewBornMonitorApp(
    isDarkTheme: Boolean = false,
    onToggleNightMode: () -> Unit = {},
    pendingDeepLink: AppDeepLink? = null,
    onConsumeDeepLink: () -> Unit = {},
    availableUpdate: AvailableAppUpdate? = null,
    onDismissUpdate: () -> Unit = {}
) {
    val context = LocalContext.current
    val viewModel: WelcomeScreenViewModel = viewModel(factory = AppViewModelProvider.Factory)
    val babiesUIState by viewModel.babiesUIState.collectAsState()
    val navController = rememberNavController()
    var hasResolvedInitialRoute by rememberSaveable { mutableStateOf(false) }
    var showUpdaterDownloadDialog by remember(availableUpdate?.versionCode) {
        mutableStateOf(false)
    }
    val requestNotificationPermission = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        showUpdaterDownloadDialog = true
    }

    LaunchedEffect(babiesUIState.isLoaded) {
        if (babiesUIState.isLoaded && !hasResolvedInitialRoute) {
            val savedId = ActiveBabyPreferences.getActiveBabyId(context)
            val initialBaby = resolveActiveBaby(babiesUIState.babies, savedId)
            if (initialBaby != null) {
                ActiveBabyPreferences.setActiveBabyId(context, initialBaby.id)
                DiaperChangeWidgetProvider.requestUpdate(context)
                TimerWidgetHelper.requestAllTimerWidgetsUpdate(context)
                navController.navigate(HomeScreenRoute(initialBaby.id)) {
                    popUpTo(navController.graph.id) { inclusive = true }
                }
            }
            hasResolvedInitialRoute = true
        }
    }

    LaunchedEffect(babiesUIState.isLoaded, hasResolvedInitialRoute, pendingDeepLink) {
        if (babiesUIState.isLoaded && hasResolvedInitialRoute && pendingDeepLink != null) {
            val requestedBabyId = when (pendingDeepLink) {
                is AppDeepLink.Diaper -> pendingDeepLink.babyId
                is AppDeepLink.FeedingTimer -> pendingDeepLink.babyId
                is AppDeepLink.SleepingTimer -> pendingDeepLink.babyId
            }
            val targetBaby = resolveActiveBaby(babiesUIState.babies, requestedBabyId)
            if (targetBaby != null) {
                ActiveBabyPreferences.setActiveBabyId(context, targetBaby.id)
                DiaperChangeWidgetProvider.requestUpdate(context)
                TimerWidgetHelper.requestAllTimerWidgetsUpdate(context)
                navController.navigate(HomeScreenRoute(targetBaby.id)) {
                    popUpTo(navController.graph.id) { inclusive = true }
                }
                when (pendingDeepLink) {
                    is AppDeepLink.Diaper -> navController.navigate(
                        DiaperChangeScreenRoute(
                            babyID = targetBaby.id,
                            editRecordId = pendingDeepLink.editRecordId
                        )
                    )
                    is AppDeepLink.FeedingTimer -> navController.navigate(
                        FeedRecordingScreenRoute(targetBaby.id)
                    )
                    is AppDeepLink.SleepingTimer -> navController.navigate(
                        SleepingRecordScreenRoute(targetBaby.id)
                    )
                }
            }
            onConsumeDeepLink()
        }
    }

    if (!babiesUIState.isLoaded && !hasResolvedInitialRoute) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
        }
    } else {
        NewBornNavHost(
            modifier = Modifier,
            navHostController = navController,
            isDarkTheme = isDarkTheme,
            onToggleNightMode = onToggleNightMode,
            onSwitchBaby = { babyId ->
                ActiveBabyPreferences.setActiveBabyId(context, babyId)
                DiaperChangeWidgetProvider.requestUpdate(context)
                TimerWidgetHelper.requestAllTimerWidgetsUpdate(context)
                navController.navigate(HomeScreenRoute(babyId)) {
                    popUpTo(navController.graph.id) { inclusive = true }
                }
            },
            onAllBabiesDeleted = {
                ActiveBabyPreferences.clearActiveBabyId(context)
                DiaperChangeWidgetProvider.requestUpdate(context)
                TimerWidgetHelper.requestAllTimerWidgetsUpdate(context)
                navController.navigate(WelcomeScreenRoute) {
                    popUpTo(navController.graph.id) { inclusive = true }
                }
            }
        )
    }

    availableUpdate?.let { update ->
        if (showUpdaterDownloadDialog) {
            AndroidAppUpdater(
                dialogData = UpdaterDialogData(
                    dialogTitle = "Download update",
                    dialogDescription = "Version ${update.versionName} is ready to install.",
                    directDownloadList = listOf(
                        DirectDownloadListItem(
                            title = "Download update",
                            url = update.apkUrl
                        )
                    ),
                    onDismissRequested = onDismissUpdate,
                    theme = Theme.SYSTEM_DEFAULT
                )
            )
        } else {
            AlertDialog(
                onDismissRequest = onDismissUpdate,
                title = { Text("New version available") },
                text = {
                    val notes = update.releaseNotes?.trim()
                    Markdown(
                        buildString {
                            append("**Version ${update.versionName} is available.**")
                            if (!notes.isNullOrBlank()) {
                                append("\n\n")
                                append(notes)
                            }
                        },
                        modifier = Modifier
                            .heightIn(max = 420.dp)
                            .verticalScroll(rememberScrollState())
                    )
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.POST_NOTIFICATIONS
                                ) != PackageManager.PERMISSION_GRANTED
                            ) {
                                requestNotificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                showUpdaterDownloadDialog = true
                            }
                        }
                    ) {
                        Text("Update now")
                    }
                },
                dismissButton = {
                    TextButton(onClick = onDismissUpdate) {
                        Text("Later")
                    }
                }
            )
        }
    }
}
