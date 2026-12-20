$ErrorActionPreference = 'Stop'
$root = $PSScriptRoot
$accounts = Join-Path $root 'server/accounts'
$invitations = Join-Path $root 'Invitations'

function Get-Accounts {
    if (!(Test-Path -LiteralPath $accounts)) { return @() }
    return @(Get-ChildItem -LiteralPath $accounts -Directory |
        Where-Object { $_.Name -notlike '.new-*' } |
        Sort-Object Name)
}

function Show-Accounts {
    $items = Get-Accounts
    if (!$items) { Write-Host 'Аккаунтов нет.'; return }

    Write-Host ''
    Write-Host 'Логин                 Создан              Ключ'
    Write-Host '------------------------------------------------'
    foreach ($item in $items) {
        $key = Join-Path $item.FullName 'key.sha256'
        Write-Host ('{0,-22} {1,-19} {2}' -f $item.Name,
            $item.LastWriteTime.ToString('yyyy-MM-dd HH:mm'),
            ($(if (Test-Path -LiteralPath $key) { 'есть' } else { 'НЕТ' })))
    }
}

function Read-Login {
    $login = Read-Host 'Логин'
    if (!$login -or $login -notmatch '^[a-z][a-z0-9_-]{0,23}$') {
        throw 'Некорректный логин.'
    }
    return $login
}

function Reissue-Account {
    $login = Read-Login
    $account = Join-Path $accounts $login
    if (!(Test-Path -LiteralPath $account)) { throw "Аккаунт не найден: $login" }

    $bytes = New-Object byte[] 32
    $rng = [Security.Cryptography.RandomNumberGenerator]::Create()
    try { $rng.GetBytes($bytes) } finally { $rng.Dispose() }
    $secret = [Convert]::ToBase64String($bytes).Replace('+', '-').Replace('/', '_').TrimEnd('=')
    $sha = [Security.Cryptography.SHA256]::Create()
    try {
        $hash = [Convert]::ToBase64String($sha.ComputeHash(
            [Text.Encoding]::ASCII.GetBytes($secret)))
    } finally { $sha.Dispose() }

    [IO.File]::WriteAllText((Join-Path $account 'key.sha256'), $hash,
        [Text.UTF8Encoding]::new($false))

    $invite = Join-Path $invitations $login
    [void][IO.Directory]::CreateDirectory($invite)
    [IO.File]::WriteAllText((Join-Path $invite 'account.txt'),
        "$login`r`n$secret`r`n", [Text.UTF8Encoding]::new($false))

    Write-Host "Новый ключ: $invite\account.txt"
}

function Remove-Account {
    $login = Read-Login
    $account = Join-Path $accounts $login
    if (!(Test-Path -LiteralPath $account)) { throw "Аккаунт не найден: $login" }
    $answer = Read-Host "Удалить $login вместе с профилем? (yes)"
    if ($answer -ne 'yes') { Write-Host 'Отменено.'; return }

    Remove-Item -LiteralPath $account -Recurse -Force
    $invite = Join-Path $invitations $login
    if (Test-Path -LiteralPath $invite) {
        Remove-Item -LiteralPath $invite -Recurse -Force
    }
    Write-Host "Удалён: $login"
}

while ($true) {
    Write-Host ''
    Write-Host '1 - список'
    Write-Host '2 - создать'
    Write-Host '3 - перевыпустить ключ'
    Write-Host '4 - удалить'
    Write-Host '0 - выход'
    $choice = Read-Host 'Выбор'

    try {
        switch ($choice) {
            '1' { Show-Accounts }
            '2' { Push-Location $root; try { & '.\runtime\bin\java.exe' -cp 'server\brainout-server.jar;server' CreateAccount } finally { Pop-Location } }
            '3' { Reissue-Account }
            '4' { Remove-Account }
            '0' { exit 0 }
            default { Write-Host 'Неизвестный пункт.' }
        }
    } catch {
        Write-Host ('Ошибка: ' + $_.Exception.Message)
    }
}
