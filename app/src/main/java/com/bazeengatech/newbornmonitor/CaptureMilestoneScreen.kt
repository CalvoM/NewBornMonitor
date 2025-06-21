package com.bazeengatech.newbornmonitor

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import kotlinx.serialization.Serializable


@Serializable
data class CaptureMilestoneScreenRoute(val babyID: Int)

object CaptureMilestoneScreenOptions: ScreenOptions{
    override val appBarTitle: Int
        get() = R.string.capture_milestone_title
}

@Composable
fun CaptureMilestoneScreen(
    modifier: Modifier = Modifier,
    navigateBack: ()->Unit = {}
){
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            NewBornMonitorAppBar(modifier, title= stringResource(CaptureMilestoneScreenOptions.appBarTitle), navigateBack=navigateBack)
        })
    {innerPadding ->
        CaptureMilestoneScreenComponents(modifier.padding(innerPadding))
    }
}
@Composable
fun CaptureMilestoneScreenComponents(modifier: Modifier = Modifier){
    Column(modifier) {
        Text("Capture Milestone")
    }
}
