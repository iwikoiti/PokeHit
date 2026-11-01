package com.example.pokehit.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.example.pokehit.FavoritesUseCases

class FavoritesViewModelFactory(
    private val useCases: FavoritesUseCases
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(FavoritesViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return FavoritesViewModel(useCases) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}