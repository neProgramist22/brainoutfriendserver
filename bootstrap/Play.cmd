@echo off
setlocal
powershell.exe -NoProfile -ExecutionPolicy Bypass -File "%~dp0Update-Client.ps1"
if errorlevel 2 (
  echo Close other launchers and the game, then retry.
  pause
  exit /b 2
)
if errorlevel 1 (
  choice /C YN /M "Update unavailable. Play the installed version"
  if errorlevel 2 exit /b 1
)
cd /d "%~dp0client" || exit /b 1
if not exist "..\account.txt" (echo Put your personal account.txt next to Play.cmd & pause & exit /b 1)
set "BRAINOUT_PEER="
set /p "BRAINOUT_PEER=Server IP or hostname [localhost]: "
if not defined BRAINOUT_PEER set "BRAINOUT_PEER=localhost"
powershell.exe -NoProfile -Command "$ErrorActionPreference='Stop'; $lines=@(Get-Content -LiteralPath '..\account.txt'); if ($lines.Count -ne 2) { throw 'Invalid account.txt' }; $env:BRAINOUT_LOGIN=$lines[0]; $env:BRAINOUT_SECRET=$lines[1]; $peer=$env:BRAINOUT_PEER.Trim(); if ([Uri]::CheckHostName($peer) -eq 'Unknown') { throw 'Invalid server address' }; $token=[Convert]::ToBase64String([Text.Encoding]::UTF8.GetBytes($peer + ';36555;36556;36557')); & '..\runtime\bin\java.exe' -Xmx2g -jar brainout-desktop.jar --offline --unsafe --connect ('brainout://' + $token); exit $LASTEXITCODE"
if errorlevel 1 pause
