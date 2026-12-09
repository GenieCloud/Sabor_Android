package com.gio.sabor_android.data.repository

import com.gio.sabor_android.data.model.PostModel
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.QuerySnapshot
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.util.concurrent.ConcurrentHashMap

class FeedRepository {
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()
    private val usernameCache = ConcurrentHashMap<String, String>()

    // Real-time listener for your posts collection with resolved author usernames
    fun getFeedPosts(): Flow<List<PostModel>> = callbackFlow {
        val listener = firestore.collection("posts")
            .orderBy("timestamp", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot: QuerySnapshot?, exception: FirebaseFirestoreException? ->
                if (exception != null) {
                    return@addSnapshotListener
                }

                if (snapshot != null) {
                    val rawPosts = snapshot.documents.mapNotNull { doc: DocumentSnapshot ->
                        doc.toObject(PostModel::class.java)?.copy(id = doc.id)
                    }

                    // Emit right away with cached or inline authorUsername so UI stays snappy
                    val immediatePosts = rawPosts.map { post ->
                        val cachedOrInline = post.authorUsername.takeIf { it.isNotBlank() }
                            ?: usernameCache[post.userId]
                        if (cachedOrInline != null && post.userId.isNotBlank()) {
                            usernameCache[post.userId] = cachedOrInline
                            post.copy(authorUsername = cachedOrInline)
                        } else {
                            post.copy(authorUsername = "SaborChef")
                        }
                    }
                    trySend(immediatePosts)

                    // Resolve any missing usernames from users/{userId} in background
                    val missingUserIds = rawPosts
                        .filter { it.authorUsername.isBlank() && it.userId.isNotBlank() && !usernameCache.containsKey(it.userId) }
                        .map { it.userId }
                        .distinct()

                    if (missingUserIds.isNotEmpty()) {
                        firestore.collection("users")
                            .whereIn(com.google.firebase.firestore.FieldPath.documentId(), missingUserIds.take(10))
                            .get()
                            .addOnSuccessListener { userDocs ->
                                var updatedAny = false
                                for (userDoc in userDocs.documents) {
                                    val resolved = userDoc.getString("username")?.takeIf { it.isNotBlank() }
                                        ?: userDoc.getString("userName")?.takeIf { it.isNotBlank() }
                                        ?: userDoc.getString("displayName")?.takeIf { it.isNotBlank() }
                                    if (resolved != null) {
                                        usernameCache[userDoc.id] = resolved
                                        updatedAny = true
                                    }
                                }
                                if (updatedAny) {
                                    val enrichedPosts = rawPosts.map { post ->
                                        val name = post.authorUsername.takeIf { it.isNotBlank() }
                                            ?: usernameCache[post.userId]
                                            ?: "SaborChef"
                                        post.copy(authorUsername = name)
                                    }
                                    trySend(enrichedPosts)
                                }
                            }
                    }
                }
            }

        awaitClose { listener.remove() }
    }

    suspend fun fetchCurrentUsername(userId: String): String? {
        if (userId.isBlank()) return null
        usernameCache[userId]?.let { return it }
        return try {
            val doc = firestore.collection("users").document(userId).get().await()
            val name = doc.getString("username")?.takeIf { it.isNotBlank() }
                ?: doc.getString("userName")?.takeIf { it.isNotBlank() }
                ?: doc.getString("displayName")?.takeIf { it.isNotBlank() }
            if (name != null) {
                usernameCache[userId] = name
            }
            name
        } catch (_: Exception) {
            null
        }
    }

    // Real-time toggle for liking/unliking a post (SCRUM-11)
    fun toggleLike(
        postId: String,
        userId: String,
        isCurrentlyLiked: Boolean,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        val postRef = firestore.collection("posts").document(postId)

        firestore.runTransaction { transaction ->
            val snapshot = transaction.get(postRef)
            val currentLikes = snapshot.getLong("likesCount")?.toInt() ?: 0

            @Suppress("UNCHECKED_CAST")
            val likedMap = (snapshot.get("likedByUsers") as? MutableMap<String, Boolean>) ?: mutableMapOf()

            if (isCurrentlyLiked) {
                likedMap[userId] = false
                transaction.update(
                    postRef,
                    "likesCount", (currentLikes - 1).coerceAtLeast(0),
                    "likedByUsers", likedMap
                )
            } else {
                likedMap[userId] = true
                transaction.update(
                    postRef,
                    "likesCount", currentLikes + 1,
                    "likedByUsers", likedMap
                )
            }
        }.addOnSuccessListener {
            onSuccess()
        }.addOnFailureListener { e ->
            onError(e.localizedMessage ?: "Failed to update like")
        }
    }
}