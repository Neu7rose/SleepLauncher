$ErrorActionPreference = 'Continue'
Write-Host '=== Sleep Launcher - Doctor ==='
Write-Host ''
Write-Host '[Java]'
java -version
Write-Host ''
Write-Host '[Javac]'
javac -version
Write-Host ''
Write-Host '[jpackage]'
$jpackage = Get-Command jpackage.exe -ErrorAction SilentlyContinue
if ($jpackage) { Write-Host $jpackage.Source } else { Write-Warning 'jpackage.exe nao encontrado (necessario apenas para empacotar).' }
Write-Host ''
Write-Host '[WiX]'
$wix = Get-Command candle.exe -ErrorAction SilentlyContinue
if ($wix) { Write-Host $wix.Source } else { Write-Host 'WiX nao encontrado (so necessario para alguns instaladores Windows).' }
Write-Host ''
Write-Host '[Sistema]'
Write-Host "OS: $([System.Environment]::OSVersion.VersionString)"
Write-Host "Arch: $env:PROCESSOR_ARCHITECTURE"
