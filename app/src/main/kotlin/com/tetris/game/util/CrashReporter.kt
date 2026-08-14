package com.tetris.game.util

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicReference

/**
 * Captura de diagnóstico de crashes (instrumentación TEMPORAL para la
 * investigación de la celebración; se puede retirar al cerrar el caso):
 *
 * 1. [init] instala un `Thread.setDefaultUncaughtExceptionHandler` que vuelca
 *    el stack trace completo + el snapshot de estado del juego a
 *    `filesDir/crash_reports/crash_report.txt` y a logcat (tag TETRIS_CRASH).
 *    Encadena el handler anterior: el crash sigue matando el proceso igual.
 *
 * 2. Watchdog de ANR: si el hilo principal no procesa un mensaje en 5 s,
 *    vuelca su stack a `anr_report.txt` (un ANR se percibe como "la app se
 *    cierra" sin excepción Java).
 *
 * 3. [setGameStateSnapshot] recibe una descripción textual del estado actual
 *    del juego, que se incluye en todos los informes.
 */
object CrashReporter {

    private const val TAG = "TETRIS_CRASH"
    private const val ANR_TIMEOUT_MS = 5_000L
    private const val PING_INTERVAL_MS = 2_000L

    private val stateSnapshot = AtomicReference("(sin estado de juego registrado)")
    private val mainHandler = Handler(Looper.getMainLooper())

    @Volatile
    private var reportDir: File? = null

    @Volatile
    private var mainThreadResponded = true

    private fun now(): String =
        SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US).format(Date())

    /** Instala el handler de excepciones y el watchdog de ANR. Idempotente. */
    fun init(context: Context) {
        if (reportDir != null) return
        val dir = File(context.filesDir, "crash_reports").apply { mkdirs() }
        reportDir = dir
        installUncaughtHandler()
        startAnrWatchdog()
        Log.i(TAG, "CrashReporter activo. Informes en ${dir.absolutePath}")
    }

    /** Descripción textual del estado de juego para incluir en los informes. */
    fun setGameStateSnapshot(description: String) {
        stateSnapshot.set(description)
    }

    // ------------------------------------------------------------------ handler

    private fun installUncaughtHandler() {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            try {
                val text = formatReport("UNCAUGHT EXCEPTION", thread.name, throwable)
                appendToFile("crash_report.txt", text)
                Log.e(TAG, text)
            } catch (_: Throwable) {
                // Nunca interferir con el crash original.
            }
            previous?.uncaughtException(thread, throwable)
        }
    }

    private fun formatReport(kind: String, threadName: String, throwable: Throwable?): String {
        val sw = StringWriter()
        sw.append("════════════════════════════════════════════════════════\n")
        sw.append("$kind | ${now()} | thread=$threadName\n")
        sw.append("ESTADO DEL JUEGO: ${stateSnapshot.get()}\n")
        if (throwable != null) {
            sw.append("EXCEPCIÓN: ${throwable.javaClass.name}: ${throwable.message}\n")
            throwable.printStackTrace(PrintWriter(sw))
            sw.append("\nCAUSA:\n")
            var cause = throwable.cause
            var depth = 0
            while (cause != null && depth < 8) {
                sw.append("  Caused by: ${cause.javaClass.name}: ${cause.message}\n")
                cause.printStackTrace(PrintWriter(sw))
                cause = cause.cause
                depth++
            }
        } else {
            sw.append("(sin excepción: volcado de stack por ANR/estado)\n")
            val stack = Looper.getMainLooper().thread.stackTrace
            sw.append("STACK DEL HILO PRINCIPAL:\n")
            for (el in stack) sw.append("    at $el\n")
        }
        sw.append("════════════════════════════════════════════════════════\n")
        return sw.toString()
    }

    private fun appendToFile(fileName: String, content: String) {
        val dir = reportDir ?: return
        val file = File(dir, fileName)
        file.appendText(content)
    }

    // -------------------------------------------------------------------- ANR

    /**
     * Detecta bloqueos del hilo principal: envía un ping cada 2 s y si no se
     * procesa en 5 s, vuelca el stack del hilo principal. Un ANR se percibe
     * como cierre de la app sin excepción Java.
     */
    private fun startAnrWatchdog() {
        val thread = Thread({
            while (true) {
                try {
                    Thread.sleep(PING_INTERVAL_MS)
                    mainThreadResponded = false
                    mainHandler.post { mainThreadResponded = true }
                    Thread.sleep(ANR_TIMEOUT_MS)
                    if (!mainThreadResponded) {
                        val text = formatReport("POSIBLE ANR (hilo principal bloqueado >5s)", "main", null)
                        appendToFile("anr_report.txt", text)
                        Log.wtf(TAG, text)
                        // Re-sincronizar el ping para no duplicar informes.
                        mainThreadResponded = true
                    }
                } catch (_: InterruptedException) {
                    return@Thread
                } catch (_: Throwable) {
                    // El watchdog nunca debe tumbar la app.
                }
            }
        }, "tetris-anr-watchdog")
        thread.isDaemon = true
        thread.start()
    }
}
