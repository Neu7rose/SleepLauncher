@echo off
setlocal EnableExtensions
set "GRADLE_VERSION=9.7.1"
set "GRADLE_SHA256=acd53f1edaf02f1a8ff99879f8a34b302661a057d9b063ae9e35b552f804d20a"
set "ROOT=%~dp0"
set "DIST_ROOT=%ROOT%.gradle-dist"
set "GRADLE_HOME=%DIST_ROOT%\gradle-%GRADLE_VERSION%"
set "GRADLE_BAT=%GRADLE_HOME%\bin\gradle.bat"
set "ZIP=%DIST_ROOT%\gradle-%GRADLE_VERSION%-bin.zip"

if exist "%GRADLE_BAT%" goto run
where powershell.exe >nul 2>nul
if errorlevel 1 (
  echo [Sleep] PowerShell nao foi encontrado.
  exit /b 1
)
if not exist "%DIST_ROOT%" mkdir "%DIST_ROOT%"

echo [Sleep] Baixando Gradle %GRADLE_VERSION%...
powershell.exe -NoProfile -ExecutionPolicy Bypass -Command "$ErrorActionPreference='Stop'; $ProgressPreference='SilentlyContinue'; Invoke-WebRequest -UseBasicParsing 'https://services.gradle.org/distributions/gradle-%GRADLE_VERSION%-bin.zip' -OutFile '%ZIP%'; $hash=(Get-FileHash -Algorithm SHA256 '%ZIP%').Hash.ToLowerInvariant(); if($hash -ne '%GRADLE_SHA256%'){ throw 'Checksum do Gradle invalido: '+$hash }"
if errorlevel 1 exit /b 1

echo [Sleep] Extraindo Gradle...
powershell.exe -NoProfile -ExecutionPolicy Bypass -Command "$ErrorActionPreference='Stop'; Expand-Archive -Path '%ZIP%' -DestinationPath '%DIST_ROOT%' -Force"
if errorlevel 1 exit /b 1
del /q "%ZIP%" >nul 2>nul

:run
call "%GRADLE_BAT%" %*
exit /b %ERRORLEVEL%
