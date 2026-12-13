package com.tuneflow.tv

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.core.content.FileProvider
import androidx.core.content.pm.PackageInfoCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.tuneflow.core.design.LanguageStore
import com.tuneflow.core.design.TuneFlowChromeColors
import com.tuneflow.core.design.TuneFlowThemes
import com.tuneflow.core.design.isCompactScreen
import com.tuneflow.core.design.isPortraitScreen
import com.tuneflow.core.design.isTelevision
import com.tuneflow.core.design.tr
import com.tuneflow.core.network.AccessibilityPreferencesStore
import com.tuneflow.core.network.AppUpdateRepositoryFactory
import com.tuneflow.core.network.AppearanceMode
import com.tuneflow.core.network.COMPRESSED_DOWNLOAD_KBPS
import com.tuneflow.core.network.DataStoreSessionProvider
import com.tuneflow.core.network.FullScreenDelay
import com.tuneflow.core.network.MotionPreference
import com.tuneflow.core.network.PlaybackPreferencesStore
import com.tuneflow.core.network.PlaylistFavoriteStore
import com.tuneflow.core.network.PlaylistUsageStore
import com.tuneflow.core.network.SearchHistoryStore
import com.tuneflow.core.network.SessionStore
import com.tuneflow.core.network.ThemePreferencesStore
import com.tuneflow.core.network.TrackFavoriteStore
import com.tuneflow.core.network.TrackStreamOptions
import com.tuneflow.core.network.UpdateChannel
import com.tuneflow.core.player.FLAC_AUDIO_MIME_TYPE
import com.tuneflow.core.player.MPEG_AUDIO_MIME_TYPE
import com.tuneflow.core.player.PlaybackPhase
import com.tuneflow.core.player.PlaybackQueue
import com.tuneflow.core.player.PlayerGraph
import com.tuneflow.core.player.QueueItem
import com.tuneflow.core.player.TuneFlowPlaybackService
import com.tuneflow.feature.auth.AuthRepository
import com.tuneflow.feature.auth.LoginScreen
import com.tuneflow.feature.browse.BrowseRepository
import com.tuneflow.feature.browse.FileBrowseCacheStorage
import com.tuneflow.feature.browse.downloads.DownloadContext
import com.tuneflow.feature.browse.downloads.Downloads
import com.tuneflow.feature.browse.downloads.LocalCopy
import com.tuneflow.feature.browse.downloads.LocalDownloads
import com.tuneflow.feature.playback.LocalComfortRequest
import com.tuneflow.feature.playback.LocalFullScreenRequest
import com.tuneflow.feature.playback.LyricsRepository
import com.tuneflow.feature.video.VideoViewModel
import com.tuneflow.feature.video.hasVisiblePlayer
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

class MainActivity : ComponentActivity() {
    private lateinit var playerManager: com.tuneflow.core.player.TvPlayerManager
    private lateinit var playbackServiceIntent: Intent
    private var isAppExitInProgress = false
    private val userActivityEvents = MutableSharedFlow<UserInputCategory>(extraBufferCapacity = 32)
    private val wakeConsumedKeyCodes = mutableSetOf<Int>()
    private val videoConsumedKeyCodes = mutableSetOf<Int>()
    private var videoMediaKeyHandler: ((Int) -> Boolean)? = null
    private var isExternalUpdateFlowInProgress = false
    private lateinit var diagnosticLog: DiagnosticLog

    private val screensaver = PlaybackScreensaverController()

    @Suppress("CyclomaticComplexMethod", "LongMethod")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        diagnosticLog = DiagnosticLog(filesDir)
        diagnosticLog.installCrashHandler()
        diagnosticLog.add(
            "app started, version ${BuildConfig.VERSION_NAME}, " +
                "Android ${Build.VERSION.SDK_INT}, ${Build.MANUFACTURER} ${Build.MODEL}",
        )
        val crashedBefore = diagnosticLog.consumeCrash()

        val sessionStore = SessionStore(applicationContext)
        val searchHistoryStore = SearchHistoryStore(applicationContext)
        val playlistFavoriteStore = PlaylistFavoriteStore(applicationContext, sessionStore)
        val playlistUsageStore = PlaylistUsageStore(applicationContext, sessionStore)
        val playbackPreferencesStore = PlaybackPreferencesStore(applicationContext)
        val accessibilityPreferencesStore = AccessibilityPreferencesStore(applicationContext)
        val themePreferencesStore = ThemePreferencesStore(applicationContext, sessionStore)
        val authRepository = AuthRepository(sessionStore)
        val favoriteStore = TrackFavoriteStore(DataStoreSessionProvider(sessionStore))
        // Downloading is for phones and tablets.
        val downloads = if (isTelevision(resources.configuration)) null else Downloads.get(applicationContext)
        val browseRepository =
            BrowseRepository(
                sessionStore = sessionStore,
                favoriteStore = favoriteStore,
                cacheStorage = FileBrowseCacheStorage(applicationContext),
                localCopies = { session, trackId -> downloads?.localCopy(session, trackId) },
            )
        val lyricsRepository = LyricsRepository(sessionStore)
        val pendingScrobbles = StoredPendingScrobbles(applicationContext)
        val scrobbleReporter = NavidromeScrobbleReporter(sessionStore, pendingScrobbles)
        // Plays left unsent by a former session are sent now, or when the network allows.
        if (pendingScrobbles.all().isNotEmpty()) StoredPendingScrobbles.schedule(applicationContext)
        val appUpdateCoordinator =
            AppUpdateCoordinator(
                repository =
                    AppUpdateRepositoryFactory.create(
                        if (BuildConfig.BETA_CHANNEL) UpdateChannel.Beta else UpdateChannel.Stable,
                    ),
                promptStore = SharedPreferencesAppUpdatePromptStore(applicationContext),
                updateCacheDirectory = File(cacheDir, "updates"),
                currentVersion = BuildConfig.VERSION_NAME,
                scope = lifecycleScope,
                onError = { diagnosticLog.add("update: error, ${it.javaClass.name}: ${it.message}") },
            )
        lifecycleScope.launch {
            appUpdateCoordinator.state
                .map { it.journalLine() }
                .distinctUntilChanged()
                .collect(diagnosticLog::add)
        }
        playerManager = PlayerGraph.get(applicationContext)
        lifecycleScope.launch {
            radioJournal(playerManager.queue, playerManager.playbackStatus).collect(diagnosticLog::add)
        }
        playerManager.setScrobbleReporter(scrobbleReporter)
        playbackServiceIntent = Intent(this, TuneFlowPlaybackService::class.java)
        startService(playbackServiceIntent)
        lifecycleScope.launch {
            playbackPreferencesStore.keepPlayingInBackgroundFlow.collect { enabled ->
                playerManager.setKeepsPlayingInBackground(enabled && isCompactScreen(resources.configuration))
            }
        }
        monitorAppUpdates(appUpdateCoordinator)

        val videoOverlayHost =
            FrameLayout(this).apply {
                visibility = View.GONE
                clipChildren = true
                clipToPadding = true
            }

        LanguageStore.load(applicationContext)

        setContent {
            val currentThemeId by themePreferencesStore.currentThemeIdFlow.collectAsStateWithLifecycle(
                initialValue = ThemePreferencesStore.DEFAULT_THEME_ID,
            )
            val motionPreference by accessibilityPreferencesStore.motionPreferenceFlow.collectAsStateWithLifecycle(
                initialValue = AccessibilityPreferencesStore.DEFAULT_MOTION_PREFERENCE,
            )
            val isSystemMotionEnabled =
                remember {
                    Build.VERSION.SDK_INT < Build.VERSION_CODES.O || ValueAnimator.areAnimatorsEnabled()
                }
            val motionEnabled =
                remember(motionPreference, isSystemMotionEnabled) {
                    when (motionPreference) {
                        MotionPreference.Always -> false
                        MotionPreference.Never -> true
                        MotionPreference.System -> isSystemMotionEnabled
                    }
                }
            var previewThemeId by rememberSaveable { mutableStateOf<String?>(null) }
            val storedAppearance by themePreferencesStore.appearanceFlow.collectAsStateWithLifecycle(initialValue = null)
            // Nothing chosen: a phone follows its own setting, a television stays dark.
            val appearance =
                storedAppearance
                    ?: if (isTelevision(LocalConfiguration.current)) AppearanceMode.Dark else AppearanceMode.System
            val darkPages =
                when (appearance) {
                    AppearanceMode.Dark -> true
                    AppearanceMode.Light -> false
                    AppearanceMode.System -> isSystemInDarkTheme()
                }
            val activeTheme =
                remember(previewThemeId, currentThemeId, darkPages) {
                    TuneFlowThemes.fromId(previewThemeId ?: currentThemeId).forAppearance(darkPages)
                }
            // The clock and icons of the system bars stay readable over the page behind them.
            val view = LocalView.current
            val lightBars = activeTheme.colorScheme.background.luminance() > 0.5f
            SideEffect {
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = lightBars
                    isAppearanceLightNavigationBars = lightBars
                }
                window.decorView.setBackgroundColor(activeTheme.colorScheme.background.toArgb())
            }
            var showSettingsDialog by rememberSaveable { mutableStateOf(false) }
            var showLogAfterCrash by rememberSaveable { mutableStateOf(crashedBefore) }
            var logText by remember { mutableStateOf(if (crashedBefore) diagnosticLog.read() else null) }

            TuneFlowTheme(theme = activeTheme, motionEnabled = motionEnabled) {
                val updateState by appUpdateCoordinator.state.collectAsStateWithLifecycle()
                val updateCheckState by appUpdateCoordinator.checkState.collectAsStateWithLifecycle()
                var showAboutDialog by rememberSaveable { mutableStateOf(false) }
                val buildInfo =
                    remember {
                        AppBuildInfo(
                            appName = getString(R.string.app_name),
                            versionName = BuildConfig.VERSION_NAME,
                            versionCode = BuildConfig.VERSION_CODE,
                            applicationId = BuildConfig.APPLICATION_ID,
                            channel = if (BuildConfig.BETA_CHANNEL) "Beta" else "Stable",
                        )
                    }
                val installPermissionLauncher =
                    rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
                        isExternalUpdateFlowInProgress = false
                        appUpdateCoordinator.onInstallPermissionResult(canInstallPackages())
                    }
                val authViewModel: com.tuneflow.feature.auth.AuthViewModel =
                    viewModel(
                        factory = authViewModelFactory(authRepository, sessionStore),
                    )
                val authState by authViewModel.uiState.collectAsStateWithLifecycle()
                val currentSession by sessionStore.sessionFlow.collectAsStateWithLifecycle(initialValue = null)
                LaunchedEffect(Unit) {
                    sessionStore.sessionFlow.collect { session ->
                        browseRepository.synchronizeSession(session)
                    }
                }

                if (!authState.isLoggedIn) {
                    TuneFlowChromeColors {
                        LoginScreen(
                            viewModel = authViewModel,
                            logoResId = R.drawable.ic_tuneflow_brand,
                            backgroundResId = R.drawable.login_background,
                            screenScaleFactor = screenScale(),
                        )
                    }
                } else {
                    val session = currentSession
                    val keepFavorites by (downloads?.keepFavorites ?: MutableStateFlow(false)).collectAsStateWithLifecycle()
                    LaunchedEffect(downloads, session, keepFavorites) {
                        if (downloads == null || session == null || !keepFavorites) return@LaunchedEffect
                        while (true) {
                            browseRepository.getFavorites().getOrNull()?.let { downloads.syncFavorites(session, it.tracks) }
                            delay(FAVORITES_SYNC_PERIOD_MS)
                        }
                    }
                    val downloadContext =
                        remember(downloads, session) {
                            if (downloads != null && session != null) DownloadContext(downloads, session) else null
                        }
                    CompositionLocalProvider(LocalDownloads provides downloadContext) {
                        TuneFlowShell(
                            browseRepository = browseRepository,
                            favoriteStore = favoriteStore,
                            playlistFavoriteStore = playlistFavoriteStore,
                            playlistUsageStore = playlistUsageStore,
                            playerManager = playerManager,
                            sessionStore = sessionStore,
                            playbackPreferencesStore = playbackPreferencesStore,
                            searchHistoryStore = searchHistoryStore,
                            lyricsRepository = lyricsRepository,
                            scrobbleReporter = scrobbleReporter,
                            videoOverlayHost = videoOverlayHost,
                            userActivityEvents = userActivityEvents,
                            screensaver = screensaver,
                            onVideoMediaKeyHandlerChanged = { videoMediaKeyHandler = it },
                            appVersionName = BuildConfig.VERSION_NAME,
                            onOpenAbout = { showAboutDialog = true },
                            onExitApp = ::closeAppToSystem,
                        )
                    }
                }

                if (showAboutDialog) {
                    AppAboutDialog(
                        buildInfo = buildInfo,
                        accountUsername = currentSession?.username,
                        accountServerUrl = currentSession?.serverUrl,
                        updateCheckState = updateCheckState,
                        onCheckForUpdates = appUpdateCoordinator::checkNow,
                        onLogout = {
                            showAboutDialog = false
                            playerManager.stopAndClear()
                            authViewModel.logout()
                        },
                        onOpenSettings = {
                            showAboutDialog = false
                            showSettingsDialog = true
                        },
                        onDismiss = { showAboutDialog = false },
                    )
                }

                if (showSettingsDialog) {
                    AppSettingsDialog(
                        currentThemeId = currentThemeId,
                        onPreviewTheme = { previewThemeId = it },
                        onSaveTheme = { themeId ->
                            lifecycleScope.launch {
                                themePreferencesStore.setThemeId(themeId)
                            }
                            previewThemeId = null
                            showSettingsDialog = false
                        },
                        onCancelTheme = {
                            previewThemeId = null
                            showSettingsDialog = false
                        },
                        currentAppearance = appearance,
                        onAppearanceSelected = { mode ->
                            lifecycleScope.launch { themePreferencesStore.setAppearance(mode) }
                        },
                        currentMotionPreference = motionPreference,
                        onMotionPreferenceSelected = { preference ->
                            lifecycleScope.launch {
                                accessibilityPreferencesStore.setMotionPreference(preference)
                            }
                        },
                        onOpenLog = { logText = diagnosticLog.read() },
                        downloads = downloads,
                        onRefreshLibrary = { refreshLibrary(browseRepository) }.takeIf { authState.isLoggedIn },
                    )
                }

                LaunchedEffect(updateState) {
                    if (updateState is AppUpdateUiState.Available) {
                        showAboutDialog = false
                        showSettingsDialog = false
                    }
                    val ready = updateState as? AppUpdateUiState.ReadyToInstall ?: return@LaunchedEffect
                    diagnosticLog.add("update: opening the Android installer")
                    val errorMessage = launchPackageInstaller(ready.apkFile)
                    diagnosticLog.add("update: installer result, ${errorMessage ?: "opened"}")
                    if (errorMessage == null) {
                        appUpdateCoordinator.installerLaunched()
                    } else {
                        appUpdateCoordinator.installPreparationFailed(errorMessage)
                    }
                }

                AppUpdateDialog(
                    state = updateState,
                    onUpdateNow = {
                        diagnosticLog.add("update: button pressed, install allowed: ${canInstallPackages()}")
                        if (canInstallPackages()) {
                            appUpdateCoordinator.startDownload()
                        } else {
                            appUpdateCoordinator.requireInstallPermission()
                        }
                    },
                    onOpenInstallSettings = {
                        val settingsIntent = installPermissionSettingsIntent()
                        if (settingsIntent == null) {
                            appUpdateCoordinator.permissionSettingsUnavailable()
                        } else {
                            try {
                                isExternalUpdateFlowInProgress = true
                                installPermissionLauncher.launch(settingsIntent)
                            } catch (_: ActivityNotFoundException) {
                                isExternalUpdateFlowInProgress = false
                                appUpdateCoordinator.permissionSettingsUnavailable()
                            } catch (_: SecurityException) {
                                isExternalUpdateFlowInProgress = false
                                appUpdateCoordinator.permissionSettingsUnavailable()
                            }
                        }
                    },
                    onRetry = appUpdateCoordinator::retryDownload,
                    onLater = appUpdateCoordinator::snooze,
                )

                // Last, so that it opens above the other windows.
                logText?.let { text ->
                    DiagnosticLogDialog(
                        text = text,
                        afterCrash = showLogAfterCrash,
                        onCopy = { copyToClipboard(this@MainActivity, text) },
                        onShare = {
                            // Leaving for the sharing window must not close the application.
                            isExternalUpdateFlowInProgress = true
                            if (!shareText(this@MainActivity, text)) isExternalUpdateFlowInProgress = false
                        },
                        onClear = {
                            diagnosticLog.clear()
                            logText = ""
                        },
                        onDismiss = {
                            logText = null
                            showLogAfterCrash = false
                        },
                    )
                }
            }
        }
        addContentView(
            videoOverlayHost,
            FrameLayout.LayoutParams(1, 1),
        )
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (!isExternalUpdateFlowInProgress && !playerManager.keepsPlayingInBackground.value) closeAppToSystem()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) applySystemBars(resources.configuration)
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        applySystemBars(newConfig)
    }

    /**
     * Held sideways, a phone screen is too low to also show the system bars: a swipe from an edge brings
     * them back. Held upright, they stay. A television has none.
     */
    private fun applySystemBars(configuration: Configuration) {
        val portrait = isPortraitScreen(configuration)
        if (!portrait && !isCompactScreen(configuration)) return
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowCompat.getInsetsController(window, window.decorView).apply {
            if (portrait) {
                show(WindowInsetsCompat.Type.systemBars())
            } else {
                systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                hide(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    override fun onResume() {
        super.onResume()
        isExternalUpdateFlowInProgress = false
        // The system may have stopped the playback service while the application was away.
        startService(playbackServiceIntent)
    }

    @SuppressLint("RestrictedApi")
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        return when {
            event.keyCode in videoConsumedKeyCodes -> {
                if (event.action == KeyEvent.ACTION_UP) {
                    videoConsumedKeyCodes.remove(event.keyCode)
                }
                true
            }
            event.keyCode in wakeConsumedKeyCodes -> {
                if (event.action == KeyEvent.ACTION_UP) {
                    wakeConsumedKeyCodes.remove(event.keyCode)
                }
                true
            }
            event.action != KeyEvent.ACTION_DOWN -> super.dispatchKeyEvent(event)
            else -> {
                userActivityEvents.tryEmit(classifyUserInput(event.keyCode))
                handleKeyDown(event)
            }
        }
    }

    private fun handleKeyDown(event: KeyEvent): Boolean {
        val state = screensaver.state.value
        val radio = playerManager.queue.value.currentItem?.isLive == true
        return when (val action = resolveScreensaverKeyAction(state.active, event.keyCode, radio)) {
            ScreensaverKeyAction.RecordAndDispatch -> dispatchVideoMediaKeyOrSystem(event)
            ScreensaverKeyAction.DispatchMedia -> dispatchFullScreenMediaKey(event)
            else -> {
                applyFullScreenKey(action, state.selectedControl)
                wakeConsumedKeyCodes += event.keyCode
                true
            }
        }
    }

    private fun applyFullScreenKey(
        action: ScreensaverKeyAction,
        selected: FullScreenControl,
    ) {
        when (action) {
            ScreensaverKeyAction.CloseAndConsume -> screensaver.dismiss()
            ScreensaverKeyAction.SelectPrevious -> screensaver.moveSelection(-1)
            ScreensaverKeyAction.SelectNext -> screensaver.moveSelection(1)
            ScreensaverKeyAction.Activate -> performFullScreenControl(selected, playerManager)
            else -> Unit
        }
    }

    @SuppressLint("RestrictedApi")
    private fun dispatchFullScreenMediaKey(event: KeyEvent): Boolean =
        if (videoMediaKeyHandler?.invoke(event.keyCode) == true) {
            videoConsumedKeyCodes += event.keyCode
            true
        } else if (handleScreensaverMediaKey(event.keyCode)) {
            wakeConsumedKeyCodes += event.keyCode
            true
        } else {
            super.dispatchKeyEvent(event)
        }

    private fun refreshLibrary(browseRepository: BrowseRepository) {
        lifecycleScope.launch {
            clearCoverCache(applicationContext)
            browseRepository.refreshLibrary()
        }
    }

    private fun monitorAppUpdates(appUpdateCoordinator: AppUpdateCoordinator) {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                appUpdateCoordinator.monitor()
            }
        }
    }

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_DOWN) userActivityEvents.tryEmit(UserInputCategory.Touch)
        return super.dispatchTouchEvent(event)
    }

    private fun handleScreensaverMediaKey(keyCode: Int): Boolean =
        when (resolveMediaPlaybackAction(keyCode)) {
            MediaPlaybackAction.Toggle -> {
                if (playerManager.isPlaying.value) playerManager.pause() else playerManager.play()
                true
            }
            MediaPlaybackAction.Play -> {
                playerManager.play()
                true
            }
            MediaPlaybackAction.Pause -> {
                playerManager.pause()
                true
            }
            MediaPlaybackAction.Next -> {
                playerManager.next()
                true
            }
            MediaPlaybackAction.Previous -> {
                playerManager.previous()
                true
            }
            MediaPlaybackAction.Stop -> {
                playerManager.stopAndClear()
                true
            }
            MediaPlaybackAction.DispatchToSystem -> false
        }

    @SuppressLint("RestrictedApi")
    private fun dispatchVideoMediaKeyOrSystem(event: KeyEvent): Boolean =
        if (videoMediaKeyHandler?.invoke(event.keyCode) == true) {
            videoConsumedKeyCodes += event.keyCode
            true
        } else {
            super.dispatchKeyEvent(event)
        }

    private fun closeAppToSystem() {
        if (isAppExitInProgress) return
        isAppExitInProgress = true
        diagnosticLog.add("app closed")
        // Removes the playback notification before the service stops.
        playerManager.setKeepsPlayingInBackground(false)
        playerManager.pause()
        stopService(playbackServiceIntent)
        PlayerGraph.release()
        finishAffinity()
        finishAndRemoveTask()
    }

    private fun canInstallPackages(): Boolean = Build.VERSION.SDK_INT < Build.VERSION_CODES.O || packageManager.canRequestPackageInstalls()

    private fun installPermissionSettingsIntent(): Intent? =
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            null
        } else {
            val appSettingsIntent =
                Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:$packageName"),
                )
            val securitySettingsIntent = Intent(Settings.ACTION_SECURITY_SETTINGS)
            appSettingsIntent.takeIf { it.resolveActivity(packageManager) != null }
                ?: securitySettingsIntent.takeIf { it.resolveActivity(packageManager) != null }
        }

    private fun launchPackageInstaller(apkFile: File): String? {
        val validationError = validateDownloadedPackage(apkFile)
        return if (validationError != null) {
            validationError
        } else {
            try {
                val apkUri = FileProvider.getUriForFile(this, "$packageName.fileprovider", apkFile)
                val installerIntent =
                    Intent(Intent.ACTION_VIEW).apply {
                        setDataAndType(apkUri, APK_CONTENT_TYPE)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                if (installerIntent.resolveActivity(packageManager) == null) {
                    "Android package installer is unavailable on this device."
                } else {
                    isExternalUpdateFlowInProgress = true
                    startActivity(installerIntent)
                    null
                }
            } catch (_: ActivityNotFoundException) {
                isExternalUpdateFlowInProgress = false
                "Android package installer could not be opened."
            } catch (_: IllegalArgumentException) {
                isExternalUpdateFlowInProgress = false
                "Android package installer could not be opened."
            } catch (_: SecurityException) {
                isExternalUpdateFlowInProgress = false
                "Android package installer could not be opened."
            }
        }
    }

    private fun validateDownloadedPackage(apkFile: File): String? {
        val archiveInfo = packageArchiveInfo(apkFile)
        val installedInfo = installedPackageInfo()
        return when {
            archiveInfo == null -> "Downloaded file is not a valid Android package."
            archiveInfo.packageName != packageName -> "Downloaded APK belongs to a different app."
            installedInfo == null -> "Installed TuneFlowX version could not be verified."
            PackageInfoCompat.getLongVersionCode(archiveInfo) <= PackageInfoCompat.getLongVersionCode(installedInfo) ->
                "Downloaded APK does not have a newer Android version code."
            else -> null
        }
    }

    @Suppress("DEPRECATION")
    private fun packageArchiveInfo(apkFile: File): PackageInfo? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.getPackageArchiveInfo(apkFile.path, PackageManager.PackageInfoFlags.of(0))
        } else {
            packageManager.getPackageArchiveInfo(apkFile.path, 0)
        }

    @Suppress("DEPRECATION")
    private fun installedPackageInfo(): PackageInfo? =
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                packageManager.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0))
            } else {
                packageManager.getPackageInfo(packageName, 0)
            }
        } catch (_: PackageManager.NameNotFoundException) {
            null
        }
}

private const val APK_CONTENT_TYPE = "application/vnd.android.package-archive"

internal fun com.tuneflow.core.network.TrackSummary.toQueueItem(
    streamOptions: TrackStreamOptions,
    preferDirectWithFallback: Boolean,
): QueueItem {
    val directMimeType = directStreamMimeType()
    val directFormatLabel = directStreamFormatLabel(directMimeType)
    return QueueItem(
        id = id,
        title = title,
        artist = artist,
        album = album,
        artUrl = artUrl,
        streamUrl = if (preferDirectWithFallback) streamOptions.directUrl else streamOptions.fallbackMp3Url,
        fallbackStreamUrl = if (preferDirectWithFallback) streamOptions.fallbackMp3Url else null,
        streamFormatLabel = if (preferDirectWithFallback) directFormatLabel else "MP3",
        streamBitrateLabel = if (preferDirectWithFallback) "Original" else "Max",
        durationMs = durationSec * 1000L,
        streamMimeType = if (preferDirectWithFallback) directMimeType else MPEG_AUDIO_MIME_TYPE,
        directStreamMimeType = directMimeType,
        directStreamFormatLabel = directFormatLabel,
        isFavorite = isFavorite,
        albumId = albumId,
        artistId = artistId,
    )
}

/** Plays the downloaded file; the server stays there in case the file cannot be read. */
internal fun QueueItem.withLocalCopy(
    local: LocalCopy?,
    streamOptions: TrackStreamOptions,
): QueueItem {
    if (local == null) return this
    return copy(
        streamUrl = Uri.fromFile(local.audio).toString(),
        fallbackStreamUrl = streamOptions.fallbackMp3Url,
        streamFormatLabel = if (local.compressed) "MP3" else directStreamFormatLabel,
        streamBitrateLabel = if (local.compressed) "$COMPRESSED_DOWNLOAD_KBPS" else "Original",
        streamMimeType = if (local.compressed) MPEG_AUDIO_MIME_TYPE else directStreamMimeType,
        artUrl = local.cover?.let { Uri.fromFile(it).toString() } ?: artUrl,
    )
}

private val QueueItem.playsLocalFile: Boolean
    get() = streamUrl.startsWith("file:")

/** The format actually played, which differs from the preference for an MP3 track or after a fallback. */
internal fun streamModeLabel(
    item: QueueItem?,
    preferDirectWithFallback: Boolean,
): String = item?.streamFormatLabel ?: if (preferDirectWithFallback) "FLAC" else "MP3"

/** Neither an MP3 original nor a downloaded file has another format to offer: the preference is left alone. */
internal fun canChangeStreamFormat(item: QueueItem?): Boolean =
    item?.isLive != true && item?.playsLocalFile != true && item?.directStreamFormatLabel != "MP3"

private fun com.tuneflow.core.network.TrackSummary.directStreamMimeType(): String? {
    val normalizedContentType = contentType?.trim()?.lowercase(Locale.ROOT)
    return when (normalizedContentType) {
        "audio/flac", "audio/x-flac" -> FLAC_AUDIO_MIME_TYPE
        "audio/mp3", "audio/mpeg" -> MPEG_AUDIO_MIME_TYPE
        else -> normalizedContentType?.takeIf { it.startsWith("audio/") }
    } ?: when (suffix?.trim()?.trimStart('.')?.lowercase(Locale.ROOT)) {
        "flac" -> FLAC_AUDIO_MIME_TYPE
        "mp3" -> MPEG_AUDIO_MIME_TYPE
        else -> null
    }
}

private fun com.tuneflow.core.network.TrackSummary.directStreamFormatLabel(mimeType: String?): String =
    suffix
        ?.trim()
        ?.trimStart('.')
        ?.takeIf { it.isNotBlank() }
        ?.uppercase(Locale.ROOT)
        ?: when (mimeType) {
            FLAC_AUDIO_MIME_TYPE -> "FLAC"
            MPEG_AUDIO_MIME_TYPE -> "MP3"
            else -> "FLAC"
        }

private suspend fun buildQueueItems(
    tracks: List<com.tuneflow.core.network.TrackSummary>,
    browseRepository: BrowseRepository,
    preferDirectWithFallback: Boolean,
): List<QueueItem> {
    return tracks.map { track ->
        val options = browseRepository.streamOptions(track.id)
        track.toQueueItem(streamOptions = options, preferDirectWithFallback = preferDirectWithFallback)
            .withLocalCopy(browseRepository.localCopy(track.id), options)
    }
}

private suspend fun cyclePlaybackStreamMode(
    queue: PlaybackQueue,
    browseRepository: BrowseRepository,
    playerManager: com.tuneflow.core.player.TvPlayerManager,
    playbackPreferencesStore: PlaybackPreferencesStore,
    currentPreferDirectWithFallback: Boolean,
    wasPlaying: Boolean,
    positionMs: Long,
) {
    val nextPreferDirectWithFallback = !currentPreferDirectWithFallback
    playbackPreferencesStore.setPreferDirectWithFallback(nextPreferDirectWithFallback)
    if (queue.items.isEmpty()) return

    val updatedItems =
        queue.items.map { item ->
            if (item.playsLocalFile) return@map item
            val streamOptions = browseRepository.streamOptions(item.id)
            item.copy(
                streamUrl = if (nextPreferDirectWithFallback) streamOptions.directUrl else streamOptions.fallbackMp3Url,
                fallbackStreamUrl = if (nextPreferDirectWithFallback) streamOptions.fallbackMp3Url else null,
                streamFormatLabel = if (nextPreferDirectWithFallback) item.directStreamFormatLabel else "MP3",
                streamBitrateLabel = if (nextPreferDirectWithFallback) "Original" else "Max",
                streamMimeType = if (nextPreferDirectWithFallback) item.directStreamMimeType else MPEG_AUDIO_MIME_TYPE,
            )
        }

    playerManager.playQueue(
        items = updatedItems,
        startIndex = queue.currentIndex,
        sourcePlaylistId = queue.sourcePlaylistId,
        sourcePlaylistName = queue.sourcePlaylistName,
        playWhenReady = wasPlaying,
    )
    playerManager.seekTo(positionMs)
    if (!wasPlaying) {
        playerManager.pause()
    }
}

@Composable
private fun rememberPlaybackScreensaverState(
    playbackState: com.tuneflow.feature.playback.NowPlayingUiState,
    videoVisible: Boolean,
    userActivityEvents: Flow<UserInputCategory>,
    controller: PlaybackScreensaverController,
): PlaybackScreensaverState {
    val context = LocalContext.current
    val preferences = remember { AccessibilityPreferencesStore(context.applicationContext) }
    val delayPreference by preferences.fullScreenDelayFlow.collectAsStateWithLifecycle(
        initialValue = FullScreenDelay.OneMinute,
    )
    val state by controller.state.collectAsStateWithLifecycle()
    // Once shown, the view stays during a pause so that playback can be resumed from it.
    // A radio gets its own ambient view, with the station and what is on the air.
    val playbackEligible =
        !videoVisible &&
            playbackState.queue.currentItem != null &&
            (playbackState.isPlaying || state.active)

    LaunchedEffect(userActivityEvents) {
        userActivityEvents.collect { category -> controller.onUserActivity(category) }
    }

    LaunchedEffect(playbackEligible) {
        controller.onPlaybackEligibilityChanged(playbackEligible)
    }

    LaunchedEffect(state.playbackEligible, state.active, state.lastUserActivityMs, delayPreference) {
        controller.timeoutMs = delayPreference.delayMs
        val remaining = controller.remainingDelayMs()
        if (state.playbackEligible && !state.active && remaining != null) {
            delay(remaining)
            controller.onDeadlineReached()
        }
    }

    return state
}

internal fun shouldKeepScreenOn(
    audioTrackPresent: Boolean,
    audioPlaying: Boolean,
    audioExpectedToPlay: Boolean,
    videoVisible: Boolean,
): Boolean =
    videoVisible ||
        (audioTrackPresent && (audioPlaying || audioExpectedToPlay))

@Composable
private fun KeepScreenOnDuringPlayback(enabled: Boolean) {
    val view = LocalView.current
    DisposableEffect(view, enabled) {
        view.keepScreenOn = enabled
        onDispose { view.keepScreenOn = false }
    }
}

@Composable
private fun ObserveVideoLifecycle(videoViewModel: VideoViewModel) {
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, videoViewModel) {
        val observer =
            LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_STOP) videoViewModel.onAppBackgrounded()
                if (event == Lifecycle.Event.ON_START) videoViewModel.onAppForegrounded()
            }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
}

@Composable
@Suppress("CyclomaticComplexMethod")
private fun TuneFlowShell(
    browseRepository: BrowseRepository,
    favoriteStore: TrackFavoriteStore,
    playlistFavoriteStore: PlaylistFavoriteStore,
    playlistUsageStore: PlaylistUsageStore,
    playerManager: com.tuneflow.core.player.TvPlayerManager,
    sessionStore: SessionStore,
    playbackPreferencesStore: PlaybackPreferencesStore,
    searchHistoryStore: SearchHistoryStore,
    lyricsRepository: LyricsRepository,
    scrobbleReporter: com.tuneflow.core.player.ScrobbleReporter,
    videoOverlayHost: FrameLayout,
    userActivityEvents: Flow<UserInputCategory>,
    screensaver: PlaybackScreensaverController,
    onVideoMediaKeyHandlerChanged: (((Int) -> Boolean)?) -> Unit,
    appVersionName: String,
    onOpenAbout: () -> Unit,
    onExitApp: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val homeViewModel: HomeViewModel = viewModel(factory = homeViewModelFactory(browseRepository))
    val albumsViewModel: com.tuneflow.feature.browse.AlbumsViewModel =
        viewModel(factory = albumsViewModelFactory(browseRepository, androidx.compose.ui.platform.LocalContext.current))
    val homeCategoryViewModel: com.tuneflow.feature.browse.HomeCategoryViewModel =
        viewModel(factory = homeCategoryViewModelFactory(browseRepository))
    val albumDetailViewModel: com.tuneflow.feature.browse.AlbumDetailViewModel =
        viewModel(factory = albumDetailViewModelFactory(browseRepository))
    val artistDetailViewModel: com.tuneflow.feature.browse.ArtistDetailViewModel =
        viewModel(factory = artistDetailViewModelFactory(browseRepository))
    val playlistsViewModel: com.tuneflow.feature.browse.PlaylistsViewModel =
        viewModel(factory = playlistsViewModelFactory(browseRepository))
    val searchViewModel: com.tuneflow.feature.browse.SearchViewModel =
        viewModel(factory = searchViewModelFactory(browseRepository, searchHistoryStore))
    val playbackViewModel: com.tuneflow.feature.playback.PlaybackViewModel =
        viewModel(factory = playbackViewModelFactory(playerManager, lyricsRepository))
    val videoViewModel: VideoViewModel =
        viewModel(
            factory =
                videoViewModelFactory(
                    androidx.compose.ui.platform.LocalContext.current,
                    playerManager,
                    scrobbleReporter,
                ),
        )
    val radioContext = androidx.compose.ui.platform.LocalContext.current
    val radioViewModel: RadioViewModel = viewModel(factory = radioViewModelFactory(radioContext, appVersionName, sessionStore))
    val radioHost =
        remember(radioViewModel, videoViewModel) {
            RadioHost(
                viewModel = radioViewModel,
                play = { items, index -> videoViewModel.playQueue(items = items, startIndex = index) },
                comfort = radioComfort(playerManager),
            )
        }
    val playbackState by playbackViewModel.uiState.collectAsStateWithLifecycle()
    val lyricsState by playbackViewModel.lyricsState.collectAsStateWithLifecycle()
    val videoState by videoViewModel.uiState.collectAsStateWithLifecycle()
    val favoriteError by favoriteStore.error.collectAsStateWithLifecycle()
    val recentPlaylistIds by
        playlistUsageStore.recentPlaylistIds.collectAsStateWithLifecycle(initialValue = emptyList())
    KeepScreenOnDuringPlayback(
        enabled =
            shouldKeepScreenOn(
                audioTrackPresent = playbackState.queue.currentItem != null,
                audioPlaying = playbackState.isPlaying,
                audioExpectedToPlay = playbackState.playbackStatus.expectedToPlay,
                videoVisible = videoState.hasVisiblePlayer,
            ),
    )
    DisposableEffect(videoViewModel, onVideoMediaKeyHandlerChanged) {
        onVideoMediaKeyHandlerChanged { keyCode ->
            handleVideoModeMediaKey(keyCode, videoViewModel)
        }
        onDispose { onVideoMediaKeyHandlerChanged(null) }
    }
    val screensaverState =
        rememberPlaybackScreensaverState(
            controller = screensaver,
            playbackState = playbackState,
            videoVisible = videoState.hasVisiblePlayer,
            userActivityEvents = userActivityEvents,
        )
    ObserveVideoLifecycle(videoViewModel)
    val session by sessionStore.sessionFlow.collectAsStateWithLifecycle(initialValue = null)
    val preferDirectWithFallback by playbackPreferencesStore.preferDirectWithFallbackFlow.collectAsStateWithLifecycle(initialValue = false)
    var playbackPositionMs by remember { mutableLongStateOf(0L) }
    var navClockText by remember { mutableStateOf(currentTime24h()) }

    LaunchedEffect(session?.serverUrl, session?.username) {
        favoriteStore.synchronizeSession(session)
    }

    LaunchedEffect(favoriteError?.id) {
        val errorId = favoriteError?.id ?: return@LaunchedEffect
        delay(FAVORITE_ERROR_DURATION_MS)
        favoriteStore.clearError(errorId)
    }

    val context = LocalContext.current
    val libraryTabStore = remember(context) { LibraryTabStore(context.applicationContext) }
    var shellState by rememberSaveable(stateSaver = TuneFlowShellState.Saver) {
        mutableStateOf(TuneFlowShellState(libraryTab = libraryTabStore.load()))
    }
    LaunchedEffect(shellState.libraryTab) {
        libraryTabStore.save(shellState.libraryTab)
    }

    // At launch, land on "Now playing" when a song was left in the queue: it is back there, paused,
    // and one press on Play carries on. Done once, so that going back to Home later is not undone.
    var shuffleNotice by remember { mutableStateOf<String?>(null) }
    var startupHandled by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (startupHandled) return@LaunchedEffect
        val restored =
            withTimeoutOrNull(STARTUP_RESTORE_WAIT_MS) {
                snapshotFlow { playbackState.queue.currentItem }.first { it != null }
            }
        startupHandled = true
        if (restored != null && !restored.isLive && shellState.backStack.size == 1) {
            shellState = shellState.openNowPlaying()
        }
    }

    LaunchedEffect(shellState.showNowPlaying, videoViewModel) {
        videoViewModel.setNowPlayingVisible(shellState.showNowPlaying)
    }
    DisposableEffect(videoViewModel) {
        onDispose { videoViewModel.setNowPlayingVisible(false) }
    }

    fun updateShellState(transform: (TuneFlowShellState) -> TuneFlowShellState) {
        shellState = transform(shellState)
    }

    val navigationActions =
        remember(playlistsViewModel) {
            TuneFlowNavigationActions(
                clearPlaylistSelection = playlistsViewModel::clearSelection,
                updateShellState = { transform -> updateShellState(transform) },
            )
        }

    LaunchedEffect(videoViewModel, navigationActions) {
        videoViewModel.returnToNowPlayingEvents.collect {
            navigationActions.openNowPlayingWithTransportFocus()
        }
    }

    fun playTracks(
        tracks: List<com.tuneflow.core.network.TrackSummary>,
        index: Int,
        sourcePlaylistId: String? = null,
        sourcePlaylistName: String? = null,
    ) {
        scope.launch {
            val queue = buildQueueItems(tracks, browseRepository, preferDirectWithFallback)
            videoViewModel.playQueue(
                items = queue,
                startIndex = index,
                sourcePlaylistId = sourcePlaylistId,
                sourcePlaylistName = sourcePlaylistName,
            )
            playlistUsageStore.record(sourcePlaylistId)
        }
    }

    LaunchedEffect(shuffleNotice) {
        if (shuffleNotice != null) {
            delay(SHUFFLE_NOTICE_DURATION_MS)
            shuffleNotice = null
        }
    }

    fun shuffleTracks(
        tracks: List<com.tuneflow.core.network.TrackSummary>,
        sourcePlaylistId: String? = null,
        sourcePlaylistName: String? = null,
    ) {
        scope.launch {
            // Shuffling is silent: one message, once the queue is ready, so the tap is not lost.
            val musicWasPlaying = playbackState.queue.currentItem != null
            val queue = buildQueueItems(tracks.shuffled(), browseRepository, preferDirectWithFallback)
            videoViewModel.shuffleAfterCurrent(queue, sourcePlaylistId, sourcePlaylistName)
            playlistUsageStore.record(sourcePlaylistId)
            shuffleNotice =
                if (musicWasPlaying) {
                    tr("Shuffle ready: {0} songs follow the current song", queue.size)
                } else {
                    tr("Shuffle ready: {0} songs", queue.size)
                }
        }
    }

    fun cycleStreamMode() {
        if (!canChangeStreamFormat(playbackState.queue.currentItem)) return
        scope.launch {
            cyclePlaybackStreamMode(
                queue = playbackState.queue,
                browseRepository = browseRepository,
                playerManager = playerManager,
                playbackPreferencesStore = playbackPreferencesStore,
                currentPreferDirectWithFallback = preferDirectWithFallback,
                wasPlaying = playbackState.isPlaying,
                positionMs = playbackState.positionMs,
            )
        }
    }

    fun requestAppExit() {
        val now = System.currentTimeMillis()
        val confirmed = shellState.showExitPrompt && now - shellState.lastExitPromptAt <= EXIT_CONFIRM_TIMEOUT_MS
        if (confirmed) {
            onExitApp()
            return
        }
        updateShellState { it.showExitPrompt(now) }
    }

    LaunchedEffect(shellState.showExitPrompt, shellState.lastExitPromptAt) {
        if (!shellState.showExitPrompt) return@LaunchedEffect
        delay(EXIT_CONFIRM_TIMEOUT_MS)
        if (System.currentTimeMillis() - shellState.lastExitPromptAt >= EXIT_CONFIRM_TIMEOUT_MS) {
            updateShellState { it.hideExitPrompt() }
        }
    }

    LaunchedEffect(Unit) {
        while (true) {
            navClockText = currentTime24h()
            val nowMs = System.currentTimeMillis()
            val delayMs = 60_000L - (nowMs % 60_000L)
            delay(delayMs.coerceAtLeast(250L))
        }
    }

    LaunchedEffect(playbackState.queue.currentItem?.id, playbackState.isPlaying) {
        playbackPositionMs = playerManager.currentPositionMs()
        while (playbackState.queue.currentItem != null) {
            playbackPositionMs = playerManager.currentPositionMs()
            delay(500L)
        }
    }

    LibraryRefreshEffect(browseRepository) {
        homeViewModel.refresh()
        albumsViewModel.loadInitial()
        playlistsViewModel.clearSelection()
        playlistsViewModel.loadPlaylists()
        homeCategoryViewModel.reset()
        searchViewModel.refresh()
        // A page already open would go on showing what it had read before.
        navigationActions.goHome()
    }

    ShellBackHandler(
        state = shellState,
        onPopDestination = navigationActions::popDestination,
        onGoHome = navigationActions::goHome,
        onRequestExit = ::requestAppExit,
    )

    var comfortOpen by remember { mutableStateOf(false) }
    val showFullScreen = {
        if (playbackState.queue.currentItem != null && !videoState.hasVisiblePlayer) screensaver.show()
    }
    val fullScreenControls =
        FullScreenControlsState(
            selected = screensaverState.selectedControl,
            isPlaying = playbackState.isPlaying,
            onControl = { control -> performFullScreenControl(control, playerManager) },
            onDismiss = screensaver::dismiss,
        )
    CompositionLocalProvider(
        LocalFullScreenRequest provides showFullScreen,
        LocalComfortRequest provides
            if (isCompactScreen(LocalConfiguration.current)) ({ comfortOpen = true }) else null,
        LocalFullScreenControls provides fullScreenControls,
        LocalRadio provides radioHost,
    ) {
        if (comfortOpen) {
            radioHost.comfort?.let { MusicComfortDialog(it) { comfortOpen = false } }
        }
        Box(Modifier.fillMaxSize()) {
            TuneFlowShellLayout(
                currentSection = shellState.currentSection,
                currentDestination = shellState.currentDestination,
                navigationDepth = shellState.backStack.size,
                premiumFeaturesEnabled = BuildConfig.PREMIUM_FEATURES_ENABLED,
                showNowPlaying = shellState.showNowPlaying,
                username = session?.username.orEmpty(),
                currentTimeText = navClockText,
                playbackQueue = playbackState.queue,
                playbackPositionMs = playbackPositionMs,
                screensaverActive = screensaverState.active,
                lyricsState = lyricsState,
                homeViewModel = homeViewModel,
                favoriteStore = favoriteStore,
                playlistFavoriteStore = playlistFavoriteStore,
                recentPlaylistIds = recentPlaylistIds,
                albumsViewModel = albumsViewModel,
                homeCategoryViewModel = homeCategoryViewModel,
                albumDetailViewModel = albumDetailViewModel,
                artistDetailViewModel = artistDetailViewModel,
                playlistsViewModel = playlistsViewModel,
                searchViewModel = searchViewModel,
                playbackViewModel = playbackViewModel,
                videoViewModel = videoViewModel,
                videoState = videoState,
                videoOverlayHost = videoOverlayHost,
                preselectedPlaylistId = shellState.preselectedPlaylistId,
                focusRestoreTarget = shellState.pendingFocusRestore,
                streamModeLabel = streamModeLabel(playbackState.queue.currentItem, preferDirectWithFallback),
                autoFocusNowPlayingTransport = shellState.autoFocusNowPlayingTransport,
                onSectionSelected = navigationActions::openSection,
                onNowPlaying = navigationActions::openNowPlaying,
                onCycleStreamMode = ::cycleStreamMode,
                onNowPlayingAutoFocusConsumed = { updateShellState { it.consumeNowPlayingTransportFocus() } },
                onFocusRestoreConsumed = { updateShellState { it.consumeFocusRestore() } },
                onOpenAlbum = navigationActions::openAlbum,
                onOpenArtist = navigationActions::openArtist,
                onOpenSection = navigationActions::openSection,
                onOpenLibrary = navigationActions::openLibrary,
                onOpenHomeCategory = navigationActions::openHomeCategory,
                onOpenPlaylist = navigationActions::openPlaylist,
                onPreselectedPlaylistConsumed = { updateShellState { it.consumePreselectedPlaylist() } },
                onOpenNowPlaying = navigationActions::openNowPlaying,
                onPlayTracks = { tracks, index -> playTracks(tracks, index) },
                onShuffleTracks = { tracks -> shuffleTracks(tracks) },
                onPlayPlaylistTracks = { playlistId, playlistName, tracks, index ->
                    playTracks(tracks, index, playlistId, playlistName)
                },
                onShufflePlaylistTracks = { playlistId, playlistName, tracks ->
                    shuffleTracks(tracks, playlistId, playlistName)
                },
                showExitPrompt = shellState.showExitPrompt,
                favoriteErrorMessage = favoriteError?.message,
                appVersionName = appVersionName,
                onOpenAbout = onOpenAbout,
            )
            ReconnectIndicator(
                buffering = playbackState.playbackStatus.let { it.expectedToPlay && it.phase == PlaybackPhase.Buffering },
                modifier = Modifier.align(Alignment.TopCenter),
            )
            shuffleNotice?.let { ShuffleNotice(it, Modifier.align(Alignment.Center)) }
        }
    }
}

/** Says, in the middle of the screen, that the shuffle has been prepared. */
@Composable
private fun ShuffleNotice(
    message: String,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier =
            modifier
                .padding(horizontal = 32.dp)
                .clip(RoundedCornerShape(28.dp))
                .background(MaterialTheme.colorScheme.secondaryContainer)
                .padding(horizontal = 28.dp, vertical = 20.dp)
                .semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
            textAlign = TextAlign.Center,
        )
    }
}

private const val SHUFFLE_NOTICE_DURATION_MS = 2_000L

/** How long the start waits for the saved queue to come back before staying on Home. */
private const val STARTUP_RESTORE_WAIT_MS = 4_000L

private const val FAVORITE_ERROR_DURATION_MS = 4_000L

/** How often the favourites are looked at again, while the application is open. */
private const val FAVORITES_SYNC_PERIOD_MS = 15 * 60_000L

private val shellClockFormatter = SimpleDateFormat("HH:mm", Locale.getDefault())

private fun currentTime24h(): String = shellClockFormatter.format(Date())
