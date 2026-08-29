$ErrorActionPreference = 'Stop'
$Root = Split-Path -Parent $PSScriptRoot
Set-Location $Root

$Version = '0.1.15'
$UpgradeUuid = '7122adf7-ab5f-434e-9def-cef46d7ec42a'
$ReleaseDir = Join-Path $Root "build\releases\$Version"
$InstallDir = Join-Path $Root 'build\install\sleep-launcher'
$InputDir = Join-Path $InstallDir 'lib'
$MainJar = 'sleep-launcher-0.1.15.jar'

& "$Root\gradlew.bat" clean test check installDist
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

if (-not (Get-Command jpackage.exe -ErrorAction SilentlyContinue)) {
    throw 'jpackage.exe nao foi encontrado. Use um JDK 21 completo.'
}

New-Item -ItemType Directory -Force -Path $ReleaseDir | Out-Null

jpackage.exe `
  --type app-image `
  --name SleepLauncher `
  --app-version $Version `
  --input $InputDir `
  --main-jar $MainJar `
  --main-class dev.sleep.SleepApplication `
  --dest $ReleaseDir `
  --vendor Sleep `
  --description 'Sleep Launcher' `
  --java-options '-Xms32m' `
  --java-options '-Xmx384m' `
  --java-options '-XX:+UseSerialGC'
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

$ExeOut = Join-Path $ReleaseDir 'SleepLauncher.exe'
Copy-Item (Join-Path $ReleaseDir 'SleepLauncher\SleepLauncher.exe') $ExeOut -Force

try {
    jpackage.exe `
      --type exe `
      --name SleepLauncher `
      --app-version $Version `
      --input $InputDir `
      --main-jar $MainJar `
      --main-class dev.sleep.SleepApplication `
      --dest $ReleaseDir `
      --vendor Sleep `
      --description 'Sleep Launcher' `
      --java-options '-Xms32m' `
      --java-options '-Xmx384m' `
      --java-options '-XX:+UseSerialGC' `
      --win-menu `
      --win-shortcut `
      --win-per-user-install `
      --win-upgrade-uuid $UpgradeUuid

    $Generated = Get-ChildItem $ReleaseDir -Filter 'SleepLauncher-*.exe' | Select-Object -First 1
    if ($Generated) { Copy-Item $Generated.FullName (Join-Path $ReleaseDir 'SleepLauncher-Setup.exe') -Force }
} catch {
    Write-Warning 'O app-image foi criado, mas o instalador EXE falhou. Para EXE/MSI, instale WiX compativel com o jpackage do seu JDK.'
}

Get-ChildItem $ReleaseDir -File | ForEach-Object {
    $Hash = (Get-FileHash $_.FullName -Algorithm SHA256).Hash.ToLowerInvariant()
    "$Hash  $($_.Name)"
} | Set-Content (Join-Path $ReleaseDir 'checksums.txt') -Encoding UTF8

Write-Host "Release: $ReleaseDir"
