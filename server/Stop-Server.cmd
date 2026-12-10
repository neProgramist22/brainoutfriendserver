@echo off
setlocal
set "BRAINOUT_JAVA=%~dp0runtime\bin\java.exe"
powershell.exe -NoProfile -Command "$server=Get-CimInstance Win32_Process -Filter 'Name=''java.exe''' | Where-Object { $_.ExecutablePath -eq $env:BRAINOUT_JAVA -and $_.CommandLine -match 'brainout-server\.jar' }; if ($server) { $server | ForEach-Object { Stop-Process -Id $_.ProcessId }; Write-Output 'Server stopped.' } else { Write-Output 'Server already stopped.' }"
