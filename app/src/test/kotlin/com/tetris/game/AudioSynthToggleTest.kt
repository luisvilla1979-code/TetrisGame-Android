package com.tetris.game

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.tetris.game.core.audio.AudioSynth
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Verifica el contrato de los conmutadores de AudioSynth: los setters deben
 * actualizar las guardas que consultan los caminos de reproducción reales
 * (play/vibrate), no solo los getters públicos.
 *
 * Regresión: setSfxEnabled/setVibrationEnabled escribían únicamente
 * isSfxEnabled/isVibrationEnabled (campos que ningún camino de reproducción
 * lee), dejando sfxEnabled/vibrationEnabled permanentemente en true → el
 * toggle de "Efectos de sonido" no silenciaba nada.
 */
@RunWith(RobolectricTestRunner::class)
class AudioSynthToggleTest {

    private lateinit var synth: AudioSynth

    @Before
    fun setUp() {
        synth = AudioSynth(ApplicationProvider.getApplicationContext<Context>())
    }

    @After
    fun tearDown() {
        synth.release()
    }

    /** Lee el campo privado que consultan las guardas de reproducción. */
    private fun guard(name: String): Boolean {
        val field = AudioSynth::class.java.getDeclaredField(name)
        field.isAccessible = true
        return field.getBoolean(synth)
    }

    @Test
    fun sfxSetter_actualizaLaGuardaReal() {
        synth.setSfxEnabled(false)
        assertFalse("play() debe silenciarse", guard("sfxEnabled"))
        assertFalse("getter público debe reflejar el estado", synth.isSfxEnabled)

        synth.setSfxEnabled(true)
        assertTrue("play() debe volver a sonar", guard("sfxEnabled"))
        assertTrue(synth.isSfxEnabled)
    }

    @Test
    fun vibrationSetter_actualizaLaGuardaReal() {
        synth.setVibrationEnabled(false)
        assertFalse("vibrate() debe silenciarse", guard("vibrationEnabled"))
        assertFalse("getter público debe reflejar el estado", synth.isVibrationEnabled)

        synth.setVibrationEnabled(true)
        assertTrue("vibrate() debe volver a vibrar", guard("vibrationEnabled"))
        assertTrue(synth.isVibrationEnabled)
    }

    @Test
    fun musicSetter_actualizaAmbosCampos_comoContratoDeReferencia() {
        synth.setMusicEnabled(false)
        assertFalse(guard("musicEnabled"))
        assertFalse(synth.isMusicEnabled)

        synth.setMusicEnabled(true)
        assertTrue(guard("musicEnabled"))
        assertTrue(synth.isMusicEnabled)
    }

    @Test
    fun valoresPorDefecto_todoActivado() {
        assertTrue(guard("sfxEnabled"))
        assertTrue(guard("vibrationEnabled"))
        assertTrue(guard("musicEnabled"))
        assertEquals(true, synth.isSfxEnabled)
        assertEquals(true, synth.isVibrationEnabled)
        assertEquals(true, synth.isMusicEnabled)
    }
}
