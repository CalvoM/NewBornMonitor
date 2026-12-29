package com.bazeengatech.newbornmonitor.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.bazeengatech.newbornmonitor.Baby
import com.bazeengatech.newbornmonitor.R
import com.bazeengatech.newbornmonitor.hasDuplicateBabyName
import com.bazeengatech.newbornmonitor.ui.theme.LocalNurseryColors
import com.bazeengatech.newbornmonitor.ui.theme.NewbornMonitorTheme

/** Deterministic 0..3 palette slot so each sibling keeps a consistent soft avatar color. */
fun babyAvatarColorIndex(babyId: Int): Int = ((babyId % 4) + 4) % 4

@Composable
fun BabyAvatar(
    baby: Baby,
    modifier: Modifier = Modifier,
    size: Dp = 36.dp
) {
    val nurseryColors = LocalNurseryColors.current
    val (bg, fg) = when (babyAvatarColorIndex(baby.id)) {
        0 -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
        1 -> nurseryColors.sleepContainer to nurseryColors.onSleepContainer
        2 -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
        else -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
    }
    val initial = baby.name.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "?"

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(bg),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = initial,
            style = if (size >= 40.dp) MaterialTheme.typography.titleMedium else MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = fg
        )
    }
}

@Composable
fun BabyChipRow(
    babies: List<Baby>,
    activeBabyId: Int,
    onSelectBaby: (Baby) -> Unit,
    onAddClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        babies.forEach { child ->
            val isSelected = child.id == activeBabyId
            Surface(
                onClick = { onSelectBaby(child) },
                shape = RoundedCornerShape(50),
                color = if (isSelected) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerLow
                },
                border = BorderStroke(
                    width = if (isSelected) 1.5.dp else 1.dp,
                    color = if (isSelected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
                    }
                )
            ) {
                Row(
                    modifier = Modifier.padding(start = 6.dp, end = 14.dp, top = 5.dp, bottom = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    BabyAvatar(baby = child, size = 26.dp)
                    Text(
                        text = child.displayName,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        }
                    )
                }
            }
        }

        Surface(
            onClick = onAddClick,
            shape = RoundedCornerShape(50),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = stringResource(R.string.active_child_chip_add),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BabySwitcherBottomSheet(
    babies: List<Baby>,
    activeBabyId: Int,
    onDismiss: () -> Unit,
    onSelectBaby: (Baby) -> Unit,
    onAddBaby: (name: String, onError: (String) -> Unit, onSuccess: () -> Unit) -> Unit,
    onRenameBaby: (baby: Baby, newName: String, onError: (String) -> Unit, onSuccess: () -> Unit) -> Unit,
    onDeleteBaby: (Baby) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var babyPendingDelete by remember { mutableStateOf<Baby?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        BabySwitcherSheetContent(
            babies = babies,
            activeBabyId = activeBabyId,
            onSelectBaby = onSelectBaby,
            onAddBaby = onAddBaby,
            onRenameBaby = onRenameBaby,
            onRequestDelete = { babyPendingDelete = it }
        )
    }

    babyPendingDelete?.let { child ->
        AlertDialog(
            onDismissRequest = { babyPendingDelete = null },
            title = { Text(stringResource(R.string.delete_child_title, child.name)) },
            text = { Text(stringResource(R.string.delete_child_message, child.name)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        babyPendingDelete = null
                        onDeleteBaby(child)
                    },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    Text(stringResource(R.string.delete_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { babyPendingDelete = null }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
}

@Composable
fun BabySwitcherSheetContent(
    babies: List<Baby>,
    activeBabyId: Int,
    onSelectBaby: (Baby) -> Unit,
    onAddBaby: (name: String, onError: (String) -> Unit, onSuccess: () -> Unit) -> Unit,
    onRenameBaby: (baby: Baby, newName: String, onError: (String) -> Unit, onSuccess: () -> Unit) -> Unit,
    onRequestDelete: (Baby) -> Unit
) {
    var showAddForm by remember { mutableStateOf(false) }
    var newBabyName by remember { mutableStateOf("") }
    var addError by remember { mutableStateOf<String?>(null) }

    var editingBaby by remember { mutableStateOf<Baby?>(null) }
    var editName by remember { mutableStateOf("") }
    var editError by remember { mutableStateOf<String?>(null) }

    val duplicateMsgTemplate = stringResource(R.string.duplicate_baby_name_error)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(modifier = Modifier.padding(horizontal = 4.dp)) {
            Text(
                text = stringResource(R.string.switcher_sheet_title),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = stringResource(R.string.switcher_sheet_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        babies.forEach { child ->
            val isActive = child.id == activeBabyId
            val isEditingThis = editingBaby?.id == child.id

            if (isEditingThis) {
                NurseryCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.rename_child_title),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        OutlinedTextField(
                            value = editName,
                            onValueChange = {
                                editName = it
                                editError = null
                            },
                            label = { Text(stringResource(R.string.baby_name_label)) },
                            isError = editError != null,
                            supportingText = editError?.let { msg -> { Text(msg) } },
                            singleLine = true,
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.fillMaxWidth(),
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.Words,
                                imeAction = ImeAction.Done
                            )
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            TextButton(onClick = {
                                editingBaby = null
                                editError = null
                            }) {
                                Text(stringResource(R.string.cancel))
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Button(
                                onClick = {
                                    val trimmed = editName.trim()
                                    if (hasDuplicateBabyName(babies, trimmed, excludeBabyId = child.id)) {
                                        editError = String.format(duplicateMsgTemplate, trimmed)
                                    } else {
                                        onRenameBaby(
                                            child,
                                            trimmed,
                                            { err -> editError = err },
                                            { editingBaby = null }
                                        )
                                    }
                                },
                                enabled = editName.isNotBlank(),
                                shape = MaterialTheme.shapes.small
                            ) {
                                Text(stringResource(R.string.save_changes))
                            }
                        }
                    }
                }
            } else {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.medium)
                        .clickable { onSelectBaby(child) },
                    shape = MaterialTheme.shapes.medium,
                    color = if (isActive) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerLowest
                    },
                    border = BorderStroke(
                        width = if (isActive) 1.5.dp else 1.dp,
                        color = if (isActive) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                        }
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        BabyAvatar(baby = child, size = 42.dp)
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = child.displayName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (isActive) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                }
                            )
                        }
                        if (isActive) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        IconButton(onClick = {
                            editingBaby = child
                            editName = child.name
                            editError = null
                            showAddForm = false
                        }) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = stringResource(R.string.rename_child_cd, child.name),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        IconButton(onClick = { onRequestDelete(child) }) {
                            Icon(
                                imageVector = Icons.Default.DeleteOutline,
                                contentDescription = stringResource(R.string.delete_child_cd, child.name),
                                tint = MaterialTheme.colorScheme.error.copy(alpha = 0.85f),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }

        if (showAddForm) {
            val submitNewBaby = {
                val trimmed = newBabyName.trim()
                if (hasDuplicateBabyName(babies, trimmed)) {
                    addError = String.format(duplicateMsgTemplate, trimmed)
                } else {
                    onAddBaby(
                        trimmed,
                        { err -> addError = err },
                        {
                            newBabyName = ""
                            addError = null
                            showAddForm = false
                        }
                    )
                }
            }

            NurseryCard(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = stringResource(R.string.add_child_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    OutlinedTextField(
                        value = newBabyName,
                        onValueChange = {
                            newBabyName = it
                            addError = null
                        },
                        label = { Text(stringResource(R.string.baby_name_label)) },
                        placeholder = { Text(stringResource(R.string.baby_name_placeholder)) },
                        isError = addError != null,
                        supportingText = addError?.let { msg -> { Text(msg) } },
                        singleLine = true,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth(),
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Words,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = { if (newBabyName.isNotBlank()) submitNewBaby() }
                        )
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = {
                            showAddForm = false
                            newBabyName = ""
                            addError = null
                        }) {
                            Text(stringResource(R.string.cancel))
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = submitNewBaby,
                            enabled = newBabyName.isNotBlank(),
                            shape = MaterialTheme.shapes.medium
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.add_child_title))
                        }
                    }
                }
            }
        } else {
            Spacer(modifier = Modifier.height(2.dp))
            OutlinedButton(
                onClick = {
                    showAddForm = true
                    editingBaby = null
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = MaterialTheme.shapes.medium
            ) {
                Icon(Icons.Default.Add, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.add_child_button),
                    style = MaterialTheme.typography.titleSmall
                )
            }
        }
    }
}

@Preview(name = "Baby Switcher Sheet (Day)")
@Composable
private fun BabySwitcherLightPreview() {
    NewbornMonitorTheme(darkTheme = false) {
        Surface(color = Color.Transparent) {
            BabySwitcherSheetContent(
                babies = listOf(Baby(1, "Maya"), Baby(2, "Noah"), Baby(3, "Zuri")),
                activeBabyId = 1,
                onSelectBaby = {},
                onAddBaby = { _, _, _ -> },
                onRenameBaby = { _, _, _, _ -> },
                onRequestDelete = {}
            )
        }
    }
}

@Preview(name = "Baby Switcher Sheet (3 AM Night)")
@Composable
private fun BabySwitcherDarkPreview() {
    NewbornMonitorTheme(darkTheme = true) {
        Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
            BabySwitcherSheetContent(
                babies = listOf(Baby(1, "Maya"), Baby(2, "Noah")),
                activeBabyId = 2,
                onSelectBaby = {},
                onAddBaby = { _, _, _ -> },
                onRenameBaby = { _, _, _, _ -> },
                onRequestDelete = {}
            )
        }
    }
}
