package com.bazeengatech.newbornmonitor

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BabyChangingStation
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.bazeengatech.newbornmonitor.ui.components.NurseryCard
import com.bazeengatech.newbornmonitor.ui.components.NurseryEmptyState
import com.bazeengatech.newbornmonitor.ui.components.NurserySectionHeader
import com.bazeengatech.newbornmonitor.ui.components.NurseryTopAppBar
import com.bazeengatech.newbornmonitor.ui.theme.NewbornMonitorTheme
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import java.time.LocalDate
import java.time.LocalDateTime

@Serializable
data class DiaperChangeScreenRoute(val babyID: Int, val editRecordId: Int = -1)

object DiaperChangeScreenOptions : ScreenOptions {
    override val appBarTitle: Int
        get() = R.string.diaper_screen_title
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiaperChangeScreen(
    modifier: Modifier = Modifier,
    editRecordId: Int = -1,
    navigateBack: () -> Unit = {},
    viewModel: DiaperChangeScreenViewModel = viewModel(factory = AppViewModelProvider.Factory)
) {
    val allRecords by viewModel.allRecords.collectAsState()
    val groupedRecords by viewModel.groupedRecords.collectAsState()
    val latestRecord by viewModel.latestRecord.collectAsState()
    val todayCount by viewModel.todayCount.collectAsState()

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var pendingNoteInput by rememberSaveable { mutableStateOf("") }
    var editingRecord by remember { mutableStateOf<DiaperChangeRecord?>(null) }
    var handledDeepLinkEdit by rememberSaveable(editRecordId) { mutableStateOf(false) }

    val loggedTemplate = stringResource(R.string.diaper_logged_snackbar)
    val addNoteLabel = stringResource(R.string.diaper_add_note_action)

    LaunchedEffect(editRecordId, allRecords) {
        if (editRecordId > 0 && !handledDeepLinkEdit) {
            val match = allRecords.firstOrNull { it.id == editRecordId }
            if (match != null) {
                editingRecord = match
                handledDeepLinkEdit = true
            }
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            NurseryTopAppBar(
                title = stringResource(DiaperChangeScreenOptions.appBarTitle),
                onNavigateBack = navigateBack
            )
        }
    ) { innerPadding ->
        DiaperChangeScreenContent(
            modifier = modifier.padding(innerPadding),
            groupedRecords = groupedRecords,
            latestRecord = latestRecord,
            todayCount = todayCount,
            noteInput = pendingNoteInput,
            onNoteInputChange = { pendingNoteInput = it },
            onLogNow = {
                val noteSnapshot = pendingNoteInput
                pendingNoteInput = ""
                viewModel.logDiaperChangeNow(notes = noteSnapshot) { saved ->
                    scope.launch {
                        val result = snackbarHostState.showSnackbar(
                            message = String.format(loggedTemplate, formatClockTime(saved.recordedAt)),
                            actionLabel = addNoteLabel,
                            duration = SnackbarDuration.Short
                        )
                        if (result == SnackbarResult.ActionPerformed) {
                            editingRecord = saved
                        }
                    }
                }
            },
            onRecordClick = { record -> editingRecord = record }
        )
    }

    editingRecord?.let { target ->
        EditDiaperNoteSheet(
            record = target,
            onDismiss = { editingRecord = null },
            onSave = { newNotes ->
                viewModel.updateNotes(target, newNotes)
                editingRecord = null
            },
            onDelete = {
                viewModel.deleteRecord(target)
                editingRecord = null
            }
        )
    }
}

@Composable
fun DiaperChangeScreenContent(
    modifier: Modifier = Modifier,
    groupedRecords: Map<LocalDate, List<DiaperChangeRecord>>,
    latestRecord: DiaperChangeRecord? = null,
    todayCount: Int = 0,
    noteInput: String = "",
    onNoteInputChange: (String) -> Unit = {},
    onLogNow: () -> Unit = {},
    onRecordClick: (DiaperChangeRecord) -> Unit = {}
) {
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .navigationBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(key = "quick_log_card") {
            DiaperQuickLogCard(
                latestRecord = latestRecord,
                todayCount = todayCount,
                noteInput = noteInput,
                onNoteInputChange = onNoteInputChange,
                onLogNow = onLogNow
            )
        }

        if (groupedRecords.isEmpty()) {
            item(key = "empty_state") {
                Spacer(modifier = Modifier.height(12.dp))
                NurseryEmptyState(
                    title = stringResource(R.string.diaper_no_changes_yet),
                    subtitle = stringResource(R.string.diaper_no_changes_subtitle),
                    icon = Icons.Default.BabyChangingStation,
                    iconTint = MaterialTheme.colorScheme.onSecondaryContainer,
                    iconContainerColor = MaterialTheme.colorScheme.secondaryContainer
                )
            }
        } else {
            groupedRecords.forEach { (date, dayRecords) ->
                item(key = "header_$date") {
                    NurserySectionHeader(
                        title = formatRelativeDate(date),
                        summary = "${dayRecords.size}",
                        accentColor = MaterialTheme.colorScheme.secondary
                    )
                }
                items(dayRecords, key = { it.id }) { record ->
                    DiaperChangeRecordCard(
                        record = record,
                        onClick = { onRecordClick(record) }
                    )
                }
            }
        }
    }
}

@Composable
private fun DiaperQuickLogCard(
    latestRecord: DiaperChangeRecord?,
    todayCount: Int,
    noteInput: String,
    onNoteInputChange: (String) -> Unit,
    onLogNow: () -> Unit
) {
    NurseryCard(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f),
        borderColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.25f)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.BabyChangingStation,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(26.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (latestRecord != null) {
                            stringResource(
                                R.string.diaper_last_summary,
                                formatTimeAgo(latestRecord.recordedAt),
                                formatClockTime(latestRecord.recordedAt)
                            )
                        } else {
                            stringResource(R.string.diaper_quick_card_title)
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                    Text(
                        text = stringResource(R.string.home_diapers_count_today, todayCount),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f)
                    )
                }
            }

            Button(
                onClick = onLogNow,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(60.dp),
                shape = MaterialTheme.shapes.medium,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.secondary,
                    contentColor = MaterialTheme.colorScheme.onSecondary
                )
            ) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.diaper_changed_now_button),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            OutlinedTextField(
                value = noteInput,
                onValueChange = onNoteInputChange,
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.diaper_notes_label)) },
                placeholder = { Text(stringResource(R.string.diaper_notes_placeholder)) },
                singleLine = false,
                minLines = 1,
                maxLines = 3,
                shape = MaterialTheme.shapes.medium,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.secondary,
                    focusedLabelColor = MaterialTheme.colorScheme.secondary,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.65f),
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest
                )
            )
        }
    }
}

@Composable
private fun DiaperChangeRecordCard(
    record: DiaperChangeRecord,
    onClick: () -> Unit
) {
    NurseryCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = MaterialTheme.shapes.medium
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.secondaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.BabyChangingStation,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = formatClockTime(record.recordedAt),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = record.notes ?: stringResource(R.string.diaper_tap_to_add_note),
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (record.notes != null) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                    }
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = formatTimeAgo(record.recordedAt),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Icon(
                    imageVector = Icons.Default.EditNote,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditDiaperNoteSheet(
    record: DiaperChangeRecord,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
    onDelete: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var noteText by rememberSaveable(record.id) { mutableStateOf(record.notes.orEmpty()) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = stringResource(R.string.diaper_edit_note_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = formatDateTime(record.recordedAt),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            OutlinedTextField(
                value = noteText,
                onValueChange = { noteText = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.diaper_notes_label)) },
                placeholder = { Text(stringResource(R.string.diaper_notes_placeholder)) },
                minLines = 2,
                maxLines = 5,
                shape = MaterialTheme.shapes.medium,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.secondary,
                    focusedLabelColor = MaterialTheme.colorScheme.secondary
                )
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = onDelete,
                    modifier = Modifier.height(52.dp),
                    shape = MaterialTheme.shapes.medium,
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    Icon(
                        imageVector = Icons.Default.DeleteOutline,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.diaper_delete_button))
                }
                Button(
                    onClick = { onSave(noteText) },
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp),
                    shape = MaterialTheme.shapes.medium,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.secondary,
                        contentColor = MaterialTheme.colorScheme.onSecondary
                    )
                ) {
                    Text(stringResource(R.string.save_changes))
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Preview(name = "Diaper Changes (Day)", showSystemUi = true)
@Composable
private fun DiaperChangeLightPreview() {
    val now = LocalDateTime.now()
    val sample = listOf(
        DiaperChangeRecord(1, 1, now.minusMinutes(20), "Applied rash cream"),
        DiaperChangeRecord(2, 1, now.minusHours(3), null)
    )
    NewbornMonitorTheme(darkTheme = false) {
        Scaffold(topBar = { NurseryTopAppBar(title = "Diaper Changes", onNavigateBack = {}) }) { padding ->
            DiaperChangeScreenContent(
                modifier = Modifier.padding(padding),
                groupedRecords = sample.groupBy { it.recordedAt.toLocalDate() },
                latestRecord = sample.first(),
                todayCount = sample.size
            )
        }
    }
}

@Preview(name = "Diaper Changes (3 AM Night)", showSystemUi = true)
@Composable
private fun DiaperChangeDarkPreview() {
    val now = LocalDateTime.now()
    val sample = listOf(
        DiaperChangeRecord(1, 1, now.minusMinutes(10), null)
    )
    NewbornMonitorTheme(darkTheme = true) {
        Scaffold(topBar = { NurseryTopAppBar(title = "Diaper Changes", onNavigateBack = {}) }) { padding ->
            DiaperChangeScreenContent(
                modifier = Modifier.padding(padding),
                groupedRecords = sample.groupBy { it.recordedAt.toLocalDate() },
                latestRecord = sample.first(),
                todayCount = sample.size
            )
        }
    }
}
