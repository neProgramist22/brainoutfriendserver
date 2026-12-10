@echo off
cd /d "%~dp0" || exit /b 1
start "" "runtime\bin\javaw.exe" -cp . Launcher
