@echo off
setlocal
cd /d "%~dp0" || exit /b 1
"runtime\bin\java.exe" --class-path "server\brainout-server.jar" "server\CreateAccount.java"
set "account_result=%errorlevel%"
pause
exit /b %account_result%
