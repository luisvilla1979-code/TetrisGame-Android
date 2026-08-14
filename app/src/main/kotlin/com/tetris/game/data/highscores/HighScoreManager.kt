package com.tetris.game.data.highscores

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** Una entrada de la tabla de récords. */
@Serializable
data class ScoreEntry(
    val initials: String,
    val score: Int,
    val level: Int,
    val lines: Int,
    val dateMillis: Long
)

/**
 * Lógica pura del Top 10 (independiente de Android, testeable en JVM).
 */
object Top10 {

    const val MAX_ENTRIES = 10

    /** Ordena las entradas por puntuación descendente y recorta a [MAX_ENTRIES]. */
    fun sortAndTrim(entries: List<ScoreEntry>): List<ScoreEntry> =
        entries.sortedByDescending { it.score }.take(MAX_ENTRIES)

    /** True si la puntuación entra en el Top 10 actual. */
    fun qualifies(entries: List<ScoreEntry>, score: Int): Boolean {
        if (score <= 0) return false
        if (entries.size < MAX_ENTRIES) return true
        return entries.minOfOrNull { it.score }?.let { score > it } ?: true
    }

    /** Inserta la entrada ordenada y recorta a [MAX_ENTRIES]. */
    fun insert(entries: List<ScoreEntry>, entry: ScoreEntry): List<ScoreEntry> =
        sortAndTrim(entries + entry)
}

/**
 * Persistencia de la tabla de récords (Top 10) con DataStore.
 * Los datos sobreviven al cierre de la aplicación.
 */
class HighScoreManager(private val context: Context) {

    private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "tetris_highscores")

    private val ENTRIES_KEY = stringPreferencesKey("entries_json")

    private val json = Json { ignoreUnknownKeys = true }

    /** Flujo observable con el Top 10 ordenado. */
    val entriesFlow: Flow<List<ScoreEntry>> = context.dataStore.data.map { prefs ->
        val raw = prefs[ENTRIES_KEY] ?: return@map emptyList()
        runCatching {
            json.decodeFromString<List<ScoreEntry>>(raw)
        }.getOrDefault(emptyList())
    }

    /** Última tabla persistida (para consultas puntuales). */
    suspend fun getEntries(): List<ScoreEntry> = context.dataStore.data.first()[ENTRIES_KEY]
        ?.let { raw -> runCatching { json.decodeFromString<List<ScoreEntry>>(raw) }.getOrNull() }
        ?: emptyList()

    /** True si la puntuación entraría hoy en el Top 10. */
    suspend fun qualifies(score: Int): Boolean = Top10.qualifies(getEntries(), score)

    /** Inserta una entrada, recorta a 10 y persiste. Devuelve la tabla final. */
    suspend fun insert(entry: ScoreEntry): List<ScoreEntry> {
        val updated = Top10.insert(getEntries(), entry)
        context.dataStore.edit { prefs ->
            prefs[ENTRIES_KEY] = json.encodeToString(updated)
        }
        return updated
    }

    /** Borra toda la tabla de récords. */
    suspend fun clear() {
        context.dataStore.edit { prefs ->
            prefs.remove(ENTRIES_KEY)
        }
    }
}
