Set-StrictMode -Version Latest
$ErrorActionPreference = "Stop"

& "$PSScriptRoot/build.ps1"

$ManifestFile = "out/MANIFEST.MF"
$Utf8NoBom = New-Object System.Text.UTF8Encoding($false)
$ManifestLines = @(
    "Manifest-Version: 1.0",
    "Main-Class: main.ui.TacticsFrame",
    ""
)
[System.IO.File]::WriteAllLines((Join-Path (Get-Location) $ManifestFile), $ManifestLines, $Utf8NoBom)

jar cfm "out/tactics-sim.jar" $ManifestFile -C "out/classes" .
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

Write-Host "Packaged out/tactics-sim.jar successfully." -ForegroundColor Green