[Setup]
AppId=RRRTech.NexusGXPro
AppName=Nexus GX Pro
AppVersion=0.2.0
AppPublisher=RRR Tech Limited
AppPublisherURL=https://nexus-gx-browser.nomi-rajpoot500.workers.dev/
AppUpdatesURL=https://nexus-gx-browser.nomi-rajpoot500.workers.dev/
DefaultDirName={localappdata}\Programs\Nexus GX Pro
DefaultGroupName=Nexus GX Pro
PrivilegesRequired=lowest
ArchitecturesAllowed=x64compatible
ArchitecturesInstallIn64BitMode=x64compatible
MinVersion=10.0
WizardStyle=modern
ArchiveExtraction=full
Compression=lzma2
OutputDir=out
OutputBaseFilename=Nexus-GX-Pro-0.2.0-Windows-x64-Setup
UninstallDisplayIcon={app}\nexus.ico
SetupIconFile=nexus.ico
DisableProgramGroupPage=yes
CloseApplications=yes

[Files]
#include "runtime-files.iss"
Source: "app\*.py"; DestDir: "{app}\app"; Flags: ignoreversion
Source: "launch.py"; DestDir: "{app}"; Flags: ignoreversion
Source: "PRIVACY.md"; DestDir: "{app}"; Flags: ignoreversion
Source: "nexus.ico"; DestDir: "{app}"; Flags: ignoreversion

[Icons]
Name: "{userprograms}\Nexus GX Pro"; Filename: "{app}\runtime\pythonw.exe"; Parameters: """{app}\launch.py"""; WorkingDir: "{app}"; IconFilename: "{app}\nexus.ico"
[Run]
Filename: "{app}\runtime\pythonw.exe"; Parameters: """{app}\launch.py"""; WorkingDir: "{app}"; Description: "Open Nexus GX Pro"; Flags: postinstall nowait skipifsilent
