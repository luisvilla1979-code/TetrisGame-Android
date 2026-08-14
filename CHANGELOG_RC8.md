# CHANGELOG RC8 — Créditos Arcade + Fondos Escénicos + Back Seguro

**Fecha**: 2026-08-08
**Base**: RC7 (137 tests, 0 fallos)
**APKs**:
- Debug: `C:\Bunker\TetrisGame\app\build\outputs\apk\debug\app-debug.apk` (15 MB)
- Release: `C:\Bunker\TetrisGame\app\build\outputs\apk\release\app-release.apk` (2.3 MB)

---

## 1. CRÉDITOS ARCADE (sustituye CONTINUE de RC7)

- **GameState**: `continueAvailable: Boolean` → `credits: Int`
- Créditos iniciales según dificultad:
  - Fácil = 3 créditos
  - Normal = 2 créditos
  - Difícil = 1 crédito
- `continueGame()` consume 1 crédito; **el último crédito permite jugar normalmente, no activa victoria**
- `isFinished = true` SOLO se activa al completar el nivel 25 (victoria real) — nunca por agotar créditos ni por Game Over natural
- `declineContinue()` NO consume créditos y NO activa isFinished
- UI: Game Over muestra `CONTINUAR ×N` con los créditos restantes

### Archivos modificados
- `core/game/GameEngine.kt` — `credits` en lugar de `continueAvailable`, inicialización por dificultad
- `ui/viewmodel/TetrisViewModel.kt` — `startGame(difficulty=...)`, `requestBack()`, `requestBackAndPause()`, `dismissBackConfirm()`
- `ui/screens/GameScreen.kt` — overlay Game Over adaptado a créditos

---

## 2. BACK + PAUSA + CONFIRMACIÓN

- **Back UI** (flecha superior) y **Android Back** (gesto/botón) → mismo flujo: `requestBackAndPause()`
- Durante gameplay normal:
  1. Back → pausa inmediata
  2. Diálogo "¿SALIR DE LA PARTIDA?"
  3. [SEGUIR JUGANDO] → reanuda estado exacto, sin pérdida
  4. [SALIR] → menú principal, partida descartada, **NO consume créditos, NO genera Game Over**
- Game Over / Victoria → Back bloqueado (sus overlays controlan su propio flujo)
- Celebración → Back bloqueado totalmente para evitar estados inconsistentes
- `BackHandler` en MainActivity (Android nativo) usa exactamente el mismo método del ViewModel

### Archivos modificados
- `ui/viewmodel/TetrisViewModel.kt` — `requestBack()`, `requestBackAndPause()`, `dismissBackConfirm()`, `showBackConfirm: StateFlow`
- `ui/screens/GameScreen.kt` — botón Back adaptado, diálogo de confirmación, overlay de pausa condicionado
- `MainActivity.kt` — `BackHandler` para Android Back

---

## 3. FONDOS ESCÉNICOS (20 escenas + victoria)

### Diseño
- 20 paisajes completos dibujados con `Canvas` (arcos, círculos, paths, curvas)
- **Cero rectángulos** que puedan confundirse con celdas del Tetris
- **Alta visibilidad**: alpha entre 0.25 y 0.88, colores vivos pero diferenciados de las piezas
- Capa independiente **debajo** de `TetrisBoard` dentro del mismo `Box`

### Escenas por fase
| Fase | Niveles | Escenas |
|------|---------|---------|
| F1 | 1-4 | SUNSET, MOUNTAINS, FOREST, OCEAN |
| F2 | 6-9 | CITY, DESERT, BRIDGE, VOLCANO |
| F3 | 11-14 | CASTLE, RUINS, CLOUDS, TEMPLE |
| F4 | 16-19 | ICE, JUNGLE, PYRAMID, CANYON |
| F5 | 21-24 | SPACE, AURORA, NEBULA, GEARS |
| Victoria | 25 | Escena especial con trofeo y chispas |

### Asignación
- Niveles 5, 10, 15, 20 repiten la 1ª escena de su fase
- Cada fase expone al menos 3 escenas distintas
- El cambio de escena es perceptible al avanzar de nivel

### Nuevo archivo
- `ui/screens/ScenicBackgrounds.kt` — 822 líneas, 21 funciones `drawScene`

### Archivos modificados
- `ui/screens/GameScreen.kt` — `PhaseBackdropBrush` eliminado, reemplazado por `ScenicBackground(level=...)`

---

## 4. TESTS

- **140 tests, 0 fallos** (134 heredados RC7 + 6 nuevos)
- Tests de RC7 actualizados para el sistema de créditos:
  - `continueAvailable` → `credits`
  - "Nivel 25 con Normal = 2 continues" (antes "una sola vez")
  - "Segundo continue consume otro crédito" (antes "no ofrece continue")
  - "Créditos NO se regeneran al subir nivel" (antes "restablece continue")
  - "Créditos consumidos NO se recuperan al superar nivel"
  - "declineContinue NO consume créditos y no activa isFinished"
- 3 tests nuevos para fondos:
  - 20 escenas distintas + victoria
  - Cada fase ≥ 3 escenas
  - Nivel 25 escena especial distinta
- 3 tests nuevos para el bugfix RC8.1:
  - **Test 1**: último crédito permite jugar sin activar victoria (nivel 17, Difícil)
  - **Test 2**: continue con créditos restantes no activa isFinished
  - **Test 3**: victoria real nivel 25 activa isFinished, isGameOver=false

---

## 5. CONSERVADO DE RC7 (sin cambios)

- 25 niveles, 5 fases (5/10/15/20/25)
- Starter Blocks FIXED con tipos visuales (13/22/26/35/40)
- Selector de nivel inicial (1/5/10/15/20/25)
- Vueltas tras nivel 25 con velocidad incrementada
- Pantalla de victoria, celebración de nivel, confeti
- Audio, vibración, récords Top 10
- Dificultad (Fácil/Normal/Difícil) vía velocidad base
- Sistema de basura, T-Spin, combos
- Crash Reporter

---

## 6. RC8.1 BUGFIX — `isFinished` solo para victoria real (2026-08-08)

### Bugs encontrados y corregidos

**Bug #1 — Victory overlay falso al gastar el último crédito**
- `continueGame()` establecía `isFinished = true` cuando credits ≤ 0, causando que GameScreen mostrara el overlay de victoria incorrectamente.
- **Corrección**: eliminado el bloque `if (credits <= 0) { isFinished = true }`. El último crédito permite jugar normalmente.

**Bug #2 — CONTINUAR bloqueado incluso con créditos restantes**
- En juego real, `spawnNextPiece()` y `handleLineClears()` establecían `isFinished = true` durante un Game Over natural. El guard `state.isFinished` en `continueGame()` bloqueaba TODOS los continues porque `isFinished` ya era true antes de que el jugador pudiera pulsar CONTINUAR.
- **Los tests nunca detectaron esto** porque `forceGameOver()` solo ponía `isGameOver = true` sin tocar `isFinished`, simulando un Game Over que no coincidía con el flujo real de juego.
- **Corrección**: eliminado `isFinished = true` de `spawnNextPiece()` (línea 442) y `handleLineClears()` (línea 517).

**Bug #3 — `declineContinue()` activaba isFinished**
- `declineContinue()` establecía `isFinished = true` al declinar un continue.
- **Corrección**: eliminado. `isFinished` ya no se usa como flag de "partida cerrada".

### Regla definitiva
`isFinished = true` se establece **exclusivamente** al completar el nivel 25 (victoria real). Ningún otro camino del motor puede ponerlo a true.

### Archivos modificados
- `core/game/GameEngine.kt` — 4 `isFinished = true` eliminados; solo permanece el de victoria real (línea 486)
- `Rc7PhaseContinueTest.kt` — 3 aserciones actualizadas + 3 tests nuevos
- `CHANGELOG_RC8.md` — este documento
