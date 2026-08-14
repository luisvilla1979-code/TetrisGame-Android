# TETRIS ANDROID

**Versión:** RC1

**Fecha:** 2026-08-07

**Estado de la versión:** Release Candidate

---

## Nuevas funcionalidades

- **Selector de dificultad** (Ajustes → DIFICULTAD): tres niveles — Fácil, Normal y Difícil — que escalan la velocidad base de caída con un factor ×0.75 / ×1.0 / ×1.25. La progresión de los 20 niveles permanece idéntica en las tres opciones: velocidad final = velocidad base seleccionada × progresión del nivel. Normal es la opción por defecto. Diferencia perceptible desde el nivel 1.

## Mejoras

- **Previsualizaciones NEXT y HOLD con escalado dinámico**: el renderizado deja de usar un tamaño de bloque fijo y recalcula la celda con el espacio real disponible del contenedor. Las piezas llenan el recuadro, quedan perfectamente centradas y no se recortan en ninguna orientación (I, O, T, S, Z, J y L). Mantienen el mismo estilo gráfico (colores y sombras) que las piezas del tablero y la separación entre la primera y la segunda pieza NEXT. NEXT y HOLD quedan visualmente a tamaño idéntico.
- **Panel lateral rediseñado**: más ancho (hasta 118 dp) para dar espacio a las piezas, tarjetas a altura completa (elimina el vacío inferior), NEXT con doble espacio respecto a HOLD y estadísticas con tipografía monoespaciada de 19 sp.
- **Menú de dificultad simplificado**: eliminado el texto "(Recomendada)" y su resaltado dorado de la opción Normal. El menú muestra únicamente Fácil / Normal / Difícil, con Normal seleccionada por defecto y sin explicación adicional.

## Correcciones

- Ninguna corrección de comportamiento sobre la versión inmediatamente anterior. Esta candidata introduce funcionalidad y mejoras visuales sobre una base ya estabilizada.

## Optimización

- El renderizado de las previews elimina los topes de tamaño fijos (22 dp / ancho-menos-15) y resuelve la celda en una sola pasada dentro del `DrawScope`, adaptándose a la densidad y al tamaño real del contenedor.
- Release compilado con R8 (minificación + reducción de recursos activas).

## Rendimiento

- Sin cambios medibles respecto a la versión anterior: el cálculo de celda por frame tiene coste constante y no introduce asignaciones por frame.
- Suite completa en verde (88/88 tests, JUnit + Robolectric, Windows / JDK 21).

## Tests ejecutados

- `:app:testDebugUnitTest` — **88 tests, 0 fallos** (incluye 7 de `LevelSystemTest`, con 2 nuevos de la curva de dificultad).
- Verificación de compilación: `:app:assembleDebug` y `:app:assembleRelease` sin errores.
- Verificación de paquetes: `aapt dump badging` (versionName = RC1, versionCode = 1) y firma verificada con `apksigner`.

## Archivos generados

- `Tetris_RC1_Debug.apk` — depuración, sin minificación, firmado.
- `Tetris_RC1_Release.apk` — R8, minificado, firmado.
- `CHANGELOG_RC1.md` — este documento.
- Histórico de versiones anteriores archivado en `CHANGELOG_HISTORICO.md`.

---

## Estado de la versión

**Estado: Release Candidate**

Candidata a lanzamiento sobre la base estabilizada (celebración blindada, marco uniforme, CrashReporter). Pendiente de validación en dispositivo antes de declararla versión estable.
