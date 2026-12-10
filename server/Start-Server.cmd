@echo off
cd /d "%~dp0server" || exit /b 1
"..\runtime\bin\java.exe" -Xmx1g -jar brainout-server.jar --offline --mode free --settings server-free.json --map freeplay-maps.shuffle
if errorlevel 1 pause
