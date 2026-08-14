# RC8.3 — Transiciones de Fase Reales

**Fecha:** 8 de agosto de 2026  
**Base:** RC8.2  
**Tests:** 154 PASS / 0 FAIL  

---

## 🎯 Objetivo

Cuando el jugador completa los niveles 5, 10, 15, 20, se produce una **transición real de fase**:
- El tablero se limpia completamente
- Se colocan los Starter Blocks de la **nueva** fase
- Se muestra una celebración específica de fase ("¡FASE 2!", "¡FASE 3!", etc.)
- Se conserva puntuación, líneas, créditos, vuelta y dificultad

El nivel 25 mantiene su comportamiento de victoria sin cambios.

## 🔧 Cambios en el Motor

### `GameEngine.kt`

| Cambio | Descripción |
|---|---|
| `GameState.isPhaseTransition` (nuevo) | Flag booleano: `true` cuando el cambio de nivel implica cambio de fase |
| Campo `isPhaseTransition` (engine) | Se activa en `lockPiece()` al cruzar fase, se limpia en `setCelebrating(false)` |
| Lógica de transición corregida | **Antes:** board.clear() al cruzar fase, pero starter blocks solo en niveles milestone (5,10,15,20,25) → tablero vacío al empezar fase nueva. **Ahora:** board.clear() + `StarterBlocks.typedPatternForPhase(newPhase)` coloca los bloques de la nueva fase (F2 tras nivel 5, F3 tras 10, etc.) |
| `setCelebrating(false)` | Limpia `isPhaseTransition` al salir de celebración |

**Flujo corregido:**
```
lockPiece() → level=6, newPhase=2 > oldPhase=1 →
  board.clear()
  board.placeStarterBlocksTyped(StarterBlocks.typedPatternForPhase(2))  // ← NUEVO
  isPhaseTransition = true                                              // ← NUEVO
  publish() → GameState(phase=2, level=6, isPhaseTransition=true)
```

### `LevelUpOverlay` (GameScreen.kt)

| Cambio | Descripción |
|---|---|
| Nuevos parámetros: `phase`, `isPhaseTransition` | Recibe el contexto de fase para diferenciar la UI |
| Texto principal | Fase: "¡FASE 2!" · Nivel normal: "LEVEL UP!" / "LEVEL COMPLETED!" |
| Cartel `RetroDancer` | Fase: "FASE\n2" · Nivel normal: "LEVEL\n6" |
| Subtítulo | Fase: "¡NUEVA FASE!" · Nivel normal: "¡NEXT LEVEL!" |
| `variant` (bailarina) | Ya mapea a la fase correcta (0=F1, 1=F2, 2=F3, 3=F4, 4=F5) |

## 🧪 Tests Nuevos (RC8.3)

| Test | Verifica |
|---|---|
| `startGame en nivel 6 coloca F2 no F1` | 22 bloques F2, no 13 de F1 |
| `startGame en nivel 5 coloca F1` | 13 bloques F1 |
| `continueGame en nivel 6 coloca F2` | Continue mantiene fase y bloques correctos |
| `continueGame en nivel 17 coloca F4` | 35 bloques F4 |
| `isPhaseTransition true al cruzar fase` | Bot juega 5→6: flag=true, board=22 bloques F2, score conservado |
| `nivel 4 a 5 NO provoca reset` | Misma fase → sin board.clear() (>13 bloques en board) |
| `victoria nivel 25 no activa isPhaseTransition` | isFinished=true, isPhaseTransition=false |
| `transicion 10→11 coloca F3` | Bot juega 10→11: board=26 bloques F3, level=11, phase=3 |

## 📊 Tablero por Fase

| Fase | Niveles | Starter Blocks | Bloques |
|---|---|---|---|
| F1 | 1-5 | "Colinas suaves" | 13 |
| F2 | 6-10 | "Pozos gemelos" | 22 |
| F3 | 11-15 | "Acantilados" | 26 |
| F4 | 16-20 | "Ruinas" | 35 |
| F5 | 21-25 | "Fortaleza" | 40 |

## 🔒 Invariantes Mantenidos

- ✅ Curva de velocidad RC8.2 intacta (GRAVITY_RATE=0.925, MIN_SPEED_MS=80)
- ✅ Patrones Starter Blocks sin modificar
- ✅ Fondos escénicos sin cambios
- ✅ Back bloqueado durante celebración
- ✅ Créditos NO se regeneran al cambiar de fase
- ✅ Continue funciona con fase correcta (nivel 17 → F4)
- ✅ Victoria nivel 25 sin cambios (isFinished=true, sin transición)
- ✅ `abandonGame()` RC8.2 intacto
- ✅ `Board.kt`, `canPlace`, `clearLines` sin modificar

## 📦 APKs

| Tipo | Ruta | Tamaño |
|---|---|---|
| Debug | `app/build/outputs/apk/debug/app-debug.apk` | 15 MB |
| Release | `app/build/outputs/apk/release/app-release.apk` | 2.3 MB |
