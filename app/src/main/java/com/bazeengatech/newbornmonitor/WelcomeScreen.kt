package com.bazeengatech.newbornmonitor

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.ChildCare
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.bazeengatech.newbornmonitor.ui.theme.NewbornMonitorTheme
import androidx.compose.runtime.getValue

object WelcomeScreenDestination: NavigationDestination{
    override val route = "welcome"
    override val titleRes = R.string.welcome_title
}

@Composable
fun WelcomeScreen(
    modifier: Modifier = Modifier,
    viewModel: WelcomeScreenViewModel = viewModel(factory= AppViewModelProvider.Factory),
    onContinue: () -> Unit
    ){
    val babiesUIState by viewModel.babiesUIState.collectAsState()
    Column(
        modifier = modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
       Text(" \uD83D\uDC76 Welcome!",
            style = MaterialTheme.typography.headlineMedium,
           color = MaterialTheme.colorScheme.primary
       )
        Text("${babiesUIState.babies.count()} ${babiesUIState.babies.toString()}")
        Spacer(modifier= Modifier.height(16.dp))
        Text(
            text = "Enter your baby's name to get started",
            style = MaterialTheme.typography.bodyLarge
        )
        Spacer(modifier= Modifier.height(24.dp))
        val babyName = rememberTextFieldState("")
        OutlinedTextField(
            state = babyName,
            lineLimits = TextFieldLineLimits.SingleLine,
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Baby's name") },
            prefix = { Text("Baby...") },
            shape = MaterialTheme.shapes.extraSmall,
            leadingIcon = {
                Icon(
                    imageVector = Icons.Default.ChildCare,
                    contentDescription = "Baby Icon"
                )
            },
        )
        Spacer(modifier = Modifier.height(24.dp))

        Button(
            onClick = {
                val baby = Baby(name=babyName.text.toString())
                viewModel.addBaby(baby)
                onContinue()
            },
            modifier = Modifier.fillMaxWidth(),
            enabled = babyName.text.isNotBlank()
        ) {
            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Continue")
        }
    }
}
