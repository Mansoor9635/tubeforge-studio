# Build script for TubeForge Studio Windows executable and Setup installer
$ErrorActionPreference = "Stop"

$Root = Split-Path -Parent $PSScriptRoot
Set-Location $Root

$Python = Join-Path $Root ".venv\Scripts\python.exe"
if (-not (Test-Path $Python)) {
    throw "Virtual environment Python not found at $Python"
}

Write-Host "1/4 Generating Windows application icon..."
& $Python "scripts\generate_assets.py"

Write-Host "2/4 Cleaning previous build artifacts..."
Remove-Item -Recurse -Force -ErrorAction SilentlyContinue "build", "dist\TubeForgeStudio", "dist\installer"

Write-Host "3/4 Building standalone TubeForgeStudio.exe bundle with PyInstaller..."
& $Python -m PyInstaller --noconfirm "TubeForgeStudio.spec"

$IsccCandidates = @(
    "${env:ProgramFiles(x86)}\Inno Setup 6\ISCC.exe",
    "$env:ProgramFiles\Inno Setup 6\ISCC.exe",
    "$env:LOCALAPPDATA\Programs\Inno Setup 6\ISCC.exe"
)
$Iscc = $IsccCandidates | Where-Object { Test-Path $_ } | Select-Object -First 1

if (-not $Iscc) {
    $Cmd = Get-Command iscc -ErrorAction SilentlyContinue
    if ($Cmd) { $Iscc = $Cmd.Source }
}

if (-not $Iscc) {
    throw "Inno Setup 6 (ISCC.exe) not found. Install JRSoftware.InnoSetup first."
}

Write-Host "4/4 Building TubeForgeStudioSetup.exe installer with Inno Setup..."
& $Iscc "installer\TubeForgeStudio.iss"

Write-Host ""
Write-Host "Build complete:"
Write-Host "  App executable : $Root\dist\TubeForgeStudio\TubeForgeStudio.exe"
Write-Host "  Windows Setup  : $Root\dist\installer\TubeForgeStudioSetup.exe"
