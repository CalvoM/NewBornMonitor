package com.bazeengatech.newbornmonitor

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.ChildCare
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.bazeengatech.newbornmonitor.ui.theme.NewbornMonitorTheme
import kotlinx.serialization.Serializable

@Serializable
object WelcomeScreenRoute

object WelcomeScreenOptions : ScreenOptions {
    override val appBarTitle: Int
        get() = R.string.welcome_title
}

@Composable
fun WelcomeScreen(
    modifier: Modifier = Modifier,
    viewModel: WelcomeScreenViewModel = viewModel(factory = AppViewModelProvider.Factory),
    onContinue: (newBabyId: Int) -> Unit
) {
    var errorMessage by remember { mutableStateOf<String?>(null) }
    val duplicateTemplate = stringResource(R.string.duplicate_baby_name_error)

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        WelcomeScreenContent(
            modifier = modifier.padding(innerPadding),
            errorMessage = errorMessage,
            onInputChanged = { errorMessage = null },
            onSaveBaby = { name ->
                val trimmed = name.trim()
                viewModel.addBaby(trimmed) { insertedId ->
                    if (insertedId != null) {
                        onContinue(insertedId)
                    } else {
                        errorMessage = String.format(duplicateTemplate, trimmed)
                    }
                }
            }
        )
    }
}

@Composable
fun WelcomeScreenContent(
    modifier: Modifier = Modifier,
    errorMessage: String? = null,
    onInputChanged: () -> Unit = {},
    onSaveBaby: (String) -> Unit
) {
    val babyName = rememberTextFieldState("")

    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(220.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceContainerLow),
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(R.drawable.parents_icon),
                contentDescription = null,
                modifier = Modifier
                    .size(196.dp)
                    .padding(8.dp),
                contentScale = ContentScale.Fit
            )
        }

        Spacer(modifier = Modifier.height(32.dp))

        Text(
            text = stringResource(R.string.welcome_headline),
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = stringResource(R.string.welcome_subtitle),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(32.dp))

        OutlinedTextField(
            state = babyName,
            lineLimits = TextFieldLineLimits.SingleLine,
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.baby_name_label)) },
            placeholder = { Text(stringResource(R.string.baby_name_placeholder)) },
            isError = errorMessage != null,
            supportingText = errorMessage?.let { msg -> { Text(msg) } },
            shape = MaterialTheme.shapes.medium,
            leadingIcon = {
                Icon(
                    imageVector = Icons.Default.ChildCare,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            },
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Words,
                imeAction = ImeAction.Done
            ),
            onKeyboardAction = {
                if (babyName.text.isNotBlank()) {
                    onSaveBaby(babyName.text.toString())
                }
            },
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
            )
        )

        Spacer(modifier = Modifier.height(24.dp))

        Button(
            onClick = {
                onInputChanged()
                onSaveBaby(babyName.text.toString())
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            enabled = babyName.text.isNotBlank(),
            shape = MaterialTheme.shapes.medium,
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            )
        ) {
            Text(
                text = stringResource(R.string.welcome_continue),
                style = MaterialTheme.typography.titleMedium
            )
            Spacer(modifier = Modifier.width(8.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = null
            )
        }
    }
}

@Preview(name = "Welcome (Day)", showSystemUi = true)
@Composable
private fun WelcomeScreenLightPreview() {
    NewbornMonitorTheme(darkTheme = false) {
        Scaffold(containerColor = MaterialTheme.colorScheme.background) { padding ->
            WelcomeScreenContent(modifier = Modifier.padding(padding), onSaveBaby = {})
        }
    }
}

@Preview(name = "Welcome (3 AM Night)", showSystemUi = true)
@Composable
private fun WelcomeScreenDarkPreview() {
    NewbornMonitorTheme(darkTheme = true) {
        Scaffold(containerColor = MaterialTheme.colorScheme.background) { padding ->
            WelcomeScreenContent(modifier = Modifier.padding(padding), onSaveBaby = {})
        }
    }
}
