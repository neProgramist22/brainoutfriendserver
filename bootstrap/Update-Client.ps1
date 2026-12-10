[CmdletBinding()]
param([string]$Source, [switch]$CheckOnly)
$ErrorActionPreference = 'Stop'
$root = $PSScriptRoot
$state = Join-Path $root '.brainout-update'
$work = Join-Path $state 'transaction'
$journal = Join-Path $work 'journal.json'
$lock = $null
$http = $null
function FileDigest([string]$path) {
    $stream=[IO.File]::OpenRead($path)
    $sha=[Security.Cryptography.SHA256]::Create()
    try { return [BitConverter]::ToString($sha.ComputeHash($stream)).Replace("-","") }
    finally { $stream.Dispose(); $sha.Dispose() }
}
function PlainPath([string]$path) {
    if (Test-Path -LiteralPath $path) {
        if ((Get-Item -Force -LiteralPath $path).Attributes -band [IO.FileAttributes]::ReparsePoint) {
            throw "Обновление не поддерживает ссылку: $path"
        }
    }
}
function GamePath([string]$name) {
    if ($name -cnotmatch '^(client/brainout-desktop\.jar|client/packages/[a-z0-9][a-z0-9_-]*\.zip)$') { throw "Недопустимый путь: $name" }
    $path = Join-Path $root $name
    PlainPath $path
    return $path
}
function Recover {
    if (!(Test-Path -LiteralPath $journal)) { return }
    $items = (Get-Content -Raw -Encoding UTF8 -LiteralPath $journal | ConvertFrom-Json).changes
    foreach ($item in $items) {
        $dest = GamePath $item.path
        $backup = Join-Path $work ('old/' + $item.path)
        if ([IO.File]::Exists($backup)) {
            [IO.File]::Copy($backup, $dest, $true)
        } elseif (!$item.existed -and [IO.File]::Exists($dest)) {
            [IO.File]::Delete($dest)
        }
    }
    [IO.File]::Delete($journal)
}
function CleanWork {
    if (Test-Path -LiteralPath $work) {
        PlainPath $work
        $real = (Resolve-Path -LiteralPath $work).Path
        if ($real -ne [IO.Path]::Combine($root,'.brainout-update','transaction')) { throw 'Неверный рабочий каталог' }
        Get-ChildItem -LiteralPath $work -Recurse -Force | ForEach-Object { PlainPath $_.FullName }
        Remove-Item -LiteralPath $real -Recurse -Force
    }
}
function Fetch([string]$name, [string]$out) {
    if ($script:localDir) { [IO.File]::Copy((Join-Path $script:localDir $name),$out,$true); return }
    $url = "$script:base/$name"
    if ($script:github) { $url += '?ref=client-updates' }
    $http.Headers['User-Agent']='BrainOut-Friends-Updater'
    $http.Headers['Accept']='application/vnd.github.raw+json'
    try { $http.DownloadFile($url,$out) }
    catch {
        if (!$script:github -or $http.Headers['Authorization'] -or !$_.Exception.InnerException.Response -or
            [int]$_.Exception.InnerException.Response.StatusCode -notin @(401,403,404)) { throw }
        if (!(Get-Command git.exe -ErrorAction SilentlyContinue)) {
            throw 'GitHub не открыл репозиторий. Для закрытого репозитория игроку нужен доступ на чтение и вход через Git for Windows.'
        }
        $oldInteractive=$env:GIT_TERMINAL_PROMPT
        try {
            $env:GIT_TERMINAL_PROMPT='0'
            $cred = "protocol=https`nhost=github.com`n`n" | git -c credential.interactive=false credential fill 2>$null
        } finally { $env:GIT_TERMINAL_PROMPT=$oldInteractive }
        $password = @($cred | Where-Object { $_ -like 'password=*' } | Select-Object -First 1)
        if (!$password.Count) { throw 'Нет доступа к обновлениям. Проверьте приглашение и войдите через git credential-manager github login.' }
        $http.Headers['User-Agent']='BrainOut-Friends-Updater'
        $http.Headers['Accept']='application/vnd.github.raw+json'
        $http.Headers['Authorization']='Bearer '+$password[0].Substring(9)
        $http.DownloadFile($url,$out)
    }
}
try {
    PlainPath (Join-Path $root 'client')
    PlainPath (Join-Path $root 'client/packages')
    PlainPath $state
    [void][IO.Directory]::CreateDirectory($state)
    $lock=[IO.File]::Open((Join-Path $state 'lock'), 'OpenOrCreate','ReadWrite','None')
    PlainPath $work
    Recover
    CleanWork
    if (!$Source) { $Source=(Get-Content -Raw -Encoding UTF8 -LiteralPath (Join-Path $root 'updates.url')).Trim() }
    $script:github=$false
    $script:localDir=$null
    if ($Source -match '^https://github\.com/([a-z0-9-]+)/([a-z0-9_.-]+)/?$') {
        $script:github=$true
        $script:base='https://api.github.com/repos/'+$Matches[1]+'/'+($Matches[2] -replace '\.git$','')+'/contents'
    } elseif ($Source -match '^https://') { $script:base=$Source.TrimEnd('/') }
    elseif ([IO.Path]::IsPathRooted($Source)) { $script:localDir=$Source }
    else { throw 'В updates.url ожидается HTTPS-адрес или абсолютный путь к репозиторию.' }
    $http=New-Object Net.WebClient
    $http.Headers['User-Agent']='BrainOut-Friends-Updater'
    $http.Headers['Accept']='application/vnd.github.raw+json'
    [Net.ServicePointManager]::SecurityProtocol=[Net.ServicePointManager]::SecurityProtocol -bor [Net.SecurityProtocolType]::Tls12
    [void][IO.Directory]::CreateDirectory($work)
    $man=Join-Path $work 'manifest.json'
    Fetch 'manifest.json' $man
    $m=Get-Content -Raw -Encoding UTF8 -LiteralPath $man | ConvertFrom-Json
    if ($m.format -ne 1 -or $m.version -cnotmatch '^[a-f0-9]{16}$') { throw 'Неизвестный формат обновления' }
    $seen=@{}
    $changes=@()
    foreach ($f in $m.files) {
        $dest=GamePath $f.path
        if ($seen.ContainsKey($f.path) -or $f.sha256 -cnotmatch '^[a-f0-9]{64}$' -or [long]$f.size -le 0) { throw 'Некорректная запись обновления' }
        $seen[$f.path]=$true
        if ([IO.File]::Exists($dest) -and (Get-Item -LiteralPath $dest).Length -eq $f.size -and (FileDigest $dest) -eq $f.sha256) { continue }
        $changes+=@{path=$f.path; existed=[IO.File]::Exists($dest); sha=$f.sha256; size=$f.size}
    }
    foreach ($required in 'client/brainout-desktop.jar','client/packages/base.zip','client/packages/freeplay.zip','client/packages/mainmenu.zip') {
        if (!$seen.ContainsKey($required)) { throw "В манифесте отсутствует $required" }
    }
    foreach ($name in $m.removed) {
        $dest=GamePath $name
        if ($seen.ContainsKey($name)) {throw 'Противоречивый манифест'}
        $seen[$name]=$true
        if ([IO.File]::Exists($dest)) {$changes+=@{path=$name; existed=$true}}
    }
    if (!$changes.Count) { Write-Host "Клиент актуален ($($m.version))."; exit 0 }
    Write-Host "Изменённых файлов: $($changes.Count)."
    if ($CheckOnly) { exit 0 }
    foreach ($item in $changes) {
        if (!$item.sha) {continue}
        $file=Join-Path $work ('new/'+$item.path)
        [void][IO.Directory]::CreateDirectory([IO.Path]::GetDirectoryName($file))
        Write-Host "Загрузка $($item.path)"
        Fetch ('objects/'+$item.sha+'.bin') $file
        if ((Get-Item -LiteralPath $file).Length -ne $item.size -or (FileDigest $file) -ne $item.sha) {throw 'Контрольная сумма файла не совпала'}
    }
    $text=@{changes=$changes}|ConvertTo-Json -Depth 4
    [IO.File]::WriteAllText("$journal.tmp",$text)
    [IO.File]::Move("$journal.tmp",$journal)
    foreach ($item in $changes) {
        $dest=GamePath $item.path
        $old=Join-Path $work ('old/'+$item.path)
        [void][IO.Directory]::CreateDirectory([IO.Path]::GetDirectoryName($old))
        [void][IO.Directory]::CreateDirectory([IO.Path]::GetDirectoryName($dest))
        $new=Join-Path $work ('new/'+$item.path)
        if (!$item.sha) { [IO.File]::Move($dest,$old) }
        elseif ($item.existed) { [IO.File]::Replace($new,$dest,$old) }
        else { [IO.File]::Move($new,$dest) }
    }
    [IO.File]::Delete($journal)
    Write-Host "Клиент обновлён ($($m.version))."
} catch {
    [Console]::Error.WriteLine($_.Exception.Message)
    if (!$lock) { exit 2 }
    if ($lock) { try { Recover } catch { [Console]::Error.WriteLine('Закройте игру и снова запустите Play.cmd для восстановления.'); exit 2 } }
    exit 1
} finally {
    if ($http) {$http.Dispose()}
    if ($lock) {try {if (!(Test-Path -LiteralPath $journal)) {CleanWork}} finally {$lock.Dispose()}}
}
