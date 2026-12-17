package sbs.sanka.riichinami.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import sbs.sanka.riichinami.core.Meld
import sbs.sanka.riichinami.core.MeldType
import sbs.sanka.riichinami.core.Melds
import sbs.sanka.riichinami.core.RedFives
import sbs.sanka.riichinami.core.ScoreContext
import sbs.sanka.riichinami.core.ScoreResult
import sbs.sanka.riichinami.core.Scoring
import sbs.sanka.riichinami.core.TILE_COUNT
import sbs.sanka.riichinami.core.Tiles
import sbs.sanka.riichinami.game.GameState
import sbs.sanka.riichinami.game.PlayerMode

private data class EditableTile(
    val uid: Int,
    val tileId: Int,
    val isRedFive: Boolean = false,
)

private data class UIMeldGroup(
    val label: String,
    val meld: Meld,
    val tiles: List<EditableTile>,
)

private data class AutoMeldCandidate(
    val key: String,
    val isTripletOrQuad: Boolean,
    val baseTileId: Int,
    val tileIds: List<Int>,
    val hasFourInHand: Boolean,
)

private enum class TilePickerTarget {
    NONE,
    ADD_HAND,
    REPLACE_SELECTED,
    ADD_DORA_IND,
    ADD_URA_IND,
    QUICK_ADD_CHI,
    QUICK_ADD_PON,
    QUICK_ADD_MINKAN,
    QUICK_ADD_ANKAN,
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WinSettlementScreen(
    state: GameState,
    winnerIndex: Int,
    initialRecognizedTiles: List<Int>,
    initialRedFiveIndices: Set<Int> = emptySet(),
    previewBitmap: Bitmap? = null,
    multiRonPosition: Int = 0,
    multiRonTotal: Int = 1,
    excludedLoserIndices: Set<Int> = emptySet(),
    lockedLoserIndex: Int? = null,
    onRetakePhoto: () -> Unit,
    onCancel: () -> Unit,
    onConfirmSettlement: (loserIndex: Int?, scoreResult: ScoreResult, declaredRiichiNow: Boolean) -> Unit,
) {
    val winner = state.players[winnerIndex]
    val isMultiRon = multiRonTotal > 1
    val candidateLosers = remember(state.players, winnerIndex, excludedLoserIndices, lockedLoserIndex) {
        if (lockedLoserIndex != null) {
            state.players.filter { it.index == lockedLoserIndex }
        } else {
            state.players.filter { it.index != winnerIndex && it.index !in excludedLoserIndices }
        }
    }

    var nextUid by remember { mutableIntStateOf(1000) }
    val concealedTiles = remember {
        mutableStateListOf<EditableTile>().apply {
            initialRecognizedTiles.forEachIndexed { i, t ->
                add(EditableTile(uid = i + 1, tileId = t, isRedFive = i in initialRedFiveIndices))
            }
            sortWith(
                compareBy<EditableTile> { it.tileId }
                    .thenBy { if (it.isRedFive) 0 else 1 }
                    .thenBy { it.uid }
            )
        }
    }
    val meldGroups = remember { mutableStateListOf<UIMeldGroup>() }
    val selectedUids = remember { mutableStateListOf<Int>() }
    var winTileUid by remember { mutableStateOf(concealedTiles.lastOrNull()?.uid) }

    fun sortConcealedTiles() {
        val sorted = concealedTiles.sortedWith(
            compareBy<EditableTile> { it.tileId }
                .thenBy { if (it.isRedFive) 0 else 1 }
                .thenBy { it.uid }
        )
        concealedTiles.clear()
        concealedTiles.addAll(sorted)
    }

    var isTsumo by remember { mutableStateOf(false) }
    var loserIndex by remember(lockedLoserIndex, candidateLosers) {
        mutableIntStateOf(lockedLoserIndex ?: candidateLosers.first().index)
    }

    val doraIndicators = remember { mutableStateListOf<Int>() }
    val uraIndicators = remember { mutableStateListOf<Int>() }

    var isRiichi by remember { mutableStateOf(winner.isRiichi) }
    var isDoubleRiichi by remember { mutableStateOf(false) }
    var isIppatsu by remember { mutableStateOf(false) }
    var isLastTile by remember { mutableStateOf(false) }
    var isRinshan by remember { mutableStateOf(false) }
    var isChankan by remember { mutableStateOf(false) }
    var isTenhou by remember { mutableStateOf(false) }
    var isChiihou by remember { mutableStateOf(false) }
    var northDora by remember { mutableIntStateOf(winner.nukiNorthCount) }

    var showPhotoPreview by remember { mutableStateOf(previewBitmap != null) }
    var showFullPreviewDialog by remember { mutableStateOf(false) }
    var pickerTarget by remember {
        mutableStateOf(if (initialRecognizedTiles.isEmpty()) TilePickerTarget.ADD_HAND else TilePickerTarget.NONE)
    }
    var meldError by remember { mutableStateOf<String?>(null) }

    val activeWinTile: EditableTile? = winTileUid?.let { id -> concealedTiles.find { it.uid == id } }

    // 自动扫描当前门前手牌中可一键划为吃/碰/明杠/暗杠的候选面子
    val autoCandidates: List<AutoMeldCandidate> = remember(concealedTiles.toList(), meldGroups.size) {
        if (meldGroups.size >= 4) emptyList() else detectMeldCandidates(concealedTiles.map { it.tileId })
    }

    val allOwnedEditable = concealedTiles + meldGroups.flatMap { it.tiles }
    val redFives = RedFives(
        man = allOwnedEditable.count { it.isRedFive && it.tileId == 4 },
        pin = allOwnedEditable.count { it.isRedFive && it.tileId == 13 },
        sou = allOwnedEditable.count { it.isRedFive && it.tileId == 22 },
    )

    // 若存在副露（吃/碰/明杠，即 meld.open == true），自动取消门清限定的立直/两立直/天和/地和
    val isDealer = winnerIndex == state.dealerIndex
    val hasOpenMeld = meldGroups.any { it.meld.open }
    val effectiveRiichi = !hasOpenMeld && isRiichi
    val effectiveDoubleRiichi = !hasOpenMeld && isDoubleRiichi
    val effectiveTenhou = !hasOpenMeld && isDealer && isTsumo && isTenhou
    val effectiveChiihou = !hasOpenMeld && !isDealer && isTsumo && isChiihou

    val extraRiichiStick = if (!winner.isRiichi && (effectiveRiichi || effectiveDoubleRiichi)) 1 else 0
    val scoreCtx = ScoreContext(
        roundWind = state.roundWind.tileId,
        seatWind = winner.wind.tileId,
        isDealer = isDealer,
        isTsumo = isTsumo,
        riichi = effectiveRiichi,
        doubleRiichi = effectiveDoubleRiichi,
        ippatsu = isIppatsu && (effectiveRiichi || effectiveDoubleRiichi),
        haitei = isLastTile && isTsumo,
        houtei = isLastTile && !isTsumo,
        rinshan = isRinshan && isTsumo,
        chankan = isChankan && !isTsumo,
        tenhou = effectiveTenhou,
        chiihou = effectiveChiihou,
        northDora = if (state.mode == PlayerMode.THREE_PLAYER) northDora else 0,
        doraIndicators = doraIndicators.toList(),
        uraIndicators = uraIndicators.toList(),
        redFives = redFives,
        kyoutaku = state.riichiSticks + extraRiichiStick,
        honba = state.honba,
        isSanma = state.mode == PlayerMode.THREE_PLAYER,
        sanmaTsumoLoss = state.settings.sanmaTsumoLoss,
    )

    val rulesConfig = remember(state.settings.competitiveMode) { state.settings.toRulesConfig() }
    val scorePreview: ScoreResult = remember(
        allOwnedEditable,
        meldGroups.toList(),
        activeWinTile,
        scoreCtx,
        rulesConfig,
    ) {
        try {
            if (activeWinTile == null && concealedTiles.isNotEmpty()) {
                ScoreResult(valid = false, error = "请点选一张手牌并「设为和牌」")
            } else {
                Scoring.scoreTiles(
                    tiles = allOwnedEditable.map { it.tileId },
                    melds = meldGroups.map { it.meld },
                    winTile = activeWinTile?.tileId,
                    redFives = redFives,
                    ctx = scoreCtx,
                    rules = rulesConfig,
                )
            }
        } catch (e: Exception) {
            ScoreResult(valid = false, error = e.message ?: "牌张数量或副露异常")
        }
    }

    val expectedConcealedCount = 14 - 3 * meldGroups.size
    val diffCount = expectedConcealedCount - concealedTiles.size

    fun refreshWinTileIfNeeded() {
        if (winTileUid != null && winTileUid !in concealedTiles.map { it.uid }) {
            winTileUid = concealedTiles.lastOrNull()?.uid
        }
    }

    fun extractFromHandAsMeld(requiredTileIds: List<Int>, type: MeldType, open: Boolean) {
        meldError = null
        if (meldGroups.size >= 4) {
            meldError = "最多只能设置 4 组副露/杠子"
            return
        }
        val picked = mutableListOf<EditableTile>()
        val remaining = concealedTiles.toMutableList()
        for (tid in requiredTileIds) {
            val foundIdx = remaining.indexOfFirst { it.tileId == tid }
            if (foundIdx >= 0) {
                picked.add(remaining.removeAt(foundIdx))
            } else {
                nextUid++
                picked.add(EditableTile(uid = nextUid, tileId = tid))
            }
        }
        val parsed = Melds.parseMeld(Meld(type = type, tiles = requiredTileIds.sorted(), open = open))
        val label = when (parsed.type) {
            MeldType.CHI -> "吃(副露)"
            MeldType.PON -> "碰(副露)"
            MeldType.KAN -> if (parsed.open) "明杠(副露)" else "暗杠(门清)"
        }
        concealedTiles.clear()
        concealedTiles.addAll(remaining)
        selectedUids.clear()
        meldGroups.add(UIMeldGroup(label = label, meld = parsed, tiles = picked.sortedBy { it.tileId }))
        refreshWinTileIfNeeded()
    }

    fun tryFormMeldFromSelection(open: Boolean) {
        meldError = null
        val picked = concealedTiles.filter { it.uid in selectedUids }
        if (picked.size != 3 && picked.size != 4) {
            meldError = "请先点选 3 张（吃/碰）或 4 张（杠）手牌"
            return
        }
        try {
            val sortedIds = picked.map { it.tileId }.sorted()
            val dummyType = when {
                sortedIds.size == 4 -> MeldType.KAN
                sortedIds[0] == sortedIds[1] && sortedIds[1] == sortedIds[2] -> MeldType.PON
                else -> MeldType.CHI
            }
            val parsed = Melds.parseMeld(Meld(type = dummyType, tiles = sortedIds, open = open))
            val label = when (parsed.type) {
                MeldType.CHI -> "吃(副露)"
                MeldType.PON -> "碰(副露)"
                MeldType.KAN -> if (parsed.open) "明杠(副露)" else "暗杠(门清)"
            }
            concealedTiles.removeAll { it.uid in selectedUids }
            selectedUids.clear()
            meldGroups.add(UIMeldGroup(label = label, meld = parsed, tiles = picked.sortedBy { it.tileId }))
            refreshWinTileIfNeeded()
        } catch (_: Exception) {
            meldError = "所选牌不构成同花色顺子或相同刻子/杠子"
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ParlorColors.BgAbyss),
    ) {
        // 顶部深色导航栏
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(ParlorColors.SurfaceNavy)
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onCancel) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回", tint = ParlorColors.TextPrimary)
                }
                Column {
                    Text(
                        text = "${winner.wind.label}家和牌结算",
                        color = ParlorColors.TextPrimary,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 17.sp,
                    )
                    Text(
                        text = "${state.roundTitle} · ${state.honba}本场 · 供托×${state.riichiSticks}",
                        color = ParlorColors.AccentGold,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                if (previewBitmap != null) {
                    ParlorActionPill(
                        label = if (showPhotoPreview) "收起原图" else "查看原图",
                        icon = if (showPhotoPreview) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                        onClick = { showPhotoPreview = !showPhotoPreview },
                    )
                }
                ParlorActionPill(
                    label = "重拍",
                    icon = Icons.Default.CameraAlt,
                    accent = ParlorColors.AmosCyan,
                    onClick = onRetakePhoto,
                )
            }
        }

        HorizontalDivider(color = ParlorColors.BorderSubtle)

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // 识别原图核对条（完整比例显示 + 点击放大全屏查看）
            if (previewBitmap != null && showPhotoPreview) {
                val aspect = (previewBitmap.width.toFloat() / previewBitmap.height.coerceAtLeast(1).toFloat())
                    .coerceIn(0.6f, 3.2f)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(ParlorColors.SurfaceNavy)
                        .border(1.dp, ParlorColors.BorderSubtle, RoundedCornerShape(14.dp))
                        .clickable { showFullPreviewDialog = true }
                        .padding(6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Image(
                        bitmap = previewBitmap.asImageBitmap(),
                        contentDescription = "识别预览（点击放大）",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(aspect)
                            .heightIn(max = 260.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFF0B1220)),
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "点击图片可全屏放大核对牌面与红5识别",
                        color = ParlorColors.TextSecondary,
                        fontSize = 11.sp,
                    )
                }
            }

            if (showFullPreviewDialog && previewBitmap != null) {
                Dialog(
                    onDismissRequest = { showFullPreviewDialog = false },
                    properties = DialogProperties(usePlatformDefaultWidth = false),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.94f))
                            .clickable { showFullPreviewDialog = false }
                            .padding(12.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Image(
                            bitmap = previewBitmap.asImageBitmap(),
                            contentDescription = "识别原图全屏预览",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize(),
                        )
                        Text(
                            text = "轻触任意位置关闭",
                            color = Color.White.copy(alpha = 0.75f),
                            fontSize = 12.sp,
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 16.dp),
                        )
                    }
                }
            }

            // 1. 和牌方式：自摸 / 荣和
            ParlorCard {
                if (isMultiRon) {
                    val multiLabel = if (multiRonTotal >= 3) "三响结算" else "双响结算"
                    Text(
                        text = "$multiLabel（第 ${multiRonPosition + 1}/$multiRonTotal 家：${winner.wind.label}家）— 本场费与立直棒将自动归头跳和牌者",
                        color = ParlorColors.AccentGold,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("和牌方式", color = ParlorColors.TextSecondary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (!isMultiRon) {
                            ParlorToggleChip(text = "自摸", selected = isTsumo, onClick = { isTsumo = true })
                        }
                        ParlorToggleChip(
                            text = "荣和（放铳）",
                            selected = !isTsumo,
                            onClick = {
                                isTsumo = false
                                isTenhou = false
                                isChiihou = false
                            },
                        )
                    }
                }
                if (!isTsumo) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("放铳家", color = ParlorColors.TextSecondary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            candidateLosers.forEach { p ->
                                ParlorToggleChip(
                                    text = "${p.wind.label}家",
                                    selected = loserIndex == p.index,
                                    accentColor = ParlorColors.EastRed,
                                    onClick = {
                                        if (lockedLoserIndex == null) {
                                            loserIndex = p.index
                                        }
                                    },
                                )
                            }
                        }
                    }
                }
            }

            // 2. 翡翠麻将绒布牌槽（门前手牌编辑）
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        Brush.verticalGradient(
                            listOf(ParlorColors.FeltGreen, ParlorColors.FeltEmeraldDark)
                        )
                    )
                    .border(1.5.dp, Color(0xFF1E6B52), RoundedCornerShape(16.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "门前手牌（${concealedTiles.size}/$expectedConcealedCount）",
                        color = ParlorColors.TextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                    )

                    val badgeText = when {
                        diffCount == 0 -> "3n+2 已就绪"
                        diffCount > 0 -> "还差 $diffCount 张"
                        else -> "超出 ${-diffCount} 张"
                    }
                    val badgeColor = if (diffCount == 0) ParlorColors.SuccessGreen else ParlorColors.AccentGold
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(badgeColor.copy(alpha = 0.18f))
                            .border(1.dp, badgeColor.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
                            .padding(horizontal = 10.dp, vertical = 3.dp),
                    ) {
                        Text(badgeText, color = badgeColor, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }

                if (concealedTiles.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "点击下方「+ 补牌」点选麻将牌，或点击右上角「重拍」",
                            color = Color(0xFFA7F3D0),
                            fontSize = 13.sp,
                        )
                    }
                } else {
                    FlowRow(
                        modifier = Modifier.padding(top = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        concealedTiles.forEach { item ->
                            val selected = item.uid in selectedUids
                            Box(modifier = Modifier.align(Alignment.Bottom)) {
                                MahjongTileChip(
                                    tileId = item.tileId,
                                    isRedFive = item.isRedFive,
                                    isSelected = selected,
                                    isWinTile = activeWinTile?.uid == item.uid,
                                    onClick = {
                                        if (selected) selectedUids.remove(item.uid) else selectedUids.add(item.uid)
                                    },
                                )
                            }
                        }
                    }
                }

                // 单张改牌 / 和了牌 / 赤5 工具条
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ParlorActionPill(
                        label = "+ 补牌",
                        accent = ParlorColors.AccentGold,
                        onClick = { pickerTarget = TilePickerTarget.ADD_HAND },
                    )

                    if (selectedUids.size == 1) {
                        val target = concealedTiles.find { it.uid == selectedUids.first() }
                        if (target != null) {
                            val isCurrentWin = target.uid == activeWinTile?.uid
                            ParlorActionPill(
                                label = if (isCurrentWin) "取消和牌" else "设为和牌",
                                accent = if (isCurrentWin) ParlorColors.EastRed else ParlorColors.AccentGold,
                                onClick = {
                                    winTileUid = if (isCurrentWin) null else target.uid
                                    selectedUids.clear()
                                },
                            )
                            ParlorActionPill(
                                label = "改牌",
                                accent = ParlorColors.AmosCyan,
                                onClick = { pickerTarget = TilePickerTarget.REPLACE_SELECTED },
                            )
                            if (Tiles.isRedFiveTile(target.tileId)) {
                                ParlorActionPill(
                                    label = if (target.isRedFive) "改为普通5" else "标为赤5",
                                    accent = ParlorColors.EastRed,
                                    onClick = {
                                        val idx = concealedTiles.indexOfFirst { it.uid == target.uid }
                                        if (idx >= 0) {
                                            concealedTiles[idx] = target.copy(isRedFive = !target.isRedFive)
                                        }
                                        selectedUids.clear()
                                    },
                                )
                            }
                        }
                    }

                    if (selectedUids.size in 3..4) {
                        ParlorActionPill(
                            label = if (selectedUids.size == 3) "所选3张设为吃/碰" else "所选4张设为明杠",
                            accent = ParlorColors.AmosCyan,
                            filled = true,
                            onClick = { tryFormMeldFromSelection(open = true) },
                        )
                    }
                    if (selectedUids.size == 4) {
                        ParlorActionPill(
                            label = "所选4张设为暗杠",
                            accent = ParlorColors.AccentGold,
                            filled = true,
                            onClick = { tryFormMeldFromSelection(open = false) },
                        )
                    }

                    if (selectedUids.isNotEmpty()) {
                        ParlorActionPill(
                            label = "删除(${selectedUids.size})",
                            icon = Icons.Default.DeleteOutline,
                            accent = ParlorColors.EastRed,
                            onClick = {
                                concealedTiles.removeAll { it.uid in selectedUids }
                                selectedUids.clear()
                                refreshWinTileIfNeeded()
                            },
                        )
                    }
                }
            }

            // 3. 专属【副露（吃/碰/明杠）与 暗杠 设置】卡片（始终可见，一键点选！）
            ParlorCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "副露（吃/碰/明杠）与 暗杠 设置",
                        color = ParlorColors.TextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                    )
                    Text(
                        text = if (hasOpenMeld) "当前：已副露" else "当前：门前清",
                        color = if (hasOpenMeld) ParlorColors.AmosCyan else ParlorColors.SuccessGreen,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }

                // 已设定的副露 / 杠子列表（支持一键切换 碰⇄明杠⇄暗杠 或 退回手牌）
                if (meldGroups.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text("已设定的面子：", color = ParlorColors.AccentGold, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(modifier = Modifier.height(6.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        meldGroups.forEachIndexed { idx, g ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(ParlorColors.SurfaceElevated)
                                    .border(1.dp, ParlorColors.BorderSubtle, RoundedCornerShape(10.dp))
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                ) {
                                    Text(
                                        text = g.label,
                                        color = if (g.meld.open) ParlorColors.AmosCyan else ParlorColors.AccentGold,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        modifier = Modifier.padding(end = 4.dp),
                                    )
                                    val isAnkan = g.meld.type == MeldType.KAN && !g.meld.open
                                    g.tiles.forEachIndexed { tileIdx, t ->
                                        MahjongTileChip(
                                            tileId = t.tileId,
                                            isRedFive = t.isRedFive,
                                            isFaceDown = isAnkan && (tileIdx == 0 || tileIdx == g.tiles.lastIndex),
                                            tileSize = TileSize.MINI,
                                        )
                                    }
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                    // 同牌刻子/杠子支持在 碰 / 明杠 / 暗杠 间一键切换
                                    if (g.meld.type != MeldType.CHI) {
                                        val baseId = g.meld.tiles.first()
                                        ParlorActionPill(
                                            label = when {
                                                g.meld.type == MeldType.PON -> "改明杠"
                                                g.meld.open -> "改暗杠"
                                                else -> "改碰"
                                            },
                                            accent = ParlorColors.AccentGold,
                                            onClick = {
                                                when {
                                                    g.meld.type == MeldType.PON -> {
                                                        nextUid++
                                                        val fourTiles = g.tiles + EditableTile(uid = nextUid, tileId = baseId)
                                                        meldGroups[idx] = UIMeldGroup(
                                                            label = "明杠(副露)",
                                                            meld = Meld(MeldType.KAN, List(4) { baseId }, open = true),
                                                            tiles = fourTiles,
                                                        )
                                                    }
                                                    g.meld.open -> {
                                                        meldGroups[idx] = g.copy(
                                                            label = "暗杠(门清)",
                                                            meld = g.meld.copy(open = false),
                                                        )
                                                    }
                                                    else -> {
                                                        meldGroups[idx] = UIMeldGroup(
                                                            label = "碰(副露)",
                                                            meld = Meld(MeldType.PON, List(3) { baseId }, open = true),
                                                            tiles = g.tiles.take(3),
                                                        )
                                                    }
                                                }
                                            },
                                        )
                                    }
                                    ParlorActionPill(
                                        label = "退回手牌",
                                        accent = ParlorColors.EastRed,
                                        onClick = {
                                            concealedTiles.addAll(g.tiles)
                                            meldGroups.removeAt(idx)
                                        },
                                    )
                                }
                            }
                        }
                    }
                }

                // 自动识别出的手牌顺子 / 刻子 / 杠子候选：点一下直接设为吃/碰/明杠/暗杠！
                if (autoCandidates.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "检测到手牌中有以下面子，点击右侧按钮直接划为副露或杠：",
                        color = ParlorColors.TextSecondary,
                        fontSize = 12.sp,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        autoCandidates.forEach { cand ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(ParlorColors.FeltEmeraldDark)
                                    .border(1.dp, Color(0xFF1E6B52), RoundedCornerShape(10.dp))
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                    cand.tileIds.forEach { tid ->
                                        MahjongTileChip(tileId = tid, tileSize = TileSize.MINI)
                                    }
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                    if (cand.isTripletOrQuad) {
                                        val base = cand.baseTileId
                                        ParlorActionPill(
                                            label = "碰",
                                            accent = ParlorColors.AmosCyan,
                                            onClick = {
                                                extractFromHandAsMeld(List(3) { base }, MeldType.PON, open = true)
                                            },
                                        )
                                        ParlorActionPill(
                                            label = "明杠",
                                            accent = ParlorColors.AmosCyan,
                                            onClick = {
                                                extractFromHandAsMeld(List(4) { base }, MeldType.KAN, open = true)
                                            },
                                        )
                                        ParlorActionPill(
                                            label = "暗杠",
                                            accent = ParlorColors.AccentGold,
                                            onClick = {
                                                extractFromHandAsMeld(List(4) { base }, MeldType.KAN, open = false)
                                            },
                                        )
                                    } else {
                                        ParlorActionPill(
                                            label = "设为吃(副露)",
                                            accent = ParlorColors.AmosCyan,
                                            onClick = {
                                                extractFromHandAsMeld(cand.tileIds, MeldType.CHI, open = true)
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 手动直接新增吃 / 碰 / 明杠 / 暗杠（适用于拍照只拍了门前手牌的情况）
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("直接新增：", color = ParlorColors.TextSecondary, fontSize = 12.sp)
                    ParlorActionPill(
                        label = "+ 吃",
                        accent = ParlorColors.AmosCyan,
                        onClick = { pickerTarget = TilePickerTarget.QUICK_ADD_CHI },
                    )
                    ParlorActionPill(
                        label = "+ 碰",
                        accent = ParlorColors.AmosCyan,
                        onClick = { pickerTarget = TilePickerTarget.QUICK_ADD_PON },
                    )
                    ParlorActionPill(
                        label = "+ 明杠",
                        accent = ParlorColors.AmosCyan,
                        onClick = { pickerTarget = TilePickerTarget.QUICK_ADD_MINKAN },
                    )
                    ParlorActionPill(
                        label = "+ 暗杠",
                        accent = ParlorColors.AccentGold,
                        onClick = { pickerTarget = TilePickerTarget.QUICK_ADD_ANKAN },
                    )
                }

                if (meldError != null) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(meldError!!, color = Color(0xFFFCA5A5), fontSize = 12.sp, fontWeight = FontWeight.Medium)
                }
            }

            // 4. 34种矢量麻将选牌弹窗（补牌 / 改牌 / 新增副露 / 宝牌指示牌共用，按万筒条字分类）
            if (pickerTarget != TilePickerTarget.NONE) {
                val initialCategory = if (pickerTarget == TilePickerTarget.REPLACE_SELECTED) {
                    val targetTileId = concealedTiles.find { it.uid == selectedUids.firstOrNull() }?.tileId ?: 0
                    when (targetTileId) {
                        in 0..8 -> 0
                        in 9..17 -> 1
                        in 18..26 -> 2
                        else -> 3
                    }
                } else {
                    0
                }
                TilePickerDialog(
                    title = when (pickerTarget) {
                        TilePickerTarget.ADD_HAND -> "补牌（当前 ${concealedTiles.size}/$expectedConcealedCount 张）"
                        TilePickerTarget.REPLACE_SELECTED -> "改牌 · 选择替换牌面"
                        TilePickerTarget.ADD_DORA_IND -> "选择【宝牌指示牌】"
                        TilePickerTarget.ADD_URA_IND -> "选择【里宝牌指示牌】"
                        TilePickerTarget.QUICK_ADD_CHI -> "选择顺子起始数牌"
                        TilePickerTarget.QUICK_ADD_PON -> "选择要【碰】的牌"
                        TilePickerTarget.QUICK_ADD_MINKAN -> "选择要【明杠】的牌"
                        TilePickerTarget.QUICK_ADD_ANKAN -> "选择要【暗杠】的牌"
                        TilePickerTarget.NONE -> ""
                    },
                    numbersOnly = pickerTarget == TilePickerTarget.QUICK_ADD_CHI,
                    allowRedFive = pickerTarget != TilePickerTarget.QUICK_ADD_CHI,
                    handPreviewTiles = if (pickerTarget == TilePickerTarget.ADD_HAND || pickerTarget == TilePickerTarget.REPLACE_SELECTED) {
                        concealedTiles.toList()
                    } else {
                        emptyList()
                    },
                    activeWinTileUid = activeWinTile?.uid,
                    initialCategoryIndex = initialCategory,
                    onClose = { pickerTarget = TilePickerTarget.NONE },
                    onPickTile = { tileId, isRedFive ->
                        when (pickerTarget) {
                            TilePickerTarget.ADD_HAND -> {
                                nextUid++
                                val added = EditableTile(uid = nextUid, tileId = tileId, isRedFive = isRedFive)
                                concealedTiles.add(added)
                                sortConcealedTiles()
                                if (winTileUid == null) winTileUid = added.uid
                            }
                            TilePickerTarget.REPLACE_SELECTED -> {
                                val targetUid = selectedUids.firstOrNull()
                                val idx = concealedTiles.indexOfFirst { it.uid == targetUid }
                                if (idx >= 0) {
                                    concealedTiles[idx] = concealedTiles[idx].copy(tileId = tileId, isRedFive = isRedFive)
                                    sortConcealedTiles()
                                }
                                selectedUids.clear()
                                pickerTarget = TilePickerTarget.NONE
                            }
                            TilePickerTarget.ADD_DORA_IND -> {
                                doraIndicators.add(tileId)
                                pickerTarget = TilePickerTarget.NONE
                            }
                            TilePickerTarget.ADD_URA_IND -> {
                                uraIndicators.add(tileId)
                                pickerTarget = TilePickerTarget.NONE
                            }
                            TilePickerTarget.QUICK_ADD_CHI -> {
                                if (Tiles.isNumber(tileId)) {
                                    val suitBase = (tileId / 9) * 9
                                    val startOffset = (tileId % 9).coerceAtMost(6)
                                    val s = suitBase + startOffset
                                    extractFromHandAsMeld(listOf(s, s + 1, s + 2), MeldType.CHI, open = true)
                                    pickerTarget = TilePickerTarget.NONE
                                }
                            }
                            TilePickerTarget.QUICK_ADD_PON -> {
                                extractFromHandAsMeld(List(3) { tileId }, MeldType.PON, open = true)
                                pickerTarget = TilePickerTarget.NONE
                            }
                            TilePickerTarget.QUICK_ADD_MINKAN -> {
                                extractFromHandAsMeld(List(4) { tileId }, MeldType.KAN, open = true)
                                pickerTarget = TilePickerTarget.NONE
                            }
                            TilePickerTarget.QUICK_ADD_ANKAN -> {
                                extractFromHandAsMeld(List(4) { tileId }, MeldType.KAN, open = false)
                                pickerTarget = TilePickerTarget.NONE
                            }
                            TilePickerTarget.NONE -> Unit
                        }
                    },
                )
            }

            // 5. 宝牌指示牌 & 临时役
            ParlorCard {
                Text("宝牌与场况加番", color = ParlorColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Spacer(modifier = Modifier.height(10.dp))

                DoraIndicatorRow(
                    label = "宝牌指示",
                    indicators = doraIndicators,
                    onRemoveAt = { doraIndicators.removeAt(it) },
                    onAddClick = { pickerTarget = TilePickerTarget.ADD_DORA_IND },
                )

                if (effectiveRiichi || effectiveDoubleRiichi) {
                    Spacer(modifier = Modifier.height(8.dp))
                    DoraIndicatorRow(
                        label = "里宝指示",
                        indicators = uraIndicators,
                        onRemoveAt = { uraIndicators.removeAt(it) },
                        onAddClick = { pickerTarget = TilePickerTarget.ADD_URA_IND },
                    )
                }

                if (state.mode == PlayerMode.THREE_PLAYER && state.settings.enableNukiNorth) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text("拔北宝牌", color = ParlorColors.TextSecondary, fontSize = 13.sp)
                        ParlorActionPill(label = " - ", onClick = { if (northDora > 0) northDora-- })
                        Text("$northDora 枚", color = ParlorColors.AccentGold, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        ParlorActionPill(label = " + ", onClick = { if (northDora < 4) northDora++ })
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (!hasOpenMeld) {
                        ParlorToggleChip(
                            text = "立直",
                            selected = isRiichi,
                            onClick = {
                                isRiichi = !isRiichi
                                if (isRiichi) isDoubleRiichi = false
                            },
                        )
                        ParlorToggleChip(
                            text = "两立直",
                            selected = isDoubleRiichi,
                            onClick = {
                                isDoubleRiichi = !isDoubleRiichi
                                if (isDoubleRiichi) isRiichi = false
                            },
                        )
                        if (isRiichi || isDoubleRiichi) {
                            ParlorToggleChip(
                                text = "一发",
                                selected = isIppatsu,
                                accentColor = ParlorColors.AccentGold,
                                onClick = { isIppatsu = !isIppatsu },
                            )
                        }
                    }
                    ParlorToggleChip(
                        text = if (isTsumo) "海底摸月" else "河底捞鱼",
                        selected = isLastTile,
                        onClick = { isLastTile = !isLastTile },
                    )
                    if (isTsumo) {
                        ParlorToggleChip(
                            text = "岭上开花",
                            selected = isRinshan,
                            onClick = { isRinshan = !isRinshan },
                        )
                    } else {
                        ParlorToggleChip(
                            text = "抢杠",
                            selected = isChankan,
                            onClick = { isChankan = !isChankan },
                        )
                    }
                    if (!hasOpenMeld) {
                        if (isDealer) {
                            ParlorToggleChip(
                                text = "天和",
                                selected = isTenhou,
                                accentColor = ParlorColors.EastRed,
                                onClick = {
                                    isTenhou = !isTenhou
                                    if (isTenhou) {
                                        isTsumo = true
                                        isRiichi = false
                                        isDoubleRiichi = false
                                        isIppatsu = false
                                        isLastTile = false
                                        isRinshan = false
                                        isChankan = false
                                    }
                                },
                            )
                        } else {
                            ParlorToggleChip(
                                text = "地和",
                                selected = isChiihou,
                                accentColor = ParlorColors.EastRed,
                                onClick = {
                                    isChiihou = !isChiihou
                                    if (isChiihou) {
                                        isTsumo = true
                                        isRiichi = false
                                        isDoubleRiichi = false
                                        isIppatsu = false
                                        isLastTile = false
                                        isRinshan = false
                                        isChankan = false
                                    }
                                },
                            )
                        }
                    }
                }
            }

            // 6. 算番结算预览单
            SettlementPreviewCard(
                state = state,
                winnerIndex = winnerIndex,
                loserIndex = loserIndex,
                isTsumo = isTsumo,
                scorePreview = scorePreview,
            )

            Button(
                onClick = {
                    val declaredRiichiNow = !winner.isRiichi && (effectiveRiichi || effectiveDoubleRiichi)
                    onConfirmSettlement(
                        if (isTsumo) null else loserIndex,
                        scorePreview,
                        declaredRiichiNow,
                    )
                },
                enabled = scorePreview.valid,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ParlorColors.AccentGold,
                    contentColor = Color(0xFF1A1200),
                    disabledContainerColor = ParlorColors.SurfaceElevated,
                    disabledContentColor = ParlorColors.TextSecondary,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
            ) {
                Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("确认扣分并流转下一局", fontSize = 16.sp, fontWeight = FontWeight.ExtraBold)
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

private fun detectMeldCandidates(tileIds: List<Int>): List<AutoMeldCandidate> {
    val counts = IntArray(TILE_COUNT)
    for (t in tileIds) {
        if (t in 0 until TILE_COUNT) counts[t]++
    }
    val out = mutableListOf<AutoMeldCandidate>()

    // 刻子 / 杠子候选
    for (t in 0 until TILE_COUNT) {
        if (counts[t] >= 3) {
            val hasFour = counts[t] >= 4
            out.add(
                AutoMeldCandidate(
                    key = "pon_$t",
                    isTripletOrQuad = true,
                    baseTileId = t,
                    tileIds = List(if (hasFour) 4 else 3) { t },
                    hasFourInHand = hasFour,
                )
            )
        }
    }

    // 顺子候选
    for (suit in 0 until 3) {
        val base = suit * 9
        for (r in 0..6) {
            val a = base + r
            val b = a + 1
            val c = a + 2
            if (counts[a] > 0 && counts[b] > 0 && counts[c] > 0) {
                out.add(
                    AutoMeldCandidate(
                        key = "chi_$a",
                        isTripletOrQuad = false,
                        baseTileId = a,
                        tileIds = listOf(a, b, c),
                        hasFourInHand = false,
                    )
                )
            }
        }
    }
    return out
}

@Composable
private fun DoraIndicatorRow(
    label: String,
    indicators: List<Int>,
    onRemoveAt: (Int) -> Unit,
    onAddClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(label, color = ParlorColors.TextSecondary, fontSize = 13.sp)
        indicators.forEachIndexed { idx, ind ->
            val actualDora = Tiles.doraFromIndicator(ind)
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(ParlorColors.SurfaceElevated)
                    .border(1.dp, ParlorColors.BorderSubtle, RoundedCornerShape(8.dp))
                    .clickable { onRemoveAt(idx) }
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                MahjongTileChip(tileId = ind, tileSize = TileSize.MINI)
                Text("▸", color = ParlorColors.AccentGold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                MahjongTileChip(tileId = actualDora, tileSize = TileSize.MINI)
            }
        }
        ParlorActionPill(
            label = "添加",
            icon = Icons.Default.Add,
            accent = ParlorColors.AmosCyan,
            onClick = onAddClick,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SettlementPreviewCard(
    state: GameState,
    winnerIndex: Int,
    loserIndex: Int,
    isTsumo: Boolean,
    scorePreview: ScoreResult,
) {
    val borderColor = if (scorePreview.valid) ParlorColors.AccentGold.copy(alpha = 0.7f) else ParlorColors.BorderSubtle
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(ParlorColors.SurfaceNavy)
            .border(1.5.dp, borderColor, RoundedCornerShape(16.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (!scorePreview.valid) {
            Text(
                text = scorePreview.error ?: "请补齐牌张后自动算番",
                color = ParlorColors.TextSecondary,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
            )
        } else {
            val limitBadge = when {
                scorePreview.yakumanUnits >= 6 -> "${scorePreview.yakumanUnits}倍役满"
                scorePreview.yakumanUnits == 5 -> "五倍役满"
                scorePreview.yakumanUnits == 4 -> "四倍役满"
                scorePreview.yakumanUnits == 3 -> "三倍役满"
                scorePreview.yakumanUnits == 2 -> "双倍役满"
                scorePreview.yakumanUnits == 1 -> "役满"
                scorePreview.limit == "mangan" -> "满贯"
                scorePreview.limit == "haneman" -> "跳满"
                scorePreview.limit == "baiman" -> "倍满"
                scorePreview.limit == "sanbaiman" -> "三倍满"
                scorePreview.limit == "kazoe-yakuman" -> "累计役满"
                scorePreview.limit == "yakuman" -> "役满"
                scorePreview.limit == "double-yakuman" -> "双倍役满"
                scorePreview.limit == "triple-yakuman" -> "三倍役满"
                scorePreview.limit == "quadruple-yakuman" -> "四倍役满"
                scorePreview.limit == "quintuple-yakuman" -> "五倍役满"
                else -> null
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "${scorePreview.han} 番 ${scorePreview.fu} 符",
                        color = ParlorColors.AccentGold,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 22.sp,
                    )
                    if (limitBadge != null) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(ParlorColors.EastRed.copy(alpha = 0.22f))
                                .border(1.dp, ParlorColors.EastRed, RoundedCornerShape(8.dp))
                                .padding(horizontal = 8.dp, vertical = 2.dp),
                        ) {
                            Text(limitBadge, color = Color(0xFFFCA5A5), fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
                        }
                    }
                }

                Text(
                    text = "+${scorePreview.settlement.winnerTotal}",
                    color = ParlorColors.SuccessGreen,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 22.sp,
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                scorePreview.yakuList.forEach { y ->
                    YakuResultBadge("${y.name} ${y.han}番", highlight = true)
                }
                if (scorePreview.dora.dora > 0) YakuResultBadge("宝牌 ${scorePreview.dora.dora}")
                if (scorePreview.dora.ura > 0) YakuResultBadge("里宝牌 ${scorePreview.dora.ura}")
                if (scorePreview.dora.aka > 0) YakuResultBadge("赤宝牌 ${scorePreview.dora.aka}")
                if (scorePreview.dora.north > 0) YakuResultBadge("拔北 ${scorePreview.dora.north}")
            }

            if (scorePreview.fuMessages.isNotEmpty()) {
                Text(
                    text = scorePreview.fuMessages.joinToString(" · "),
                    color = ParlorColors.TextSecondary,
                    fontSize = 11.sp,
                )
            }

            HorizontalDivider(color = ParlorColors.BorderSubtle)

            val s = scorePreview.settlement
            val payDesc = if (isTsumo) {
                if (winnerIndex == state.dealerIndex) {
                    "庄家自摸：闲家各付 ${s.tsumoNonDealerPay} 点"
                } else {
                    "闲家自摸：庄家付 ${s.tsumoDealerPay} 点，闲家付 ${s.tsumoNonDealerPay} 点"
                }
            } else {
                val loserWind = state.players[loserIndex].wind.label
                "荣和：${loserWind}家支付 ${s.ronTotal} 点"
            }
            Text(
                text = "$payDesc（含 ${s.honba} 本场、供托 ${s.riichiSticks} 棒）",
                color = ParlorColors.AmosCyan,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp,
            )
        }
    }
}

@Composable
private fun YakuResultBadge(text: String, highlight: Boolean = false) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (highlight) ParlorColors.SurfaceElevated else Color(0xFF1E293B))
            .border(
                1.dp,
                if (highlight) ParlorColors.AmosCyan.copy(alpha = 0.45f) else ParlorColors.BorderSubtle,
                RoundedCornerShape(8.dp),
            )
            .padding(horizontal = 9.dp, vertical = 4.dp),
    ) {
        Text(
            text = text,
            color = if (highlight) ParlorColors.TextPrimary else ParlorColors.AccentGoldSoft,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

private data class TileCategory(
    val label: String,
    val range: IntRange,
    val redFiveTileId: Int? = null,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TilePickerDialog(
    title: String,
    numbersOnly: Boolean = false,
    allowRedFive: Boolean = true,
    handPreviewTiles: List<EditableTile> = emptyList(),
    activeWinTileUid: Int? = null,
    initialCategoryIndex: Int = 0,
    onClose: () -> Unit,
    onPickTile: (tileId: Int, isRedFive: Boolean) -> Unit,
) {
    val categories = remember(numbersOnly) {
        if (numbersOnly) {
            listOf(
                TileCategory("万", 0..8, 4),
                TileCategory("筒", 9..17, 13),
                TileCategory("条", 18..26, 22),
            )
        } else {
            listOf(
                TileCategory("万", 0..8, 4),
                TileCategory("筒", 9..17, 13),
                TileCategory("条", 18..26, 22),
                TileCategory("字", 27..33, null),
            )
        }
    }
    var selectedTab by remember(numbersOnly, initialCategoryIndex) {
        mutableIntStateOf(initialCategoryIndex.coerceIn(0, categories.lastIndex))
    }

    Dialog(onDismissRequest = onClose) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(ParlorColors.SurfaceNavy)
                .border(1.5.dp, ParlorColors.BorderSubtle, RoundedCornerShape(18.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = title,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = ParlorColors.AccentGold,
                )
                Text(
                    text = "完成",
                    color = ParlorColors.AmosCyan,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onClose() }
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }

            // 当前门前手牌实时预览（防止弹窗遮挡手牌）
            if (handPreviewTiles.isNotEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(ParlorColors.FeltEmeraldDark)
                        .border(1.dp, Color(0xFF1E6B52), RoundedCornerShape(10.dp))
                        .padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Text(
                        text = "当前门前手牌（${handPreviewTiles.size}张）",
                        color = Color(0xFFA7F3D0),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        handPreviewTiles.forEach { item ->
                            MahjongTileChip(
                                tileId = item.tileId,
                                isRedFive = item.isRedFive,
                                isWinTile = activeWinTileUid == item.uid,
                                isHorizontal = false,
                                tileSize = TileSize.MINI,
                            )
                        }
                    }
                }
            }

            // 万 / 筒 / 条 / 字 分类标签栏
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(ParlorColors.BgAbyss)
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                categories.forEachIndexed { idx, cat ->
                    val active = idx == selectedTab
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(9.dp))
                            .background(if (active) ParlorColors.AmosCyan else Color.Transparent)
                            .clickable { selectedTab = idx }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = cat.label,
                            color = if (active) ParlorColors.BgAbyss else ParlorColors.TextSecondary,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 14.sp,
                        )
                    }
                }
            }

            // 当前分类下的麻将牌（含对应花色的赤5宝牌）
            val activeCat = categories[selectedTab]
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                for (t in activeCat.range) {
                    MahjongTileChip(
                        tileId = t,
                        tileSize = TileSize.REGULAR,
                        onClick = { onPickTile(t, false) },
                    )
                }
                if (allowRedFive && activeCat.redFiveTileId != null) {
                    MahjongTileChip(
                        tileId = activeCat.redFiveTileId,
                        isRedFive = true,
                        tileSize = TileSize.REGULAR,
                        onClick = { onPickTile(activeCat.redFiveTileId, true) },
                    )
                }
            }
        }
    }
}

@Composable
private fun ParlorCard(content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(ParlorColors.SurfaceNavy)
            .border(1.dp, ParlorColors.BorderSubtle, RoundedCornerShape(16.dp))
            .padding(12.dp),
    ) {
        content()
    }
}

@Composable
private fun ParlorToggleChip(
    text: String,
    selected: Boolean,
    accentColor: Color = ParlorColors.AmosCyan,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) accentColor.copy(alpha = 0.22f) else ParlorColors.SurfaceElevated)
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) accentColor else ParlorColors.BorderSubtle,
                shape = RoundedCornerShape(10.dp),
            )
            .clickable { onClick() }
            .padding(horizontal = 13.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = if (selected) ParlorColors.TextPrimary else ParlorColors.TextSecondary,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            fontSize = 13.sp,
        )
    }
}

@Composable
private fun ParlorActionPill(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    accent: Color = ParlorColors.TextPrimary,
    filled: Boolean = false,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (filled) accent else ParlorColors.SurfaceElevated)
            .border(1.dp, if (filled) accent else accent.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
            .clickable { onClick() }
            .padding(horizontal = 11.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (filled) ParlorColors.BgAbyss else accent,
                modifier = Modifier.size(15.dp),
            )
            Spacer(modifier = Modifier.width(4.dp))
        }
        Text(
            text = label,
            color = if (filled) ParlorColors.BgAbyss else accent,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}
