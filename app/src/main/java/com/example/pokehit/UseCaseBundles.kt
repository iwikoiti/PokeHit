package com.example.pokehit

import com.example.pokehit.usecase.IClearCacheUseCase
import com.example.pokehit.usecase.ILoadFavoritePokemonsUseCase
import com.example.pokehit.usecase.ILoadPokemonDetailsUseCase
import com.example.pokehit.usecase.ILoadPokemonPageUseCase
import com.example.pokehit.usecase.IObserveFavoriteIdsUseCase
import com.example.pokehit.usecase.IIsFavoriteUseCase
import com.example.pokehit.usecase.IRemoveFavoriteUseCase
import com.example.pokehit.usecase.IToggleFavoriteUseCase
import javax.inject.Inject

data class MainUseCases @Inject constructor(
    val loadPokemonPage: ILoadPokemonPageUseCase,
    val observeFavoriteIds: IObserveFavoriteIdsUseCase,
    val toggleFavorite: IToggleFavoriteUseCase,
    val clearCache: IClearCacheUseCase
)

data class DetailUseCases @Inject constructor(
    val loadPokemonDetails: ILoadPokemonDetailsUseCase,
    val isFavorite: IIsFavoriteUseCase,
    val toggleFavorite: IToggleFavoriteUseCase,
    val observeFavoriteIds: IObserveFavoriteIdsUseCase
)

data class FavoritesUseCases @Inject constructor(
    val observeFavoriteIds: IObserveFavoriteIdsUseCase,
    val loadFavoritePokemons: ILoadFavoritePokemonsUseCase,
    val toggleFavorite: IToggleFavoriteUseCase,
    val removeFavorite: IRemoveFavoriteUseCase
)
