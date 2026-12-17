package sbs.sanka.riichinami

import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import sbs.sanka.riichinami.audio.RiichiAudioManager
import sbs.sanka.riichinami.game.GameController
import sbs.sanka.riichinami.game.MultiRonEntry
import sbs.sanka.riichinami.ui.CameraCaptureScreen
import sbs.sanka.riichinami.ui.CompassScreen
import sbs.sanka.riichinami.ui.EncyclopediaScreen
import sbs.sanka.riichinami.ui.GameOverDialog
import sbs.sanka.riichinami.ui.MahjongParlorTheme
import sbs.sanka.riichinami.ui.ParlorColors
import sbs.sanka.riichinami.ui.RyuukyokuDialog
import sbs.sanka.riichinami.ui.SettingsDialog
import sbs.sanka.riichinami.ui.WinSettlementScreen
import sbs.sanka.riichinami.vision.Yolo26Detector
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

private sealed interface AppRoute {
    data object Compass : AppRoute
    data object Encyclopedia : AppRoute
    data class CameraCapture(
        val winnerIndex: Int,
        val winnersQueue: List<Int> = listOf(winnerIndex),
        val currentWinnerPos: Int = 0,
        val settledEntries: List<MultiRonEntry> = emptyList(),
        val lockedLoserIndex: Int? = null,
    ) : AppRoute
    data class WinSettlement(
        val winnerIndex: Int,
        val recognizedTiles: List<Int>,
        val redFiveIndices: Set<Int>,
        val previewBitmap: Bitmap?,
        val winnersQueue: List<Int> = listOf(winnerIndex),
        val currentWinnerPos: Int = 0,
        val settledEntries: List<MultiRonEntry> = emptyList(),
        val lockedLoserIndex: Int? = null,
    ) : AppRoute
}

class MainActivity : ComponentActivity() {
    private val detectorMutex = Mutex()
    private var cachedDetector: Yolo26Detector? = null

    private suspend fun getOrCreateDetector(): Yolo26Detector = detectorMutex.withLock {
        cachedDetector ?: withContext(Dispatchers.IO) {
            Yolo26Detector(applicationContext).also { cachedDetector = it }
        }
    }

    override fun onDestroy() {
        cachedDetector?.close()
        cachedDetector = null
        super.onDestroy()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MahjongParlorTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = ParlorColors.BgAbyss,
                ) {
                    Box(modifier = Modifier.fillMaxSize().systemBarsPadding()) {
                        MahjongCompassApp(getDetector = ::getOrCreateDetector)
                    }
                }
            }
        }
    }
}

@Composable
private fun MahjongCompassApp(
    getDetector: suspend () -> Yolo26Detector,
) {
    val controller = remember { GameController() }
    var gameState by remember { mutableStateOf(controller.state) }
    var canUndo by remember { mutableStateOf(controller.canUndo) }

    fun syncState() {
        gameState = controller.state
        canUndo = controller.canUndo
    }

    var route by remember { mutableStateOf<AppRoute>(AppRoute.Compass) }
    var showSettings by remember { mutableStateOf(false) }
    var showRyuukyoku by remember { mutableStateOf(false) }
    var dismissGameOver by remember { mutableStateOf(false) }
    var lastAnimatedTransferId by remember { mutableStateOf(0) }
    var isMusicEnabled by remember { mutableStateOf(true) }
    var pendingWinQueue by remember { mutableStateOf<List<Int>>(emptyList()) }
    var slammedPlayerIndex by remember { mutableStateOf<Int?>(null) }
    var ronVoiceDoneForSlam by remember { mutableStateOf(false) }
    var slamTimerDone by remember { mutableStateOf(false) }
    var multiRonWaitSeconds by remember { mutableStateOf<Int?>(null) }
    var isPlayingTopVoice by remember { mutableStateOf(false) }
    var playedGameOverVoice by remember { mutableStateOf(false) }

    LaunchedEffect(slammedPlayerIndex, pendingWinQueue.size) {
        if (slammedPlayerIndex != null) {
            slamTimerDone = false
            kotlinx.coroutines.delay(1100)
            slamTimerDone = true
        }
    }

    LaunchedEffect(
        pendingWinQueue,
        slamTimerDone,
        ronVoiceDoneForSlam,
        gameState.settings.competitiveMode,
        gameState.settings.strictHeadBump,
    ) {
        if (pendingWinQueue.isNotEmpty() && slamTimerDone && ronVoiceDoneForSlam) {
            val strict = gameState.settings.effectiveStrictHeadBump
            val maxWinners = (gameState.players.size - 1).coerceAtLeast(1)
            if (strict || pendingWinQueue.size >= maxWinners) {
                val queue = pendingWinQueue
                pendingWinQueue = emptyList()
                slammedPlayerIndex = null
                multiRonWaitSeconds = null
                route = AppRoute.CameraCapture(
                    winnerIndex = queue.first(),
                    winnersQueue = queue,
                )
            } else {
                for (sec in 3 downTo 1) {
                    multiRonWaitSeconds = sec
                    kotlinx.coroutines.delay(1000)
                }
                multiRonWaitSeconds = null
                val queue = pendingWinQueue
                pendingWinQueue = emptyList()
                slammedPlayerIndex = null
                route = AppRoute.CameraCapture(
                    winnerIndex = queue.first(),
                    winnersQueue = queue,
                )
            }
        }
    }

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val audioManager = remember { RiichiAudioManager(context) }
    val riichiCount = gameState.players.count { it.isRiichi }
    val bgmActive = isMusicEnabled && route !is AppRoute.CameraCapture && route !is AppRoute.WinSettlement && !isPlayingTopVoice
    val latestRiichiCount by rememberUpdatedState(riichiCount)
    val latestBgmActive by rememberUpdatedState(bgmActive)

    LaunchedEffect(gameState.isGameOver, route) {
        if (!gameState.isGameOver) {
            playedGameOverVoice = false
            isPlayingTopVoice = false
        } else if (route == AppRoute.Compass && !playedGameOverVoice) {
            playedGameOverVoice = true
            val topPlayer = gameState.players.maxByOrNull { it.points }
            if (topPlayer != null && isMusicEnabled) {
                isPlayingTopVoice = true
                audioManager.updateBgm(riichiCount, false)
                audioManager.playTopVoice(topPlayer.voiceIndex, true) {
                    isPlayingTopVoice = false
                }
            }
        }
    }

    LaunchedEffect(riichiCount, bgmActive) {
        audioManager.updateBgm(riichiCount, bgmActive)
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> audioManager.onPause()
                Lifecycle.Event.ON_RESUME -> audioManager.onResume(latestRiichiCount, latestBgmActive)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            audioManager.release()
        }
    }

    val activity = context as? ComponentActivity
    LaunchedEffect(route) {
        activity?.requestedOrientation =
            if (route is AppRoute.CameraCapture) {
                // SENSOR_LANDSCAPE allows holding the phone either way round.
                ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            } else {
                ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            }
    }

    BackHandler(enabled = route != AppRoute.Compass) {
        route = AppRoute.Compass
    }

    when (val currentRoute = route) {
        AppRoute.Compass -> {
            CompassScreen(
                state = gameState,
                canUndo = canUndo,
                onSwitchMode = { mode ->
                    controller.switchMode(mode)
                    dismissGameOver = false
                    syncState()
                },
                onRiichiClick = { idx ->
                    val p = gameState.players.getOrNull(idx)
                    if (p != null && !p.isRiichi && !gameState.isGameOver) {
                        audioManager.playRiichiVoice(p.voiceIndex, isMusicEnabled)
                    }
                    controller.toggleRiichi(idx)
                    syncState()
                },
                onWinClick = { idx ->
                    if (!gameState.isGameOver && route == AppRoute.Compass) {
                        val strict = gameState.settings.effectiveStrictHeadBump
                        val maxWinners = (gameState.players.size - 1).coerceAtLeast(1)
                        val canAccept = if (pendingWinQueue.isEmpty()) {
                            true
                        } else {
                            !strict && idx !in pendingWinQueue && pendingWinQueue.size < maxWinners
                        }
                        if (canAccept) {
                            pendingWinQueue = pendingWinQueue + idx
                            multiRonWaitSeconds = null
                            ronVoiceDoneForSlam = false
                            slamTimerDone = false
                            slammedPlayerIndex = idx
                            val winner = gameState.players.getOrNull(idx)
                            if (winner != null) {
                                audioManager.playRonVoice(winner.voiceIndex, isMusicEnabled) {
                                    ronVoiceDoneForSlam = true
                                }
                            } else {
                                ronVoiceDoneForSlam = true
                            }
                        }
                    }
                },
                onNukiNorthClick = { idx ->
                    controller.incrementNukiNorth(idx)
                    syncState()
                },
                onRyuukyokuClick = {
                    if (!gameState.isGameOver) {
                        showRyuukyoku = true
                    }
                },
                onEncyclopediaClick = {
                    route = AppRoute.Encyclopedia
                },
                onUndoClick = {
                    if (controller.undo()) {
                        dismissGameOver = false
                        syncState()
                    }
                },
                onSettingsClick = { showSettings = true },
                onResetClick = {
                    controller.resetMatch()
                    dismissGameOver = false
                    syncState()
                },
                onConfirmDealer = { dealerIdx ->
                    controller.setStartingDealer(dealerIdx)
                    syncState()
                },
                onDiceRolled = { d1, d2 ->
                    controller.recordDiceRoll(d1, d2)
                    syncState()
                },
                isMusicEnabled = isMusicEnabled,
                onToggleMusic = { isMusicEnabled = !isMusicEnabled },
                onDiceTossSound = { audioManager.playDiceRoll(isMusicEnabled) },
                onTileShuffleSound = { audioManager.playTileShuffle(isMusicEnabled) },
                onTileFlipSound = { audioManager.playTileFlip(isMusicEnabled) },
                slammedPlayerIndex = slammedPlayerIndex,
                onSlamImpactSound = { audioManager.playSlamCrack(isMusicEnabled) },
                multiRonWaitSeconds = multiRonWaitSeconds,
                lastAnimatedTransferId = lastAnimatedTransferId,
                onTransferAnimated = { id -> lastAnimatedTransferId = id },
            )
        }

        AppRoute.Encyclopedia -> {
            EncyclopediaScreen(onBack = { route = AppRoute.Compass })
        }

        is AppRoute.CameraCapture -> {
            val winnerWind = gameState.players[currentRoute.winnerIndex].wind.label
            val label = if (currentRoute.winnersQueue.size > 1) {
                "${winnerWind}家 (${currentRoute.currentWinnerPos + 1}/${currentRoute.winnersQueue.size})"
            } else {
                "${winnerWind}家"
            }
            CameraCaptureScreen(
                winnerLabel = label,
                getDetector = getDetector,
                onCancel = { route = AppRoute.Compass },
                onTilesRecognized = { tiles, redIndices, previewBmp ->
                    route = AppRoute.WinSettlement(
                        winnerIndex = currentRoute.winnerIndex,
                        recognizedTiles = tiles,
                        redFiveIndices = redIndices,
                        previewBitmap = previewBmp,
                        winnersQueue = currentRoute.winnersQueue,
                        currentWinnerPos = currentRoute.currentWinnerPos,
                        settledEntries = currentRoute.settledEntries,
                        lockedLoserIndex = currentRoute.lockedLoserIndex,
                    )
                },
            )
        }

        is AppRoute.WinSettlement -> {
            val excludedLosers = currentRoute.winnersQueue
                .filter { it != currentRoute.winnerIndex }
                .toSet()
            WinSettlementScreen(
                state = gameState,
                winnerIndex = currentRoute.winnerIndex,
                initialRecognizedTiles = currentRoute.recognizedTiles,
                initialRedFiveIndices = currentRoute.redFiveIndices,
                previewBitmap = currentRoute.previewBitmap,
                multiRonPosition = currentRoute.currentWinnerPos,
                multiRonTotal = currentRoute.winnersQueue.size,
                excludedLoserIndices = excludedLosers,
                lockedLoserIndex = currentRoute.lockedLoserIndex,
                onRetakePhoto = {
                    route = AppRoute.CameraCapture(
                        winnerIndex = currentRoute.winnerIndex,
                        winnersQueue = currentRoute.winnersQueue,
                        currentWinnerPos = currentRoute.currentWinnerPos,
                        settledEntries = currentRoute.settledEntries,
                        lockedLoserIndex = currentRoute.lockedLoserIndex,
                    )
                },
                onCancel = { route = AppRoute.Compass },
                onConfirmSettlement = { loserIdx, scoreRes, declaredRiichiNow ->
                    val entry = MultiRonEntry(
                        winnerIndex = currentRoute.winnerIndex,
                        scoreResult = scoreRes,
                        declaredRiichiNow = declaredRiichiNow,
                    )
                    val updatedEntries = currentRoute.settledEntries + entry
                    val effectiveLoser = currentRoute.lockedLoserIndex ?: loserIdx
                    val nextPos = currentRoute.currentWinnerPos + 1
                    if (nextPos < currentRoute.winnersQueue.size) {
                        route = AppRoute.CameraCapture(
                            winnerIndex = currentRoute.winnersQueue[nextPos],
                            winnersQueue = currentRoute.winnersQueue,
                            currentWinnerPos = nextPos,
                            settledEntries = updatedEntries,
                            lockedLoserIndex = effectiveLoser,
                        )
                    } else {
                        if (updatedEntries.size == 1) {
                            controller.applyWin(
                                winnerIndex = entry.winnerIndex,
                                loserIndex = effectiveLoser,
                                scoreResult = entry.scoreResult,
                                declaredRiichiNow = entry.declaredRiichiNow,
                            )
                        } else if (effectiveLoser != null) {
                            controller.applyMultiRon(
                                loserIndex = effectiveLoser,
                                entries = updatedEntries,
                            )
                        }
                        dismissGameOver = false
                        syncState()
                        route = AppRoute.Compass
                    }
                },
            )
        }
    }

    if (showSettings) {
        SettingsDialog(
            state = gameState,
            onDismiss = { showSettings = false },
            onSave = { newSettings, reset ->
                controller.updateSettings(newSettings, resetMatch = reset)
                if (reset) dismissGameOver = false
                syncState()
                showSettings = false
            },
        )
    }

    if (showRyuukyoku) {
        RyuukyokuDialog(
            players = gameState.players,
            onDismiss = { showRyuukyoku = false },
            onConfirm = { tenpaiSet, nagashiSet ->
                controller.applyRyuukyoku(tenpaiSet, nagashiSet)
                dismissGameOver = false
                syncState()
                showRyuukyoku = false
            },
        )
    }

    if (gameState.isGameOver && !dismissGameOver && route == AppRoute.Compass) {
        GameOverDialog(
            state = gameState,
            onNewMatch = {
                controller.resetMatch()
                dismissGameOver = false
                syncState()
            },
            onDismiss = { dismissGameOver = true },
        )
    }
}
