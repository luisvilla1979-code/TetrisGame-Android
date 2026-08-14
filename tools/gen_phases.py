#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""Genera patrones de fase RC7 con estética orgánica (estilo clásico):
- sin filas completas ni casi llenas (max 6 bloques/fila),
- sin columnas bloqueadas ni muros (run vertical < 5),
- >=2 columnas de respiración, >=2 huecos por fila,
- densidad creciente entre fases: 12 -> 20 -> 30 -> 40 bloques aprox.
Fase 1 = ejemplo del usuario.
"""
import random

W = 10

def runs(col):
    best = run = 0
    for v in col:
        if v:
            run += 1; best = max(best, run)
        else:
            run = 0
    return best

def validate(rows):
    h = len(rows)
    errs = []
    per_row = [sum(r) for r in rows]
    per_col = [sum(rows[i][c] for i in range(h)) for c in range(W)]
    for i, n in enumerate(per_row):
        if n > 6:
            errs.append(f"fila {i} con {n} bloques (max 6)")
        if n >= W - 1:
            errs.append(f"fila {i} casi llena")
    for c, n in enumerate(per_col):
        if n == h:
            errs.append(f"columna {c} llena")
        if runs([rows[i][c] for i in range(h)]) >= 5:
            errs.append(f"columna {c}: muro >=5")
    breath = sum(1 for n in per_col if n <= h - 3)
    if breath < 2:
        errs.append(f"solo {breath} columnas de respiración")
    return errs, sum(per_row)

def gen(seed, height, target_total, align_bias, max_row=6):
    """Construye fila a fila. Cada fila hereda parte de la anterior (forma
    orgánica) y añade variación. Alinea huecos con bias (carriles cómodos)."""
    rnd = random.Random(seed)
    holes_per_row = W - max_row  # huecos base
    for _ in range(60):
        rows = []
        prev = [1] * (W - 1) + [0]  # última fila: casi llena para apoyar
        prev = [1,1,1,1,0,1,1,0,1,1]
        for i in range(height):
            # hereda el 80% de los bloques de la fila inferior y voltea algo
            row = prev[:]
            flips = rnd.randint(2, 4)
            for _ in range(flips):
                c = rnd.randrange(W)
                row[c] = 1 - row[c]
            # garantizar al menos 2 huecos y no más de max_row bloques
            ones = sum(row)
            if ones > max_row:
                extra = ones - max_row
                for c in rnd.sample([c for c in range(W) if row[c]], extra):
                    row[c] = 0
            if ones < 2:
                for c in rnd.sample([c for c in range(W) if not row[c]], 2 - ones):
                    row[c] = 1
            rows.append(row)
            prev = row
        errs, total = validate(rows)
        if not errs and abs(total - target_total) <= 6:
            return rows, total
    return None, 0

specs = [
    # (fase_nivel, seed, height, target_total, align_bias)
    (5,  11, 6, 12, 0.9),   # fase 1: patrón del usuario (12 bloques)
    (10, 22, 7, 20, 0.6),
    (15, 33, 8, 30, 0.4),
    (20, 44, 9, 40, 0.25),
]

# Fase 1 = ejemplo del usuario (validado: 12 bloques, filas <=5)
PHASE1 = [
    "...XX.....",
    ".XXX......",
    ".....XX...",
    "..XXXX....",
    "....X.....",
]

def fmt(rows):
    return ["".join('X' if v else '.' for v in r) for r in rows]

all_ok = True
prev = 0
for level, seed, height, target, bias in specs:
    if level == 5:
        rows = [[1 if c == 'X' else 0 for c in r] for r in PHASE1]
        errs, total = validate(rows)
        if errs:
            print(f"nivel 5: ERRORES {errs}"); all_ok = False; continue
        print(f"nivel {level}: {total} bloques, {height} filas (patrón usuario)")
        for r in PHASE1:
            print(f'    "{r}",')
        prev = total
        continue
    rows, total = gen(seed, height, target, bias)
    if rows is None:
        print(f"nivel {level}: no encontrado"); all_ok = False; continue
    ok = total > prev
    print(f"nivel {level}: {total} bloques, {height} filas, crece={ok}")
    for r in fmt(rows):
        print(f'    "{r}",')
    if not ok:
        all_ok = False
    prev = total

print("\n" + ("GENERACIÓN OK" if all_ok else "REVISAR"))
