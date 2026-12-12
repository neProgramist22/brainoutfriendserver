@echo off
powershell.exe -NoProfile -ExecutionPolicy Bypass -File "%~dp0Backup-Accounts.ps1"
exit /b %errorlevel%
