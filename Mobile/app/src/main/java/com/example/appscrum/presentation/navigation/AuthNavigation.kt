package com.example.appscrum.presentation.navigation

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.appscrum.presentation.auth.AuthViewModel
import com.example.appscrum.presentation.auth.LoginScreen
import com.example.appscrum.presentation.auth.RegisterScreen
import com.example.appscrum.presentation.auth.ProfileScreen
import com.example.appscrum.presentation.auth.EditProfileScreen
import com.example.appscrum.presentation.theme.ThemeSettingsScreen
import com.example.appscrum.presentation.theme.ThemeViewModel

private object Routes {
    const val LOGIN = "login"
    const val REGISTER = "register"
    const val HOME = "home"
    const val PROFILE = "profile"
    const val EDIT_PROFILE = "edit_profile"
    const val SETTINGS = "settings"
}

@Composable
fun AuthNavigation(themeViewModel: ThemeViewModel) {
    val navController = rememberNavController()
    val authViewModel: AuthViewModel = viewModel()

    NavHost(navController = navController, startDestination = Routes.LOGIN) {
        composable(Routes.LOGIN) {
            LoginScreen(
                viewModel = authViewModel,
                onLoginSuccess = {
                    navController.navigate(Routes.HOME) {
                        popUpTo(Routes.LOGIN) {
                            inclusive = true
                        }
                        launchSingleTop = true
                    }
                },
                onRegisterClick = {
                    authViewModel.clearMessages()
                    navController.navigate(Routes.REGISTER)
                }
            )
        }

        composable(Routes.REGISTER) {
            RegisterScreen(
                viewModel = authViewModel,
                onRegisterSuccess = {
                    authViewModel.clearMessages()
                    navController.navigate(Routes.LOGIN) { popUpTo(Routes.REGISTER) { inclusive = true } }
                },
                onLoginClick = {
                    authViewModel.clearMessages()
                    navController.popBackStack()
                }
            )
        }

        composable(Routes.HOME) {
            HomePlaceholder(
                onProfile = { navController.navigate(Routes.PROFILE) },
                onSettings = { navController.navigate(Routes.SETTINGS) },
                onLogout = {
                    authViewModel.logout()
                    navController.navigate(Routes.LOGIN) { popUpTo(Routes.HOME) { inclusive = true } }
                }
            )
        }

        composable(Routes.PROFILE) {
            ProfileScreen(
                viewModel = authViewModel,
                onEditProfile = { navController.navigate(Routes.EDIT_PROFILE) },
                onAccountDeactivated = {
                    navController.navigate(Routes.LOGIN) { popUpTo(Routes.HOME) { inclusive = true }
                        launchSingleTop = true
                    }
                }
            )
        }

        composable(Routes.EDIT_PROFILE) { EditProfileScreen(viewModel = authViewModel, onUpdateSuccess = { navController.popBackStack() }) }
        composable(Routes.SETTINGS) {
            Column {
                Button(onClick = { navController.popBackStack() }) { Text("Regresar") }
                ThemeSettingsScreen(viewModel = themeViewModel)
            }
        }
    }
}

@Composable
private fun HomePlaceholder(onProfile: () -> Unit, onSettings: () -> Unit, onLogout: () -> Unit) {
    Column {
        Text("Sesión iniciada correctamente")
        Button(onClick = onProfile) { Text("Mi perfil") }
        Button(onClick = onSettings) { Text("Apariencia") }
        Button(onClick = onLogout) { Text("Cerrar sesión") }
    }
}