package com.omnislate.app

import android.annotation.SuppressLint
import android.content.pm.ActivityInfo
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.disk.directory
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.request.crossfade
import com.omnislate.app.ads.OmniSlateAdsManager
import com.omnislate.app.ads.OmniSlateBannerAdSlot
import com.omnislate.app.data.network.MultiplayerRole
import com.omnislate.app.ui.AppDestination
import com.omnislate.app.ui.ArenaBottomNavigationBar
import com.omnislate.app.ui.ArenaGlobalTouchFeedbackWrapper
import com.omnislate.app.ui.ArenaLoadingOverlay
import com.omnislate.app.ui.GameRoomScreen
import com.omnislate.app.ui.HomeScreen
import com.omnislate.app.ui.MainViewModel
import com.omnislate.app.ui.MultiplayerLobbyScreen
import com.omnislate.app.ui.RoomMessageTopPopupBanner
import com.omnislate.app.ui.Slice1Screen
import com.omnislate.app.ui.TabletopScreen
import com.omnislate.app.ui.TapRippleStyle
import com.omnislate.app.ui.resolveEffectiveThemeState
import com.omnislate.app.ui.theme.OmniSlateTheme
import okhttp3.OkHttpClient

class MainActivity : ComponentActivity() {
    @SuppressLint("SourceLockedOrientationActivity")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        configureCoilImageLoader()
        setContent {
            val mainViewModel: MainViewModel = viewModel()
            val lifecycleOwner = LocalLifecycleOwner.current
            DisposableEffect(lifecycleOwner) {
                val observer = LifecycleEventObserver { _, event ->
                    if (event == Lifecycle.Event.ON_START) {
                        mainViewModel.checkOracleDatabaseUpToDateOnAppOpen()
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose {
                    lifecycleOwner.lifecycle.removeObserver(observer)
                }
            }
            val appSettings by mainViewModel.appSettings.collectAsStateWithLifecycle()
            val savedDecks by mainViewModel.savedDecks.collectAsStateWithLifecycle()
            val deckNameInput by mainViewModel.deckNameInput.collectAsStateWithLifecycle()

            val activeDeck = remember(savedDecks, deckNameInput) {
                savedDecks.firstOrNull {
                    deckNameInput.isNotBlank() && deckNameInput.equals(it.name, ignoreCase = true)
                }
            }
            val effectiveTheme = remember(appSettings, activeDeck) {
                resolveEffectiveThemeState(appSettings = appSettings, activeDeck = activeDeck)
            }
            val activeMenuTheme = effectiveTheme.menuThemeId
            val activeTabletopTheme = effectiveTheme.tabletopThemeId
            val customThemeColors = effectiveTheme.customColors
            val activeCardSleeve = effectiveTheme.cardSleeveId
            val activeDeckThemeNotice = effectiveTheme.activeDeckProfileName?.let { deckName ->
                "Using per-deck theme profile for \"$deckName\""
            }

            OmniSlateTheme(
                appThemeId = activeMenuTheme,
                tabletopThemeId = activeTabletopTheme,
                customColors = customThemeColors,
                cardSleeveId = activeCardSleeve
            ) {
                val destination by mainViewModel.currentDestination.collectAsStateWithLifecycle()
                val activeMatch by mainViewModel.activeMatchState.collectAsStateWithLifecycle()
                val localSeatPlayerId by mainViewModel.localSeatPlayerId.collectAsStateWithLifecycle()
                val multiplayerRole by mainViewModel.multiplayerRole.collectAsStateWithLifecycle()
                val areAllPlayersPresent by mainViewModel.areAllPlayersPresent.collectAsStateWithLifecycle()
                val presentPlayerIds by mainViewModel.presentTabletopPlayerIds.collectAsStateWithLifecycle()
                val canUndo by mainViewModel.canUndo.collectAsStateWithLifecycle()
                val savedFriends by mainViewModel.savedFriends.collectAsStateWithLifecycle()
                val onlineFriends by mainViewModel.onlineFriends.collectAsStateWithLifecycle()
                val incomingInvite by mainViewModel.incomingInvite.collectAsStateWithLifecycle()
                val incomingRoomMessagePopup by mainViewModel.incomingRoomMessagePopup.collectAsStateWithLifecycle()
                val matchChatMessages by mainViewModel.matchChatMessages.collectAsStateWithLifecycle()
                val matchElapsedSeconds by mainViewModel.matchElapsedSeconds.collectAsStateWithLifecycle()
                val activeLoadingState by mainViewModel.activeLoadingState.collectAsStateWithLifecycle()

                val onlineFriendCount = remember(savedFriends, onlineFriends) {
                    savedFriends.count { onlineFriends[it.friendCode.uppercase()]?.isOnline == true }
                }

                val isInMatch = destination == AppDestination.TABLETOP && activeMatch != null
                LaunchedEffect(isInMatch) {
                    val targetOrientation = if (isInMatch) {
                        ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                    } else {
                        ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                    }
                    if (requestedOrientation != targetOrientation) {
                        requestedOrientation = targetOrientation
                    }
                }

                ArenaGlobalTouchFeedbackWrapper(
                    modifier = Modifier.fillMaxSize(),
                    enableHapticFeedback = appSettings.hapticFeedbackEnabled,
                    hapticStrength = appSettings.hapticStrength,
                    enableVisualTapFlash = appSettings.tapFlashEnabled,
                    tapRippleIntensity = appSettings.tapRippleIntensity,
                    tapRippleStyle = TapRippleStyle.fromStoredName(appSettings.tapRippleStyle)
                ) {
                    if (isInMatch) {
                        val matchState = activeMatch!!
                        TabletopScreen(
                            matchState = matchState,
                            localPlayerId = localSeatPlayerId,
                            canUndo = canUndo,
                            isMultiplayer = multiplayerRole != MultiplayerRole.SOLO || matchState.isMultiplayerMatch,
                            areAllPlayersPresent = areAllPlayersPresent,
                            presentPlayerIds = presentPlayerIds,
                            isGuestPeer = multiplayerRole == MultiplayerRole.GUEST,
                            matchElapsedSeconds = matchElapsedSeconds,
                            keepScreenOn = appSettings.keepScreenOnTabletop,
                            showActionTicker = appSettings.showActionTickerOnTabletop,
                            appThemeId = activeMenuTheme,
                            tabletopThemeId = activeTabletopTheme,
                            customThemeColors = customThemeColors,
                            cardSleeveId = activeCardSleeve,
                            savedCustomThemes = appSettings.savedCustomThemes,
                            activeDeckThemeNotice = activeDeckThemeNotice,
                            activeDeckCoverCardName = activeDeck?.coverCardName,
                            activeDeckCoverImageUri = activeDeck?.coverCardImageUri,
                            activeDeckFallbackCoverUri = activeDeck?.effectiveCoverImageUri,
                            customPlaymatPath = appSettings.customPlaymatPath,
                            playmatDimAlpha = appSettings.playmatDimAlpha,
                            onSelectMenuTheme = { theme ->
                                mainViewModel.updateAppSettings { it.copy(appThemeId = theme.name) }
                            },
                            onSelectTabletopTheme = mainViewModel::selectTabletopThemeFromMatch,
                            onSelectPlaymatPattern = mainViewModel::selectPlaymatPatternFromMatch,
                            onPlaymatPatternIntensityChange = { intensity ->
                                mainViewModel.updateAppSettings {
                                    it.copy(playmatPatternIntensity = intensity.coerceIn(0.25f, 2.0f))
                                }
                            },
                            onSelectCardSleeve = mainViewModel::selectCardSleeveFromMatch,
                            onUpdateCustomThemeColors = mainViewModel::applyCustomThemeColorsFromMatch,
                            onSaveCustomThemeSlot = mainViewModel::saveCustomThemeSlot,
                            onDeleteCustomThemeSlot = mainViewModel::deleteCustomThemeSlot,
                            onImportCustomPlaymatUri = mainViewModel::importCustomPlaymatFromUri,
                            onClearCustomPlaymat = mainViewModel::clearCustomPlaymat,
                            onPlaymatDimAlphaChange = { alpha ->
                                mainViewModel.updateAppSettings { it.copy(playmatDimAlpha = alpha) }
                            },
                            showFirstMatchQuickTip = !appSettings.hasDismissedTabletopTip,
                            onDismissFirstMatchQuickTip = {
                                mainViewModel.updateAppSettings { it.copy(hasDismissedTabletopTip = true) }
                            },
                            onDispatchAction = mainViewModel::dispatchAction,
                            onSpawnLinkedToken = mainViewModel::spawnLinkedTokenForCard,
                            onSpawnCustomTokens = mainViewModel::spawnCustomTokens,
                            onSearchTokens = mainViewModel::searchTokens,
                            onSpawnOracleToken = mainViewModel::spawnOracleToken,
                            onUndo = mainViewModel::undoLastAction,
                            chatMessages = matchChatMessages,
                            onSendChatMessage = mainViewModel::sendRoomChatMessage,
                            onRestartMatch = { mainViewModel.restartCurrentMatch() },
                            onReturnToRoom = mainViewModel::returnAllPlayersToPostMatchRoom,
                            onRequestSync = mainViewModel::requestBoardSyncFromHost,
                            onTabletopPresenceChanged = mainViewModel::updateLocalTabletopPresence,
                            onToggleAbsentPlayerExemption = mainViewModel::toggleAbsentPlayerExemption,
                            onOpenMultiplayerLobby = { mainViewModel.enterGameRoom() },
                            onExitToHome = { mainViewModel.navigateTo(AppDestination.HOME) }
                        )
                    } else if (destination == AppDestination.GAME_ROOM) {
                        GameRoomScreen(viewModel = mainViewModel)
                    } else {
                        val effectiveTab = if (destination == AppDestination.TABLETOP) {
                            AppDestination.HOME
                        } else {
                            destination
                        }

                        val navBar: @Composable () -> Unit = {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                OmniSlateBannerAdSlot(modifier = Modifier.fillMaxWidth())
                                ArenaBottomNavigationBar(
                                    currentDestination = effectiveTab,
                                    onlineFriendCount = onlineFriendCount,
                                    hasPendingInvite = incomingInvite != null,
                                    onSelectHome = { mainViewModel.selectTabDestination(AppDestination.HOME) },
                                    onSelectMultiplayer = { mainViewModel.selectTabDestination(AppDestination.MULTIPLAYER_LOBBY) },
                                    onSelectOracle = { mainViewModel.selectTabDestination(AppDestination.ORACLE_TOOLS) }
                                )
                            }
                        }

                        Crossfade(
                            targetState = effectiveTab,
                            animationSpec = tween(durationMillis = 180),
                            label = "ArenaMainNavigation"
                        ) { tab ->
                            when (tab) {
                                AppDestination.HOME, AppDestination.TABLETOP, AppDestination.GAME_ROOM -> {
                                    HomeScreen(
                                        viewModel = mainViewModel,
                                        bottomBar = navBar
                                    )
                                }
                                AppDestination.MULTIPLAYER_LOBBY -> {
                                    MultiplayerLobbyScreen(
                                        viewModel = mainViewModel,
                                        bottomBar = navBar
                                    )
                                }
                                AppDestination.ORACLE_TOOLS -> {
                                    Slice1Screen(
                                        viewModel = mainViewModel,
                                        onBackToHome = mainViewModel::navigateBackFromOracleTools,
                                        bottomBar = navBar
                                    )
                                }
                            }
                        }
                    }

                    RoomMessageTopPopupBanner(
                        message = incomingRoomMessagePopup,
                        onDismiss = mainViewModel::dismissIncomingRoomMessagePopup,
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .zIndex(50f)
                            .statusBarsPadding()
                            .padding(top = 8.dp, start = 14.dp, end = 14.dp)
                    )

                    ArenaLoadingOverlay(
                        loadingState = activeLoadingState,
                        modifier = Modifier
                            .fillMaxSize()
                            .zIndex(60f)
                    )
                }
            }
        }
        if (!isFinishing && !isDestroyed) {
            OmniSlateAdsManager.initializeAndGatherConsent(this)
        }
    }

    private fun configureCoilImageLoader() {
        SingletonImageLoader.setSafe { context ->
            val okHttpClient = OkHttpClient.Builder()
                .addInterceptor { chain ->
                    val request = chain.request().newBuilder()
                        .header("User-Agent", "OmniSlate/1.0")
                        .header("Accept", "image/*")
                        .build()
                    chain.proceed(request)
                }
                .build()

            ImageLoader.Builder(context)
                .components {
                    add(OkHttpNetworkFetcherFactory(callFactory = { okHttpClient }))
                }
                .diskCache {
                    DiskCache.Builder()
                        .directory(context.cacheDir.resolve("scryfall_card_image_cache"))
                        .maxSizeBytes(250L * 1024L * 1024L) // 250 MB offline cache
                        .build()
                }
                .crossfade(true)
                .build()
        }
    }
}
