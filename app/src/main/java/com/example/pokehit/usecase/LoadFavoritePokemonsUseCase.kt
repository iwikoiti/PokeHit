package com.example.pokehit.usecase

import com.example.pokehit.api.ApiResult
import com.example.pokehit.model.DetailedPokemon
import com.example.pokehit.repository.PokemonRepository
import javax.inject.Inject

interface ILoadFavoritePokemonsUseCase {
    suspend operator fun invoke(): ApiResult<List<DetailedPokemon>>
}

class LoadFavoritePokemonsUseCase @Inject constructor(
    private val repository: PokemonRepository
) : ILoadFavoritePokemonsUseCase {

    override suspend fun invoke(): ApiResult<List<DetailedPokemon>> =
        when (val result = repository.loadFavoritePokemons()) {
            is ApiResult.Success -> ApiResult.Success(
                result.data
                    .distinctBy { it.basicInfo.id }
                    .sortedWith(
                        compareBy(String.CASE_INSENSITIVE_ORDER) { it.basicInfo.name }
                    )
            )

            is ApiResult.Error -> result
        }
}
