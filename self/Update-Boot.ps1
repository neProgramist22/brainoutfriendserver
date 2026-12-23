[CmdletBinding()]
param([Parameter(Mandatory=$true)][ValidateSet('player','server')][string]$Role)
$ErrorActionPreference = 'Stop'
$root = $PSScriptRoot
$state = Join-Path $root '.brainout-update'
$work = Join-Path $state 'boot-work'
$journal = Join-Path $state 'boot-pending'
$lock = $null
$paths = if ($Role -eq 'player') {
    @('runtime', 'bootstrap/Launcher.class', 'bootstrap/Update-Client.ps1', 'self/Update-Boot.ps1')
} else {
    @('runtime', 'server/Update-Server.ps1', 'self/Update-Boot.ps1')
}
$ManifestModulus = 'tWTVpIg16x8nv/DQG3F0GIAU4HDBqK933qCg7+VirXCgbt0AiqQp5riHLknWAoYDteidkCBcFcWO9NP3D0nwDMawWUjrjlmdnSLxREuyTJ0ut9XwqYtHt3MDhyxYxFRMEiOrb9kuoDLl2LyeP6UHWFMQmQsLIzMY/m8HlHiho6af8F1Ws6lNutcPKZBayFs4trzJ0Ah8BbKcWO2SKbo0hZLumph3PmYC6bgxR1QnB5XiImuos4UZngTkpuEuIb1dPHQ/zk5OgymwDJ402LaLY1amknSQVxO4i++FUDFqu0pOhn5do/khjTYr9xRBQwXf/EWbdM6aljLXplSedMgA/Q=='
$ManifestExponent = 'AQAB'

function FileDigest([string]$path) {
    $stream = [IO.File]::OpenRead($path)
    $sha = [Security.Cryptography.SHA256]::Create()
    try { return [BitConverter]::ToString($sha.ComputeHash($stream)).Replace('-', '') }
    finally { $stream.Dispose(); $sha.Dispose() }
}


function Plain([string]$path) {
    if ((Test-Path -LiteralPath $path) -and
        ((Get-Item -LiteralPath $path -Force).Attributes -band [IO.FileAttributes]::ReparsePoint)) {
        throw "Недопустимая ссылка в каталоге обновлений: $path"
    }
}

function CleanWork {
    if (Test-Path -LiteralPath $work) {
        Plain $work
        Get-ChildItem -LiteralPath $work -Recurse -Force | ForEach-Object { Plain $_.FullName }
        Remove-Item -LiteralPath $work -Recurse -Force
    }
}

function Restore {
    if (![IO.File]::Exists($journal)) { return }
    # Only fixed destinations are allowed. Never use a path supplied by a journal.
    foreach ($path in $paths) {
        $name = [IO.Path]::GetFileName($path)
        $dest = Join-Path $root $name
        $old = Join-Path $work "old/$name"
        Plain $dest
        Plain $old
        if ($name -eq 'runtime' -and [IO.Directory]::Exists($old)) {
            if ([IO.Directory]::Exists($dest)) {
                [IO.Directory]::Move($dest, (Join-Path $work 'rejected'))
            }
            [IO.Directory]::Move($old, $dest)
        } elseif ([IO.File]::Exists($old)) {
            if ([IO.File]::Exists($dest)) { [IO.File]::Replace($old, $dest, (Join-Path $work "rejected-$name")) }
            else { [IO.File]::Move($old, $dest) }
        } elseif ([IO.File]::Exists((Join-Path $work "absent-$name"))) {
            if ($name -eq 'runtime') {
                if ([IO.Directory]::Exists($dest)) { [IO.Directory]::Move($dest, (Join-Path $work 'rejected')) }
            } else { [IO.File]::Delete($dest) }
        }
    }
    [IO.File]::Delete($journal)
    Write-Host 'Предыдущие компоненты запуска восстановлены.'
}

function Fetch([string]$name, [string]$out, [string]$version) {
    if ($script:local) {
        [IO.File]::Copy((Join-Path $source $name), $out)
        return
    }
    $request = [Net.HttpWebRequest]::Create("$source/${name}?v=$version")
    $request.Timeout = 12000
    $request.ReadWriteTimeout = 45000
    $request.UserAgent = 'BrainOut-Boot'
    $response = $request.GetResponse()
    try {
        $stream = [IO.File]::Create($out)
        try { $response.GetResponseStream().CopyTo($stream) }
        finally { $stream.Dispose() }
    } finally { $response.Dispose() }
}

function ReadSigned([string]$file) {
    $envelope = [IO.File]::ReadAllText($file) | ConvertFrom-Json
    $data = [Convert]::FromBase64String($envelope.payload)
    $signature = [Convert]::FromBase64String($envelope.signature)
    $rsa = New-Object Security.Cryptography.RSACryptoServiceProvider
    $sha = [Security.Cryptography.SHA256]::Create()
    try {
        $params = New-Object Security.Cryptography.RSAParameters
        $params.Modulus = [Convert]::FromBase64String($ManifestModulus)
        $params.Exponent = [Convert]::FromBase64String($ManifestExponent)
        $rsa.ImportParameters($params)
        if (!$rsa.VerifyData($data, $sha, $signature)) { throw 'Неверная подпись компонентов запуска.' }
    } finally { $sha.Dispose(); $rsa.Dispose() }
    $m = [Text.Encoding]::UTF8.GetString($data) | ConvertFrom-Json
    if ($m.format -ne 1 -or !$m.tree.'bin/java.exe' -or !$m.tree.'lib/modules') {
        throw 'Некорректный манифест Java.'
    }
    return $m
}

function ValidRuntime([string]$dir) {
    Plain $dir
    foreach ($entry in $manifest.tree.PSObject.Properties) {
        if ($entry.Name -notmatch '^[a-z0-9_+./-]+$' -or $entry.Name.Contains('..') -or $entry.Name.StartsWith('/')) {
            throw 'Недопустимый путь Java.'
        }
        $file = Join-Path $dir $entry.Name
        if (![IO.File]::Exists($file) -or (FileDigest $file) -ne $entry.Value) { return $false }
    }
    return $true
}

function SmokeTest {
    $java = Join-Path $root 'runtime/bin/java.exe'
    $modules = & $java --list-modules
    if ($LASTEXITCODE -ne 0 -or !($modules -match '^java\.naming@')) { throw 'Не удалось запустить Java с java.naming.' }
    if ($Role -eq 'player') {
        & $java --dry-run -cp $root Launcher
        if ($LASTEXITCODE -ne 0) { throw 'Не удалось загрузить лаунчер.' }
    }
}

try {
    Plain $state
    [void][IO.Directory]::CreateDirectory($state)
    $lock = [IO.File]::Open((Join-Path $state 'boot.lock'), 'OpenOrCreate', 'ReadWrite', 'None')
    Plain $work
    Plain (Join-Path $work 'old')
    Restore
    CleanWork
    [void][IO.Directory]::CreateDirectory((Join-Path $work 'old'))
    $source = [IO.File]::ReadAllText((Join-Path $root 'updates.url')).Trim().TrimEnd('/')
    $script:local = [IO.Path]::IsPathRooted($source)
    if (!$script:local -and $source -notmatch '^https://') { throw 'Проверьте updates.url.' }
    [Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12
    $file = Join-Path $work 'signed.json'
    try { Fetch 'self/signed.json' $file ([DateTime]::UtcNow.Ticks) }
    catch [Net.WebException] {
        Write-Host 'Нет связи с сервером обновлений. Используются установленные компоненты.'
        exit 0
    }
    $manifest = ReadSigned $file
    $changes = @()
    foreach ($path in $paths) {
        $name = [IO.Path]::GetFileName($path)
        $dest = Join-Path $root $name
        $new = Join-Path $work $name
        Plain $dest
        if ($name -eq 'runtime') {
            if (ValidRuntime $dest) { continue }
            Write-Host 'Загрузка Java...'
            $zip = Join-Path $work 'runtime.zip'
            Fetch 'self/runtime.zip' $zip $manifest.runtime
            if ((FileDigest $zip) -ne $manifest.runtime) { throw 'Архив Java повреждён.' }
            Add-Type -AssemblyName System.IO.Compression.FileSystem
            [IO.Compression.ZipFile]::ExtractToDirectory($zip, $new)
            if (!(ValidRuntime $new)) { throw 'Не совпадают файлы Java.' }
        } else {
            $hash = $manifest.roles.$Role.$path
            if ($hash -cnotmatch '^[a-f0-9]{64}$') { throw "Нет контрольной суммы $name" }
            if ([IO.File]::Exists($dest) -and (FileDigest $dest) -eq $hash) { continue }
            Fetch $path $new $hash
            if ((FileDigest $new) -ne $hash) { throw "Файл $name повреждён." }
            if ($name.EndsWith('.ps1')) {
                $errors = $null
                [void][Management.Automation.Language.Parser]::ParseFile($new,[ref]$null,[ref]$errors)
                if ($errors.Count) { throw "Ошибка синтаксиса $name" }
            }
        }
        if (!(Test-Path -LiteralPath $dest)) { [IO.File]::WriteAllText((Join-Path $work "absent-$name"), '') }
        $changes += $name
    }
    if (!$changes.Count) { exit 0 }
    [IO.File]::WriteAllText($journal, 'pending')
    foreach ($name in $changes) {
        $dest = Join-Path $root $name
        $new = Join-Path $work $name
        $old = Join-Path $work "old/$name"
        if ($name -eq 'runtime') {
            if ([IO.Directory]::Exists($dest)) { [IO.Directory]::Move($dest, $old) }
            [IO.Directory]::Move($new, $dest)
        } elseif ([IO.File]::Exists($dest)) {
            [IO.File]::Replace($new, $dest, $old)
        } else { [IO.File]::Move($new, $dest) }
    }
    SmokeTest
    [IO.File]::Delete($journal)
    Write-Host "Обновлены компоненты запуска: $($changes -join ', ')"
} catch {
    if (($_.Exception.GetBaseException().HResult -band 65535) -in 32,33) {
        [Console]::Error.WriteLine("Компонент запуска занят ($name). Закройте игру и лаунчер или остановите сервер перед обновлением.")
    } else { [Console]::Error.WriteLine($_.Exception.Message) }
    if ($lock) {
        try { Restore } catch { [Console]::Error.WriteLine("Повторите запуск после закрытия игры и сервера: $_") }
    }
    exit 1
} finally {
    if ($lock) {
        try { if (![IO.File]::Exists($journal)) { CleanWork } }
        finally { $lock.Dispose() }
    }
}
