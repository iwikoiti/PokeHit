package com.example.pokehit

import android.content.Context
import com.example.pokehit.api.ApiClient
import com.example.pokehit.database.AppDatabase
import com.example.pokehit.repository.PokemonRepository
import com.example.pokehit.repository.PokemonRepositoryImpl
import com.example.pokehit.usecase.ClearCacheUseCase
import com.example.pokehit.usecase.IClearCacheUseCase
import com.example.pokehit.usecase.ILoadFavoritePokemonsUseCase
import com.example.pokehit.usecase.ILoadPokemonDetailsUseCase
import com.example.pokehit.usecase.ILoadPokemonPageUseCase
import com.example.pokehit.usecase.IObserveFavoriteIdsUseCase
import com.example.pokehit.usecase.IIsFavoriteUseCase
import com.example.pokehit.usecase.IToggleFavoriteUseCase
import com.example.pokehit.usecase.IsFavoriteUseCase
import com.example.pokehit.usecase.LoadFavoritePokemonsUseCase
import com.example.pokehit.usecase.LoadPokemonDetailsUseCase
import com.example.pokehit.usecase.LoadPokemonPageUseCase
import com.example.pokehit.usecase.ObserveFavoriteIdsUseCase
import com.example.pokehit.usecase.ToggleFavoriteUseCase
import com.example.pokehit.usecase.IRemoveFavoriteUseCase
import com.example.pokehit.usecase.RemoveFavoriteUseCase

class AppContainer(context: Context) {

    private val database: AppDatabase = AppDatabase.getDatabase(context)

    private val repository: PokemonRepository =
        PokemonRepositoryImpl(ApiClient.apiService, database)

    // UseCases
    private val loadPokemonPageUseCase: ILoadPokemonPageUseCase = LoadPokemonPageUseCase(repository)
    private val loadPokemonDetailsUseCase: ILoadPokemonDetailsUseCase = LoadPokemonDetailsUseCase(repository)
    private val loadFavoritePokemonsUseCase: ILoadFavoritePokemonsUseCase = LoadFavoritePokemonsUseCase(repository)
    private val observeFavoriteIdsUseCase: IObserveFavoriteIdsUseCase = ObserveFavoriteIdsUseCase(repository)
    private val toggleFavoriteUseCase: IToggleFavoriteUseCase = ToggleFavoriteUseCase(repository)
    private val removeFavoriteUseCase: IRemoveFavoriteUseCase = RemoveFavoriteUseCase(repository)
    private val isFavoriteUseCase: IIsFavoriteUseCase = IsFavoriteUseCase(repository)
    private val clearCacheUseCase: IClearCacheUseCase = ClearCacheUseCase(repository)

    // Бандлы для каждого экрана
    val mainUseCases = MainUseCases(
        loadPokemonPage = loadPokemonPageUseCase,
        observeFavoriteIds = observeFavoriteIdsUseCase,
        toggleFavorite = toggleFavoriteUseCase,
        clearCache = clearCacheUseCase
    )

    val detailUseCases = DetailUseCases(
        loadPokemonDetails = loadPokemonDetailsUseCase,
        isFavorite = isFavoriteUseCase,
        toggleFavorite = toggleFavoriteUseCase,
        observeFavoriteIds = observeFavoriteIdsUseCase
    )

    val favoritesUseCases = FavoritesUseCases(
        observeFavoriteIds = observeFavoriteIdsUseCase,
        loadFavoritePokemons = loadFavoritePokemonsUseCase,
        toggleFavorite = toggleFavoriteUseCase,
        removeFavorite = removeFavoriteUseCase
    )
}

data class MainUseCases(
    val loadPokemonPage: ILoadPokemonPageUseCase,
    val observeFavoriteIds: IObserveFavoriteIdsUseCase,
    val toggleFavorite: IToggleFavoriteUseCase,
    val clearCache: IClearCacheUseCase
)

data class DetailUseCases(
    val loadPokemonDetails: ILoadPokemonDetailsUseCase,
    val isFavorite: IIsFavoriteUseCase,
    val toggleFavorite: IToggleFavoriteUseCase,
    val observeFavoriteIds: IObserveFavoriteIdsUseCase
)

data class FavoritesUseCases(
    val observeFavoriteIds: IObserveFavoriteIdsUseCase,
    val loadFavoritePokemons: ILoadFavoritePokemonsUseCase,
    val toggleFavorite: IToggleFavoriteUseCase,
    val removeFavorite: IRemoveFavoriteUseCase
)