[Setup]
AppId=RiveMaster.Pokemon
AppName=Pokemon
AppVersion=1.0
DefaultDirName={localappdata}\Programs\RiveMaster\Pokemon
DefaultGroupName=Pokemon
PrivilegesRequired=lowest
ArchitecturesAllowed=x64compatible
ArchitecturesInstallIn64BitMode=x64compatible
WizardStyle=modern
OutputDir=..\build\dist
OutputBaseFilename=Instalar-Pokemon
Compression=lzma2
SolidCompression=yes
UninstallDisplayName=Pokemon y servidor

[Languages]
Name: "es"; MessagesFile: "compiler:Languages\Spanish.isl"

[Types]
Name: "juego"; Description: "Solo el juego"
Name: "servidor"; Description: "Solo el servidor dedicado"
Name: "ambos"; Description: "Juego y servidor dedicado"

[Components]
Name: "juego"; Description: "Juego y editor"; Types: juego ambos
Name: "servidor"; Description: "Servidor LAN y salas online"; Types: servidor ambos

[Tasks]
Name: "desktopicon"; Description: "Crear accesos directos en el escritorio"

[Files]
Source: "..\build\imagen\Pokemon\*"; DestDir: "{app}"; Excludes: "Pokemon.exe,Servidor.exe,Pokemon.cfg,Servidor.cfg"; Flags: recursesubdirs ignoreversion
Source: "..\build\imagen\Pokemon\Pokemon.exe"; DestDir: "{app}"; Components: juego; Flags: ignoreversion
Source: "..\build\imagen\Pokemon\app\Pokemon.cfg"; DestDir: "{app}\app"; Components: juego; Flags: ignoreversion
Source: "..\Tiles\*"; DestDir: "{app}\Tiles"; Components: juego; Flags: recursesubdirs ignoreversion
Source: "..\data\studio\*"; DestDir: "{app}\data\studio"; Components: juego; Flags: recursesubdirs onlyifdoesntexist uninsneveruninstall
Source: "..\build\imagen\Pokemon\Servidor.exe"; DestDir: "{app}"; Components: servidor; Flags: ignoreversion
Source: "..\build\imagen\Pokemon\app\Servidor.cfg"; DestDir: "{app}\app"; Components: servidor; Flags: ignoreversion
Source: "Configuracion.ini"; DestDir: "{app}"; Components: servidor; Flags: onlyifdoesntexist uninsneveruninstall
Source: "..\MULTIJUGADOR_INTERNET.md"; DestDir: "{app}"; Flags: ignoreversion

[Icons]
Name: "{group}\Pokemon"; Filename: "{app}\Pokemon.exe"; WorkingDir: "{app}"; Components: juego
Name: "{group}\Servidor dedicado"; Filename: "{app}\Servidor.exe"; WorkingDir: "{app}"; Components: servidor
Name: "{autodesktop}\Pokemon"; Filename: "{app}\Pokemon.exe"; WorkingDir: "{app}"; Tasks: desktopicon; Components: juego
Name: "{autodesktop}\Servidor dedicado"; Filename: "{app}\Servidor.exe"; WorkingDir: "{app}"; Tasks: desktopicon; Components: servidor

[Run]
Filename: "{app}\Pokemon.exe"; Description: "Abrir el juego"; WorkingDir: "{app}"; Components: juego; Flags: postinstall nowait skipifsilent unchecked
Filename: "{app}\Servidor.exe"; Description: "Abrir el panel del servidor"; WorkingDir: "{app}"; Components: servidor; Flags: postinstall nowait skipifsilent unchecked
