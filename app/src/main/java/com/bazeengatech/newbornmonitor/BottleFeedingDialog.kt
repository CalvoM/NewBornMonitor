package com.bazeengatech.newbornmonitor

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.text.format.DateFormat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.Checkbox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import java.time.LocalDateTime

@Composable
fun BottleFeedingDialog(
    babyId: Int,
    initialRecord: BottleFeedingRecord? = null,
    onDismiss: () -> Unit,
    onSave: (BottleFeedingRecord) -> Unit
) {
    var content by remember(initialRecord?.id) {
        mutableStateOf(initialRecord?.content ?: BottleContent.FORMULA)
    }
    var unit by remember(initialRecord?.id) {
        mutableStateOf(initialRecord?.unit ?: BottleAmountUnit.ML)
    }
    var amountText by remember(initialRecord?.id) {
        mutableStateOf(initialRecord?.amount?.toString().orEmpty())
    }
    var recordedAt by remember(initialRecord?.id) {
        mutableStateOf(initialRecord?.recordedAt ?: LocalDateTime.now())
    }
    var hasPumpedAt by remember(initialRecord?.id) {
        mutableStateOf(initialRecord?.pumpedAt != null)
    }
    var pumpedAt by remember(initialRecord?.id) {
        mutableStateOf(initialRecord?.pumpedAt ?: LocalDateTime.now())
    }
    var notes by remember(initialRecord?.id) {
        mutableStateOf(initialRecord?.notes.orEmpty())
    }

    val parsedAmount = amountText.trim().replace(',', '.').toDoubleOrNull()
    val validAmount = parsedAmount?.let(::isValidBottleAmount) == true
    val amountError = amountText.isNotBlank() && !validAmount

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(stringResource(if (initialRecord == null) R.string.bottle_log_title else R.string.bottle_edit_title))
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 560.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(stringResource(R.string.bottle_content_label), style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = content == BottleContent.FORMULA,
                        onClick = { content = BottleContent.FORMULA },
                        label = { Text(stringResource(R.string.bottle_formula)) }
                    )
                    FilterChip(
                        selected = content == BottleContent.PUMPED_MILK,
                        onClick = { content = BottleContent.PUMPED_MILK },
                        label = { Text(stringResource(R.string.bottle_pumped_milk)) }
                    )
                }

                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.bottle_amount_label)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    isError = amountError,
                    supportingText = if (amountError) {
                        { Text(stringResource(R.string.bottle_amount_error)) }
                    } else null
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = unit == BottleAmountUnit.ML,
                        onClick = { unit = BottleAmountUnit.ML },
                        label = { Text(stringResource(R.string.bottle_unit_ml)) }
                    )
                    FilterChip(
                        selected = unit == BottleAmountUnit.OZ,
                        onClick = { unit = BottleAmountUnit.OZ },
                        label = { Text(stringResource(R.string.bottle_unit_oz)) }
                    )
                }

                DateTimePickerRow(
                    label = stringResource(R.string.bottle_fed_at),
                    value = recordedAt,
                    onChange = { recordedAt = it }
                )

                if (content == BottleContent.PUMPED_MILK) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = hasPumpedAt,
                            onCheckedChange = {
                                hasPumpedAt = it
                            }
                        )
                        Text(stringResource(R.string.bottle_include_pumped_at))
                    }
                    if (hasPumpedAt) {
                        DateTimePickerRow(
                            label = stringResource(R.string.bottle_pumped_at),
                            value = pumpedAt,
                            onChange = { pumpedAt = it }
                        )
                    }
                }

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.activity_notes_label)) },
                    minLines = 2,
                    maxLines = 4
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = validAmount,
                onClick = {
                    onSave(
                        BottleFeedingRecord(
                            id = initialRecord?.id ?: 0,
                            babyId = babyId,
                            content = content,
                            amount = parsedAmount!!,
                            unit = unit,
                            recordedAt = recordedAt,
                            pumpedAt = pumpedAt.takeIf { content == BottleContent.PUMPED_MILK && hasPumpedAt },
                            notes = normalizeActivityNotes(notes)
                        )
                    )
                }
            ) {
                Text(stringResource(R.string.save_changes))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        }
    )
}

@Composable
private fun DateTimePickerRow(
    label: String,
    value: LocalDateTime,
    onChange: (LocalDateTime) -> Unit
) {
    val context = LocalContext.current
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(
                onClick = {
                    DatePickerDialog(
                        context,
                        { _, year, month, day ->
                            onChange(value.withYear(year).withDayOfMonth(1).withMonth(month + 1).withDayOfMonth(day))
                        },
                        value.year,
                        value.monthValue - 1,
                        value.dayOfMonth
                    ).show()
                }
            ) {
                Text(formatDate(value.toLocalDate()))
            }
            TextButton(
                onClick = {
                    TimePickerDialog(
                        context,
                        { _, hour, minute -> onChange(value.withHour(hour).withMinute(minute).withSecond(0).withNano(0)) },
                        value.hour,
                        value.minute,
                        DateFormat.is24HourFormat(context)
                    ).show()
                }
            ) {
                Text(formatClockTime(value))
            }
        }
    }
}
