@echo off
setlocal
cd /d "%~dp0" || exit /b 1
call "Backup-Accounts.cmd"
powershell.exe -NoProfile -ExecutionPolicy Bypass -File "%~dp0Stop-Server.ps1"
