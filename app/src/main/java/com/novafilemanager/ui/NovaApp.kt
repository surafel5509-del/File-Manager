package com.novafilemanager.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.novafilemanager.model.FileItem
import com.novafilemanager.ui.screens.BrowserScreen
import com.novafilemanager.ui.screens.FileDetailsScreen
import com.novafilemanager.ui.screens.FavoritesScreen
import com.novafilemanager.ui.screens.HomeScreen
import com.novafilemanager.ui.screens.RecentScreen
import com.novafilemanager.ui.screens.SearchScreen
import com.novafilemanager.ui.screens.SettingsScreen
import com.novafilemanager.viewmodel.FileViewModel

@Composable
fun NovaApp(viewModel: FileViewModel) {
    val navController = rememberNavController()

    Surface(
        modifier = androidx.compose.foundation.layout.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        NavHost(
            navController = navController,
            startDestination = "home"
        ) {
            composable("home") { HomeScreen(viewModel, navController) }

            composable(
                "browser/{path}",
                arguments = listOf(navArgument("path") { type = androidx.navigation.navType.StringType })
            ) { backStackEntry ->
                val path = backStackEntry.arguments?.getString("path")
                val title = backStackEntry.arguments?.getString("title") ?: "My Files"
                BrowserScreen(viewModel, navController, path, title)
            }

            composable("details/{path}") { backStackEntry ->
                val path = backStackEntry.arguments?.getString("path") ?: ""
                val item = remember { mutableStateOf<FileItem?>(null) }
                FileDetailsScreen(viewModel, navController, path, item)
            }

            composable("search") { SearchScreen(viewModel, navController) }
            composable("recent") { RecentScreen(viewModel, navController) }
            composable("favorites") { FavoritesScreen(viewModel, navController) }
            composable("settings") { SettingsScreen(viewModel, navController) }
        }
    }
}
