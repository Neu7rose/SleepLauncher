$ErrorActionPreference = 'Stop'
$root = Resolve-Path "$PSScriptRoot\.."
Push-Location $root
try {
  & .\gradlew.bat clean test build
  if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
  Write-Host ''
  Write-Host '[Sleep] Build concluido.'
  Write-Host "JARs: $root\build\libs"
} finally {
  Pop-Location
}
