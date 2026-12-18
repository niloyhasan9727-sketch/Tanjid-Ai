package com.example.navigation

import android.app.Application
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.TanjidApplication
import com.example.auth.AuthScreen
import com.example.auth.authStateFlow
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.HomeHudScreen
import com.example.ui.screens.MemoryScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SoulScreen
import com.example.ui.viewmodel.TanjidViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.serialization.Serializable

@Serializable
data object HomeRoute

@Serializable
data object MemoryRoute

@Serializable
data object ChatRoute

@Serializable
data object SoulRoute

@Serializable
data object SettingsRoute

@Composable
fun AppNavigation() {
    val authFlow = remember { Firebase.auth.authStateFlow() }
    val currentUser by authFlow.collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { })
    } else {
        key(user.uid) {
            val app = LocalContext.current.applicationContext as Application
            val container = (app as TanjidApplication).appContainer
            val viewModel: TanjidViewModel = viewModel(
                key = user.uid,
                factory = viewModelFactory {
                    initializer {
                        TanjidViewModel(
                            repository = container.tanjidRepository,
                            aiRepository = container.aiContentRepository,
                            actionExecutor = container.deviceActionExecutor,
                            currentUserId = user.uid,
                        )
                    }
                },
            )

            val navController = rememberNavController()
            NavHost(
                navController = navController,
                startDestination = HomeRoute,
            ) {
                composable<HomeRoute> {
                    HomeHudScreen(
                        viewModel = viewModel,
                        onOpenMemory = { navController.navigate(MemoryRoute) },
                        onOpenChat = { navController.navigate(ChatRoute) },
                        onOpenSoul = { navController.navigate(SoulRoute) },
                        onOpenSettings = { navController.navigate(SettingsRoute) },
                    )
                }
                composable<MemoryRoute> {
                    MemoryScreen(
                        viewModel = viewModel,
                        onBack = { navController.popBackStack() },
                    )
                }
                composable<ChatRoute> {
                    ChatScreen(
                        viewModel = viewModel,
                        onBack = { navController.popBackStack() },
                    )
                }
                composable<SoulRoute> {
                    SoulScreen(
                        viewModel = viewModel,
                        onBack = { navController.popBackStack() },
                    )
                }
                composable<SettingsRoute> {
                    SettingsScreen(
                        viewModel = viewModel,
                        onBack = { navController.popBackStack() },
                    )
                }
            }
        }
    }
}
