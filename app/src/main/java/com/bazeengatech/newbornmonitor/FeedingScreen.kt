package com.bazeengatech.newbornmonitor

import android.annotation.SuppressLint
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.serialization.Serializable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.Duration

@Serializable
data class FeedingScreenRoute(val babyID: Int)

object FeedingScreenOptions: ScreenOptions{
    override val appBarTitle: Int
        get() = R.string.feeding_screen_title
}

@Composable
fun FeedingScreen(
    modifier: Modifier = Modifier,
    navigateBack: ()->Unit = {},
    onStartFeeding: ()->Unit = {},
){
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            topBar = {
                NewBornMonitorAppBar(modifier, title= stringResource(FeedingScreenOptions.appBarTitle),navigateBack=navigateBack)
            },
            floatingActionButton = {
                FloatingActionButton(
                    onClick = onStartFeeding,
                    containerColor = MaterialTheme.colorScheme.primary
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Start Feeding")
                }
            }
            )
        {innerPadding ->
        FeedingScreenComponents(modifier.padding(innerPadding))
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun FeedingScreenComponents(
    modifier: Modifier = Modifier,
    viewModel: FeedingScreenViewModel = viewModel(factory = AppViewModelProvider.Factory)
){
    val records by viewModel.groupedRecords.collectAsState()
    if(records.isEmpty() == true){
        Column(
            modifier = modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.Top),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Image(
                modifier = Modifier
                    .size(400.dp),
                painter= painterResource(R.drawable.baby_suckling_thumb_icon),
                contentDescription = null,
            )
            Text(
                text = "No records found.",
                style = MaterialTheme.typography.titleLarge,
                fontSize = 36.sp
            )
            Text(
                text = "Tap the + button to record your baby's sleep time.",
                style = MaterialTheme.typography.bodyLargeEmphasized,
                textAlign = TextAlign.Center,
                fontSize = 24.sp
            )
        }
    }else{
        LazyColumn(
            modifier = modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceEvenly
        ) {
            records.forEach{(date, records)->
                val dateStr = formatDate(date,"d MM uuuu")
//                val totalMillis = records.sumOf{Duration.between(it.startTime, it.stopTime).toMillis()}
            item {
                Text(
//                    text = "$dateStr (Total: ${totalMillis.formatDuration()})",
                    text = dateStr,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleLargeEmphasized,
                    textAlign = TextAlign.Left,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp).fillMaxWidth(),
                    color = MaterialTheme.colorScheme.tertiary
                )
            }
                items(records){record ->
                    FeedingRecordCard(record)

                }
            }
        }

    }
}

@SuppressLint("DefaultLocale")
@Composable
fun FeedingRecordCard(record: BreastFeedingRecord) {
    var timeText = ""
    var timeRangeText = "${formatDateTime(record.startTime)} - ${formatDateTime(record.stopTime)}"
    val duration = Duration.between(record.startTime, record.stopTime)
    val hours = duration.toHours()
    val minutes = duration.toMinutes() % 60
    val seconds = duration.seconds % 60
    var disabledContainerOutlineColors = MaterialTheme.colorScheme.secondary
    if(record.side == BreastSide.LEFT){
        disabledContainerOutlineColors = MaterialTheme.colorScheme.primary
    }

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
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp, horizontal = 20.dp)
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
                    text = timeRangeText,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp,
                )
                Text(
                    text = timeText,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Bold
                )
            }
            OutlinedButton(
                onClick = {},
                enabled = false,
                colors = ButtonDefaults.outlinedButtonColors(
                    disabledContainerColor = disabledContainerOutlineColors
                )
            ) {
                Text(record.side.name, color = MaterialTheme.colorScheme.onPrimary )
            }
        }
    }
}
