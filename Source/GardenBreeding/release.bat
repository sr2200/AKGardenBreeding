@echo off
rem AK Garden Breeding: release build.
rem   1. Raises the middle number of "version" in gradle.properties, the last back to 0 (0.0.3 -> 0.1.0)
rem      (skip with: release.bat nobump)
rem   2. Runs "gradlew build": unit tests and the mod jar (build\libs).
rem   Other arguments go to Gradle (e.g. release.bat --offline, release.bat nobump --offline)
setlocal
cd /d "%~dp0"

set "BUMP=1"
if /i "%~1"=="nobump" (
  set "BUMP=0"
  shift
)
if "%BUMP%"=="0" goto build
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0tools\version\bump.ps1" -Part minor
if errorlevel 1 (
  echo Version update failed.
  exit /b 1
)

:build
rem Full path: some environments do not run programs from the current folder (NoDefaultCurrentDirectoryInExePath).
call "%~dp0gradlew.bat" build %1 %2 %3 %4
if errorlevel 1 (
  echo Build failed.
  exit /b 1
)

echo.
echo Mod jar: %~dp0build\libs
endlocal
