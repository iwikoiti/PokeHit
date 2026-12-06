package com.example.pokehit.di

import com.example.pokehit.usecase.*
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class UseCaseModule {

    @Binds
    abstract fun bindLoadPokemonPageUseCase(
        impl: LoadPokemonPageUseCase
    ): ILoadPokemonPageUseCase

    @Binds
    abstract fun bindLoadPokemonDetailsUseCase(
        impl: LoadPokemonDetailsUseCase
    ): ILoadPokemonDetailsUseCase

    @Binds
    abstract fun bindLoadFavoritePokemonsUseCase(
        impl: LoadFavoritePokemonsUseCase
    ): ILoadFavoritePokemonsUseCase

    @Binds
    abstract fun bindObserveFavoriteIdsUseCase(
        impl: ObserveFavoriteIdsUseCase
    ): IObserveFavoriteIdsUseCase

    @Binds
    abstract fun bindIsFavoriteUseCase(
        impl: IsFavoriteUseCase
    ): IIsFavoriteUseCase

    @Binds
    @Singleton
    abstract fun bindToggleFavoriteUseCase(
        impl: ToggleFavoriteUseCase
    ): IToggleFavoriteUseCase

    @Binds
    abstract fun bindRemoveFavoriteUseCase(
        impl: RemoveFavoriteUseCase
    ): IRemoveFavoriteUseCase

    @Binds
    abstract fun bindClearCacheUseCase(
        impl: ClearCacheUseCase
    ): IClearCacheUseCase
}
