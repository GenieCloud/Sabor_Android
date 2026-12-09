package com.gio.sabor_android.ui.feed

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gio.sabor_android.data.model.PostModel
import com.gio.sabor_android.data.repository.FeedRepository
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

class FeedViewModel : ViewModel() {
    private val repository = FeedRepository()
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()

    // Real-time stream of posts from Firestore (SCRUM-10)
    val posts: StateFlow<List<PostModel>> = repository.getFeedPosts()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    // Trigger like toggle in Firestore (SCRUM-11)
    fun toggleLike(postId: String, isCurrentlyLiked: Boolean) {
        val activeUserId = auth.currentUser?.uid ?: return
        if (postId.isBlank()) return

        repository.toggleLike(
            postId = postId,
            userId = activeUserId,
            isCurrentlyLiked = isCurrentlyLiked,
            onSuccess = { /* Successfully updated in Firestore */ },
            onError = { /* Handle error if needed */ }
        )
    }
}