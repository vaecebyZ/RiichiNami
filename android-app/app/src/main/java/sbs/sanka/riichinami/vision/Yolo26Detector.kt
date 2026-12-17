package sbs.sanka.riichinami.vision

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import sbs.sanka.riichinami.core.Tiles
import java.nio.FloatBuffer
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class DetectedTile(
    val tileId: Int,
    val label: String,
    val confidence: Float,
    val box: RectF,
    val isRedFive: Boolean = false,
)

data class DetectionOutput(
    val tiles: List<DetectedTile>,
    val annotatedPreview: Bitmap,
)

private data class ProbBox(
    val box: RectF,
    val probs: FloatArray,
    val maxProb: Float,
)

private class FusedCluster(
    firstBox: RectF,
    firstProbs: FloatArray,
    firstWeight: Float,
) {
    val boxes = mutableListOf(firstBox)
    val weightedProbs = FloatArray(firstProbs.size) { firstProbs[it] * firstWeight }
    var weightSum: Float = firstWeight

    fun add(box: RectF, probs: FloatArray, weight: Float) {
        boxes.add(box)
        for (i in weightedProbs.indices) {
            weightedProbs[i] += probs[i] * weight
        }
        weightSum += weight
    }

    fun averageBox(): RectF {
        var l = 0f
        var t = 0f
        var r = 0f
        var b = 0f
        for (bx in boxes) {
            l += bx.left
            t += bx.top
            r += bx.right
            b += bx.bottom
        }
        val n = boxes.size.toFloat()
        return RectF(l / n, t / n, r / n, b / n)
    }
}

class Yolo26Detector(
    context: Context,
    modelAssetName: String = "yolo26n-bvn.onnx",
) : AutoCloseable {

    companion object {
        private const val INPUT_SIZE = 640

        // Exact 42 classes from E:/yolo/yolo26/data.yaml
        val CLASS_NAMES = arrayOf(
            "1B", "1C", "1D", "1F", "1S",
            "2B", "2C", "2D", "2F", "2S",
            "3B", "3C", "3D", "3F", "3S",
            "4B", "4C", "4D", "4F", "4S",
            "5B", "5C", "5D",
            "6B", "6C", "6D",
            "7B", "7C", "7D",
            "8B", "8C", "8D",
            "9B", "9C", "9D",
            "EW", "GD", "NW", "RD", "SW", "WD", "WW",
        )

        private val VALID_CLASS_MASK = BooleanArray(CLASS_NAMES.size) { idx ->
            labelToTileId(CLASS_NAMES[idx]) != null
        }

        fun labelToTileId(label: String): Int? {
            return when (label) {
                "EW" -> 27
                "SW" -> 28
                "WW" -> 29
                "NW" -> 30
                "WD" -> 31
                "GD" -> 32
                "RD" -> 33
                else -> {
                    if (label.length != 2) return null
                    val rank = label[0] - '0'
                    if (rank !in 1..9) return null
                    when (label[1]) {
                        'C' -> 0 + (rank - 1)   // 万
                        'D' -> 9 + (rank - 1)   // 筒
                        'B' -> 18 + (rank - 1)  // 索
                        else -> null            // 过滤春夏秋冬梅兰竹菊花牌
                    }
                }
            }
        }
    }

    private val env: OrtEnvironment = OrtEnvironment.getEnvironment()
    private val session: OrtSession
    private val inputName: String

    init {
        val modelBytes = context.assets.open(modelAssetName).use { it.readBytes() }
        val opts = OrtSession.SessionOptions().apply {
            setIntraOpNumThreads(4)
        }
        session = env.createSession(modelBytes, opts)
        inputName = session.inputNames.first()
    }

    fun detectWithPreview(bitmap: Bitmap, confThreshold: Float = 0.36f): DetectionOutput {
        val upright = autoOrientBitmap(bitmap)
        val detected = detect(upright, confThreshold)
        val preview = renderAnnotatedPreview(upright, detected)
        if (upright !== bitmap) upright.recycle()
        return DetectionOutput(detected, preview)
    }

    private fun autoOrientBitmap(bitmap: Bitmap): Bitmap {
        val probe0 = runSingleScale(bitmap, 640).filter { it.maxProb >= 0.35f }
        val sum0 = probe0.sumOf { it.maxProb.toDouble() }.toFloat()
        val avg0 = if (probe0.isNotEmpty()) sum0 / probe0.size else 0f

        // Fast path: already landscape/square with strong upright detections
        if (bitmap.width >= bitmap.height && probe0.size >= 4 && avg0 >= 0.80f) {
            return bitmap
        }

        var bestDeg = 0
        var bestScore = sum0
        for (deg in intArrayOf(270, 90, 180)) {
            val rotated = rotateBitmap(bitmap, deg)
            val probe = runSingleScale(rotated, 640).filter { it.maxProb >= 0.35f }
            val sum = probe.sumOf { it.maxProb.toDouble() }.toFloat()
            rotated.recycle()
            if (sum > bestScore * 1.08f) {
                bestScore = sum
                bestDeg = deg
            }
        }
        return if (bestDeg == 0) bitmap else rotateBitmap(bitmap, bestDeg)
    }

    private fun rotateBitmap(src: Bitmap, degrees: Int): Bitmap {
        val matrix = Matrix().apply { postRotate(degrees.toFloat()) }
        return Bitmap.createBitmap(src, 0, 0, src.width, src.height, matrix, true)
    }

    /**
     * Dual-Scale 42-Class Probability Fusion (TTA) with fine-tuned Japanese Riichi weights:
     * Runs 640px and 448px active scales to handle both standard 14-tile rows and close-up 2-row shots.
     */
    fun detect(bitmap: Bitmap, confThreshold: Float = 0.36f): List<DetectedTile> {
        val scales = listOf(
            640 to 0.55f,
            448 to 0.45f,
        )
        val clusters = mutableListOf<FusedCluster>()

        for ((activeSize, weight) in scales) {
            val scaleBoxes = runSingleScale(bitmap, activeSize)
            for (pb in scaleBoxes) {
                var bestCluster: FusedCluster? = null
                var bestIoU = 0.45f
                for (cl in clusters) {
                    val ov = iou(pb.box, cl.boxes[0])
                    if (ov > bestIoU) {
                        bestIoU = ov
                        bestCluster = cl
                    }
                }
                if (bestCluster != null) {
                    bestCluster.add(pb.box, pb.probs, weight)
                } else {
                    clusters.add(FusedCluster(pb.box, pb.probs, weight))
                }
            }
        }

        val candidates = mutableListOf<DetectedTile>()
        for (cl in clusters) {
            var bestCls = -1
            var bestSum = 0f
            for (c in cl.weightedProbs.indices) {
                if (!VALID_CLASS_MASK[c]) continue
                if (cl.weightedProbs[c] > bestSum) {
                    bestSum = cl.weightedProbs[c]
                    bestCls = c
                }
            }
            if (bestCls < 0) continue
            val label = CLASS_NAMES[bestCls]
            val tileId = labelToTileId(label) ?: continue
            // Normalize by max(weightSum, 0.72f) so noisy single-scale ghosts are penalized,
            // while pure-white Japanese Riichi Haku (WD) uses a dedicated 0.21f threshold.
            val normConf = bestSum / max(cl.weightSum, 0.72f)
            val threshold = if (label == "WD") 0.32f else confThreshold
            if (normConf >= threshold) {
                candidates.add(
                    DetectedTile(
                        tileId = tileId,
                        label = label,
                        confidence = normConf.coerceAtMost(0.99f),
                        box = cl.averageBox(),
                    )
                )
            }
        }

        val deduped = classAgnosticNms(candidates, iouThreshold = 0.45f)
        val sorted = deduped.sortedWith(
            compareBy<DetectedTile> { it.tileId }
                .thenBy { it.box.centerY() }
                .thenBy { it.box.centerX() }
        )
        return sorted.map { tile ->
            if (tile.tileId == 4 || tile.tileId == 13 || tile.tileId == 22) {
                tile.copy(isRedFive = isRedFiveTile(bitmap, tile))
            } else {
                tile
            }
        }
    }

    /**
     * Red-five (aka dora) detection from the tile crop.
     *
     * Japanese riichi tiles have different ink rules per suit:
     *  - Man (characters) tiles always print the upper "萬" in red and the lower numeral in black.
     *    A normal 5m therefore only has red ink in its TOP half; an aka 5m has BOTH halves red.
     *  - Pin (circles) tiles are multicoloured; a normal 5p has just 1 of 5 circles in red.
     *  - Sou (bamboo) tiles are green with the middle bamboo red; an aka 5s is fully red.
     *
     * We therefore measure the red-ink ratio inside each of the four quadrants of the crop and
     * take the MINIMUM. Because the real condition is "red in every part of the tile", the
     * minimum quadrant ratio is the most reliable discriminator for all three suits.
     */
    private fun isRedFiveTile(bitmap: Bitmap, tile: DetectedTile): Boolean {
        val ratio = minQuadrantRedRatio(bitmap, tile.box)
        val threshold = when (tile.tileId) {
            4 -> 0.08f    // 5m: normal 5m has black lower half -> ~0.00..0.03
            13 -> 0.18f   // 5p: normal 5p has 4 non-red circles (dark shots ~0.19)
            else -> 0.30f // 5s: normal 5s has green bamboo
        }
        return ratio >= threshold
    }

    /**
     * Returns the minimum, over the four quadrants, of (red ink / all ink) inside the tile.
     * The crop is inset to avoid neighbouring tiles and contrast-stretched (percentile 5..95 on
     * the max channel) so dark/under-exposed shots still resolve red ink.
     */
    private fun minQuadrantRedRatio(src: Bitmap, box: RectF): Float {
        val imgW = src.width
        val imgH = src.height
        if (imgW < 8 || imgH < 8) return 0f

        val insetX = box.width() * 0.08f
        val insetY = box.height() * 0.08f
        var x = (box.left + insetX).toInt().coerceIn(0, imgW - 1)
        var y = (box.top + insetY).toInt().coerceIn(0, imgH - 1)
        var x2 = (box.right - insetX).toInt().coerceIn(x + 1, imgW)
        var y2 = (box.bottom - insetY).toInt().coerceIn(y + 1, imgH)
        val cw = x2 - x
        val ch = y2 - y
        if (cw < 12 || ch < 12) return 0f

        val pixels = IntArray(cw * ch)
        src.getPixels(pixels, 0, cw, x, y, cw, ch)

        // Percentile stretch on max(R,G,B) so exposure differences (dark photos) are normalised.
        val hist = IntArray(256)
        for (p in pixels) {
            val r = (p shr 16) and 0xFF
            val g = (p shr 8) and 0xFF
            val b = p and 0xFF
            hist[maxOf(r, g, b)]++
        }
        val total = pixels.size
        val loTarget = total / 20    // 5th percentile
        val hiTarget = total * 95 / 100
        var acc = 0
        var p5 = 0
        var p95 = 255
        var found5 = false
        for (v in 0..255) {
            acc += hist[v]
            if (!found5 && acc >= loTarget) { p5 = v; found5 = true }
            if (acc >= hiTarget) { p95 = v; break }
        }
        val span = max(1, p95 - p5)
        val scale = if (span < 30) 255f else 255f / span
        val offset = if (span < 30) 0f else p5.toFloat()

        // Accumulate red / ink counts per quadrant.
        val inkCount = IntArray(4)
        val redCount = IntArray(4)
        val midX = cw / 2
        val midY = ch / 2
        var idx = 0
        for (py in 0 until ch) {
            val quadY = if (py < midY) 0 else 1
            for (px in 0 until cw) {
                val p = pixels[idx++]
                val r = ((((p shr 16) and 0xFF) - offset) * scale).coerceIn(0f, 255f)
                val g = ((((p shr 8) and 0xFF) - offset) * scale).coerceIn(0f, 255f)
                val b = (((p and 0xFF) - offset) * scale).coerceIn(0f, 255f)
                val mx = maxOf(r, g, b)
                val mn = minOf(r, g, b)
                val quad = quadY * 2 + (if (px < midX) 0 else 1)
                // ink = dark or saturated (not plain white tile body)
                if (mx < 200f || (mx - mn) > 35f) {
                    inkCount[quad]++
                    if (r > g + 14f && r > b + 8f && r > 45f) redCount[quad]++
                }
            }
        }
        var minRatio = Float.MAX_VALUE
        for (q in 0 until 4) {
            if (inkCount[q] < 8) return 0f
            val ratio = redCount[q].toFloat() / inkCount[q]
            if (ratio < minRatio) minRatio = ratio
        }
        return if (minRatio == Float.MAX_VALUE) 0f else minRatio
    }

    private fun runSingleScale(bitmap: Bitmap, activeSize: Int): List<ProbBox> {
        val srcW = bitmap.width.coerceAtLeast(1)
        val srcH = bitmap.height.coerceAtLeast(1)
        val scale = min(activeSize.toFloat() / srcW, activeSize.toFloat() / srcH)
        val newW = (srcW * scale).roundToInt().coerceAtLeast(1)
        val newH = (srcH * scale).roundToInt().coerceAtLeast(1)
        val padX = (INPUT_SIZE - newW) / 2f
        val padY = (INPUT_SIZE - newH) / 2f

        val letterboxed = Bitmap.createBitmap(INPUT_SIZE, INPUT_SIZE, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(letterboxed)
        canvas.drawColor(Color.rgb(114, 114, 114))
        val dstRect = RectF(padX, padY, padX + newW, padY + newH)
        canvas.drawBitmap(bitmap, null, dstRect, Paint(Paint.FILTER_BITMAP_FLAG))

        val pixels = IntArray(INPUT_SIZE * INPUT_SIZE)
        letterboxed.getPixels(pixels, 0, INPUT_SIZE, 0, 0, INPUT_SIZE, INPUT_SIZE)
        letterboxed.recycle()

        val area = INPUT_SIZE * INPUT_SIZE
        val floatBuffer = FloatBuffer.allocate(3 * area)
        for (i in 0 until area) {
            val px = pixels[i]
            floatBuffer.put(i, ((px shr 16) and 0xFF) / 255f)
            floatBuffer.put(area + i, ((px shr 8) and 0xFF) / 255f)
            floatBuffer.put(2 * area + i, (px and 0xFF) / 255f)
        }
        floatBuffer.rewind()

        val shape = longArrayOf(1, 3, INPUT_SIZE.toLong(), INPUT_SIZE.toLong())
        val raw = mutableListOf<ProbBox>()

        OnnxTensor.createTensor(env, floatBuffer, shape).use { inputTensor ->
            session.run(mapOf(inputName to inputTensor)).use { result ->
                val outValue = result[0].value
                @Suppress("UNCHECKED_CAST")
                val batch = outValue as? Array<Array<FloatArray>>
                if (batch != null && batch.isNotEmpty()) {
                    val mat = batch[0]
                    if (mat.size >= 4 + CLASS_NAMES.size) {
                        val numAnchors = mat[0].size
                        val numClasses = CLASS_NAMES.size
                        for (a in 0 until numAnchors) {
                            var maxSc = 0f
                            for (c in 0 until numClasses) {
                                if (!VALID_CLASS_MASK[c]) continue
                                val sc = mat[4 + c][a]
                                if (sc > maxSc) maxSc = sc
                            }
                            if (maxSc < 0.14f) continue

                            val cx = mat[0][a]
                            val cy = mat[1][a]
                            val bw = mat[2][a]
                            val bh = mat[3][a]
                            val x1 = ((cx - bw / 2f - padX) / scale).coerceIn(0f, srcW.toFloat())
                            val y1 = ((cy - bh / 2f - padY) / scale).coerceIn(0f, srcH.toFloat())
                            val x2 = ((cx + bw / 2f - padX) / scale).coerceIn(0f, srcW.toFloat())
                            val y2 = ((cy + bh / 2f - padY) / scale).coerceIn(0f, srcH.toFloat())
                            if (x2 - x1 < 4f || y2 - y1 < 4f) continue

                            val probs = FloatArray(numClasses) { c ->
                                if (VALID_CLASS_MASK[c]) mat[4 + c][a] else 0f
                            }
                            raw.add(ProbBox(RectF(x1, y1, x2, y2), probs, maxSc))
                        }
                    }
                }
            }
        }

        // Per-scale agnostic NMS keeping full probability vector
        val sorted = raw.sortedByDescending { it.maxProb }
        val kept = mutableListOf<ProbBox>()
        for (cand in sorted) {
            if (kept.none { iou(it.box, cand.box) > 0.45f }) {
                kept.add(cand)
            }
        }
        return kept
    }

    private fun classAgnosticNms(
        items: List<DetectedTile>,
        iouThreshold: Float,
    ): List<DetectedTile> {
        val sorted = items.sortedByDescending { it.confidence }
        val kept = mutableListOf<DetectedTile>()
        for (cand in sorted) {
            if (kept.none { iou(it.box, cand.box) > iouThreshold }) {
                kept.add(cand)
            }
        }
        return kept
    }

    private fun iou(a: RectF, b: RectF): Float {
        val ix1 = max(a.left, b.left)
        val iy1 = max(a.top, b.top)
        val ix2 = min(a.right, b.right)
        val iy2 = min(a.bottom, b.bottom)
        val iw = max(0f, ix2 - ix1)
        val ih = max(0f, iy2 - iy1)
        val inter = iw * ih
        if (inter <= 0f) return 0f
        val union = a.width() * a.height() + b.width() * b.height() - inter
        return if (union > 0f) inter / union else 0f
    }

    private fun sortTilesReadingOrder(items: List<DetectedTile>): List<DetectedTile> {
        if (items.size <= 1) return items
        val avgH = items.map { it.box.height() }.average().toFloat().coerceAtLeast(10f)
        val rowTolerance = avgH * 0.58f

        val byY = items.sortedBy { it.box.centerY() }
        val rows = mutableListOf<MutableList<DetectedTile>>()
        for (item in byY) {
            val cy = item.box.centerY()
            val matchedRow = rows.find { row ->
                val rowAvgY = row.map { it.box.centerY() }.average().toFloat()
                abs(cy - rowAvgY) <= rowTolerance
            }
            if (matchedRow != null) {
                matchedRow.add(item)
            } else {
                rows.add(mutableListOf(item))
            }
        }
        return rows
            .sortedBy { row -> row.map { it.box.centerY() }.average() }
            .flatMap { row -> row.sortedBy { it.box.centerX() } }
    }

    private fun renderAnnotatedPreview(src: Bitmap, detections: List<DetectedTile>): Bitmap {
        val maxW = 960
        val ratio = if (src.width > maxW) maxW.toFloat() / src.width else 1f
        val dstW = (src.width * ratio).toInt().coerceAtLeast(1)
        val dstH = (src.height * ratio).toInt().coerceAtLeast(1)
        val out = Bitmap.createScaledBitmap(src, dstW, dstH, true).copy(Bitmap.Config.ARGB_8888, true)
        val canvas = Canvas(out)

        val boxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = max(2.5f, dstW / 260f)
            color = Color.rgb(56, 189, 248)
        }
        val redBoxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = max(3.2f, dstW / 210f)
            color = Color.rgb(239, 68, 68)
        }
        val tagBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = Color.argb(215, 11, 37, 72)
        }
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(251, 191, 36)
            textSize = max(18f, dstW / 38f)
            isFakeBoldText = true
        }
        val redTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(252, 165, 165)
            textSize = max(18f, dstW / 38f)
            isFakeBoldText = true
        }

        for (d in detections) {
            val r = RectF(d.box.left * ratio, d.box.top * ratio, d.box.right * ratio, d.box.bottom * ratio)
            canvas.drawRoundRect(r, 6f, 6f, if (d.isRedFive) redBoxPaint else boxPaint)
            val txt = (if (d.isRedFive) "赤" else "") + Tiles.tileName(d.tileId)
            val tp = if (d.isRedFive) redTextPaint else textPaint
            val tw = tp.measureText(txt)
            val th = tp.textSize + 8f
            val ty = max(th, r.top)
            canvas.drawRoundRect(RectF(r.left, ty - th, r.left + tw + 10f, ty), 5f, 5f, tagBgPaint)
            canvas.drawText(txt, r.left + 5f, ty - 6f, tp)
        }
        return out
    }

    override fun close() {
        session.close()
    }
}
