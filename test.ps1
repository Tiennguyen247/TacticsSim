Set-StrictMode -Version Latest
$ErrorActionPreference = "Stop"

& "$PSScriptRoot/build.ps1"

$TestOutDir = "out/test-classes"
if (Test-Path $TestOutDir) { Remove-Item -Recurse -Force $TestOutDir }
New-Item -ItemType Directory -Force -Path $TestOutDir | Out-Null

$TestSources = @(Get-ChildItem -Path "src/test" -Recurse -Filter "*.java" | ForEach-Object { $_.FullName })
if ($TestSources.Count -eq 0) {
    Write-Host "No test files found in src/test yet." -ForegroundColor Yellow
    exit 0
}

$TestArgFile = "out/test-sources.txt"
$Utf8NoBom = New-Object System.Text.UTF8Encoding($false)
[System.IO.File]::WriteAllLines((Join-Path (Get-Location) $TestArgFile), $TestSources, $Utf8NoBom)

javac --release 21 -cp "out/classes" -d $TestOutDir "@$TestArgFile"
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

java -ea -cp "out/classes;out/test-classes" test.tactics.TestRunner
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }