param(
    [string]$Jdk = "",
    [string]$Out = ""
)

$ErrorActionPreference = 'Stop'

if (!$Jdk) {
    $Jdk = $env:JAVA_HOME
}

if (!$Jdk -or !(Test-Path -LiteralPath (Join-Path $Jdk 'bin/jlink.exe'))) {
    throw 'A full JDK with jmods is required: tools/build-runtime.ps1 -Jdk "C:\Program Files\Java\jdk-11"'
}

$jmods = Join-Path $Jdk 'jmods'
if (!(Test-Path -LiteralPath $jmods)) {
    throw "No jmods in $Jdk. Point -Jdk to a full JDK, not a JRE."
}

if (!$Out) {
    $Out = Join-Path (Split-Path $PSScriptRoot -Parent) 'runtime'
} elseif (![IO.Path]::IsPathRooted($Out)) {
    $Out = Join-Path (Get-Location) $Out
}

$modules = 'java.base,java.desktop,java.logging,java.naming,java.prefs,java.sql,jdk.unsupported,jdk.crypto.ec,jdk.charsets,jdk.httpserver,jdk.zipfs'

if (Test-Path -LiteralPath $Out) {
    throw "Output path already exists. Choose a new -Out directory: $Out"
}

& (Join-Path $Jdk 'bin/jlink.exe') `
    --module-path $jmods `
    --no-header-files `
    --no-man-pages `
    --strip-debug `
    --compress=2 `
    --add-modules $modules `
    --output $Out

if ($LASTEXITCODE -ne 0) {
    throw "jlink failed with exit code $LASTEXITCODE"
}

$size = (Get-ChildItem -LiteralPath $Out -Recurse -File | Measure-Object Length -Sum).Sum
Write-Host ("Runtime: {0} ({1:N1} MB)" -f $Out, ($size / 1MB))
