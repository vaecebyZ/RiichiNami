package sbs.sanka.riichinami.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import sbs.sanka.riichinami.vision.Yolo26Detector
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit
import kotlin.math.max
import kotlin.math.roundToInt

private const val ROI_LEFT_FRAC = 0.04f
private const val ROI_RIGHT_FRAC = 0.79f
private const val ROI_TOP_FRAC = 0.17f
private const val ROI_BOTTOM_FRAC = 0.85f

@Composable
fun CameraCaptureScreen(
    winnerLabel: String,
    getDetector: suspend () -> Yolo26Detector,
    onCancel: () -> Unit,
    onTilesRecognized: (List<Int>, Set<Int>, Bitmap?) -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var isProcessing by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var previewW by remember { mutableIntStateOf(0) }
    var previewH by remember { mutableIntStateOf(0) }

    var cameraRef by remember { mutableStateOf<Camera?>(null) }
    var previewViewRef by remember { mutableStateOf<PreviewView?>(null) }
    var torchEnabled by remember { mutableStateOf(false) }
    var zoomRatio by remember { mutableFloatStateOf(1.0f) }
    var focusTapOffset by remember { mutableStateOf<Offset?>(null) }

    val focusScale by animateFloatAsState(
        targetValue = if (focusTapOffset != null) 1.0f else 1.35f,
        label = "focusReticle",
    )

    LaunchedEffect(focusTapOffset) {
        if (focusTapOffset != null) {
            delay(1100)
            focusTapOffset = null
        }
    }

    val imageCapture = remember {
        ImageCapture.Builder()
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
            .build()
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasCameraPermission = granted
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    fun runInference(targetBitmap: Bitmap) {
        isProcessing = true
        errorMsg = null
        scope.launch {
            try {
                val out = withContext(Dispatchers.Default) {
                    val detector = getDetector()
                    detector.detectWithPreview(targetBitmap)
                }
                isProcessing = false
                val redIndices = out.tiles.mapIndexedNotNull { i, t -> if (t.isRedFive) i else null }.toSet()
                onTilesRecognized(out.tiles.map { it.tileId }, redIndices, out.annotatedPreview)
            } catch (e: Exception) {
                isProcessing = false
                errorMsg = "识别失败：${e.message ?: "未知错误"}"
            }
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri: Uri? ->
        if (uri != null) {
            val bmp = decodeBitmapFromUri(context, uri)
            if (bmp != null) {
                runInference(bmp)
            } else {
                errorMsg = "无法读取所选图片"
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ParlorColors.BgAbyss)
            .onSizeChanged {
                previewW = it.width
                previewH = it.height
            },
    ) {
        if (hasCameraPermission) {
            AndroidView(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectTapGestures { offset ->
                            val pv = previewViewRef ?: return@detectTapGestures
                            val cam = cameraRef ?: return@detectTapGestures
                            focusTapOffset = offset
                            val factory = pv.meteringPointFactory
                            val pt = factory.createPoint(offset.x, offset.y)
                            val action = FocusMeteringAction.Builder(
                                pt,
                                FocusMeteringAction.FLAG_AF or FocusMeteringAction.FLAG_AE,
                            ).setAutoCancelDuration(3, TimeUnit.SECONDS).build()
                            cam.cameraControl.startFocusAndMetering(action)
                        }
                    },
                factory = { ctx ->
                    val previewView = PreviewView(ctx).apply {
                        scaleType = PreviewView.ScaleType.FILL_CENTER
                    }
                    previewViewRef = previewView
                    val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                    cameraProviderFuture.addListener({
                        val cameraProvider = cameraProviderFuture.get()
                        val preview = Preview.Builder().build().also {
                            it.surfaceProvider = previewView.surfaceProvider
                        }
                        try {
                            cameraProvider.unbindAll()
                            val cam = cameraProvider.bindToLifecycle(
                                lifecycleOwner,
                                CameraSelector.DEFAULT_BACK_CAMERA,
                                preview,
                                imageCapture,
                            )
                            cameraRef = cam
                        } catch (e: Exception) {
                            errorMsg = "相机启动失败：${e.message}"
                        }
                    }, ContextCompat.getMainExecutor(ctx))
                    previewView
                },
                update = { view ->
                    view.display?.let { display ->
                        imageCapture.targetRotation = display.rotation
                    }
                },
            )

            // 宽屏横屏扫描取景框 + 排牌水平参考线
            ScannerViewfinderOverlay(modifier = Modifier.fillMaxSize())

            // 点击对焦金色准星动画
            focusTapOffset?.let { pos ->
                val ringPx = with(density) { 58.dp.toPx() }
                Box(
                    modifier = Modifier
                        .offset {
                            IntOffset(
                                (pos.x - ringPx / 2f).roundToInt(),
                                (pos.y - ringPx / 2f).roundToInt(),
                            )
                        }
                        .size(58.dp)
                        .scale(focusScale)
                        .border(2.dp, ParlorColors.AccentGold, CircleShape),
                )
            }

            // 顶部左区提示条 + 闪光灯开关
            Row(
                modifier = Modifier
                    .fillMaxWidth(0.81f)
                    .padding(top = 10.dp, start = 58.dp, end = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(ParlorColors.SurfaceNavy.copy(alpha = 0.88f))
                        .border(1.dp, ParlorColors.AmosCyan.copy(alpha = 0.45f), RoundedCornerShape(20.dp))
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                ) {
                    Text(
                        text = "${winnerLabel}和牌 · 对齐虚线拍入【手牌+副露】（轻触画面对焦）",
                        color = ParlorColors.TextPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }

                IconButton(
                    onClick = {
                        val next = !torchEnabled
                        torchEnabled = next
                        cameraRef?.cameraControl?.enableTorch(next)
                    },
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(
                            if (torchEnabled) ParlorColors.AccentGold.copy(alpha = 0.9f)
                            else ParlorColors.BgAbyss.copy(alpha = 0.72f)
                        ),
                ) {
                    Icon(
                        imageVector = if (torchEnabled) Icons.Default.FlashOn else Icons.Default.FlashOff,
                        contentDescription = "补光灯",
                        tint = if (torchEnabled) ParlorColors.BgAbyss else Color.White,
                        modifier = Modifier.size(19.dp),
                    )
                }
            }

            // 底部变焦快捷胶囊（1.0x / 1.5x / 2.0x，避免贴太近产生手机阴影）
            Row(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth(0.79f)
                    .padding(bottom = 10.dp, start = 24.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(ParlorColors.BgAbyss.copy(alpha = 0.76f))
                        .border(1.dp, ParlorColors.BorderSubtle, RoundedCornerShape(20.dp))
                        .padding(horizontal = 6.dp, vertical = 3.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    listOf(1.0f, 1.5f, 2.0f).forEach { z ->
                        val active = zoomRatio == z
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (active) ParlorColors.AmosCyan else Color.Transparent)
                                .clickable {
                                    zoomRatio = z
                                    cameraRef?.cameraControl?.setZoomRatio(z)
                                }
                                .padding(horizontal = 12.dp, vertical = 4.dp),
                        ) {
                            Text(
                                text = "${z}×",
                                color = if (active) ParlorColors.BgAbyss else ParlorColors.TextPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text("需要相机权限以拍摄识别手牌", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(14.dp))
                Button(
                    onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                    colors = ButtonDefaults.buttonColors(containerColor = ParlorColors.AmosCyan, contentColor = ParlorColors.BgAbyss),
                ) {
                    Text("授予相机权限", fontWeight = FontWeight.Bold)
                }
            }
        }

        // 左上角返回按钮
        IconButton(
            onClick = {
                if (torchEnabled) cameraRef?.cameraControl?.enableTorch(false)
                onCancel()
            },
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(10.dp)
                .size(40.dp)
                .clip(CircleShape)
                .background(ParlorColors.BgAbyss.copy(alpha = 0.72f)),
        ) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回", tint = Color.White)
        }

        if (errorMsg != null) {
            Text(
                text = errorMsg!!,
                color = Color(0xFFFCA5A5),
                fontSize = 13.sp,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 24.dp, bottom = 52.dp, end = 132.dp)
                    .background(ParlorColors.SurfaceNavy.copy(alpha = 0.92f), RoundedCornerShape(10.dp))
                    .border(1.dp, ParlorColors.EastRed.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 14.dp, vertical = 8.dp),
            )
        }

        // 右侧竖排操作坞
        Column(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .fillMaxHeight()
                .width(116.dp)
                .background(ParlorColors.BgAbyss.copy(alpha = 0.86f))
                .padding(horizontal = 12.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.SpaceEvenly,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            CameraDockActionButton(
                icon = Icons.Default.PhotoLibrary,
                label = "相册",
                enabled = !isProcessing,
                onClick = {
                    photoPickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                },
            )

            // 双环金属快门按钮
            Box(
                modifier = Modifier
                    .size(76.dp)
                    .clip(CircleShape)
                    .border(3.dp, ParlorColors.AmosCyan, CircleShape)
                    .padding(6.dp)
                    .clip(CircleShape)
                    .background(if (hasCameraPermission && !isProcessing) ParlorColors.AmosCyan else Color.Gray)
                    .clickable(enabled = hasCameraPermission && !isProcessing) {
                        isProcessing = true
                        errorMsg = null
                        previewViewRef?.display?.rotation?.let { rot ->
                            imageCapture.targetRotation = rot
                        }
                        imageCapture.takePicture(
                            ContextCompat.getMainExecutor(context),
                            object : ImageCapture.OnImageCapturedCallback() {
                                override fun onCaptureSuccess(image: ImageProxy) {
                                    val fullBmp = imageProxyToUprightBitmap(image)
                                    image.close()
                                    if (torchEnabled) {
                                        torchEnabled = false
                                        cameraRef?.cameraControl?.enableTorch(false)
                                    }
                                    if (fullBmp != null) {
                                        val roiBmp = cropBitmapToViewfinderRoi(fullBmp, previewW, previewH)
                                        if (roiBmp !== fullBmp) fullBmp.recycle()
                                        runInference(roiBmp)
                                    } else {
                                        isProcessing = false
                                        errorMsg = "无法解码相机画面"
                                    }
                                }

                                override fun onError(exception: ImageCaptureException) {
                                    isProcessing = false
                                    errorMsg = "拍照失败：${exception.message}"
                                }
                            },
                        )
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Default.CameraAlt,
                    contentDescription = "拍照识别",
                    tint = ParlorColors.BgAbyss,
                    modifier = Modifier.size(30.dp),
                )
            }

            CameraDockActionButton(
                icon = Icons.Default.Edit,
                label = "手动",
                enabled = !isProcessing,
                onClick = {
                    if (torchEnabled) cameraRef?.cameraControl?.enableTorch(false)
                    onTilesRecognized(emptyList(), emptySet(), null)
                },
            )
        }

        if (isProcessing) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ParlorColors.BgAbyss.copy(alpha = 0.72f)),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    modifier = Modifier
                        .clip(RoundedCornerShape(18.dp))
                        .background(ParlorColors.SurfaceNavy)
                        .border(1.dp, ParlorColors.BorderSubtle, RoundedCornerShape(18.dp))
                        .padding(horizontal = 28.dp, vertical = 22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    CircularProgressIndicator(color = ParlorColors.AmosCyan)
                    Spacer(modifier = Modifier.height(14.dp))
                    Text("正在高精度识别牌面与赤宝牌...", color = ParlorColors.TextPrimary, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun ScannerViewfinderOverlay(modifier: Modifier = Modifier) {
    val dashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(18f, 14f), 0f) }
    Canvas(
        modifier = modifier.graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen),
    ) {
        val w = size.width
        val h = size.height
        val left = w * ROI_LEFT_FRAC
        val right = w * ROI_RIGHT_FRAC
        val top = h * ROI_TOP_FRAC
        val bottom = h * ROI_BOTTOM_FRAC
        val rectW = right - left
        val rectH = bottom - top

        drawRect(color = Color(0x9E07111E))

        drawRoundRect(
            color = Color.Transparent,
            topLeft = Offset(left, top),
            size = Size(rectW, rectH),
            cornerRadius = CornerRadius(30f, 30f),
            blendMode = BlendMode.Clear,
        )

        drawRoundRect(
            color = ParlorColors.AmosCyan.copy(alpha = 0.45f),
            topLeft = Offset(left, top),
            size = Size(rectW, rectH),
            cornerRadius = CornerRadius(30f, 30f),
            style = Stroke(width = 3f),
        )

        // 水平虚线辅助对齐麻将牌行
        val midY = top + rectH * 0.5f
        drawLine(
            color = Color.White.copy(alpha = 0.24f),
            start = Offset(left + 28f, midY),
            end = Offset(right - 28f, midY),
            strokeWidth = 2f,
            pathEffect = dashEffect,
        )

        val corner = 40f
        val stroke = 7f
        val c = ParlorColors.AccentGold
        drawLine(c, Offset(left, top + corner), Offset(left, top), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(c, Offset(left, top), Offset(left + corner, top), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(c, Offset(right - corner, top), Offset(right, top), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(c, Offset(right, top), Offset(right, top + corner), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(c, Offset(left, bottom - corner), Offset(left, bottom), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(c, Offset(left, bottom), Offset(left + corner, bottom), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(c, Offset(right - corner, bottom), Offset(right, bottom), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(c, Offset(right, bottom - corner), Offset(right, bottom), strokeWidth = stroke, cap = StrokeCap.Round)
    }
}

@Composable
private fun CameraDockActionButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(ParlorColors.SurfaceNavy)
            .border(1.dp, ParlorColors.BorderSubtle, RoundedCornerShape(14.dp))
            .clickable(enabled = enabled) { onClick() }
            .padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, contentDescription = null, tint = ParlorColors.AmosCyan, modifier = Modifier.size(20.dp))
        Spacer(modifier = Modifier.height(4.dp))
        Text(label, color = ParlorColors.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    }
}

/**
 * Map the PreviewView (FILL_CENTER) viewfinder rectangle back to the upright captured Bitmap,
 * expanding by a safety margin so edge tiles touching the frame are never clipped.
 */
private fun cropBitmapToViewfinderRoi(bmp: Bitmap, viewW: Int, viewH: Int): Bitmap {
    if (viewW <= 0 || viewH <= 0 || bmp.width < 100 || bmp.height < 100) return bmp
    if ((viewW > viewH) != (bmp.width > bmp.height)) return bmp
    val bw = bmp.width.toFloat()
    val bh = bmp.height.toFloat()
    val vw = viewW.toFloat()
    val vh = viewH.toFloat()

    val scale = max(vw / bw, vh / bh)
    val offsetX = (bw * scale - vw) / 2f
    val offsetY = (bh * scale - vh) / 2f

    var bx1 = (vw * ROI_LEFT_FRAC + offsetX) / scale
    var bx2 = (vw * ROI_RIGHT_FRAC + offsetX) / scale
    var by1 = (vh * ROI_TOP_FRAC + offsetY) / scale
    var by2 = (vh * ROI_BOTTOM_FRAC + offsetY) / scale

    val padX = (bx2 - bx1) * 0.08f
    val padY = (by2 - by1) * 0.14f
    bx1 = (bx1 - padX).coerceIn(0f, bw - 1f)
    bx2 = (bx2 + padX).coerceIn(bx1 + 1f, bw)
    by1 = (by1 - padY).coerceIn(0f, bh - 1f)
    by2 = (by2 + padY).coerceIn(by1 + 1f, bh)

    val cropW = (bx2 - bx1).toInt().coerceAtLeast(64)
    val cropH = (by2 - by1).toInt().coerceAtLeast(64)
    val x = bx1.toInt().coerceIn(0, bmp.width - cropW)
    val y = by1.toInt().coerceIn(0, bmp.height - cropH)
    return Bitmap.createBitmap(bmp, x, y, cropW, cropH)
}

private fun imageProxyToUprightBitmap(image: ImageProxy): Bitmap? {
    return try {
        val raw = image.toBitmap()
        val rotation = image.imageInfo.rotationDegrees
        if (rotation == 0) return raw
        val matrix = Matrix().apply { postRotate(rotation.toFloat()) }
        val rotated = Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true)
        if (rotated !== raw) raw.recycle()
        rotated
    } catch (_: Exception) {
        null
    }
}

private fun decodeBitmapFromUri(context: Context, uri: Uri): Bitmap? {
    return try {
        val raw = context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream)
        } ?: return null
        val orientation = context.contentResolver.openInputStream(uri)?.use { stream ->
            ExifInterface(stream).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL,
            )
        } ?: ExifInterface.ORIENTATION_NORMAL
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            else -> return raw
        }
        val rotated = Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true)
        if (rotated !== raw) raw.recycle()
        rotated
    } catch (_: Exception) {
        null
    }
}
