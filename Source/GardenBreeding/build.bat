@echo off
rem AK Garden Breeding: development build.
rem   1. Raises the last number of "version" in gradle.properties (0.0.1 -> 0.0.2)
rem      (skip with: build.bat nobump)
rem   2. Runs "gradlew build": unit tests and the mod jar (build\libs).
rem   3. With "gametest": also runs the server game tests (no window; results in build\autotest\server-results.json).
rem   Other arguments go to Gradle (e.g. build.bat --offline, build.bat nobump gametest --offline)
setlocal
cd /d "%~dp0"

set "BUMP=1"
set "GAMETEST=0"
:args
if /i "%~1"=="nobump" (
  set "BUMP=0"
  shift
  goto args
)
if /i "%~1"=="gametest" (
  set "GAMETEST=1"
  shift
  goto args
)
if "%BUMP%"=="0" goto build
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0tools\version\bump.ps1" -Part patch
if errorlevel 1 (
  echo Version update failed.
  exit /b 1
)

:build
set "TASKS=build"
if "%GAMETEST%"=="1" set "TASKS=build runGameTest --continue"
rem Full path: some environments do not run programs from the current folder (NoDefaultCurrentDirectoryInExePath).
call "%~dp0gradlew.bat" %TASKS% %1 %2 %3 %4
if errorlevel 1 (
  echo Build failed.
  exit /b 1
)

echo.
echo Mod jar: %~dp0build\libs
endlocal
