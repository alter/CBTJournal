package com.alter.cbtjournal

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.alter.cbtjournal.presentation.navigation.AppNavigation
import com.alter.cbtjournal.presentation.theme.CbtJournalTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            CbtJournalTheme {
                AppNavigation()
            }
        }
    }
}
