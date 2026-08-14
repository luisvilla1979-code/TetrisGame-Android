# Contributing

Thanks for your interest in contributing to Tetris Android!

## Development setup

- **JDK 17**
- **Android SDK** (compile SDK 34)
- The Gradle wrapper (`./gradlew`) handles the Gradle version automatically.

## Build & test

```bash
./gradlew assembleDebug   # build a debug APK
./gradlew test            # run unit tests (JUnit 4 + Robolectric)
```

## Submitting changes

1. Open an issue first to discuss non-trivial changes.
2. Fork the repository and create a branch off `main`.
3. Keep commits focused; write clear commit messages.
4. Make sure `./gradlew test` passes locally.
5. Open a pull request and describe what and why you changed.

## Reporting issues

Use the issue templates (bug report / feature request) in `.github/ISSUE_TEMPLATE/`.
