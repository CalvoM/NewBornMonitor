package com.bazeengatech.newbornmonitor

import android.annotation.SuppressLint
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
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
import kotlinx.serialization.Serializable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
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
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Image(
                modifier = Modifier
                    .size(240.dp),
                painter= painterResource(R.drawable.baby_suckling_thumb_icon),
                contentDescription = null,
            )
            Text(
                text = "No feeding records yet",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Tap the + button to record a breastfeeding session.",
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }else{
        LazyColumn(
            modifier = modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            records.forEach{(date, records)->
                val dateStr = formatDate(date,"d MMM uuuu")
                item {
                    Text(
                        text = dateStr,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp).fillMaxWidth(),
                        color = MaterialTheme.colorScheme.primary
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
    val timeRangeText = "${formatDateTime(record.startTime)} - ${formatDateTime(record.stopTime)}"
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
    if(seconds > 0 || (hours == 0L && minutes == 0L)){
        timeText+="${seconds}s"
    }

    val sideColor = if (record.side == BreastSide.LEFT) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
    ) {
        Row(
            modifier = Modifier
                .padding(16.dp)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "🍼 Feeding Session",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = timeRangeText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Duration: $timeText",
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(sideColor.copy(alpha = 0.2f))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = record.side.name,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = sideColor
                )
            }
        }
    }
}
