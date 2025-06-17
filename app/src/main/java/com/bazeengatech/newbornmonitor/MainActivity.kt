package com.bazeengatech.newbornmonitor

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.bazeengatech.newbornmonitor.ui.theme.NewbornMonitorTheme


class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            NewbornMonitorTheme {

                NewBornMonitorApp()
            }
        }
    }
}



