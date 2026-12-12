package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.model.DocType
import com.example.ui.components.FullScreenImageViewer
import com.example.ui.screens.DocumentDetailScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.PersonalCardsScreen
import com.example.ui.screens.PinLockScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SetupScreen
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.viewmodel.AuthLockState
import com.example.ui.viewmodel.DocumentViewModel
import com.example.widget.CurrencyRateWorker

class MainActivity : ComponentActivity() {

    private val viewModel: DocumentViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Ensure the 3-hour periodic currency widget sync is scheduled and warm up cache
        CurrencyRateWorker.schedulePeriodicWork(applicationContext)
        setContent {
            MyApplicationTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    VaultRootScreen(viewModel = viewModel)
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        viewModel.onAppForegrounded()
    }

    override fun onStop() {
        super.onStop()
        viewModel.onAppBackgrounded(isChangingConfigurations)
    }
}

private const val ROUTE_HOME = "home"
private const val ROUTE_DETAIL = "detail/{docTypeName}"
private const val ROUTE_PERSONAL_CARDS = "personal_cards"
private const val ROUTE_SETTINGS = "settings"

@Composable
fun VaultRootScreen(viewModel: DocumentViewModel) {
    val authLockState by viewModel.authLockState.collectAsState()
    val userProfile by viewModel.userProfile.collectAsState()
    val pinErrorMessage by viewModel.pinErrorMessage.collectAsState()
    val feedbackMessage by viewModel.userFeedback.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(feedbackMessage) {
        feedbackMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearFeedback()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        when (val lockState = authLockState) {
            is AuthLockState.SetupRequired -> {
                SetupScreen(
                    resetMessage = lockState.resetMessage,
                    onCompleteSetup = { profileName, pin, confirmPin ->
                        viewModel.completeInitialSetup(profileName, pin, confirmPin)
                    }
                )
            }

            is AuthLockState.Locked -> {
                PinLockScreen(
                    userName = userProfile.name,
                    lockStatus = lockState.lockStatus,
                    pinErrorMessage = pinErrorMessage,
                    onSubmitPin = { pin -> viewModel.submitPinAttempt(pin) },
                    onLockoutExpired = { viewModel.refreshLockStatusAfterTimer() }
                )
            }

            is AuthLockState.Unlocked -> {
                AppNavigation(viewModel = viewModel)
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
        )
    }
}

@Composable
fun AppNavigation(viewModel: DocumentViewModel) {
    val navController = rememberNavController()
    val fullScreenTarget by viewModel.fullScreenTarget.collectAsState()

    Box(modifier = Modifier.fillMaxSize()) {
        NavHost(navController = navController, startDestination = ROUTE_HOME) {

            composable(ROUTE_HOME) {
                HomeScreen(
                    viewModel = viewModel,
                    onNavigateToDocument = { docType ->
                        navController.navigate("detail/${docType.name}")
                    },
                    onNavigateToPersonalCards = {
                        navController.navigate(ROUTE_PERSONAL_CARDS)
                    },
                    onNavigateToSettings = {
                        navController.navigate(ROUTE_SETTINGS)
                    }
                )
            }

            composable(
                route = ROUTE_DETAIL,
                arguments = listOf(
                    navArgument("docTypeName") { type = NavType.StringType }
                )
            ) { backStackEntry ->
                val name = backStackEntry.arguments?.getString("docTypeName")
                val docType = DocType.entries.firstOrNull { it.name == name }

                if (docType != null) {
                    DocumentDetailScreen(
                        viewModel = viewModel,
                        docType = docType,
                        onNavigateBack = { navController.popBackStack() }
                    )
                }
            }

            composable(ROUTE_PERSONAL_CARDS) {
                PersonalCardsScreen(
                    viewModel = viewModel,
                    onNavigateBack = { navController.popBackStack() }
                )
            }

            composable(ROUTE_SETTINGS) {
                SettingsScreen(
                    viewModel = viewModel,
                    onNavigateBack = { navController.popBackStack() }
                )
            }
        }

        // Full screen zoomable image preview modal
        fullScreenTarget?.let { target ->
            FullScreenImageViewer(
                title = target.title,
                imagePath = target.imagePath,
                onDismiss = {
                    viewModel.closeFullScreenPreview()
                }
            )
        }
    }
}
