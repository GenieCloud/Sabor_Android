package com.gio.sabor_android.ui.profile

import android.util.Base64
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.gio.sabor_android.data.repository.AuthRepository
import com.gio.sabor_android.data.repository.UserProfile
import com.gio.sabor_android.data.repository.UserRepository
import kotlinx.coroutines.flow.flowOf

@Composable
fun ProfileScreen(
    onNavigateToSettings: () -> Unit = {},
    onNavigateToEditProfile: (UserProfile) -> Unit = {}
) {
    val authRepository = remember { AuthRepository() }
    val userRepository = remember { UserRepository() }

    val currentUser = authRepository.getCurrentUser()
    val uid = currentUser?.uid
    val email = currentUser?.email ?: "gio@sabor.com"
    val username = "@" + email.substringBefore("@")

    // Observe real-time updates from Firestore
    val userProfile by remember(uid) {
        if (uid != null) {
            userRepository.observeUserProfile(uid)
        } else {
            flowOf(UserProfile())
        }
    }.collectAsState(initial = UserProfile())

    // Decode Base64 data URI into ByteArray for Coil 2.6.0 compatibility
    val avatarModel: Any? = remember(userProfile.avatarUrl) {
        parseAvatarModel(userProfile.avatarUrl)
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Top Bar Header
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 16.dp, bottom = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = username,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                    IconButton(onClick = onNavigateToSettings) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = "Settings",
                            tint = Color(0xFFD35400)
                        )
                    }
                }
            }

            // Profile Header Row (Avatar, Stats)
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    // Avatar with plus badge (tapping also opens Edit Profile)
                    Box(
                        modifier = Modifier.clickable { onNavigateToEditProfile(userProfile) }
                    ) {
                        if (avatarModel != null) {
                            AsyncImage(
                                model = avatarModel,
                                contentDescription = "Profile Avatar",
                                modifier = Modifier
                                    .size(75.dp)
                                    .clip(CircleShape),
                                contentScale = ContentScale.Crop
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(75.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF27AE60)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = username.replace("@", "").take(2).uppercase(),
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 28.sp
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFD35400))
                                .align(Alignment.BottomEnd),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = "Edit Avatar",
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    // Stats Column
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        ProfileStatItem(count = "8", label = "Recipes")
                        ProfileStatItem(count = "2.5k", label = "Followers")
                        ProfileStatItem(count = "333", label = "Following")
                    }
                }
            }

            // Bio Section (Bound to real-time Firestore state)
            item {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = userProfile.displayName,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = userProfile.bio,
                        fontSize = 13.sp,
                        color = Color.DarkGray
                    )
                }
            }

            // Edit Profile / Share Profile Buttons
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { onNavigateToEditProfile(userProfile) },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF27AE60))
                    ) {
                        Text(text = "Edit Profile", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = { /* TODO: Share Intent */ },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF27AE60))
                    ) {
                        Text(text = "Share Profile", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            // Content Feed Tabs Preview (Grid placeholder)
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(text = "Your Published Recipes", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(text = "Tacos al Pastor • Elote Callejero", fontSize = 13.sp, color = Color.Gray)
                    }
                }
            }
        }
    }
}

@Composable
fun ProfileStatItem(count: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = count, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        Text(text = label, fontSize = 12.sp, color = Color.Gray)
    }
}

fun parseAvatarModel(avatarUrl: String?): Any? {
    if (avatarUrl.isNullOrBlank()) return null
    return if (avatarUrl.startsWith("data:image")) {
        try {
            val base64Part = avatarUrl.substringAfter("base64,")
            Base64.decode(base64Part, Base64.DEFAULT)
        } catch (e: Exception) {
            null
        }
    } else {
        avatarUrl
    }
}