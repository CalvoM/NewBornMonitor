package com.bazeengatech.newbornmonitor

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.ChildCare
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bazeengatech.newbornmonitor.ui.theme.NewbornMonitorTheme

@Composable
fun WelcomeScreen(modifier: Modifier = Modifier){
    Column(modifier) {
       Text("Welcome...",
           style = TextStyle(
               fontSize = 32.sp,
               fontStyle = FontStyle.Normal,
               fontWeight = FontWeight.ExtraBold,
               fontFamily = FontFamily.SansSerif,

           )
       )
        Spacer(modifier= Modifier.height(32.dp))
        val babyName = rememberTextFieldState("")
        OutlinedTextField(
            state = babyName,
            label = { Text("Baby's name") },
            placeholder = { Text("Please provide your baby's name...") },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Default.ChildCare,
                    contentDescription = "Baby Icon"
                )
            },
            trailingIcon = {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Send,
                    contentDescription = "Send Icon"
                )
            }
        )
    }
}

@Preview
@Composable
fun PreviewWelcomeScreen(){
    NewbornMonitorTheme {
        Surface {
            WelcomeScreen()
        }
    }
}