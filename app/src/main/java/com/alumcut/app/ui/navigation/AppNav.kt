package com.alumcut.app.ui.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.alumcut.app.ui.screens.HomeScreen
import com.alumcut.app.ui.screens.ResultsScreen
import com.alumcut.app.ui.screens.WorkingScreen
import com.alumcut.app.ui.viewmodel.AlumCutViewModel

sealed class AlumRoute(val route: String) {
    data object Home : AlumRoute("home")
    data object Working : AlumRoute("working/{projectId}") {
        fun create(projectId: Long) = "working/$projectId"
    }
    data object Results : AlumRoute("results/{projectId}") {
        fun create(projectId: Long) = "results/$projectId"
    }
}

@Composable
fun AlumCutNavHost(viewModel: AlumCutViewModel) {
    val navController = rememberNavController()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val workingWall by viewModel.workingWall.collectAsStateWithLifecycle()
    val lastResult by viewModel.lastResult.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.snackbar.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = AlumRoute.Home.route,
            modifier = Modifier.padding(padding),
        ) {
            composable(AlumRoute.Home.route) {
                HomeScreen(
                    state = state,
                    onCreateProject = { name ->
                        viewModel.createProject(name) { pid ->
                            navController.navigate(AlumRoute.Working.create(pid))
                        }
                    },
                    onOpenProject = { pid ->
                        viewModel.openProject(pid)
                        navController.navigate(AlumRoute.Working.create(pid))
                    },
                    onDeleteProject = viewModel::deleteProject,
                )
            }

            composable(
                route = AlumRoute.Working.route,
                arguments = listOf(navArgument("projectId") { type = NavType.LongType }),
            ) { entry ->
                val projectId = entry.arguments?.getLong("projectId") ?: return@composable
                val project = state.project(projectId) ?: return@composable
                val saved = state.partitionsFor(projectId)

                WorkingScreen(
                    project = project,
                    wall = workingWall,
                    savedPartitions = saved,
                    onBack = { navController.popBackStack() },
                    onChangeUnit = { u -> viewModel.updateUnitSystem(projectId, u) },
                    onSaveWall = viewModel::saveCurrentWallAndClear,
                    onCalculate = {
                        viewModel.calculateAndOpen { pid ->
                            navController.navigate(AlumRoute.Results.create(pid))
                        }
                    },
                    onUpdateWall = viewModel::updateWorkingWall,
                    onToggleHorizontal = viewModel::toggleHorizontalSegment,
                    onToggleVertical = viewModel::toggleVerticalSegment,
                    onDoubleTapCell = viewModel::toggleDoorCell,
                    onToggleDoubleDoorStyle = viewModel::toggleDoubleDoorStyle,
                    onEditSavedWall = viewModel::editSavedPartition,
                    onDeleteSavedWall = viewModel::deleteSavedPartition,
                )
            }

            composable(
                route = AlumRoute.Results.route,
                arguments = listOf(navArgument("projectId") { type = NavType.LongType }),
            ) { entry ->
                val projectId = entry.arguments?.getLong("projectId") ?: return@composable
                val project = state.project(projectId) ?: return@composable
                val result = lastResult?.takeIf { it.projectId == projectId } ?: return@composable

                ResultsScreen(
                    project = project,
                    result = result,
                    onBack = { navController.popBackStack() },
                    onUpdateUnitPrice = { item, raw -> viewModel.updateUnitPrice(projectId, item, raw) },
                    onLoadExamplePrices = { viewModel.loadExamplePrices(projectId) },
                    onClearPrices = { viewModel.clearPrices(projectId) },
                    onShare = { viewModel.shareTextReport(project, result) },
                )
            }
        }
    }
}
