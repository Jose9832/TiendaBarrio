# Repara una instalación de Tienda RENACER que quedó sin permisos o sin arrancar.
# Devuelve los permisos a como eran antes (los que funcionaban), arranca la base y el programa
# (tarea "Tienda RENACER" con la cuenta SYSTEM) y deja un registro en instalador\cache\reparacion.
# No borra datos. Uso: powershell -ExecutionPolicy Bypass -File C:\GitHub\TiendaBarrio\instalador\reparar.ps1
param([string]$Carpeta = 'C:\TiendaRenacer')

# Se abre solo como administrador (sale el aviso de Windows: responda Sí).
$admin = ([Security.Principal.WindowsPrincipal][Security.Principal.WindowsIdentity]::GetCurrent()).IsInRole([Security.Principal.WindowsBuiltInRole]::Administrator)
if (-not $admin) {
    Start-Process powershell.exe -Verb RunAs -ArgumentList "-NoProfile -ExecutionPolicy Bypass -File `"$PSCommandPath`" -Carpeta `"$Carpeta`""
    exit
}

$ErrorActionPreference = 'Continue'
$salida = Join-Path $PSScriptRoot 'cache\reparacion'
New-Item -ItemType Directory -Force -Path $salida | Out-Null
Start-Transcript -Path (Join-Path $salida 'reparacion2.log') -Force | Out-Null
function Paso($t) { Write-Host ''; Write-Host "== $t" -ForegroundColor Cyan }
function Permisos([string[]]$argumentos) { & icacls @argumentos 2>&1 | Where-Object { $_ -match 'error|denegado|no v' } | ForEach-Object { Write-Host "   $_" } }

Paso 'Deteniendo lo que esté corriendo'
Stop-ScheduledTask -TaskName 'Tienda RENACER' -ErrorAction SilentlyContinue
Get-CimInstance Win32_Process -Filter "Name='java.exe'" | Where-Object { $_.ExecutablePath -like "$Carpeta\*" } |
    ForEach-Object { Stop-Process -Id $_.ProcessId -Force -ErrorAction SilentlyContinue }
Stop-Service TiendaRenacerDB -Force -ErrorAction SilentlyContinue

Paso 'Devolviendo los permisos (puede tardar un minuto)'
# 1) Administradores toman la propiedad de todo (takeown puede aunque el archivo no tenga permisos para nadie;
#    así después se le pueden cambiar). /D: la respuesta «sí» cambia con el idioma de Windows.
$si = if ((Get-Culture).TwoLetterISOLanguageName -eq 'es') { 'S' } else { 'Y' }
& takeown /F $Carpeta /R /A /D $si 2>&1 | Where-Object { $_ -match 'ERROR|error' } | Select-Object -First 5 | ForEach-Object { Write-Host "   $_" }
Permisos @($Carpeta, '/setowner', '*S-1-5-32-544', '/T', '/C', '/Q')
# 2) Todo vuelve a heredar los permisos de C:\, como quedó la primera instalación.
Permisos @($Carpeta, '/reset', '/T', '/C', '/Q')
# 3) La base (NetworkService) controla su carpeta de datos (igual que la primera instalación).
Permisos @((Join-Path $Carpeta 'datos'), '/grant', '*S-1-5-20:(OI)(CI)F', '/T', '/C', '/Q')
# 4) La configuración (tiene claves): solo administradores y el sistema. Se cambia la CARPETA y los
#    archivos la heredan (aplicar esto archivo por archivo con /T fue lo que los dejó sin acceso).
Permisos @((Join-Path $Carpeta 'config'), '/inheritance:r', '/grant:r', '*S-1-5-32-544:(OI)(CI)F', '*S-1-5-18:(OI)(CI)F', '/Q')
Permisos @((Join-Path $Carpeta 'config\*'), '/reset', '/T', '/C', '/Q')
# 5) La ventana de la tienda (perfil del navegador): la cajera escribe ahí.
Permisos @((Join-Path $Carpeta 'navegador'), '/grant', '*S-1-5-32-545:(OI)(CI)M', '/Q')

Write-Host 'Comprobando que se pueden leer los archivos:'
foreach ($f in @('datos\pg\postgresql.conf', 'datos\pg\global\pg_control', 'datos\pg\postmaster.opts', 'config\application.properties', 'logs\tienda.log')) {
    $ruta = Join-Path $Carpeta $f
    try { [IO.File]::OpenRead($ruta).Close(); Write-Host "   OK  $f" -ForegroundColor Green }
    catch { Write-Host "   NO  $f : $($_.Exception.Message)" -ForegroundColor Red }
}

# Si quedó un postmaster.pid de cuando la base se cayó, se aparta (la base crea uno nuevo al arrancar).
$archivoPid = Join-Path $Carpeta 'datos\pg\postmaster.pid'
if (Test-Path $archivoPid) { Move-Item $archivoPid "$archivoPid.viejo" -Force -ErrorAction Continue }

Paso 'Arrancando la base'
Start-Service TiendaRenacerDB -ErrorAction Continue
Start-Sleep -Seconds 3
$estado = (Get-Service TiendaRenacerDB).Status
Write-Host "Base: $estado"
if ($estado -ne 'Running') {
    Get-WinEvent -LogName Application -MaxEvents 50 -ErrorAction SilentlyContinue |
        Where-Object { $_.ProviderName -eq 'PostgreSQL' } | Select-Object -First 4 |
        ForEach-Object { Write-Host "   $($_.TimeCreated)  $($_.Message)" }
}

Paso 'Arrancando el programa'
$java = Join-Path $Carpeta 'jre\bin\java.exe'
$accion = New-ScheduledTaskAction -Execute $java -Argument "-Xmx512m -jar `"$Carpeta\app.jar`"" -WorkingDirectory $Carpeta
$disparador = New-ScheduledTaskTrigger -AtStartup
$disparador.Delay = 'PT20S'
$cuenta = New-ScheduledTaskPrincipal -UserId 'SYSTEM' -LogonType ServiceAccount -RunLevel Highest
$ajustes = New-ScheduledTaskSettingsSet -ExecutionTimeLimit ([TimeSpan]::Zero) -RestartCount 999 `
    -RestartInterval (New-TimeSpan -Minutes 1) -AllowStartIfOnBatteries -DontStopIfGoingOnBatteries -StartWhenAvailable
Register-ScheduledTask -TaskName 'Tienda RENACER' -Action $accion -Trigger $disparador -Principal $cuenta -Settings $ajustes -Force | Out-Null
Start-ScheduledTask -TaskName 'Tienda RENACER'

$puerto = (Get-Content (Join-Path $Carpeta 'config\application.properties') | Where-Object { $_ -match '^server\.port=' } |
    Select-Object -First 1) -replace 'server\.port=', ''
$puerto = "$puerto".Trim()
if (-not $puerto) { $puerto = '8080' }
Write-Host "Esperando al programa en el puerto $puerto (hasta 2 minutos)..."
$listo = $false
for ($i = 0; $i -lt 60; $i++) {
    try { Invoke-WebRequest -Uri "http://127.0.0.1:$puerto/api/salud" -UseBasicParsing -TimeoutSec 3 | Out-Null; $listo = $true; break }
    catch { Start-Sleep -Seconds 2 }
}
Copy-Item (Join-Path $Carpeta 'logs\*') $salida -Force -ErrorAction SilentlyContinue
Write-Host ''
if ($listo) { Write-Host 'LISTO: la tienda está funcionando. Abra el acceso directo.' -ForegroundColor Green }
else { Write-Host 'El programa todavía no responde. Avísele a Claude: el registro quedó en instalador\cache\reparacion.' -ForegroundColor Yellow }
Stop-Transcript | Out-Null
Read-Host 'Presione Enter para cerrar'
