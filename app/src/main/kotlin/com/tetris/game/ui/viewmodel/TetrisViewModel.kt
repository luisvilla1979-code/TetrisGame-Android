package com.tetris.game.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.tetris.game.core.audio.AudioSynth
import com.tetris.game.core.game.Direction
import com.tetris.game.core.game.GameEngine
import com.tetris.game.core.game.GameState
import com.tetris.game.core.game.LevelSystem
import com.tetris.game.core.game.MoveResult
import com.tetris.game.core.game.MoveType
import com.tetris.game.core.game.RotationResult
import com.tetris.game.core.game.StarterBlocksDebug
import com.tetris.game.data.highscores.HighScoreManager
import com.tetris.game.data.highscores.ScoreEntry
import com.tetris.game.data.preferences.SettingsManager
import com.tetris.game.util.CrashReporter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Bridges the [GameEngine] to the Compose UI.
 *
 * Owns the gravity loop (a single coroutine whose delay matches the engine
 * gravity for the current level), exposes the engine state, dispara los
 * efectos de sonido y vibración correspondientes a cada evento del juego,
 * gestiona la celebración de subida de nivel y el flujo de récords (Top 10).
 */
class TetrisViewModel(application: Application) : AndroidViewModel(application) {

    private val engine = GameEngine()
    private val settings = SettingsManager(application)
    private val highScores = HighScoreManager(application)

    /** Audio handled lazily: created on first game start. */
    private var audioSynth: AudioSynth? = null
    private var audioReady = false

    private val _gameState = MutableStateFlow(engine.getGameState())
    val gameState: StateFlow<GameState> = _gameState.asStateFlow()

    /** Preferencias persistidas (DataStore). */
    val settingsState: StateFlow<SettingsManager.SettingsState> =
        settings.settingsFlow.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = SettingsManager.SettingsState()
        )

    /** Nivel inicial seleccionado en el menú (RC7.x: 1, 5, 10, 15, 20, 25). */
    private val _startingLevel = MutableStateFlow(1)
    val startingLevel: StateFlow<Int> = _startingLevel.asStateFlow()

    /** Vuelta actual (RC7): 1 = primera; aumenta al ganar el nivel 25. */
    private val _vuelta = MutableStateFlow(1)
    val vuelta: StateFlow<Int> = _vuelta.asStateFlow()

    /** Fija el nivel inicial del selector (RC7.x). */
    fun setStartingLevel(level: Int) {
        _startingLevel.value = LevelSystem.normalizeStartingLevel(level)
    }

    /** Tabla de récords Top 10 persistente. */
    val highScoreEntries: StateFlow<List<ScoreEntry>> =
        highScores.entriesFlow.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    /**
     * Borrador de récord pendiente de iniciales (no nulo solo cuando la
     * puntuación ha entrado en el Top 10 y el jugador aún no las ha escrito).
     */
    private val _initialsPending = MutableStateFlow<ScoreEntry?>(null)
    val initialsPending: StateFlow<ScoreEntry?> = _initialsPending.asStateFlow()

    private var gravityJob: Job? = null
    private var celebrationJob: Job? = null
    private var audioInitJob: Job? = null

    /** True once the player has started (or restarted) a game. */
    private val _hasStarted = MutableStateFlow(false)
    val hasStarted: StateFlow<Boolean> = _hasStarted.asStateFlow()

    /** One-shot UI events (audio triggers, haptics). */
    private val _events = MutableStateFlow<UiEvent?>(null)
    val events: StateFlow<UiEvent?> = _events.asStateFlow()

    /** Tracking para disparar sonidos de líneas/nivel sin duplicados. */
    private var prevLines = 0
    private var prevLevel = 1
    private var prevGarbageRows = 0

    /** True mientras la celebración de nivel está en marcha. */
    val isCelebrating: Boolean get() = engine.getGameState().isCelebrating

    /** RC8: diálogo de confirmación de salida (solicitado por Back UI o Android). */
    private val _showBackConfirm = MutableStateFlow(false)
    val showBackConfirm: StateFlow<Boolean> = _showBackConfirm.asStateFlow()

    /** Solicita diálogo de confirmación de salida (Android Back o botón UI). */
    fun requestBackAndPause(): Boolean {
        val ok = requestBack()
        if (ok) {
            _showBackConfirm.value = true
        }
        return ok
    }

    /** Cancela el diálogo de confirmación y reanuda el juego si estaba pausado. */
    fun dismissBackConfirm() {
        _showBackConfirm.value = false
        val state = engine.getGameState()
        if (state.isPaused && !state.isGameOver && !state.isFinished) {
            // Reanudar: el pause fue nuestro, no del jugador.
            engine.togglePause()
            startGravity()
            val resumedState = engine.getGameState()
            _gameState.value = resumedState
        }
    }

    /**
     * RC8.2: Abandona la partida actual descartando TODO su estado.
     *
     * Detiene gravedad y celebraciones, resetea [hasStarted] para que la
     * siguiente entrada a GameScreen dispare [startGame] desde cero,
     * y limpia cualquier overlay de confirmación o iniciales pendientes.
     *
     * NO resetea el engine aquí — [startGame] ya lo reinicia completamente.
     */
    fun abandonGame() {
        stopGravity()
        celebrationJob?.cancel()
        celebrationJob = null
        _showBackConfirm.value = false
        _hasStarted.value = false
        _initialsPending.value = null
        _gameState.value = engine.getGameState()
    }

    fun startGame() {
        stopGravity()
        celebrationJob?.cancel()
        // La dificultad (repeatSpeed: 0 Fácil, 1 Normal, 2 Difícil) fija la
        // velocidad base de caída; la progresión entre niveles no cambia.
        // RC7: la vuelta 1 es la primera; la velocidad global incorpora el
        // factor de vuelta (solo >1 tras ganar el nivel 25).
        engine.setSpeedFactor(
            LevelSystem.difficultyFactor(settingsState.value.repeatSpeed) *
                LevelSystem.vueltaSpeedFactor(1)
        )
        val startLevel = _startingLevel.value
        val difficulty = settingsState.value.repeatSpeed  // 0=Fácil, 1=Normal, 2=Difícil
        engine.startGame(startLevel, vuelta = 1, difficulty = difficulty)
        _vuelta.value = 1
        _hasStarted.value = true
        ensureAudio()
        val state = engine.getGameState()
        if (StarterBlocksDebug.enabled) StarterBlocksDebug.validateSnapshot(state.board, "ViewModel.startGame")
        prevLines = state.lines
        prevLevel = state.level
        prevGarbageRows = state.lastGarbageRows
        _gameState.value = state
        _initialsPending.value = null
        startGravity()
        audioSynth?.playButton()
        audioSynth?.startGameMusic()
        updateCrashSnapshot("startGame")
    }

    /**
     * RC7: al completar la pantalla de victoria del nivel 25 se inicia la
     * siguiente vuelta desde el nivel 1, con la única diferencia de una
     * velocidad global ligeramente mayor ([LevelSystem.vueltaSpeedFactor]).
     * Las 5 fases vuelven a usar sus configuraciones de bloques.
     */
    fun startNextVuelta() {
        stopGravity()
        celebrationJob?.cancel()
        val nextVuelta = _vuelta.value + 1
        engine.setSpeedFactor(
            LevelSystem.difficultyFactor(settingsState.value.repeatSpeed) *
                LevelSystem.vueltaSpeedFactor(nextVuelta)
        )
        engine.startGame(startLevel = 1, vuelta = nextVuelta, difficulty = settingsState.value.repeatSpeed)
        _vuelta.value = nextVuelta
        _hasStarted.value = true
        ensureAudio()
        val state = engine.getGameState()
        prevLines = state.lines
        prevLevel = state.level
        prevGarbageRows = state.lastGarbageRows
        _gameState.value = state
        _initialsPending.value = null
        startGravity()
        audioSynth?.playButton()
        audioSynth?.startGameMusic()
        updateCrashSnapshot("startNextVuelta")
    }

    /**
     * RC8: CONTINUAR tras Game Over — consume un crédito arcade.
     * El motor conserva puntuación, líneas, nivel, fase, vuelta, dificultad y
     * créditos restantes; reinicia el tablero con Starter Blocks de la fase.
     */
    fun continueGame() {
        val state = engine.getGameState()
        if (!state.isGameOver || state.credits <= 0 || state.isFinished) return
        stopGravity()
        val ok = engine.continueGame()
        if (!ok) return
        val newState = engine.getGameState()
        if (StarterBlocksDebug.enabled) StarterBlocksDebug.validateSnapshot(newState.board, "ViewModel.continueGame")
        prevLines = newState.lines
        prevLevel = newState.level
        prevGarbageRows = 0
        _gameState.value = newState
        startGravity()
        audioSynth?.playButton()
        updateCrashSnapshot("continueGame")
    }

    /**
     * RC8: solicita salir de la partida. Si el juego está en curso (no Game Over
     * ni Victoria ni Celebración), pausa y devuelve true para que la UI muestre
     * el diálogo de confirmación. Si está en Game Over/Victoria/Celebración,
     * devuelve false (sus overlays controlan su propio flujo).
     */
    fun requestBack(): Boolean {
        val state = engine.getGameState()
        // Durante Game Over, Victoria o Celebración: bloquear.
        if (state.isGameOver || state.isFinished || state.isCelebrating) return false
        // Pausar si no está ya pausado.
        if (!state.isPaused) {
            engine.togglePause()
            stopGravity()
            val pausedState = engine.getGameState()
            _gameState.value = pausedState
        }
        return true
    }
    fun togglePause() {
        // Durante la celebración la entrada del usuario no se procesa: el modal
        // de celebración es exclusivo (tap = saltar celebración).
        if (engine.getGameState().isCelebrating) return
        engine.togglePause()
        val pausedState = engine.getGameState()
        if (StarterBlocksDebug.enabled) StarterBlocksDebug.validateSnapshot(pausedState.board, "ViewModel.togglePause")
        _gameState.value = pausedState
        audioSynth?.playPause()
        if (engine.getGameState().isPaused) {
            stopGravity()
        } else {
            startGravity()
        }
    }

    fun moveLeft() {
        if (blockedByState()) return
        val result = engine.move(Direction.LEFT)
        syncAndAudio {
            if (result == MoveResult.SUCCEEDED) {
                audioSynth?.playMove()
                audioSynth?.vibrateMove()
            }
        }
    }

    fun moveRight() {
        if (blockedByState()) return
        val result = engine.move(Direction.RIGHT)
        syncAndAudio {
            if (result == MoveResult.SUCCEEDED) {
                audioSynth?.playMove()
                audioSynth?.vibrateMove()
            }
        }
    }

    fun rotateCW() {
        if (blockedByState()) return
        val result = engine.rotate(cw = true)
        syncAndAudio {
            if (result == RotationResult.SUCCEEDED) {
                audioSynth?.playRotate()
                audioSynth?.vibrateRotate()
            }
        }
    }

    fun rotateCCW() {
        if (blockedByState()) return
        val result = engine.rotate(cw = false)
        syncAndAudio {
            if (result == RotationResult.SUCCEEDED) {
                audioSynth?.playRotate()
                audioSynth?.vibrateRotate()
            }
        }
    }

    fun softDrop() {
        if (blockedByState()) return
        val result = engine.softDrop()
        syncAndAudio {
            if (result == com.tetris.game.core.game.DropResult.MOVED) audioSynth?.playSoftDrop()
        }
    }

    fun hardDrop() {
        if (blockedByState()) return
        engine.hardDrop()
        audioSynth?.playHardDrop()
        syncAndAudio { /* lock/clear/level-up se detectan en afterEngineChange */ }
    }

    fun hold() {
        if (blockedByState()) return
        val result = engine.hold()
        syncAndAudio {
            if (result == com.tetris.game.core.game.HoldResult.HELD) audioSynth?.playDrop()
        }
    }

    /** Las entradas de juego solo se procesan con la partida activa y SIN celebración. */
    private fun blockedByState(): Boolean {
        val s = engine.getGameState()
        return s.isPaused || s.isGameOver || s.isCelebrating
    }

    fun notifyLinesCleared() {
        val state = engine.getGameState()
        when {
            state.isGameOver -> audioSynth?.playGameOver()
            state.lastTSpinBackToBack -> audioSynth?.playTSpin(isBackToBack = true)
            state.lastTSpin -> audioSynth?.playTSpin()
            state.combo > 0 -> audioSynth?.playCombo(state.combo)
        }
    }

    fun updateSettings(music: Boolean, sfx: Boolean, vibration: Boolean) {
        viewModelScope.launch {
            settings.setMusicEnabled(music)
            settings.setSfxEnabled(sfx)
            settings.setVibrationEnabled(vibration)
            audioSynth?.setMusicEnabled(music)
            audioSynth?.setSfxEnabled(sfx)
            audioSynth?.setVibrationEnabled(vibration)
            if (music) audioSynth?.resumeMusic() else audioSynth?.stopMusic()
        }
    }

    /** Velocidad de repetición de controles táctiles: 0 lenta, 1 normal, 2 rápida. */
    fun setRepeatSpeed(speed: Int) {
        viewModelScope.launch { settings.setRepeatSpeed(speed) }
    }

    /** Click de botón de menú (audio inicializado a demanda). */
    fun playButtonSound() {
        if (!audioReady) ensureAudio()
        audioSynth?.playButton()
        audioSynth?.vibrateButton()
    }

    /** Activa la música del menú (desde el menú principal o récords). */
    fun enterMenuMusic() {
        if (!audioReady) ensureAudio()
        audioSynth?.startMenuMusic()
    }

    /** Activa la música de la partida (al empezar a jugar). */
    fun enterGameMusic() {
        if (!audioReady) ensureAudio()
        audioSynth?.startGameMusic()
    }

    /**
     * Registra las iniciales del jugador en el Top 10. La inserción es
     * automática y ordenada; la tabla queda persistida.
     */
    fun submitInitials(initials: String) {
        val draft = _initialsPending.value ?: return
        val clean = initials.uppercase().filter { it in 'A'..'Z' }
            .padEnd(3, ' ').take(3)
        viewModelScope.launch {
            highScores.insert(draft.copy(initials = clean))
            _initialsPending.value = null
        }
    }

    /** Descarta el borrador de récord (el jugador no quiere escribir iniciales). */
    fun skipInitials() {
        _initialsPending.value = null
    }

    fun consumeEvent() {
        _events.value = null
    }

    // ------------------------------------------------------------------ internals

    /**
     * Publica el estado y dispara los sonidos/vibración de consecuencias del
     * motor: game over, líneas eliminadas, bloqueo y subida de nivel.
     */
    private inline fun syncAndAudio(crossinline audio: () -> Unit) {
        val state = engine.getGameState()
        if (StarterBlocksDebug.enabled) StarterBlocksDebug.validateSnapshot(state.board, "ViewModel.syncAndAudio")
        _gameState.value = state
        audio()
        afterEngineChange()
    }

    /** Registra el estado actual en el CrashReporter para los informes. */
    private fun updateCrashSnapshot(where: String) {
        val s = engine.getGameState()
        CrashReporter.setGameStateSnapshot(
            "$where | level=${s.level} lines=${s.lines} score=${s.score} " +
                "isCelebrating=${s.isCelebrating} isPaused=${s.isPaused} " +
                "isGameOver=${s.isGameOver} isFinished=${s.isFinished} " +
                "prevLevel=$prevLevel prevLines=$prevLines " +
                "gravityJobActivo=${gravityJob?.isActive} " +
                "celebrationJobActivo=${celebrationJob?.isActive} " +
                "t=${System.currentTimeMillis()}"
        )
    }

    private fun afterEngineChange() {
        val state = engine.getGameState()
        if (state.isGameOver) {
            notifyLinesCleared() // toca game over
            audioSynth?.vibrateGameOver()
            // RC8: el récord SOLO se registra cuando la partida está
            // definitivamente terminada (créditos agotados). Si el
            // jugador puede continuar, la partida sigue y el récord se
            // evaluará al renunciar (NUEVA PARTIDA) o al agotar créditos.
            if (state.credits <= 0) {
                checkHighScoreEntry(state)
            }
        } else if (state.lines > prevLines) {
            audioSynth?.playLineClear(state.lines - prevLines)
            audioSynth?.vibrateLineClear(state.lines - prevLines)
            notifyLinesCleared() // extras: T-spin / combo
        } else if (state.lastMoveType == MoveType.CLEAR_LINES) {
            audioSynth?.playLock() // bloqueo sin limpieza
            audioSynth?.vibrateLock()
        }
        // Basura recibida: golpe grave + haptic (además de la fanfarria de nivel).
        if (state.lastGarbageRows > prevGarbageRows && state.lastGarbageRows > 0) {
            audioSynth?.playGarbage()
            audioSynth?.vibrateGarbage()
        }
        if (state.level > prevLevel) {
            triggerLevelUpCelebration()
        }
        prevLines = state.lines
        prevLevel = state.level
        prevGarbageRows = state.lastGarbageRows
        updateCrashSnapshot("afterEngineChange")
    }

    /**
     * NUEVA PARTIDA desde el overlay de Game Over (RC8.créditos).
     * Si el jugador renuncia a créditos pendientes, la partida termina aquí:
     * se evalúa el récord (Top 10) y, si entra, la UI muestra las iniciales
     * antes de arrancar (flujo arcade existente). Si no hay créditos, arranca
     * partida nueva directamente.
     */
    fun newGameFromGameOver() {
        val state = engine.getGameState()
        if (state.isGameOver && state.credits > 0) {
            // Renuncia a los créditos: la partida queda definitivamente cerrada.
            engine.declineContinue()
            _gameState.value = engine.getGameState()
            viewModelScope.launch {
                if (_initialsPending.value == null && highScores.qualifies(state.score)) {
                    _initialsPending.value = ScoreEntry(
                        initials = "",
                        score = state.score,
                        level = state.level,
                        lines = state.lines,
                        dateMillis = System.currentTimeMillis()
                    )
                }
                if (_initialsPending.value == null) {
                    startGame()
                }
            }
        } else {
            startGame()
        }
    }

    /**
     * Duración normal de la celebración (ms).
     * Reducida de 5000 a 2500 para mantener un margen de seguridad de 2.5 s
     * frente al umbral ANR de Android (5 s). El jugador puede saltarla antes
     * con un solo toque; si no, avanza automáticamente tras este intervalo.
     */
    private companion object {
        const val CELEBRATION_DURATION_MS = 2_500L
        /** Plazo máximo tolerado (ms) antes de que el watchdog fuerce el cierre. */
        const val CELEBRATION_WATCHDOG_MS = CELEBRATION_DURATION_MS + 3_000L
        const val CELEB_LOG_TAG = "TETRIS_CELEB"
    }

    /**
     * Celebración de subida de nivel: activa [GameState.isCelebrating] para que
     * la UI muestre el overlay, y lanza un job con temporizador que restaura el
     * estado tras [CELEBRATION_DURATION_MS].
     *
     * 🐛 BUG CORREGIDO: ya NO llama a [stopGravity]. La gravedad se detiene
     * porque el gravity loop lee `isCelebrating` en cada iteración y sale
     * limpiamente por el break. Cancelar el propio gravityJob desde dentro
     * (self-cancellation) provocaba que el nuevo celebrationJob heredara un
     * contexto en estado cancelling, impidiendo que delay() se completara en
     * Dispatchers.Main.immediate → ANR al cabo de 5 s.
     *
     * 🔒 Safety net: un watchdog en [Dispatchers.Default] (hilo independiente)
     * cancela el celebrationJob si transcurrido [CELEBRATION_WATCHDOG_MS] el
     * delay principal no ha terminado. El juego nunca se queda atrapado en
     * celebración.
     */
    @Suppress("detekt:LongMethod")
    private fun triggerLevelUpCelebration() {
        val s = engine.getGameState()
        if (s.isGameOver || s.isFinished || s.isCelebrating) return
        val t0 = System.currentTimeMillis()
        android.util.Log.i(
            CELEB_LOG_TAG,
            "CELEB:INICIO | level=${s.level}→${s.level + 1}? prevLevel=$prevLevel lines=${s.lines} " +
                "isPaused=${s.isPaused} isGameOver=${s.isGameOver} t0=$t0"
        )

        // Cancelar cualquier job de celebración anterior (seguridad).
        celebrationJob?.cancel()
        celebrationJob = null

        // Activar flag: el gravity loop lo detecta en su próxima iteración y
        // sale limpiamente por el break SIN que nadie cancele su Job.
        engine.setCelebrating(true)
        _gameState.value = engine.getGameState()
        android.util.Log.d(CELEB_LOG_TAG, "CELEB:flag_activado | t=${System.currentTimeMillis() - t0}ms")
        updateCrashSnapshot("CELEB:flag_activado t0=$t0")

        audioSynth?.playLevelComplete()
        audioSynth?.vibrateLevelUp()

        celebrationJob = viewModelScope.launch {
            val thisJob = coroutineContext[Job]!!
            val jobT0 = System.currentTimeMillis()
            android.util.Log.d(CELEB_LOG_TAG, "CELEB:job_lanzado | delay=${CELEBRATION_DURATION_MS}ms")
            var finishedNormally = false

            // ── Watchdog en hilo independiente ──────────────────────────
            val watchdog: kotlinx.coroutines.Job = try {
                kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Default).launch {
                    kotlinx.coroutines.delay(CELEBRATION_WATCHDOG_MS)
                    android.util.Log.w(
                        CELEB_LOG_TAG,
                        "CELEB:WATCHDOG | delay principal no completó en ${CELEBRATION_WATCHDOG_MS}ms → cancel forzoso"
                    )
                    thisJob.cancel()
                }
            } catch (_: Throwable) {
                // Dispatchers.Default no disponible (p. ej. Robolectric).
                // Watchdog desactivado; seguro porque en tests el looper
                // virtual siempre despacha el delay principal en el tiempo esperado.
                android.util.Log.w(CELEB_LOG_TAG, "CELEB:watchdog_no_disponible (entorno sin Dispatchers.Default)")
                kotlinx.coroutines.Job()
            }

            try {
                kotlinx.coroutines.delay(CELEBRATION_DURATION_MS)
                finishedNormally = true
                android.util.Log.d(CELEB_LOG_TAG, "CELEB:temporizador_completado | t=${System.currentTimeMillis() - jobT0}ms")
            } catch (e: kotlinx.coroutines.CancellationException) {
                val source = if (finishedNormally) "normal" else "watchdog_o_skip"
                android.util.Log.i(
                    CELEB_LOG_TAG,
                    "CELEB:cancelado | source=$source t=${System.currentTimeMillis() - jobT0}ms"
                )
                watchdog.cancel()
                // Si fue cancelado por skipCelebration, el caller ya limpia.
                // Si fue el watchdog, forzamos finishCelebration nosotros.
                if (!finishedNormally && engine.getGameState().isCelebrating) {
                    finishCelebration("watchdog")
                }
                throw e
            } catch (e: Exception) {
                android.util.Log.e(CELEB_LOG_TAG, "CELEB:excepción | ${e.javaClass.simpleName}: ${e.message}")
                // No ocultar: si el delay lanza algo que no es CancellationException,
                // seguimos adelante con la limpieza.
                finishedNormally = true // forzar limpieza
            } finally {
                watchdog.cancel()
            }

            if (finishedNormally) {
                finishCelebration("temporizador")
            }
        }
    }

    /**
     * Limpia el estado de celebración y reanuda el juego.
     * Único punto de salida (tanto para temporizador, skip como watchdog).
     */
    private fun finishCelebration(reason: String) {
        if (!engine.getGameState().isCelebrating) return // ya limpio
        val t0 = System.currentTimeMillis()
        engine.setCelebrating(false)
        _gameState.value = engine.getGameState()
        android.util.Log.i(
            CELEB_LOG_TAG,
            "CELEB:FIN | reason=$reason level=${engine.getGameState().level}"
        )
        updateCrashSnapshot("CELEB:FIN reason=$reason")

        val s = engine.getGameState()
        if (!s.isPaused && !s.isGameOver && _hasStarted.value) {
            startGravity()
            android.util.Log.d(CELEB_LOG_TAG, "CELEB:gravedad_iniciada | t=${System.currentTimeMillis() - t0}ms")
        }
    }

    /**
     * Cierra la celebración anticipadamente (toque del jugador).
     * Idempotente: si no hay celebración activa, no hace nada.
     */
    fun skipCelebration() {
        if (!engine.getGameState().isCelebrating) return
        android.util.Log.i(CELEB_LOG_TAG, "CELEB:skip_recibido | level=${engine.getGameState().level}")
        celebrationJob?.cancel()
        celebrationJob = null
        finishCelebration("skip")
    }

    /** Si la puntuación entra en el Top 10, deja el borrador listo para iniciales. */
    private fun checkHighScoreEntry(state: GameState) {
        viewModelScope.launch {
            if (_initialsPending.value != null) return@launch
            if (highScores.qualifies(state.score)) {
                _initialsPending.value = ScoreEntry(
                    initials = "",
                    score = state.score,
                    level = state.level,
                    lines = state.lines,
                    dateMillis = System.currentTimeMillis()
                )
            }
        }
    }

    private fun ensureAudio() {
        if (audioReady) return
        audioInitJob = viewModelScope.launch {
            val synth = AudioSynth(getApplication())
            audioSynth = synth
            audioReady = true
            val prefs = settings.settingsFlow.first()
            synth.setMusicEnabled(prefs.musicEnabled)
            synth.setSfxEnabled(prefs.sfxEnabled)
            synth.setVibrationEnabled(prefs.vibrationEnabled)
            if (prefs.musicEnabled) synth.startMenuMusic()
        }
    }

    private fun startGravity() {
        stopGravity()
        gravityJob = viewModelScope.launch {
            android.util.Log.d(CELEB_LOG_TAG, "gravityJob INICIO | level=${engine.getGameState().level}")
            while (true) {
                val state = engine.getGameState()
                if (state.isPaused || state.isGameOver || state.isCelebrating || !_hasStarted.value) break
                delay(engine.getGravity())
                engine.tick()
                syncAndAudio { /* audio ya cubierto por afterEngineChange */ }
            }
            android.util.Log.d(CELEB_LOG_TAG, "gravityJob FIN | motivo: ${engine.getGameState().let { if (it.isCelebrating) "celebración" else if (it.isPaused) "pausa" else if (it.isGameOver) "game over" else "stop manual" }}")
        }
    }

    private fun stopGravity() {
        gravityJob?.cancel()
        gravityJob = null
    }

    override fun onCleared() {
        stopGravity()
        celebrationJob?.cancel()
        audioInitJob?.cancel()
        audioSynth?.release()
        super.onCleared()
    }
}

/** One-shot UI event. */
sealed class UiEvent {
    data class ShowMessage(val text: String) : UiEvent()
}
