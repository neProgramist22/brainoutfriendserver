$ErrorActionPreference = 'Stop'
$root = $PSScriptRoot
$accounts = Join-Path $root 'server/accounts'
$backups = Join-Path $root 'backups'

if (!(Test-Path -LiteralPath $accounts)) { exit 0 }

$items = Get-ChildItem -LiteralPath $accounts -Directory |
    Where-Object { $_.Name -notlike '.new-*' }

if (!$items) { exit 0 }

[void][IO.Directory]::CreateDirectory($backups)
$stamp = Get-Date -Format 'yyyyMMdd-HHmmss'
$zip = Join-Path $backups ("accounts-$stamp.zip")

Compress-Archive -Path (Join-Path $accounts '*') -DestinationPath $zip -CompressionLevel Optimal

Get-ChildItem -LiteralPath $backups -Filter 'accounts-*.zip' |
    Sort-Object LastWriteTime -Descending |
    Select-Object -Skip 10 |
    Remove-Item -Force

Write-Host "Backup: $zip"
