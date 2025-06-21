package com.bazeengatech.newbornmonitor

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import kotlinx.serialization.Serializable

@Serializable
data class HomeScreenRoute(val babyID: Int = 0)

object HomeScreenOptions: ScreenOptions{
    override val appBarTitle: Int
        get() = R.string.home_title
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeAppBar(
    modifier: Modifier = Modifier,
    title: String = "",
){
    TopAppBar(
        title = { Text(title)},
        modifier = modifier,
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ),
        navigationIcon = {
            IconButton(onClick = {}) {
                Icon(imageVector = Icons.Filled.Menu, contentDescription = "Here")
            }
        }
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun HomeScreen(
    modifier: Modifier = Modifier,
    baby: Baby,
    onRecordFeeding:() -> Unit,
    onRecordSleeping: () -> Unit,
    onCaptureMilestone: () -> Unit,
){
    Scaffold(modifier = Modifier.fillMaxSize(), topBar = {HomeAppBar(title = "Welcome, ${baby.name}")} ){
            innerPadding ->
        HomeScreenComponents(
            modifier.padding(innerPadding),
            baby,
            onRecordFeeding,
            onRecordSleeping,
            onCaptureMilestone
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun HomeScreenComponents(
    modifier: Modifier = Modifier,
    baby: Baby,
    onRecordFeeding:() -> Unit,
    onRecordSleeping: () -> Unit,
    onCaptureMilestone: () -> Unit,
){
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
        ,
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.Top),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Image(
            modifier = Modifier
                .size(200.dp)
            ,
            painter= painterResource(R.drawable.parents_icon),
            contentDescription = null,
        )
        Text(
            text = "What would you like to do?",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.primary
        )
        Column(modifier= Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {

            Button(
                onClick = onRecordFeeding,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
            ) {
                Text(
                    "Record Breastfeeding Time 🍼",
                    modifier= Modifier.padding(vertical = 8.dp),
                    style = MaterialTheme.typography.bodyLargeEmphasized,
                )
            }

            Button(
                onClick = onRecordSleeping,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
            ) {
                Text(
                    "Record Sleeping Time 😴",
                    modifier= Modifier.padding(vertical = 8.dp),
                    style = MaterialTheme.typography.bodyLargeEmphasized,
                )
            }

            Button(
                onClick = onCaptureMilestone,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
            ) {
                Text(
                    "Capture Milestone 📸",
                    modifier= Modifier.padding(vertical = 8.dp),
                    style = MaterialTheme.typography.bodyLargeEmphasized,
                )
            }

        }

    }
}