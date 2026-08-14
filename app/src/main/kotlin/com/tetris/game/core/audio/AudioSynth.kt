package com.tetris.game.core.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.SoundPool
import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin

/** Frecuencia de muestreo común para toda la síntesis. */
private const val SAMPLE_RATE = 44100

/** Nota MIDI -> frecuencia (A4 = 440 Hz). */
private fun midiFreq(note: Int): Double = 440.0 * 2.0.pow((note - 69) / 12.0)

/** Parámetros de un tono sintetizado. */
private class Tone(
    val freqStart: Double,
    val freqEnd: Double = freqStart,
    val durationMs: Int,
    val volume: Double = 0.8,
    val attackMs: Int = 4
)

/** Sintetiza un tono con ataque lineal y decaimiento exponencial. */
private fun synthTone(tone: Tone): ShortArray {
    val total = SAMPLE_RATE * tone.durationMs / 1000
    val out = ShortArray(total)
    var phase = 0.0
    val freqSlope = (tone.freqEnd - tone.freqStart) / total
    val attackSamples = SAMPLE_RATE * tone.attackMs / 1000
    val decaySamples = total / 3
    for (i in 0 until total) {
        val freq = tone.freqStart + freqSlope * i
        phase += 2.0 * PI * freq / SAMPLE_RATE
        val env = when {
            i < attackSamples -> i.toDouble() / attackSamples
            i > total - decaySamples -> exp(-3.0 * (i - (total - decaySamples)) / decaySamples)
            else -> 1.0
        }
        // Onda "retro-moderna": fundamental + armónico suave.
        val sample = (sin(phase) + 0.4 * sin(2.0 * phase)) * 0.5 * env * tone.volume
        out[i] = (sample * Short.MAX_VALUE).toInt().coerceIn(-32768, 32767).toShort()
    }
    return out
}

/** Une varios tonos en secuencia (arpegios, fanfarrias). */
private fun synthSequence(vararg tones: Tone): ShortArray {
    val parts = tones.map(::synthTone)
    val out = ShortArray(parts.sumOf { it.size })
    var offset = 0
    for (p in parts) {
        System.arraycopy(p, 0, out, offset, p.size)
        offset += p.size
    }
    return out
}

/** Convierte PCM a WAV (44 bytes de cabecera, PCM 16-bit mono). */
private fun wavBytes(pcm: ShortArray): ByteArray {
    val dataSize = pcm.size * 2
    val bb = ByteBuffer.allocate(44 + dataSize).order(ByteOrder.LITTLE_ENDIAN)
    bb.put("RIFF".toByteArray())
    bb.putInt(36 + dataSize)
    bb.put("WAVE".toByteArray())
    bb.put("fmt ".toByteArray())
    bb.putInt(16)
    bb.putShort(1)              // PCM
    bb.putShort(1)              // mono
    bb.putInt(SAMPLE_RATE)
    bb.putInt(SAMPLE_RATE * 2)  // byte rate
    bb.putShort(2)              // block align
    bb.putShort(16)             // bits per sample
    bb.put("data".toByteArray())
    bb.putInt(dataSize)
    bb.asShortBuffer().put(pcm)
    return bb.array()
}

/**
 * Síntesis de audio completa: efectos de sonido (SoundPool con WAV generados
 * en memoria), música de fondo en bucle (AudioTrack) y vibración háptica.
 *
 * Música y SFX tienen volúmenes independientes y conmutadores propios.
 * Hay dos temas musicales distintos: el del menú (sintetizado a medida) y el
 * de la partida (Korobeiniki), conmutables en caliente.
 */
class AudioSynth(context: Context) {

    private var soundPool: SoundPool? = null
    private val soundIds = mutableMapOf<String, Int>()

    private var menuMusicPlayer: MusicPlayer? = null
    private var gameMusicPlayer: MusicPlayer? = null
    private var currentMusic: MusicMode = MusicMode.NONE

    private var vibrator: Vibrator? = null

    var isMusicEnabled: Boolean = true
        private set
    var isSfxEnabled: Boolean = true
        private set
    var isVibrationEnabled: Boolean = true
        private set

    private var musicEnabled = true
    private var sfxEnabled = true
    private var vibrationEnabled = true

    init {
        setupSoundPool(context)
        setupMusicPlayers(context)
        vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }

    /** Qué música suena ahora mismo. */
    enum class MusicMode { NONE, MENU, GAME }

    // ------------------------------------------------------------------ setup

    private fun setupSoundPool(context: Context) {
        val pool = SoundPool.Builder()
            .setMaxStreams(12)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            .build()

        // Genera los WAV en caché y los carga; guarda los IDs reales devueltos.
        val dir = File(context.cacheDir, "tetris_sfx").apply { mkdirs() }
        val definitions = buildSfxDefinitions()

        for ((name, pcm) in definitions) {
            val file = File(dir, "$name.wav")
            file.writeBytes(wavBytes(pcm))
            val id = pool.load(file.absolutePath, 1)
            if (id > 0) soundIds[name] = id
        }
        soundPool = pool
    }

    /** Catálogo de efectos: nombre -> PCM sintetizado. */
    private fun buildSfxDefinitions(): List<Pair<String, ShortArray>> = listOf(
        // mover pieza: tick corto
        "move" to synthTone(Tone(880.0, 880.0, 35, 0.45, 3)),
        // girar: chirp ascendente
        "rotate" to synthTone(Tone(660.0, 990.0, 70, 0.5, 4)),
        // caída rápida (soft drop): slide corto descendente
        "softDrop" to synthTone(Tone(900.0, 620.0, 55, 0.4, 3)),
        // caída dura: slide largo descendente
        "hardDrop" to synthTone(Tone(1500.0, 240.0, 150, 0.6, 4)),
        // bloqueo: golpe grave
        "lock" to synthTone(Tone(210.0, 120.0, 95, 0.85, 5)),
        // hold
        "hold" to synthTone(Tone(500.0, 340.0, 70, 0.5, 4)),
        // eliminar líneas: arpegio ascendente (más líneas = más notas)
        "lineClear1" to synthSequence(
            Tone(523.25, durationMs = 70, volume = 0.7),
            Tone(659.25, durationMs = 70, volume = 0.7),
            Tone(783.99, durationMs = 110, volume = 0.75)
        ),
        "lineClear2" to synthSequence(
            Tone(523.25, durationMs = 60, volume = 0.7),
            Tone(659.25, durationMs = 60, volume = 0.7),
            Tone(783.99, durationMs = 60, volume = 0.7),
            Tone(1046.5, durationMs = 120, volume = 0.8)
        ),
        "lineClear3" to synthSequence(
            Tone(523.25, durationMs = 55, volume = 0.7),
            Tone(659.25, durationMs = 55, volume = 0.7),
            Tone(783.99, durationMs = 55, volume = 0.7),
            Tone(1046.5, durationMs = 55, volume = 0.75),
            Tone(1318.5, durationMs = 130, volume = 0.8)
        ),
        "lineClear4" to synthSequence(
            Tone(523.25, durationMs = 50, volume = 0.7),
            Tone(659.25, durationMs = 50, volume = 0.7),
            Tone(783.99, durationMs = 50, volume = 0.7),
            Tone(1046.5, durationMs = 50, volume = 0.75),
            Tone(1318.5, durationMs = 50, volume = 0.8),
            Tone(1568.0, durationMs = 140, volume = 0.85)
        ),
        // subir nivel: fanfarria de celebración (más larga para los 5 s)
        "levelUp" to synthSequence(
            Tone(523.25, durationMs = 180, volume = 0.7),
            Tone(659.25, durationMs = 180, volume = 0.7),
            Tone(783.99, durationMs = 180, volume = 0.75),
            Tone(1046.5, durationMs = 280, volume = 0.8),
            Tone(1318.5, durationMs = 420, volume = 0.85)
        ),
        // level complete: fanfarria corta arcade (6 notas ascendentes)
        "levelComplete" to synthSequence(
            Tone(523.25, durationMs = 90, volume = 0.65),
            Tone(659.25, durationMs = 90, volume = 0.68),
            Tone(783.99, durationMs = 90, volume = 0.72),
            Tone(1046.5, durationMs = 100, volume = 0.75),
            Tone(1318.5, durationMs = 140, volume = 0.8),
            Tone(1568.0, durationMs = 320, volume = 0.85)
        ),
        // basura: golpe grave descendente (bloques que entran por abajo)
        "garbage" to synthSequence(
            Tone(155.56, 110.0, 120, 0.9, 6),
            Tone(82.41, 65.41, 200, 0.85, 8)
        ),
        // game over: descendente lento
        "gameOver" to synthSequence(
            Tone(659.25, durationMs = 170, volume = 0.75),
            Tone(523.25, durationMs = 170, volume = 0.75),
            Tone(392.0, durationMs = 170, volume = 0.7),
            Tone(261.63, durationMs = 320, volume = 0.8)
        ),
        // pausa: blip doble
        "pause" to synthSequence(
            Tone(440.0, 520.0, 60, 0.5, 3),
            Tone(520.0, 660.0, 70, 0.5, 3)
        ),
        // botón de menú: click
        "button" to synthTone(Tone(1000.0, 900.0, 25, 0.5, 2)),
        // T-spin
        "tSpin" to synthSequence(
            Tone(783.99, durationMs = 70, volume = 0.7),
            Tone(1046.5, durationMs = 70, volume = 0.7),
            Tone(1318.5, durationMs = 120, volume = 0.8)
        ),
        // combo
        "combo" to synthSequence(
            Tone(880.0, durationMs = 60, volume = 0.65),
            Tone(1108.73, durationMs = 110, volume = 0.7)
        )
    )

    private fun setupMusicPlayers(context: Context) {
        gameMusicPlayer = MusicPlayer(context, MusicPlayer.MusicTheme.KOROBEINIKI)
        gameMusicPlayer?.setVolume(0.38f) // volumen equilibrado (música de fondo)
        menuMusicPlayer = MusicPlayer(context, MusicPlayer.MusicTheme.MENU)
        menuMusicPlayer?.setVolume(0.30f) // más discreta en el menú
    }

    // -------------------------------------------------------------- SFX API

    fun playMove() = play("move", 0.85f)
    fun playRotate() = play("rotate", 0.9f)
    fun playSoftDrop() = play("softDrop", 0.8f)
    fun playHardDrop() = play("hardDrop", 0.95f)
    fun playLock() = play("lock", 0.9f)
    fun playDrop() = play("hold", 0.85f)

    fun playLineClear(lines: Int) {
        val key = when (lines) {
            2 -> "lineClear2"
            3 -> "lineClear3"
            4 -> "lineClear4"
            else -> "lineClear1"
        }
        play(key, 1f)
    }

    fun playLevelUp() = play("levelUp", 1f)
    fun playLevelComplete() = play("levelComplete", 1f)
    fun playGarbage() = play("garbage", 1f)
    fun playGameOver() = play("gameOver", 1f)
    fun playPause() = play("pause", 0.85f)
    fun playButton() = play("button", 0.8f)

    fun playTSpin(isBackToBack: Boolean = false) {
        play("tSpin", if (isBackToBack) 1f else 0.9f)
    }

    fun playCombo(combo: Int) {
        if (combo <= 0) return
        // Sube el tono con el combo mediante rate de reproducción.
        val id = soundIds["combo"] ?: return
        val rate = (1.0f + (combo * 0.06f)).coerceAtMost(1.8f)
        if (sfxEnabled) {
            soundPool?.play(id, 0.9f, 0.9f, 1, 0, rate)
        }
    }

    private fun play(name: String, volume: Float) {
        if (!sfxEnabled) return
        val id = soundIds[name] ?: return
        soundPool?.play(id, volume, volume, 1, 0, 1f)
    }

    // ------------------------------------------------------------ lifecycle

    fun setMusicEnabled(enabled: Boolean) {
        isMusicEnabled = enabled
        musicEnabled = enabled
        if (enabled) {
            resumeMusic()
        } else {
            stopMusicInternal()
        }
    }

    fun setSfxEnabled(enabled: Boolean) {
        isSfxEnabled = enabled
        sfxEnabled = enabled
    }

    fun setVibrationEnabled(enabled: Boolean) {
        isVibrationEnabled = enabled
        vibrationEnabled = enabled
    }

    // ---------------------------------------------------------------- music

    /** Música del menú: detiene la de partida y arranca la del menú. */
    fun startMenuMusic() {
        if (!musicEnabled) return
        stopMusicInternal()
        currentMusic = MusicMode.MENU
        menuMusicPlayer?.start()
    }

    /** Música de la partida: detiene la del menú y arranca la de juego. */
    fun startGameMusic() {
        if (!musicEnabled) return
        stopMusicInternal()
        currentMusic = MusicMode.GAME
        gameMusicPlayer?.start()
    }

    fun stopMusic() {
        stopMusicInternal()
        currentMusic = MusicMode.NONE
    }

    fun resumeMusic() {
        when (currentMusic) {
            MusicMode.MENU -> menuMusicPlayer?.start()
            MusicMode.GAME -> gameMusicPlayer?.start()
            MusicMode.NONE -> {}
        }
    }

    private fun stopMusicInternal() {
        menuMusicPlayer?.stop()
        gameMusicPlayer?.stop()
    }

    fun setMusicVolume(volume: Float) {
        gameMusicPlayer?.setVolume(volume.coerceIn(0f, 1f))
        menuMusicPlayer?.setVolume(volume.coerceIn(0f, 1f) * 0.8f)
    }

    // ------------------------------------------------------------ vibration

    /**
     * Vibra con un patrón de [VibrationEffect]. Respeta el interruptor de
     * vibración, comprueba que el dispositivo tenga vibrator y usa la API
     * moderna (amplitudes + atributos de juego en Android 11+).
     */
    private fun vibrate(pattern: LongArray, amplitudes: IntArray) {
        if (!vibrationEnabled) return
        val v = vibrator ?: return
        if (!v.hasVibrator()) return
        try {
            val effect = VibrationEffect.createWaveform(pattern, amplitudes, -1)
            // La sobrecarga con VibrationAttributes solo existe desde API 33;
            // en API 26-32 se usa la variante de un solo argumento (misma
            // vibración, sin atributo de uso, que allí no existe).
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val attrs = VibrationAttributes.Builder()
                    .setUsage(VibrationAttributes.USAGE_TOUCH)
                    .build()
                v.vibrate(effect, attrs)
            } else {
                v.vibrate(effect)
            }
        } catch (_: Exception) {
            // Fallo silencioso: la vibración nunca debe romper el juego.
        }
    }

    /** Haptic breve al mover la pieza. */
    fun vibrateMove() = vibrate(longArrayOf(0, 12), intArrayOf(55))

    /** Haptic al girar. */
    fun vibrateRotate() = vibrate(longArrayOf(0, 16), intArrayOf(80))

    /** Haptic al bloquear la pieza. */
    fun vibrateLock() = vibrate(longArrayOf(0, 24), intArrayOf(110))

    /** Haptic al eliminar líneas (más intenso con más líneas). */
    fun vibrateLineClear(lines: Int) {
        val intensity = (120 + lines * 20).coerceAtMost(200)
        vibrate(longArrayOf(0, 40, 30, 40), intArrayOf(intensity, 0, intensity))
    }

    /** Haptic medio al subir de nivel. */
    fun vibrateLevelUp() = vibrate(longArrayOf(0, 30, 40, 50), intArrayOf(130, 0, 190))

    /** Haptic grave al recibir basura (bloques que entran por abajo). */
    fun vibrateGarbage() = vibrate(longArrayOf(0, 50, 40, 90), intArrayOf(160, 0, 200))

    /** Haptic largo e intenso en Game Over. */
    fun vibrateGameOver() = vibrate(
        longArrayOf(0, 90, 50, 140, 50, 220),
        intArrayOf(190, 0, 210, 0, 255)
    )

    /** Haptic mínimo en botones de menú. */
    fun vibrateButton() = vibrate(longArrayOf(0, 10), intArrayOf(40))

    fun release() {
        soundPool?.release()
        soundPool = null
        menuMusicPlayer?.release()
        menuMusicPlayer = null
        gameMusicPlayer?.release()
        gameMusicPlayer = null
    }
}

/**
 * Música de fondo sintetizada y reproducida en bucle perfecto vía AudioTrack
 * en modo streaming.
 *
 * El patrón completo se genera una vez en memoria ([theme]) y un hilo daemon
 * lo escribe en bucle: sin cortes entre repeticiones.
 */
class MusicPlayer(context: Context, private val theme: MusicTheme) {

    /** Temas musicales disponibles (menú y partida son distintos). */
    enum class MusicTheme { KOROBEINIKI, MENU }

    @Volatile
    private var playing = false
    private var thread: Thread? = null
    private var audioTrack: AudioTrack? = null
    private val loopBuffer: ShortArray

    init {
        loopBuffer = when (theme) {
            MusicTheme.KOROBEINIKI -> generateKorobeiniki()
            MusicTheme.MENU -> generateMenuTheme()
        }
    }

    fun start() {
        synchronized(this) {
            if (playing) return
            if (audioTrack == null) {
                audioTrack = createTrack()
            }
            playing = true
            audioTrack?.play()
            if (thread?.isAlive != true) {
                thread = Thread({ writeLoop() }, "tetris-music").apply {
                    isDaemon = true
                    start()
                }
            }
        }
    }

    fun stop() {
        synchronized(this) {
            playing = false
            audioTrack?.pause()
            audioTrack?.flush()
        }
    }

    fun setVolume(volume: Float) {
        audioTrack?.setVolume(volume.coerceIn(0f, 1f))
    }

    fun release() {
        synchronized(this) {
            playing = false
            thread = null
            audioTrack?.release()
            audioTrack = null
        }
    }

    private fun writeLoop() {
        val track = audioTrack ?: return
        var pos = 0
        while (playing) {
            val written = track.write(loopBuffer, pos, loopBuffer.size - pos, AudioTrack.WRITE_BLOCKING)
            if (written <= 0) break
            pos += written
            if (pos >= loopBuffer.size) pos = 0 // bucle perfecto
        }
    }

    private fun createTrack(): AudioTrack {
        val minBuffer = AudioTrack.getMinBufferSize(
            SAMPLE_RATE, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT
        )
        return AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(SAMPLE_RATE)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(maxOf(minBuffer * 2, 16_384))
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()
    }

    /**
     * Genera Korobeiniki (melodía + bajo) a 150 BPM.
     * 44 beats = 11 compases; el buffer entero se reproduce en bucle.
     */
    private fun generateKorobeiniki(): ShortArray {
        val bpm = 150.0
        val beatSamples = (60.0 / bpm * SAMPLE_RATE).toInt()

        // Melodía: pares (nota MIDI, beats). 0 = silencio.
        val melody = listOf(
            76 to 1, 71 to 1, 72 to 1, 74 to 1,          // E5 B4 C5 D5
            72 to 1, 71 to 1, 69 to 1, 69 to 1,          // C5 B4 A4 A4
            72 to 1, 76 to 1, 74 to 1, 72 to 1,          // C5 E5 D5 C5
            71 to 1, 71 to 1, 72 to 1, 74 to 1,          // B4 B4 C5 D5
            76 to 1, 72 to 1, 69 to 1, 69 to 2,          // E5 C5 A4 A4_
            0 to 1,                                      // (respiro)
            74 to 1, 77 to 1, 81 to 1, 79 to 1,          // D5 F5 A5 G5
            77 to 1, 76 to 1, 72 to 1, 76 to 1,          // F5 E5 C5 E5
            74 to 1, 72 to 1, 71 to 1, 71 to 1,          // D5 C5 B4 B4
            72 to 1, 74 to 1, 76 to 1, 72 to 1,          // C5 D5 E5 C5
            69 to 1, 69 to 2, 0 to 1                     // A4 A4_ (cierre)
        )

        // Bajo: raíz armónica, una nota por compás (4 beats).
        val bass = listOf(
            45 to 4, 45 to 4, 40 to 4, 40 to 4,   // Am Am E  E
            45 to 4, 45 to 4, 50 to 4, 45 to 4,   // Am Am Dm Am
            40 to 4, 45 to 4, 45 to 4             // E  Am Am
        )

        val totalBeats = melody.sumOf { it.second }
        val total = totalBeats * beatSamples
        val out = ShortArray(total)

        var samplePos = 0
        var m = 0
        var b = 0
        var melBeatsLeft = melody[0].second
        var bassBeatsLeft = bass[0].second
        var phaseMel = 0.0
        var phaseBass = 0.0

        while (samplePos < total) {
            val melNote = melody[m].first
            val bassNote = bass[b].first
            val melFreq = if (melNote > 0) midiFreq(melNote) else 0.0
            val bassFreq = if (bassNote > 0) midiFreq(bassNote) else 0.0

            for (i in 0 until beatSamples) {
                if (samplePos >= total) break
                val t = i.toDouble() / beatSamples
                var sample = 0.0
                if (melFreq > 0.0) {
                    phaseMel += 2.0 * PI * melFreq / SAMPLE_RATE
                    val env = exp(-2.2 * t)
                    sample += 0.42 * env * (sin(phaseMel) + 0.3 * sin(2.0 * phaseMel))
                } else {
                    phaseMel = 0.0
                }
                if (bassFreq > 0.0) {
                    phaseBass += 2.0 * PI * bassFreq / SAMPLE_RATE
                    val env = exp(-0.7 * t)
                    sample += 0.3 * env * sin(phaseBass)
                } else {
                    phaseBass = 0.0
                }
                out[samplePos++] = (sample * Short.MAX_VALUE).toInt().coerceIn(-32768, 32767).toShort()
            }

            melBeatsLeft--
            if (melBeatsLeft == 0 && m < melody.size - 1) {
                m++
                melBeatsLeft = melody[m].second
            }
            bassBeatsLeft--
            if (bassBeatsLeft == 0 && b < bass.size - 1) {
                b++
                bassBeatsLeft = bass[b].second
            }
        }
        return out
    }

    /**
     * Tema del menú: arpegio synthwave lento (90 BPM) sobre Am–F–C–G,
     * ambiente relajado y distinto de la música de partida.
     * 4 acordes x 8 corcheas = 32 corcheas por bucle, con bajo por compás.
     */
    private fun generateMenuTheme(): ShortArray {
        val bpm = 90.0
        val eighthSamples = (60.0 / bpm / 2 * SAMPLE_RATE).toInt()
        val beatSamples = eighthSamples * 2

        // Progresión de acordes: arpegios (notas MIDI por corchea).
        val chords = listOf(
            listOf(57, 60, 64, 69),          // Am:  A3 C4 E4 A4
            listOf(53, 57, 60, 65),          // F:   F3 A3 C4 F4
            listOf(55, 59, 62, 67),          // G:   G3 B3 D4 G4
            listOf(48, 52, 55, 60)           // C:   C3 E3 G3 C4
        )
        // Patrón de arpegio: sube y baja.
        val pattern = intArrayOf(0, 1, 2, 3, 2, 1, 0, 1)
        // Bajo por compás (4 compases = 4 notas).
        val bassNotes = listOf(45, 41, 43, 36) // A2 F2 G2 C2

        val totalEighths = chords.size * pattern.size
        val total = totalEighths * eighthSamples
        val out = ShortArray(total)

        var samplePos = 0
        var phaseMel = 0.0
        var phaseBass = 0.0

        for (step in 0 until totalEighths) {
            val chordIndex = step / pattern.size
            val note = chords[chordIndex][pattern[step % pattern.size]]
            val bassNote = bassNotes[chordIndex]
            val melFreq = midiFreq(note)
            val bassFreq = midiFreq(bassNote)

            for (i in 0 until eighthSamples) {
                if (samplePos >= total) break
                val t = i.toDouble() / eighthSamples
                var sample = 0.0
                // Melodía: onda suave con envolvente que decae en la corchea.
                phaseMel += 2.0 * PI * melFreq / SAMPLE_RATE
                val melEnv = exp(-1.6 * t) * (1.0 - 0.35 * (i.toDouble() / beatSamples))
                sample += 0.22 * melEnv * (sin(phaseMel) + 0.25 * sin(2.0 * phaseMel))
                // Bajo: una nota por compás, se mantiene durante las 8 corcheas.
                phaseBass += 2.0 * PI * bassFreq / SAMPLE_RATE
                val bassEnv = if (i < eighthSamples / 2) 1.0 else exp(-1.2 * (i - eighthSamples / 2) / eighthSamples)
                sample += 0.16 * bassEnv * sin(phaseBass)

                out[samplePos++] = (sample * Short.MAX_VALUE).toInt().coerceIn(-32768, 32767).toShort()
            }
        }
        return out
    }
}
