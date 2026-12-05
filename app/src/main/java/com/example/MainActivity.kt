package com.example

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.HelpOutline
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.ModelTraining
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.Help
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.ModelTraining
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.firebase.configureAppCheck
import com.example.model.CaptureMode
import com.example.service.SubtitleForegroundService
import com.example.ui.screens.EnginesAndModelsScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.OverlaySettingsScreen
import com.example.ui.screens.StatusAndGuideScreen
import com.example.ui.theme.DeepSlateSurface
import com.example.ui.theme.FarsiSubTheme
import com.example.ui.theme.MidnightBg
import com.example.ui.theme.TealContainer
import com.example.ui.theme.TealLight
import com.example.ui.theme.TealPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.MainViewModel

private object Routes {
    const val HOME = "home"
    const val OVERLAY = "overlay"
    const val MODELS = "models"
    const val GUIDE = "guide"
}

private data class NavDestination(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check with launch intent before UI or ViewModels
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        setContent {
            FarsiSubTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    FarsiSubRoot()
                }
            }
        }
    }
}

@Composable
fun FarsiSubRoot(viewModel: MainViewModel = viewModel()) {
    val context = LocalContext.current
    val navController = rememberNavController()
    val lifecycleOwner = LocalLifecycleOwner.current

    val captureMode by viewModel.captureMode.collectAsStateWithLifecycle()
    val appearance by viewModel.appearance.collectAsStateWithLifecycle()
    val speechConfig by viewModel.speechConfig.collectAsStateWithLifecycle()
    val translationConfig by viewModel.translationConfig.collectAsStateWithLifecycle()
    val serviceState by viewModel.serviceState.collectAsStateWithLifecycle()
    val speechModels by viewModel.speechModels.collectAsStateWithLifecycle()
    val isMlKitReady by viewModel.isMlKitPersianReady.collectAsStateWithLifecycle()
    val downloadState by viewModel.downloadState.collectAsStateWithLifecycle()
    val deviceCapabilities by viewModel.deviceCapabilities.collectAsStateWithLifecycle()
    val permissions by viewModel.permissions.collectAsStateWithLifecycle()
    val testState by viewModel.testTranslationState.collectAsStateWithLifecycle()

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshAllStatus()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val mediaProjectionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK && result.data != null) {
            SubtitleForegroundService.startInternalAudio(context, result.resultCode, result.data!!)
        } else {
            Toast.makeText(context, "مجوز ضبط صدای داخلی تأیید نشد.", Toast.LENGTH_SHORT).show()
        }
    }

    val overlayPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        viewModel.refreshAllStatus()
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        viewModel.refreshAllStatus()
    }

    fun openOverlayPermissionSettings() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val intent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:${context.packageName}")
            )
            overlayPermissionLauncher.launch(intent)
        }
    }

    fun requestAudioAndNotifPermissions() {
        val perms = buildList {
            add(Manifest.permission.RECORD_AUDIO)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }.toTypedArray()
        audioPermissionLauncher.launch(perms)
    }

    fun openAppDetailsSettings() {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.parse("package:${context.packageName}")
        )
        context.startActivity(intent)
    }

    fun handleStartSubtitleService() {
        viewModel.refreshAllStatus()
        if (!permissions.hasRecordAudioPermission) {
            requestAudioAndNotifPermissions()
            Toast.makeText(context, "ابتدا مجوز دسترسی به صدا را تأیید کنید.", Toast.LENGTH_SHORT).show()
            return
        }
        if (!permissions.hasOverlayPermission) {
            openOverlayPermissionSettings()
            Toast.makeText(context, "ابتدا مجوز پنجره شناور روی سایر برنامه‌ها را فعال کنید.", Toast.LENGTH_SHORT).show()
            return
        }
        if (!viewModel.isSpeechReadyForSelectedMode()) {
            navController.navigate(Routes.MODELS) { launchSingleTop = true }
            Toast.makeText(context, "لطفاً ابتدا مدل تشخیص گفتار انگلیسی را دانلود کنید یا موتور آنلاین را برگزینید.", Toast.LENGTH_LONG).show()
            return
        }

        when (captureMode) {
            CaptureMode.INTERNAL_AUDIO -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val mpm = context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
                    mediaProjectionLauncher.launch(mpm.createScreenCaptureIntent())
                } else {
                    Toast.makeText(context, "ضبط صدای داخلی نیازمند اندروید ۱۰ به بالا است.", Toast.LENGTH_SHORT).show()
                }
            }
            CaptureMode.MICROPHONE -> {
                viewModel.startMicrophoneCapture()
            }
        }
    }

    val destinations = listOf(
        NavDestination(Routes.HOME, "خانه", Icons.Rounded.Home, Icons.Outlined.Home),
        NavDestination(Routes.OVERLAY, "پنجره", Icons.Rounded.Tune, Icons.Outlined.Tune),
        NavDestination(Routes.MODELS, "مدل‌ها", Icons.Rounded.ModelTraining, Icons.Outlined.ModelTraining),
        NavDestination(Routes.GUIDE, "وضعیت", Icons.Rounded.Help, Icons.Outlined.HelpOutline)
    )

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: Routes.HOME

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 720.dp

        Scaffold(
            containerColor = MidnightBg,
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (!useRail) {
                    NavigationBar(containerColor = DeepSlateSurface) {
                        destinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(dest.route) {
                                        popUpTo(Routes.HOME) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label
                                    )
                                },
                                label = { Text(dest.label) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = TealLight,
                                    selectedTextColor = TealLight,
                                    indicatorColor = TealContainer,
                                    unselectedIconColor = TextSecondary,
                                    unselectedTextColor = TextSecondary
                                )
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(containerColor = DeepSlateSurface) {
                        destinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(dest.route) {
                                        popUpTo(Routes.HOME) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label
                                    )
                                },
                                label = { Text(dest.label) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = TealLight,
                                    selectedTextColor = TealLight,
                                    indicatorColor = TealContainer,
                                    unselectedIconColor = TextSecondary,
                                    unselectedTextColor = TextSecondary
                                )
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = Routes.HOME,
                    modifier = Modifier.fillMaxSize()
                ) {
                    composable(Routes.HOME) {
                        HomeScreen(
                            captureMode = captureMode,
                            speechConfig = speechConfig,
                            translationConfig = translationConfig,
                            serviceState = serviceState,
                            permissions = permissions,
                            isSpeechReady = viewModel.isSpeechReadyForSelectedMode(),
                            isMlKitReady = isMlKitReady,
                            downloadState = downloadState,
                            onSelectMode = viewModel::setCaptureMode,
                            onStartClicked = { handleStartSubtitleService() },
                            onStopClicked = viewModel::stopService,
                            onToggleOverlayClicked = viewModel::toggleOverlayVisibility,
                            onRequestOverlayPermission = { openOverlayPermissionSettings() },
                            onRequestAudioPermission = { requestAudioAndNotifPermissions() },
                            onOpenModelsTab = {
                                navController.navigate(Routes.MODELS) { launchSingleTop = true }
                            },
                            onClearHistory = viewModel::clearSubtitleHistory,
                            onGeminiApiKeyChanged = viewModel::setGeminiApiKey
                        )
                    }
                    composable(Routes.OVERLAY) {
                        OverlaySettingsScreen(
                            appearance = appearance,
                            onUpdateAppearance = viewModel::updateAppearance,
                            onResetGeometry = viewModel::resetOverlayGeometry
                        )
                    }
                    composable(Routes.MODELS) {
                        EnginesAndModelsScreen(
                            speechConfig = speechConfig,
                            translationConfig = translationConfig,
                            speechModels = speechModels,
                            isMlKitReady = isMlKitReady,
                            downloadState = downloadState,
                            deviceCapabilities = deviceCapabilities,
                            testState = testState,
                            onSelectSpeechEngine = viewModel::setSpeechEngine,
                            onSelectVoskModel = viewModel::selectVoskModel,
                            onVadSensitivityChanged = viewModel::setVadSensitivity,
                            onAntiRepeatChanged = viewModel::setAntiRepeat,
                            onPartialResultsChanged = viewModel::setPartialResults,
                            onSelectTranslationMode = viewModel::setTranslationMode,
                            onDownloadVoskModel = viewModel::downloadVoskModel,
                            onDeleteVoskModel = viewModel::deleteVoskModel,
                            onDownloadMlKitPersian = viewModel::downloadMlKitPersian,
                            onDeleteMlKitPersian = viewModel::deleteMlKitPersian,
                            onTestTranslate = viewModel::testTranslate
                        )
                    }
                    composable(Routes.GUIDE) {
                        StatusAndGuideScreen(
                            serviceState = serviceState,
                            permissions = permissions,
                            speechConfig = speechConfig,
                            translationConfig = translationConfig,
                            onOpenOverlaySettings = { openOverlayPermissionSettings() },
                            onOpenAppSettings = { openAppDetailsSettings() }
                        )
                    }
                }
            }
        }
    }
}
