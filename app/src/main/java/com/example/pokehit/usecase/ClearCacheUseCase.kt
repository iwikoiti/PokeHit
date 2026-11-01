package com.example.pokehit.usecase

import com.example.pokehit.repository.PokemonRepository

interface IClearCacheUseCase {
    suspend operator fun invoke()
}

class ClearCacheUseCase(
    private val repository: PokemonRepository
) : IClearCacheUseCase {

    override suspend fun invoke() {
        repository.clearCache()
    }
}