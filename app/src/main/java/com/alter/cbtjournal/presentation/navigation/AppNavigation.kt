package com.alter.cbtjournal.presentation.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.alter.cbtjournal.presentation.detail.EntryDetailScreen
import com.alter.cbtjournal.presentation.dictation.DictationScreen
import com.alter.cbtjournal.presentation.edit.EditEntryScreen
import com.alter.cbtjournal.presentation.entries.EntriesScreen
import com.alter.cbtjournal.presentation.export.ExportScreen
import com.alter.cbtjournal.presentation.settings.SettingsScreen
import com.alter.cbtjournal.presentation.setup.ModelSetupScreen
import com.alter.cbtjournal.presentation.therapy.TherapySessionScreen

@Composable
fun AppNavigation() {
    val navController = rememberNavController()

    NavHost(
        navController = navController,
        startDestination = NavKey.Entries
    ) {
        composable<NavKey.Entries> {
            EntriesScreen(
                onEntryClick = { id -> navController.navigate(NavKey.EntryDetail(id)) { launchSingleTop = true } },
                onDictateClick = { navController.navigate(NavKey.Dictation) { launchSingleTop = true } },
                onExportClick = { navController.navigate(NavKey.Export) { launchSingleTop = true } },
                onSettingsClick = { navController.navigate(NavKey.Settings) { launchSingleTop = true } }
            )
        }

        composable<NavKey.EntryDetail> {
            EntryDetailScreen(
                onBack = { navController.popBackStack() },
                onEdit = { id -> navController.navigate(NavKey.EditEntry(id)) { launchSingleTop = true } },
                onTherapySession = { id -> navController.navigate(NavKey.TherapySession(id)) { launchSingleTop = true } }
            )
        }

        composable<NavKey.EditEntry> {
            EditEntryScreen(onBack = { navController.popBackStack() })
        }

        composable<NavKey.Dictation> {
            DictationScreen(
                onBack = { navController.popBackStack() },
                onEntrySaved = { id ->
                    navController.popBackStack(NavKey.Entries, inclusive = false)
                    navController.navigate(NavKey.EntryDetail(id)) { launchSingleTop = true }
                },
                onNavigateToSetup = { navController.navigate(NavKey.ModelSetup) { launchSingleTop = true } }
            )
        }

        composable<NavKey.TherapySession> {
            TherapySessionScreen(onBack = { navController.popBackStack() })
        }

        composable<NavKey.Export> {
            ExportScreen(onBack = { navController.popBackStack() })
        }

        composable<NavKey.Settings> {
            SettingsScreen(
                onBack = { navController.popBackStack() },
                onModelSetup = { navController.navigate(NavKey.ModelSetup) { launchSingleTop = true } }
            )
        }

        composable<NavKey.ModelSetup> {
            ModelSetupScreen(onComplete = { navController.popBackStack() })
        }
    }
}
