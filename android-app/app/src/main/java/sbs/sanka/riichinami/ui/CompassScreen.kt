package sbs.sanka.riichinami.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Balance
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.MusicOff
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import sbs.sanka.riichinami.game.GameState
import sbs.sanka.riichinami.game.PlayerMode
import sbs.sanka.riichinami.game.PlayerState
import sbs.sanka.riichinami.game.WindSeat
import kotlinx.coroutines.delay
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

@Composable
fun CompassScreen(
    state: GameState,
    canUndo: Boolean,
    onSwitchMode: (PlayerMode) -> Unit,
    onRiichiClick: (Int) -> Unit,
    onWinClick: (Int) -> Unit,
    onNukiNorthClick: (Int) -> Unit,
    onRyuukyokuClick: () -> Unit,
    onEncyclopediaClick: () -> Unit,
    onUndoClick: () -> Unit,
    onSettingsClick: () -> Unit,
    onResetClick: () -> Unit,
    onConfirmDealer: (Int) -> Unit,
    onDiceRolled: (Int, Int) -> Unit,
    isMusicEnabled: Boolean = true,
    onToggleMusic: () -> Unit = {},
    onDiceTossSound: () -> Unit = {},
    onTileShuffleSound: () -> Unit = {},
    onTileFlipSound: () -> Unit = {},
    slammedPlayerIndex: Int? = null,
    onSlamImpactSound: () -> Unit = {},
    multiRonWaitSeconds: Int? = null,
    lastAnimatedTransferId: Int = 0,
    onTransferAnimated: (Int) -> Unit = {},
) {
    var showWindDrawOverlay by remember { mutableStateOf(false) }
    var dice1 by remember { mutableIntStateOf(3) }
    var dice2 by remember { mutableIntStateOf(5) }
    var diceRollTrigger by remember { mutableIntStateOf(0) }
    var isDiceRolling by remember { mutableStateOf(false) }
    var showDiceToss by remember { mutableStateOf(false) }
    var activeDiceSum by remember { mutableStateOf<Int?>(null) }

    var inspectedPlayerIdx by remember { mutableStateOf<Int?>(null) }

    // 胡牌玩家面板飞起重砸风盘裂痕动画
    val slamAnim = remember { Animatable(0f) }
    var slamImpactSoundFired by remember(slammedPlayerIndex) { mutableStateOf(false) }
    LaunchedEffect(slammedPlayerIndex) {
        if (slammedPlayerIndex != null) {
            slamImpactSoundFired = false
            slamAnim.snapTo(0f)
            slamAnim.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 1050, easing = androidx.compose.animation.core.LinearEasing),
            )
        } else {
            slamAnim.snapTo(0f)
        }
    }
    val slamP = slamAnim.value
    LaunchedEffect(slamP, slammedPlayerIndex) {
        if (slammedPlayerIndex != null && !slamImpactSoundFired && slamP >= 0.34f) {
            slamImpactSoundFired = true
            onSlamImpactSound()
        }
    }
    val impactProgress = if (slammedPlayerIndex != null && slamP >= 0.34f) {
        ((slamP - 0.34f) / 0.66f).coerceIn(0f, 1f)
    } else {
        0f
    }
    val shakeIntensity = if (impactProgress > 0f && impactProgress < 0.65f) {
        val decay = 1f - (impactProgress / 0.65f)
        24f * decay * decay
    } else {
        0f
    }
    val shakeX = if (shakeIntensity > 0f) sin(impactProgress * 48f) * shakeIntensity else 0f
    val shakeY = if (shakeIntensity > 0f) cos(impactProgress * 62f) * shakeIntensity * 0.85f else 0f

    fun slamSeatModifier(seatIdx: Int): Modifier {
        if (slammedPlayerIndex != seatIdx) return Modifier
        val lift = when {
            slamP < 0.27f -> {
                val u = slamP / 0.27f
                1f - (1f - u) * (1f - u)
            }
            slamP < 0.35f -> {
                val u = (slamP - 0.27f) / 0.08f
                1f - (u * u)
            }
            else -> 0f
        }
        val scale = when {
            slamP < 0.27f -> 1f + 1.15f * lift // 飞高到 2.15x！
            slamP < 0.35f -> 2.15f - 1.25f * (1f - lift)
            slamP < 0.44f -> {
                val u = (slamP - 0.35f) / 0.09f
                0.90f + 0.10f * u
            }
            else -> 1f
        }
        val flyUpY = -lift * 120f
        return Modifier
            .zIndex(50f)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                translationY = flyUpY
            }
    }

    // 扣分/得分流转动画状态
    var showDeltaOverlay by remember { mutableStateOf(false) }
    val deltaAnimProgress = remember { Animatable(0f) }

    LaunchedEffect(state.transferEventId) {
        if (state.transferEventId > lastAnimatedTransferId) {
            onTransferAnimated(state.transferEventId)
            showDeltaOverlay = true
            deltaAnimProgress.snapTo(0f)
            deltaAnimProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 2600, easing = FastOutSlowInEasing),
            )
            showDeltaOverlay = false
        }
    }

    LaunchedEffect(showDiceToss, isDiceRolling) {
        if (showDiceToss && !isDiceRolling) {
            delay(2200)
            showDiceToss = false
        }
    }

    fun triggerDiceToss() {
        if (isDiceRolling) return
        showWindDrawOverlay = false
        inspectedPlayerIdx = null
        dice1 = Random.nextInt(1, 7)
        dice2 = Random.nextInt(1, 7)
        isDiceRolling = true
        showDiceToss = true
        diceRollTrigger++
        onDiceTossSound()
    }

    val totalNukiOnTable = state.players.sumOf { it.nukiNorthCount }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF0A192B), ParlorColors.BgAbyss)
                )
            )
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // 顶部控制栏
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(ParlorColors.SurfaceNavy)
                    .border(1.dp, ParlorColors.BorderSubtle, RoundedCornerShape(14.dp))
                    .padding(3.dp),
            ) {
                PlayerMode.entries.forEach { mode ->
                    val selected = state.mode == mode
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(11.dp))
                            .background(if (selected) ParlorColors.AmosCyan else Color.Transparent)
                            .clickable {
                                showWindDrawOverlay = false
                                activeDiceSum = null
                                inspectedPlayerIdx = null
                                onSwitchMode(mode)
                            }
                            .padding(horizontal = 14.dp, vertical = 7.dp),
                    ) {
                        Text(
                            text = if (mode == PlayerMode.FOUR_PLAYER) "四人麻将" else "三人麻将",
                            color = if (selected) ParlorColors.BgAbyss else ParlorColors.TextSecondary,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 12.sp,
                        )
                    }
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onUndoClick, enabled = canUndo) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Undo,
                        contentDescription = "撤销上一步",
                        tint = if (canUndo) ParlorColors.TextPrimary else ParlorColors.TextSecondary.copy(alpha = 0.3f),
                    )
                }
                IconButton(onClick = {
                    showWindDrawOverlay = false
                    activeDiceSum = null
                    inspectedPlayerIdx = null
                    onResetClick()
                }) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "重置半庄",
                        tint = ParlorColors.TextSecondary,
                    )
                }
                IconButton(onClick = onSettingsClick) {
                    Icon(
                        imageVector = Icons.Default.Settings,
                        contentDescription = "对局设置",
                        tint = ParlorColors.TextPrimary,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // 开局抽风位 & 3D掷骰子快捷栏（直接在风盘上方进行，不弹窗）
        val isMatchStart = state.roundWind == WindSeat.EAST && state.roundNumber == 1 && state.honba == 0 && state.riichiSticks == 0
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            QuickSetupPill(
                icon = Icons.Default.Explore,
                label = if (showWindDrawOverlay) "收起抽风" else if (isMatchStart) "抽风位（洗牌）" else "抽风位",
                accent = if (isMatchStart || showWindDrawOverlay) ParlorColors.AccentGold else ParlorColors.TextSecondary,
                highlighted = isMatchStart || showWindDrawOverlay,
                onClick = {
                    inspectedPlayerIdx = null
                    showWindDrawOverlay = !showWindDrawOverlay
                },
                modifier = Modifier.weight(1f),
            )
            QuickSetupPill(
                icon = Icons.Default.Casino,
                label = if (activeDiceSum != null) "重掷骰子（${activeDiceSum}点）" else "投掷 3D 骰子",
                accent = ParlorColors.AmosCyan,
                highlighted = true,
                onClick = { triggerDiceToss() },
                modifier = Modifier.weight(1f),
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        // 中央 AMOS COMPASS 拟真立体风盘
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.Center,
        ) {
            val boardSize = minOf(maxWidth, maxHeight)
            val count = state.players.size

            fun seatDiceNumbers(seatIndex: Int): List<Int> {
                val rel = (seatIndex - state.dealerIndex + count) % count
                return if (state.mode == PlayerMode.FOUR_PLAYER) {
                    when (rel) {
                        0 -> listOf(5, 9)
                        1 -> listOf(2, 6, 10)
                        2 -> listOf(3, 7, 11)
                        else -> listOf(4, 8, 12)
                    }
                } else {
                    when (rel) {
                        0 -> listOf(4, 7, 10)
                        1 -> listOf(2, 5, 8, 11)
                        else -> listOf(3, 6, 9, 12)
                    }
                }
            }

            fun windKanjiForSeat(seatIndex: Int): Pair<String, Boolean> {
                val wind = state.players.getOrNull(seatIndex)?.wind ?: WindSeat.fromIndex(seatIndex)
                val kanji = when (wind) {
                    WindSeat.EAST -> "東"
                    WindSeat.SOUTH -> "南"
                    WindSeat.WEST -> "西"
                    WindSeat.NORTH -> "北"
                }
                return kanji to (wind == WindSeat.EAST)
            }

            Box(
                modifier = Modifier
                    .size(boardSize)
                    .aspectRatio(1f)
                    .graphicsLayer {
                        translationX = shakeX
                        translationY = shakeY
                    },
            ) {
                // 仅裁切风盘底板自身，不裁切飞起砸下的玩家面板与闪电特效
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .shadow(16.dp, RoundedCornerShape(30.dp))
                        .clip(RoundedCornerShape(30.dp))
                        .background(
                            Brush.linearGradient(
                                colors = listOf(Color(0xFF6CD3FA), Color(0xFF3AA6DB), Color(0xFF288BBA))
                            )
                        )
                        .border(2.5.dp, Color(0xFFA8E6FF), RoundedCornerShape(30.dp))
                        .padding(4.dp),
                ) {
                    // AMOS 深蓝十字底盘 + 四边白色骰子弧窗 + 八芒星指南针
                    AmosCompassBodyCanvas(modifier = Modifier.fillMaxSize())
                }

                // 左上角半透明音乐开关图标
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(start = boardSize * 0.055f, top = boardSize * 0.055f)
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(Color(0x66061529))
                        .border(
                            1.dp,
                            if (isMusicEnabled) ParlorColors.AmosCyan.copy(alpha = 0.55f)
                            else Color.White.copy(alpha = 0.25f),
                            CircleShape,
                        )
                        .clickable { onToggleMusic() },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (isMusicEnabled) Icons.Default.MusicNote else Icons.Default.MusicOff,
                        contentDescription = if (isMusicEnabled) "关闭音乐" else "开启音乐",
                        tint = if (isMusicEnabled) ParlorColors.AmosCyan.copy(alpha = 0.9f)
                        else Color.White.copy(alpha = 0.5f),
                        modifier = Modifier.size(18.dp),
                    )
                }

                // 右下角放骰子凹槽（位于空白角区，不遮挡玩家面板）
                DiagonalDiceSlot(
                    hasDice = !showDiceToss,
                    d1 = dice1,
                    d2 = dice2,
                    onClick = { triggerDiceToss() },
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = boardSize * 0.055f, bottom = boardSize * 0.055f)
                        .rotate(-45f),
                )

                // 四臂风位字牌（東红 / 南西北白，随庄家轮转）
                val armOffset = boardSize * 0.165f
                val (bKanji, bEast) = windKanjiForSeat(0)
                CompassArmWindLabel(
                    kanji = bKanji,
                    isEast = bEast,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .offset(y = armOffset),
                )
                val (rKanji, rEast) = windKanjiForSeat(1)
                CompassArmWindLabel(
                    kanji = rKanji,
                    isEast = rEast,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .offset(x = armOffset)
                        .rotate(-90f),
                )
                val (tKanji, tEast) = windKanjiForSeat(2)
                CompassArmWindLabel(
                    kanji = tKanji,
                    isEast = tEast,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .offset(y = -armOffset)
                        .rotate(180f),
                )
                if (state.mode == PlayerMode.FOUR_PLAYER) {
                    val (lKanji, lEast) = windKanjiForSeat(3)
                    CompassArmWindLabel(
                        kanji = lKanji,
                        isEast = lEast,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .offset(x = -armOffset)
                            .rotate(90f),
                    )
                }

                // 四边白色半圆弧内的骰子点数快速提示（投到对应点数时高亮！）
                val hintOffset = boardSize * 0.255f
                DiceHintArcRow(
                    numbers = seatDiceNumbers(0),
                    activeSum = activeDiceSum,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .offset(y = hintOffset),
                )
                DiceHintArcRow(
                    numbers = seatDiceNumbers(1),
                    activeSum = activeDiceSum,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .offset(x = hintOffset)
                        .rotate(-90f),
                )
                DiceHintArcRow(
                    numbers = seatDiceNumbers(2),
                    activeSum = activeDiceSum,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .offset(y = -hintOffset)
                        .rotate(180f),
                )
                if (state.mode == PlayerMode.FOUR_PLAYER) {
                    DiceHintArcRow(
                        numbers = seatDiceNumbers(3),
                        activeSum = activeDiceSum,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .offset(x = -hintOffset)
                            .rotate(90f),
                    )
                }

                // 中央场况仪表盘
                CenterRoundDial(
                    state = state,
                    modifier = Modifier.align(Alignment.Center),
                )

                // 外缘立直棒凹槽 & 玩家控制台（下方 0°）
                state.players.getOrNull(0)?.let { p ->
                    SeatConsole(
                        player = p,
                        enableNukiNorth = state.mode == PlayerMode.THREE_PLAYER && state.settings.enableNukiNorth,
                        nukiDisabled = totalNukiOnTable >= 4,
                        showDeltaBadge = showDeltaOverlay && p.lastDelta != 0,
                        deltaAnimProgress = deltaAnimProgress.value,
                        onScoreClick = { inspectedPlayerIdx = if (inspectedPlayerIdx == p.index) null else p.index },
                        onRiichi = { onRiichiClick(p.index) },
                        onWin = { onWinClick(p.index) },
                        onNukiNorth = { onNukiNorthClick(p.index) },
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 3.dp)
                            .then(slamSeatModifier(p.index)),
                    )
                }

                // 右侧玩家 (-90°，交换宽高后贴齐右边)
                state.players.getOrNull(1)?.let { p ->
                    SeatConsole(
                        player = p,
                        enableNukiNorth = state.mode == PlayerMode.THREE_PLAYER && state.settings.enableNukiNorth,
                        nukiDisabled = totalNukiOnTable >= 4,
                        showDeltaBadge = showDeltaOverlay && p.lastDelta != 0,
                        deltaAnimProgress = deltaAnimProgress.value,
                        onScoreClick = { inspectedPlayerIdx = if (inspectedPlayerIdx == p.index) null else p.index },
                        onRiichi = { onRiichiClick(p.index) },
                        onWin = { onWinClick(p.index) },
                        onNukiNorth = { onNukiNorthClick(p.index) },
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .padding(end = 3.dp)
                            .rotated90Layout(-90f)
                            .then(slamSeatModifier(p.index)),
                    )
                }

                // 上方对家 (180°)
                state.players.getOrNull(2)?.let { p ->
                    SeatConsole(
                        player = p,
                        enableNukiNorth = state.mode == PlayerMode.THREE_PLAYER && state.settings.enableNukiNorth,
                        nukiDisabled = totalNukiOnTable >= 4,
                        showDeltaBadge = showDeltaOverlay && p.lastDelta != 0,
                        deltaAnimProgress = deltaAnimProgress.value,
                        onScoreClick = { inspectedPlayerIdx = if (inspectedPlayerIdx == p.index) null else p.index },
                        onRiichi = { onRiichiClick(p.index) },
                        onWin = { onWinClick(p.index) },
                        onNukiNorth = { onNukiNorthClick(p.index) },
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 3.dp)
                            .rotate(180f)
                            .then(slamSeatModifier(p.index)),
                    )
                }

                // 左侧上家 (+90°, 仅四麻，交换宽高后贴齐左边)
                if (state.mode == PlayerMode.FOUR_PLAYER) {
                    state.players.getOrNull(3)?.let { p ->
                        SeatConsole(
                            player = p,
                            enableNukiNorth = false,
                            nukiDisabled = true,
                            showDeltaBadge = showDeltaOverlay && p.lastDelta != 0,
                            deltaAnimProgress = deltaAnimProgress.value,
                            onScoreClick = { inspectedPlayerIdx = if (inspectedPlayerIdx == p.index) null else p.index },
                            onRiichi = { onRiichiClick(p.index) },
                            onWin = { onWinClick(p.index) },
                            onNukiNorth = {},
                            modifier = Modifier
                                .align(Alignment.CenterStart)
                                .padding(start = 3.dp)
                                .rotated90Layout(90f)
                                .then(slamSeatModifier(p.index)),
                        )
                    }
                }

                // 胡牌面板砸击风盘的冲击波与裂痕特效层
                if (slammedPlayerIndex != null && impactProgress > 0f) {
                    CompassSlamCrackOverlay(
                        seatIndex = slammedPlayerIndex,
                        impactProgress = impactProgress,
                        modifier = Modifier.zIndex(25f),
                    )
                }

                // 双响/三响 3 秒等待提示（不遮挡各家「胡」按钮）
                if (multiRonWaitSeconds != null) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .zIndex(26f)
                            .clip(RoundedCornerShape(20.dp))
                            .background(Color(0xE61A202C))
                            .border(1.5.dp, ParlorColors.AccentGold, RoundedCornerShape(20.dp))
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                    ) {
                        Text(
                            text = "等待双响/三响… ${multiRonWaitSeconds}s（可点击其他家「胡」）",
                            color = ParlorColors.AccentGold,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }

                // 3D 骰子直接在风盘中央投掷落盘（非弹窗）
                if (showDiceToss) {
                    CompassDiceTossOverlay(
                        d1 = dice1,
                        d2 = dice2,
                        rollTrigger = diceRollTrigger,
                        isRolling = isDiceRolling,
                        onRollFinished = {
                            isDiceRolling = false
                            val sum = dice1 + dice2
                            activeDiceSum = sum
                            onDiceRolled(dice1, dice2)
                        },
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(150.dp),
                    )
                }

                // 点击分数查看 +多少分 / -多少分 详情卡片
                inspectedPlayerIdx?.let { pid ->
                    state.players.getOrNull(pid)?.let { player ->
                        val startPts = if (state.mode == PlayerMode.FOUR_PLAYER) state.settings.startPoints4P else state.settings.startPoints3P
                        ScoreBreakdownBoardCard(
                            player = player,
                            startPoints = startPts,
                            onDismiss = { inspectedPlayerIdx = null },
                            modifier = Modifier.align(Alignment.Center),
                        )
                    }
                }

                // 开局抽风位：东南西北麻将牌混洗与点开选择（直接在风盘上方进行，非弹窗）
                if (showWindDrawOverlay) {
                    WindDrawBoardOverlay(
                        playerCount = state.players.size,
                        onCancel = { showWindDrawOverlay = false },
                        onConfirmDealer = { dealerIdx ->
                            showWindDrawOverlay = false
                            activeDiceSum = null
                            onConfirmDealer(dealerIdx)
                        },
                        onShuffleStart = onTileShuffleSound,
                        onTileFlip = onTileFlipSound,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // 底部双主按钮：流局结算 & 番种百科
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BottomActionCardButton(
                icon = Icons.Default.Balance,
                title = "流局 / 满贯",
                accent = ParlorColors.AmosCyan,
                onClick = onRyuukyokuClick,
                modifier = Modifier.weight(1f),
            )
            BottomActionCardButton(
                icon = Icons.AutoMirrored.Filled.MenuBook,
                title = "番种百科",
                accent = ParlorColors.AccentGold,
                onClick = onEncyclopediaClick,
                modifier = Modifier.weight(1f),
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        // 状态通知条
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(ParlorColors.SurfaceNavy)
                .border(1.dp, ParlorColors.BorderSubtle, RoundedCornerShape(10.dp))
                .padding(horizontal = 12.dp, vertical = 7.dp),
        ) {
            Text(
                text = "最近动态：${state.lastActionSummary}",
                color = ParlorColors.TextSecondary,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun QuickSetupPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    accent: Color,
    highlighted: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .height(36.dp)
            .clip(RoundedCornerShape(11.dp))
            .background(if (highlighted) accent.copy(alpha = 0.14f) else ParlorColors.SurfaceNavy)
            .border(
                width = 1.dp,
                color = if (highlighted) accent.copy(alpha = 0.55f) else ParlorColors.BorderSubtle,
                shape = RoundedCornerShape(11.dp),
            )
            .clickable { onClick() }
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            color = if (highlighted) ParlorColors.TextPrimary else ParlorColors.TextSecondary,
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun BottomActionCardButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(ParlorColors.SurfaceNavy)
            .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
            .clickable { onClick() }
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(19.dp))
        Spacer(modifier = Modifier.width(8.dp))
        Text(title, color = ParlorColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
    }
}

@Composable
private fun AmosCompassBodyCanvas(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = w / 2f
        val cy = h / 2f
        val arm = w * 0.21f

        // 四边白色半圆弧指示窗（还原 AMOS COMPASS）
        val arcR = w * 0.285f
        drawCircle(
            color = Color.White.copy(alpha = 0.88f),
            radius = arcR,
            center = Offset(cx, cy),
        )
        // 遮罩还原中间蓝色底，只保留四边弧形窗
        drawCircle(
            color = Color(0xFF3AA6DB),
            radius = w * 0.22f,
            center = Offset(cx, cy),
        )

        // 深海蓝十字主轴
        drawRoundRect(
            color = ParlorColors.AmosCrossNavy,
            topLeft = Offset(cx - arm / 2f, h * 0.28f),
            size = Size(arm, h * 0.44f),
            cornerRadius = CornerRadius(30f, 30f),
        )
        drawRoundRect(
            color = ParlorColors.AmosCrossNavy,
            topLeft = Offset(w * 0.28f, cy - arm / 2f),
            size = Size(w * 0.44f, arm),
            cornerRadius = CornerRadius(30f, 30f),
        )
        drawCircle(
            color = ParlorColors.AmosCrossNavy,
            radius = w * 0.145f,
            center = Offset(cx, cy),
        )
        drawCircle(
            color = ParlorColors.AmosCyan.copy(alpha = 0.45f),
            radius = w * 0.125f,
            center = Offset(cx, cy),
            style = Stroke(width = 2.0f),
        )

        // 八芒星罗盘纹
        val starR = w * 0.11f
        val innerR = w * 0.035f
        val path = Path().apply {
            for (i in 0 until 8) {
                val angle = Math.toRadians((i * 45 - 90).toDouble())
                val r = if (i % 2 == 0) starR else starR * 0.68f
                val px = cx + (r * cos(angle)).toFloat()
                val py = cy + (r * sin(angle)).toFloat()
                val nextAngle = Math.toRadians(((i + 0.5) * 45 - 90).toDouble())
                val ix = cx + (innerR * cos(nextAngle)).toFloat()
                val iy = cy + (innerR * sin(nextAngle)).toFloat()
                if (i == 0) moveTo(px, py) else lineTo(px, py)
                lineTo(ix, iy)
            }
            close()
        }
        drawPath(path = path, color = ParlorColors.AmosCyan.copy(alpha = 0.28f))
    }
}

@Composable
private fun DiagonalDiceSlot(
    hasDice: Boolean,
    d1: Int = 3,
    d2: Int = 5,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .width(54.dp)
            .height(26.dp)
            .clip(RoundedCornerShape(7.dp))
            .background(Color(0xFF1E293B))
            .border(1.5.dp, Color(0xFF0F172A), RoundedCornerShape(7.dp))
            .clickable { onClick() }
            .padding(horizontal = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (hasDice) {
            val (rx1, ry1) = targetRotationForFace(d1)
            val (rx2, ry2) = targetRotationForFace(d2)
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Dice3DCube(rx = rx1 + 0.22f, ry = ry1 - 0.18f, rz = 0f, sizeDp = 18.dp)
                Dice3DCube(rx = rx2 + 0.18f, ry = ry2 + 0.22f, rz = 0f, sizeDp = 18.dp)
            }
        }
    }
}

@Composable
private fun CompassArmWindLabel(
    kanji: String,
    isEast: Boolean,
    modifier: Modifier = Modifier,
) {
    Text(
        text = kanji,
        color = if (isEast) Color(0xFFEF4444) else Color.White,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 18.sp,
        modifier = modifier,
    )
}

@Composable
private fun DiceHintArcRow(
    numbers: List<Int>,
    activeSum: Int?,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        numbers.forEachIndexed { idx, n ->
            val isHit = activeSum == n
            if (idx > 0) {
                Text(
                    text = "·",
                    color = Color(0xFF334155),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(5.dp))
                    .background(if (isHit) ParlorColors.EastRed else Color.Transparent)
                    .padding(horizontal = if (isHit) 4.dp else 1.dp, vertical = 0.5.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = n.toString(),
                    color = if (isHit) Color.White else Color(0xFF0F172A),
                    fontSize = if (isHit) 11.sp else 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                    lineHeight = 12.sp,
                )
            }
        }
    }
}

@Composable
private fun CenterRoundDial(
    state: GameState,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .size(68.dp)
            .shadow(8.dp, CircleShape),
        shape = CircleShape,
        color = Color(0xFF061529),
        border = androidx.compose.foundation.BorderStroke(2.dp, ParlorColors.AmosCyan),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(3.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = state.roundTitle,
                color = ParlorColors.AccentGold,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 13.sp,
                lineHeight = 14.sp,
            )
            Text(
                text = "${state.honba} 本场",
                color = ParlorColors.TextPrimary,
                fontSize = 9.sp,
                lineHeight = 10.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = "供托 ×${state.riichiSticks}",
                color = if (state.riichiSticks > 0) Color(0xFFFCA5A5) else ParlorColors.TextSecondary,
                fontSize = 9.sp,
                lineHeight = 10.sp,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
private fun SeatConsole(
    player: PlayerState,
    enableNukiNorth: Boolean,
    nukiDisabled: Boolean,
    showDeltaBadge: Boolean,
    deltaAnimProgress: Float,
    onScoreClick: () -> Unit,
    onRiichi: () -> Unit,
    onWin: () -> Unit,
    onNukiNorth: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val animatedPoints by animateIntAsState(
        targetValue = player.points,
        animationSpec = tween(durationMillis = 850, easing = FastOutSlowInEasing),
        label = "seatPts_${player.index}",
    )
    val formattedPts = NumberFormat.getNumberInstance(Locale.US).format(animatedPoints)

    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center,
    ) {
        // 外缘凹槽式控制台：上下三层布局（点数 -> 立直槽位 -> 胡牌）
        Column(
            modifier = Modifier
                .width(108.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(Color(0xF008182E))
                .border(
                    width = if (player.isRiichi) 2.dp else 1.2.dp,
                    color = if (player.isRiichi) ParlorColors.EastRed else Color(0xFF1E3A5F),
                    shape = RoundedCornerShape(11.dp),
                )
                .padding(horizontal = 6.dp, vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // 第一层：点数（点击查看 +多少 / -多少）
            Text(
                text = formattedPts,
                color = if (animatedPoints < 0) ParlorColors.EastRed else Color.White,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 13.sp,
                lineHeight = 14.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(5.dp))
                    .clickable { onScoreClick() }
                    .padding(horizontal = 4.dp, vertical = 1.dp),
            )

            Spacer(modifier = Modifier.height(2.dp))

            // 第二层：立直槽位（点击放立直棒）
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(14.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(if (player.isRiichi) Color(0xFFFDFBF7) else Color(0xFF112947))
                    .border(
                        1.dp,
                        if (player.isRiichi) ParlorColors.EastRed else Color(0xFF284D7A),
                        RoundedCornerShape(7.dp),
                    )
                    .clickable(enabled = !player.isRiichi) { onRiichi() },
                contentAlignment = Alignment.Center,
            ) {
                if (player.isRiichi) {
                    Box(
                        modifier = Modifier
                            .size(5.dp)
                            .clip(CircleShape)
                            .background(ParlorColors.EastRed),
                    )
                } else {
                    Text(
                        text = "立直",
                        color = Color(0xFF93C5FD),
                        fontSize = 8.sp,
                        lineHeight = 9.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            Spacer(modifier = Modifier.height(3.dp))

            // 第三层：胡牌 + 三麻拔北（最多4枚）
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Button(
                    onClick = onWin,
                    modifier = Modifier
                        .weight(1f)
                        .height(20.dp),
                    shape = RoundedCornerShape(6.dp),
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ParlorColors.AmosCyan,
                        contentColor = ParlorColors.BgAbyss,
                    ),
                ) {
                    Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(10.dp))
                    Spacer(modifier = Modifier.width(3.dp))
                    Text("胡牌", fontSize = 9.sp, fontWeight = FontWeight.ExtraBold)
                }

                if (enableNukiNorth) {
                    Box(
                        modifier = Modifier
                            .height(20.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (nukiDisabled) Color(0xFF0F2138) else Color(0xFF1E3A5F))
                            .border(
                                1.dp,
                                if (nukiDisabled) Color(0xFF334155) else ParlorColors.AccentGold.copy(alpha = 0.5f),
                                RoundedCornerShape(6.dp),
                            )
                            .clickable(enabled = !nukiDisabled) { onNukiNorth() }
                            .padding(horizontal = 5.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "北${player.nukiNorthCount}",
                            color = if (nukiDisabled) ParlorColors.TextSecondary else ParlorColors.AccentGold,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }

        // 结算扣分/加分飘字动画
        if (showDeltaBadge) {
            val isGain = player.lastDelta > 0
            val sign = if (isGain) "+" else ""
            val alpha = when {
                deltaAnimProgress < 0.15f -> deltaAnimProgress / 0.15f
                deltaAnimProgress > 0.78f -> (1f - deltaAnimProgress) / 0.22f
                else -> 1f
            }.coerceIn(0f, 1f)
            val floatY = (-36f - deltaAnimProgress * 18f).dp
            Box(
                modifier = Modifier
                    .offset(y = floatY)
                    .alpha(alpha)
                    .shadow(6.dp, RoundedCornerShape(10.dp))
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (isGain) Color(0xFF065F46) else Color(0xFF991B1B))
                    .border(
                        1.5.dp,
                        if (isGain) ParlorColors.SuccessGreen else Color(0xFFFCA5A5),
                        RoundedCornerShape(10.dp),
                    )
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            ) {
                Text(
                    text = "$sign${NumberFormat.getNumberInstance(Locale.US).format(player.lastDelta)}",
                    color = Color.White,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 14.sp,
                )
            }
        }
    }
}

@Composable
private fun ScoreBreakdownBoardCard(
    player: PlayerState,
    startPoints: Int,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val net = player.points - startPoints
    val fmt = NumberFormat.getNumberInstance(Locale.US)
    AnimatedVisibility(
        visible = true,
        enter = fadeIn() + scaleIn(initialScale = 0.9f),
        exit = fadeOut() + scaleOut(targetScale = 0.9f),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier
                .width(206.dp)
                .shadow(14.dp, RoundedCornerShape(16.dp))
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0xF507172C))
                .border(1.5.dp, ParlorColors.AmosCyan, RoundedCornerShape(16.dp))
                .clickable { onDismiss() }
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "${player.wind.label}家点数详情",
                    color = ParlorColors.AccentGold,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 14.sp,
                )
                Text(
                    text = "轻触关闭",
                    color = ParlorColors.TextSecondary,
                    fontSize = 10.sp,
                )
            }
            BreakdownRow("当前点数", fmt.format(player.points), Color.White)
            BreakdownRow("累计得分", "+${fmt.format(player.totalGained)}", ParlorColors.SuccessGreen)
            BreakdownRow("累计失分", "-${fmt.format(player.totalLost)}", Color(0xFFFCA5A5))
            BreakdownRow(
                "净盈亏",
                "${if (net >= 0) "+" else ""}${fmt.format(net)}",
                if (net >= 0) ParlorColors.AmosCyan else ParlorColors.EastRed,
            )
            if (player.lastDelta != 0) {
                BreakdownRow(
                    "上局变动",
                    "${if (player.lastDelta > 0) "+" else ""}${fmt.format(player.lastDelta)}",
                    if (player.lastDelta > 0) ParlorColors.SuccessGreen else Color(0xFFFCA5A5),
                )
            }
        }
    }
}

private fun Modifier.rotated90Layout(degrees: Float): Modifier =
    this
        .layout { measurable, constraints ->
            val swapped = constraints.copy(
                minWidth = constraints.minHeight,
                maxWidth = constraints.maxHeight,
                minHeight = constraints.minWidth,
                maxHeight = constraints.maxWidth,
            )
            val placeable = measurable.measure(swapped)
            layout(placeable.height, placeable.width) {
                val dx = (placeable.height - placeable.width) / 2
                val dy = (placeable.width - placeable.height) / 2
                placeable.place(dx, dy)
            }
        }
        .rotate(degrees)

@Composable
private fun BreakdownRow(label: String, value: String, valueColor: Color) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, color = ParlorColors.TextSecondary, fontSize = 12.sp)
        Text(value, color = valueColor, fontWeight = FontWeight.Bold, fontSize = 12.sp)
    }
}
