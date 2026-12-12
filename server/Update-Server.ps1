param([switch]$CheckOnly)

$ErrorActionPreference = 'Stop'
$root = $PSScriptRoot
$state = Join-Path $root '.brainout-update'
$lock = $null
$work = Join-Path $state 'server-transaction'
$journal = Join-Path $work 'journal.json'
$ManifestModulus = 'kwpQkB2D7m2bMUYJK1n5RVjdniMlcRAcRsy7nZcaGjb7sxSNOgCcuEGpadX8+IUz6I1CQt+BeSkNZSc1gnVMD/T60Nl0s2Yc7UiKJTqLTFYfMVLiJY7RdYFh9NnUIqp4rtsfbEEYyO/cjfIgfMzOAqx8TN6ZTR1wiHMehQZHgA7+gZXr/adGLbWt18ndFgeFCDvt8gJw7HRbFgMypw7nv9NMhdXe/ioPzN56XPNW/hVuu+xvP4qGkaYMsRYeBWpzdLNJcCb9hQRHEHZeDDvYjKP1AhqQ2AxVcTecryp+GKhkOK7Qoif7ywe9T7/4ngYH55crtPd/cPXC43WJfMw2zw=='
$ManifestExponent = 'AQAB'

function FileDigest([string]$path) {
    $stream = [IO.File]::OpenRead($path)
    $sha = [Security.Cryptography.SHA256]::Create()
    try { return [BitConverter]::ToString($sha.ComputeHash($stream)).Replace('-', '') }
    finally { $stream.Dispose(); $sha.Dispose() }
}

function LocalPath([string]$name) {
    if ($name -cnotmatch '^[A-Za-z0-9][A-Za-z0-9_./-]*$' -or $name.Contains('..') -or
        $name -cmatch '(^|/)(accounts|backups|Invitations|runtime)/') {
        throw "Недопустимый путь в манифесте: $name"
    }
    return Join-Path $root ($name.Replace('/', '\'))
}

function Recover {
    if (!(Test-Path -LiteralPath $journal)) { return }
    $items = (Get-Content -Raw -Encoding UTF8 -LiteralPath $journal | ConvertFrom-Json).changes
    foreach ($item in $items) {
        $dest = LocalPath $item.path
        $backup = Join-Path $work ('old\' + $item.path.Replace('/', '\'))
        if (Test-Path -LiteralPath $backup) {
            [IO.File]::Copy($backup, $dest, $true)
        } elseif (!$item.existed -and [IO.File]::Exists($dest)) {
            [IO.File]::Delete($dest)
        }
    }
    [IO.File]::Delete($journal)
}

function Resolve-Base([string]$owner, [string]$repo, [string]$branch) {
    $headers = @{ 'User-Agent' = 'BrainOut-Server-Updater'; 'Accept' = 'application/vnd.github+json' }
    try {
        [Net.ServicePointManager]::SecurityProtocol = [Net.ServicePointManager]::SecurityProtocol -bor [Net.SecurityProtocolType]::Tls12
        $commit = Invoke-RestMethod -Uri "https://api.github.com/repos/$owner/$repo/commits/$branch" -Headers $headers -TimeoutSec 20
    } catch {
        return $null
    }
    return "https://raw.githubusercontent.com/$owner/$repo/$($commit.sha)"
}

function Fetch([string]$name, [string]$out) {
    [void][IO.Directory]::CreateDirectory([IO.Path]::GetDirectoryName($out))
    if ($script:localDir) {
        [IO.File]::Copy((Join-Path $script:localDir $name), $out, $true)
        return $true
    }
    [Net.ServicePointManager]::SecurityProtocol = [Net.ServicePointManager]::SecurityProtocol -bor [Net.SecurityProtocolType]::Tls12
    $client = New-Object Net.WebClient
    $client.Headers['User-Agent'] = 'BrainOut-Server-Updater'
    try {
        $client.DownloadFile("$script:base/$name", $out)
        return $true
    } catch [Net.WebException] {
        return $false
    } finally {
        $client.Dispose()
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
    [void][IO.Directory]::CreateDirectory($state)
    $lock = [IO.File]::Open((Join-Path $state 'server.lock'), 'OpenOrCreate', 'ReadWrite', 'None')
    Recover
    if (Test-Path -LiteralPath $work) { Remove-Item -LiteralPath $work -Recurse -Force }
    [void][IO.Directory]::CreateDirectory($work)

    $source = (Get-Content -Raw -Encoding UTF8 -LiteralPath (Join-Path $root 'updates.url')).Trim()
    $script:localDir = $null
    $script:base = $null
    if ($source -match '^https://raw\.githubusercontent\.com/([^/]+)/([^/]+)/([^/]+)/?$') {
        $script:base = Resolve-Base $Matches[1] $Matches[2] $Matches[3]
        if (!$script:base) {
            Write-Host 'GitHub недоступен, сервер запускается без обновления.'
            exit 2
        }
    } elseif ([IO.Path]::IsPathRooted($source)) {
        $script:localDir = $source
    } else {
        throw 'В updates.url нужен адрес raw.githubusercontent.com или путь к локальной папке.'
    }

    $man = Join-Path $work 'server-manifest.json'
    $manSig = Join-Path $work 'server-manifest.json.sig'
    if (!(Fetch 'server-manifest.json' $man) -or !(Fetch 'server-manifest.json.sig' $manSig)) {
        Write-Host 'GitHub недоступен, сервер запускается без обновления.'
        exit 2
    }
    if (!(Test-ManifestSignature $man $manSig)) { throw 'Подпись манифеста сервера неверна' }

    $m = Get-Content -Raw -Encoding UTF8 -LiteralPath $man | ConvertFrom-Json
    if ($m.format -ne 1 -or $m.version -cnotmatch '^[a-f0-9]{16}$') { throw 'Неверный формат server-manifest.json' }

    $seen = @{}
    $changes = @()
    foreach ($f in $m.files) {
        $dest = LocalPath $f.path
        if ($seen.ContainsKey($f.path) -or $f.sha256 -cnotmatch '^[a-f0-9]{64}$' -or [long]$f.size -le 0) {
            throw 'Повреждён server-manifest.json'
        }
        $seen[$f.path] = $true
        # The host owns the live configuration. Restore defaults only if it is missing.
        if ($f.path -eq 'server/server-free.json' -and [IO.File]::Exists($dest)) { continue }
        if ([IO.File]::Exists($dest) -and (Get-Item -LiteralPath $dest).Length -eq $f.size -and (FileDigest $dest) -eq $f.sha256) {
            continue
        }
        $changes += @{ path = $f.path; existed = [IO.File]::Exists($dest); sha = $f.sha256; size = $f.size }
    }
    foreach ($name in $m.removed) {
        if ($name -eq 'server/server-free.json') { continue }
        $dest = LocalPath $name
        if ($seen.ContainsKey($name)) { throw 'Повреждён список removed' }
        $seen[$name] = $true
        if ([IO.File]::Exists($dest)) { $changes += @{ path = $name; existed = $true; sha = $null; size = 0 } }
    }

    if (!$changes.Count) {
        Write-Host "Сервер актуален ($($m.version))."
        exit 0
    }
    Write-Host "Доступно обновление сервера: $($changes.Count) файл(ов)."
    if ($CheckOnly) { exit 0 }

    foreach ($item in $changes) {
        if (!$item.sha) { continue }
        $file = Join-Path $work ('new\' + $item.path.Replace('/', '\'))
        Write-Host "Загрузка $($item.path)"
        if (!(Fetch ('server/' + $item.path) $file)) {
            Write-Host 'GitHub недоступен во время загрузки, сервер запускается без обновления.'
            exit 2
        }
        if ((Get-Item -LiteralPath $file).Length -ne $item.size -or (FileDigest $file) -ne $item.sha) {
            throw "Контрольная сумма не совпала: $($item.path)"
        }
    }

    foreach ($item in $changes) {
        if (!$item.existed) { continue }
        $dest = LocalPath $item.path
        $old = Join-Path $work ('old\' + $item.path.Replace('/', '\'))
        [void][IO.Directory]::CreateDirectory([IO.Path]::GetDirectoryName($old))
        [IO.File]::Copy($dest, $old, $true)
    }

    $text = @{ changes = $changes } | ConvertTo-Json -Depth 4
    [IO.File]::WriteAllText("$journal.tmp", $text)
    [IO.File]::Move("$journal.tmp", $journal)

    foreach ($item in $changes) {
        $dest = LocalPath $item.path
        if (!$item.sha) {
            [IO.File]::Delete($dest)
            continue
        }
        $new = Join-Path $work ('new\' + $item.path.Replace('/', '\'))
        [void][IO.Directory]::CreateDirectory([IO.Path]::GetDirectoryName($dest))
        if ($item.existed) {
            [IO.File]::Copy($new, $dest, $true)
        } else {
            [IO.File]::Move($new, $dest)
        }
    }

    [IO.File]::Delete($journal)
    Remove-Item -LiteralPath $work -Recurse -Force
    Write-Host "Обновление сервера завершено ($($m.version))."
    exit 0
} catch {
    [Console]::Error.WriteLine($_.Exception.Message)
    if (!$lock) { exit 1 }
    try { Recover } catch { [Console]::Error.WriteLine('Не удалось откатить обновление сервера. Переустановите архив BrainOut-Server.zip.') }
    exit 1
} finally {
    if ($lock) { $lock.Dispose() }
}
