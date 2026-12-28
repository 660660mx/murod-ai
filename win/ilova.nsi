; 108 (101) Card club: Windows oʻrnatuvchisi. Oʻyinni Edge yoki Chrome ning alohida oynasida ochadi (administrator huquqi kerak emas)
Unicode true
!include LogicLib.nsh
!include MUI2.nsh
!define N "108 Card club"
!define U "https://go108.murodjon108.workers.dev/?app=win"
!define R "Software\Microsoft\Windows\CurrentVersion\Uninstall\108CardClub"
Name "108 (101) Card club"
OutFile "${OUT}"
InstallDir "$LOCALAPPDATA\Programs\108 Card club"
RequestExecutionLevel user
SetCompressor /SOLID lzma
!define MUI_ICON "ilova.ico"
!define MUI_UNICON "ilova.ico"
!define MUI_WELCOMEFINISHPAGE_BITMAP "yon.bmp"
!define MUI_FINISHPAGE_RUN
!define MUI_FINISHPAGE_RUN_FUNCTION Run
!insertmacro MUI_PAGE_INSTFILES
!insertmacro MUI_PAGE_FINISH
!insertmacro MUI_UNPAGE_CONFIRM
!insertmacro MUI_UNPAGE_INSTFILES
!insertmacro MUI_LANGUAGE "English"
!insertmacro MUI_LANGUAGE "Uzbek"
!insertmacro MUI_LANGUAGE "Russian"
!insertmacro MUI_LANGUAGE "Korean"
!insertmacro MUI_LANGUAGE "German"
VIProductVersion "1.5.0.0"
VIAddVersionKey "ProductName" "108 (101) Card club"
VIAddVersionKey "FileDescription" "108 (101) Card club"
VIAddVersionKey "FileVersion" "1.5.0"
VIAddVersionKey "LegalCopyright" "Murodjon"
Var B
Function Find
  StrCpy $B ""
  !macro T root key
    ${If} $B == ""
      ReadRegStr $B ${root} "Software\Microsoft\Windows\CurrentVersion\App Paths\${key}" ""
      ${IfNot} ${FileExists} "$B"
        StrCpy $B ""
      ${EndIf}
    ${EndIf}
  !macroend
  !macro P path
    ${If} $B == ""
    ${AndIf} ${FileExists} "${path}"
      StrCpy $B "${path}"
    ${EndIf}
  !macroend
  !insertmacro T HKCU "msedge.exe"
  !insertmacro T HKLM "msedge.exe"
  !insertmacro P "$PROGRAMFILES32\Microsoft\Edge\Application\msedge.exe"
  !insertmacro P "$PROGRAMFILES64\Microsoft\Edge\Application\msedge.exe"
  !insertmacro T HKCU "chrome.exe"
  !insertmacro T HKLM "chrome.exe"
  !insertmacro P "$PROGRAMFILES64\Google\Chrome\Application\chrome.exe"
  !insertmacro P "$LOCALAPPDATA\Google\Chrome\Application\chrome.exe"
FunctionEnd
Function Run
  Call Find
  ${If} $B == ""
    ExecShell "open" "${U}"
  ${Else}
    Exec '"$B" --app=${U}'
  ${EndIf}
FunctionEnd
Section
  SetOutPath "$INSTDIR"
  File "ilova.ico"
  WriteUninstaller "$INSTDIR\uninstall.exe"
  Call Find
  ${If} $B == ""
    ; Edge ham, Chrome ham topilmadi: odatdagi brauzerda ochiladi
    WriteINIStr "$DESKTOP\${N}.url" "InternetShortcut" "URL" "${U}"
    WriteINIStr "$DESKTOP\${N}.url" "InternetShortcut" "IconFile" "$INSTDIR\ilova.ico"
    WriteINIStr "$DESKTOP\${N}.url" "InternetShortcut" "IconIndex" "0"
    CopyFiles /SILENT "$DESKTOP\${N}.url" "$SMPROGRAMS\${N}.url"
  ${Else}
    CreateShortcut "$DESKTOP\${N}.lnk" "$B" "--app=${U}" "$INSTDIR\ilova.ico" 0
    CreateShortcut "$SMPROGRAMS\${N}.lnk" "$B" "--app=${U}" "$INSTDIR\ilova.ico" 0
  ${EndIf}
  WriteRegStr HKCU "${R}" "DisplayName" "108 (101) Card club"
  WriteRegStr HKCU "${R}" "DisplayIcon" "$INSTDIR\ilova.ico"
  WriteRegStr HKCU "${R}" "DisplayVersion" "1.5"
  WriteRegStr HKCU "${R}" "Publisher" "Murodjon"
  WriteRegStr HKCU "${R}" "UninstallString" '"$INSTDIR\uninstall.exe"'
  WriteRegDWORD HKCU "${R}" "NoModify" 1
  WriteRegDWORD HKCU "${R}" "NoRepair" 1
  WriteRegDWORD HKCU "${R}" "EstimatedSize" 400
SectionEnd
Section "Uninstall"
  Delete "$DESKTOP\${N}.lnk"
  Delete "$DESKTOP\${N}.url"
  Delete "$SMPROGRAMS\${N}.lnk"
  Delete "$SMPROGRAMS\${N}.url"
  Delete "$INSTDIR\ilova.ico"
  Delete "$INSTDIR\uninstall.exe"
  RMDir "$INSTDIR"
  DeleteRegKey HKCU "${R}"
SectionEnd
