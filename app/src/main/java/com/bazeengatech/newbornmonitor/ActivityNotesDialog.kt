package com.bazeengatech.newbornmonitor

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource

@Composable
fun ActivityNotesDialog(
    title: String,
    notesLabel: String,
    saveLabel: String,
    skipLabel: String? = null,
    initialNotes: String? = null,
    onDismiss: () -> Unit,
    onSave: (String?) -> Unit,
    onSkip: (() -> Unit)? = null
) {
    var notes by remember(title, initialNotes) { mutableStateOf(initialNotes.orEmpty()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(notesLabel) },
                minLines = 3,
                maxLines = 5
            )
        },
        confirmButton = {
            TextButton(onClick = { onSave(normalizeActivityNotes(notes)) }) {
                Text(saveLabel)
            }
        },
        dismissButton = {
            if (onSkip != null && skipLabel != null) {
                TextButton(onClick = onSkip) { Text(skipLabel) }
            } else {
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
            }
        }
    )
}
