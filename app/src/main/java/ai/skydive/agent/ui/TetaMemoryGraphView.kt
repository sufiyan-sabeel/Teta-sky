package ai.skydive.agent.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.sp
import ai.skydive.agent.core.JarvisMemoryFact
import ai.skydive.agent.core.TetaMemoryShelf
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Node representation for the Obsidian-style force-directed Memory Graph.
 * kind: 0 = "You" center node, 1 = Topic Shelf district, 2 = Individual SQLite fact.
 */
class TetaMemNode(
    val id: String,
    val label: String,
    val kind: Int,
    val shelfId: String? = null,
    val fact: JarvisMemoryFact? = null
) {
    var x = 0f; var y = 0f; var vx = 0f; var vy = 0f
    var shelfIndex = -1
    var ax = 0f; var ay = 0f; var room = 0f
    var held = false
    var born = 0L
    val radius: Float get() = when (kind) { 0 -> 17f; 1 -> 10f; else -> 5f }
}

class TetaMemGraph(val nodes: List<TetaMemNode>, val links: List<Pair<Int, Int>>) {
    private val near = Array(nodes.size) { mutableListOf<Int>() }.also { adj ->
        links.forEach { (a, b) -> adj[a] += b; adj[b] += a }
    }
    fun neighbours(i: Int): List<Int> = near[i]
    var heat = 1f

    fun step(): Float {
        val n = nodes.size
        for (i in 0 until n) {
            val a = nodes[i]
            if (a.kind == 0) continue
            for (j in i + 1 until n) {
                val b = nodes[j]
                if (b.kind == 0) continue
                if (a.kind == 2 && b.kind == 2 && a.shelfIndex != b.shelfIndex) continue
                if (a.kind != b.kind && (if (a.kind == 1) b.shelfIndex != i else a.shelfIndex != j)) continue
                var dx = a.x - b.x; var dy = a.y - b.y
                var d2 = dx * dx + dy * dy
                if (d2 < 0.01f) { dx = (i - j).toFloat(); dy = 1f; d2 = dx * dx + 1f }
                val d = sqrt(d2)
                if (a.kind == 1 && b.kind == 1) {
                    val over = a.room + b.room + 20f - d
                    if (over > 0f) {
                        val f = over * 0.08f
                        a.vx += dx / d * f; a.vy += dy / d * f
                        b.vx -= dx / d * f; b.vy -= dy / d * f
                    }
                    continue
                }
                if (d2 > 3600f) continue
                val f = 260f / d2
                a.vx += dx / d * f; a.vy += dy / d * f
                b.vx -= dx / d * f; b.vy -= dy / d * f
            }
        }
        var moved = 0f
        for (a in nodes) {
            if (a.kind == 0) {
                a.x *= 0.9f; a.y *= 0.9f; a.vx = 0f; a.vy = 0f; continue
            }
            if (a.kind == 1) {
                if (a.held) { a.ax = a.x; a.ay = a.y }
                else { a.vx += (a.ax - a.x) * 0.05f; a.vy += (a.ay - a.y) * 0.05f }
            } else {
                val s = nodes[a.shelfIndex]
                val dx = s.x - a.x; val dy = s.y - a.y
                val d = sqrt(dx * dx + dy * dy).coerceAtLeast(0.1f)
                val edge = s.room - 6f
                val f = 0.004f * d + (if (d > edge) (d - edge) * 0.12f else 0f)
                a.vx += dx / d * f; a.vy += dy / d * f
                if (d < 24f) { a.vx -= dx / d * (24f - d) * 0.1f; a.vy -= dy / d * (24f - d) * 0.1f }
            }
            if (a.held) { a.vx = 0f; a.vy = 0f; continue }
            a.vx *= 0.8f; a.vy *= 0.8f
            a.x += a.vx * heat; a.y += a.vy * heat
            moved += (abs(a.vx) + abs(a.vy)) * heat
        }
        for (a in nodes) {
            if (a.kind == 2) {
                val s = nodes[a.shelfIndex]
                if (s.held) { a.x += s.vx; a.y += s.vy }
            }
        }
        return moved
    }

    companion object {
        private val stop = setOf("about", "after", "again", "always", "because", "before", "being", "could", "every", "never", "other", "should", "their", "there", "these", "thing", "think", "which", "while", "would", "where", "without")
        private fun words(s: String) = Regex("[\\p{L}\\p{N}]{5,}").findAll(s.lowercase()).map { it.value }.filter { it !in stop }.toSet()

        fun buildFromSqlite(
            grouped: Map<TetaMemoryShelf, List<JarvisMemoryFact>>,
            old: TetaMemGraph? = null,
            seenIds: MutableSet<String> = mutableSetOf(),
            firstLook: Boolean = true
        ): TetaMemGraph {
            val nodes = ArrayList<TetaMemNode>()
            val links = ArrayList<Pair<Int, Int>>()
            nodes += TetaMemNode("you", "You", 0)
            val factWords = ArrayList<Pair<Int, Set<String>>>()
            val shelfIndexMap = HashMap<String, Int>()

            grouped.forEach { (shelf, facts) ->
                val si = nodes.size
                shelfIndexMap[shelf.id.lowercase()] = si
                nodes += TetaMemNode("shelf:${shelf.id}", shelf.title, 1, shelfId = shelf.id)
                links += 0 to si
                facts.forEach { fact ->
                    val fi = nodes.size
                    nodes += TetaMemNode("fact:${fact.id}", fact.value, 2, shelfId = shelf.id, fact = fact).also {
                        it.shelfIndex = si
                    }
                    links += si to fi
                    factWords += fi to words(fact.value)
                }
            }

            // [[links]] cross-references
            factWords.forEach { (fi, _) ->
                Regex("\\[\\[([^\\]]+)]]").findAll(nodes[fi].label).forEach { m ->
                    shelfIndexMap[m.groupValues[1].lowercase().replace(' ', '-')]?.let { links += fi to it }
                }
            }

            // Rare shared word cross-district links (max 3 per fact)
            val freq = HashMap<String, Int>()
            factWords.forEach { (_, w) -> w.forEach { freq[it] = (freq[it] ?: 0) + 1 } }
            val per = HashMap<Int, Int>()
            for (a in factWords.indices) for (b in a + 1 until factWords.size) {
                val (ia, wa) = factWords[a]; val (ib, wb) = factWords[b]
                if (nodes[ia].shelfIndex == nodes[ib].shelfIndex) continue
                if ((per[ia] ?: 0) >= 3 || (per[ib] ?: 0) >= 3) continue
                if (wa.any { it in wb && (freq[it] ?: 0) in 2..4 }) {
                    links += ia to ib
                    per[ia] = (per[ia] ?: 0) + 1
                    per[ib] = (per[ib] ?: 0) + 1
                }
            }

            // Spiral district packing
            val shelfIdx = nodes.indices.filter { nodes[it].kind == 1 }
            val factsByShelf = nodes.indices.filter { nodes[it].kind == 2 }.groupBy { nodes[it].shelfIndex }
            shelfIdx.forEach { si ->
                nodes[si].room = 38f + 14f * sqrt((factsByShelf[si]?.size ?: 0).toFloat())
            }
            val placed = ArrayList<TetaMemNode>()
            shelfIdx.sortedByDescending { nodes[it].room }.forEach { si ->
                val s = nodes[si]
                var t = 0f
                while (true) {
                    val r = 74f + s.room + 9f * t
                    val x = cos(t * 0.55f) * r; val y = sin(t * 0.55f) * r
                    if (placed.none { hypot(it.ax - x, it.ay - y) < it.room + s.room + 24f }) {
                        s.ax = x; s.ay = y; break
                    }
                    t += 0.25f
                }
                placed += s
            }

            val was = old?.nodes?.associateBy { it.id }.orEmpty()
            val now = System.currentTimeMillis()
            nodes.forEachIndexed { i, n ->
                val prev = was[n.id]
                if (prev != null) {
                    n.x = prev.x; n.y = prev.y; n.born = prev.born
                    if (n.kind == 1) { n.ax = prev.ax; n.ay = prev.ay }
                } else if (n.kind == 1) {
                    n.x = n.ax; n.y = n.ay
                } else if (n.kind == 2) {
                    val s = nodes[n.shelfIndex]
                    val list = factsByShelf[n.shelfIndex].orEmpty()
                    val k = list.indexOf(i)
                    val angle = k * 2.39996f
                    val dist = 24f + (s.room - 30f) * sqrt((k + 0.5f) / list.size.coerceAtLeast(1))
                    n.x = s.ax + cos(angle) * dist
                    n.y = s.ay + sin(angle) * dist
                    if (!firstLook && n.id !in seenIds) n.born = now
                }
                seenIds += n.id
            }
            return TetaMemGraph(nodes, links)
        }
    }
}

@Composable
fun TetaMemoryGraphView(
    groupedFacts: Map<TetaMemoryShelf, List<JarvisMemoryFact>>,
    rev: Int,
    onSelect: (TetaMemNode?) -> Unit,
    modifier: Modifier = Modifier
) {
    val measurer = rememberTextMeasurer()
    val running = remember { booleanArrayOf(false) }
    var size by remember { mutableStateOf(IntSize.Zero) }
    var graph by remember { mutableStateOf<TetaMemGraph?>(null) }
    val seenIds = remember { mutableSetOf<String>() }
    val labels = remember(graph) { HashMap<Long, TextLayoutResult>() }
    var scale by remember { mutableFloatStateOf(1f) }
    var pan by remember { mutableStateOf(Offset.Zero) }
    var selected by remember { mutableIntStateOf(-1) }
    var tick by remember { mutableIntStateOf(0) }
    var wake by remember { mutableIntStateOf(0) }

    val lineCol = TetaPalette.border().copy(alpha = 0.45f)
    val accentCol = TetaPalette.AcidLime
    val nodeCol = TetaPalette.Mint
    val textCol = TetaPalette.text()
    val dimCol = TetaPalette.muted()
    val bgCol = TetaPalette.bg()

    LaunchedEffect(rev, groupedFacts) {
        val first = graph == null
        graph = TetaMemGraph.buildFromSqlite(groupedFacts, graph, seenIds, first).also {
            it.heat = if (first) 1f else 0.55f
        }
        wake++
    }

    LaunchedEffect(graph, wake) {
        val g = graph ?: return@LaunchedEffect
        g.heat = maxOf(g.heat, if (g.nodes.any { it.held }) 0.5f else 0.35f)
        running[0] = true
        try {
            while (true) {
                withFrameNanos { }
                g.step()
                val ringing = g.nodes.any { it.born > 0 && System.currentTimeMillis() - it.born < 2400L }
                val held = g.nodes.any { it.held }
                g.heat = if (held) maxOf(g.heat, 0.5f) else g.heat * 0.965f
                tick++
                if (g.heat < 0.01f && !ringing && !held) break
            }
        } finally {
            running[0] = false
        }
    }

    fun toWorld(p: Offset) = Offset((p.x - size.width / 2f - pan.x) / scale, (p.y - size.height / 2f - pan.y) / scale)
    fun hit(p: Offset): Int {
        val g = graph ?: return -1
        val w = toWorld(p)
        var best = -1; var bd = Float.MAX_VALUE
        g.nodes.forEachIndexed { i, n ->
            val d = hypot(n.x - w.x, n.y - w.y)
            if (d < (n.radius + 14f / scale) && d < bd) { best = i; bd = d }
        }
        return best
    }

    Box(
        modifier
            .fillMaxSize()
            .background(bgCol)
            .clipToBounds()
            .onSizeChanged { size = it }
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    var grab = -1; var start = Offset.Zero; var moved = false
                    var lastSpan = 0f; var lastCenter = Offset.Zero
                    while (true) {
                        val e = awaitPointerEvent()
                        val g = graph
                        if (e.type == PointerEventType.Scroll) {
                            val ch = e.changes.first()
                            val f = if (ch.scrollDelta.y > 0) 0.9f else 1.1f
                            val c = ch.position - Offset(size.width / 2f, size.height / 2f)
                            val ns = (scale * f).coerceIn(0.3f, 4f)
                            pan = c - (c - pan) * (ns / scale); scale = ns
                            ch.consume(); continue
                        }
                        val down = e.changes.filter { it.pressed }
                        when {
                            down.size >= 2 -> {
                                val a = down[0].position; val b = down[1].position
                                val span = (a - b).getDistance(); val center = (a + b) / 2f
                                if (lastSpan > 0f) {
                                    val c = center - Offset(size.width / 2f, size.height / 2f)
                                    val ns = (scale * span / lastSpan).coerceIn(0.3f, 4f)
                                    pan = c - (c - pan) * (ns / scale) + (center - lastCenter); scale = ns
                                }
                                lastSpan = span; lastCenter = center; moved = true
                                if (grab >= 0) { g?.nodes?.getOrNull(grab)?.held = false; grab = -1 }
                                down.forEach { it.consume() }
                            }
                            down.size == 1 -> {
                                val ch = down[0]
                                lastSpan = 0f
                                if (!ch.previousPressed) {
                                    start = ch.position; moved = false
                                    grab = hit(ch.position)
                                    if (grab >= 0) { g?.nodes?.get(grab)?.held = true; if (!running[0]) wake++ }
                                } else if (ch.positionChanged()) {
                                    val d = ch.position - ch.previousPosition
                                    if ((ch.position - start).getDistance() > 8f) moved = true
                                    if (grab >= 0 && g != null) {
                                        val n = g.nodes[grab]; n.x += d.x / scale; n.y += d.y / scale
                                        if (!running[0]) wake++
                                    } else pan += d
                                    tick++
                                }
                                ch.consume()
                            }
                            else -> {
                                if (e.changes.any { it.previousPressed } && !moved) {
                                    val i = hit(start)
                                    selected = if (i == selected) -1 else i
                                    onSelect(graph?.nodes?.getOrNull(selected))
                                }
                                if (grab >= 0) { g?.nodes?.getOrNull(grab)?.held = false; grab = -1; wake++ }
                                lastSpan = 0f
                            }
                        }
                    }
                }
            }
    ) {
        Canvas(Modifier.fillMaxSize()) {
            tick
            val g = graph ?: return@Canvas
            val now = System.currentTimeMillis()
            val sel = selected
            val lit = if (sel >= 0) (g.neighbours(sel) + sel).toSet() else emptySet()
            withTransform({
                translate(size.width / 2f + pan.x, size.height / 2f + pan.y)
                scale(scale, scale, Offset.Zero)
            }) {
                val w = 1.2f / scale
                g.nodes.forEachIndexed { i, n ->
                    if (n.kind != 1) return@forEachIndexed
                    val on = sel >= 0 && (i == sel || g.nodes.getOrNull(sel)?.shelfIndex == i)
                    drawCircle(
                        if (on) accentCol.copy(alpha = 0.85f) else lineCol,
                        n.room,
                        Offset(n.x, n.y),
                        style = Stroke(w)
                    )
                }
                for ((i, j) in g.links) {
                    val a = g.nodes[i]; val b = g.nodes[j]
                    val on = sel >= 0 && (i == sel || j == sel)
                    if (!on) continue
                    drawLine(accentCol, Offset(a.x, a.y), Offset(b.x, b.y), strokeWidth = 1.8f * w)
                }
                g.nodes.forEachIndexed { i, n ->
                    val dim = sel >= 0 && i !in lit
                    val col = when {
                        i == sel || n.kind == 0 -> accentCol
                        n.kind == 1 -> nodeCol
                        else -> dimCol
                    }
                    val age = if (n.born > 0) now - n.born else Long.MAX_VALUE
                    val pop = if (age < 260) (age / 260f).let { 0.4f + 0.6f * it + 0.25f * sin(it * Math.PI.toFloat()) } else 1f
                    drawCircle(col.copy(alpha = if (dim) 0.22f else 1f), n.radius * pop, Offset(n.x, n.y))
                    if (age < 2400L) {
                        val k = (age % 1200) / 1200f
                        drawCircle(accentCol.copy(alpha = (1f - k) * 0.9f), n.radius + 4f + k * 24f, Offset(n.x, n.y), style = Stroke(1.4f * w))
                    }
                }
            }
            val f = (scale / 0.6f).coerceAtMost(1f).let { (it * 10).roundToInt() / 10f }.coerceAtLeast(0.1f)
            val cx = size.width / 2f + pan.x; val cy = size.height / 2f + pan.y
            val taken = ArrayList<Rect>()
            val order = g.nodes.indices.sortedBy { i -> when { i == sel -> 0; i in lit -> 1; g.nodes[i].kind < 2 -> 2; else -> 3 } }
            order.forEach { i ->
                val n = g.nodes[i]
                val show = n.kind < 2 || i in lit || scale > 1.35f || (n.born > 0 && now - n.born < 2400L)
                if (!show) return@forEach
                val sx = cx + n.x * scale; val sy = cy + (n.y + n.radius) * scale + 3f * scale.coerceAtMost(1f)
                if (sx < -240 * density || sx > size.width + 240 * density || sy < -60 * density || sy > size.height) return@forEach
                val big = i == sel
                val key = (i.toLong() shl 8) or ((f * 10).toLong() shl 1) or (if (big) 1L else 0L)
                val t = labels.getOrPut(key) {
                    measurer.measure(
                        n.label,
                        TextStyle(fontSize = (if (n.kind == 2) 11 else if (n.kind == 1) 13 else 14).sp * f),
                        maxLines = if (n.kind == 2 && !big) 1 else 3,
                        overflow = TextOverflow.Ellipsis,
                        constraints = Constraints(maxWidth = ((if (big) 250 else 160) * density * f).toInt().coerceAtLeast(10))
                    )
                }
                val box = Rect(sx - t.size.width / 2f - 3f, sy - 1f, sx + t.size.width / 2f + 3f, sy + t.size.height + 1f)
                if (taken.any { it.overlaps(box) }) return@forEach
                taken += box
                drawText(
                    t,
                    color = if (n.kind == 2) dimCol else textCol,
                    topLeft = Offset(sx - t.size.width / 2f, sy),
                    alpha = if (sel >= 0 && i !in lit) 0.28f else 1f
                )
            }
        }
    }
}
