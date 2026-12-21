# Prueba que el último respaldo se puede restaurar, SIN tocar la base de la tienda:
# lo carga en una base aparte (pos_prueba), cuenta productos, ventas y clientes, y la borra.
# Uso (PowerShell como administrador):  powershell -ExecutionPolicy Bypass -File C:\TiendaRenacer\probar-respaldo.ps1
# Hágalo una vez al mes; si algún día falla, los respaldos no sirven y hay que revisarlos ya.
param(
    [string]$Carpeta = 'C:\TiendaRenacer',
    [int]$PuertoBase = 5440,
    # Un respaldo en particular; si no se da, el más reciente de la carpeta respaldos.
    [string]$Archivo = ''
)

$ErrorActionPreference = 'Stop'
$pgBin = Join-Path $Carpeta 'pgsql\bin'
$clave = Join-Path $Carpeta 'config\clave-postgres-admin.txt'

try {
    if (-not $Archivo) {
        $ultimo = Get-ChildItem (Join-Path $Carpeta 'respaldos') -Filter 'pos-*.dump' | Sort-Object Name -Descending | Select-Object -First 1
        if (-not $ultimo) { throw 'No hay respaldos en la carpeta respaldos.' }
        $Archivo = $ultimo.FullName
    }
    Write-Host "Probando $Archivo"
    $env:PGPASSWORD = (Get-Content $clave | Select-Object -First 1)
    $base = @('-h', 'localhost', '-p', "$PuertoBase", '-U', 'postgres')

    & (Join-Path $pgBin 'psql.exe') @base -d postgres -v ON_ERROR_STOP=1 -qc 'DROP DATABASE IF EXISTS pos_prueba' | Out-Null
    & (Join-Path $pgBin 'psql.exe') @base -d postgres -v ON_ERROR_STOP=1 -qc 'CREATE DATABASE pos_prueba' | Out-Null
    & (Join-Path $pgBin 'pg_restore.exe') @base -d pos_prueba --no-owner --exit-on-error $Archivo
    if ($LASTEXITCODE -ne 0) { throw "pg_restore falló (código $LASTEXITCODE)" }

    $conteo = & (Join-Path $pgBin 'psql.exe') @base -d pos_prueba -tAc `
        "SELECT (SELECT count(*) FROM producto) || ' productos, ' || (SELECT count(*) FROM venta) || ' ventas, ' || (SELECT count(*) FROM cliente) || ' clientes'"
    if ($LASTEXITCODE -ne 0) { throw 'El respaldo se cargó pero no se pudo leer' }
    Write-Host ''
    Write-Host "El respaldo SIRVE: tiene $conteo." -ForegroundColor Green
} catch {
    Write-Host ''
    Write-Host "El respaldo NO se pudo restaurar: $($_.Exception.Message)" -ForegroundColor Red
    exit 1
} finally {
    $ErrorActionPreference = 'Continue' # los avisos de psql en stderr no deben cortar la limpieza
    if ($env:PGPASSWORD) {
        & (Join-Path $pgBin 'psql.exe') -h localhost -p $PuertoBase -U postgres -d postgres -qc 'DROP DATABASE IF EXISTS pos_prueba' 2>$null | Out-Null
    }
    Remove-Item Env:\PGPASSWORD -ErrorAction SilentlyContinue
}
