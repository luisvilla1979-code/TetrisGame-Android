package com.tetris.game.core.game

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.Serializable

/** Horizontal movement directions. */
enum class Direction { LEFT, RIGHT }

/** Result of a rotation attempt. */
enum class RotationResult { SUCCEEDED, FAILED }

/** Result of a move attempt. */
@kotlinx.serialization.Serializable
enum class MoveResult { SUCCEEDED, BLOCKED }

/** Result of a drop attempt. */
enum class DropResult { MOVED, DROPPED, STUCK }

/** Result of a hold attempt. */
enum class HoldResult { HELD, CANNOT_HOLD }

/**
 * Immutable snapshot of the game published via [StateFlow].
 * UI-facing: contains everything a renderer needs.
 */
@Serializable
data class GameState(
    val score: Int = 0,
    val level: Int = 1,
    val lines: Int = 0,
    val highScore: Int = 0,
    val combo: Int = 0,
    val isPaused: Boolean = false,
    val isGameOver: Boolean = false,
    val isFinished: Boolean = false,
    val currentPiece: Piece? = null,
    val nextPieces: List<PieceType> = emptyList(),
    val holdPiece: PieceType? = null,
    val canHold: Boolean = true,
    val ghostY: Int = 0,
    val board: List<List<CellType>> = emptyList(),
    val boardPieceTypes: List<List<PieceType?>> = emptyList(),
    val lastMoveType: MoveType = MoveType.NONE,
    val lastMoveResult: MoveResult = MoveResult.SUCCEEDED,
    val message: String? = null,
    val clearedRows: List<Int> = emptyList(),
    val lastTSpin: Boolean = false,
    val lastTSpinBackToBack: Boolean = false,
    val isCelebrating: Boolean = false,
    val levelGoal: Int = LINES_PER_LEVEL_DEFAULT,
    val lastGarbageRows: Int = 0,
    val activePreset: String = "default",
    val gameVersion: String = "1.0.0",
    // RC7: fase actual (1-5), vuelta (1+), y disponibilidad de CONTINUAR.
    val phase: Int = 1,
    val vuelta: Int = 1,
    // RC8: créditos arcade (Fácil=3, Normal=2, Difícil=1). Se consumen al CONTINUAR.
    val credits: Int = 0,
    // RC8.3: true cuando el cambio de nivel implica cambio de fase (5→6, 10→11, etc.).
    val isPhaseTransition: Boolean = false
) {
    companion object {
        private const val LINES_PER_LEVEL_DEFAULT = LevelSystem.LINES_PER_LEVEL

        fun initial(): GameState = GameState(board = emptyBoard())

        private fun emptyBoard(): List<List<CellType>> =
            List(Board.BOARD_COLUMNS) { List(Board.BOARD_ROWS) { CellType.EMPTY } }
    }
}

/** Move types recorded in [GameState.lastMoveType]. */
@Serializable
enum class MoveType {
    NONE, LEFT, RIGHT, SOFT_DROP, HARD_DROP, ROTATE_CW, ROTATE_CCW, HOLD, SPAWN, CLEAR_LINES
}

/**
 * Complete Tetris game engine.
 *
 * Mechanics implemented:
 * - 10x20 board with hidden top rows (spawn area)
 * - SRS rotations with official wall kicks (CW/CCW)
 * - 7-bag randomizer with 3-piece preview
 * - Hold with one swap per piece
 * - Ghost piece projection
 * - Soft drop (+1/cell), hard drop (+2/cell)
 * - Guideline scoring: 100/300/500/800 x level, T-spin 400/800/1200/1600,
 *   combo bonus 50 x combo x level, back-to-back x1.5
 * - Level = lines/10 + 1; gravity speeds up per level
 * - Lock-out detection (game over if a piece locks above the visible area)
 *
 * Threading: the engine itself is not thread-safe; drive it from a single
 * coroutine (the ViewModel). All state changes flow through [gameStateFlow].
 */
class GameEngine {

    // ------------------------------------------------------------------ state

    private var board = Board()
    private var currentPiece: Piece? = null
    private var nextPieces: MutableList<PieceType> = mutableListOf()
    private var holdPiece: PieceType? = null
    private var canHold = true
    private var heldThisDrop = false

    private var score = 0
    private var level = 1
    private var lines = 0

    /** Nivel inicial de la partida (RC7.x: 1, 5, 10, 15, 20, 25). */
    private var startingLevel = 1

    /** Vuelta actual (RC7): 1 = primera; al ganar en el 25 se pasa a la 2. */
    private var vuelta = 1

    /**
     * RC8: créditos arcade; se inicializan según dificultad al empezar partida:
     * Fácil=3, Normal=2, Difícil=1. Se consumen al pulsar CONTINUAR.
     * Nunca se regeneran durante la partida (ni por subir nivel, fase, o vuelta).
     */
    private var credits = 0

    /** Factor de velocidad base según dificultad (1f = Normal). Ver [setSpeedFactor]. */
    private var speedFactor = 1f
    private var highScore = 0
    private var combo = 0
    private var backToBack = false

    private var isPaused = false
    private var isGameOver = false
    private var isFinished = false
    private var isCelebrating = false

    /** RC8.3: flag para que la UI diferencie celebración de fase vs subida normal. */
    private var isPhaseTransition = false

    private var lastMoveType = MoveType.NONE
    private var lastRotationWasTSpinSetup = false
    private var lastTSpin = false
    private var lastTSpinBackToBack = false
    private var lastClearedRows: List<Int> = emptyList()

    /** Semilla aleatoria de la partida (patrones de basura deterministas). */
    private var gameSeed = 0L

    /** Filas de basura inyectadas en el último bloqueo (para la UI). */
    private var lastGarbageRows = 0

    private var randomizer = BagRandomizer()

    /** Semilla fija del 7-bag para tests deterministas (null = aleatoria). */
    private var fixedRandomizerSeed: Long? = null

    /**
     * Fija la semilla del 7-bag (solo tests): con ella, cada partida nueva
     * (startGame/continueGame) usa la MISMA secuencia de piezas, haciendo
     * deterministas los tests que conducen el motor con un bot.
     */
    fun setFixedRandomizerSeed(seed: Long) {
        fixedRandomizerSeed = seed
    }

    private val gameStateFlow = MutableStateFlow(GameState.initial())

    /** Observable game state. */
    fun getStateFlow(): StateFlow<GameState> = gameStateFlow

    /** Latest state snapshot. */
    fun getGameState(): GameState = gameStateFlow.value

    /** Current gravity interval in ms. */
    fun getGravity(): Long = gravityForLevel(level)

    /**
     * Factor de velocidad base (dificultad, ver [LevelSystem.difficultyFactor]).
     * Escala la gravedad como constante multiplicativa sin alterar la curva
     * de progresión entre niveles. Se fija al iniciar partida.
     */
    fun setSpeedFactor(factor: Float) {
        speedFactor = factor
    }

    // ------------------------------------------------------------- lifecycle

    /**
     * Start a fresh game.
     *
     * @param startLevel nivel inicial (RC7.x: 1, 5, 10, 15, 20, 25).
     *   1 = tablero vacío sin bloques; los demás colocan los Starter Blocks
     *   de la fase correspondiente y usan la velocidad de ese nivel.
     * @param vuelta vuelta de la partida (RC7): 1 = primera; las siguientes
     *   arrancan en el nivel 1 con velocidad global ligeramente mayor.
     */
    fun startGame(startLevel: Int = 1, vuelta: Int = 1, difficulty: Int = 1) {
        if (StarterBlocksDebug.enabled) StarterBlocksDebug.reset()
        board = Board()
        score = 0
        level = startLevel.coerceIn(1, LevelSystem.MAX_LEVEL)
        lines = 0
        combo = 0
        backToBack = false
        holdPiece = null
        canHold = true
        heldThisDrop = false
        isPaused = false
        isGameOver = false
        isFinished = false
        isCelebrating = false
        lastMoveType = MoveType.NONE
        lastRotationWasTSpinSetup = false
        lastTSpin = false
        lastTSpinBackToBack = false
        lastClearedRows = emptyList()
        startingLevel = level
        this.vuelta = vuelta.coerceAtLeast(1)
        // RC8: créditos iniciales según dificultad. No se regeneran.
        credits = when (difficulty) { 0 -> 3; 1 -> 2; else -> 1 }
        gameSeed = System.nanoTime()
        if (StarterBlocksDebug.enabled) {
            StarterBlocksDebug.log("startGame: seed=$gameSeed startLevel=$startLevel vuelta=$vuelta")
        }
        lastGarbageRows = 0
        randomizer = fixedRandomizerSeed?.let { BagRandomizer(it) } ?: BagRandomizer()

        nextPieces = mutableListOf(
            randomizer.next(), randomizer.next(), randomizer.next()
        )
        spawnNextPiece()

        // Starter Blocks de la fase del nivel inicial (RC7.x): nivel 1 = sin
        // bloques; 5/10/15/20/25 = patrón diseñado de su fase.
        if (level > 1) {
            val phase = LevelSystem.phaseForLevel(level)
            val typed = StarterBlocks.typedPatternForPhase(phase)
            board.placeStarterBlocksTyped(typed)
        }
        publish()
    }

    /** Nivel inicial de la partida actual (RC7.x). */
    fun getStartingLevel(): Int = startingLevel

    /** Vuelta actual (RC7). */
    fun getVuelta(): Int = vuelta

    /** True si el jugador tiene créditos para CONTINUAR (RC8). */
    fun isContinueAvailable(): Boolean = credits > 0

    /**
     * RC8: renuncia al CONTINUAR pendiente (el jugador elige NUEVA PARTIDA desde
     * el overlay de Game Over). NO consume créditos — solo cierra definitivamente
     * la partida actual evaluando si la puntuación entra en el Top 10.
     */
    fun declineContinue() {
        if (isGameOver) {
            publish()
        }
    }

    /**
     * RC8: CONTINUAR tras Game Over — consume 1 CRÉDITO arcade.
     * Reinicia el tablero con los Starter Blocks de la fase actual; conserva
     * puntuación, líneas, nivel, fase, vuelta, dificultad, velocidad y créditos
     * restantes. Solo disponible si quedan créditos (>0).
     */
    fun continueGame(): Boolean {
        val state = gameStateFlow.value
        if (!state.isGameOver || credits <= 0 || state.isFinished) return false
        if (state.isCelebrating) return false

        // Consumir un crédito.
        credits--
        // Tablero nuevo: vacío + Starter Blocks de la fase actual.
        board.clear()
        val phase = LevelSystem.phaseForLevel(level)
        val typed = StarterBlocks.typedPatternForPhase(phase)
        board.placeStarterBlocksTyped(typed)

        // Pieza nueva; siguiente pieza si es necesario (cola regenerada).
        randomizer = fixedRandomizerSeed?.let { BagRandomizer(it) } ?: BagRandomizer()
        nextPieces = mutableListOf(
            randomizer.next(), randomizer.next(), randomizer.next()
        )
        currentPiece = null
        spawnNextPiece()

        // Se conserva: score, lines, level, vuelta, speedFactor, holdPiece.
        combo = 0
        backToBack = false
        canHold = true
        heldThisDrop = false
        isPaused = false
        isGameOver = false
        isCelebrating = false
        lastMoveType = MoveType.NONE
        lastRotationWasTSpinSetup = false
        lastTSpin = false
        lastTSpinBackToBack = false
        lastClearedRows = emptyList()
        lastGarbageRows = 0
        publish()
        return true
    }

    /** Pause or resume the game. */
    fun togglePause() {
        if (isGameOver || isFinished || isCelebrating) return
        isPaused = !isPaused
        publish()
    }

    /**
     * Activa/desactiva el modo celebración de subida de nivel.
     * Mientras está activo, todas las operaciones de pieza quedan bloqueadas.
     */
    fun setCelebrating(value: Boolean) {
        if (isGameOver || isFinished) return
        isCelebrating = value
        if (!value) isPhaseTransition = false
        publish()
    }

    // ------------------------------------------------------------- piece ops

    /** Move the current piece one cell horizontally. */
    fun move(direction: Direction): MoveResult {
        if (isPaused || isGameOver || isCelebrating) return MoveResult.BLOCKED
        val piece = currentPiece ?: return MoveResult.BLOCKED
        val dx = if (direction == Direction.LEFT) -1 else 1

        if (board.canPlace(piece, dx, 0)) {
            currentPiece = piece.at(piece.x + dx, piece.y)
            lastMoveType = if (direction == Direction.LEFT) MoveType.LEFT else MoveType.RIGHT
            lastRotationWasTSpinSetup = false
            publish()
            return MoveResult.SUCCEEDED
        }
        return MoveResult.BLOCKED
    }

    /**
     * Rotate the current piece. [cw] = true rotates clockwise, false CCW.
     * Applies official SRS wall kicks.
     */
    fun rotate(cw: Boolean): RotationResult {
        if (isPaused || isGameOver || isCelebrating) return RotationResult.FAILED
        val piece = currentPiece ?: return RotationResult.FAILED

        val to = if (cw) piece.rotation.rotatedCW() else piece.rotation.rotatedCCW()
        val kicks = SRSSystem.getWallKicks(piece.type, piece.rotation, to)

        for (kick in kicks) {
            val candidate = Piece(piece.type, to, piece.x + kick.x, piece.y + kick.y)
            if (board.canPlace(candidate)) {
                currentPiece = candidate
                lastMoveType = if (cw) MoveType.ROTATE_CW else MoveType.ROTATE_CCW
                lastRotationWasTSpinSetup = true
                publish()
                return RotationResult.SUCCEEDED
            }
        }
        lastRotationWasTSpinSetup = false
        return RotationResult.FAILED
    }

    /** Soft drop: move down one cell, +1 point. */
    fun softDrop(): DropResult {
        if (isPaused || isGameOver || isCelebrating) return DropResult.STUCK
        val piece = currentPiece ?: return DropResult.STUCK

        if (board.canPlace(piece, 0, 1)) {
            currentPiece = piece.at(piece.x, piece.y + 1)
            score += 1
            lastMoveType = MoveType.SOFT_DROP
            lastRotationWasTSpinSetup = false
            publish()
            return DropResult.MOVED
        }
        return DropResult.STUCK
    }

    /** Hard drop: drop to the bottom instantly, +2/cell, then lock. */
    fun hardDrop(): DropResult {
        if (isPaused || isGameOver || isCelebrating) return DropResult.STUCK
        val piece = currentPiece ?: return DropResult.STUCK

        val ghostY = board.getGhostY(piece)
        val distance = ghostY - piece.y
        currentPiece = piece.at(piece.x, ghostY)
        score += distance * 2
        lastMoveType = MoveType.HARD_DROP
        lockPiece()
        return DropResult.DROPPED
    }

    /** Hold the current piece (one swap per drop). */
    fun hold(): HoldResult {
        if (isPaused || isGameOver || isCelebrating) return HoldResult.CANNOT_HOLD
        val piece = currentPiece ?: return HoldResult.CANNOT_HOLD
        if (heldThisDrop) return HoldResult.CANNOT_HOLD

        val previousHold = holdPiece
        holdPiece = piece.type
        canHold = false
        heldThisDrop = true
        lastMoveType = MoveType.HOLD

        if (previousHold == null) {
            spawnNextPiece()
        } else {
            currentPiece = spawnPiece(previousHold)
        }
        publish()
        return HoldResult.HELD
    }

    /** Gravity tick: move down one cell; lock if it cannot. Returns true if locked. */
    fun tick(): Boolean {
        if (isPaused || isGameOver || isCelebrating) return false
        val piece = currentPiece ?: return false

        if (board.canPlace(piece, 0, 1)) {
            currentPiece = piece.at(piece.x, piece.y + 1)
            publish()
            return false
        }
        lockPiece()
        return true
    }

    // ------------------------------------------------------------ internals

    /** Spawn the next piece from the queue; refill the queue. */
    private fun spawnNextPiece() {
        if (nextPieces.isEmpty()) {
            nextPieces.add(randomizer.next())
        }
        val type = nextPieces.removeAt(0)
        currentPiece = spawnPiece(type)
        nextPieces.add(randomizer.next())
        lastMoveType = MoveType.SPAWN

        // Game over: the fresh piece cannot enter the spawn area.
        if (currentPiece != null && !board.canPlace(currentPiece!!)) {
            isGameOver = true
            if (score > highScore) highScore = score
        }
    }

    /** Create a piece at the standard spawn position. */
    private fun spawnPiece(type: PieceType): Piece {
        return Piece(type, RotationState.NORMAL, Board.SPAWN_X, Board.SPAWN_Y)
    }

    /** Lock the current piece, clear lines, score, spawn next. */
    private fun lockPiece() {
        val piece = currentPiece ?: return

        val lockOut = !board.place(piece)

        // T-spin detection BEFORE clearing lines: the corner cells must be
        // evaluated against the board as it stands when the piece locks.
        val tSpin = piece.type == PieceType.T &&
            lastRotationWasTSpinSetup &&
            SRSSystem.countTSpinCorners(piece, board) >= 3
        lastRotationWasTSpinSetup = false

        // Filas completas visibles ANTES de borrar (para la animación de la UI).
        val snapshot = board.getSnapshot()
        lastClearedRows = (0 until Board.BOARD_ROWS).filter { y ->
            (0 until Board.BOARD_COLUMNS).all { x -> snapshot[x][y] == CellType.FIXED }
        }

        val cleared = board.clearLines()

        val tetris = cleared == 4
        val wasBackToBack = backToBack
        val oldLevel = level
        if (cleared > 0) {
            applyScore(cleared, tSpin, wasBackToBack)
        } else {
            combo = 0
        }

        // ¿Fin del juego? Completar el nivel 25 = VICTORIA (RC7).
        // La victoria se dispara por LÍNEAS (no por nivel saturado): hace
        // falta superar los (MAX_LEVEL - startingLevel + 1) niveles.
        val linesToWin = (LevelSystem.MAX_LEVEL - startingLevel + 1) * LevelSystem.LINES_PER_LEVEL
        if (lines >= linesToWin && !isGameOver) {
            isFinished = true
            lastMoveType = MoveType.CLEAR_LINES
            publish()
            return
        }

        // RC8.3 — Transición de fase (5→6, 10→11, 15→16, 20→21):
        // Al cruzar de fase, se limpia el tablero completamente y se colocan
        // los Starter Blocks de la NUEVA fase (F2 tras nivel 5, F3 tras 10, etc.).
        // La celebración correspondiente la dispara el ViewModel al detectar el
        // cambio de nivel; el flag isPhaseTransition permite a la UI mostrar
        // "FASE X" en vez de "LEVEL UP!".
        val newPhase = LevelSystem.phaseForLevel(level)
        if (level > oldLevel && newPhase > LevelSystem.phaseForLevel(oldLevel)) {
            board.clear()
            lastClearedRows = emptyList()
            board.placeStarterBlocksTyped(StarterBlocks.typedPatternForPhase(newPhase))
            isPhaseTransition = true
        } else {
            isPhaseTransition = false
        }

        // RC8: los créditos NO se regeneran al subir nivel — solo al iniciar nueva partida.

        lastTSpin = tSpin
        lastTSpinBackToBack = wasBackToBack && (tetris || tSpin)
        backToBack = tetris || tSpin
        lastMoveType = MoveType.CLEAR_LINES

        if (lockOut || !placeNext()) {
            isGameOver = true
            if (score > highScore) highScore = score
        }

        heldThisDrop = false
        canHold = true
        publish()
    }

    /** Move the next queued piece into play. Returns false if it cannot spawn. */
    private fun placeNext(): Boolean {
        if (nextPieces.isEmpty()) {
            nextPieces.add(randomizer.next())
        }
        val type = nextPieces.removeAt(0)
        currentPiece = spawnPiece(type)
        nextPieces.add(randomizer.next())
        lastMoveType = MoveType.SPAWN
        return board.canPlace(currentPiece!!)
    }

    /** Guideline scoring for a line clear. */
    private fun applyScore(cleared: Int, tSpin: Boolean, wasBackToBack: Boolean) {
        var points = when {
            tSpin && cleared == 0 -> 400
            tSpin && cleared == 1 -> 800
            tSpin && cleared == 2 -> 1200
            tSpin && cleared == 3 -> 1600
            cleared == 1 -> 100
            cleared == 2 -> 300
            cleared == 3 -> 500
            cleared == 4 -> 800
            else -> 0
        } * level

        // Back-to-back: Tetris or T-spin after Tetris/T-spin -> x1.5.
        if (wasBackToBack && (cleared == 4 || tSpin)) {
            points = points * 3 / 2
        }

        // Combo bonus: 50 x combo x level. combo counts consecutive clears.
        if (cleared > 0) {
            points += 50 * combo * level
            combo++
        }

        score += points
        lines += cleared
        // El nivel avanza desde el nivel inicial (RC7.x): empezar en el 15
        // significa 15 + líneas/10, hasta el máximo de 25.
        val newLevel = (startingLevel + lines / LevelSystem.LINES_PER_LEVEL)
            .coerceAtMost(LevelSystem.MAX_LEVEL)
        if (newLevel > level) {
            level = newLevel
        }
    }

    // -------------------------------------------------------------- helpers

    private fun gravityForLevel(level: Int): Long =
        LevelSystem.gravityForLevel(level, speedFactor)

    /** Publish the current state to the StateFlow. */
    private fun publish() {
        val snapshot = board.getSnapshot()
        if (StarterBlocksDebug.enabled) StarterBlocksDebug.validateSnapshot(snapshot, "GameEngine.publish")
        gameStateFlow.value = GameState(
            score = score,
            level = level,
            lines = lines,
            highScore = highScore,
            combo = combo,
            isPaused = isPaused,
            isGameOver = isGameOver,
            isFinished = isFinished,
            currentPiece = currentPiece,
            nextPieces = nextPieces.take(3),
            holdPiece = holdPiece,
            canHold = !heldThisDrop,
            ghostY = currentPiece?.let { board.getGhostY(it) } ?: 0,
            board = snapshot,
            boardPieceTypes = board.getPieceGridSnapshot(),
            lastMoveType = lastMoveType,
            message = buildMessage(),
            clearedRows = lastClearedRows,
            lastTSpin = lastTSpin,
            lastTSpinBackToBack = lastTSpinBackToBack,
            isCelebrating = isCelebrating,
            levelGoal = LevelSystem.goalForLevel(level, lines),
            lastGarbageRows = lastGarbageRows,
            phase = LevelSystem.phaseForLevel(level),
            vuelta = vuelta,
            credits = credits,
            isPhaseTransition = isPhaseTransition
        )
    }

    private fun buildMessage(): String? {
        return when {
            isGameOver -> "Game Over"
            lastGarbageRows > 0 -> "¡BASURA! +$lastGarbageRows"
            lastTSpinBackToBack -> "T-Spin Back-to-Back!"
            lastTSpin -> "T-Spin!"
            combo > 1 -> "Combo x${combo - 1}"
            else -> null
        }
    }
}
