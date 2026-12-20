package com.example.appscrum.presentation.navigation

import android.net.Uri
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.ui.Modifier
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import com.example.appscrum.presentation.team.Panel
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.appscrum.presentation.auth.AuthViewModel
import com.example.appscrum.presentation.auth.ChangePasswordScreen
import com.example.appscrum.presentation.auth.LoginScreen
import com.example.appscrum.presentation.auth.RegisterScreen
import com.example.appscrum.presentation.auth.ProfileScreen
import com.example.appscrum.presentation.auth.EditProfileScreen
import com.example.appscrum.presentation.auth.ForgotPasswordScreen
import com.example.appscrum.presentation.theme.ThemeSettingsScreen
import com.example.appscrum.presentation.theme.ThemeViewModel

private object Routes {
    const val LOGIN = "login"
    const val REGISTER = "register"
    const val HOME = "home"
    const val PROFILE = "profile"
    const val EDIT_PROFILE = "edit_profile"
    const val CHANGE_PASSWORD = "change_password"
    const val SETTINGS = "settings"
    const val FORGOT_PASSWORD = "forgot_password"
}

@Composable
fun AuthNavigation(themeViewModel: ThemeViewModel, resetPasswordToken: String? = null, onResetPasswordTokenHandled: () -> Unit = {}) {
    val navController = rememberNavController()
    val authViewModel: AuthViewModel = viewModel()

    LaunchedEffect(resetPasswordToken) {
        val token = resetPasswordToken

        if (!token.isNullOrBlank()) {
            authViewModel.clearMessages()
            navController.navigate("reset_password/${Uri.encode(token)}") { launchSingleTop = true }
            onResetPasswordTokenHandled()
        }
    }

    NavHost(navController = navController, startDestination = Routes.LOGIN, modifier = Modifier.safeDrawingPadding()) {
        composable(Routes.LOGIN) {
            LoginScreen(
                viewModel = authViewModel,
                onLoginSuccess = {
                    navController.navigate(Routes.HOME) {
                        popUpTo(Routes.LOGIN) { inclusive = true }
                        launchSingleTop = true
                    }
                },
                onRegisterClick = {
                    authViewModel.clearMessages()
                    navController.navigate(Routes.REGISTER)
                },
                onForgotPasswordClick = {
                    authViewModel.clearMessages()
                    navController.navigate(Routes.FORGOT_PASSWORD)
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
            val estado by authViewModel.uiState.collectAsState()
            if (estado.isAuthenticated) {
                Panel(
                    api = authViewModel.equipo,
                    correo = estado.profile?.email ?: estado.user?.email.orEmpty(),
                    perfil = { navController.navigate(Routes.PROFILE) },
                    apariencia = { navController.navigate(Routes.SETTINGS) },
                    salir = authViewModel::logout
                )
            } else if (!estado.isLoading) {
                LaunchedEffect(Unit) {
                    navController.navigate(Routes.LOGIN) {
                        popUpTo(Routes.HOME) { inclusive = true }
                        launchSingleTop = true
                    }
                }
            }
        }

        composable(Routes.PROFILE) {
            ProfileScreen(
                viewModel = authViewModel,
                onEditProfile = { navController.navigate(Routes.EDIT_PROFILE) },
                onAccountDeactivated = {
                    navController.navigate(Routes.LOGIN) {
                        popUpTo(Routes.HOME) { inclusive = true }
                        launchSingleTop = true
                    }
                }
            )
        }

        composable(Routes.EDIT_PROFILE) {
            EditProfileScreen(
                viewModel = authViewModel,
                onUpdateSuccess = { navController.popBackStack() },
                onChangePasswordClick = {
                    authViewModel.clearMessages()
                    navController.navigate(Routes.CHANGE_PASSWORD)
                }
            )
        }

        composable(Routes.CHANGE_PASSWORD) {
            ChangePasswordScreen(
                viewModel = authViewModel,
                onPasswordChangeSuccess = {
                    navController.navigate(Routes.LOGIN) {
                        popUpTo(Routes.HOME) { inclusive = true }
                        launchSingleTop = true
                    }
                }
            )
        }

        composable(Routes.SETTINGS) {
            Column {
                Button(onClick = { navController.popBackStack() }) { Text("Regresar") }
                ThemeSettingsScreen(viewModel = themeViewModel)
            }
        }

        composable(Routes.FORGOT_PASSWORD) {
            ForgotPasswordScreen(
                viewModel = authViewModel,
                onBackToLogin = { navController.popBackStack() }
            )
        }
    }
}