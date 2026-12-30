package ai.skydive.agent.games

import kotlin.math.abs
import kotlin.random.Random

// ============================================================================
// 1. 2048 ENGINE
// ============================================================================
class Game2048Engine {
    var board = Array(4) { IntArray(4) }
    var score = 0
    var gameOver = false
    var won = false

    init { reset() }

    fun reset() {
        board = Array(4) { IntArray(4) }
        score = 0; gameOver = false; won = false
        spawn(); spawn()
    }

    private fun spawn() {
        val empty = mutableListOf<Pair<Int, Int>>()
        for (r in 0..3) for (c in 0..3) if (board[r][c] == 0) empty += r to c
        if (empty.isEmpty()) return
        val (r, c) = empty[Random.nextInt(empty.size)]
        board[r][c] = if (Random.nextFloat() < 0.9f) 2 else 4
    }

    private fun slideLine(line: IntArray): Pair<IntArray, Boolean> {
        val nonZero = line.filter { it != 0 }.toMutableList()
        val res = IntArray(4)
        var out = 0; var i = 0
        while (i < nonZero.size) {
            if (i + 1 < nonZero.size && nonZero[i] == nonZero[i + 1]) {
                val merged = nonZero[i] * 2
                res[out++] = merged
                score += merged
                if (merged == 2048) won = true
                i += 2
            } else {
                res[out++] = nonZero[i++]
            }
        }
        return res to !res.contentEquals(line)
    }

    fun move(dir: String): Boolean {
        if (gameOver) return false
        var changed = false
        when (dir) {
            "L" -> for (r in 0..3) { val (n, c) = slideLine(board[r]); board[r] = n; if (c) changed = true }
            "R" -> for (r in 0..3) { val (n, c) = slideLine(board[r].reversedArray()); board[r] = n.reversedArray(); if (c) changed = true }
            "U" -> for (c in 0..3) {
                val col = IntArray(4) { board[it][c] }
                val (n, ch) = slideLine(col)
                for (r in 0..3) board[r][c] = n[r]
                if (ch) changed = true
            }
            "D" -> for (c in 0..3) {
                val col = IntArray(4) { board[3 - it][c] }
                val (n, ch) = slideLine(col)
                for (r in 0..3) board[3 - r][c] = n[r]
                if (ch) changed = true
            }
        }
        if (changed) { spawn(); checkOver() }
        return changed
    }

    private fun checkOver() {
        for (r in 0..3) for (c in 0..3) {
            if (board[r][c] == 0) return
            if (c < 3 && board[r][c] == board[r][c + 1]) return
            if (r < 3 && board[r][c] == board[r + 1][c]) return
        }
        gameOver = true
    }
}

// ============================================================================
// 2. SUDOKU ENGINE (Easy / Medium / Hard + Notes)
// ============================================================================
class SudokuEngine {
    var board = Array(9) { IntArray(9) }
    var fixed = Array(9) { BooleanArray(9) }
    var solution = Array(9) { IntArray(9) }
    var notes = Array(9) { Array(9) { mutableSetOf<Int>() } }
    var solved = false

    init { newPuzzle("Easy") }

    fun newPuzzle(difficulty: String) {
        val base = arrayOf(
            intArrayOf(5,3,4,6,7,8,9,1,2),
            intArrayOf(6,7,2,1,9,5,3,4,8),
            intArrayOf(1,9,8,3,4,2,5,6,7),
            intArrayOf(8,5,9,7,6,1,4,2,3),
            intArrayOf(4,2,6,8,5,3,7,9,1),
            intArrayOf(7,1,3,9,2,4,8,5,6),
            intArrayOf(9,6,1,5,3,7,2,8,4),
            intArrayOf(2,8,7,4,1,9,6,3,5),
            intArrayOf(3,4,5,2,8,6,1,7,9)
        )
        // Shuffle digits 1..9 to generate unique valid boards
        val perm = (1..9).shuffled()
        solution = Array(9) { r -> IntArray(9) { c -> perm[base[r][c] - 1] } }
        board = Array(9) { r -> solution[r].clone() }
        fixed = Array(9) { BooleanArray(9) { true } }
        notes = Array(9) { Array(9) { mutableSetOf() } }
        val blanks = when (difficulty) { "Hard" -> 48; "Medium" -> 38; else -> 28 }
        val cells = (0 until 81).shuffled().take(blanks)
        cells.forEach { idx ->
            val r = idx / 9; val c = idx % 9
            board[r][c] = 0; fixed[r][c] = false
        }
        solved = false
    }

    fun setCell(r: Int, c: Int, value: Int, noteMode: Boolean = false) {
        if (fixed[r][c]) return
        if (noteMode && value in 1..9) {
            if (!notes[r][c].add(value)) notes[r][c].remove(value)
            return
        }
        board[r][c] = value
        notes[r][c].clear()
        solved = (0..8).all { rr -> (0..8).all { cc -> board[rr][cc] == solution[rr][cc] } }
    }

    fun hasConflict(r: Int, c: Int): Boolean {
        val v = board[r][c]
        if (v == 0) return false
        for (i in 0..8) {
            if (i != c && board[r][i] == v) return true
            if (i != r && board[i][c] == v) return true
        }
        val br = (r / 3) * 3; val bc = (c / 3) * 3
        for (rr in br until br + 3) for (cc in bc until bc + 3) {
            if ((rr != r || cc != c) && board[rr][cc] == v) return true
        }
        return false
    }
}

// ============================================================================
// 3. CHESS ENGINE (Legal moves, Check, Checkmate, Undo, Simple AI)
// ============================================================================
class ChessEngine {
    // Uppercase = White, Lowercase = Black, '.' = Empty
    var board = Array(8) { CharArray(8) { '.' } }
    var whiteTurn = true
    var status = "White to move"
    private val history = mutableListOf<Pair<Array<CharArray>, Boolean>>()

    init { reset() }

    fun reset() {
        val start = listOf(
            "rnbqkbnr",
            "pppppppp",
            "........",
            "........",
            "........",
            "........",
            "PPPPPPPP",
            "RNBQKBNR"
        )
        board = Array(8) { r -> start[r].toCharArray() }
        whiteTurn = true
        history.clear()
        status = "White to move"
    }

    fun undo(): Boolean {
        if (history.isEmpty()) return false
        val prev = history.removeAt(history.lastIndex)
        board = prev.first
        whiteTurn = prev.second
        updateStatus()
        return true
    }

    private fun isWhite(ch: Char) = ch.isUpperCase()
    private fun inBounds(r: Int, c: Int) = r in 0..7 && c in 0..7

    private fun pseudoMoves(r: Int, c: Int, b: Array<CharArray>): List<Pair<Int, Int>> {
        val p = b[r][c]
        if (p == '.') return emptyList()
        val w = isWhite(p)
        val moves = mutableListOf<Pair<Int, Int>>()
        fun addSlide(dirs: List<Pair<Int, Int>>) {
            for ((dr, dc) in dirs) {
                var nr = r + dr; var nc = c + dc
                while (inBounds(nr, nc)) {
                    val t = b[nr][nc]
                    if (t == '.') moves += nr to nc
                    else { if (isWhite(t) != w) moves += nr to nc; break }
                    nr += dr; nc += dc
                }
            }
        }
        when (p.lowercaseChar()) {
            'p' -> {
                val dir = if (w) -1 else 1
                val startRow = if (w) 6 else 1
                if (inBounds(r + dir, c) && b[r + dir][c] == '.') {
                    moves += (r + dir) to c
                    if (r == startRow && b[r + 2 * dir][c] == '.') moves += (r + 2 * dir) to c
                }
                for (dc in listOf(-1, 1)) {
                    val nr = r + dir; val nc = c + dc
                    if (inBounds(nr, nc) && b[nr][nc] != '.' && isWhite(b[nr][nc]) != w) moves += nr to nc
                }
            }
            'n' -> listOf(-2 to -1, -2 to 1, -1 to -2, -1 to 2, 1 to -2, 1 to 2, 2 to -1, 2 to 1).forEach { (dr, dc) ->
                val nr = r + dr; val nc = c + dc
                if (inBounds(nr, nc) && (b[nr][nc] == '.' || isWhite(b[nr][nc]) != w)) moves += nr to nc
            }
            'b' -> addSlide(listOf(-1 to -1, -1 to 1, 1 to -1, 1 to 1))
            'r' -> addSlide(listOf(-1 to 0, 1 to 0, 0 to -1, 0 to 1))
            'q' -> addSlide(listOf(-1 to -1, -1 to 1, 1 to -1, 1 to 1, -1 to 0, 1 to 0, 0 to -1, 0 to 1))
            'k' -> for (dr in -1..1) for (dc in -1..1) if (dr != 0 || dc != 0) {
                val nr = r + dr; val nc = c + dc
                if (inBounds(nr, nc) && (b[nr][nc] == '.' || isWhite(b[nr][nc]) != w)) moves += nr to nc
            }
        }
        return moves
    }

    private fun cloneBoard(b: Array<CharArray>) = Array(8) { b[it].clone() }

    private fun isInCheck(white: Boolean, b: Array<CharArray>): Boolean {
        val king = if (white) 'K' else 'k'
        var kr = -1; var kc = -1
        for (r in 0..7) for (c in 0..7) if (b[r][c] == king) { kr = r; kc = c }
        if (kr == -1) return false
        for (r in 0..7) for (c in 0..7) {
            val p = b[r][c]
            if (p != '.' && isWhite(p) != white && (kr to kc) in pseudoMoves(r, c, b)) return true
        }
        return false
    }

    fun legalMoves(r: Int, c: Int): List<Pair<Int, Int>> {
        val p = board[r][c]
        if (p == '.' || isWhite(p) != whiteTurn) return emptyList()
        return pseudoMoves(r, c, board).filter { (nr, nc) ->
            val copy = cloneBoard(board)
            copy[nr][nc] = copy[r][c]
            copy[r][c] = '.'
            !isInCheck(whiteTurn, copy)
        }
    }

    fun move(fr: Int, fc: Int, tr: Int, tc: Int): Boolean {
        if ((tr to tc) !in legalMoves(fr, fc)) return false
        history += cloneBoard(board) to whiteTurn
        var piece = board[fr][fc]
        if (piece == 'P' && tr == 0) piece = 'Q'
        if (piece == 'p' && tr == 7) piece = 'q'
        board[tr][tc] = piece
        board[fr][fc] = '.'
        whiteTurn = !whiteTurn
        updateStatus()
        return true
    }

    fun playAiMove(): Boolean {
        val all = mutableListOf<Pair<Pair<Int, Int>, Pair<Int, Int>>>()
        for (r in 0..7) for (c in 0..7) {
            val p = board[r][c]
            if (p != '.' && isWhite(p) == whiteTurn) {
                legalMoves(r, c).forEach { to -> all += (r to c) to to }
            }
        }
        if (all.isEmpty()) return false
        // Prefer captures
        val capture = all.firstOrNull { (_, to) -> board[to.first][to.second] != '.' }
        val chosen = capture ?: all[Random.nextInt(all.size)]
        return move(chosen.first.first, chosen.first.second, chosen.second.first, chosen.second.second)
    }

    private fun updateStatus() {
        val hasMoves = (0..7).any { r -> (0..7).any { c -> legalMoves(r, c).isNotEmpty() } }
        val inCheck = isInCheck(whiteTurn, board)
        val side = if (whiteTurn) "White" else "Black"
        status = when {
            !hasMoves && inCheck -> "Checkmate! ${if (whiteTurn) "Black" else "White"} wins"
            !hasMoves -> "Stalemate"
            inCheck -> "$side is in check"
            else -> "$side to move"
        }
    }
}

// ============================================================================
// 4. SNAKE ENGINE
// ============================================================================
class SnakeEngine(val size: Int = 14) {
    var snake = mutableListOf<Pair<Int, Int>>()
    var dir = 0 to 1
    var food = 0 to 0
    var score = 0
    var gameOver = false

    init { reset() }

    fun reset() {
        snake = mutableListOf(size / 2 to size / 2, size / 2 to size / 2 - 1)
        dir = 0 to 1; score = 0; gameOver = false
        spawnFood()
    }

    fun setDirection(dr: Int, dc: Int) {
        if (dr == -dir.first && dc == -dir.second) return
        dir = dr to dc
    }

    private fun spawnFood() {
        val free = mutableListOf<Pair<Int, Int>>()
        for (r in 0 until size) for (c in 0 until size) if ((r to c) !in snake) free += r to c
        if (free.isNotEmpty()) food = free[Random.nextInt(free.size)]
    }

    fun step() {
        if (gameOver) return
        val head = snake.first()
        val next = (head.first + dir.first) to (head.second + dir.second)
        if (next.first !in 0 until size || next.second !in 0 until size || next in snake) {
            gameOver = true; return
        }
        snake.add(0, next)
        if (next == food) { score += 10; spawnFood() }
        else snake.removeAt(snake.lastIndex)
    }
}

// ============================================================================
// 5. BLOCK PUZZLE (TETRIS-STYLE) ENGINE
// ============================================================================
class BlockPuzzleEngine(val rows: Int = 16, val cols: Int = 10) {
    var grid = Array(rows) { IntArray(cols) }
    var score = 0
    var linesCleared = 0
    var gameOver = false

    private val shapes = listOf(
        listOf(0 to 0, 0 to 1, 0 to 2, 0 to 3), // I
        listOf(0 to 0, 0 to 1, 1 to 0, 1 to 1), // O
        listOf(0 to 1, 1 to 0, 1 to 1, 1 to 2), // T
        listOf(0 to 0, 1 to 0, 1 to 1, 1 to 2), // J
        listOf(0 to 2, 1 to 0, 1 to 1, 1 to 2), // L
        listOf(0 to 1, 0 to 2, 1 to 0, 1 to 1), // S
        listOf(0 to 0, 0 to 1, 1 to 1, 1 to 2)  // Z
    )
    var piece: List<Pair<Int, Int>> = emptyList()
    var pr = 0; var pc = 3; var pColor = 1

    init { reset() }

    fun reset() {
        grid = Array(rows) { IntArray(cols) }
        score = 0; linesCleared = 0; gameOver = false
        spawn()
    }

    private fun spawn() {
        val idx = Random.nextInt(shapes.size)
        piece = shapes[idx]; pColor = idx + 1; pr = 0; pc = 3
        if (!fits(piece, pr, pc)) gameOver = true
    }

    private fun fits(p: List<Pair<Int, Int>>, r: Int, c: Int): Boolean =
        p.all { (dr, dc) ->
            val nr = r + dr; val nc = c + dc
            nr in 0 until rows && nc in 0 until cols && grid[nr][nc] == 0
        }

    fun move(dc: Int) { if (!gameOver && fits(piece, pr, pc + dc)) pc += dc }

    fun rotate() {
        if (gameOver) return
        val rot = piece.map { (r, c) -> c to (2 - r) }
        if (fits(rot, pr, pc)) piece = rot
    }

    fun hardDrop() {
        while (!gameOver && fits(piece, pr + 1, pc)) pr++
        tick()
    }

    fun tick() {
        if (gameOver) return
        if (fits(piece, pr + 1, pc)) { pr++; return }
        piece.forEach { (dr, dc) -> grid[pr + dr][pc + dc] = pColor }
        val kept = grid.filter { row -> row.any { it == 0 } }.toMutableList()
        val cleared = rows - kept.size
        if (cleared > 0) {
            linesCleared += cleared
            score += cleared * cleared * 100
            repeat(cleared) { kept.add(0, IntArray(cols)) }
            grid = kept.toTypedArray()
        }
        spawn()
    }
}

// ============================================================================
// 6. MINESWEEPER ENGINE
// ============================================================================
class MinesweeperEngine(val rows: Int = 9, val cols: Int = 9, val mineCount: Int = 10) {
    var mines = Array(rows) { BooleanArray(cols) }
    var revealed = Array(rows) { BooleanArray(cols) }
    var flagged = Array(rows) { BooleanArray(cols) }
    var placed = false
    var gameOver = false
    var won = false

    init { reset() }

    fun reset() {
        mines = Array(rows) { BooleanArray(cols) }
        revealed = Array(rows) { BooleanArray(cols) }
        flagged = Array(rows) { BooleanArray(cols) }
        placed = false; gameOver = false; won = false
    }

    private fun placeMines(safeR: Int, safeC: Int) {
        val candidates = (0 until rows * cols).map { it / cols to it % cols }
            .filter { (r, c) -> r != safeR || c != safeC }.shuffled()
        candidates.take(mineCount).forEach { (r, c) -> mines[r][c] = true }
        placed = true
    }

    fun adjacentMines(r: Int, c: Int): Int {
        var count = 0
        for (dr in -1..1) for (dc in -1..1) {
            val nr = r + dr; val nc = c + dc
            if (nr in 0 until rows && nc in 0 until cols && mines[nr][nc]) count++
        }
        return count
    }

    fun toggleFlag(r: Int, c: Int) {
        if (!revealed[r][c] && !gameOver && !won) flagged[r][c] = !flagged[r][c]
    }

    fun reveal(r: Int, c: Int) {
        if (gameOver || won || revealed[r][c] || flagged[r][c]) return
        if (!placed) placeMines(r, c)
        if (mines[r][c]) { revealed[r][c] = true; gameOver = true; return }
        val stack = ArrayDeque<Pair<Int, Int>>()
        stack.add(r to c)
        while (stack.isNotEmpty()) {
            val (cr, cc) = stack.removeLast()
            if (cr !in 0 until rows || cc !in 0 until cols || revealed[cr][cc]) continue
            revealed[cr][cc] = true
            if (adjacentMines(cr, cc) == 0) {
                for (dr in -1..1) for (dc in -1..1) stack.add(cr + dr to cc + dc)
            }
        }
        val unrevealedSafe = (0 until rows).sumOf { rr -> (0 until cols).count { cc -> !mines[rr][cc] && !revealed[rr][cc] } }
        if (unrevealedSafe == 0) won = true
    }
}

// ============================================================================
// 7. MEMORY MATCH ENGINE
// ============================================================================
class MemoryMatchEngine {
    val symbols = listOf("∅","★","◆","▲","●","■","✦","☀")
    var cards = mutableListOf<String>()
    var matched = BooleanArray(16)
    var firstIdx: Int? = null
    var secondIdx: Int? = null
    var moves = 0
    var won = false

    init { reset() }

    fun reset() {
        cards = (symbols + symbols).shuffled().toMutableList()
        matched = BooleanArray(16)
        firstIdx = null; secondIdx = null; moves = 0; won = false
    }

    fun flip(idx: Int): Boolean {
        if (matched[idx] || idx == firstIdx || secondIdx != null) return false
        if (firstIdx == null) { firstIdx = idx; return false }
        secondIdx = idx; moves++
        if (cards[firstIdx!!] == cards[idx]) {
            matched[firstIdx!!] = true; matched[idx] = true
            firstIdx = null; secondIdx = null
            won = matched.all { it }
            return false
        }
        return true // caller delays then calls clearMismatch()
    }

    fun clearMismatch() { firstIdx = null; secondIdx = null }
}

// ============================================================================
// 8. TIC-TAC-TOE ENGINE (2P + Minimax AI)
// ============================================================================
class TicTacToeEngine {
    var board = Array(9) { ' ' }
    var xTurn = true
    var winner: Char? = null

    private val wins = listOf(
        listOf(0,1,2), listOf(3,4,5), listOf(6,7,8),
        listOf(0,3,6), listOf(1,4,7), listOf(2,5,8),
        listOf(0,4,8), listOf(2,4,6)
    )

    fun reset() { board = Array(9) { ' ' }; xTurn = true; winner = null }

    fun checkWinner(b: Array<Char>): Char? {
        wins.forEach { (a, c, d) ->
            if (b[a] != ' ' && b[a] == b[c] && b[c] == b[d]) return b[a]
        }
        return if (b.none { it == ' ' }) 'D' else null
    }

    fun play(idx: Int): Boolean {
        if (winner != null || board[idx] != ' ') return false
        board[idx] = if (xTurn) 'X' else 'O'
        xTurn = !xTurn
        winner = checkWinner(board)
        return true
    }

    fun playAi(): Boolean {
        if (winner != null) return false
        val best = (0..8).filter { board[it] == ' ' }.maxByOrNull { idx ->
            board[idx] = 'O'
            val sc = minimax(board, false)
            board[idx] = ' '
            sc
        } ?: return false
        return play(best)
    }

    private fun minimax(b: Array<Char>, isMax: Boolean): Int {
        return when (checkWinner(b)) {
            'O' -> 10; 'X' -> -10; 'D' -> 0
            else -> {
                val empty = (0..8).filter { b[it] == ' ' }
                if (isMax) empty.maxOf { i -> b[i] = 'O'; val v = minimax(b, false); b[i] = ' '; v }
                else empty.minOf { i -> b[i] = 'X'; val v = minimax(b, true); b[i] = ' '; v }
            }
        }
    }
}

// ============================================================================
// 9. CONNECT FOUR ENGINE
// ============================================================================
class ConnectFourEngine {
    val rows = 6; val cols = 7
    var board = Array(rows) { IntArray(cols) } // 0=empty, 1=P1, 2=P2/AI
    var turn = 1
    var winner = 0

    fun reset() { board = Array(rows) { IntArray(cols) }; turn = 1; winner = 0 }

    fun drop(col: Int): Boolean {
        if (winner != 0 || col !in 0 until cols) return false
        for (r in rows - 1 downTo 0) {
            if (board[r][col] == 0) {
                board[r][col] = turn
                if (checkWin(r, col, turn)) winner = turn
                else if (board[0].all { it != 0 }) winner = 3 // draw
                else turn = if (turn == 1) 2 else 1
                return true
            }
        }
        return false
    }

    fun playAi(): Boolean {
        val valid = (0 until cols).filter { board[0][it] == 0 }
        if (valid.isEmpty()) return false
        val col = valid.sortedBy { abs(it - 3) }.first()
        return drop(col)
    }

    private fun checkWin(r: Int, c: Int, p: Int): Boolean {
        val dirs = listOf(0 to 1, 1 to 0, 1 to 1, 1 to -1)
        return dirs.any { (dr, dc) ->
            var cnt = 1
            for (s in listOf(-1, 1)) {
                var nr = r + dr * s; var nc = c + dc * s
                while (nr in 0 until rows && nc in 0 until cols && board[nr][nc] == p) {
                    cnt++; nr += dr * s; nc += dc * s
                }
            }
            cnt >= 4
        }
    }
}

// ============================================================================
// 10. SLIDING PUZZLE ENGINE (3x3 / 4x4 solvable shuffles)
// ============================================================================
class SlidingPuzzleEngine(val size: Int = 3) {
    var tiles = IntArray(size * size)
    var moves = 0
    var solved = false

    init { reset() }

    fun reset() {
        tiles = IntArray(size * size) { if (it == size * size - 1) 0 else it + 1 }
        moves = 0
        // Perform random legal moves from solved state so every shuffle is guaranteed solvable
        repeat(80) {
            val z = tiles.indexOf(0)
            val zr = z / size; val zc = z % size
            val nbs = listOf(zr - 1 to zc, zr + 1 to zc, zr to zc - 1, zr to zc + 1)
                .filter { (r, c) -> r in 0 until size && c in 0 until size }
            val (nr, nc) = nbs[Random.nextInt(nbs.size)]
            val idx = nr * size + nc
            tiles[z] = tiles[idx]; tiles[idx] = 0
        }
        solved = false
    }

    fun tap(idx: Int): Boolean {
        val z = tiles.indexOf(0)
        val r1 = idx / size; val c1 = idx % size
        val r2 = z / size; val c2 = z % size
        if (abs(r1 - r2) + abs(c1 - c2) != 1) return false
        tiles[z] = tiles[idx]; tiles[idx] = 0; moves++
        solved = (0 until size * size - 1).all { tiles[it] == it + 1 } && tiles.last() == 0
        return true
    }
}

// ============================================================================
// 11. WORD SEARCH ENGINE
// ============================================================================
class WordSearchEngine(val size: Int = 8) {
    val words = listOf("KOTLIN", "SKY", "VOID", "GRAPH", "AGENT", "TETA")
    var grid = Array(size) { CharArray(size) { 'A' } }
    var found = mutableSetOf<String>()
    private val locations = mutableMapOf<String, Pair<Pair<Int, Int>, Pair<Int, Int>>>()

    init { reset() }

    fun reset() {
        grid = Array(size) { CharArray(size) { ' ' } }
        found.clear(); locations.clear()
        val dirs = listOf(0 to 1, 1 to 0, 1 to 1)
        words.forEach { w ->
            var placed = false
            for (attempt in 0..80) {
                val (dr, dc) = dirs[Random.nextInt(dirs.size)]
                val r = Random.nextInt(size); val c = Random.nextInt(size)
                val endR = r + dr * (w.length - 1); val endC = c + dc * (w.length - 1)
                if (endR !in 0 until size || endC !in 0 until size) continue
                if (w.indices.all { i -> val ch = grid[r + dr * i][c + dc * i]; ch == ' ' || ch == w[i] }) {
                    w.indices.forEach { i -> grid[r + dr * i][c + dc * i] = w[i] }
                    locations[w] = (r to c) to (endR to endC)
                    placed = true; break
                }
            }
            if (!placed) locations[w] = (0 to 0) to (0 to 0)
        }
        val letters = "ABCDEFGHIJKLMNOPQRSTUVWXYZ"
        for (r in 0 until size) for (c in 0 until size) {
            if (grid[r][c] == ' ') grid[r][c] = letters[Random.nextInt(letters.length)]
        }
    }

    fun checkWord(a: Pair<Int, Int>, b: Pair<Int, Int>): String? {
        for ((w, loc) in locations) {
            if ((loc.first == a && loc.second == b) || (loc.first == b && loc.second == a)) {
                found += w; return w
            }
        }
        return null
    }
}

// ============================================================================
// 12. REACTION CHALLENGE ENGINE
// ============================================================================
class ReactionChallengeEngine {
    var phase = "IDLE" // IDLE | WAIT | GO | RESULT | EARLY
    var goTimeMs = 0L
    var lastMs = 0
    val history = mutableListOf<Int>()
    val avgMs: Int get() = if (history.isEmpty()) 0 else history.average().toInt()
    val bestMs: Int get() = history.minOrNull() ?: 0

    fun startWaiting() { phase = "WAIT" }
    fun triggerGo() { phase = "GO"; goTimeMs = System.currentTimeMillis() }
    fun tap(): Int {
        return when (phase) {
            "WAIT" -> { phase = "EARLY"; -1 }
            "GO" -> {
                lastMs = (System.currentTimeMillis() - goTimeMs).toInt().coerceAtLeast(1)
                history += lastMs
                phase = "RESULT"
                lastMs
            }
            else -> 0
        }
    }
}
