package com.ishii.geminiyo

import android.Manifest
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ishii.geminiyo.notification.NotificationHelper
import com.ishii.geminiyo.service.NtfyListenerService
import com.ishii.geminiyo.service.NtfyPollWorker
import com.ishii.geminiyo.ui.MainScreen
import com.ishii.geminiyo.ui.MainViewModel
import com.ishii.geminiyo.ui.SetupScreen
import com.ishii.geminiyo.ui.UiEvent
import com.ishii.geminiyo.ui.theme.GeminiSurface
import com.ishii.geminiyo.ui.theme.GeminiYoTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            GeminiYoTheme {
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()
                val snackbarHostState = remember { SnackbarHostState() }
                val scope = rememberCoroutineScope()

                var hasNotificationPermission by remember {
                    mutableStateOf(NotificationHelper.hasNotificationPermission(this))
                }
                var requestedOnce by remember { mutableStateOf(false) }

                val notificationPermissionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestPermission()
                ) { granted ->
                    hasNotificationPermission = granted || NotificationHelper.hasNotificationPermission(this)
                    if (uiState.profile.hasCompletedSetup) {
                        startBackgroundListening()
                    }
                }

                // Start background listener once setup is complete
                LaunchedEffect(uiState.profile.hasCompletedSetup) {
                    if (uiState.profile.hasCompletedSetup) {
                        startBackgroundListening()
                        if (!hasNotificationPermission && !requestedOnce &&
                            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                        ) {
                            requestedOnce = true
                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    }
                }

                // Collect one-shot UI events (snackbars & send haptics)
                LaunchedEffect(Unit) {
                    viewModel.events.collect { event ->
                        when (event) {
                            is UiEvent.ShowMessage -> {
                                scope.launch {
                                    snackbarHostState.currentSnackbarData?.dismiss()
                                    snackbarHostState.showSnackbar(event.text)
                                }
                            }

                            is UiEvent.YoSentHaptic -> {
                                triggerYoHaptic()
                            }
                        }
                    }
                }

                if (!uiState.isLoaded) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(GeminiSurface)
                    )
                } else if (!uiState.profile.hasCompletedSetup) {
                    SetupScreen(
                        onComplete = { nickname ->
                            viewModel.saveDisplayName(nickname, isInitialSetup = true)
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                !NotificationHelper.hasNotificationPermission(this)
                            ) {
                                requestedOnce = true
                                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        }
                    )
                } else {
                    MainScreen(
                        uiState = uiState,
                        snackbarHostState = snackbarHostState,
                        needsNotificationPermission = !hasNotificationPermission,
                        onRequestNotificationPermission = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        },
                        onTapFriend = { friend -> viewModel.sendYo(friend) },
                        onEditMyName = { newName -> viewModel.saveDisplayName(newName, isInitialSetup = false) },
                        onRenameFriend = { friend, newName -> viewModel.renameFriend(friend.topicId, newName) },
                        onDeleteFriend = { friend -> viewModel.removeFriend(friend) },
                        onShareInviteText = { shareText -> launchShareSheet(shareText) },
                        onInviteCodeCopied = {
                            scope.launch {
                                snackbarHostState.currentSnackbarData?.dismiss()
                                snackbarHostState.showSnackbar("招待コードをコピーしました")
                            }
                        },
                        onAddFriendRaw = { raw, onSuccess ->
                            viewModel.addFriendFromRawInput(raw, onSuccess)
                        }
                    )
                }
            }
        }
    }

    private fun startBackgroundListening() {
        NtfyPollWorker.schedule(applicationContext)
        NtfyListenerService.start(applicationContext)
    }

    private fun launchShareSheet(shareText: String) {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "gemini-yo の招待")
            putExtra(Intent.EXTRA_TEXT, shareText)
        }
        startActivity(Intent.createChooser(sendIntent, "招待テキストを共有"))
    }

    private fun triggerYoHaptic() {
        runCatching {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val manager = getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                manager?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            } ?: return

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                vibrator.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_CLICK))
            } else {
                vibrator.vibrate(VibrationEffect.createOneShot(45L, VibrationEffect.DEFAULT_AMPLITUDE))
            }
        }
    }
}
