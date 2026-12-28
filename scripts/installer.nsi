Unicode True
RequestExecutionLevel user
Name "Sleep Launcher"
OutFile "..\build\releases\${VERSION}\SleepLauncher-Setup.exe"
InstallDir "$LOCALAPPDATA\Programs\SleepLauncher"
SetCompressor zlib
SilentInstall normal
!define KEY "Software\Microsoft\Windows\CurrentVersion\Uninstall\SleepLauncherV2"
Page instfiles
UninstPage uninstConfirm
UninstPage instfiles
LoadLanguageFile "${NSISDIR}\Contrib\Language files\PortugueseBR.nlf"
Section
  StrCpy $INSTDIR "$LOCALAPPDATA\Programs\SleepLauncher"
  RMDir /r "$INSTDIR\stage"
  SetOutPath "$INSTDIR\stage"
  File /r "..\build\image\SleepLauncher\*"
  SetOutPath "$INSTDIR"
  IfFileExists "$INSTDIR\current\SleepLauncher.exe" 0 publish
  RMDir /r "$INSTDIR\previous"
  ClearErrors
  Rename "$INSTDIR\current" "$INSTDIR\previous"
  IfErrors failed
publish:
  ClearErrors
  Rename "$INSTDIR\stage" "$INSTDIR\current"
  IfErrors rollback
  WriteUninstaller "$INSTDIR\Uninstall.exe"
  WriteRegStr HKCU "${KEY}" "DisplayName" "Sleep Launcher"
  WriteRegStr HKCU "${KEY}" "DisplayVersion" "${VERSION}"
  WriteRegStr HKCU "${KEY}" "UninstallString" '"$INSTDIR\Uninstall.exe"'
  SetOutPath "$INSTDIR\current"
  CreateShortcut "$DESKTOP\Sleep Launcher.lnk" "$INSTDIR\current\SleepLauncher.exe"
  CreateShortcut "$SMPROGRAMS\Sleep Launcher.lnk" "$INSTDIR\current\SleepLauncher.exe"
  Exec '"$INSTDIR\current\SleepLauncher.exe"'
  IfErrors 0 done
  SetOutPath "$INSTDIR"
  Rename "$INSTDIR\current" "$INSTDIR\stage"
rollback:
  Rename "$INSTDIR\previous" "$INSTDIR\current"
failed:
  MessageBox MB_ICONSTOP "Feche o Sleep Launcher e tente novamente."
  Abort
done:
SectionEnd
Section "Uninstall"
  StrCpy $INSTDIR "$LOCALAPPDATA\Programs\SleepLauncher"
  Delete "$DESKTOP\Sleep Launcher.lnk"
  Delete "$SMPROGRAMS\Sleep Launcher.lnk"
  DeleteRegKey HKCU "${KEY}"
  RMDir /r "$INSTDIR\current"
  RMDir /r "$INSTDIR\previous"
  RMDir /r "$INSTDIR\stage"
  Delete "$INSTDIR\Uninstall.exe"
  RMDir "$INSTDIR"
SectionEnd
