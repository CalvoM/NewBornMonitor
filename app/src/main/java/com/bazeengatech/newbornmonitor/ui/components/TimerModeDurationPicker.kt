package com.bazeengatech.newbornmonitor.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.bazeengatech.newbornmonitor.R
import com.bazeengatech.newbornmonitor.TimerMode
import com.bazeengatech.newbornmonitor.formatDurationPreset

@Composable
fun TimerModeDurationPicker(
    mode: TimerMode,
    selectedMinutes: Int,
    presetsMinutes: List<Int>,
    accentColor: Color,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
    onModeChange: (TimerMode) -> Unit,
    onDurationChange: (Int) -> Unit
) {
    var showCustomSheet by remember { mutableStateOf(false) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Two-option segmented mode pill
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(50),
            color = MaterialTheme.colorScheme.surfaceContainerHigh
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                ModePill(
                    modifier = Modifier.weight(1f),
                    label = stringResource(R.string.timer_mode_stopwatch),
                    icon = Icons.Default.Timer,
                    selected = mode == TimerMode.STOPWATCH,
                    selectedContainerColor = containerColor,
                    selectedContentColor = contentColor,
                    onClick = { onModeChange(TimerMode.STOPWATCH) }
                )
                ModePill(
                    modifier = Modifier.weight(1f),
                    label = stringResource(R.string.timer_mode_countdown),
                    icon = Icons.Default.HourglassTop,
                    selected = mode == TimerMode.COUNTDOWN,
                    selectedContainerColor = containerColor,
                    selectedContentColor = contentColor,
                    onClick = { onModeChange(TimerMode.COUNTDOWN) }
                )
            }
        }

        if (mode == TimerMode.COUNTDOWN) {
            val isCustomValue = selectedMinutes !in presetsMinutes
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                presetsMinutes.forEach { preset ->
                    FilterChip(
                        selected = selectedMinutes == preset,
                        onClick = { onDurationChange(preset) },
                        label = {
                            Text(
                                text = formatDurationPreset(preset),
                                fontWeight = if (selectedMinutes == preset) FontWeight.Bold else FontWeight.Medium
                            )
                        },
                        shape = RoundedCornerShape(50),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = containerColor,
                            selectedLabelColor = contentColor
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selectedMinutes == preset,
                            selectedBorderColor = accentColor,
                            selectedBorderWidth = 1.5.dp
                        )
                    )
                }

                FilterChip(
                    selected = isCustomValue,
                    onClick = { showCustomSheet = true },
                    label = {
                        Text(
                            text = if (isCustomValue) {
                                formatDurationPreset(selectedMinutes)
                            } else {
                                stringResource(R.string.timer_custom_chip)
                            },
                            fontWeight = if (isCustomValue) FontWeight.Bold else FontWeight.Medium
                        )
                    },
                    shape = RoundedCornerShape(50),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = containerColor,
                        selectedLabelColor = contentColor
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = isCustomValue,
                        selectedBorderColor = accentColor,
                        selectedBorderWidth = 1.5.dp
                    )
                )
            }
        }
    }

    if (showCustomSheet) {
        CustomDurationBottomSheet(
            initialMinutes = selectedMinutes,
            accentColor = accentColor,
            onDismiss = { showCustomSheet = false },
            onConfirm = { totalMinutes ->
                onDurationChange(totalMinutes)
                showCustomSheet = false
            }
        )
    }
}

@Composable
private fun ModePill(
    modifier: Modifier = Modifier,
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    selectedContainerColor: Color,
    selectedContentColor: Color,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = modifier.height(44.dp),
        shape = RoundedCornerShape(50),
        color = if (selected) selectedContainerColor else Color.Transparent,
        border = if (selected) BorderStroke(1.dp, selectedContentColor.copy(alpha = 0.2f)) else null
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) selectedContentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) selectedContentColor else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CustomDurationBottomSheet(
    initialMinutes: Int,
    accentColor: Color,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var hours by remember(initialMinutes) { mutableIntStateOf((initialMinutes / 60).coerceIn(0, 12)) }
    var minutes by remember(initialMinutes) { mutableIntStateOf((initialMinutes % 60).coerceIn(0, 59)) }

    val totalMinutes = (hours * 60 + minutes).coerceAtLeast(1)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Text(
                text = stringResource(R.string.timer_custom_sheet_title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                DurationStepperColumn(
                    label = stringResource(R.string.timer_hours_label),
                    value = hours,
                    onDecrement = { hours = (hours - 1).coerceAtLeast(0) },
                    onIncrement = { hours = (hours + 1).coerceAtMost(12) }
                )
                DurationStepperColumn(
                    label = stringResource(R.string.timer_minutes_label),
                    value = minutes,
                    onDecrement = {
                        if (minutes > 0) {
                            minutes -= 1
                        } else if (hours > 0) {
                            hours -= 1
                            minutes = 59
                        }
                    },
                    onIncrement = {
                        if (minutes < 59) {
                            minutes += 1
                        } else if (hours < 12) {
                            hours += 1
                            minutes = 0
                        }
                    }
                )
            }

            Text(
                text = formatDurationPreset(totalMinutes),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = accentColor,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )

            Button(
                onClick = { onConfirm(totalMinutes) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
                shape = MaterialTheme.shapes.medium,
                colors = ButtonDefaults.buttonColors(
                    containerColor = accentColor,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) {
                Text(
                    text = stringResource(R.string.timer_set_button),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.height(6.dp))
        }
    }
}

@Composable
private fun DurationStepperColumn(
    label: String,
    value: Int,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            FilledTonalIconButton(onClick = onDecrement) {
                Icon(
                    imageVector = Icons.Default.Remove,
                    contentDescription = stringResource(R.string.timer_decrease_cd)
                )
            }
            Text(
                text = value.toString().padStart(2, '0'),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            FilledTonalIconButton(onClick = onIncrement) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = stringResource(R.string.timer_increase_cd)
                )
            }
        }
    }
}
