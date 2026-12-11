@echo off
setlocal
cd /d "%~dp0" || exit /b 1
call "Backup-Accounts.cmd"
set "BRAINOUT_JAVA=%~dp0runtime\bin\java.exe"
powershell.exe -NoProfile -Command "$server=Get-CimInstance Win32_Process -Filter 'Name=''java.exe''' | Where-Object { $_.ExecutablePath -eq $env:BRAINOUT_JAVA -and $_.CommandLine -match 'brainout-server\.jar' } | Select-Object -First 1; if (!$server) { Write-Output 'Server already stopped.'; exit 0 }; $process=Get-Process -Id $server.ProcessId -ErrorAction SilentlyContinue; if ($process) { [void]$process.CloseMainWindow(); Start-Sleep -Seconds 3 }; if (Get-Process -Id $server.ProcessId -ErrorAction SilentlyContinue) { Stop-Process -Id $server.ProcessId -Force; Write-Output 'Server stopped (forced).' } else { Write-Output 'Server stopped.' }"
