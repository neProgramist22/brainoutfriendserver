$ErrorActionPreference = 'Stop'
$root = $PSScriptRoot
$java = Join-Path $root 'runtime\bin\java.exe'
$control = Join-Path $root 'server\console-command.txt'

function Find-Server {
    Get-CimInstance Win32_Process -Filter "Name='java.exe'" |
        Where-Object { $_.ExecutablePath -eq $java -and $_.CommandLine -match 'brainout-server\.jar' } |
        Select-Object -First 1
}

function Wait-Exit([int]$processId, [int]$seconds) {
    for ($i = 0; $i -lt $seconds; $i++) {
        if (!(Get-Process -Id $processId -ErrorAction SilentlyContinue)) { return $true }
        Start-Sleep -Seconds 1
    }
    return !(Get-Process -Id $processId -ErrorAction SilentlyContinue)
}

function Send-Command([string]$command) {
    [IO.File]::AppendAllText($control, $command + "`n", [Text.UTF8Encoding]::new($false))
}

$server = Find-Server
if (!$server) {
    Write-Output 'Server already stopped.'
    exit 0
}

Write-Output 'Отправляю игрокам предупреждение...'
Send-Command 'popup "Сервер выключается через 1 минуту. Сохраните прогресс."'

if (Wait-Exit $server.ProcessId 60) {
    Write-Output 'Server stopped.'
    exit 0
}

Write-Output 'Штатное отключение...'
Send-Command 'shutdown false'

if (Wait-Exit $server.ProcessId 30) {
    Write-Output 'Server stopped.'
    exit 0
}

Write-Output 'Сервер не закрылся штатно, завершаю принудительно.'
Stop-Process -Id $server.ProcessId -Force
Write-Output 'Server stopped (forced).'
