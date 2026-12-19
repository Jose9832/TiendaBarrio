# Quita el arranque automático, el servicio de la base, el permiso del firewall y el acceso directo.
# NO borra los datos: C:\TiendaRenacer\datos (la base), config y respaldos quedan para reinstalar.
param([string]$Carpeta = 'C:\TiendaRenacer')

$ErrorActionPreference = 'SilentlyContinue'
& (Join-Path $PSScriptRoot 'detener.ps1') -Carpeta $Carpeta
Unregister-ScheduledTask -TaskName 'Tienda RENACER' -Confirm:$false
& (Join-Path $Carpeta 'pgsql\bin\pg_ctl.exe') unregister -N TiendaRenacerDB
Remove-NetFirewallRule -DisplayName 'Tienda RENACER'
Remove-Item (Join-Path ([Environment]::GetFolderPath('CommonDesktopDirectory')) 'Tienda RENACER.lnk')
