package com.example.pokehit.screens

import androidx.annotation.StringRes
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.pokehit.R
import com.example.pokehit.mvi.MainIntent
import com.example.pokehit.screens.component.FilterBottomSheet
import com.example.pokehit.viewmodel.DetailViewModel
import com.example.pokehit.viewmodel.FavoritesViewModel
import com.example.pokehit.viewmodel.MainViewModel
import com.example.pokehit.viewmodel.SettingsViewModel
import com.example.pokehit.widget.PokemonWidgetProvider
import androidx.hilt.navigation.compose.hiltViewModel

sealed class Screen( val route: String, @StringRes val titleRes: Int, val icon: Int) {
    object Home : Screen("main", R.string.nav_home, R.drawable.baseline_home_24)
    object Favorites : Screen("favorites", R.string.nav_favorites, R.drawable.outline_favorite_24)
    object Settings : Screen("settings", R.string.nav_settings, R.drawable.baseline_settings_24)
}

@Composable
fun AppNavigation(
    mainViewModel: MainViewModel,
    settingsViewModel: SettingsViewModel,
    initialPokemonId: Int? = null,
    onInitialPokemonHandled: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val navController = rememberNavController()
    val mainState by mainViewModel.state.collectAsStateWithLifecycle()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val context = LocalContext.current

    // Клик по картинке виджета открывает приложение сразу на нужном покемоне.
    LaunchedEffect(initialPokemonId) {
        val pokemonId = initialPokemonId ?: return@LaunchedEffect
        navController.navigate("detail/$pokemonId")
        onInitialPokemonHandled()
    }

    val items = listOf(
        Screen.Home,
        Screen.Favorites,
        Screen.Settings
    )

    Scaffold(
        bottomBar = {
            NavigationBar(
                modifier = Modifier.fillMaxWidth()
            ) {
                items.forEach { screen ->
                    NavigationBarItem(
                        icon = {
                            Icon(
                                painter = painterResource(id = screen.icon),
                                contentDescription = stringResource(screen.titleRes),
                                modifier = Modifier.size(24.dp)
                            )
                        },
                        label = { Text(stringResource(screen.titleRes)) },
                        selected = currentRoute == screen.route,
                        alwaysShowLabel = true,
                        onClick = {
                            // Повторный тап по текущей вкладке не должен
                            // пересоздавать экран и сбрасывать прокрутку.
                            if (currentRoute != screen.route) {
                                navController.navigate(screen.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            }
                        }
                    )
                }
            }
        }
    ) { paddingValues ->
        NavHost(
            navController = navController,
            startDestination = Screen.Home.route,
            enterTransition = { fadeIn(tween(200)) },
            exitTransition = { fadeOut(tween(200)) },
            popEnterTransition = { fadeIn(tween(200)) },
            popExitTransition = { fadeOut(tween(200)) },
            modifier = modifier.padding(paddingValues)
        ) {
            composable(Screen.Home.route) {
                MainScreen(
                    state = mainState,
                    onIntent = { intent ->
                        mainViewModel.sendIntent(intent)
                    },
                    onPokemonClick = { pokemonId ->
                        navController.navigate("detail/$pokemonId")
                    },
                    onFilterClick = {
                        mainViewModel.sendIntent(MainIntent.OpenFilterSheet)
                    }
                )
            }

            composable(Screen.Favorites.route) {
                val favoritesViewModel: FavoritesViewModel = hiltViewModel()
                val favoritesState by favoritesViewModel.state.collectAsStateWithLifecycle()

                FavoritesScreen(
                    state = favoritesState,
                    onIntent = { intent ->
                        favoritesViewModel.sendIntent(intent)
                    },
                    onPokemonClick = { pokemonId ->
                        navController.navigate("detail/$pokemonId")
                    }
                )
            }

            composable(Screen.Settings.route) {
                val settings by settingsViewModel.settings.collectAsStateWithLifecycle()

                SettingsScreen(
                    settings = settings,
                    onThemeModeChange = settingsViewModel::setThemeMode,
                    onWidgetModeChange = settingsViewModel::setWidgetContentMode,
                    onWidgetIntervalChange = settingsViewModel::setWidgetUpdateInterval,
                    onUpdateWidget = { PokemonWidgetProvider.requestUpdate(context) }
                )
            }

            composable(
                route = "detail/{pokemonId}",
                arguments = listOf(
                    navArgument("pokemonId") { type = NavType.IntType }
                )
            ) { backStackEntry ->
                val pokemonId = backStackEntry.arguments?.getInt("pokemonId")
                    ?: return@composable

                val detailViewModel: DetailViewModel = hiltViewModel()
                val detailState by detailViewModel.state.collectAsStateWithLifecycle()

                DetailScreen(
                    pokemonId = pokemonId,
                    state = detailState,
                    onIntent = { intent ->
                        detailViewModel.sendIntent(intent)
                    },
                    onBack = {
                        navController.popBackStack()
                    }
                )
            }
        }

        if (mainState.showFilterSheet) {
            FilterBottomSheet(
                availableTypes = mainState.availableTypes,
                selectedTypes = mainState.selectedTypes,
                statFilters = mainState.statFilters,
                onTypeToggle = { type ->
                    val newSet = if (mainState.selectedTypes.contains(type)) {
                        mainState.selectedTypes - type
                    } else {
                        mainState.selectedTypes + type
                    }
                    mainViewModel.sendIntent(MainIntent.UpdateSelectedTypes(newSet))
                },
                onApplyStatFilters = { filters ->
                    mainViewModel.sendIntent(MainIntent.ApplyStatFilters(filters))
                },
                onClearAll = {
                    mainViewModel.sendIntent(MainIntent.ResetFilters)
                },
                onDismiss = {
                    mainViewModel.sendIntent(MainIntent.CloseFilterSheet)
                }
            )
        }
    }
}
