@echo off
setlocal
cd /d "%~dp0" || exit /b 1
powershell.exe -NoProfile -ExecutionPolicy Bypass -File "%~dp0Update-Boot.ps1" -Role server
if errorlevel 1 (
    echo Startup update failed. See the message above.
    pause
    exit /b 1
)
call "Backup-Accounts.cmd"
if errorlevel 1 (
    echo Account backup failed. Server startup cancelled.
    pause
    exit /b 1
)
powershell.exe -NoProfile -ExecutionPolicy Bypass -File "%~dp0Update-Server.ps1"
if errorlevel 2 goto offline
if errorlevel 1 goto failed
goto start
:offline
echo Update server is unreachable, starting the current version.
goto start
:failed
echo Update failed, the server was not started. See the message above.
pause
exit /b 1
:start
if "%BRAINOUT_XMX%"=="" set "BRAINOUT_XMX=1g"
cd /d "%~dp0server" || exit /b 1
"..\runtime\bin\java.exe" -Xmx%BRAINOUT_XMX% -jar brainout-server.jar --offline --mode free --settings server-free.json --map freeplay-maps.shuffle
if errorlevel 1 pause
