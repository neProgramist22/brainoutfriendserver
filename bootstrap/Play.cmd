@echo off
cd /d "%~dp0" || exit /b 1
powershell.exe -NoProfile -ExecutionPolicy Bypass -File "%~dp0Update-Boot.ps1" -Role player
if errorlevel 1 (
    echo Startup update failed. See the message above.
    pause
    exit /b 1
)
start "" "runtime\bin\javaw.exe" -cp . Launcher
