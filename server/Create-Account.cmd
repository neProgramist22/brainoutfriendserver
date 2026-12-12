@echo off
setlocal
cd /d "%~dp0" || exit /b 1
"runtime\bin\java.exe" -cp "server\brainout-server.jar;server" CreateAccount
set "account_result=%errorlevel%"
pause
exit /b %account_result%
