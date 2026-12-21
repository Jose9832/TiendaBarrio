; Instalador de Tienda RENACER para Windows (Inno Setup 6).
; No se compila a mano: lo compila instalador\empaquetar.ps1 después de armar instalador\paquete\.
; Resultado: instalador\salida\TiendaRenacer-Instalador.exe

#ifndef AppVersion
  #define AppVersion "1.0.0"
#endif

[Setup]
AppId={{8C1F5B0E-7A51-4A57-9E7B-2F6A3C1D9B42}
AppName=Tienda RENACER
AppVersion={#AppVersion}
AppVerName=Tienda RENACER {#AppVersion}
AppPublisher=Tienda RENACER
; Fuera de «Archivos de programa»: ahí también viven la base de datos y los respaldos.
DefaultDirName={sd}\TiendaRenacer
DisableDirPage=yes
DisableProgramGroupPage=yes
PrivilegesRequired=admin
ArchitecturesAllowed=x64compatible
ArchitecturesInstallIn64BitMode=x64compatible
MinVersion=10.0
OutputDir=salida
OutputBaseFilename=TiendaRenacer-Instalador
SetupIconFile=paquete\icono.ico
UninstallDisplayIcon={app}\icono.ico
UninstallDisplayName=Tienda RENACER
Compression=lzma2/max
SolidCompression=yes
WizardStyle=modern
CloseApplications=no

[Languages]
Name: "es"; MessagesFile: "compiler:Languages\Spanish.isl"

[Tasks]
Name: "impresiondirecta"; Description: "Imprimir los recibos directo en la impresora predeterminada, sin ventana de impresión (marque solo si la predeterminada es la impresora de recibos)"; Flags: unchecked
Name: "accesowifi"; Description: "Dejar abrir la tienda desde celulares en el mismo WiFi (menos seguro: por el WiFi la información viaja sin cifrar; márquelo solo si lo van a usar)"; Flags: unchecked

[Files]
Source: "paquete\*"; DestDir: "{app}"; Flags: ignoreversion recursesubdirs createallsubdirs

[Run]
Filename: "{sys}\WindowsPowerShell\v1.0\powershell.exe"; \
  Parameters: "-NoProfile -ExecutionPolicy Bypass -File ""{app}\instalar.ps1"" -Carpeta ""{app}"" {code:ParamDueno} {code:ParamImpresion} {code:ParamWifi} {code:ParamCopia}"; \
  StatusMsg: "Configurando la base de datos y el programa (puede tardar unos minutos)..."; Flags: waituntilterminated

[UninstallRun]
Filename: "{sys}\WindowsPowerShell\v1.0\powershell.exe"; \
  Parameters: "-NoProfile -ExecutionPolicy Bypass -File ""{app}\desinstalar.ps1"" -Carpeta ""{app}"""; \
  Flags: waituntilterminated runhidden; RunOnceId: "QuitarServicios"

[Code]
var
  PaginaDueno: TInputQueryWizardPage;
  PaginaCopia: TInputQueryWizardPage;

function YaInstalado(): Boolean;
begin
  Result := FileExists(AddBackslash(WizardDirValue()) + 'config\application.properties');
end;

procedure InitializeWizard();
begin
  PaginaDueno := CreateInputQueryPage(wpSelectTasks,
    'Dueño de la tienda', 'Con este usuario se entra a la tienda y se autorizan los fiados.',
    'Escriba el usuario (sin espacios) y una clave de al menos 8 caracteres. Guárdela bien: es la llave de la tienda.');
  PaginaDueno.Add('Usuario:', False);
  PaginaDueno.Add('Clave:', True);
  PaginaDueno.Add('Repita la clave:', True);

  PaginaCopia := CreateInputQueryPage(PaginaDueno.ID,
    'Copia de los respaldos (opcional)', 'Una segunda copia fuera de este disco protege la información si el PC se daña o le entra un virus.',
    'Escriba una carpeta en una memoria USB que quede conectada o en OneDrive / Google Drive (por ejemplo C:\Users\Tienda\OneDrive\RespaldosTienda). Déjelo vacío si no tiene.');
  PaginaCopia.Add('Carpeta:', False);
  PaginaCopia.Values[0] := GetPreviousData('CarpetaCopia', '');
end;

procedure RegisterPreviousData(PreviousDataKey: Integer);
begin
  SetPreviousData(PreviousDataKey, 'CarpetaCopia', Trim(PaginaCopia.Values[0]));
end;

function ShouldSkipPage(PageID: Integer): Boolean;
begin
  // Al actualizar, el dueño ya existe.
  Result := (PageID = PaginaDueno.ID) and YaInstalado();
end;

function UsuarioValido(U: String): Boolean;
var I: Integer; C: Char;
begin
  Result := Length(U) >= 3;
  for I := 1 to Length(U) do
  begin
    C := U[I];
    if not (((C >= 'a') and (C <= 'z')) or ((C >= 'A') and (C <= 'Z')) or ((C >= '0') and (C <= '9'))
            or (C = '.') or (C = '_') or (C = '-')) then Result := False;
  end;
end;

function NextButtonClick(CurPageID: Integer): Boolean;
begin
  Result := True;
  if CurPageID = PaginaDueno.ID then
  begin
    if not UsuarioValido(Trim(PaginaDueno.Values[0])) then
    begin
      MsgBox('El usuario debe tener al menos 3 letras o números, sin espacios.', mbError, MB_OK);
      Result := False;
    end
    else if Length(PaginaDueno.Values[1]) < 8 then
    begin
      MsgBox('La clave debe tener al menos 8 caracteres.', mbError, MB_OK);
      Result := False;
    end
    else if PaginaDueno.Values[1] <> PaginaDueno.Values[2] then
    begin
      MsgBox('Las claves no coinciden.', mbError, MB_OK);
      Result := False;
    end;
  end;
  if (CurPageID = PaginaCopia.ID) and (Trim(PaginaCopia.Values[0]) <> '') then
  begin
    if (Pos(':\', Trim(PaginaCopia.Values[0])) <> 2) and (Copy(Trim(PaginaCopia.Values[0]), 1, 2) <> '\\') then
    begin
      MsgBox('Escriba la carpeta completa, por ejemplo E:\Respaldos o C:\Users\Tienda\OneDrive\Respaldos.', mbError, MB_OK);
      Result := False;
    end
    else if Pos('"', PaginaCopia.Values[0]) > 0 then
    begin
      MsgBox('La carpeta no puede tener comillas.', mbError, MB_OK);
      Result := False;
    end;
  end;
end;

function PrepareToInstall(var NeedsRestart: Boolean): String;
var Codigo: Integer;
begin
  // Al actualizar: detener el programa y la base para poder reemplazar sus archivos.
  if FileExists(ExpandConstant('{app}\detener.ps1')) then
    Exec(ExpandConstant('{sys}\WindowsPowerShell\v1.0\powershell.exe'),
      '-NoProfile -ExecutionPolicy Bypass -File "' + ExpandConstant('{app}\detener.ps1') + '" -Carpeta "' + ExpandConstant('{app}') + '"',
      '', SW_HIDE, ewWaitUntilTerminated, Codigo);
  Result := '';
end;

procedure CurStepChanged(CurStep: TSetupStep);
var Lineas: TArrayOfString;
begin
  // El usuario y la clave pasan al script en un archivo temporal (no en la línea de comandos); el script lo borra.
  if (CurStep = ssInstall) and not YaInstalado() then
  begin
    SetArrayLength(Lineas, 2);
    Lineas[0] := Trim(PaginaDueno.Values[0]);
    Lineas[1] := PaginaDueno.Values[1];
    SaveStringsToUTF8File(ExpandConstant('{tmp}\dueno.txt'), Lineas, False);
  end;
end;

function ParamDueno(Param: String): String;
begin
  if FileExists(ExpandConstant('{tmp}\dueno.txt')) then
    Result := '-ArchivoDueno "' + ExpandConstant('{tmp}\dueno.txt') + '"'
  else
    Result := '';
end;

function ParamImpresion(Param: String): String;
begin
  if WizardIsTaskSelected('impresiondirecta') then Result := '-ImpresionDirecta' else Result := '';
end;

function ParamWifi(Param: String): String;
begin
  if WizardIsTaskSelected('accesowifi') then Result := '-AccesoWifi' else Result := '';
end;

function ParamCopia(Param: String): String;
var S: String;
begin
  // Sin barra al final: «"E:\Respaldos\"» confundiría a PowerShell (\" es una comilla escapada).
  S := RemoveBackslash(Trim(PaginaCopia.Values[0]));
  if S = '' then
    Result := ''
  else
  begin
    if Length(S) = 2 then S := S + '\RespaldosTienda'; // la raíz de una USB (E:) → una carpeta dentro
    Result := '-CarpetaCopia "' + S + '"';
  end;
end;
