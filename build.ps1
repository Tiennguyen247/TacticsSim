Set-StrictMode -Version Latest
$ErrorActionPreference = "Stop"

$OutDir = "out/classes"
if (Test-Path $OutDir) { Remove-Item -Recurse -Force $OutDir }
New-Item -ItemType Directory -Force -Path $OutDir | Out-Null

$Sources = @(Get-ChildItem -Path "src/main" -Recurse -Filter "*.java" | ForEach-Object { $_.FullName })
if ($Sources.Count -eq 0) {
    Write-Error "No Java source files found in src/main."
}

$ArgFile = "out/sources.txt"
$Utf8NoBom = New-Object System.Text.UTF8Encoding($false)
[System.IO.File]::WriteAllLines((Join-Path (Get-Location) $ArgFile), $Sources, $Utf8NoBom)

javac --release 21 -d $OutDir "@$ArgFile"
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

Write-Host "Build succeeded: $($Sources.Count) files compiled to $OutDir" -ForegroundColor Green