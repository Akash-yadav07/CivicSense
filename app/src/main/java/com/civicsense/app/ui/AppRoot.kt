package com.civicsense.app.ui

import android.net.Uri
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.civicsense.app.AppContainer
import com.civicsense.app.CivicSenseApp
import com.civicsense.app.data.UserProfile
import com.civicsense.app.ui.auth.AuthScreen
import com.civicsense.app.ui.auth.AuthViewModel
import com.civicsense.app.ui.detail.DetailScreen
import com.civicsense.app.ui.home.HomeScreen
import com.civicsense.app.ui.report.CameraScreen

@Composable
fun rememberContainer(): AppContainer {
    val ctx = LocalContext.current.applicationContext
    return remember { (ctx as CivicSenseApp).container }
}

fun <T : ViewModel> simpleFactory(builder: () -> T): ViewModelProvider.Factory =
    object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <V : ViewModel> create(modelClass: Class<V>): V = builder() as V
    }

@Composable
fun AppRoot() {
    val container = rememberContainer()
    val authVm: AuthViewModel = viewModel(factory = simpleFactory { AuthViewModel(container.authRepo) })
    val state by authVm.state.collectAsStateWithLifecycle()

    when {
        state.initializing -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        state.profile == null -> AuthScreen(authVm)
        else -> MainNav(container, state.profile!!, onLogout = authVm::logout)
    }
}

@Composable
private fun MainNav(container: AppContainer, profile: UserProfile, onLogout: () -> Unit) {
    val nav = rememberNavController()
    NavHost(navController = nav, startDestination = "home") {
        composable("home") { entry ->
            HomeScreen(
                profile = profile,
                container = container,
                savedStateHandle = entry.savedStateHandle,
                onOpenCamera = { nav.navigate("camera") },
                onOpenReport = { id -> nav.navigate("detail/$id") },
                onLogout = onLogout
            )
        }
        composable(
            "detail/{id}",
            arguments = listOf(navArgument("id") { type = NavType.StringType })
        ) { entry ->
            DetailScreen(
                reportId = entry.arguments?.getString("id").orEmpty(),
                profile = profile,
                container = container,
                savedStateHandle = entry.savedStateHandle,
                onOpenCamera = { nav.navigate("camera") },
                onBack = { nav.popBackStack() }
            )
        }
        composable("camera") {
            CameraScreen(
                onCaptured = { uri: Uri ->
                    nav.previousBackStackEntry?.savedStateHandle?.set("captured_uri", uri.toString())
                    nav.popBackStack()
                },
                onClose = { nav.popBackStack() }
            )
        }
    }
}
