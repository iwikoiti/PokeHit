package com.example.pokehit.usecase

import com.example.pokehit.repository.PokemonRepository
import javax.inject.Inject

interface IClearCacheUseCase {
    suspend operator fun invoke()
}

class ClearCacheUseCase @Inject constructor(
    private val repository: PokemonRepository
) : IClearCacheUseCase {

    override suspend fun invoke() {
        repository.clearCache()
    }
}