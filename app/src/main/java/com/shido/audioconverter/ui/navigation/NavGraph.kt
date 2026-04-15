package com.shido.audioconverter.ui.navigation

import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavType
import androidx.navigation.compose.*
import androidx.navigation.navArgument
import com.shido.audioconverter.ui.screens.*
import com.shido.audioconverter.viewmodels.MainViewModel

sealed class Screen(val route: String) {
    object Dashboard : Screen("dashboard")
    object Trimmer : Screen("trimmer/{uri}") {
        fun createRoute(uri: String) = "trimmer/${Uri.encode(uri)}"
    }
    object Processing : Screen("processing")
}

@Composable
fun NavGraph() {
    val navController = rememberNavController()
    val viewModel: MainViewModel = hiltViewModel()
    
    NavHost(
        navController = navController,
        startDestination = Screen.Dashboard.route
    ) {
        composable(Screen.Dashboard.route) {
            DashboardScreen(
                viewModel = viewModel,
                onNavigateToTrimmer = { uri -> 
                    navController.navigate(Screen.Trimmer.createRoute(uri.toString()))
                },
                onNavigateToProcessing = { 
                    navController.navigate(Screen.Processing.route) 
                }
            )
        }
        composable(
            route = Screen.Trimmer.route,
            arguments = listOf(navArgument("uri") { type = NavType.StringType })
        ) { backStackEntry ->
            val uriString = backStackEntry.arguments?.getString("uri")
            val uri = uriString?.let { Uri.parse(it) }
            
            android.util.Log.d("TRIMMER_DEBUG", "NavGraph navigating to Trimmer - URI: $uriString")
            
            TrimmerScreen(
                uri = uri,
                viewModel = viewModel,
                onNavigateToProcessing = {
                    navController.navigate(Screen.Processing.route)
                },
                onBack = { navController.popBackStack() }
            )
        }
        composable(Screen.Processing.route) {
            ProcessingScreen(
                viewModel = viewModel,
                onComplete = { 
                    navController.navigate(Screen.Dashboard.route) { 
                        popUpTo(Screen.Dashboard.route) { inclusive = true } 
                    }
                }
            )
        }
    }
}
