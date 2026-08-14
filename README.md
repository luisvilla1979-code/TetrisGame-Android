# Tetris Android

Un juego Tetris moderno para Android con sistema SRS, 7-bag randomization y diseño Material You.

## Características

- Sistema SRS (Super Rotation System) completo
- 7-bag randomization para piezas equitativas
- 25 niveles en 5 fases con patrones de dificultad progresiva
- Sistema de starter blocks por fase
- Previsualizaciones NEXT y HOLD
- Mecánica HOLD con doble uso
- Ghost piece (pieza fantasma) para guía de caída
- Sistema de celebraciones de nivel
- Contabilidad de vueltas
- Marcador TOP 10 con persistencia (DataStore)
- Ajustes de dificultad (Fácil/Normal/Difícil)
- Selector de nivel inicial
- Función CONTINUAR
- Pantalla de victoria con animaciones
- Efectos de sonido y vibración
- Diseño Material You responsive
- Soporte para rotación de dispositivo
- Optimización de rendimiento (sin asignaciones por frame)

## Requisitos

- Android API 24+ (Android 7.0+)
- Android Studio Giraffe o superior
- JDK 17

## Compilación

```bash
./gradlew assembleDebug    # Debug APK (15 MB, con instrumentación)
./gradlew assembleRelease  # Release APK (2.3 MB, minificado con R8)
```

## Ejecución

- **Debug:** Conectar dispositivo/emulador y ejecutar `./gradlew installDebug`
- **Release:** Instalar APK generado en `app/build/outputs/apk/release/`

## Tests

```bash
./gradlew test             # Unit tests (100+ tests JUnit + Robolectric)
./gradlew connectedAndroidTest  # Instrumentation tests (requiere dispositivo/emulador)
```

## Estructura del proyecto

```
app/
  src/main/kotlin/com/tetris/game/
    MainActivity.kt
    TetrisGame.kt
    TetrisViewModel.kt
    ui/
      components/
        BoardComponents.kt
        GameScreen.kt
        MainMenuScreen.kt
        SettingsScreen.kt
        VictoryOverlay.kt
  src/test/kotlin/          # Unit tests (100+ tests)
  src/androidTest/kotlin/   # Instrumentation tests
```

## Motor de juego

- `core/game/` — Motor de juego (gravedad, colisiones, líneas, rotación)
- `StarterBlocks.kt` — Generación de bloques precolocados por fase
- `LevelSystem.kt` — Sistema de niveles y dificultad
- `SRSSystem.kt` — Super Rotation System con wall kicks
- `AudioSynth.kt` — Síntesis de sonido y vibración

## Configuración local

**Importante:** `local.properties` NO debe versionarse en Git. Contiene rutas locales del SDK que son específicas de cada máquina desarrollador.

El archivo `.gitignore` excluye automáticamente:
- `local.properties`
- `gradle-local.properties`
- `.gradle/`
- `build/`

## Licencia

Este proyecto está licenciado bajo MIT License (ver archivo LICENSE).

## Historial de versiones

- [CHANGELOG_RC7.md](CHANGELOG_RC7.md) — Versión actual estable
- [CHANGELOG_RC6.md](CHANGELOG_RC6.md)
- [CHANGELOG_RC5.md](CHANGELOG_RC5.md)
- [CHANGELOG_RC4.md](CHANGELOG_RC4.md)
- [CHANGELOG_RC3.md](CHANGELOG_RC3.md)
- [CHANGELOG_RC2.md](CHANGELOG_RC2.md)
- [CHANGELOG_RC1.md](CHANGELOG_RC1.md)
- [CHANGELOG_HISTORICO.md](CHANGELOG_HISTORICO.md) — Historial completo

## Contribuyendo

Los bugs y feature requests pueden crearse como issues en GitHub.
