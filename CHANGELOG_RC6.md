# TETRIS ANDROID

**Versión:** RC6 (Release)

**Fecha:** 2026-08-07

**Estado de la versión:** Release Candidate (corrección crítica del bug de "sombras")

---

## Corrección crítica: eliminadas las "sombras" del tablero — solo bloques reales (RC6)

### Problema detectado

Desde el nivel 5 aparecían sombras o bloques semitransparentes dentro del tablero que **parecían bloques sólidos pero las piezas los atravesaban**, generando confusión.

### Causa raíz (identificada y verificada)

Los Starter Blocks **ya eran bloques reales** (se insertan en `Board.cells` como `CellType.FIXED` con tipo de pieza en `pieceGrid`: colisionan, completan líneas y se limpian — verificado por tests). El problema visual era otro:

- El área del tablero se dibujaba sobre **fondos escénicos animados** (`BoardBackgrounds.kt`, `BoardBgModifier.kt`, `GameBackground.kt`): 20 paisajes que cambiaban por nivel (SUNSET, CITY, MOUNTAINS, SPACE…).
- Esos paisajes dibujaban **siluetas, edificios, montañas y formas semitransparentes** que, a través de las celdas vacías del tablero, se veían como "bloques del Tetris".
- Al ser decoración del fondo (no celdas FIXED), **las piezas los atravesaban** → la confusión exacta que reportó el usuario.
- Además existía la **pieza fantasma (ghost)**: una capa visual semitransparente dibujada fuera del estado del tablero, prohibida por el usuario.

### Qué se eliminó

1. **Fondos escénicos del tablero eliminados por completo:**
   - Borrados `BoardBackgrounds.kt` (20 escenas + `BoardBackground`), `BoardBgModifier.kt` (modificador `boardBg` con 20 escenas) y `GameBackground.kt`.
   - El área del tablero ahora usa un **fondo plano opaco uniforme** (`Color(0xFF0B0E1A)`).
   - Nada se dibuja dentro del tablero que no viva en la matriz lógica del juego.

2. **Pieza fantasma (ghost piece) eliminada del render** (`BoardComponents.kt`):
   - Se eliminó el dibujo semitransparente de la guía de caída (relleno alpha 0.16 + borde alpha 0.55).
   - Ahora solo se pinta el estado real: celdas FIXED y pieza activa.

3. **Overlay de diagnóstico visual eliminado** (`StarterBlocksDebug.VISUAL_DEBUG` + `drawStarterDebugOverlay`):
   - El marcado de diagnóstico (borde rojo + "S" sobre celdas starter) era otro overlay; eliminado del render y de `StarterBlocksDebug`.

### Qué se mantiene (verificado por tests)

- **Starter Blocks = bloques reales del tablero**: se insertan en la matriz `Board.cells` + `pieceGrid`, exactamente igual que los bloques colocados por el jugador.
- **Colisión real**: `canPlace()` rechaza cualquier pieza que intente ocupar una celda starter; las piezas se apoyan sobre ellos.
- **Líneas**: los starters participan en completar líneas y **desaparecen al limpiarlas** (`clearLines`).
- **Render idéntico**: cada celda FIXED (starter, basura o pila) se pinta con el mismo `drawShadowedCell` y el color de su `PieceType` — sin diferencia visual entre bloques de inicio y bloques del jugador.
- **Generación jugable**: nunca bloquea una columna completa, la zona de spawn (filas 0-1) conserva 2+ columnas libres (`StarterBlocks.isValid`), y cada fila tiene huecos garantizados.
- **Niveles con bloques de inicio**: 5, 8, 10, 12, 15, 18, 20.

### Archivos tocados

- **ELIMINADOS**: `ui/components/BoardBackgrounds.kt`, `ui/components/BoardBgModifier.kt`, `ui/components/GameBackground.kt`.
- `ui/screens/GameScreen.kt` — fondo plano opaco en el área del tablero; sin `boardBg` ni `GameBackground`.
- `ui/components/BoardComponents.kt` — sin ghost piece, sin overlay de starter; doc actualizada.
- `core/game/StarterBlocksDebug.kt` — eliminado `VISUAL_DEBUG` (solo quedan trazas de log, purgadas por R8 en Release).
- `app/build.gradle.kts` — versionCode 6 / versionName "RC6".
- `test/.../FullVerificationTest.kt` — eliminado el test de escenas de fondo (el sistema ya no existe).

### Validación

- `:app:testDebugUnitTest`: **102 tests, 0 fallos** (se eliminó el test de escenas de fondo junto con el sistema; el resto idéntico a RC5, incluida la integración de Starter Blocks).
- `:app:assembleDebug` + `:app:assembleRelease`: BUILD SUCCESSFUL.
- `apksigner`: misma clave debug que RC1–RC5 → instalación encima sin desinstalar.
- `aapt`: versionName=RC6, versionCode=6.
- **Dex Release verificado**: 0 cadenas de diagnóstico activas ("MISMATCH", "celdas FIXED", "snapshot OK", "COLISI"), 0 referencias a `BoardScene`/`boardBg`/`GameBackground`/overlay. R8 eliminó la instrumentación y los fondos.
- Tests de integración que demuestran el comportamiento "bloques reales": almacenamiento en matriz, misma estructura que bloques del jugador, colisión, imposible atravesarlos, participación en líneas y limpieza, persistencia, posiciones ilegales, game over por bloqueo de spawn.

### Entregables

- `Tetris_RC6_Release.apk` (2,3 MB) — corregida, sin logs, sin fondos, sin ghost.
- `Tetris_RC6_Debug.apk` (15 MB) — idéntica lógica, con trazas de log `[STARTER_DBG]` (purgadas por R8 en Release).
