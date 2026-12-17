package sbs.sanka.riichinami.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import sbs.sanka.riichinami.game.WindSeat
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private data class Vec3(val x: Float, val y: Float, val z: Float)

private fun rotateVec(v: Vec3, rx: Float, ry: Float, rz: Float): Vec3 {
    // Rotate X
    val cx = cos(rx); val sx = sin(rx)
    val y1 = v.y * cx - v.z * sx
    val z1 = v.y * sx + v.z * cx
    // Rotate Y
    val cy = cos(ry); val sy = sin(ry)
    val x2 = v.x * cy + z1 * sy
    val z2 = -v.x * sy + z1 * cy
    // Rotate Z
    val cz = cos(rz); val sz = sin(rz)
    val x3 = x2 * cz - y1 * sz
    val y3 = x2 * sz + y1 * cz
    return Vec3(x3, y3, z2)
}

/**
 * Target (rx, ry) in radians so that the given face value (1..6) faces the camera (+Z).
 * Face mapping in local cube space:
 *  1: +Z (0, 0)
 *  6: -Z (PI, 0)
 *  2: +Y (-PI/2, 0)
 *  5: -Y (PI/2, 0)
 *  3: +X (0, -PI/2)
 *  4: -X (0, PI/2)
 */
internal fun targetRotationForFace(face: Int): Pair<Float, Float> {
    val p2 = (PI / 2.0).toFloat()
    val pi = PI.toFloat()
    return when (face) {
        1 -> 0f to 0f
        2 -> p2 to 0f
        3 -> 0f to -p2
        4 -> 0f to p2
        5 -> -p2 to 0f
        else -> pi to 0f
    }
}

private data class CubeFaceSpec(
    val value: Int,
    val corners: List<Vec3>,
    val normal: Vec3,
    val uAxis: Vec3,
    val vAxis: Vec3,
)

private val UNIT_CUBE_FACES = listOf(
    CubeFaceSpec(1, listOf(Vec3(-1f, -1f, 1f), Vec3(1f, -1f, 1f), Vec3(1f, 1f, 1f), Vec3(-1f, 1f, 1f)), Vec3(0f, 0f, 1f), Vec3(1f, 0f, 0f), Vec3(0f, 1f, 0f)),
    CubeFaceSpec(6, listOf(Vec3(1f, -1f, -1f), Vec3(-1f, -1f, -1f), Vec3(-1f, 1f, -1f), Vec3(1f, 1f, -1f)), Vec3(0f, 0f, -1f), Vec3(-1f, 0f, 0f), Vec3(0f, 1f, 0f)),
    CubeFaceSpec(2, listOf(Vec3(-1f, 1f, 1f), Vec3(1f, 1f, 1f), Vec3(1f, 1f, -1f), Vec3(-1f, 1f, -1f)), Vec3(0f, 1f, 0f), Vec3(1f, 0f, 0f), Vec3(0f, 0f, -1f)),
    CubeFaceSpec(5, listOf(Vec3(-1f, -1f, -1f), Vec3(1f, -1f, -1f), Vec3(1f, -1f, 1f), Vec3(-1f, -1f, 1f)), Vec3(0f, -1f, 0f), Vec3(1f, 0f, 0f), Vec3(0f, 0f, 1f)),
    CubeFaceSpec(3, listOf(Vec3(1f, -1f, 1f), Vec3(1f, -1f, -1f), Vec3(1f, 1f, -1f), Vec3(1f, 1f, 1f)), Vec3(1f, 0f, 0f), Vec3(0f, 0f, -1f), Vec3(0f, 1f, 0f)),
    CubeFaceSpec(4, listOf(Vec3(-1f, -1f, -1f), Vec3(-1f, -1f, 1f), Vec3(-1f, 1f, 1f), Vec3(-1f, 1f, -1f)), Vec3(-1f, 0f, 0f), Vec3(0f, 0f, 1f), Vec3(0f, 1f, 0f)),
)

private fun pipCoords(value: Int): List<Pair<Float, Float>> = when (value) {
    1 -> listOf(0f to 0f)
    2 -> listOf(-0.48f to -0.48f, 0.48f to 0.48f)
    3 -> listOf(-0.48f to -0.48f, 0f to 0f, 0.48f to 0.48f)
    4 -> listOf(-0.48f to -0.48f, 0.48f to -0.48f, -0.48f to 0.48f, 0.48f to 0.48f)
    5 -> listOf(-0.48f to -0.48f, 0.48f to -0.48f, 0f to 0f, -0.48f to 0.48f, 0.48f to 0.48f)
    else -> listOf(-0.48f to -0.5f, 0.48f to -0.5f, -0.48f to 0f, 0.48f to 0f, -0.48f to 0.5f, 0.48f to 0.5f)
}

@Composable
fun Dice3DCube(
    rx: Float,
    ry: Float,
    rz: Float,
    sizeDp: Dp = 44.dp,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier.size(sizeDp)) {
        val half = size.minDimension * 0.34f
        val cx = size.width / 2f
        val cy = size.height / 2f
        val camDist = 5.2f

        fun project(v: Vec3): Offset {
            val factor = camDist / (camDist - v.z * 0.45f)
            return Offset(cx + v.x * half * factor, cy + v.y * half * factor)
        }

        // Light from top-left-front
        val lightDir = Vec3(-0.35f, -0.45f, 0.82f)

        val visibleFaces = UNIT_CUBE_FACES.mapNotNull { face ->
            val rotN = rotateVec(face.normal, rx, ry, rz)
            if (rotN.z <= 0.02f) return@mapNotNull null
            val rotCorners = face.corners.map { rotateVec(it, rx, ry, rz) }
            val avgZ = rotCorners.map { it.z }.average().toFloat()
            Triple(face, rotCorners, avgZ to rotN)
        }.sortedBy { it.third.first }

        for ((face, rotCorners, meta) in visibleFaces) {
            val rotN = meta.second
            val pts = rotCorners.map { project(it) }
            // 带圆角的 3D 骰子面（对每个顶点按 22% 比例做二次贝塞尔圆角，避免正六边形锐角）
            val rFrac = 0.22f
            fun lerpPt(a: Offset, b: Offset, f: Float) = Offset(
                a.x + (b.x - a.x) * f,
                a.y + (b.y - a.y) * f,
            )
            val path = Path().apply {
                for (i in 0 until 4) {
                    val prev = pts[(i + 3) % 4]
                    val curr = pts[i]
                    val next = pts[(i + 1) % 4]
                    val pIn = lerpPt(curr, prev, rFrac)
                    val pOut = lerpPt(curr, next, rFrac)
                    if (i == 0) moveTo(pIn.x, pIn.y) else lineTo(pIn.x, pIn.y)
                    quadraticTo(curr.x, curr.y, pOut.x, pOut.y)
                }
                close()
            }
            val dot = (rotN.x * lightDir.x + rotN.y * lightDir.y + rotN.z * lightDir.z).coerceIn(0f, 1f)
            val shade = (0.78f + 0.22f * dot).coerceIn(0.74f, 1f)
            val faceColor = Color(
                red = (0.98f * shade),
                green = (0.97f * shade),
                blue = (0.94f * shade),
            )
            // 先绘制圆角立体外框厚度，再填充面，形成圆润骰子轮廓
            drawPath(
                path = path,
                color = Color(0xFFD6D3C9),
                style = Stroke(width = half * 0.26f, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
            drawPath(path = path, color = faceColor)
            drawPath(
                path = path,
                color = Color(0xFFCBD5E1),
                style = Stroke(width = 1.4f, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )

            // Draw 3D-projected pips on this face
            val rotU = rotateVec(face.uAxis, rx, ry, rz)
            val rotV = rotateVec(face.vAxis, rx, ry, rz)
            val pipColor = if (face.value == 1) Color(0xFFDC2626) else Color(0xFF0F172A)
            val pipBaseR = if (face.value == 1) half * 0.26f else half * 0.145f
            val foreshorten = rotN.z.coerceIn(0.35f, 1f)
            for ((u, v) in pipCoords(face.value)) {
                val p3 = Vec3(
                    x = rotN.x + rotU.x * u + rotV.x * v,
                    y = rotN.y + rotU.y * u + rotV.y * v,
                    z = rotN.z + rotU.z * u + rotV.z * v,
                )
                val p2 = project(p3)
                drawCircle(
                    color = pipColor,
                    radius = pipBaseR * (0.75f + 0.25f * foreshorten),
                    center = p2,
                )
            }
        }
    }
}

/**
 * 3D 骰子直接在风盘中央投掷落盘的动画层（非弹窗）
 */
@Composable
fun CompassDiceTossOverlay(
    d1: Int,
    d2: Int,
    rollTrigger: Int,
    isRolling: Boolean,
    onRollFinished: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val progress = remember { Animatable(1f) }
    val (targetRx1, targetRy1) = remember(d1) { targetRotationForFace(d1) }
    val (targetRx2, targetRy2) = remember(d2) { targetRotationForFace(d2) }

    LaunchedEffect(rollTrigger) {
        if (rollTrigger > 0) {
            progress.snapTo(0f)
            progress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 1050, easing = LinearOutSlowInEasing),
            )
            onRollFinished()
        }
    }

    val t = progress.value
    val twoPi = (2.0 * PI).toFloat()
    // Tumble from diagonal dice tray into center cross with bounce arc
    val rx1 = targetRx1 + (1f - t) * twoPi * 2.5f
    val ry1 = targetRy1 + (1f - t) * twoPi * 2.0f
    val rz1 = (1f - t) * twoPi * 1.5f

    val rx2 = targetRx2 + (1f - t) * twoPi * 3.0f
    val ry2 = targetRy2 - (1f - t) * twoPi * 2.2f
    val rz2 = -(1f - t) * twoPi * 1.8f

    val bounce = abs(sin(t * PI * 3.0)).toFloat() * (1f - t)
    val scale = 1f + bounce * 0.42f
    val spreadX = (1f - t) * 48f

    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center,
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .offset(y = (-bounce * 26f).dp)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                },
        ) {
            Dice3DCube(
                rx = rx1,
                ry = ry1,
                rz = rz1,
                sizeDp = 46.dp,
                modifier = Modifier.offset(x = (-spreadX).dp),
            )
            Dice3DCube(
                rx = rx2,
                ry = ry2,
                rz = rz2,
                sizeDp = 46.dp,
                modifier = Modifier.offset(x = spreadX.dp),
            )
        }
    }
}

/**
 * 风盘上方直接进行的「东南西北四张麻将牌混洗 & 点开抽风位」交互层（非弹窗）
 */
@Composable
fun WindDrawBoardOverlay(
    playerCount: Int,
    onCancel: () -> Unit,
    onConfirmDealer: (Int) -> Unit,
    onShuffleStart: () -> Unit = {},
    onTileFlip: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val seatWinds = remember(playerCount) {
        mutableStateListOf<WindSeat>().apply {
            val pool = WindSeat.entries.take(playerCount).shuffled()
            addAll(pool)
        }
    }
    val revealed = remember(playerCount) {
        mutableStateListOf<Boolean>().apply { repeat(playerCount) { add(false) } }
    }
    var isShuffling by remember { mutableStateOf(true) }
    var shuffleRound by remember { mutableIntStateOf(0) }
    var shuffleStep by remember { mutableIntStateOf(0) }

    LaunchedEffect(shuffleRound) {
        isShuffling = true
        onShuffleStart()
        for (i in 0 until playerCount) revealed[i] = false
        for (step in 1..6) {
            shuffleStep = step
            delay(130)
        }
        val pool = WindSeat.entries.take(playerCount).shuffled()
        for (i in 0 until playerCount) seatWinds[i] = pool[i]
        shuffleStep = 0
        isShuffling = false
    }

    val allRevealed = revealed.all { it }
    val eastSeatIdx = seatWinds.indexOf(WindSeat.EAST)
    val eastRevealed = eastSeatIdx >= 0 && revealed[eastSeatIdx]
    val seatLabels = listOf("下方", "右方", "上方", "左方")

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(28.dp))
            .background(Color(0xD9051324))
            .padding(12.dp),
    ) {
        val w = maxWidth
        val h = maxHeight

        // 顶部提示条
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = when {
                    isShuffling -> "东南西北麻将牌混洗中..."
                    eastRevealed -> "已抽中「东」家（${seatLabels.getOrElse(eastSeatIdx) { "" }}）为起家！"
                    else -> "请各位玩家点开面前的麻将牌"
                },
                color = if (eastRevealed) ParlorColors.AccentGold else ParlorColors.AmosCyan,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 13.sp,
            )
        }

        // 4个（或3个）方位的麻将牌（混洗时向中心聚拢并旋转交换）
        val targetOffsets = listOf(
            0.dp to (h * 0.24f),     // 下方
            (w * 0.26f) to 0.dp,     // 右方
            0.dp to (-h * 0.24f),    // 上方
            (-w * 0.26f) to 0.dp,    // 左方
        )

        for (i in 0 until playerCount) {
            val angleOffset = if (isShuffling) {
                val a = (shuffleStep * 70 + i * (360 / playerCount)) * PI / 180.0
                (cos(a) * 34).toFloat().dp to (sin(a) * 34).toFloat().dp
            } else {
                targetOffsets[i]
            }
            val animX by animateDpAsState(
                targetValue = angleOffset.first,
                animationSpec = spring(dampingRatio = 0.7f, stiffness = 260f),
                label = "tileX_$i",
            )
            val animY by animateDpAsState(
                targetValue = angleOffset.second,
                animationSpec = spring(dampingRatio = 0.7f, stiffness = 260f),
                label = "tileY_$i",
            )
            val flipDeg by animateFloatAsState(
                targetValue = if (revealed[i]) 0f else 180f,
                animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
                label = "tileFlip_$i",
            )

            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .offset(x = animX, y = animY)
                    .graphicsLayer {
                        rotationY = flipDeg
                        cameraDistance = 12f * density
                    }
                    .clickable(enabled = !isShuffling && !revealed[i]) {
                        revealed[i] = true
                        onTileFlip()
                    },
                contentAlignment = Alignment.Center,
            ) {
                if (flipDeg <= 90f) {
                    // 正面：真实东/南/西/北麻将牌
                    val wind = seatWinds[i]
                    val isEast = wind == WindSeat.EAST
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            modifier = Modifier
                                .width(44.dp)
                                .height(62.dp)
                                .shadow(6.dp, RoundedCornerShape(7.dp))
                                .clip(RoundedCornerShape(7.dp))
                                .background(if (isEast) ParlorColors.EastRed else Color(0xFFC88A3B))
                                .padding(bottom = 4.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color(0xFFF5F6F7))
                                .then(
                                    if (isEast) Modifier.border(2.dp, ParlorColors.AccentGold, RoundedCornerShape(6.dp))
                                    else Modifier
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Image(
                                painter = painterResource(id = tileDrawableRes(wind.tileId, false)),
                                contentDescription = wind.label,
                                contentScale = ContentScale.FillBounds,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                        if (isEast) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "起家",
                                color = ParlorColors.AccentGold,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                            )
                        }
                    }
                } else {
                    // 背面：日麻竹青牌背（翻转180度使文字不镜像）
                    Box(
                        modifier = Modifier
                            .graphicsLayer { rotationY = 180f }
                            .width(44.dp)
                            .height(62.dp)
                            .shadow(6.dp, RoundedCornerShape(7.dp))
                            .clip(RoundedCornerShape(7.dp))
                            .background(Color(0xFFF5F6F7))
                            .padding(bottom = 4.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color(0xFF0E6B4E))
                            .border(1.5.dp, Color(0xFF34D399), RoundedCornerShape(6.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "点开",
                            color = Color(0xFFD1FAE5),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }

        // 底部操作按钮
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedButton(
                onClick = onCancel,
                modifier = Modifier.weight(1f),
            ) {
                Text("取消", fontSize = 12.sp)
            }
            OutlinedButton(
                onClick = { if (!isShuffling) shuffleRound++ },
                enabled = !isShuffling,
                modifier = Modifier.weight(1f),
            ) {
                Text("重新洗牌", fontSize = 12.sp)
            }
            Button(
                onClick = {
                    if (!allRevealed) {
                        for (i in 0 until playerCount) revealed[i] = true
                        onTileFlip()
                    } else if (eastSeatIdx >= 0) {
                        onConfirmDealer(eastSeatIdx)
                    }
                },
                enabled = !isShuffling,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (allRevealed) ParlorColors.AccentGold else ParlorColors.AmosCyan,
                    contentColor = ParlorColors.BgAbyss,
                ),
                modifier = Modifier.weight(1.2f),
            ) {
                Text(
                    text = if (allRevealed) "确认风位" else "全部翻开",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
            }
        }
    }
}

/**
 * 玩家胡牌面板重砸风盘后产生的闪电迸发、风盘裂开深缝与碎片飞溅特效
 */
@Composable
fun CompassSlamCrackOverlay(
    seatIndex: Int,
    impactProgress: Float,
    modifier: Modifier = Modifier,
) {
    if (impactProgress <= 0f) return
    val grow = (impactProgress / 0.18f).coerceIn(0f, 1f)
    val flashAlpha = (1f - (impactProgress / 0.18f)).coerceIn(0f, 1f)
    val ringAlpha = (1f - (impactProgress / 0.75f)).coerceIn(0f, 1f)
    val lightningAlpha = (1f - (impactProgress / 0.85f)).coerceIn(0f, 1f)
    // 帧抖动种子，让闪电产生真实高频噼啪闪烁感
    val flickerStep = (impactProgress * 22f).toInt()

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val origin = when (seatIndex) {
            0 -> Offset(w * 0.50f, h * 0.76f)
            1 -> Offset(w * 0.76f, h * 0.50f)
            2 -> Offset(w * 0.50f, h * 0.24f)
            else -> Offset(w * 0.24f, h * 0.50f)
        }
        val baseAngle = when (seatIndex) {
            0 -> -90.0
            1 -> 180.0
            2 -> 90.0
            else -> 0.0
        }

        // 1. 瞬时强闪光冲击（白青色电弧闪光）
        if (flashAlpha > 0.01f) {
            drawCircle(
                color = Color.White.copy(alpha = flashAlpha * 0.55f),
                radius = w * 0.48f * (0.3f + 0.7f * (1f - flashAlpha)),
                center = origin,
            )
            drawCircle(
                color = Color(0xFF38BDF8).copy(alpha = flashAlpha * 0.45f),
                radius = w * 0.65f,
                center = origin,
            )
        }

        // 2. 双重冲击波光环
        if (ringAlpha > 0.01f) {
            drawCircle(
                color = Color(0xFF38BDF8).copy(alpha = ringAlpha * 0.85f),
                radius = w * 0.80f * impactProgress,
                center = origin,
                style = Stroke(width = (14f * ringAlpha).coerceAtLeast(2f)),
            )
            drawCircle(
                color = Color(0xFFFBBF24).copy(alpha = ringAlpha * 0.75f),
                radius = w * 0.52f * impactProgress,
                center = origin,
                style = Stroke(width = (8f * ringAlpha).coerceAtLeast(1.5f)),
            )
        }

        // 3. 风盘真正裂开的深渊裂隙（带厚度断面与宽锯齿裂缝）
        val fissureAngles = listOf(-62.0, -34.0, -8.0, 18.0, 44.0, 68.0, 138.0, -138.0)
        val crackRng = Random(seatIndex * 131 + 7)
        for ((idx, degOff) in fissureAngles.withIndex()) {
            val rad = (baseAngle + degOff) * PI / 180.0
            val maxLen = if (idx < 6) w * (0.44f + (idx % 3) * 0.14f) else w * 0.24f
            val curLen = maxLen * grow
            val segments = 7
            val pts = mutableListOf(origin)
            var prev = origin
            for (s in 1..segments) {
                val jitterAngle = rad + crackRng.nextDouble(-0.26, 0.26)
                val stepDist = curLen / segments
                val next = Offset(
                    prev.x + (cos(jitterAngle) * stepDist).toFloat(),
                    prev.y + (sin(jitterAngle) * stepDist).toFloat(),
                )
                pts.add(next)
                prev = next
            }

            // 构造从宽到窄的多边形裂缝（模拟风盘物理裂开）
            val leftEdge = mutableListOf<Offset>()
            val rightEdge = mutableListOf<Offset>()
            for (i in pts.indices) {
                val t = i.toFloat() / (pts.size - 1).coerceAtLeast(1)
                val halfW = (1f - t * 0.85f) * (if (idx < 6) 11f else 7f) * grow
                val dir = if (i < pts.lastIndex) {
                    Offset(pts[i + 1].x - pts[i].x, pts[i + 1].y - pts[i].y)
                } else {
                    Offset(pts[i].x - pts[i - 1].x, pts[i].y - pts[i - 1].y)
                }
                val len = kotlin.math.hypot(dir.x.toDouble(), dir.y.toDouble()).toFloat().coerceAtLeast(1f)
                val nx = -dir.y / len
                val ny = dir.x / len
                leftEdge.add(Offset(pts[i].x + nx * halfW, pts[i].y + ny * halfW))
                rightEdge.add(Offset(pts[i].x - nx * halfW, pts[i].y - ny * halfW))
            }
            val chasmPath = Path().apply {
                moveTo(leftEdge.first().x, leftEdge.first().y)
                for (i in 1 until leftEdge.size) lineTo(leftEdge[i].x, leftEdge[i].y)
                for (i in rightEdge.indices.reversed()) lineTo(rightEdge[i].x, rightEdge[i].y)
                close()
            }
            // 断面亮边（风盘材质厚度反光）
            drawPath(
                path = chasmPath,
                color = Color(0xFFBAE6FD).copy(alpha = 0.85f),
                style = Stroke(width = 3.2f, join = StrokeJoin.Round),
            )
            // 裂开黑洞核心
            drawPath(
                path = chasmPath,
                color = Color(0xFF020617).copy(alpha = 0.96f),
            )
        }

        // 4. 炸裂飞溅的蓝/深蓝风盘碎片
        val shardRng = Random(seatIndex * 211 + 31)
        for (i in 0 until 14) {
            val ang = (baseAngle + shardRng.nextDouble(-115.0, 115.0)) * PI / 180.0
            val dist = w * shardRng.nextFloat() * 0.45f * impactProgress + 16f
            val sx = origin.x + (cos(ang) * dist).toFloat()
            val sy = origin.y + (sin(ang) * dist).toFloat() - (1f - impactProgress) * 18f
            val sz = (7f + shardRng.nextFloat() * 9f) * (1f - impactProgress * 0.5f)
            val rot = ang + impactProgress * shardRng.nextDouble(2.0, 6.0)
            val shardPath = Path().apply {
                moveTo(sx + (cos(rot) * sz).toFloat(), sy + (sin(rot) * sz).toFloat())
                lineTo(sx + (cos(rot + 2.1) * sz * 0.85f).toFloat(), sy + (sin(rot + 2.1) * sz * 0.85f).toFloat())
                lineTo(sx + (cos(rot + 4.3) * sz * 0.75f).toFloat(), sy + (sin(rot + 4.3) * sz * 0.75f).toFloat())
                close()
            }
            val shardColor = if (i % 3 == 0) Color(0xFF0B2545) else Color(0xFF6CD3FA)
            drawPath(path = shardPath, color = shardColor.copy(alpha = (1f - impactProgress * 0.7f).coerceIn(0f, 1f)))
            drawPath(
                path = shardPath,
                color = Color.White.copy(alpha = (0.7f * (1f - impactProgress)).coerceIn(0f, 1f)),
                style = Stroke(width = 1.2f),
            )
        }

        // 5. 高压电弧闪电（带分叉、外层电青光晕 + 炽白核心，逐帧闪烁）
        if (lightningAlpha > 0.02f) {
            val boltRng = Random(seatIndex * 313 + flickerStep * 17)
            val boltCount = 7
            for (b in 0 until boltCount) {
                val bAng = (baseAngle + (-75.0 + b * 25.0) + boltRng.nextDouble(-10.0, 10.0)) * PI / 180.0
                val boltLen = w * (0.42f + boltRng.nextFloat() * 0.28f) * grow
                val steps = 8
                val boltPath = Path().apply {
                    moveTo(origin.x, origin.y)
                    var cur = origin
                    for (s in 1..steps) {
                        val jag = bAng + boltRng.nextDouble(-0.55, 0.55)
                        val stepD = boltLen / steps
                        val nx = cur.x + (cos(jag) * stepD).toFloat()
                        val ny = cur.y + (sin(jag) * stepD).toFloat()
                        lineTo(nx, ny)
                        // 闪电分叉
                        if (s in 2..5 && boltRng.nextFloat() < 0.55f) {
                            val branchAng = jag + if (boltRng.nextBoolean()) 0.65 else -0.65
                            val bx1 = nx + (cos(branchAng) * stepD * 1.4f).toFloat()
                            val by1 = ny + (sin(branchAng) * stepD * 1.4f).toFloat()
                            val bx2 = bx1 + (cos(branchAng + boltRng.nextDouble(-0.4, 0.4)) * stepD * 1.2f).toFloat()
                            val by2 = by1 + (sin(branchAng + boltRng.nextDouble(-0.4, 0.4)) * stepD * 1.2f).toFloat()
                            lineTo(bx1, by1)
                            lineTo(bx2, by2)
                            moveTo(nx, ny)
                        }
                        cur = Offset(nx, ny)
                    }
                }
                // 外层闪电电晕
                drawPath(
                    path = boltPath,
                    color = Color(0xFF38BDF8).copy(alpha = lightningAlpha * 0.65f),
                    style = Stroke(width = 11f, cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
                // 中层亮蓝/金电弧
                drawPath(
                    path = boltPath,
                    color = if (b % 2 == 0) Color(0xFF7DD3FC).copy(alpha = lightningAlpha * 0.9f)
                    else Color(0xFFFDE047).copy(alpha = lightningAlpha * 0.85f),
                    style = Stroke(width = 5f, cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
                // 炽白闪电核心
                drawPath(
                    path = boltPath,
                    color = Color.White.copy(alpha = lightningAlpha),
                    style = Stroke(width = 2.2f, cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
            }
        }
    }
}
