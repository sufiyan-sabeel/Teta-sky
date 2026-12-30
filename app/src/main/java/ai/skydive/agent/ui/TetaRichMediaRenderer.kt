package ai.skydive.agent.ui

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import android.provider.MediaStore
import android.util.LruCache
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BrokenImage
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import ai.skydive.agent.ui.theme.ManropeDisplayFamily
import ai.skydive.agent.ui.theme.SpaceMonoLabelFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

// --- Structured Models ---

enum class TetaChartType { LINE, BAR, PIE, SCATTER, FUNCTION, COMPARISON }

data class TetaGraphSeries(
    val name: String,
    val values: List<Double>,
    val color: Color? = null
)

data class TetaGraphSpec(
    val type: TetaChartType,
    val title: String,
    val xLabel: String = "",
    val yLabel: String = "",
    val unit: String = "",
    val labels: List<String> = emptyList(),
    val series: List<TetaGraphSeries> = emptyList(),
    val expression: String = "",
    val xMin: Double = -10.0,
    val xMax: Double = 10.0
)

sealed class TetaMessageSegment {
    data class Text(val markdown: String) : TetaMessageSegment()
    data class Graph(val spec: TetaGraphSpec) : TetaMessageSegment()
    data class Image(val alt: String, val url: String) : TetaMessageSegment()
}

private val CHART_PALETTE = listOf(
    Color(0xFFC7F750),
    Color(0xFF7AE5C8),
    Color(0xFFFBB964),
    Color(0xFFFF6B57),
    Color(0xFF60A5FA),
    Color(0xFFA78BFA)
)

// --- Streaming-Safe Message Segment Parser ---

fun parseTetaMessageSegments(raw: String): List<TetaMessageSegment> {
    if (raw.isBlank()) return emptyList()
    val segments = mutableListOf<TetaMessageSegment>()
    val graphRegex = Regex("```graph\\s*\\n([\\s\\S]*?)```", RegexOption.IGNORE_CASE)
    val imageRegex = Regex("!\\[([^\\]]*)]\\((https?://[^\\s)]+|file://[^\\s)]+)\\)")

    var cursor = 0
    val matches = (graphRegex.findAll(raw).map { it to "graph" } + imageRegex.findAll(raw).map { it to "image" })
        .sortedBy { it.first.range.first }

    for ((m, kind) in matches) {
        if (m.range.first < cursor) continue
        if (m.range.first > cursor) {
            val text = raw.substring(cursor, m.range.first).trim()
            if (text.isNotEmpty()) segments += TetaMessageSegment.Text(text)
        }
        if (kind == "graph") {
            val spec = parseGraphSpecJson(m.groupValues[1].trim())
            if (spec != null) segments += TetaMessageSegment.Graph(spec)
            else segments += TetaMessageSegment.Text(m.value)
        } else {
            segments += TetaMessageSegment.Image(
                alt = m.groupValues[1].ifBlank { "Image" },
                url = m.groupValues[2].trim()
            )
        }
        cursor = m.range.last + 1
    }
    if (cursor < raw.length) {
        val tail = raw.substring(cursor).trim()
        if (tail.isNotEmpty()) segments += TetaMessageSegment.Text(tail)
    }
    return segments
}

fun parseGraphSpecJson(json: String): TetaGraphSpec? = runCatching {
    val obj = JSONObject(json)
    val type = when (obj.optString("type", "line").lowercase()) {
        "bar" -> TetaChartType.BAR
        "pie" -> TetaChartType.PIE
        "scatter" -> TetaChartType.SCATTER
        "function", "fn", "plot" -> TetaChartType.FUNCTION
        "comparison", "compare" -> TetaChartType.COMPARISON
        else -> TetaChartType.LINE
    }
    val labels = mutableListOf<String>()
    obj.optJSONArray("labels")?.let { arr ->
        for (i in 0 until arr.length()) labels += arr.optString(i)
    }
    val series = mutableListOf<TetaGraphSeries>()
    val seriesArr = obj.optJSONArray("series")
    if (seriesArr != null) {
        for (i in 0 until seriesArr.length()) {
            val s = seriesArr.optJSONObject(i) ?: continue
            val vals = mutableListOf<Double>()
            s.optJSONArray("values")?.let { v ->
                for (j in 0 until v.length()) vals += v.optDouble(j, 0.0)
            }
            series += TetaGraphSeries(s.optString("name", "Series ${i + 1}"), vals, CHART_PALETTE[i % CHART_PALETTE.size])
        }
    } else {
        obj.optJSONArray("values")?.let { v ->
            val vals = (0 until v.length()).map { v.optDouble(it, 0.0) }
            series += TetaGraphSeries(obj.optString("yLabel", "Value"), vals, CHART_PALETTE[0])
        }
    }
    TetaGraphSpec(
        type = type,
        title = obj.optString("title", "Chart"),
        xLabel = obj.optString("xLabel", ""),
        yLabel = obj.optString("yLabel", ""),
        unit = obj.optString("unit", ""),
        labels = labels,
        series = series,
        expression = obj.optString("expression", ""),
        xMin = obj.optDouble("xMin", -10.0),
        xMax = obj.optDouble("xMax", 10.0)
    )
}.getOrNull()

// --- Safe Recursive-Descent Math Expression Evaluator (Zero Invented Data) ---

fun evalMathExpression(expr: String, xVal: Double): Double? = runCatching {
    val clean = expr.lowercase()
        .replace(" ", "")
        .replace("π", PI.toString())
        .replace("pi", PI.toString())
    val parser = object {
        var pos = -1
        var ch = 0
        fun nextChar() { ch = if (++pos < clean.length) clean[pos].code else -1 }
        fun eat(charToEat: Int): Boolean {
            while (ch == ' '.code) nextChar()
            if (ch == charToEat) { nextChar(); return true }
            return false
        }
        fun parse(): Double {
            nextChar()
            val v = parseExpression()
            if (pos < clean.length) throw IllegalArgumentException("Unexpected char")
            return v
        }
        fun parseExpression(): Double {
            var v = parseTerm()
            while (true) {
                v = when {
                    eat('+'.code) -> v + parseTerm()
                    eat('-'.code) -> v - parseTerm()
                    else -> return v
                }
            }
        }
        fun parseTerm(): Double {
            var v = parseFactor()
            while (true) {
                v = when {
                    eat('*'.code) -> v * parseFactor()
                    eat('/'.code) -> v / parseFactor()
                    else -> return v
                }
            }
        }
        fun parseFactor(): Double {
            if (eat('+'.code)) return parseFactor()
            if (eat('-'.code)) return -parseFactor()
            var v: Double
            val startPos = pos
            if (eat('('.code)) {
                v = parseExpression()
                eat(')'.code)
            } else if ((ch in '0'.code..'9'.code) || ch == '.'.code) {
                while ((ch in '0'.code..'9'.code) || ch == '.'.code) nextChar()
                v = clean.substring(startPos, pos).toDouble()
            } else if (ch in 'a'.code..'z'.code) {
                while (ch in 'a'.code..'z'.code) nextChar()
                val name = clean.substring(startPos, pos)
                v = when (name) {
                    "x" -> xVal
                    "e" -> Math.E
                    else -> {
                        val arg = parseFactor()
                        when (name) {
                            "sin" -> sin(arg)
                            "cos" -> cos(arg)
                            "tan" -> tan(arg)
                            "sqrt" -> sqrt(arg)
                            "abs" -> abs(arg)
                            "ln", "log" -> ln(arg)
                            "exp" -> exp(arg)
                            else -> throw IllegalArgumentException("Unknown fn: $name")
                        }
                    }
                }
            } else {
                throw IllegalArgumentException("Unexpected token")
            }
            if (eat('^'.code)) v = v.pow(parseFactor())
            return v
        }
    }
    val res = parser.parse()
    if (res.isFinite()) res else null
}.getOrNull()

// --- Bitmap Cache & Loader ---

private object TetaImageCache {
    private val cache = object : LruCache<String, Bitmap>(24 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }
    fun get(url: String): Bitmap? = cache.get(url)
    fun put(url: String, bmp: Bitmap) { cache.put(url, bmp) }
}

suspend fun loadRealBitmap(url: String): Bitmap? = withContext(Dispatchers.IO) {
    TetaImageCache.get(url)?.let { return@withContext it }
    runCatching {
        val bmp = if (url.startsWith("file://")) {
            BitmapFactory.decodeFile(url.removePrefix("file://"))
        } else {
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 8_000
                readTimeout = 10_000
                instanceFollowRedirects = true
            }
            if (conn.responseCode !in 200..299) return@runCatching null
            conn.inputStream.use { BitmapFactory.decodeStream(it) }
        }
        if (bmp != null) TetaImageCache.put(url, bmp)
        bmp
    }.getOrNull()
}

// --- Public Entry Point: Rich AI Message Content ---

@Composable
fun TetaRichMessageContent(
    content: String,
    darkMode: Boolean = TetaPalette.isDark(),
    modifier: Modifier = Modifier
) {
    val segments = remember(content) { parseTetaMessageSegments(content) }
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        segments.forEach { seg ->
            when (seg) {
                is TetaMessageSegment.Text -> {
                    Text(
                        text = seg.markdown,
                        fontSize = 14.sp,
                        lineHeight = 20.sp,
                        color = if (darkMode) Color(0xFFF4F7F5) else TetaPalette.Ink
                    )
                }
                is TetaMessageSegment.Graph -> {
                    TetaInlineGraphCard(spec = seg.spec, darkMode = darkMode)
                }
                is TetaMessageSegment.Image -> {
                    TetaInlineImageCard(alt = seg.alt, url = seg.url, darkMode = darkMode)
                }
            }
        }
    }
}

// --- Interactive Inline Graph Card ---

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TetaInlineGraphCard(
    spec: TetaGraphSpec,
    darkMode: Boolean,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showTable by remember { mutableStateOf(false) }
    var expanded by remember { mutableStateOf(false) }
    var savedMsg by remember { mutableStateOf<String?>(null) }

    val cardBg = if (darkMode) Color(0xFF141B19) else Color(0xFFFFFDF9)
    val textCol = if (darkMode) Color(0xFFF4F7F5) else TetaPalette.Ink
    val mutedCol = if (darkMode) Color(0xFF9FB0A8) else TetaPalette.MutedLight

    Column(
        modifier = modifier
            .fillMaxWidth()
            .neoBrutalistCard(cardBg, TetaPalette.border(), TetaPalette.shadow(), 16.dp, 2.dp, 3.dp)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            NeoBrutalistBadge(text = spec.type.name, bgColor = TetaPalette.AcidLime)
            Text(
                text = spec.title,
                fontFamily = ManropeDisplayFamily,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = textCol,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = { showTable = !showTable }, modifier = Modifier.size(28.dp)) {
                Icon(Icons.Rounded.TableChart, contentDescription = "Inspect data", tint = textCol, modifier = Modifier.size(16.dp))
            }
            IconButton(onClick = { expanded = true }, modifier = Modifier.size(28.dp)) {
                Icon(Icons.Rounded.Fullscreen, contentDescription = "Expand", tint = textCol, modifier = Modifier.size(18.dp))
            }
            IconButton(
                onClick = {
                    val ok = saveGraphToGallery(context, spec)
                    savedMsg = if (ok) "Saved PNG" else "Save failed"
                },
                modifier = Modifier.size(28.dp)
            ) {
                Icon(Icons.Rounded.SaveAlt, contentDescription = "Save PNG", tint = textCol, modifier = Modifier.size(16.dp))
            }
        }

        if (savedMsg != null) {
            Text(savedMsg!!, fontFamily = SpaceMonoLabelFamily, fontSize = 10.sp, color = TetaPalette.Mint)
        }

        TetaGraphCanvas(
            spec = spec,
            darkMode = darkMode,
            modifier = Modifier
                .fillMaxWidth()
                .height(210.dp)
        )

        if (spec.xLabel.isNotBlank() || spec.yLabel.isNotBlank() || spec.unit.isNotBlank()) {
            Text(
                text = listOfNotNull(
                    spec.xLabel.takeIf { it.isNotBlank() }?.let { "X: $it" },
                    spec.yLabel.takeIf { it.isNotBlank() }?.let { "Y: $it" },
                    spec.unit.takeIf { it.isNotBlank() }?.let { "Unit: $it" }
                ).joinToString("  ·  "),
                fontFamily = SpaceMonoLabelFamily,
                fontSize = 10.sp,
                color = mutedCol
            )
        }

        if (spec.series.size > 1 || spec.type == TetaChartType.PIE) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                val legendItems = if (spec.type == TetaChartType.PIE) {
                    spec.labels.mapIndexed { i, lbl -> lbl to CHART_PALETTE[i % CHART_PALETTE.size] }
                } else {
                    spec.series.mapIndexed { i, s -> s.name to (s.color ?: CHART_PALETTE[i % CHART_PALETTE.size]) }
                }
                legendItems.forEach { (lbl, col) ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Box(Modifier.size(8.dp).clip(CircleShape).background(col))
                        Text(lbl, fontSize = 11.sp, color = textCol)
                    }
                }
            }
        }

        if (showTable && spec.series.isNotEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (darkMode) Color(0xFF0D1110) else Color(0xFFF2EEE7))
                    .padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                val primary = spec.series.first()
                primary.values.forEachIndexed { i, v ->
                    val lbl = spec.labels.getOrNull(i) ?: "${i + 1}"
                    Text(
                        text = "$lbl : $v ${spec.unit}".trim(),
                        fontFamily = SpaceMonoLabelFamily,
                        fontSize = 10.5.sp,
                        color = textCol
                    )
                }
            }
        }
    }

    if (expanded) {
        Dialog(onDismissRequest = { expanded = false }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(if (darkMode) TetaPalette.DarkBg else TetaPalette.CanvasLight)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(spec.title, fontFamily = ManropeDisplayFamily, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = textCol, modifier = Modifier.weight(1f))
                    IconButton(onClick = { expanded = false }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = textCol)
                    }
                }
                TetaGraphCanvas(spec = spec, darkMode = darkMode, modifier = Modifier.fillMaxWidth().weight(1f))
            }
        }
    }
}

@Composable
private fun TetaGraphCanvas(
    spec: TetaGraphSpec,
    darkMode: Boolean,
    modifier: Modifier = Modifier
) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    val gridColor = if (darkMode) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.12f)
    val axisColor = if (darkMode) Color.White.copy(alpha = 0.45f) else Color.Black.copy(alpha = 0.55f)

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (darkMode) Color(0xFF0A0F0E) else Color(0xFFF6F3EC))
            .pointerInput(Unit) {
                detectTransformGestures { _, pan, zoom, _ ->
                    scale = (scale * zoom).coerceIn(1f, 3.5f)
                    offset = if (scale > 1f) offset + pan else Offset.Zero
                }
            }
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = scale; scaleY = scale
                    translationX = offset.x; translationY = offset.y
                }
                .padding(16.dp)
        ) {
            val w = size.width
            val h = size.height
            when (spec.type) {
                TetaChartType.PIE -> {
                    val values = spec.series.firstOrNull()?.values ?: return@Canvas
                    val total = values.sum().coerceAtLeast(0.0001)
                    var start = -90f
                    val d = min(w, h) * 0.85f
                    val topLeft = Offset((w - d) / 2f, (h - d) / 2f)
                    values.forEachIndexed { i, v ->
                        val sweep = ((v / total) * 360.0).toFloat()
                        drawArc(
                            color = CHART_PALETTE[i % CHART_PALETTE.size],
                            startAngle = start,
                            sweepAngle = sweep,
                            useCenter = true,
                            topLeft = topLeft,
                            size = Size(d, d)
                        )
                        start += sweep
                    }
                }
                TetaChartType.FUNCTION -> {
                    // Grid
                    for (i in 0..4) {
                        val y = h * i / 4f
                        drawLine(gridColor, Offset(0f, y), Offset(w, y), 1f)
                    }
                    val samples = 120
                    val xs = (0..samples).map { spec.xMin + (spec.xMax - spec.xMin) * it / samples }
                    val pts = xs.mapNotNull { x -> evalMathExpression(spec.expression, x)?.let { x to it } }
                    if (pts.size < 2) return@Canvas
                    val yMin = pts.minOf { it.second }
                    val yMax = pts.maxOf { it.second }.let { if (abs(it - yMin) < 1e-6) yMin + 1.0 else it }
                    val path = Path()
                    pts.forEachIndexed { idx, (x, y) ->
                        val px = ((x - spec.xMin) / (spec.xMax - spec.xMin) * w).toFloat()
                        val py = (h - (y - yMin) / (yMax - yMin) * h).toFloat()
                        if (idx == 0) path.moveTo(px, py) else path.lineTo(px, py)
                    }
                    drawLine(axisColor, Offset(0f, h), Offset(w, h), 2f)
                    drawLine(axisColor, Offset(0f, 0f), Offset(0f, h), 2f)
                    drawPath(path, TetaPalette.AcidLime, style = Stroke(width = 3.5f))
                }
                TetaChartType.BAR, TetaChartType.COMPARISON -> {
                    val allVals = spec.series.flatMap { it.values }
                    if (allVals.isEmpty()) return@Canvas
                    val maxV = max(allVals.maxOrNull() ?: 1.0, 0.0001)
                    val groups = spec.series.first().values.size.coerceAtLeast(1)
                    val groupW = w / groups
                    val barW = (groupW * 0.7f / spec.series.size).coerceAtLeast(4f)
                    drawLine(axisColor, Offset(0f, h), Offset(w, h), 2f)
                    spec.series.forEachIndexed { sIdx, s ->
                        val col = s.color ?: CHART_PALETTE[sIdx % CHART_PALETTE.size]
                        s.values.forEachIndexed { i, v ->
                            val bh = ((v / maxV) * h * 0.92).toFloat().coerceAtLeast(2f)
                            val x = i * groupW + groupW * 0.15f + sIdx * barW
                            drawRect(col, topLeft = Offset(x, h - bh), size = Size(barW - 2f, bh))
                        }
                    }
                }
                TetaChartType.SCATTER -> {
                    val allVals = spec.series.flatMap { it.values }
                    if (allVals.isEmpty()) return@Canvas
                    val minV = allVals.minOrNull() ?: 0.0
                    val maxV = (allVals.maxOrNull() ?: 1.0).let { if (abs(it - minV) < 1e-6) minV + 1.0 else it }
                    drawLine(axisColor, Offset(0f, h), Offset(w, h), 2f)
                    drawLine(axisColor, Offset(0f, 0f), Offset(0f, h), 2f)
                    spec.series.forEachIndexed { sIdx, s ->
                        val col = s.color ?: CHART_PALETTE[sIdx % CHART_PALETTE.size]
                        val n = (s.values.size - 1).coerceAtLeast(1)
                        s.values.forEachIndexed { i, v ->
                            val x = (i.toFloat() / n) * w
                            val y = (h - (v - minV) / (maxV - minV) * h * 0.9).toFloat()
                            drawCircle(col, radius = 6f, center = Offset(x, y))
                        }
                    }
                }
                TetaChartType.LINE -> {
                    for (i in 0..4) {
                        val y = h * i / 4f
                        drawLine(gridColor, Offset(0f, y), Offset(w, y), 1f)
                    }
                    val allVals = spec.series.flatMap { it.values }
                    if (allVals.isEmpty()) return@Canvas
                    val minV = allVals.minOrNull() ?: 0.0
                    val maxV = (allVals.maxOrNull() ?: 1.0).let { if (abs(it - minV) < 1e-6) minV + 1.0 else it }
                    drawLine(axisColor, Offset(0f, h), Offset(w, h), 2f)
                    spec.series.forEachIndexed { sIdx, s ->
                        if (s.values.isEmpty()) return@forEachIndexed
                        val col = s.color ?: CHART_PALETTE[sIdx % CHART_PALETTE.size]
                        val path = Path()
                        val n = (s.values.size - 1).coerceAtLeast(1)
                        s.values.forEachIndexed { i, v ->
                            val x = (i.toFloat() / n) * w
                            val y = (h - (v - minV) / (maxV - minV) * h * 0.88).toFloat()
                            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                            drawCircle(col, radius = 4f, center = Offset(x, y))
                        }
                        drawPath(path, col, style = Stroke(width = 3f))
                    }
                }
            }
        }
    }
}

private fun saveGraphToGallery(context: Context, spec: TetaGraphSpec): Boolean = runCatching {
    val bmp = Bitmap.createBitmap(1080, 640, Bitmap.Config.ARGB_8888)
    val canvas = android.graphics.Canvas(bmp)
    canvas.drawColor(android.graphics.Color.parseColor("#0D1110"))
    val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.parseColor("#C7F750")
        textSize = 42f
        isFakeBoldText = true
    }
    canvas.drawText(spec.title, 48f, 72f, paint)
    val fileName = "teta_graph_${System.currentTimeMillis()}.png"
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/teta-sky")
        }
        val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return false
        context.contentResolver.openOutputStream(uri)?.use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    } else {
        val out = File(context.cacheDir, fileName)
        out.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
    true
}.getOrDefault(false)

// --- Inline Image Rendering Card with Full-Screen Pinch Zoom ---

@Composable
fun TetaInlineImageCard(
    alt: String,
    url: String,
    darkMode: Boolean,
    modifier: Modifier = Modifier
) {
    var bitmap by remember(url) { mutableStateOf<Bitmap?>(null) }
    var loading by remember(url) { mutableStateOf(true) }
    var fullScreen by remember { mutableStateOf(false) }

    LaunchedEffect(url) {
        loading = true
        bitmap = loadRealBitmap(url)
        loading = false
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .neoBrutalistCard(
                fillColor = if (darkMode) Color(0xFF141B19) else Color(0xFFFFFDF9),
                borderColor = TetaPalette.border(),
                shadowColor = TetaPalette.shadow(),
                cornerRadius = 14.dp,
                borderWidth = 2.dp,
                shadowOffset = 3.dp
            )
            .clickable(enabled = bitmap != null) { fullScreen = true }
            .padding(6.dp),
        contentAlignment = Alignment.Center
    ) {
        when {
            loading -> {
                Row(
                    modifier = Modifier.padding(20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = TetaPalette.AcidLime)
                    Text("Loading image…", fontFamily = SpaceMonoLabelFamily, fontSize = 11.sp, color = TetaPalette.muted())
                }
            }
            bitmap != null -> {
                val ratio = (bitmap!!.width.toFloat() / bitmap!!.height.coerceAtLeast(1).toFloat()).coerceIn(0.6f, 2.2f)
                Image(
                    bitmap = bitmap!!.asImageBitmap(),
                    contentDescription = alt,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(ratio)
                        .clip(RoundedCornerShape(10.dp))
                )
            }
            else -> {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.BrokenImage, contentDescription = null, tint = TetaPalette.Coral)
                    Text("Image could not be loaded", fontSize = 12.sp, color = TetaPalette.muted())
                }
            }
        }
    }

    if (fullScreen && bitmap != null) {
        var scale by remember { mutableFloatStateOf(1f) }
        var pan by remember { mutableStateOf(Offset.Zero) }
        Dialog(onDismissRequest = { fullScreen = false }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.94f))
                    .pointerInput(Unit) {
                        detectTransformGestures { _, drag, zoom, _ ->
                            scale = (scale * zoom).coerceIn(1f, 5f)
                            pan = if (scale > 1f) pan + drag else Offset.Zero
                        }
                    }
            ) {
                Image(
                    bitmap = bitmap!!.asImageBitmap(),
                    contentDescription = alt,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = scale; scaleY = scale
                            translationX = pan.x; translationY = pan.y
                        }
                )
                IconButton(
                    onClick = { fullScreen = false },
                    modifier = Modifier.align(Alignment.TopEnd).padding(16.dp)
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color.White)
                }
            }
        }
    }
}
