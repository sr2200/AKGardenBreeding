@echo off
rem AK Garden Breeding: screenshots for the download page (Docs\release\post-draft.md).
rem   Opens a game window for a few minutes (do not touch it while it runs): a new world with a fixed seed, a flower
rem   garden built at spawn, the almanac, the breeding bed and the show sign, all 1920x1080.
rem   The images go to Docs\release\Screenshot\auto (garden.png, almanac.png, breeding_bed.png, show.png).
rem   release.bat runs this after the build. The version is not raised. Other arguments go to Gradle (e.g. shots.bat --offline).
setlocal
cd /d "%~dp0"

rem Full path: some environments do not run programs from the current folder (NoDefaultCurrentDirectoryInExePath).
rem OpenGL: with Vulkan (NVIDIA) the game crashes with VK_ERROR_DEVICE_LOST when the test resizes the window (TODO.todo).
call "%~dp0gradlew.bat" runClientGameTestShots "-Pautotest.backend=opengl" %1 %2 %3 %4
if errorlevel 1 (
  echo Some screenshots could not be taken. See the log above.
  exit /b 1
)
echo Screenshots: %~dp0..\..\Docs\release\Screenshot\auto
endlocal
