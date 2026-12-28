$ErrorActionPreference = 'Stop'
Set-Location (Split-Path -Parent $PSScriptRoot)
$Version = ((Get-Content src/main/java/dev/sleep/BuildInfo.java -Raw) -split 'VERSION = "')[1].Split('"')[0]
if ($Version -notmatch '^\d+\.\d+\.\d+$') { throw 'Version' }
$key = 'src/main/resources/update-public-key.txt'
if ($env:SLEEP_UPDATE_PUBLIC_KEY) {
    [IO.File]::WriteAllText((Join-Path $PWD $key), $env:SLEEP_UPDATE_PUBLIC_KEY.Trim(), [Text.Encoding]::ASCII)
}
try {
    if ($env:GITHUB_ACTIONS -eq "true") { gradle clean test installDist } else { & .\gradlew.bat clean test installDist }
    if ($LASTEXITCODE) { throw 'Gradle failed' }
} finally {
    if ($env:SLEEP_UPDATE_PUBLIC_KEY) { Remove-Item $key -ErrorAction SilentlyContinue }
}
$Release = "build/releases/$Version"
$InputDir = 'build/install/SleepLauncher/lib'
$Jar = "SleepLauncher-$Version.jar"
if (!(Test-Path "$InputDir/$Jar")) { throw "Missing $Jar" }
New-Item -Type Directory -Force $Release | Out-Null
jpackage.exe --type app-image --name SleepLauncher --app-version $Version --input $InputDir --main-jar $Jar --main-class dev.sleep.Desktop --dest build/image --vendor Sleep --java-options '-Xms32m' --java-options '-Xmx384m' --java-options '-XX:+UseSerialGC' --add-modules java.se,jdk.crypto.ec,jdk.httpserver,jdk.unsupported,jdk.charsets,jdk.localedata,jdk.zipfs,jdk.naming.dns,jdk.management
if ($LASTEXITCODE -or !(Test-Path 'build/image/SleepLauncher/SleepLauncher.exe')) { throw 'jpackage failed' }
Copy-Item LICENSE build/image/SleepLauncher
Compress-Archive build/image/SleepLauncher "$Release/SleepLauncher-Portable.zip"
$compiler = Get-Command makensis.exe -ErrorAction SilentlyContinue
if (!$compiler) { $compiler = "${env:ProgramFiles(x86)}\NSIS\makensis.exe" } else { $compiler = $compiler.Source }
& $compiler "/DVERSION=$Version" scripts/installer.nsi
if ($LASTEXITCODE -or !(Test-Path "$Release/SleepLauncher-Setup.exe")) { throw 'NSIS failed' }
Copy-Item CHANGELOG.md $Release
Get-ChildItem $Release -File | ForEach-Object {
    "$((Get-FileHash $_.FullName -Algorithm SHA256).Hash.ToLowerInvariant())  $($_.Name)"
} | Set-Content "$Release/checksums.txt" -Encoding ASCII
