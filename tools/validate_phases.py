#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""VALIDACIÓN RC7 — 5 fases diseñadas a mano (niveles 5/10/15/20/25).

Filosofía: formaciones deliberadas estilo Tetris NES (masas orgánicas,
escalones rotos, pozos, muescas). NO aleatorias.

Reglas comprobadas por fase:
  1. Ninguna fila con > 6 bloques (nunca casi-llena).
  2. Al menos 2 huecos por fila.
  3. Ninguna columna con run vertical >= 5 (sin paredes).
  4. Zona de spawn (filas 0..2, columnas 3..6) 100% libre.
  5. Simulación: las 7 piezas x 4 rotaciones, soltadas desde el spawn,
     aterrizan SIN lock-out (ninguna celda por encima de y=0) -> no Game
     Over inmediato.
  6. Caminos razonables: existe >= 1 canal de 2 columnas contiguas
     limpias que cruza todo el patrón (o 2 canales semi-limpios).
  7. Dificultad creciente entre fases (bloques totales y altura).
"""
import sys

W = 10          # columnas del tablero (Board.BOARD_COLUMNS)
ROWS = 20       # filas visibles (Board.BOARD_ROWS)
SPAWN_X = 3     # Board.SPAWN_X
SPAWN_Y = -1    # Board.SPAWN_Y

# --- Las 7 piezas SRS: (dx, dy) relativos al anchor, rotación 0 (spawn) ---
PIECES = {
    "I": [(0, 1), (1, 1), (2, 1), (3, 1)],
    "J": [(0, 0), (0, 1), (1, 1), (2, 1)],
    "L": [(2, 0), (0, 1), (1, 1), (2, 1)],
    "O": [(1, 0), (2, 0), (1, 1), (2, 1)],
    "S": [(1, 0), (2, 0), (0, 1), (1, 1)],
    "T": [(1, 0), (0, 1), (1, 1), (2, 1)],
    "Z": [(0, 0), (1, 0), (1, 1), (2, 1)],
}
# 4 rotaciones por pieza (spawn, CW, 180, CCW) sobre bounding box 4x4
def rotate90(shape):
    return [(y, 3 - x) for (x, y) in shape]

ROTATIONS = {}
for name, spawn in PIECES.items():
    rots = []
    s = spawn
    for _ in range(4):
        rots.append(sorted(s))
        s = rotate90(s)
    ROTATIONS[name] = rots

# --- Los 5 patrones diseñados (arriba -> abajo; la última fila toca el suelo) ---
# Cada patrón se coloca en la BASE del tablero: fila len(patron)-1 -> y=19
#
# Filosofía de diseño (Tetris NES) — PROPUESTA 2:
#   * CADA FASE tiene canales/pozos en POSICIONES DIFERENTES -> el jugador
#     tiene que leer el tablero, no memorizar una estrategia única.
#   * Formas reconocibles, escalones rotos, muescas (nunca muros >= 5).
#   * La dificultad viene de la FORMA (huecos, alturas, entradas), no solo
#     de la cantidad de bloques.
#   * Spawn siempre seguro; siempre existe >= 1 canal limpio o 2 semi.
PATTERNS = {
    # FASE 1 — "Colinas suaves": dos montículos redondeados, mucho aire,
    # canal amplio a la DERECHA (cols 7-8). Adaptación. 13 bloques.
    5: [
        "......X...",   # y=15
        ".....XX...",   # y=16
        "....XX....",   # y=17
        "...XXX....",   # y=18
        "..XXXXX...",   # y=19 (suelo)
    ],
    # FASE 2 — "Pozos gemelos": pilar con muesca + meseta central
    # escalonada + bloques a la derecha; DOS pozos (cols 1-2 y 5-6).
    # Nada que ver con F1. 21 bloques.
    10: [
        "X..XX.....",   # y=14
        "X..XX..X..",   # y=15
        "X..X......",   # y=16 (muesca)
        "...XX..XX.",   # y=17 (muesca pilar)
        "X......XX.",   # y=18 (muesca meseta)
        "X..XXX..XX",   # y=19
    ],
    # FASE 3 — "Acantilados": dos acantilados laterales que se estrechan y
    # ensanchan, canal CENTRO-IZQUIERDA (cols 3-4-5), torre derecha con
    # muescas. Más de una zona. 29 bloques.
    15: [
        "XXX...XX..",   # y=13
        "XXX...XX..",   # y=14
        "X......XX.",   # y=15 (muesca izq)
        "XX......X.",   # y=16 (rompe muro col7)
        ".......X..",   # y=17 (hueco central)
        "XX.....XX.",   # y=18 (muesca der)
        "XXX...XX..",   # y=19
    ],
    # FASE 4 — "Ruinas": tres torres de alturas distintas con
    # ventanas/muescas, canal a la DERECHA (cols 8-9), huecos pequeños.
    # Varias alturas, obliga a pensar. 35 bloques.
    20: [
        "XX..XX....",   # y=11
        "XX..XXX...",   # y=12
        "....XXX...",   # y=13 (muesca izq)
        "XX..XXX...",   # y=14
        "XX.....X..",   # y=15 (muesca central)
        ".....XX...",   # y=16 (muesca izq)
        "XX........",   # y=17 (muesca central)
        "XX...XXX..",   # y=18
        "XXX..XXX..",   # y=19
    ],
    # FASE 5 — "Fortaleza": la gran final, la más densa; dos masas
    # laterales con patios intermedios, canal CENTRAL (cols 4-5) + entrada
    # semi a la derecha (8-9). Varias zonas de entrada. 41 bloques.
    25: [
        "XXX..XX...",   # y=10
        "XXX..XX...",   # y=11
        "......XX..",   # y=12 (rompe muro col0)
        "XXX..XX...",   # y=13
        "XXX.......",   # y=14 (muesca der)
        ".......X..",   # y=15 (centinela)
        "XXX..XX...",   # y=16
        "X.....XX..",   # y=17 (muesca izq)
        "XXX..XX...",   # y=18
        "XXX..XXX..",   # y=19
    ],
}

def build_grid(rows):
    """Patrón -> grid 10xROWS (1=bloque), anclado en la base del tablero."""
    grid = [[0] * ROWS for _ in range(W)]
    top = ROWS - len(rows)
    for i, row in enumerate(rows):
        assert len(row) == W, f"fila {i} con {len(row)} columnas"
        y = top + i
        for x, ch in enumerate(row):
            if ch == 'X':
                grid[x][y] = 1
    return grid, top

def runs(col):
    best = run = 0
    for v in col:
        if v:
            run += 1
            best = max(best, run)
        else:
            run = 0
    return best

def sim_drop(grid, shape):
    """Suelta la pieza (shape rotado) desde el spawn en caída recta.
    Devuelve True si aterriza sin lock-out (ninguna celda en y < 0)."""
    x, y = SPAWN_X, SPAWN_Y
    while True:
        ny = y + 1
        ok = True
        for (bx, by) in shape:
            px, py = bx + x, by + ny
            if not (0 <= px < W and py < ROWS and not (py >= 0 and grid[px][py])):
                ok = False
                break
        if not ok:
            break
        y = ny
    # aterrizaje: comprobar lock-out
    for (bx, by) in shape:
        py = by + y
        if py < 0:
            return False  # parte de la pieza queda por encima de y=0
    return True

def find_canals(grid, rows, top):
    """Canales limpios: pares de columnas contiguas sin bloques en ninguna
    de las filas del patrón. Devuelve lista de (col, tipo) donde tipo:
    'limpio' = 0 bloques en ambas columnas, 'semi' = <=1 bloque total."""
    h = len(rows)
    canals = []
    for c in range(W - 1):
        total = 0
        clean = True
        for i in range(h):
            y = top + i
            if grid[c][y] or grid[c + 1][y]:
                clean = False
                total += grid[c][y] + grid[c + 1][y]
        if clean:
            canals.append((c, 'limpio'))
        elif total <= 1:
            canals.append((c, 'semi'))
    return canals

def validate(level, rows):
    grid, top = build_grid(rows)
    h = len(rows)
    errs = []
    warnings = []

    per_row = [sum(grid[x][y] for x in range(W)) for y in range(top, ROWS)]
    per_col = [sum(grid[x][y] for y in range(top, ROWS)) for x in range(W)]
    total = sum(per_row)

    # 1. Filas no casi-llenas (max 6) y 2. al menos 2 huecos
    for i, n in enumerate(per_row):
        if n > 6:
            errs.append(f"fila {top+i}: {n} bloques (max 6)")
        if W - n < 2:
            errs.append(f"fila {top+i}: solo {W-n} huecos (min 2)")

    # 3. Sin muros verticales (run < 5)
    for c, n in enumerate(per_col):
        if n == h:
            errs.append(f"columna {c}: completamente llena")
        r = runs([grid[c][y] for y in range(top, ROWS)])
        if r >= 5:
            errs.append(f"columna {c}: muro vertical de {r} (max 4)")

    # 4. Zona de spawn libre (filas 0..2, columnas 3..6)
    spawn_blocks = sum(grid[x][y] for x in range(3, 7) for y in range(0, 3))
    if spawn_blocks:
        errs.append(f"spawn bloqueado: {spawn_blocks} bloques en filas 0-2, cols 3-6")

    # 5. Simulación de caída: 7 piezas x 4 rotaciones sin lock-out
    locked = []
    for name in sorted(PIECES):
        for ri, rot in enumerate(ROTATIONS[name]):
            if not sim_drop(grid, rot):
                locked.append(f"{name}R{ri}")
    if locked:
        errs.append("Game Over inmediato (lock-out) con: " + ", ".join(locked))

    # 6. Caminos razonables: >= 1 canal limpio o >= 2 semi
    canals = find_canals(grid, rows, top)
    clean = [c for c, t in canals if t == 'limpio']
    semi = [c for c, t in canals if t == 'semi']
    if not clean and len(semi) < 2:
        errs.append(f"sin caminos razonables (canales limpios={clean}, semi={semi})")

    # 7. Espacio superior de maniobra: el patrón nunca sube de y=8
    if top < 8:
        warnings.append(f"patrón alto: ocupa hasta y={top} (deja {top} filas libres)")

    return errs, warnings, total, h, per_row, per_col, clean, semi

print("=" * 78)
print("DISEÑO RC7 — 5 FASES (patrones deliberados, filosofía Tetris NES)")
print("=" * 78)

prev_total = 0
prev_h = 0
all_ok = True
for level in sorted(PATTERNS):
    rows = PATTERNS[level]
    errs, warnings, total, h, per_row, per_col, clean, semi = validate(level, rows)

    fase = {5: 1, 10: 2, 15: 3, 20: 4, 25: 5}[level]
    grows = total > prev_total and h >= prev_h

    print(f"\n--- FASE {fase} (nivel {level}) — {total} bloques, {h} filas "
          f"({'crece' if grows else 'NO CRECE'}) ---")

    # visualización: tablero completo con el patrón en la base
    grid, top = build_grid(rows)
    print("    y | " + "0123456789" + "   (filas del tablero)")
    for y in range(0, ROWS):
        rowstr = "".join("#" if grid[x][y] else "." for x in range(W))
        mark = " <== patrón" if y >= top else ""
        print(f"   {y:2d} | {rowstr}{mark}")

    # resumen de filas
    rowinfo = " ".join(f"y{top+i}:{n}" for i, n in enumerate(per_row))
    print(f"    bloques/fila: {rowinfo}")
    print(f"    canales limpios: {clean} | semi: {semi}")
    for w in warnings:
        print(f"    ⚠ {w}")

    if errs:
        all_ok = False
        print("    ✗ ERRORES:")
        for e in errs:
            print(f"      - {e}")
    else:
        print("    ✓ OK (todas las validaciones pasan)")

    prev_total = total
    prev_h = h

# ---------------------------------------------------------------------------
# AJUSTE 4 — SIMULACIÓN SEMIALEATORIA DE JUEGO sobre cada patrón.
# Objetivo: detectar patrones "técnicamente válidos pero jugablemente malos",
# es decir, configuraciones donde una colocación razonable deja agujeros
# irrecuperables casi siempre (demasiado tipo puzzle, una única pieza válida).
# El bot juega con una heurística simple (prioriza completar filas y evitar
# huecos) y se mide cuántas piezas aguanta antes de tocar la zona de spawn.
# Un patrón con el que el bot muere en < 30 piezas de forma consistente en
# varias semillas es sospechoso de ser un puzzle, no una pila jugable.
# ---------------------------------------------------------------------------
print("\n" + "=" * 78)
print("AJUSTE 4 — SIMULACIÓN SEMIALEATORIA (detección de patrones tipo puzzle)")
print("=" * 78)

# Piezas con 4 rotaciones (reusar ROTATIONS) y selección semialeatoria del
# tipo: las 7 piezas en bolsa (7-bag) barajada, como el juego real.
import random as _rnd

def simulate_play(rows, pieces_count=60, seed=0):
    """Juega `pieces_count` piezas con heurística simple sobre el patrón.
    Devuelve (piezas_jugadas, altura_max, huecos_finales)."""
    rnd = _rnd.Random(seed)
    grid = [[0] * ROWS for _ in range(W)]
    top0 = ROWS - len(rows)
    for i, row in enumerate(rows):
        for x, ch in enumerate(row):
            if ch == 'X':
                grid[x][top0 + i] = 1

    bag = []
    played = 0
    max_h = 0

    def col_height(c):
        for y in range(ROWS):
            if grid[c][y]:
                return y
        return ROWS

    def drop(shape):
        nonlocal played, grid, max_h
        best = None
        # evaluar todas las rotaciones x columnas
        for rot in shape:
            # bounding box del patrón rotado
            min_x = min(b[0] for b in rot)
            max_x = max(b[0] for b in rot)
            for x in range(-min_x, W - max_x):
                # y de aterrizaje
                y = -1
                while True:
                    ny = y + 1
                    ok = True
                    for (bx, by) in rot:
                        px, py = bx + x, by + ny
                        if not (0 <= px < W and py < ROWS and not (py >= 0 and grid[px][py])):
                            ok = False
                            break
                    if not ok:
                        break
                    y = ny
                # lock-out: si alguna celda queda por encima de y=0, descartar
                if any(by + y < 0 for (_, by) in rot):
                    continue
                # puntuación heurística
                sim = [row[:] for row in grid]
                for (bx, by) in rot:
                    px, py = bx + x, by + y
                    if 0 <= px < W and 0 <= py < ROWS:
                        sim[px][py] = 1
                # líneas completas
                full = sum(1 for yy in range(ROWS) if all(sim[xx][yy] for xx in range(W)))
                # huecos (celda vacía con bloque encima)
                holes = 0
                for xx in range(W):
                    seen = False
                    for yy in range(ROWS):
                        if sim[xx][yy]:
                            seen = True
                        elif seen:
                            holes += 1
                # altura máxima
                hmax = max((next((yy for yy in range(ROWS) if sim[xx][yy]), ROWS) for xx in range(W)), default=ROWS)
                score = full * 1000 - holes * 30 - hmax
                if best is None or score > best[0]:
                    best = (score, x, y, rot)
        if best is None:
            return played, max_h, 0
        _, x, y, rot = best
        for (bx, by) in rot:
            px, py = bx + x, by + y
            if 0 <= px < W and 0 <= py < ROWS:
                grid[px][py] = 1
        # limpiar filas completas
        new_grid = [row[:] for row in grid]
        write = ROWS - 1
        for yy in range(ROWS - 1, -1, -1):
            if all(grid[xx][yy] for xx in range(W)):
                continue
            for xx in range(W):
                new_grid[xx][write] = grid[xx][yy]
            write -= 1
        for yy in range(write + 1):
            for xx in range(W):
                new_grid[xx][yy] = 0
        grid = new_grid
        played += 1
        # altura máxima actual
        cur = max((next((yy for yy in range(ROWS) if grid[xx][yy]), ROWS) for xx in range(W)), default=ROWS)
        max_h = max(max_h, cur)
        # muerte: la pila toca la zona de spawn (y <= 2)
        if cur <= 2:
            return played, max_h, 0
        return None

    while played < pieces_count:
        if not bag:
            bag = list(PIECES.keys())
            rnd.shuffle(bag)
        name = bag.pop()
        res = drop(ROTATIONS[name])
        if res is not None:
            return res
    # contar huecos finales
    holes = 0
    for xx in range(W):
        seen = False
        for yy in range(ROWS):
            if grid[xx][yy]:
                seen = True
            elif seen:
                holes += 1
    return played, max_h, holes

SEEDS = [1, 2, 3, 4, 5]
sim_all_ok = True
for level in sorted(PATTERNS):
    rows = PATTERNS[level]
    survivals = []
    for s in SEEDS:
        played, max_h, holes = simulate_play(rows, pieces_count=60, seed=s)
        survivals.append(played)
    avg = sum(survivals) / len(survivals)
    min_s = min(survivals)
    ok = avg >= 40 and min_s >= 25
    if not ok:
        sim_all_ok = False
    print(f"    Fase { {5:1,10:2,15:3,20:4,25:5}[level] } (nivel {level}): "
          f"supervivencia por semilla={survivals} → media={avg:.0f} "
          f"{'✓ jugable' if ok else '✗ SOSPECHOSO (tipo puzzle)'}")

print("\n" + "=" * 78)
if all_ok and sim_all_ok:
    print("VALIDACIÓN FINAL OK — los 5 patrones pasan todas las restricciones y la simulación")
else:
    print("VALIDACIÓN CON ERRORES — revisar")
    sys.exit(1)
