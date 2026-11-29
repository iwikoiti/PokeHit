package com.example.pokehit.screens

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.pokehit.PokeHitApplication
import com.example.pokehit.R
import com.example.pokehit.mvi.MainIntent
import com.example.pokehit.screens.component.FilterBottomSheet
import com.example.pokehit.viewmodel.DetailViewModel
import com.example.pokehit.viewmodel.DetailViewModelFactory
import com.example.pokehit.viewmodel.FavoritesViewModel
import com.example.pokehit.viewmodel.FavoritesViewModelFactory
import com.example.pokehit.viewmodel.MainViewModel

sealed class Screen( val route: String, @StringRes val titleRes: Int, val icon: Int) {
    object Home : Screen("main", R.string.nav_home, R.drawable.baseline_home_24)
    object Favorites : Screen("favorites", R.string.nav_favorites, R.drawable.outline_favorite_24)
}

@Composable
fun AppNavigation(
    mainViewModel: MainViewModel,
    modifier: Modifier = Modifier
) {
    val navController = rememberNavController()
    val mainState by mainViewModel.state.collectAsStateWithLifecycle()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val container = (LocalContext.current.applicationContext as PokeHitApplication).container

    val items = listOf(
        Screen.Home,
        Screen.Favorites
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
                            navController.navigate(screen.route) {
                                popUpTo(Screen.Home.route) {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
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
                val favoritesViewModel: FavoritesViewModel = viewModel(
                    factory = FavoritesViewModelFactory(container.favoritesUseCases)
                )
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

            composable(
                route = "detail/{pokemonId}",
                arguments = listOf(
                    navArgument("pokemonId") { type = NavType.IntType }
                )
            ) { backStackEntry ->
                val pokemonId = backStackEntry.arguments?.getInt("pokemonId")
                    ?: return@composable

                val detailViewModel: DetailViewModel = viewModel(
                    key = "detail_$pokemonId",
                    factory = DetailViewModelFactory(container.detailUseCases)
                )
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
                onTypeToggle = { type ->
                    val newSet = if (mainState.selectedTypes.contains(type)) {
                        mainState.selectedTypes - type
                    } else {
                        mainState.selectedTypes + type
                    }
                    mainViewModel.sendIntent(MainIntent.UpdateSelectedTypes(newSet))
                },
                onClearAll = {
                    mainViewModel.sendIntent(MainIntent.UpdateSelectedTypes(emptySet()))
                },
                onDismiss = {
                    mainViewModel.sendIntent(MainIntent.CloseFilterSheet)
                }
            )
        }
    }
}
