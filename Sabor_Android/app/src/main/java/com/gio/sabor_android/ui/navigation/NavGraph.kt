package com.gio.sabor_android.ui.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.gio.sabor_android.data.repository.AuthRepository
import com.gio.sabor_android.data.repository.UserProfile
import com.gio.sabor_android.ui.auth.LoginScreen
import com.gio.sabor_android.ui.auth.RegisterScreen
import com.gio.sabor_android.ui.explore.ExploreScreen
import com.gio.sabor_android.ui.favorites.FavoritesScreen
import com.gio.sabor_android.ui.home.HomeScreen
import com.gio.sabor_android.ui.post.CreatePostScreen
import com.gio.sabor_android.ui.profile.EditProfileScreen
import com.gio.sabor_android.ui.profile.EditProfileViewModel
import com.gio.sabor_android.ui.profile.ProfileScreen
import com.gio.sabor_android.ui.profile.SettingsScreen
import com.gio.sabor_android.ui.theme.AvocadoGreen
import com.gio.sabor_android.ui.theme.NarangaOrange

// Sealed class containing all app routes and bottom navigation metadata
sealed class Screen(
    val route: String,
    val title: String? = null,
    val icon: ImageVector? = null
) {
    object Login : Screen("login")
    object Register : Screen("register")

    // Bottom Nav Tabs
    object Home : Screen("home", "Home", Icons.Default.Home)
    object Explore : Screen("explore", "Explore", Icons.Default.Explore)
    object Favorites : Screen("favorites", "Favorites", Icons.Default.Favorite)
    object Profile : Screen("profile", "Profile", Icons.Default.Person)
    object Settings : Screen("settings")
    object CreatePost : Screen("create_post")
    object EditProfile : Screen("edit_profile")
}

@Composable
fun NavGraph(
    navController: NavHostController = rememberNavController()
) {
    val authRepository = AuthRepository()
    val startDestination = if (authRepository.getCurrentUser() != null) {
        "main_dashboard"
    } else {
        Screen.Login.route
    }

    // Shared ViewModel scoped to NavGraph so ProfileScreen can seed initial data safely
    val editProfileViewModel: EditProfileViewModel = viewModel()

    NavHost(
        navController = navController,
        startDestination = startDestination
    ) {
        // Login Screen Route
        composable(Screen.Login.route) {
            LoginScreen(
                onLoginSuccess = {
                    navController.navigate("main_dashboard") {
                        popUpTo(Screen.Login.route) { inclusive = true }
                    }
                },
                onGoogleSignInClick = {},
                onNavigateToSignUp = {
                    navController.navigate(Screen.Register.route)
                }
            )
        }

        // Register Screen Route
        composable(Screen.Register.route) {
            RegisterScreen(
                onRegisterSuccess = {
                    navController.navigate("main_dashboard") {
                        popUpTo(Screen.Register.route) { inclusive = true }
                    }
                },
                onGoogleSignUpClick = {},
                onNavigateToLogin = {
                    navController.popBackStack()
                }
            )
        }

        // Main Authenticated Dashboard with Bottom Navigation
        composable("main_dashboard") {
            MainDashboardScreen(
                onLogout = {
                    navController.navigate(Screen.Login.route) {
                        popUpTo("main_dashboard") { inclusive = true }
                    }
                },
                onCreatePostClick = {
                    navController.navigate(Screen.CreatePost.route)
                },
                onEditProfileClick = { currentProfile ->
                    editProfileViewModel.loadInitialData(
                        displayName = currentProfile.displayName,
                        bio = currentProfile.bio,
                        avatarUrl = currentProfile.avatarUrl
                    )
                    navController.navigate(Screen.EditProfile.route)
                }
            )
        }

        // Create Post Screen Route (Full-screen above bottom bar)
        composable(Screen.CreatePost.route) {
            CreatePostScreen(
                onNavigateBack = { navController.popBackStack() },
                onPostSuccessfullyCreated = {
                    navController.popBackStack()
                }
            )
        }

        // Edit Profile Screen Route (Full-screen above bottom bar)
        composable(Screen.EditProfile.route) {
            EditProfileScreen(
                viewModel = editProfileViewModel,
                onNavigateBack = { navController.popBackStack() }
            )
        }
    }
}

@Composable
fun MainDashboardScreen(
    onLogout: () -> Unit = {},
    onCreatePostClick: () -> Unit = {},
    onEditProfileClick: (UserProfile) -> Unit = {}
) {
    val bottomNavController = rememberNavController()

    val items = listOf(
        Screen.Home,
        Screen.Explore,
        Screen.Favorites,
        Screen.Profile
    )

    Scaffold(
        bottomBar = {
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = AvocadoGreen
            ) {
                val navBackStackEntry by bottomNavController.currentBackStackEntryAsState()
                val currentRoute = navBackStackEntry?.destination?.route

                items.forEach { screen ->
                    val isSelected = currentRoute == screen.route
                    NavigationBarItem(
                        icon = { screen.icon?.let { Icon(it, contentDescription = screen.title) } },
                        label = { screen.title?.let { Text(it) } },
                        selected = isSelected,
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = NarangaOrange,
                            selectedTextColor = NarangaOrange,
                            unselectedIconColor = AvocadoGreen.copy(alpha = 0.6f),
                            unselectedTextColor = AvocadoGreen.copy(alpha = 0.6f),
                            indicatorColor = NarangaOrange.copy(alpha = 0.15f)
                        ),
                        onClick = {
                            if (currentRoute != screen.route) {
                                bottomNavController.navigate(screen.route) {
                                    popUpTo(bottomNavController.graph.startDestinationId) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            }
                        }
                    )
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = bottomNavController,
            startDestination = Screen.Home.route,
            modifier = Modifier.padding(innerPadding)
        ) {
            // Home Tab
            composable(Screen.Home.route) {
                HomeScreen(
                    onCreatePostClicked = onCreatePostClick
                )
            }
            // Explore Tab
            composable(Screen.Explore.route) {
                ExploreScreen()
            }
            // Favorites Tab
            composable(Screen.Favorites.route) {
                FavoritesScreen()
            }
            // Profile Tab
            composable(Screen.Profile.route) {
                ProfileScreen(
                    onNavigateToSettings = {
                        bottomNavController.navigate(Screen.Settings.route)
                    },
                    onNavigateToEditProfile = onEditProfileClick
                )
            }
            // Settings Screen
            composable(Screen.Settings.route) {
                SettingsScreen(
                    onBackClick = { bottomNavController.popBackStack() },
                    onLogoutSuccess = onLogout
                )
            }
        }
    }
}