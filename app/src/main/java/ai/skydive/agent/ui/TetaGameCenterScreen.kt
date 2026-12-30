package ai.skydive.agent.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ai.skydive.agent.games.*
import ai.skydive.agent.ui.theme.ManropeDisplayFamily
import ai.skydive.agent.ui.theme.SpaceMonoLabelFamily
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.random.Random

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TetaGameCenterScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var search by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(TetaGameCategory.ALL) }
    var activeGame by remember { mutableStateOf<TetaGameId?>(null) }
    var favorites by remember { mutableStateOf(TetaGameStore.favorites(context)) }
    var recent by remember { mutableStateOf(TetaGameStore.recentlyPlayed(context)) }
    var muted by remember { mutableStateOf(TetaGameStore.isMuted(context)) }
    var aiHint by remember { mutableStateOf<String?>(null) }
    var paused by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(TetaPalette.bg())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Header
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            IconButton(
                onClick = {
                    if (activeGame != null) { activeGame = null; aiHint = null; paused = false }
                    else onBack()
                },
                modifier = Modifier
                    .size(38.dp)
                    .neoBrutalistCard(TetaPalette.surface(), TetaPalette.border(), TetaPalette.shadow(), 10.dp, 2.dp, 2.dp)
            ) {
                Icon(Icons.Rounded.ArrowBack, contentDescription = "Back", tint = TetaPalette.text())
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = activeGame?.title ?: "Game Center",
                    fontFamily = ManropeDisplayFamily,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = TetaPalette.text()
                )
                Text(
                    text = if (activeGame != null) "Offline · ${activeGame!!.category.label}" else "12 playable offline games",
                    fontFamily = SpaceMonoLabelFamily,
                    fontSize = 10.sp,
                    color = TetaPalette.muted()
                )
            }
            if (activeGame != null) {
                IconButton(onClick = { paused = !paused }) {
                    Icon(if (paused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause, contentDescription = "Pause/Resume", tint = TetaPalette.text())
                }
                IconButton(onClick = {
                    aiHint = TetaGameStore.buildAiHintForGame(activeGame!!, "Active session")
                }) {
                    Icon(Icons.Rounded.Psychology, contentDescription = "AI Hint", tint = TetaPalette.AcidLime)
                }
            }
            IconButton(onClick = { muted = !muted; TetaGameStore.setMuted(context, muted) }) {
                Icon(if (muted) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp, contentDescription = "Sound", tint = TetaPalette.text())
            }
        }

        if (aiHint != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .neoBrutalistCard(TetaPalette.Mint, TetaPalette.Ink, TetaPalette.shadow(), 12.dp, 1.8.dp, 2.dp)
                    .clickable { aiHint = null }
                    .padding(10.dp)
            ) {
                Text("teta(∅)-sky Hint: $aiHint", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = TetaPalette.Ink)
            }
        }

        val game = activeGame
        if (game == null) {
            Column(
                modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text("Search games…") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    TetaGameCategory.entries.forEach { cat ->
                        val active = category == cat
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(if (active) TetaPalette.AcidLime else TetaPalette.surface())
                                .border(1.5.dp, TetaPalette.border(), RoundedCornerShape(999.dp))
                                .clickable { category = cat }
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(cat.label, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = if (active) TetaPalette.Ink else TetaPalette.text())
                        }
                    }
                }

                if (recent.isNotEmpty() && search.isBlank() && category == TetaGameCategory.ALL) {
                    Text("Recently Played", fontFamily = ManropeDisplayFamily, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = TetaPalette.text())
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        recent.take(4).forEach { id ->
                            NeoBrutalistButton(
                                text = id.title,
                                bgColor = TetaPalette.Mint,
                                onClick = { activeGame = id; recent = TetaGameStore.markPlayed(context, id) }
                            )
                        }
                    }
                }

                val filtered = TetaGameId.entries.filter { id ->
                    (category == TetaGameCategory.ALL || id.category == category) &&
                        (search.isBlank() || id.title.contains(search, true) || id.description.contains(search, true))
                }
                Text("Library (${filtered.size})", fontFamily = ManropeDisplayFamily, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = TetaPalette.text())
                filtered.forEach { id ->
                    val hs = TetaGameStore.highScore(context, id)
                    val fav = id in favorites
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .neoBrutalistCard(TetaPalette.surface(), TetaPalette.border(), TetaPalette.shadow(), 14.dp, 2.dp, 3.dp)
                            .clickable {
                                activeGame = id
                                recent = TetaGameStore.markPlayed(context, id)
                            }
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(id.title, fontFamily = ManropeDisplayFamily, fontSize = 15.5.sp, fontWeight = FontWeight.Bold, color = TetaPalette.text())
                                if (id.recentlyAdded) NeoBrutalistBadge(text = "NEW", bgColor = TetaPalette.Amber)
                            }
                            Text(id.description, fontSize = 12.sp, color = TetaPalette.muted())
                            if (hs > 0) {
                                Text(
                                    text = if (id == TetaGameId.REACTION_CHALLENGE) "Best: ${hs}ms" else "Best: $hs",
                                    fontFamily = SpaceMonoLabelFamily,
                                    fontSize = 10.sp,
                                    color = TetaPalette.AcidLime
                                )
                            }
                        }
                        IconButton(onClick = { favorites = TetaGameStore.toggleFavorite(context, id) }) {
                            Icon(
                                if (fav) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                contentDescription = "Favorite",
                                tint = if (fav) TetaPalette.Coral else TetaPalette.muted()
                            )
                        }
                    }
                }
            }
        } else {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                contentAlignment = Alignment.TopCenter
            ) {
                if (paused) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .neoBrutalistCard(TetaPalette.Amber, TetaPalette.Ink, TetaPalette.shadow(), 18.dp, 2.dp, 4.dp)
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("PAUSED", fontFamily = ManropeDisplayFamily, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = TetaPalette.Ink)
                        NeoBrutalistButton(text = "Resume", icon = Icons.Rounded.PlayArrow, bgColor = TetaPalette.Ink, contentColor = TetaPalette.AcidLime, onClick = { paused = false })
                    }
                } else {
                    when (game) {
                        TetaGameId.GAME_2048 -> Play2048View { TetaGameStore.saveHighScore(context, game, it) }
                        TetaGameId.SUDOKU -> PlaySudokuView()
                        TetaGameId.CHESS -> PlayChessView()
                        TetaGameId.SNAKE -> PlaySnakeView { TetaGameStore.saveHighScore(context, game, it) }
                        TetaGameId.BLOCK_PUZZLE -> PlayBlockPuzzleView { TetaGameStore.saveHighScore(context, game, it) }
                        TetaGameId.MINESWEEPER -> PlayMinesweeperView()
                        TetaGameId.MEMORY_MATCH -> PlayMemoryMatchView()
                        TetaGameId.TIC_TAC_TOE -> PlayTicTacToeView()
                        TetaGameId.CONNECT_FOUR -> PlayConnectFourView()
                        TetaGameId.SLIDING_PUZZLE -> PlaySlidingPuzzleView()
                        TetaGameId.WORD_SEARCH -> PlayWordSearchView()
                        TetaGameId.REACTION_CHALLENGE -> PlayReactionView { TetaGameStore.saveHighScore(context, game, it, lowerIsBetter = true) }
                    }
                }
            }
        }
    }
}

// ---------- 1. 2048 ----------
@Composable
private fun Play2048View(onScore: (Int) -> Unit) {
    val engine = remember { Game2048Engine() }
    var rev by remember { mutableIntStateOf(0) }
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Score: ${engine.score}" + if (engine.won) " · 2048!" else if (engine.gameOver) " · Game Over" else "", fontFamily = SpaceMonoLabelFamily, fontWeight = FontWeight.Bold, color = TetaPalette.text())
        Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            for (r in 0..3) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    for (c in 0..3) {
                        val v = engine.board[r][c]
                        Box(
                            modifier = Modifier.weight(1f).aspectRatio(1f).clip(RoundedCornerShape(10.dp))
                                .background(if (v == 0) TetaPalette.surface() else if (v >= 64) TetaPalette.Amber else TetaPalette.AcidLime)
                                .border(1.5.dp, TetaPalette.border(), RoundedCornerShape(10.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(if (v == 0) "" else "$v", fontFamily = SpaceMonoLabelFamily, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = TetaPalette.Ink)
                        }
                    }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NeoBrutalistButton("←", { if (engine.move("L")) { onScore(engine.score); rev++ } })
            NeoBrutalistButton("↑", { if (engine.move("U")) { onScore(engine.score); rev++ } })
            NeoBrutalistButton("↓", { if (engine.move("D")) { onScore(engine.score); rev++ } })
            NeoBrutalistButton("→", { if (engine.move("R")) { onScore(engine.score); rev++ } })
        }
        NeoBrutalistButton("Restart", icon = Icons.Rounded.Refresh, bgColor = TetaPalette.Mint, onClick = { engine.reset(); rev++ })
        rev // observe state
    }
}

// ---------- 2. SUDOKU ----------
@Composable
private fun PlaySudokuView() {
    val engine = remember { SudokuEngine() }
    var rev by remember { mutableIntStateOf(0) }
    var selR by remember { mutableIntStateOf(0) }
    var selC by remember { mutableIntStateOf(0) }
    var noteMode by remember { mutableStateOf(false) }
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(if (engine.solved) "Solved! Great job!" else "Selected: (${selR + 1}, ${selC + 1})" + if (noteMode) " · NOTES" else "", fontFamily = SpaceMonoLabelFamily, color = TetaPalette.text())
        Column(modifier = Modifier.fillMaxWidth().border(2.dp, TetaPalette.border())) {
            for (r in 0..8) Row(Modifier.fillMaxWidth()) {
                for (c in 0..8) {
                    val v = engine.board[r][c]
                    val conflict = engine.hasConflict(r, c)
                    val selected = r == selR && c == selC
                    Box(
                        modifier = Modifier.weight(1f).aspectRatio(1f)
                            .background(when { selected -> TetaPalette.AcidLime; conflict -> TetaPalette.Coral.copy(alpha = 0.5f); engine.fixed[r][c] -> TetaPalette.surface(); else -> TetaPalette.bg() })
                            .border(0.5.dp, TetaPalette.border().copy(alpha = 0.4f))
                            .clickable { selR = r; selC = c },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(if (v == 0) "" else "$v", fontWeight = if (engine.fixed[r][c]) FontWeight.Bold else FontWeight.Normal, fontSize = 14.sp, color = if (selected) TetaPalette.Ink else TetaPalette.text())
                    }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            (1..9).forEach { d ->
                Box(Modifier.weight(1f).clip(RoundedCornerShape(6.dp)).background(TetaPalette.surface()).border(1.dp, TetaPalette.border(), RoundedCornerShape(6.dp)).clickable { engine.setCell(selR, selC, d, noteMode); rev++ }.padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                    Text("$d", fontWeight = FontWeight.Bold, color = TetaPalette.text())
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NeoBrutalistButton(if (noteMode) "Notes ON" else "Notes OFF", { noteMode = !noteMode }, bgColor = TetaPalette.Amber)
            NeoBrutalistButton("Clear", { engine.setCell(selR, selC, 0); rev++ }, bgColor = TetaPalette.surface(), contentColor = TetaPalette.text())
            NeoBrutalistButton("New", { engine.newPuzzle("Medium"); rev++ }, bgColor = TetaPalette.Mint)
        }
        rev
    }
}

// ---------- 3. CHESS ----------
@Composable
private fun PlayChessView() {
    val engine = remember { ChessEngine() }
    var rev by remember { mutableIntStateOf(0) }
    var sel by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    val legal = remember(sel, rev) { sel?.let { engine.legalMoves(it.first, it.second) }.orEmpty() }
    fun glyph(ch: Char) = when (ch) {
        'K' -> "♔"; 'Q' -> "♕"; 'R' -> "♖"; 'B' -> "♗"; 'N' -> "♘"; 'P' -> "♙"
        'k' -> "♚"; 'q' -> "♛"; 'r' -> "♜"; 'b' -> "♝"; 'n' -> "♞"; 'p' -> "♟"
        else -> ""
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(engine.status, fontFamily = SpaceMonoLabelFamily, fontWeight = FontWeight.Bold, color = TetaPalette.text())
        Column(Modifier.fillMaxWidth().border(2.dp, TetaPalette.border())) {
            for (r in 0..7) Row(Modifier.fillMaxWidth()) {
                for (c in 0..7) {
                    val light = (r + c) % 2 == 0
                    val isSel = sel == (r to c)
                    val isTarget = (r to c) in legal
                    Box(
                        modifier = Modifier.weight(1f).aspectRatio(1f)
                            .background(when { isSel -> TetaPalette.AcidLime; isTarget -> TetaPalette.Mint; light -> Color(0xFFF2EEE7); else -> Color(0xFF7B8E85) })
                            .clickable {
                                val s = sel
                                if (s != null && isTarget) {
                                    engine.move(s.first, s.second, r, c)
                                    sel = null
                                    rev++
                                } else {
                                    sel = r to c
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(glyph(engine.board[r][c]), fontSize = 22.sp, color = Color.Black)
                    }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NeoBrutalistButton("Undo", { engine.undo(); sel = null; rev++ }, bgColor = TetaPalette.Amber)
            NeoBrutalistButton("AI Move", { engine.playAiMove(); sel = null; rev++ }, bgColor = TetaPalette.Mint)
            NeoBrutalistButton("Reset", { engine.reset(); sel = null; rev++ }, bgColor = TetaPalette.AcidLime)
        }
    }
}

// ---------- 4. SNAKE ----------
@Composable
private fun PlaySnakeView(onScore: (Int) -> Unit) {
    val engine = remember { SnakeEngine(12) }
    var rev by remember { mutableIntStateOf(0) }
    LaunchedEffect(engine.gameOver) {
        while (!engine.gameOver) {
            delay(260L)
            engine.step()
            onScore(engine.score)
            rev++
        }
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Score: ${engine.score}" + if (engine.gameOver) " · Game Over" else "", fontFamily = SpaceMonoLabelFamily, color = TetaPalette.text())
        Column(Modifier.fillMaxWidth().border(2.dp, TetaPalette.border())) {
            for (r in 0 until engine.size) Row(Modifier.fillMaxWidth()) {
                for (c in 0 until engine.size) {
                    val isSnake = (r to c) in engine.snake
                    val isFood = (r to c) == engine.food
                    Box(Modifier.weight(1f).aspectRatio(1f).background(when { isSnake -> TetaPalette.AcidLime; isFood -> TetaPalette.Coral; else -> TetaPalette.surface() }))
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NeoBrutalistButton("←", { engine.setDirection(0, -1) })
            NeoBrutalistButton("↑", { engine.setDirection(-1, 0) })
            NeoBrutalistButton("↓", { engine.setDirection(1, 0) })
            NeoBrutalistButton("→", { engine.setDirection(0, 1) })
        }
        NeoBrutalistButton("Restart", { engine.reset(); rev++ }, bgColor = TetaPalette.Mint)
        rev
    }
}

// ---------- 5. BLOCK PUZZLE ----------
@Composable
private fun PlayBlockPuzzleView(onScore: (Int) -> Unit) {
    val engine = remember { BlockPuzzleEngine(14, 10) }
    var rev by remember { mutableIntStateOf(0) }
    LaunchedEffect(engine.gameOver) {
        while (!engine.gameOver) {
            delay(500L)
            engine.tick()
            onScore(engine.score)
            rev++
        }
    }
    val active = engine.piece.map { (dr, dc) -> (engine.pr + dr) to (engine.pc + dc) }.toSet()
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Score: ${engine.score} · Lines: ${engine.linesCleared}" + if (engine.gameOver) " · OVER" else "", fontFamily = SpaceMonoLabelFamily, color = TetaPalette.text())
        Column(Modifier.fillMaxWidth(0.75f).border(2.dp, TetaPalette.border())) {
            for (r in 0 until engine.rows) Row(Modifier.fillMaxWidth()) {
                for (c in 0 until engine.cols) {
                    val filled = engine.grid[r][c] != 0
                    val isPiece = (r to c) in active
                    Box(Modifier.weight(1f).aspectRatio(1f).background(when { isPiece -> TetaPalette.AcidLime; filled -> TetaPalette.Mint; else -> TetaPalette.surface() }).border(0.3.dp, TetaPalette.border().copy(alpha = 0.25f)))
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            NeoBrutalistButton("←", { engine.move(-1); rev++ })
            NeoBrutalistButton("↻", { engine.rotate(); rev++ }, bgColor = TetaPalette.Amber)
            NeoBrutalistButton("↓", { engine.hardDrop(); onScore(engine.score); rev++ }, bgColor = TetaPalette.Mint)
            NeoBrutalistButton("→", { engine.move(1); rev++ })
        }
        NeoBrutalistButton("Restart", { engine.reset(); rev++ }, bgColor = TetaPalette.surface(), contentColor = TetaPalette.text())
        rev
    }
}

// ---------- 6. MINESWEEPER ----------
@Composable
private fun PlayMinesweeperView() {
    val engine = remember { MinesweeperEngine(8, 8, 10) }
    var rev by remember { mutableIntStateOf(0) }
    var flagMode by remember { mutableStateOf(false) }
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(when { engine.won -> "You cleared the field!"; engine.gameOver -> "Boom! Mine hit."; else -> if (flagMode) "FLAG MODE" else "REVEAL MODE" }, fontFamily = SpaceMonoLabelFamily, color = TetaPalette.text())
        Column(Modifier.fillMaxWidth().border(2.dp, TetaPalette.border())) {
            for (r in 0 until engine.rows) Row(Modifier.fillMaxWidth()) {
                for (c in 0 until engine.cols) {
                    val shown = engine.revealed[r][c]
                    val flagged = engine.flagged[r][c]
                    val text = when { !shown && flagged -> "⚑"; !shown -> ""; engine.mines[r][c] -> "✹"; else -> engine.adjacentMines(r, c).let { if (it == 0) "" else "$it" } }
                    Box(
                        Modifier.weight(1f).aspectRatio(1f)
                            .background(when { shown && engine.mines[r][c] -> TetaPalette.Coral; shown -> TetaPalette.bg(); flagged -> TetaPalette.Amber; else -> TetaPalette.surface() })
                            .border(0.6.dp, TetaPalette.border().copy(alpha = 0.5f))
                            .clickable { if (flagMode) engine.toggleFlag(r, c) else engine.reveal(r, c); rev++ },
                        contentAlignment = Alignment.Center
                    ) { Text(text, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = TetaPalette.text()) }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NeoBrutalistButton(if (flagMode) "Flag ON" else "Flag OFF", { flagMode = !flagMode }, bgColor = TetaPalette.Amber)
            NeoBrutalistButton("Restart", { engine.reset(); rev++ }, bgColor = TetaPalette.Mint)
        }
        rev
    }
}

// ---------- 7. MEMORY MATCH ----------
@Composable
private fun PlayMemoryMatchView() {
    val engine = remember { MemoryMatchEngine() }
    val scope = rememberCoroutineScope()
    var rev by remember { mutableIntStateOf(0) }
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Moves: ${engine.moves}" + if (engine.won) " · Matched All!" else "", fontFamily = SpaceMonoLabelFamily, color = TetaPalette.text())
        for (r in 0..3) Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            for (c in 0..3) {
                val i = r * 4 + c
                val open = engine.matched[i] || engine.firstIdx == i || engine.secondIdx == i
                Box(
                    Modifier.weight(1f).aspectRatio(1f).clip(RoundedCornerShape(12.dp))
                        .background(if (open) TetaPalette.AcidLime else TetaPalette.surface())
                        .border(2.dp, TetaPalette.border(), RoundedCornerShape(12.dp))
                        .clickable {
                            val mismatch = engine.flip(i); rev++
                            if (mismatch) scope.launch { delay(650L); engine.clearMismatch(); rev++ }
                        },
                    contentAlignment = Alignment.Center
                ) { Text(if (open) engine.cards[i] else "?", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = TetaPalette.Ink) }
            }
        }
        NeoBrutalistButton("Restart", { engine.reset(); rev++ }, bgColor = TetaPalette.Mint)
        rev
    }
}

// ---------- 8. TIC-TAC-TOE ----------
@Composable
private fun PlayTicTacToeView() {
    val engine = remember { TicTacToeEngine() }
    var rev by remember { mutableIntStateOf(0) }
    var vsAi by remember { mutableStateOf(true) }
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(when (engine.winner) { 'X' -> "X wins!"; 'O' -> "O wins!"; 'D' -> "Draw!"; else -> "Turn: ${if (engine.xTurn) "X" else "O"}" }, fontFamily = SpaceMonoLabelFamily, fontWeight = FontWeight.Bold, color = TetaPalette.text())
        for (r in 0..2) Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth(0.85f)) {
            for (c in 0..2) {
                val idx = r * 3 + c
                Box(
                    Modifier.weight(1f).aspectRatio(1f).clip(RoundedCornerShape(12.dp))
                        .background(TetaPalette.surface()).border(2.dp, TetaPalette.border(), RoundedCornerShape(12.dp))
                        .clickable {
                            if (engine.play(idx)) {
                                if (vsAi && engine.winner == null) engine.playAi()
                                rev++
                            }
                        },
                    contentAlignment = Alignment.Center
                ) { Text("${engine.board[idx]}", fontSize = 32.sp, fontWeight = FontWeight.Bold, color = TetaPalette.text()) }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NeoBrutalistButton(if (vsAi) "vs AI" else "2 Player", { vsAi = !vsAi; engine.reset(); rev++ }, bgColor = TetaPalette.Amber)
            NeoBrutalistButton("Restart", { engine.reset(); rev++ }, bgColor = TetaPalette.Mint)
        }
        rev
    }
}

// ---------- 9. CONNECT FOUR ----------
@Composable
private fun PlayConnectFourView() {
    val engine = remember { ConnectFourEngine() }
    var rev by remember { mutableIntStateOf(0) }
    var vsAi by remember { mutableStateOf(true) }
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(when (engine.winner) { 1 -> "Lime wins!"; 2 -> "Coral wins!"; 3 -> "Draw!"; else -> "Turn: ${if (engine.turn == 1) "Lime" else "Coral"}" }, fontFamily = SpaceMonoLabelFamily, color = TetaPalette.text())
        Column(Modifier.fillMaxWidth().background(TetaPalette.Ink).padding(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            for (r in 0 until engine.rows) Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
                for (c in 0 until engine.cols) {
                    val v = engine.board[r][c]
                    Box(
                        Modifier.weight(1f).aspectRatio(1f).clip(RoundedCornerShape(999.dp))
                            .background(when (v) { 1 -> TetaPalette.AcidLime; 2 -> TetaPalette.Coral; else -> TetaPalette.surface() })
                            .clickable {
                                if (engine.drop(c)) {
                                    if (vsAi && engine.winner == 0) engine.playAi()
                                    rev++
                                }
                            }
                    )
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NeoBrutalistButton(if (vsAi) "vs AI" else "2 Player", { vsAi = !vsAi; engine.reset(); rev++ }, bgColor = TetaPalette.Amber)
            NeoBrutalistButton("Restart", { engine.reset(); rev++ }, bgColor = TetaPalette.Mint)
        }
        rev
    }
}

// ---------- 10. SLIDING PUZZLE ----------
@Composable
private fun PlaySlidingPuzzleView() {
    val engine = remember { SlidingPuzzleEngine(3) }
    var rev by remember { mutableIntStateOf(0) }
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Moves: ${engine.moves}" + if (engine.solved) " · Solved!" else "", fontFamily = SpaceMonoLabelFamily, color = TetaPalette.text())
        for (r in 0..2) Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth(0.85f)) {
            for (c in 0..2) {
                val i = r * 3 + c
                val v = engine.tiles[i]
                Box(
                    Modifier.weight(1f).aspectRatio(1f).clip(RoundedCornerShape(12.dp))
                        .background(if (v == 0) TetaPalette.bg() else TetaPalette.AcidLime)
                        .border(2.dp, TetaPalette.border(), RoundedCornerShape(12.dp))
                        .clickable { if (engine.tap(i)) rev++ },
                    contentAlignment = Alignment.Center
                ) { Text(if (v == 0) "" else "$v", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = TetaPalette.Ink) }
            }
        }
        NeoBrutalistButton("Shuffle", { engine.reset(); rev++ }, bgColor = TetaPalette.Mint)
        rev
    }
}

// ---------- 11. WORD SEARCH ----------
@Composable
private fun PlayWordSearchView() {
    val engine = remember { WordSearchEngine(8) }
    var rev by remember { mutableIntStateOf(0) }
    var first by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Found ${engine.found.size}/${engine.words.size}: ${engine.words.joinToString(" · ")}", fontFamily = SpaceMonoLabelFamily, fontSize = 10.sp, textAlign = TextAlign.Center, color = TetaPalette.text())
        Column(Modifier.fillMaxWidth().border(2.dp, TetaPalette.border())) {
            for (r in 0 until engine.size) Row(Modifier.fillMaxWidth()) {
                for (c in 0 until engine.size) {
                    val sel = first == (r to c)
                    Box(
                        Modifier.weight(1f).aspectRatio(1f)
                            .background(if (sel) TetaPalette.AcidLime else TetaPalette.surface())
                            .border(0.4.dp, TetaPalette.border().copy(alpha = 0.4f))
                            .clickable {
                                val f = first
                                if (f == null) first = r to c
                                else { engine.checkWord(f, r to c); first = null; rev++ }
                            },
                        contentAlignment = Alignment.Center
                    ) { Text("${engine.grid[r][c]}", fontFamily = SpaceMonoLabelFamily, fontWeight = FontWeight.Bold, color = if (sel) TetaPalette.Ink else TetaPalette.text()) }
                }
            }
        }
        NeoBrutalistButton("New Grid", { engine.reset(); first = null; rev++ }, bgColor = TetaPalette.Mint)
        rev
    }
}

// ---------- 12. REACTION CHALLENGE ----------
@Composable
private fun PlayReactionView(onBest: (Int) -> Unit) {
    val engine = remember { ReactionChallengeEngine() }
    var phase by remember { mutableStateOf(engine.phase) }
    LaunchedEffect(phase) {
        if (phase == "WAIT") {
            delay(Random.nextLong(1400L, 3800L))
            engine.triggerGo()
            phase = engine.phase
        }
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(220.dp)
                .neoBrutalistCard(
                    fillColor = when (phase) {
                        "GO" -> TetaPalette.AcidLime
                        "WAIT" -> TetaPalette.Coral
                        "EARLY" -> TetaPalette.Amber
                        else -> TetaPalette.Mint
                    },
                    borderColor = TetaPalette.Ink,
                    shadowColor = TetaPalette.shadow(),
                    cornerRadius = 20.dp,
                    borderWidth = 2.dp,
                    shadowOffset = 4.dp
                )
                .clickable {
                    when (phase) {
                        "IDLE", "RESULT", "EARLY" -> { engine.startWaiting(); phase = engine.phase }
                        else -> {
                            val ms = engine.tap()
                            if (ms > 0) onBest(ms)
                            phase = engine.phase
                        }
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = when (phase) {
                    "WAIT" -> "WAIT FOR LIME…"
                    "GO" -> "TAP NOW!"
                    "EARLY" -> "Too early! Tap to retry"
                    "RESULT" -> "${engine.lastMs} ms\nTap to try again"
                    else -> "TAP TO START"
                },
                fontFamily = ManropeDisplayFamily,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = TetaPalette.Ink,
                textAlign = TextAlign.Center
            )
        }
        Text("Avg: ${engine.avgMs} ms  ·  Best: ${engine.bestMs} ms  ·  Runs: ${engine.history.size}", fontFamily = SpaceMonoLabelFamily, color = TetaPalette.text())
    }
}
