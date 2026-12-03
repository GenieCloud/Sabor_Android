package com.gio.sabor_android.ui.profile

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gio.sabor_android.data.repository.UserRepository
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class EditProfileUiState(
    val displayName: String = "",
    val bio: String = "",
    val currentAvatarUrl: String? = null,
    val selectedImageUri: Uri? = null,
    val isSaving: Boolean = false,
    val errorMessage: String? = null,
    val isSaveSuccess: Boolean = false
)

class EditProfileViewModel(
    private val userRepository: UserRepository = UserRepository(),
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) : ViewModel() {

    private val _uiState = MutableStateFlow(EditProfileUiState())
    val uiState: StateFlow<EditProfileUiState> = _uiState.asStateFlow()

    fun loadInitialData(displayName: String, bio: String, avatarUrl: String?) {
        _uiState.update {
            it.copy(
                displayName = displayName,
                bio = bio,
                currentAvatarUrl = avatarUrl,
                selectedImageUri = null,
                isSaveSuccess = false,
                errorMessage = null
            )
        }
    }

    fun onDisplayNameChange(name: String) {
        if (name.length <= 50) {
            _uiState.update { it.copy(displayName = name, errorMessage = null) }
        }
    }

    fun onBioChange(bio: String) {
        if (bio.length <= 150) {
            _uiState.update { it.copy(bio = bio, errorMessage = null) }
        }
    }

    fun onAvatarSelected(uri: Uri?) {
        _uiState.update { it.copy(selectedImageUri = uri, errorMessage = null) }
    }

    fun saveProfile(context: Context) {
        val uid = auth.currentUser?.uid
        if (uid == null) {
            _uiState.update { it.copy(errorMessage = "You must be signed in to update your profile.") }
            return
        }

        val state = _uiState.value
        if (state.displayName.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Display name cannot be empty.") }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, errorMessage = null) }
            val result = userRepository.updateUserProfile(
                context = context,
                uid = uid,
                displayName = state.displayName,
                bio = state.bio,
                newAvatarUri = state.selectedImageUri
            )
            result.fold(
                onSuccess = {
                    _uiState.update { it.copy(isSaving = false, isSaveSuccess = true) }
                },
                onFailure = { e ->
                    _uiState.update {
                        it.copy(
                            isSaving = false,
                            errorMessage = e.localizedMessage ?: "Failed to save changes."
                        )
                    }
                }
            )
        }
    }
}