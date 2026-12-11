@echo off
setlocal
cd /d "%~dp0" || exit /b 1
call "Backup-Accounts.cmd"
if "%BRAINOUT_XMX%"=="" set "BRAINOUT_XMX=1g"
cd /d "%~dp0server" || exit /b 1
"..\runtime\bin\java.exe" -Xmx%BRAINOUT_XMX% -jar brainout-server.jar --offline --mode free --settings server-free.json --map freeplay-maps.shuffle
if errorlevel 1 pause
