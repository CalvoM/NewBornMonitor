package com.bazeengatech.newbornmonitor

import android.annotation.SuppressLint
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Hotel
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.serialization.Serializable
import java.time.Duration

@Serializable
data class SleepingScreenRoute(val babyID: Int)

object SleepingScreenOptions: ScreenOptions{
    override val appBarTitle: Int
        get() = R.string.sleeping_screen_title
}
@RequiresApi(Build.VERSION_CODES.S)
@Composable
fun SleepingScreen(
    modifier: Modifier = Modifier,
    viewModel: SleepingScreenViewModel = viewModel(factory = AppViewModelProvider.Factory),
    navigateBack: ()->Unit = {},
    onStartSleep: ()->Unit = {},
){
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            NewBornMonitorAppBar(
                modifier,
                title= stringResource(SleepingScreenOptions.appBarTitle), navigateBack=navigateBack)
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = onStartSleep,
                containerColor = MaterialTheme.colorScheme.primary
            ) {
                Icon(Icons.Default.Add, contentDescription = "Start Sleep")
            }
        }
    )
    {innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.Center
        ) {
            SleepingScreenComponents(Modifier.padding(innerPadding))
        }
    }
}
@RequiresApi(Build.VERSION_CODES.S)
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SleepingScreenComponents(
    modifier: Modifier = Modifier,
    viewModel: SleepingScreenViewModel = viewModel(factory = AppViewModelProvider.Factory),
){
//    val records by viewModel.sleepingRecords.collectAsState()
    val records by viewModel.groupedRecords.collectAsState()
    if (records?.isEmpty() == true){
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.Top),
        horizontalAlignment = Alignment.CenterHorizontally
    ){
            Image(
                modifier = Modifier
                    .size(200.dp)
                ,
                painter= painterResource(R.drawable.baby_sleeping_icon),
                contentDescription = null,
            )
        Text(
            text = "No sleep records yet!",
            style = MaterialTheme.typography.titleLarge,
//            modifier = Modifier.padding(top = 16.dp)
        )
        Text(
            text = "Tap the + button to record your baby's sleep time.",
            style = MaterialTheme.typography.bodyLargeEmphasized,
//            modifier = Modifier.padding(top = 8.dp),
            textAlign = TextAlign.Center
        )
        }
    } else {
        LazyColumn(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceEvenly) {
            records.forEach { (date, records) ->
                val totalMillis = records.sumOf{Duration.between(it.startTime, it.stopTime).toMillis()}
                item {
                    Text(
                        text = "$date (Total: ${totalMillis.formatDuration()})",
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleLargeEmphasized,
                        textAlign = TextAlign.Left,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp).fillMaxWidth(),
                        color = MaterialTheme.colorScheme.tertiary
                    )
                }
                items(records) { record ->
                    SleepRecordCard(record)
                }
            }
        }
    }
}
@SuppressLint("DefaultLocale")
@Composable
fun SleepRecordCard(record: SleepingRecord) {
    var timeText: String = ""
    val duration = Duration.between(record.startTime, record.stopTime)
    val hours = duration.toHours()
    val minutes = duration.toMinutes() % 60
    val seconds = duration.seconds % 60

    if(hours > 0){
       timeText+="${hours}h "
    }
    if(minutes > 0){
        timeText+="${minutes}m "
    }
    if(seconds > 0){
        timeText+="${seconds}s"
    }

    Card(
        shape = RoundedCornerShape(8.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.tertiary
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp, horizontal = 8.dp)
    ) {
        Row(
            modifier = Modifier
                .padding(8.dp)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = "Sleep Duration",
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = timeText,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Bold
                )
            }
            Icon(
                imageVector = Icons.Default.Hotel,
                contentDescription = "Sleep",
                tint = MaterialTheme.colorScheme.tertiaryContainer,
                modifier = Modifier.size(40.dp)
            )
        }
    }
}