package ai.skydive.agent

import ai.skydive.agent.games.*
import ai.skydive.agent.mcp.TetaMcpManager
import ai.skydive.agent.ui.TetaChartType
import ai.skydive.agent.ui.TetaMessageSegment
import ai.skydive.agent.ui.evalMathExpression
import ai.skydive.agent.ui.parseTetaMessageSegments
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class TetaSkySuiteTest {

    @Test
    fun mathEvaluatorComputesAccurateFunctions() {
        val s = evalMathExpression("sin(0)", 0.0)
        assertNotNull(s)
        assertTrue(abs(s!!) < 1e-6)

        val poly = evalMathExpression("x^2 + 2*x + 1", 3.0)
        assertNotNull(poly)
        assertTrue(abs(poly!! - 16.0) < 1e-6)

        val c = evalMathExpression("cos(0)", 0.0)
        assertNotNull(c)
        assertTrue(abs(c!! - 1.0) < 1e-6)
    }

    @Test
    fun messageSegmentParserRecognizesGraphAndImage() {
        val sample = """
            Intro text
            ```graph
            {"type":"bar","title":"Scores","labels":["A","B"],"series":[{"name":"S","values":[10,20]}]}
            ```
            ![Sample](https://example.com/pic.png)
            Closing text
        """.trimIndent()
        val segs = parseTetaMessageSegments(sample)
        assertTrue(segs.any { it is TetaMessageSegment.Graph && it.spec.type == TetaChartType.BAR })
        assertTrue(segs.any { it is TetaMessageSegment.Image && it.url == "https://example.com/pic.png" })
        assertTrue(segs.count { it is TetaMessageSegment.Text } >= 2)
    }

    @Test
    fun mcpEndpointValidationWorks() {
        assertTrue(TetaMcpManager.validateEndpoint("https://mcp.example.com/v1"))
        assertTrue(TetaMcpManager.validateEndpoint("http://127.0.0.1:8080/mcp"))
        assertFalse(TetaMcpManager.validateEndpoint("ftp://invalid.example.com"))
        assertFalse(TetaMcpManager.validateEndpoint("not-a-url"))
    }

    @Test
    fun allTwelveGameEnginesInitializeAndPlay() {
        // 1. 2048
        val g2048 = Game2048Engine()
        assertEquals(0, g2048.score)
        g2048.move("L")

        // 2. Sudoku
        val sudoku = SudokuEngine()
        sudoku.newPuzzle("Easy")
        assertFalse(sudoku.solved)

        // 3. Chess
        val chess = ChessEngine()
        val pawnMoves = chess.legalMoves(6, 4) // e2 pawn
        assertEquals(2, pawnMoves.size)
        assertTrue(chess.move(6, 4, 4, 4))
        assertTrue(chess.undo())

        // 4. Snake
        val snake = SnakeEngine(10)
        val initialHead = snake.snake.first()
        snake.step()
        assertTrue(snake.snake.first() != initialHead)

        // 5. Block Puzzle
        val blocks = BlockPuzzleEngine(12, 10)
        blocks.move(1)
        blocks.rotate()
        blocks.hardDrop()
        assertFalse(blocks.gameOver)

        // 6. Minesweeper
        val mine = MinesweeperEngine(8, 8, 10)
        mine.reveal(0, 0)
        assertFalse(mine.gameOver) // first tap guaranteed safe

        // 7. Memory Match
        val mem = MemoryMatchEngine()
        assertEquals(16, mem.cards.size)

        // 8. Tic-Tac-Toe
        val ttt = TicTacToeEngine()
        assertTrue(ttt.play(4))
        assertTrue(ttt.playAi())

        // 9. Connect Four
        val c4 = ConnectFourEngine()
        assertTrue(c4.drop(3))
        assertTrue(c4.playAi())

        // 10. Sliding Puzzle
        val slide = SlidingPuzzleEngine(3)
        assertEquals(9, slide.tiles.size)
        assertTrue(0 in slide.tiles)

        // 11. Word Search
        val ws = WordSearchEngine(8)
        assertEquals(6, ws.words.size)

        // 12. Reaction Challenge
        val rx = ReactionChallengeEngine()
        rx.startWaiting()
        assertEquals(-1, rx.tap()) // early tap detected
        assertEquals("EARLY", rx.phase)
    }
}
