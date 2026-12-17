package sbs.sanka.riichinami.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import sbs.sanka.riichinami.game.GameSettings
import sbs.sanka.riichinami.game.GameState
import sbs.sanka.riichinami.game.PlayerMode
import sbs.sanka.riichinami.game.PlayerState
import sbs.sanka.riichinami.game.WindSeat
import kotlinx.coroutines.delay
import kotlin.random.Random

@Composable
fun SettingsDialog(
    state: GameState,
    onDismiss: () -> Unit,
    onSave: (GameSettings, Boolean) -> Unit,
) {
    var start4P by remember { mutableStateOf(state.settings.startPoints4P.toString()) }
    var start3P by remember { mutableStateOf(state.settings.startPoints3P.toString()) }
    var sanmaTsumoLoss by remember { mutableStateOf(state.settings.sanmaTsumoLoss) }
    var enableNukiNorth by remember { mutableStateOf(state.settings.enableNukiNorth) }
    var tobiEndsGame by remember { mutableStateOf(state.settings.tobiEndsGame) }
    var competitiveMode by remember { mutableStateOf(state.settings.competitiveMode) }
    var strictHeadBump by remember { mutableStateOf(state.settings.strictHeadBump) }
    var resetMatch by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("对局设置", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = start4P,
                    onValueChange = { start4P = it.filter { ch -> ch.isDigit() } },
                    label = { Text("四人麻将起始点数") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = start3P,
                    onValueChange = { start3P = it.filter { ch -> ch.isDigit() } },
                    label = { Text("三人麻将起始点数") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                SettingSwitchRow("三麻自摸损", sanmaTsumoLoss) { sanmaTsumoLoss = it }
                SettingSwitchRow("三麻拔北宝牌", enableNukiNorth) { enableNukiNorth = it }
                SettingSwitchRow("击飞（负分）自动结束", tobiEndsGame) { tobiEndsGame = it }
                HorizontalDivider()
                SettingSwitchRow(
                    label = "竞技模式（严格头跳、最多役满）",
                    checked = competitiveMode,
                    onCheckedChange = { enabled ->
                        competitiveMode = enabled
                        if (enabled) strictHeadBump = true
                    },
                )
                SettingSwitchRow(
                    label = if (competitiveMode) "严格头跳（竞技模式已强制开启）" else "严格头跳（关闭后允许双响/三响）",
                    checked = competitiveMode || strictHeadBump,
                    enabled = !competitiveMode,
                    onCheckedChange = { strictHeadBump = it },
                )
                HorizontalDivider()
                SettingSwitchRow("保存并立即重置当前半庄", resetMatch) { resetMatch = it }
            }
        },
        confirmButton = {
            Button(onClick = {
                val p4 = start4P.toIntOrNull()?.coerceAtLeast(1000) ?: state.settings.startPoints4P
                val p3 = start3P.toIntOrNull()?.coerceAtLeast(1000) ?: state.settings.startPoints3P
                onSave(
                    state.settings.copy(
                        startPoints4P = p4,
                        startPoints3P = p3,
                        sanmaTsumoLoss = sanmaTsumoLoss,
                        enableNukiNorth = enableNukiNorth,
                        tobiEndsGame = tobiEndsGame,
                        competitiveMode = competitiveMode,
                        strictHeadBump = if (competitiveMode) true else strictHeadBump,
                    ),
                    resetMatch,
                )
            }) {
                Text("保存")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        },
    )
}

@Composable
private fun SettingSwitchRow(
    label: String,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            fontSize = 14.sp,
            color = if (enabled) Color.Unspecified else Color.Gray,
            modifier = Modifier.weight(1f).padding(end = 8.dp),
        )
        Switch(checked = checked, onCheckedChange = onCheckedChange, enabled = enabled)
    }
}

@Composable
fun RyuukyokuDialog(
    players: List<PlayerState>,
    onDismiss: () -> Unit,
    onConfirm: (tenpaiIndices: Set<Int>, nagashiManganIndices: Set<Int>) -> Unit,
) {
    val tenpai = remember(players) {
        mutableStateListOf<Boolean>().apply { players.forEach { add(it.isRiichi) } }
    }
    val nagashi = remember { mutableStateListOf<Boolean>().apply { repeat(players.size) { add(false) } } }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("流局结算", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("勾选听牌玩家（若有流局满贯则勾选对应玩家，将按满贯自摸结算）：", fontSize = 13.sp)
                players.forEachIndexed { idx, p ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("${p.wind.label}家（${p.points}）", fontWeight = FontWeight.Medium)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = tenpai[idx], onCheckedChange = { tenpai[idx] = it })
                            Text("听牌", fontSize = 12.sp)
                            Checkbox(checked = nagashi[idx], onCheckedChange = { nagashi[idx] = it })
                            Text("流局满贯", fontSize = 12.sp)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                val tSet = tenpai.mapIndexedNotNull { i, b -> if (b) i else null }.toSet()
                val nSet = nagashi.mapIndexedNotNull { i, b -> if (b) i else null }.toSet()
                onConfirm(tSet, nSet)
            }) {
                Text("确认结算")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        },
    )
}

@Composable
fun GameOverDialog(
    state: GameState,
    onNewMatch: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sorted = state.players.sortedByDescending { it.points }
    val uma = if (state.mode == PlayerMode.FOUR_PLAYER) state.settings.uma4P else state.settings.uma3P
    val baseReturn = if (state.mode == PlayerMode.FOUR_PLAYER) 30000 else 40000

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("对局结束", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(state.gameOverReason, fontSize = 13.sp)
                HorizontalDivider()
                sorted.forEachIndexed { rank, p ->
                    val umaVal = uma.getOrElse(rank) { 0 }
                    val scorePt = (p.points - baseReturn + umaVal) / 1000.0
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("${rank + 1}位  ${p.wind.label}家", fontWeight = FontWeight.Bold)
                        Text("${p.points} (${if (scorePt >= 0) "+" else ""}${"%.1f".format(scorePt)})")
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = onNewMatch) { Text("开始新半庄") }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) { Text("返回查看") }
        },
    )
}

@Composable
fun DrawWindDialog(
    state: GameState,
    onDismiss: () -> Unit,
    onConfirmDealer: (Int) -> Unit,
) {
    val count = state.players.size
    var selectedDealer by remember { mutableIntStateOf(state.dealerIndex) }
    var isRolling by remember { mutableStateOf(false) }

    LaunchedEffect(isRolling) {
        if (isRolling) {
            repeat(8) {
                selectedDealer = (selectedDealer + 1 + Random.nextInt(count - 1).coerceAtLeast(1)) % count
                delay(70)
            }
            selectedDealer = Random.nextInt(count)
            isRolling = false
        }
    }

    val seatLabels = listOf("下方", "右方", "上方", "左方")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("开局抽风位", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "点击「随机抽风位」确定起家（东），也可直接点选任意方位手动指定：",
                    fontSize = 13.sp,
                    color = ParlorColors.TextSecondary,
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (i in 0 until count) {
                        val windIdx = (i - selectedDealer + count) % count
                        val wind = WindSeat.fromIndex(windIdx)
                        val isEast = wind == WindSeat.EAST
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (isEast) ParlorColors.EastRed.copy(alpha = 0.22f)
                                    else ParlorColors.SurfaceElevated
                                )
                                .border(
                                    width = if (isEast) 1.5.dp else 1.dp,
                                    color = if (isEast) ParlorColors.EastRed else ParlorColors.BorderSubtle,
                                    shape = RoundedCornerShape(10.dp),
                                )
                                .clickable(enabled = !isRolling) { selectedDealer = i }
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = seatLabels.getOrElse(i) { "座位${i + 1}" },
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp,
                            )
                            Text(
                                text = if (isEast) "${wind.label}家（起家）" else "${wind.label}家",
                                color = if (isEast) ParlorColors.AccentGold else ParlorColors.AmosCyan,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 14.sp,
                            )
                        }
                    }
                }
                OutlinedButton(
                    onClick = { if (!isRolling) isRolling = true },
                    enabled = !isRolling,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(if (isRolling) "抽取中..." else "随机抽风位")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirmDealer(selectedDealer) },
                enabled = !isRolling,
            ) {
                Text("确认风位")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        },
    )
}

@Composable
fun DiceRollDialog(
    state: GameState,
    onDismiss: (d1: Int, d2: Int) -> Unit,
) {
    var d1 by remember { mutableIntStateOf(Random.nextInt(1, 7)) }
    var d2 by remember { mutableIntStateOf(Random.nextInt(1, 7)) }
    var rollTrigger by remember { mutableIntStateOf(0) }
    var isRolling by remember { mutableStateOf(true) }

    LaunchedEffect(rollTrigger) {
        isRolling = true
        repeat(7) {
            d1 = Random.nextInt(1, 7)
            d2 = Random.nextInt(1, 7)
            delay(65)
        }
        d1 = Random.nextInt(1, 7)
        d2 = Random.nextInt(1, 7)
        isRolling = false
    }

    val sum = d1 + d2
    val count = state.players.size
    val openIdx = (state.dealerIndex + (sum - 1) % count) % count
    val openWind = state.players[openIdx].wind
    val seatLabels = listOf("下方", "右方", "上方", "左方")
    val openSeatLabel = seatLabels.getOrElse(openIdx) { "座位${openIdx + 1}" }

    AlertDialog(
        onDismissRequest = { if (!isRolling) onDismiss(d1, d2) },
        title = { Text("掷骰子 · 开门位", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    DiceFaceView(value = d1)
                    DiceFaceView(value = d2)
                }

                Text(
                    text = "$d1 + $d2 = $sum",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = ParlorColors.AccentGold,
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(ParlorColors.SurfaceElevated)
                        .border(1.dp, ParlorColors.AmosCyan.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "${openWind.label}家（$openSeatLabel）开门 · 右数第 $sum 幢",
                        color = ParlorColors.AmosCyan,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                    )
                }

                OutlinedButton(
                    onClick = { if (!isRolling) rollTrigger++ },
                    enabled = !isRolling,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(if (isRolling) "掷骰中..." else "再掷一次")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onDismiss(d1, d2) },
                enabled = !isRolling,
            ) {
                Text("确定")
            }
        },
    )
}

@Composable
private fun DiceFaceView(value: Int) {
    Box(
        modifier = Modifier
            .size(64.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFFFDFBF7))
            .border(2.dp, Color(0xFFD1D5DB), RoundedCornerShape(14.dp))
            .padding(8.dp),
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val w = size.width
            val h = size.height
            val c = Offset(w * 0.5f, h * 0.5f)
            val tl = Offset(w * 0.2f, h * 0.2f)
            val tr = Offset(w * 0.8f, h * 0.2f)
            val ml = Offset(w * 0.2f, h * 0.5f)
            val mr = Offset(w * 0.8f, h * 0.5f)
            val bl = Offset(w * 0.2f, h * 0.8f)
            val br = Offset(w * 0.8f, h * 0.8f)

            val pips = when (value) {
                1 -> listOf(c)
                2 -> listOf(tl, br)
                3 -> listOf(tl, c, br)
                4 -> listOf(tl, tr, bl, br)
                5 -> listOf(tl, tr, c, bl, br)
                else -> listOf(tl, tr, ml, mr, bl, br)
            }
            val pipColor = if (value == 1) Color(0xFFDC2626) else Color(0xFF1E293B)
            val radius = if (value == 1) w * 0.16f else w * 0.11f
            for (pt in pips) {
                drawCircle(color = pipColor, radius = radius, center = pt)
            }
        }
    }
}
