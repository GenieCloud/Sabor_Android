package com.gio.sabor_android.ui.auth

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import com.gio.sabor_android.data.repository.AuthRepository

class AuthViewModel : ViewModel() {
    private val repository = AuthRepository()

    var isLoading by mutableStateOf(false)
        private set

    var errorMessage by mutableStateOf<String?>(null)
        private set

    var resetMessage by mutableStateOf<String?>(null)
        private set

    fun login(email: String, pass: String, onSuccess: () -> Unit) {
        isLoading = true
        errorMessage = null
        resetMessage = null
        repository.signInWithEmail(
            email = email.trim(),
            pass = pass,
            onSuccess = {
                isLoading = false
                onSuccess()
            },
            onError = { error ->
                isLoading = false
                errorMessage = error
            }
        )
    }

    fun register(email: String, pass: String, onSuccess: () -> Unit) {
        isLoading = true
        errorMessage = null
        resetMessage = null
        repository.signUpWithEmail(
            email = email.trim(),
            pass = pass,
            onSuccess = {
                isLoading = false
                onSuccess()
            },
            onError = { error ->
                isLoading = false
                errorMessage = error
            }
        )
    }

    fun sendPasswordReset(email: String) {
        val trimmedEmail = email.trim()
        if (trimmedEmail.isBlank()) {
            errorMessage = "Please enter your email address first."
            return
        }

        isLoading = true
        errorMessage = null
        resetMessage = null
        repository.sendPasswordResetEmail(
            email = trimmedEmail,
            onSuccess = {
                isLoading = false
                resetMessage = "Password reset link sent to $trimmedEmail. Check your inbox (and spam folder)."
            },
            onError = { error ->
                isLoading = false
                errorMessage = error
            }
        )
    }

    fun clearAuthMessages() {
        errorMessage = null
        resetMessage = null
    }
}