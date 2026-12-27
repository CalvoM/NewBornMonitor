package com.bazeengatech.newbornmonitor

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.compose.AsyncImage
import com.bazeengatech.newbornmonitor.ui.components.NurseryCard
import com.bazeengatech.newbornmonitor.ui.components.NurseryEmptyState
import com.bazeengatech.newbornmonitor.ui.components.NurserySectionHeader
import com.bazeengatech.newbornmonitor.ui.components.NurseryTopAppBar
import com.bazeengatech.newbornmonitor.ui.theme.NewbornMonitorTheme
import kotlinx.serialization.Serializable
import java.io.File
import java.time.LocalDate
import java.time.LocalDateTime

@Serializable
data class CaptureMilestoneScreenRoute(val babyID: Int)

object CaptureMilestoneScreenOptions : ScreenOptions {
    override val appBarTitle: Int
        get() = R.string.capture_milestone_title
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CaptureMilestoneScreen(
    modifier: Modifier = Modifier,
    babyID: Int = 0,
    navigateBack: () -> Unit = {},
    viewModel: CaptureMilestoneScreenViewModel = viewModel(factory = AppViewModelProvider.Factory)
) {
    val groupedMilestones by viewModel.groupedMilestones.collectAsState()
    var showAddSheet by remember { mutableStateOf(false) }
    var previewImagePath by remember { mutableStateOf<String?>(null) }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            NurseryTopAppBar(
                title = stringResource(CaptureMilestoneScreenOptions.appBarTitle),
                onNavigateBack = navigateBack
            )
        },
        floatingActionButton = {
            if (groupedMilestones.isNotEmpty()) {
                ExtendedFloatingActionButton(
                    onClick = { showAddSheet = true },
                    icon = { Icon(Icons.Default.Add, contentDescription = null) },
                    text = { Text(stringResource(R.string.add_milestone_fab)) },
                    containerColor = MaterialTheme.colorScheme.tertiary,
                    contentColor = MaterialTheme.colorScheme.onTertiary,
                    shape = MaterialTheme.shapes.medium
                )
            }
        }
    ) { innerPadding ->
        CaptureMilestoneScreenContent(
            modifier = modifier.padding(innerPadding),
            groupedMilestones = groupedMilestones,
            onAddClick = { showAddSheet = true },
            onPhotoClick = { path -> previewImagePath = path }
        )
    }

    if (showAddSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showAddSheet = false },
            sheetState = sheetState,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ) {
            AddMilestoneSheetContent(
                babyId = babyID,
                onSave = { record ->
                    viewModel.addMilestone(record)
                    showAddSheet = false
                }
            )
        }
    }

    previewImagePath?.let { path ->
        FullPhotoPreviewDialog(
            imagePath = path,
            onDismiss = { previewImagePath = null }
        )
    }
}

@Composable
fun CaptureMilestoneScreenContent(
    modifier: Modifier = Modifier,
    groupedMilestones: Map<LocalDate, List<MilestoneRecord>>,
    onAddClick: () -> Unit = {},
    onPhotoClick: (String) -> Unit = {}
) {
    if (groupedMilestones.isEmpty()) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            contentAlignment = Alignment.Center
        ) {
            NurseryEmptyState(
                title = stringResource(R.string.no_milestones_text),
                subtitle = stringResource(R.string.no_milestones_subtitle),
                icon = Icons.Default.AutoAwesome,
                iconTint = MaterialTheme.colorScheme.onTertiaryContainer,
                iconContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
                actionLabel = stringResource(R.string.capture_first_milestone),
                onAction = onAddClick
            )
        }
    } else {
        LazyColumn(
            modifier = modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            groupedMilestones.forEach { (date, records) ->
                item(key = "header_$date") {
                    NurserySectionHeader(
                        title = formatRelativeDate(date),
                        summary = "${records.size}",
                        accentColor = MaterialTheme.colorScheme.tertiary
                    )
                }
                items(records, key = { it.id }) { record ->
                    MilestoneCard(
                        record = record,
                        onPhotoClick = onPhotoClick
                    )
                }
            }
        }
    }
}

@Composable
private fun AddMilestoneSheetContent(
    babyId: Int,
    onSave: (MilestoneRecord) -> Unit
) {
    val context = LocalContext.current
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var capturedImagePath by remember { mutableStateOf<String?>(null) }
    var tempPhotoUri by remember { mutableStateOf<Uri?>(null) }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        if (success && tempPhotoUri != null) {
            capturedImagePath = tempPhotoUri.toString()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp)
            .padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = stringResource(R.string.capture_new_milestone),
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface
        )

        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            label = { Text(stringResource(R.string.milestone_title_label)) },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            shape = MaterialTheme.shapes.medium,
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest
            )
        )

        OutlinedTextField(
            value = description,
            onValueChange = { description = it },
            label = { Text(stringResource(R.string.milestone_desc_label)) },
            modifier = Modifier.fillMaxWidth(),
            minLines = 2,
            maxLines = 4,
            shape = MaterialTheme.shapes.medium,
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest
            )
        )

        capturedImagePath?.let { path ->
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(180.dp)
                    .clip(MaterialTheme.shapes.medium)
            ) {
                AsyncImage(
                    model = path,
                    contentDescription = stringResource(R.string.photo_preview_cd),
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
                IconButton(
                    onClick = { capturedImagePath = null },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp),
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                        contentColor = MaterialTheme.colorScheme.onSurface
                    )
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = stringResource(R.string.remove_photo_cd)
                    )
                }
            }
        }

        OutlinedButton(
            onClick = {
                val uri = createTempImageUri(context)
                tempPhotoUri = uri
                cameraLauncher.launch(uri)
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            shape = MaterialTheme.shapes.medium
        ) {
            Icon(imageVector = Icons.Default.PhotoCamera, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(
                    if (capturedImagePath == null) {
                        R.string.take_photo_button
                    } else {
                        R.string.retake_photo_button
                    }
                ),
                style = MaterialTheme.typography.titleSmall
            )
        }

        Button(
            onClick = {
                if (title.isNotBlank()) {
                    onSave(
                        MilestoneRecord(
                            babyId = babyId,
                            title = title.trim(),
                            description = description.trim().ifEmpty { null },
                            imagePath = capturedImagePath,
                            recordedAt = LocalDateTime.now()
                        )
                    )
                }
            },
            enabled = title.isNotBlank(),
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            shape = MaterialTheme.shapes.medium,
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.tertiary,
                contentColor = MaterialTheme.colorScheme.onTertiary
            )
        ) {
            Text(
                text = stringResource(R.string.save_milestone_button),
                style = MaterialTheme.typography.titleMedium
            )
        }
    }
}

@Composable
fun MilestoneCard(
    record: MilestoneRecord,
    onPhotoClick: (String) -> Unit = {}
) {
    NurseryCard(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (!record.imagePath.isNullOrEmpty()) {
                AsyncImage(
                    model = record.imagePath,
                    contentDescription = record.title,
                    modifier = Modifier
                        .size(72.dp)
                        .clip(MaterialTheme.shapes.small)
                        .clickable { onPhotoClick(record.imagePath) },
                    contentScale = ContentScale.Crop
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.tertiaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = record.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                record.description?.let { desc ->
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = desc,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = formatClockTime(record.recordedAt),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.tertiary
                )
            }
        }
    }
}

@Composable
private fun FullPhotoPreviewDialog(
    imagePath: String,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.9f))
                .clickable(onClick = onDismiss)
                .padding(20.dp)
        ) {
            AsyncImage(
                model = imagePath,
                contentDescription = stringResource(R.string.photo_preview_cd),
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.Center)
                    .clip(MaterialTheme.shapes.large),
                contentScale = ContentScale.Fit
            )
            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 24.dp),
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                    contentColor = MaterialTheme.colorScheme.onSurface
                )
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = stringResource(R.string.close_photo_preview)
                )
            }
        }
    }
}

private fun createTempImageUri(context: Context): Uri {
    val imagesDir = File(context.filesDir, "milestone_images")
    if (!imagesDir.exists()) {
        imagesDir.mkdirs()
    }
    val file = File(imagesDir, "milestone_${System.currentTimeMillis()}.jpg")
    return FileProvider.getUriForFile(
        context,
        "${context.packageName}.fileprovider",
        file
    )
}

@Preview(name = "Milestones List (Day)", showSystemUi = true)
@Composable
private fun MilestonesLightPreview() {
    val now = LocalDateTime.now()
    val sample = listOf(
        MilestoneRecord(1, 1, "First real smile", "Smiled right after her morning feed!", null, now.minusMinutes(45)),
        MilestoneRecord(2, 1, "Tummy time champ", "Held her head up for 2 minutes", null, now.minusHours(3))
    )
    NewbornMonitorTheme(darkTheme = false) {
        Scaffold(topBar = { NurseryTopAppBar(title = "Milestones", onNavigateBack = {}) }) { padding ->
            CaptureMilestoneScreenContent(
                modifier = Modifier.padding(padding),
                groupedMilestones = sample.groupBy { it.recordedAt.toLocalDate() }
            )
        }
    }
}

@Preview(name = "Milestones Empty (3 AM Night)", showSystemUi = true)
@Composable
private fun MilestonesEmptyDarkPreview() {
    NewbornMonitorTheme(darkTheme = true) {
        Scaffold(topBar = { NurseryTopAppBar(title = "Milestones", onNavigateBack = {}) }) { padding ->
            CaptureMilestoneScreenContent(
                modifier = Modifier.padding(padding),
                groupedMilestones = emptyMap()
            )
        }
    }
}
