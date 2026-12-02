package com.scaryghostcall.app

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.scaryghostcall.app.model.CallPhase
import com.scaryghostcall.app.ui.components.EngineInfoBottomSheet
import com.scaryghostcall.app.ui.screens.GhostCallScreen
import com.scaryghostcall.app.ui.screens.HistoryScreen
import com.scaryghostcall.app.ui.screens.HomeScreen
import com.scaryghostcall.app.ui.theme.ScaryGhostCallTheme
import com.scaryghostcall.app.viewmodel.GhostCallViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ScaryGhostCallTheme {
                ScaryGhostCallRoot()
            }
        }
    }
}

private object Routes {
    const val HOME = "home"
    const val CALL = "call"
    const val HISTORY = "history"
}

@Composable
private fun ScaryGhostCallRoot(
    viewModel: GhostCallViewModel = viewModel()
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val navController = rememberNavController()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    var showEngineSheet by remember { mutableStateOf(false) }
    var showPermissionDeniedDialog by remember { mutableStateOf(false) }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            navController.navigate(Routes.CALL) {
                launchSingleTop = true
            }
            viewModel.startGhostCall()
        } else {
            showPermissionDeniedDialog = true
        }
    }

    // Ensure microphone is never left active if the user backgrounds the app during a call
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP &&
                (uiState.callPhase == CallPhase.ACTIVE || uiState.callPhase == CallPhase.CONNECTING)
            ) {
                viewModel.endCall()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    // Navigate smoothly back home when call transitions to ENDED
    LaunchedEffect(uiState.callPhase) {
        if (uiState.callPhase == CallPhase.ENDED) {
            kotlinx.coroutines.delay(950L)
            viewModel.resetToIdle()
            if (navController.currentDestination?.route == Routes.CALL) {
                navController.popBackStack(Routes.HOME, inclusive = false)
            }
        }
    }

    fun launchCallWithPermissionCheck() {
        val hasMic = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

        if (hasMic) {
            navController.navigate(Routes.CALL) { launchSingleTop = true }
            viewModel.startGhostCall()
        } else {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    NavHost(navController = navController, startDestination = Routes.HOME) {
        composable(Routes.HOME) {
            HomeScreen(
                uiState = uiState,
                onCallGhostClick = ::launchCallWithPermissionCheck,
                onOpenHistory = {
                    navController.navigate(Routes.HISTORY) { launchSingleTop = true }
                },
                onOpenEngineInfo = { showEngineSheet = true }
            )
        }

        composable(Routes.CALL) {
            GhostCallScreen(
                uiState = uiState,
                onToggleMic = viewModel::toggleMicrophone,
                onSendTyped = viewModel::sendTypedMessage,
                onEndCall = viewModel::endCall
            )
        }

        composable(Routes.HISTORY) {
            HistoryScreen(
                records = uiState.history,
                onBack = { navController.popBackStack() },
                onClearHistory = viewModel::clearHistory
            )
        }
    }

    if (showEngineSheet) {
        EngineInfoBottomSheet(
            uiState = uiState,
            onImportModelUri = viewModel::importLocalModel,
            onDismiss = { showEngineSheet = false }
        )
    }

    if (showPermissionDeniedDialog) {
        AlertDialog(
            onDismissRequest = { showPermissionDeniedDialog = false },
            title = { Text("إذن الميكروفون مطلوب") },
            text = {
                Text(
                    "عشان تتكلم مع العفريت بصوتك محتاج تسمح بإذن الميكروفون. " +
                        "لو حابب تدخل المكالمة وتستخدم الكتابة البديلة تقدر تكمل برضه."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showPermissionDeniedDialog = false
                        micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                ) {
                    Text("إعادة المحاولة")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showPermissionDeniedDialog = false
                        navController.navigate(Routes.CALL) { launchSingleTop = true }
                        viewModel.startGhostCall()
                    }
                ) {
                    Text("متابعة بالكتابة")
                }
            }
        )
    }
}
