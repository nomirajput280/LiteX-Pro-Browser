[Setup]
AppId=NexoraTech.GXBrowser.Beta
AppName=GX Browser Beta
AppPublisher=Nexora Tech
AppVersion=0.1.6
DefaultDirName={localappdata}\Programs\Nexora\GXBrowserBeta
PrivilegesRequired=lowest
ArchitecturesAllowed=x64compatible
ArchitecturesInstallIn64BitMode=x64compatible
OutputDir=output
OutputBaseFilename=GX-Browser-Beta-Windows-x64
UninstallDisplayIcon={app}\GXBrowser.exe
Compression=lzma2/fast
SolidCompression=yes
[Files]
Source: "dist\GXBrowser\*"; DestDir: "{app}"; Flags: ignoreversion recursesubdirs createallsubdirs
Source: "GPL-3.0-reference.txt"; DestDir: "{app}"
Source: "PRIVACY.md"; DestDir: "{app}"
[Icons]
Name: "{userprograms}\GX Browser Beta"; Filename: "{app}\GXBrowser.exe"
[Run]
Filename: "{app}\GXBrowser.exe"; Description: "Launch GX Browser Beta"; Flags: nowait postinstall skipifsilent
