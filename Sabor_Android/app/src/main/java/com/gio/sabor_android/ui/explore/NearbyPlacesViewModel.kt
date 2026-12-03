package com.gio.sabor_android.ui.explore

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.gio.sabor_android.data.repository.NearbyRestaurant
import com.gio.sabor_android.data.repository.PlacesRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class NearbyPlacesUiState(
    val isLoading: Boolean = false,
    val restaurants: List<NearbyRestaurant> = emptyList(),
    val errorMessage: String? = null,
    val hasLocationPermission: Boolean = false
)

class NearbyPlacesViewModel(application: Application) : AndroidViewModel(application) {

    private val placesRepository = PlacesRepository(application.applicationContext)

    private val _uiState = MutableStateFlow(NearbyPlacesUiState())
    val uiState: StateFlow<NearbyPlacesUiState> = _uiState.asStateFlow()

    fun onPermissionResult(granted: Boolean) {
        _uiState.update { it.copy(hasLocationPermission = granted, errorMessage = null) }
        if (granted) {
            loadNearbyRestaurants()
        } else {
            _uiState.update {
                it.copy(errorMessage = "Location permission is required to find restaurants near you.")
            }
        }
    }

    fun loadNearbyRestaurants() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }

            val locationResult = placesRepository.getCurrentCoordinates()
            val coords = locationResult.getOrNull()
            if (coords == null) {
                val error = locationResult.exceptionOrNull()
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = error?.localizedMessage ?: "Could not fetch GPS coordinates."
                    )
                }
                return@launch
            }

            val placesResult = placesRepository.fetchNearbyRestaurants(coords)
            val restaurants = placesResult.getOrNull()
            if (restaurants != null) {
                _uiState.update {
                    it.copy(isLoading = false, restaurants = restaurants)
                }
            } else {
                val error = placesResult.exceptionOrNull()
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = error?.localizedMessage ?: "Failed to load nearby restaurants."
                    )
                }
            }
        }
    }
}