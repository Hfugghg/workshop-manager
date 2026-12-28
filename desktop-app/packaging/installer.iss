; Windows installer, built by `gradle :desktop:packageInstaller`, which passes the version and folders.
#define AppName "Workshop Manager"

; Allows compiling by hand from this folder; gradle always passes the real path.
#ifndef RepoRoot
  #define RepoRoot "..\.."
#endif

[Setup]
AppId={{8F1C9A4E-3D52-4B7A-9C61-2E0D5A7B4F13}
AppName={#AppName}
AppVersion={#AppVersion}
AppPublisher=Hfugghg
AppPublisherURL=https://github.com/Hfugghg/workshop-manager
; Installs for the current user unless "for all users" is chosen.
PrivilegesRequired=lowest
PrivilegesRequiredOverridesAllowed=dialog
DefaultDirName={autopf}\{#AppName}
DisableProgramGroupPage=yes
ArchitecturesAllowed=x64compatible
ArchitecturesInstallIn64BitMode=x64compatible
SetupIconFile=app.ico
UninstallDisplayIcon={app}\{#AppName}.exe
WizardStyle=modern
Compression=lzma2/max
SolidCompression=yes
OutputDir={#OutputDir}
OutputBaseFilename=WorkshopManager-{#AppVersion}-setup

[Languages]
; ChineseSimplified is an "unofficial" Inno Setup translation; keep a copy next to this script
; (from jrsoftware/issrc tag is-6_7_1) because the Inno Setup installer does not ship it.
Name: "zh"; MessagesFile: "ChineseSimplified.isl"
Name: "en"; MessagesFile: "compiler:Default.isl"

[Tasks]
Name: "desktopicon"; Description: "{cm:CreateDesktopIcon}"; GroupDescription: "{cm:AdditionalIcons}"

[InstallDelete]
; Library file names change between versions, so an upgrade must not leave the old ones behind.
Type: filesandordirs; Name: "{app}\app"
Type: filesandordirs; Name: "{app}\runtime"

[Files]
Source: "{#SourceDir}\*"; DestDir: "{app}"; Flags: recursesubdirs ignoreversion
; License texts live in the repository rather than the build folder; gradle passes RepoRoot.
Source: "{#RepoRoot}\LICENSE"; DestDir: "{app}\licenses"; DestName: "LICENSE.txt"; Flags: ignoreversion
Source: "{#RepoRoot}\THIRD_PARTY_NOTICES.md"; DestDir: "{app}\licenses"; Flags: ignoreversion
Source: "{#RepoRoot}\licenses\*"; DestDir: "{app}\licenses"; Flags: recursesubdirs ignoreversion

[Icons]
Name: "{autoprograms}\{#AppName}"; Filename: "{app}\{#AppName}.exe"
Name: "{autodesktop}\{#AppName}"; Filename: "{app}\{#AppName}.exe"; Tasks: desktopicon

[Run]
Filename: "{app}\{#AppName}.exe"; Description: "{cm:LaunchProgram,{#AppName}}"; Flags: nowait postinstall skipifsilent
