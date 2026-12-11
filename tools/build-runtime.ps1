param(
    [string]$Jdk = "",
    [string]$Out = "runtime-min"
)

$ErrorActionPreference = 'Stop'

if (!$Jdk) {
    $Jdk = $env:JAVA_HOME
}

if (!$Jdk -or !(Test-Path -LiteralPath (Join-Path $Jdk 'bin/jlink.exe'))) {
    throw 'Укажите полный JDK с jmods: tools/build-runtime.ps1 -Jdk "C:\Program Files\Java\jdk-11"'
}

$jmods = Join-Path $Jdk 'jmods'
if (!(Test-Path -LiteralPath $jmods)) {
    throw "В $Jdk нет папки jmods. Нужен полный JDK, а не JRE."
}

$modules = 'java.base,java.desktop,java.logging,java.prefs,jdk.unsupported,jdk.crypto.ec,jdk.charsets'
$target = Join-Path (Get-Location) $Out

if (Test-Path -LiteralPath $target) {
    Remove-Item -LiteralPath $target -Recurse -Force
}

& (Join-Path $Jdk 'bin/jlink.exe') `
    --module-path $jmods `
    --no-header-files `
    --no-man-pages `
    --strip-debug `
    --compress=2 `
    --add-modules $modules `
    --output $target

Write-Host "Готово: $target"
Write-Host 'Проверьте клиент и сервер, затем замените player/runtime и server/runtime.'
