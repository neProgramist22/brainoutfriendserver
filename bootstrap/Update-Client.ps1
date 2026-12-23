[CmdletBinding()]
param([string]$Source, [switch]$CheckOnly, [switch]$Offline)

$ErrorActionPreference = 'Stop'
$root = $PSScriptRoot
$state = Join-Path $root '.brainout-update'
$work = Join-Path $state 'transaction'
$journal = Join-Path $work 'journal.json'
$lock = $null
$script:nonce = [DateTimeOffset]::UtcNow.ToUnixTimeMilliseconds()
$ManifestModulus = 'tWTVpIg16x8nv/DQG3F0GIAU4HDBqK933qCg7+VirXCgbt0AiqQp5riHLknWAoYDteidkCBcFcWO9NP3D0nwDMawWUjrjlmdnSLxREuyTJ0ut9XwqYtHt3MDhyxYxFRMEiOrb9kuoDLl2LyeP6UHWFMQmQsLIzMY/m8HlHiho6af8F1Ws6lNutcPKZBayFs4trzJ0Ah8BbKcWO2SKbo0hZLumph3PmYC6bgxR1QnB5XiImuos4UZngTkpuEuIb1dPHQ/zk5OgymwDJ402LaLY1amknSQVxO4i++FUDFqu0pOhn5do/khjTYr9xRBQwXf/EWbdM6aljLXplSedMgA/Q=='
$ManifestExponent = 'AQAB'

function FileDigest([string]$path) {
    $stream = [IO.File]::OpenRead($path)
    $sha = [Security.Cryptography.SHA256]::Create()
    try { return [BitConverter]::ToString($sha.ComputeHash($stream)).Replace('-', '') }
    finally { $stream.Dispose(); $sha.Dispose() }
}

function PlainPath([string]$path) {
    if (Test-Path -LiteralPath $path) {
        if ((Get-Item -Force -LiteralPath $path).Attributes -band [IO.FileAttributes]::ReparsePoint) {
            throw "Нельзя использовать символические ссылки: $path"
        }
    }
}

function GamePath([string]$name) {
    if ($name -cnotmatch '^(client/brainout-desktop\.jar|client/packages/[a-z0-9][a-z0-9_-]*\.zip)$') {
        throw "Недопустимый путь: $name"
    }
    $path = Join-Path $root $name
    PlainPath $path
    return $path
}

function Wait-UpdateFile([string]$path) {
    for ($attempt=0; $attempt -lt 12; $attempt++) {
        try {
            $handle = [IO.File]::Open($path, 'Open', 'Read', 'None')
            $handle.Dispose()
            return
        } catch {
            if (($_.Exception.GetBaseException().HResult -band 65535) -notin 32,33) { throw }
            if ($attempt -eq 11) {
                throw "Файл $([IO.Path]::GetFileName($path)) занят. Закройте игру и повторите запуск. Если окно уже закрыто, перезагрузите компьютер."
            }
            Start-Sleep -Milliseconds 250
        }
    }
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

function SaveManifest {
    PlainPath $cache
    [void][IO.Directory]::CreateDirectory($cache)
    foreach ($name in 'manifest.json', 'manifest.json.sig') {
        $dest = Join-Path $cache $name
        PlainPath $dest
        [IO.File]::Copy((Join-Path $work $name), $dest, $true)
    }
}

function CleanWork {
    if (Test-Path -LiteralPath $work) {
        PlainPath $work
        $real = (Resolve-Path -LiteralPath $work).Path
        if ($real -ne [IO.Path]::Combine($root, '.brainout-update', 'transaction')) {
            throw 'Неверный каталог обновления'
        }
        Get-ChildItem -LiteralPath $work -Recurse -Force | ForEach-Object { PlainPath $_.FullName }
        Remove-Item -LiteralPath $real -Recurse -Force
    }
}

function Fetch([string]$name, [string]$out) {
    if ($script:localDir) {
        [IO.File]::Copy((Join-Path $script:localDir $name), $out, $true)
        return
    }

    if ($script:apiBase -and ($name -eq 'manifest.json' -or $name -eq 'manifest.json.sig')) {
        $url = "$script:apiBase/${name}?ref=$script:branch"
    } else {
        $url = "$script:base/$name"
        if ($name -eq 'manifest.json' -or $name -eq 'manifest.json.sig') {
            $url += "?t=$script:nonce"
        }
    }
    $request = [Net.HttpWebRequest]::Create($url)
    $request.UserAgent = 'BrainOut-Friends-Updater'
    $request.Accept = 'application/vnd.github.raw+json'
    $request.Timeout = 30000
    $request.ReadWriteTimeout = 300000
    $request.AutomaticDecompression = [Net.DecompressionMethods]::GZip -bor [Net.DecompressionMethods]::Deflate

    try {
        $response = $request.GetResponse()
    } catch [Net.WebException] {
        $status = if ($_.Exception.Response) { [int]$_.Exception.Response.StatusCode } else { 0 }
        if ($status -eq 404) { throw "Файл не найден: $name" }
        if ($status -eq 401 -or $status -eq 403) { throw "Нет доступа к $name ($status)" }
        throw "Не удалось скачать $name. Проверьте интернет и повторите."
    }

    $total = $response.ContentLength
    $input = $response.GetResponseStream()
    $output = [IO.File]::Create($out)
    $buffer = New-Object byte[] 131072
    $received = 0L
    $lastPercent = -1
    $lastMegabyte = 0

    try {
        while (($read = $input.Read($buffer, 0, $buffer.Length)) -gt 0) {
            $output.Write($buffer, 0, $read)
            $received += $read

            if ($total -gt 0) {
                $percent = [math]::Floor(100 * $received / $total)
                if ($percent -ne $lastPercent -and ($percent % 5 -eq 0 -or $percent -eq 100)) {
                    Write-Host ("Загрузка {0}: {1}%" -f $name, $percent)
                    $lastPercent = $percent
                }
            } else {
                $megabyte = [math]::Floor($received / 1MB)
                if ($megabyte -ne $lastMegabyte) {
                    Write-Host ("Загрузка {0}: {1} МБ" -f $name, $megabyte)
                    $lastMegabyte = $megabyte
                }
            }
        }
    } finally {
        $output.Dispose()
        $input.Dispose()
        $response.Dispose()
    }
}

function Test-ManifestSignature([string]$file, [string]$signatureFile) {
    try {
        $rsa = New-Object Security.Cryptography.RSACryptoServiceProvider
        $parameters = New-Object Security.Cryptography.RSAParameters
        $parameters.Modulus = [Convert]::FromBase64String($ManifestModulus)
        $parameters.Exponent = [Convert]::FromBase64String($ManifestExponent)
        $rsa.ImportParameters($parameters)
        $signature = [Convert]::FromBase64String(
            (Get-Content -Raw -Encoding ASCII -LiteralPath $signatureFile).Trim())
        $sha = [Security.Cryptography.SHA256]::Create()
        try {
            return $rsa.VerifyData([IO.File]::ReadAllBytes($file), $sha, $signature)
        } finally {
            $sha.Dispose()
            $rsa.Dispose()
        }
    } catch {
        return $false
    }
}

try {
    PlainPath (Join-Path $root 'client')
    PlainPath (Join-Path $root 'client/packages')
    PlainPath $state
    [void][IO.Directory]::CreateDirectory($state)
    $lock = [IO.File]::Open((Join-Path $state 'lock'), 'OpenOrCreate', 'ReadWrite', 'None')
    PlainPath $work
    Recover
    CleanWork

    $cache = Join-Path $state 'installed'
    if ($Offline) { $Source = $cache }
    if (!$Source) {
        $Source = (Get-Content -Raw -Encoding UTF8 -LiteralPath (Join-Path $root 'updates.url')).Trim()
    }

    $script:localDir = $null
    $script:apiBase = $null
    $script:branch = $null

    if ($Source -match '^https://raw\.githubusercontent\.com/([^/]+)/([^/]+)/([^/]+)/?$') {
        $script:branch = $Matches[3]
        $script:base = 'https://raw.githubusercontent.com/' + $Matches[1] + '/' + $Matches[2] + '/' + $script:branch
        $script:apiBase = 'https://api.github.com/repos/' + $Matches[1] + '/' + $Matches[2] + '/contents'
    } elseif ($Source -match '^https://github\.com/([^/]+)/([^/]+?)(?:\.git)?/?$') {
        $script:branch = 'client-updates'
        $script:base = 'https://raw.githubusercontent.com/' + $Matches[1] + '/' + $Matches[2] + '/' + $script:branch
        $script:apiBase = 'https://api.github.com/repos/' + $Matches[1] + '/' + $Matches[2] + '/contents'
    } elseif ($Source -match '^https://') {
        $script:base = $Source.TrimEnd('/')
    } elseif ([IO.Path]::IsPathRooted($Source)) {
        $script:localDir = $Source
    } else {
        throw 'В updates.url нужен HTTPS-адрес или путь к локальной папке.'
    }

    [Net.ServicePointManager]::SecurityProtocol = [Net.ServicePointManager]::SecurityProtocol -bor [Net.SecurityProtocolType]::Tls12
    [void][IO.Directory]::CreateDirectory($work)

    $man = Join-Path $work 'manifest.json'
    Fetch 'manifest.json' $man
    $manSig = Join-Path $work 'manifest.json.sig'
    Fetch 'manifest.json.sig' $manSig
    if (!(Test-ManifestSignature $man $manSig)) { throw 'Подпись манифеста неверна' }
    $m = Get-Content -Raw -Encoding UTF8 -LiteralPath $man | ConvertFrom-Json
    if ($m.format -ne 1 -or $m.version -cnotmatch '^[a-f0-9]{16}$') { throw 'Неверный формат manifest.json' }

    $seen = @{}
    $changes = @()

    foreach ($f in $m.files) {
        $dest = GamePath $f.path
        if ($seen.ContainsKey($f.path) -or $f.sha256 -cnotmatch '^[a-f0-9]{64}$' -or [long]$f.size -le 0) {
            throw 'Повреждён manifest.json'
        }
        $seen[$f.path] = $true
        if ([IO.File]::Exists($dest) -and (Get-Item -LiteralPath $dest).Length -eq $f.size -and (FileDigest $dest) -eq $f.sha256) {
            continue
        }
        $changes += @{ path = $f.path; existed = [IO.File]::Exists($dest); sha = $f.sha256; size = $f.size }
    }

    foreach ($required in 'client/brainout-desktop.jar', 'client/packages/base.zip', 'client/packages/freeplay.zip', 'client/packages/mainmenu.zip', 'client/packages/sounds.zip', 'client/packages/halloween.zip') {
        if (!$seen.ContainsKey($required)) { throw "В манифесте отсутствует $required" }
    }

    foreach ($name in $m.removed) {
        $dest = GamePath $name
        if ($seen.ContainsKey($name)) { throw 'Повреждён список removed' }
        $seen[$name] = $true
        if ([IO.File]::Exists($dest)) { $changes += @{ path = $name; existed = $true } }
    }

    if ($Offline) {
        if ($changes.Count) { throw 'Файлы клиента повреждены. Для восстановления нужен интернет.' }
        exit 0
    }

    if (!$changes.Count) {
        if (!$CheckOnly) { SaveManifest }
        Write-Host "Обновлений нет ($($m.version))."
        exit 0
    }

    Write-Host "Доступно обновление: $($changes.Count) файл(ов)."
    if ($CheckOnly) { exit 0 }
    # Check before downloading and again before modifying any installed file.
    foreach ($item in $changes) {
        if ($item.existed) { Wait-UpdateFile (GamePath $item.path) }
    }

    foreach ($item in $changes) {
        if (!$item.sha) { continue }
        $file = Join-Path $work ('new/' + $item.path)
        [void][IO.Directory]::CreateDirectory([IO.Path]::GetDirectoryName($file))
        Fetch ('objects/' + $item.sha + '.bin') $file
        if ((Get-Item -LiteralPath $file).Length -ne $item.size -or (FileDigest $file) -ne $item.sha) {
            throw 'Контрольная сумма файла не совпала'
        }
    }

    # Check before downloading and again before modifying any installed file.
    foreach ($item in $changes) {
        if ($item.existed) { Wait-UpdateFile (GamePath $item.path) }
    }
    $text = @{ changes = $changes } | ConvertTo-Json -Depth 4
    [IO.File]::WriteAllText("$journal.tmp", $text)
    [IO.File]::Move("$journal.tmp", $journal)

    foreach ($item in $changes) {
        $dest = GamePath $item.path
        $old = Join-Path $work ('old/' + $item.path)
        [void][IO.Directory]::CreateDirectory([IO.Path]::GetDirectoryName($old))
        [void][IO.Directory]::CreateDirectory([IO.Path]::GetDirectoryName($dest))
        $new = Join-Path $work ('new/' + $item.path)
        if (!$item.sha) {
            [IO.File]::Move($dest, $old)
        } elseif ($item.existed) {
            [IO.File]::Replace($new, $dest, $old)
        } else {
            [IO.File]::Move($new, $dest)
        }
    }

    [IO.File]::Delete($journal)
    SaveManifest
    Write-Host "Обновление завершено ($($m.version))."
} catch {
    [Console]::Error.WriteLine($_.Exception.Message)
    if (!$lock) { exit 2 }
    try { Recover } catch { [Console]::Error.WriteLine('Не удалось откатить обновление. Запустите Play.cmd ещё раз.'); exit 2 }
    exit 1
} finally {
    if ($lock) {
        try { if (!(Test-Path -LiteralPath $journal)) { CleanWork } }
        finally { $lock.Dispose() }
    }
}
