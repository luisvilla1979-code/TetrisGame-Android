# CHANGELOG RC8.2 — Estado Limpio + Curva de Velocidad Recalibrada

**Fecha**: 2026-08-08
**Base**: RC8.1 (140 tests, 0 fallos)
**Tests finales**: 146 tests, 0 fallos

---

## 1. BUGFIX — CONTINUAR aparecía al pulsar JUGAR

### Causa raíz
`_hasStarted` se ponía a `true` en `startGame()` y **nunca se reseteaba a `false`** al salir al menú. El ViewModel, siendo singleton, conservaba el flag entre pantallas. Al reentrar a GameScreen, `LaunchedEffect { if (!hasStarted) startGame() }` no se ejecutaba y el juego heredaba el estado sucio de la partida anterior (isGameOver=true, credits>0) → GameOver overlay con CONTINUAR visible.

### Fallos adicionales
- **Back + SALIR reanudaba el juego en background**: `dismissBackConfirm()` llamaba a `togglePause()` + `startGravity()` antes de salir al menú, causando que la partida siguiera corriendo (piezas caían, CPU consumida, eventual Game Over fantasma).
- **Estado sucio sobrevivía**: score, lines, level, credits, isGameOver, isFinished, isPaused, _initialsPending, gravityJob — todo intacto.

### Corrección
- **`TetrisViewModel.abandonGame()`** — nuevo método: detiene gravedad, cancela celebraciones, resetea `_hasStarted = false`, limpia `_showBackConfirm`, `_initialsPending`.
- **`MainActivity.onExit`** — ahora llama a `abandonGame()` antes de cambiar pantalla.
- **`GameScreen` Back Confirm SALIR** — llama a `abandonGame()` en vez de `dismissBackConfirm()` (que reanudaba el juego).

### Flujo correcto
```
ABANDONAR (Back→SALIR o GameOver→SALIR)
  → abandonGame(): stopGravity, hasStarted=false, limpieza
  → screen = MAIN_MENU
  → JUGAR → GameScreen → LaunchedEffect → hasStarted=false → startGame()
  → PARTIDA NUEVA COMPLETAMENTE LIMPIA
```

---

## 2. CURVA DE VELOCIDAD RECALIBRADA

### Curva anterior (GRAVITY_RATE=0.844, MIN_SPEED_MS=40)
| Nivel | Normal | Fácil | Difícil |
|---|---|---|---|
| 1 | 1000 | 1250 | 833 |
| 10 | 217 | 271 | 181 |
| 20 | **40** ⚠️ | 50 | **33** ⚠️ |
| 25 | **40** ⚠️ | 50 | **33** ⚠️ |

A nivel 20+ Normal: 40ms/fila = 25 piezas/segundo → injugable con pantalla táctil.

### Nueva curva (GRAVITY_RATE=0.925, MIN_SPEED_MS=80)
| Nivel | Normal | Fácil (×0.80) | Difícil (×1.20) | Objetivo |
|---|---|---|---|---|
| 1 | 1000 | 1250 | 833 | ~1000 |
| 5 | 732 | 915 | 610 | ~700 |
| 10 | 497 | 621 | 414 | ~500 |
| 15 | 338 | 422 | 281 | ~350 |
| 20 | 230 | 287 | 191 | 180-220 |
| 25 | 156 | 195 | 130 | 120-160 |

**Factores de dificultad**: sin cambios (0.80 / 1.0 / 1.20). Separación clara en las 3 dificultades.

---

## 3. TESTS AÑADIDOS (7 nuevos, total 146 → +6 neto)

| Test | Descripción |
|---|---|
| **Test A** | startGame limpia todo estado anterior (GameOver, créditos, score, nivel) |
| **Test A2** | startGame tras continue con último crédito + muerte → estado limpio |
| **Test B** | Abandonar partida (Back+SALIR) → nueva partida con score=0, credits=inicial |
| **Test C** | Continue NO disponible al iniciar partida nueva; SÍ tras Game Over |
| **Test D** | Regresión RC8.1: último crédito continue no activa isFinished |
| **Test E** | Curva de velocidad: monótona decreciente, sin absurdos, rango jugable, 3 dificultades diferenciadas |

Nota: `LevelSystemTest.kt` se actualizó para reflejar los nuevos valores de GRAVITY_RATE y MIN_SPEED_MS (3 tests recalibrados, no son tests netos nuevos — los 7 nuevos están en `Rc7PhaseContinueTest.kt`).

---

## 4. APKs

- **Debug**: `app/build/outputs/apk/debug/app-debug.apk`
- **Release**: `app/build/outputs/apk/release/app-release.apk`

---

## 5. ARCHIVOS MODIFICADOS

| Archivo | Cambio |
|---|---|
| `TetrisViewModel.kt` | +`abandonGame()` (23 líneas) |
| `MainActivity.kt` | `onExit` → +`abandonGame()` |
| `GameScreen.kt` | SALIR Back Confirm → `dismissBackConfirm()` → `abandonGame()` |
| `LevelSystem.kt` | `GRAVITY_RATE` 0.844→0.925, `MIN_SPEED_MS` 40→80 |
| `LevelSystemTest.kt` | Recalibrado a nueva curva |
| `Rc7PhaseContinueTest.kt` | +7 tests RC8.2 |
| `CHANGELOG_RC8.2.md` | Este documento |

---

## 6. NO MODIFICADO

- Board, canPlace, clearLines, Starter Blocks, fases, patrones de fase
- Fondos escénicos (ScenicBackgrounds.kt)
- Sistema de Continue (créditos, consumo, regeneración)
- Sistema de vueltas, victoria nivel 25, puntuación
- Back unificado, selector de nivel inicial, dificultad (factores)
- Audio, vibración, récords
