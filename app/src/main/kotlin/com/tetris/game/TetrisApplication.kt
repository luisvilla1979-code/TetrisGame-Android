package com.tetris.game

import android.app.Application
import com.tetris.game.core.audio.AudioSynth
import com.tetris.game.util.CrashReporter

/**
 * Application class for Tetris Game.
 * Owns the single [AudioSynth] instance shared by the whole app.
 */
class TetrisApplication : Application() {

    companion object {
        lateinit var instance: TetrisApplication
            private set
    }

    lateinit var audioSynth: AudioSynth
        private set

    override fun onCreate() {
        super.onCreate()
        instance = this
        // Instrumentación de diagnóstico: captura excepciones no controladas y
        // ANR a crash_reports/ (temporal, para la investigación de celebración).
        CrashReporter.init(this)
        audioSynth = AudioSynth(this)
    }
}
