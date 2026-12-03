package com.gio.sabor_android.data.repository

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

data class UserProfile(
    val uid: String = "",
    val displayName: String = "Gio Sabor",
    val bio: String = "Welcome to my profile! Lets get cooking! 🍳\nHome Chef 👨‍🍳\nFoodie 🌮",
    val avatarUrl: String? = null
)

class UserRepository(
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()
) {
    // Real-time stream of the user's Firestore profile document
    fun observeUserProfile(uid: String): Flow<UserProfile> = callbackFlow {
        val listener = firestore.collection("users")
            .document(uid)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                if (snapshot != null && snapshot.exists()) {
                    val profile = UserProfile(
                        uid = uid,
                        displayName = snapshot.getString("displayName") ?: "Gio Sabor",
                        bio = snapshot.getString("bio") ?: "",
                        avatarUrl = snapshot.getString("avatarUrl")
                    )
                    trySend(profile)
                } else {
                    trySend(UserProfile(uid = uid))
                }
            }
        awaitClose { listener.remove() }
    }

    // Compresses avatar to Base64 and saves displayName/bio directly to Firestore
    suspend fun updateUserProfile(
        context: Context,
        uid: String,
        displayName: String,
        bio: String,
        newAvatarUri: Uri?
    ): Result<Unit> = runCatching {
        val updates = mutableMapOf<String, Any>(
            "displayName" to displayName.trim(),
            "bio" to bio.trim(),
            "updatedAt" to FieldValue.serverTimestamp()
        )

        if (newAvatarUri != null) {
            val base64DataUri = encodeUriToCompressedBase64(context, newAvatarUri)
            updates["avatarUrl"] = base64DataUri
        }

        firestore.collection("users")
            .document(uid)
            .set(updates, SetOptions.merge())
            .await()
    }

    private suspend fun encodeUriToCompressedBase64(context: Context, uri: Uri): String =
        withContext(Dispatchers.IO) {
            val inputStream = context.contentResolver.openInputStream(uri)
                ?: throw IllegalArgumentException("Unable to open selected image")
            val originalBitmap = BitmapFactory.decodeStream(inputStream)
            inputStream.close()

            // Resize to max 256px so the Base64 string stays ~20-30KB in Firestore
            val maxDim = 256
            val scale = minOf(
                maxDim.toFloat() / originalBitmap.width,
                maxDim.toFloat() / originalBitmap.height,
                1f
            )
            val scaledBitmap = Bitmap.createScaledBitmap(
                originalBitmap,
                (originalBitmap.width * scale).toInt(),
                (originalBitmap.height * scale).toInt(),
                true
            )

            val outputStream = ByteArrayOutputStream()
            scaledBitmap.compress(Bitmap.CompressFormat.JPEG, 80, outputStream)
            val bytes = outputStream.toByteArray()
            val base64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
            "data:image/jpeg;base64,$base64"
        }
}