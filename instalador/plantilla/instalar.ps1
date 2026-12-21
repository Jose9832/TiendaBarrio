# Configura Tienda RENACER en este PC. Lo corre el instalador (TiendaRenacer-Instalador.exe) al final;
# no hace falta abrirlo a mano. Todo va en la carpeta de instalación y no necesita internet:
#   jre\    Java 21            pgsql\   PostgreSQL 17 (solo para esta tienda, puerto 5440)
#   app.jar programa + página   datos\   la base de datos      config\  claves (solo administradores)
#   respaldos\ copia diaria     logs\    registro del programa navegador\ perfil de la ventana de la tienda
# Si ya estaba instalado, solo actualiza: conserva configuración, base de datos y respaldos.

param(
    [string]$Carpeta = 'C:\TiendaRenacer',
    [int]$PuertoBase = 5440,
    # Archivo temporal con dos líneas: usuario y clave del dueño (lo escribe el instalador y se borra aquí).
    [string]$ArchivoDueno = '',
    # Abre la tienda con impresión directa: el recibo sale en la impresora predeterminada sin preguntar.
    [switch]$ImpresionDirecta,
    # Deja entrar desde celulares en el mismo WiFi. Sin esto el programa solo escucha en este PC (más seguro:
    # por el WiFi la información viaja sin cifrar).
    [switch]$AccesoWifi,
    # Segunda carpeta para los respaldos, fuera de este disco (USB, OneDrive, Google Drive). Vacío = sin copia.
    [string]$CarpetaCopia = ''
)

$ErrorActionPreference = 'Stop'
$tarea = 'Tienda RENACER'
$servicio = 'TiendaRenacerDB'
$java = Join-Path $Carpeta 'jre\bin\java.exe'
$pgBin = Join-Path $Carpeta 'pgsql\bin'
$datos = Join-Path $Carpeta 'datos\pg'
$configDir = Join-Path $Carpeta 'config'
$configArchivo = Join-Path $configDir 'application.properties'
$log = Join-Path $Carpeta 'logs\instalacion.log'

New-Item -ItemType Directory -Force -Path (Join-Path $Carpeta 'logs') | Out-Null
Start-Transcript -Path $log -Append | Out-Null

function Paso($texto) { Write-Host ''; Write-Host "== $texto" -ForegroundColor Cyan }
function Clave([int]$largo = 24) {
    $letras = 'ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789'
    $rng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
    $bytes = New-Object byte[] $largo
    $rng.GetBytes($bytes)
    -join ($bytes | ForEach-Object { $letras[$_ % $letras.Length] })
}
function Ejecutar($exe, [string[]]$argumentos) {
    # Los programas de PostgreSQL escriben avisos en stderr: en PowerShell 5.1 eso no debe cortar el script.
    $ErrorActionPreference = 'Continue'
    $salida = & $exe @argumentos 2>&1 | Out-String
    if ($LASTEXITCODE -ne 0) { throw "$([IO.Path]::GetFileName($exe)) falló: $salida" }
    return $salida.Trim()
}
function Psql($sql) {
    Ejecutar (Join-Path $pgBin 'psql.exe') @('-h', 'localhost', '-p', "$PuertoBase", '-U', 'postgres', '-d', 'postgres',
        '-v', 'ON_ERROR_STOP=1', '-tAc', $sql)
}
# Cambia (o quita, con $valor = $null) una línea clave=valor de config\application.properties.
function Fijar-Propiedad([string]$clave, $valor) {
    $lineas = @(Get-Content $configArchivo | Where-Object { $_ -notmatch ('^' + [regex]::Escape($clave) + '=') })
    if ($null -ne $valor) { $lineas += "$clave=$valor" }
    Set-Content -Path $configArchivo -Value $lineas -Encoding UTF8
}
function Puerto-Libre([int]$desde) {
    for ($p = $desde; $p -lt $desde + 20; $p++) {
        if (-not (Get-NetTCPConnection -LocalPort $p -State Listen -ErrorAction SilentlyContinue)) { return $p }
    }
    throw "No hay un puerto libre entre $desde y $($desde + 19)"
}

try {
    Write-Host 'Configurando Tienda RENACER' -ForegroundColor Green
    foreach ($f in @($java, (Join-Path $pgBin 'initdb.exe'), (Join-Path $Carpeta 'app.jar'))) {
        if (-not (Test-Path $f)) { throw "Falta $f. Vuelva a correr el instalador." }
    }
    $actualizacion = Test-Path $configArchivo
    if ($actualizacion) { Write-Host 'Ya estaba instalado: se actualiza el programa y se conservan los datos.' }

    # ------------------------------------------------------------ Base de datos (PostgreSQL propio)
    Paso 'Base de datos'
    if (-not (Test-Path (Join-Path $datos 'PG_VERSION'))) {
        $claveAdmin = Clave
        $pw = Join-Path $env:TEMP "tr-$([guid]::NewGuid()).txt"
        Set-Content -Path $pw -Value $claveAdmin -Encoding ASCII
        New-Item -ItemType Directory -Force -Path $datos | Out-Null
        try {
            # Orden alfabético en español (ICU); si este PostgreSQL no lo trae, orden simple.
            try {
                Ejecutar (Join-Path $pgBin 'initdb.exe') @('-D', $datos, '-U', 'postgres', '-A', 'scram-sha-256',
                    "--pwfile=$pw", '-E', 'UTF8', '--locale=C', '--locale-provider=icu', '--icu-locale=es-CO') | Out-Null
            } catch {
                Remove-Item $datos -Recurse -Force -ErrorAction SilentlyContinue
                New-Item -ItemType Directory -Force -Path $datos | Out-Null
                Ejecutar (Join-Path $pgBin 'initdb.exe') @('-D', $datos, '-U', 'postgres', '-A', 'scram-sha-256',
                    "--pwfile=$pw", '-E', 'UTF8', '--locale=C') | Out-Null
            }
        } finally { Remove-Item $pw -Force -ErrorAction SilentlyContinue }
        # Solo escucha en este PC, en su propio puerto (no choca con otro PostgreSQL instalado).
        Add-Content -Path (Join-Path $datos 'postgresql.conf') -Encoding ASCII -Value @(
            '', '# Tienda RENACER', "port = $PuertoBase", "listen_addresses = 'localhost'")
        New-Item -ItemType Directory -Force -Path $configDir | Out-Null
        Set-Content -Path (Join-Path $configDir 'clave-postgres-admin.txt') -Value $claveAdmin -Encoding ASCII
        $env:PGPASSWORD = $claveAdmin
        Write-Host "Base creada en $datos (puerto $PuertoBase)."
    } else {
        $env:PGPASSWORD = (Get-Content (Join-Path $configDir 'clave-postgres-admin.txt') -ErrorAction SilentlyContinue | Select-Object -First 1)
        Write-Host 'La base ya existía: se conservan sus datos.'
    }

    # Servicio de Windows: la base arranca sola con el PC, con la cuenta limitada NetworkService.
    & icacls $datos /grant '*S-1-5-20:(OI)(CI)F' /T /Q | Out-Null
    if (-not (Get-Service -Name $servicio -ErrorAction SilentlyContinue)) {
        Ejecutar (Join-Path $pgBin 'pg_ctl.exe') @('register', '-N', $servicio, '-U', 'NT AUTHORITY\NetworkService',
            '-D', $datos, '-S', 'auto', '-w') | Out-Null
    }
    Start-Service -Name $servicio
    $listo = $false
    for ($i = 0; $i -lt 30; $i++) {
        & (Join-Path $pgBin 'pg_isready.exe') -h localhost -p $PuertoBase | Out-Null
        if ($LASTEXITCODE -eq 0) { $listo = $true; break }
        Start-Sleep -Seconds 2
    }
    if (-not $listo) { throw "La base no arrancó. Revise $datos\log" }

    # ------------------------------------------------------------ Usuario de la tienda y configuración
    if (-not $actualizacion) {
        $claveBd = Clave
        if ((Psql "SELECT 1 FROM pg_roles WHERE rolname='tienda'") -eq '1') {
            Psql "ALTER ROLE tienda WITH LOGIN PASSWORD '$claveBd'" | Out-Null
        } else {
            Psql "CREATE ROLE tienda WITH LOGIN PASSWORD '$claveBd'" | Out-Null
        }
        if ((Psql "SELECT 1 FROM pg_database WHERE datname='pos'") -ne '1') { Psql 'CREATE DATABASE pos OWNER tienda' | Out-Null }

        Paso 'Dueño de la tienda'
        $usuario = $null; $claveDueno = $null
        if ($ArchivoDueno -and (Test-Path $ArchivoDueno)) {
            $l = Get-Content $ArchivoDueno -Encoding UTF8
            Remove-Item $ArchivoDueno -Force
            $usuario = "$($l[0])".Trim(); $claveDueno = "$($l[1])"
        }
        while ($usuario -notmatch '^[A-Za-z0-9._-]{3,}$') { $usuario = (Read-Host 'Usuario del dueño (sin espacios, p. ej. luis)').Trim() }
        while (-not $claveDueno -or $claveDueno.Length -lt 8) {
            $s = Read-Host 'Clave del dueño (mínimo 8 caracteres)' -AsSecureString
            $claveDueno = [Runtime.InteropServices.Marshal]::PtrToStringAuto([Runtime.InteropServices.Marshal]::SecureStringToBSTR($s))
        }

        $puertoApp = Puerto-Libre 8080
        $carpetaW = $Carpeta.Replace('\', '/')
        New-Item -ItemType Directory -Force -Path $configDir, (Join-Path $Carpeta 'respaldos') | Out-Null
        # En .properties la barra invertida es especial: se duplica.
        Set-Content -Path $configArchivo -Encoding UTF8 -Value @"
# Configuracion de Tienda RENACER en este PC (la escribio el instalador).
server.port=$puertoApp
spring.datasource.url=jdbc:postgresql://localhost:$PuertoBase/pos
spring.datasource.username=tienda
spring.datasource.password=$claveBd
pos.jwt.secret=$(Clave 48)
pos.dueno.usuario=$usuario
pos.dueno.password=$($claveDueno.Replace('\', '\\'))
pos.respaldo.pg-dump=$carpetaW/pgsql/bin/pg_dump.exe
# Para tener copia fuera del PC, cambie esto por una carpeta de OneDrive o Google Drive (con /).
pos.respaldo.directorio=$carpetaW/respaldos
logging.file.name=$carpetaW/logs/tienda.log
"@
        # Solo administradores y el sistema leen la configuración (tiene claves).
        & icacls $configDir /inheritance:r /grant:r '*S-1-5-32-544:(OI)(CI)F' '*S-1-5-18:(OI)(CI)F' | Out-Null
    }
    $puertoApp = ((Get-Content $configArchivo | Where-Object { $_ -match '^server\.port=' }) -replace 'server\.port=', '').Trim()
    $url = "http://localhost:$puertoApp"

    # Sin la opción de WiFi el programa solo atiende a este PC (127.0.0.1). Se aplica también al actualizar.
    if ($AccesoWifi) { Fijar-Propiedad 'server.address' $null } else { Fijar-Propiedad 'server.address' '127.0.0.1' }
    if ($CarpetaCopia.Trim()) {
        $copia = $CarpetaCopia.Trim().TrimEnd('\')
        New-Item -ItemType Directory -Force -Path $copia | Out-Null
        Fijar-Propiedad 'pos.respaldo.copia-directorio' $copia.Replace('\', '/')
        & icacls $copia /grant '*S-1-5-19:(OI)(CI)M' /Q | Out-Null
        Write-Host "Los respaldos también se copiarán en $copia"
    }

    # ------------------------------------------------------------ Permisos de las carpetas
    # El programa corre con la cuenta limitada LocalService (no SYSTEM): si alguien lo comprometiera, no tendría el PC.
    # La cajera (usuario normal) puede usar el programa pero no cambiarlo ni leer la base, la configuración o los respaldos.
    Paso 'Permisos'
    $admins = '*S-1-5-32-544'; $sistema = '*S-1-5-18'; $usuarios = '*S-1-5-32-545'; $servicioLocal = '*S-1-5-19'; $servicioRed = '*S-1-5-20'
    # Los permisos se ponen SOLO en cada carpeta y lo de adentro los hereda (/reset). Ponerlos archivo por
    # archivo (/T junto con /inheritance:r) dejó archivos sin permisos para nadie y la base no arrancaba.
    function Permisos-Carpeta([string]$ruta, [string[]]$quienes) {
        $ErrorActionPreference = 'Continue' # los avisos de icacls en stderr no deben cortar la instalación
        New-Item -ItemType Directory -Force -Path $ruta | Out-Null
        $salida = & icacls $ruta /inheritance:r /grant:r @quienes 2>&1 | Out-String
        if ($LASTEXITCODE -ne 0) { Write-Host "Aviso: no se pudieron fijar los permisos de ${ruta}: $salida" -ForegroundColor Yellow; return }
        if (Get-ChildItem $ruta -Force -ErrorAction SilentlyContinue | Select-Object -First 1) {
            & icacls (Join-Path $ruta '*') /reset /T /C /Q 2>&1 | Out-Null
        }
    }
    Permisos-Carpeta $Carpeta @("${admins}:(OI)(CI)F", "${sistema}:(OI)(CI)F", "${usuarios}:(OI)(CI)RX", "${servicioLocal}:(OI)(CI)RX")
    Permisos-Carpeta $configDir @("${admins}:(OI)(CI)F", "${sistema}:(OI)(CI)F", "${servicioLocal}:(OI)(CI)R")
    Permisos-Carpeta (Join-Path $Carpeta 'datos') @("${admins}:(OI)(CI)F", "${sistema}:(OI)(CI)F", "${servicioRed}:(OI)(CI)F")
    Permisos-Carpeta (Join-Path $Carpeta 'logs') @("${admins}:(OI)(CI)F", "${sistema}:(OI)(CI)F", "${servicioLocal}:(OI)(CI)M")
    Permisos-Carpeta (Join-Path $Carpeta 'respaldos') @("${admins}:(OI)(CI)F", "${sistema}:(OI)(CI)F", "${servicioLocal}:(OI)(CI)M")
    Permisos-Carpeta (Join-Path $Carpeta 'navegador') @("${admins}:(OI)(CI)F", "${sistema}:(OI)(CI)F", "${usuarios}:(OI)(CI)M")
    # Comprobación: si la base o el programa no pueden leer sus archivos, mejor saberlo aquí.
    foreach ($f in @('datos\pg\postgresql.conf', 'config\application.properties')) {
        try { [IO.File]::OpenRead((Join-Path $Carpeta $f)).Close() } catch { throw "Quedó sin permiso de lectura: $f" }
    }

    # ------------------------------------------------------------ Arranque automático del programa
    Paso 'Arranque automático con Windows'
    $accion = New-ScheduledTaskAction -Execute $java -Argument "-Xmx512m -jar `"$Carpeta\app.jar`"" -WorkingDirectory $Carpeta
    $disparador = New-ScheduledTaskTrigger -AtStartup
    $disparador.Delay = 'PT20S'   # da tiempo a que arranque la base
    $ajustes = New-ScheduledTaskSettingsSet -ExecutionTimeLimit ([TimeSpan]::Zero) -RestartCount 999 `
        -RestartInterval (New-TimeSpan -Minutes 1) -AllowStartIfOnBatteries -DontStopIfGoingOnBatteries -StartWhenAvailable
    # Con la cuenta limitada LocalService; si así no arranca, más abajo se vuelve a SYSTEM.
    function Registrar-Tarea([string]$usuario, [string]$nivel) {
        Stop-ScheduledTask -TaskName $tarea -ErrorAction SilentlyContinue
        $cuenta = New-ScheduledTaskPrincipal -UserId $usuario -LogonType ServiceAccount -RunLevel $nivel
        Register-ScheduledTask -TaskName $tarea -Action $accion -Trigger $disparador -Principal $cuenta -Settings $ajustes -Force | Out-Null
        Start-ScheduledTask -TaskName $tarea
    }
    Registrar-Tarea 'NT AUTHORITY\LOCALSERVICE' 'Limited'

    # ------------------------------------------------------------ Firewall: celulares en el WiFi de la tienda
    Paso 'Permiso en el firewall'
    Get-NetFirewallRule -DisplayName $tarea -ErrorAction SilentlyContinue | Remove-NetFirewallRule
    if ($AccesoWifi) {
        New-NetFirewallRule -DisplayName $tarea -Direction Inbound -Protocol TCP -LocalPort $puertoApp `
            -Action Allow -Profile Private, Domain | Out-Null
    } else {
        Write-Host 'Solo este PC puede abrir la tienda (no se abre el puerto en el WiFi).'
    }

    # ------------------------------------------------------------ Acceso directo (ventana propia, como un programa)
    Paso 'Acceso directo en el escritorio'
    $perfil = Join-Path $Carpeta 'navegador'
    New-Item -ItemType Directory -Force -Path $perfil | Out-Null
    & icacls $perfil /grant '*S-1-5-32-545:(OI)(CI)M' /Q | Out-Null   # la cajera (usuario normal) escribe ahí
    $edge = @("${env:ProgramFiles(x86)}\Microsoft\Edge\Application\msedge.exe", "$env:ProgramFiles\Microsoft\Edge\Application\msedge.exe") |
        Where-Object { Test-Path $_ } | Select-Object -First 1
    $argsEdge = "--app=$url --user-data-dir=`"$perfil`" --no-first-run --no-default-browser-check"
    if ($ImpresionDirecta) { $argsEdge += ' --kiosk-printing' }
    $lnk = (New-Object -ComObject WScript.Shell).CreateShortcut((Join-Path ([Environment]::GetFolderPath('CommonDesktopDirectory')) 'Tienda RENACER.lnk'))
    if ($edge) { $lnk.TargetPath = $edge; $lnk.Arguments = $argsEdge } else { $lnk.TargetPath = $url }
    $icono = Join-Path $Carpeta 'icono.ico'
    if (Test-Path $icono) { $lnk.IconLocation = $icono }
    $lnk.Save()

    # ------------------------------------------------------------ Comprobación
    Paso 'Esperando a que el programa arranque (puede tardar un minuto)'
    function Responde([int]$intentos) {
        for ($i = 0; $i -lt $intentos; $i++) {
            try { Invoke-WebRequest -Uri "http://127.0.0.1:$puertoApp/api/salud" -UseBasicParsing -TimeoutSec 3 | Out-Null; return $true }
            catch { Start-Sleep -Seconds 2 }
        }
        return $false
    }
    $listo = Responde 60
    if (-not $listo) {
        # Seguro: con la cuenta limitada no arrancó; la tienda no se puede quedar sin funcionar.
        Write-Host 'Con la cuenta limitada no arrancó: se usa la cuenta del sistema (SYSTEM).' -ForegroundColor Yellow
        Get-CimInstance Win32_Process -Filter "Name='java.exe'" | Where-Object { $_.ExecutablePath -like "$Carpeta\*" } |
            ForEach-Object { Stop-Process -Id $_.ProcessId -Force -ErrorAction SilentlyContinue }
        Registrar-Tarea 'SYSTEM' 'Highest'
        $listo = Responde 60
    }
    Write-Host ''
    if ($listo) {
        Write-Host 'Tienda RENACER quedó instalada y funcionando.' -ForegroundColor Green
        Write-Host "En este PC: acceso directo «Tienda RENACER» en el escritorio ($url)"
        if ($AccesoWifi) {
            Get-NetIPAddress -AddressFamily IPv4 -ErrorAction SilentlyContinue |
                Where-Object { $_.IPAddress -notlike '127.*' -and $_.IPAddress -notlike '169.254.*' } |
                ForEach-Object { Write-Host "Desde un celular en el mismo WiFi: http://$($_.IPAddress):$puertoApp" }
            Write-Host ''
            Read-Host 'Anote la dirección para los celulares y presione Enter para terminar'
        } else {
            Write-Host ''
            Read-Host 'Presione Enter para terminar'
        }
    } else {
        Write-Host "El programa no respondió todavía. Espere un minuto y abra el acceso directo; si sigue sin abrir, revise $Carpeta\logs\tienda.log" -ForegroundColor Yellow
        Read-Host 'Presione Enter para cerrar'
        exit 2
    }
} catch {
    Write-Host ''
    Write-Host "No se pudo terminar la instalación: $($_.Exception.Message)" -ForegroundColor Red
    Write-Host "Detalle en $log"
    Read-Host 'Presione Enter para cerrar'
    exit 1
} finally {
    Remove-Item Env:\PGPASSWORD -ErrorAction SilentlyContinue
    Stop-Transcript | Out-Null
}
