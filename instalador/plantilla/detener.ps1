# Detiene Tienda RENACER (programa y base de datos) para actualizar o desinstalar.
param([string]$Carpeta = 'C:\TiendaRenacer')

$ErrorActionPreference = 'SilentlyContinue'
Stop-ScheduledTask -TaskName 'Tienda RENACER'
Get-CimInstance Win32_Process -Filter "Name='java.exe'" |
    Where-Object { $_.ExecutablePath -like "$Carpeta\*" } |
    ForEach-Object { Stop-Process -Id $_.ProcessId -Force }
Stop-Service -Name 'TiendaRenacerDB' -Force
Start-Sleep -Seconds 2
