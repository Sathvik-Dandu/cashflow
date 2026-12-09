package com.cashflow.app.app

import android.graphics.Color
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.LocalActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.cashflow.app.core.ui.theme.Cashflow
import com.cashflow.app.data.auth.Session
import com.cashflow.app.feature.auth.ResetPasswordScreen
import com.cashflow.app.feature.auth.SignInScreen
import com.cashflow.app.feature.auth.SignUpScreen
import com.cashflow.app.feature.launch.BrandLoader
import com.cashflow.app.feature.main.MainShell

private sealed interface RootScreen {
    data object Loading : RootScreen
    data object Auth : RootScreen
    /** Keyed by uid: a different account gets a brand-new screen tree with no leftover state. */
    data class Main(val uid: String) : RootScreen
}

@Composable
fun CashflowAppRoot(vm: AppViewModel = hiltViewModel()) {
    val session by vm.session.collectAsStateWithLifecycle()
    var introDone by rememberSaveable { mutableStateOf(false) }

    val screen: RootScreen = when {
        !introDone -> RootScreen.Loading
        session is Session.SignedIn -> RootScreen.Main((session as Session.SignedIn).uid)
        else -> RootScreen.Auth
    }

    // Light status-bar icons on the loader and in dark mode, dark icons on the light app.
    val activity = LocalActivity.current as? ComponentActivity
    val dark = Cashflow.colors.isDark
    LaunchedEffect(screen is RootScreen.Loading, dark) {
        val bars = if (screen is RootScreen.Loading || dark) SystemBarStyle.dark(Color.TRANSPARENT)
        else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        activity?.enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
    }

    AnimatedContent(
        targetState = screen,
        contentKey = { it },
        transitionSpec = { fadeIn(tween(320)) togetherWith fadeOut(tween(200)) },
        label = "root",
    ) { target ->
        when (target) {
            RootScreen.Loading -> BrandLoader(
                ready = session !is Session.Restoring,
                onFinished = { introDone = true },
            )
            RootScreen.Auth -> AuthFlow()
            is RootScreen.Main -> MainShell(target.uid)
        }
    }
}

@Composable
private fun AuthFlow() {
    val nav = rememberNavController()
    NavHost(nav, startDestination = "sign-in") {
        composable("sign-in") {
            SignInScreen(
                onCreateAccount = { nav.navigate("sign-up") { launchSingleTop = true } },
                onForgotPassword = { email ->
                    nav.currentBackStackEntry?.savedStateHandle?.set("email", email)
                    nav.navigate("reset") { launchSingleTop = true }
                },
            )
        }
        composable("sign-up") { SignUpScreen(onBack = { nav.popBackStack() }) }
        composable("reset") {
            val email = nav.previousBackStackEntry?.savedStateHandle?.get<String>("email").orEmpty()
            ResetPasswordScreen(initialEmail = email, onBack = { nav.popBackStack() })
        }
    }
}
