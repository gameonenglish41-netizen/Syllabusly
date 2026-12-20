package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.notifications.NotificationChannels
import com.example.ui.MainViewModel
import com.example.ui.SyllabuslyApp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        NotificationChannels.ensureAllCreated(this)
        setContent {
            val mainViewModel: MainViewModel = viewModel()
            SyllabuslyApp(viewModel = mainViewModel)
        }
    }
}
