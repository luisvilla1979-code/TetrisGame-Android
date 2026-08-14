@echo off
setlocal

REM TetrisGame Gradle Build Script for Windows

set GRADLE_HOME=C:\gradle\gradle-8.5
set PATH=%GRADLE_HOME%\bin;%PATH%

cd /d "%~dp0"

echo Building TetrisGame...
gradle assembleDebug --no-daemon

if %ERRORLEVEL% neq 0 (
    echo Build failed!
    exit /b %ERRORLEVEL%
)

echo Build successful!
echo APK location: app\build\outputs\apk\debug\app-debug.apk
exit /b 0
