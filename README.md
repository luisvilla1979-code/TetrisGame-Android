# Tetris Android

**Tetris for Android** — a classic Tetris implementation built with **Kotlin** and
**Jetpack Compose**, featuring a deterministic game engine, the full **Super Rotation
System (SRS)**, a **7-bag randomizer** and **25 levels** across five phases.

> **Status:** RC7 (Release Candidate 7) — playable and stable, in active development.
> No public release (APK) yet.

## Features

Every feature below is implemented and verifiable in the codebase:

- **Super Rotation System (SRS)** — full rotation with wall kicks for all 7 tetrominoes.
- **7-bag randomizer** — deterministic, reproducible piece sequence.
- **25 levels in 5 phases** — 10 lines per level, gravity increases with each level.
- **Starter blocks** — pre-placed formations at each phase boundary (levels 5, 10, 15, 20, 25), auto-validated for playability.
- **Hold** — one swap per drop.
- **NEXT and HOLD previews**.
- **Continue** — spend arcade credits (Easy 3 / Normal 2 / Hard 1) to resume a run after game over.
- **Loops** — past level 25 the run continues into a new loop at +5% speed.
- **Difficulty** — Easy / Normal / Hard (affects gravity and continue credits).
- **Starting level** — 1, 5, 10, 15, 20 or 25.
- **Top 10 scoreboard** — persisted locally with DataStore, with player initials.
- **Settings** — music, sound effects, vibration and touch repeat speed.
- **Level celebration animations** and an animated record screen.
- **Synthesized audio** and vibration — no external audio assets.
- **Material 3** UI, responsive and rotation-aware.
- **Zero per-frame allocations** — enforced by allocation unit tests.

## Tech stack

- **Kotlin 1.9** · **Jetpack Compose** (Material 3)
- **DataStore**, **kotlinx-serialization**, **coroutines**
- Pure game engine under `core/game/`, independent of the UI (JVM-testable)
- Tests: **JUnit 4** + **Robolectric**

## Requirements

- **Android 8.0+** (API 26)
- **JDK 17**

## Build & test

```bash
./gradlew assembleDebug   # build a debug APK
./gradlew test            # run the unit test suite (JUnit 4 + Robolectric)
```

> Note: the release build type enables R8 minification but is currently signed with
> a debug key — no production signing is configured yet.

## Project structure

```
app/src/main/kotlin/com/tetris/game/
  core/
    game/    # GameEngine, Board, LevelSystem, SRSSystem, BagRandomizer, StarterBlocks, GarbageSystem
    audio/   # AudioSynth — synthesized sound effects
  data/
    highscores/   # HighScoreManager (DataStore)
    preferences/  # SettingsManager (DataStore)
  ui/
    screens/      # GameScreen, MainMenuScreen, RecordsScreen, SettingsScreen, InitialsScreen
    components/   # ArcadeButton, BoardComponents, RetroDancer, NeonLogo, AutoFitText
    theme/        # Theme (Material 3)
    viewmodel/    # TetrisViewModel
  util/           # CrashReporter
  MainActivity.kt
app/src/test/      # unit tests
```

## License

[MIT](LICENSE)
