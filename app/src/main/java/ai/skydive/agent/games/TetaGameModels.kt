package ai.skydive.agent.games

import android.content.Context

enum class TetaGameCategory(val label: String) {
    ALL("All"),
    PUZZLE("Puzzle"),
    STRATEGY("Strategy"),
    ARCADE("Arcade"),
    WORD("Word"),
    REFLEX("Reflex")
}

enum class TetaGameId(
    val title: String,
    val category: TetaGameCategory,
    val description: String,
    val instructions: String,
    val recentlyAdded: Boolean = false
) {
    GAME_2048(
        "2048",
        TetaGameCategory.PUZZLE,
        "Slide and merge matching numbered tiles to reach 2048.",
        "Use directional buttons to slide tiles. Equal numbers merge into their sum."
    ),
    SUDOKU(
        "Sudoku",
        TetaGameCategory.PUZZLE,
        "Classic 9×9 logic puzzle with Easy/Medium/Hard & Notes mode.",
        "Fill every row, column, and 3×3 box with digits 1–9 without repeating."
    ),
    CHESS(
        "Chess",
        TetaGameCategory.STRATEGY,
        "Play legal chess with check, checkmate, undo & AI opponent.",
        "Tap a piece to see legal destination squares, then tap a target square to move."
    ),
    SNAKE(
        "Snake",
        TetaGameCategory.ARCADE,
        "Classic arcade snake with growing body & speed levels.",
        "Steer with the D-pad, eat food squares, and avoid walls or your own tail."
    ),
    BLOCK_PUZZLE(
        "Block Puzzle",
        TetaGameCategory.ARCADE,
        "Falling tetrominoes with rotation, line clears & scoring.",
        "Move left/right, rotate, or hard-drop pieces to clear full horizontal rows."
    ),
    MINESWEEPER(
        "Minesweeper",
        TetaGameCategory.PUZZLE,
        "Safe first-tap grid logic puzzle with flags & flood fill.",
        "Tap to reveal cells. Toggle Flag mode to mark suspected mines."
    ),
    MEMORY_MATCH(
        "Memory Match",
        TetaGameCategory.PUZZLE,
        "Flip cards to match identical pairs in minimal moves.",
        "Tap two cards to reveal them. Matched pairs stay open until all are cleared."
    ),
    TIC_TAC_TOE(
        "Tic-Tac-Toe",
        TetaGameCategory.STRATEGY,
        "Play 2-player local or vs. unbeatable Minimax AI.",
        "Place 3 matching marks in a row, column, or diagonal to win."
    ),
    CONNECT_FOUR(
        "Connect Four",
        TetaGameCategory.STRATEGY,
        "Drop discs in 7 columns for 2P or AI opponent.",
        "Tap any column to drop your disc. First to connect 4 in a line wins."
    ),
    SLIDING_PUZZLE(
        "Sliding Puzzle",
        TetaGameCategory.PUZZLE,
        "Classic numbered tile puzzle with solvable shuffles.",
        "Tap a tile adjacent to the empty space to slide it into numerical order.",
        recentlyAdded = true
    ),
    WORD_SEARCH(
        "Word Search",
        TetaGameCategory.WORD,
        "Find hidden tech & science words inside a generated letter grid.",
        "Tap start and end letters of a hidden word in any row, column, or diagonal.",
        recentlyAdded = true
    ),
    REACTION_CHALLENGE(
        "Reaction Challenge",
        TetaGameCategory.REFLEX,
        "Measure your visual reaction speed safely with avg & best ms.",
        "Wait for the panel to turn Acid Lime, then tap immediately.",
        recentlyAdded = true
    )
}

/**
 * Local offline persistence for Game Center: high scores, favorites, recently played, mute toggle.
 */
object TetaGameStore {
    private const val PREFS = "teta_game_center_v1"

    fun highScore(context: Context, id: TetaGameId): Int =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt("hs_${id.name}", 0)

    fun saveHighScore(context: Context, id: TetaGameId, score: Int, lowerIsBetter: Boolean = false) {
        val sp = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val cur = sp.getInt("hs_${id.name}", 0)
        val shouldUpdate = if (lowerIsBetter) (score > 0 && (cur == 0 || score < cur)) else (score > cur)
        if (shouldUpdate) sp.edit().putInt("hs_${id.name}", score).apply()
    }

    fun favorites(context: Context): Set<TetaGameId> =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString("favorites", "").orEmpty()
            .split(',').mapNotNull { runCatching { TetaGameId.valueOf(it) }.getOrNull() }.toSet()

    fun toggleFavorite(context: Context, id: TetaGameId): Set<TetaGameId> {
        val set = favorites(context).toMutableSet()
        if (!set.add(id)) set.remove(id)
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString("favorites", set.joinToString(",") { it.name }).apply()
        return set
    }

    fun recentlyPlayed(context: Context): List<TetaGameId> =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString("recent", "").orEmpty()
            .split(',').mapNotNull { runCatching { TetaGameId.valueOf(it) }.getOrNull() }

    fun markPlayed(context: Context, id: TetaGameId): List<TetaGameId> {
        val list = (listOf(id) + recentlyPlayed(context).filterNot { it == id }).take(6)
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString("recent", list.joinToString(",") { it.name }).apply()
        return list
    }

    fun isMuted(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean("muted", false)

    fun setMuted(context: Context, muted: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean("muted", muted).apply()
    }

    /**
     * Read-only Teta(∅)-Sky AI Hint helper — never mutates game state.
     */
    fun buildAiHintForGame(id: TetaGameId, statusSummary: String): String = when (id) {
        TetaGameId.GAME_2048 -> "Keep your highest tile anchored in one corner (e.g. bottom-left) and avoid pressing the opposite direction unless forced. State: $statusSummary"
        TetaGameId.SUDOKU -> "Scan for naked singles first: pick a digit that already appears 6+ times and check intersecting 3×3 boxes. State: $statusSummary"
        TetaGameId.CHESS -> "Control the center four squares, develop knights before bishops, and double-check that your king has no hanging tactical checks. State: $statusSummary"
        TetaGameId.SNAKE -> "Follow a sweeping zigzag lane along the walls so you never box off your tail as you grow longer. State: $statusSummary"
        TetaGameId.BLOCK_PUZZLE -> "Keep the right or left column open for an I-piece Tetris clear, and avoid creating 1-wide deep wells. State: $statusSummary"
        TetaGameId.MINESWEEPER -> "When a '1' touches only one unrevealed neighbor, that cell is guaranteed to be a mine. Flag it, then clear adjacent safe cells. State: $statusSummary"
        TetaGameId.MEMORY_MATCH -> "Anchor your visual memory row-by-row from top-left to bottom-right instead of guessing randomly. State: $statusSummary"
        TetaGameId.TIC_TAC_TOE -> "Claim the center first; if the opponent takes it, respond with a corner and watch for forks. State: $statusSummary"
        TetaGameId.CONNECT_FOUR -> "Prioritize the center column (column 4) — it participates in the highest number of horizontal and diagonal 4-in-a-row lines. State: $statusSummary"
        TetaGameId.SLIDING_PUZZLE -> "Solve row-by-row from the top down; leave the last two tiles of each row rotating together as a pair. State: $statusSummary"
        TetaGameId.WORD_SEARCH -> "Scan for the rarest letter in the target word (like Q, Z, X, K) before tracing directions. State: $statusSummary"
        TetaGameId.REACTION_CHALLENGE -> "Relax your hand slightly above the panel and focus on the color shift rather than counting down. State: $statusSummary"
    }
}
