# Arma TiendaRenacer-Instalador.exe en el PC del desarrollador. Desde la raíz del repo:
#   powershell -ExecutionPolicy Bypass -File instalador\empaquetar.ps1
# Necesita: Node, JDK 21 (para compilar), internet (la primera vez) e Inno Setup 6
#   (winget install JRSoftware.InnoSetup). Sin Inno Setup deja un .zip con lo mismo.
# Las descargas (Java y PostgreSQL) quedan en instalador\cache\ y no se repiten.

param(
    [string]$Version = '1.0.0',
    [string]$PostgresVersion = '17.12-3'
)

$ErrorActionPreference = 'Stop'
$ProgressPreference = 'SilentlyContinue'   # sin barra de progreso, Invoke-WebRequest baja mucho más rápido
[Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12

$raiz = Split-Path -Parent $PSScriptRoot
$front = Join-Path $raiz 'frontend'
$back = Join-Path $raiz 'backend'
$static = Join-Path $back 'src\main\resources\static'
$cache = Join-Path $PSScriptRoot 'cache'
$paquete = Join-Path $PSScriptRoot 'paquete'
$salida = Join-Path $PSScriptRoot 'salida'
New-Item -ItemType Directory -Force -Path $cache, $salida | Out-Null

function Sha256($archivo) { (Get-FileHash $archivo -Algorithm SHA256).Hash.ToLower() }
function Bajar($url, $destino, $sha) {
    if ((Test-Path $destino) -and (-not $sha -or (Sha256 $destino) -eq $sha)) { Write-Host "  (ya estaba) $([IO.Path]::GetFileName($destino))"; return }
    Write-Host "  bajando $url"
    Invoke-WebRequest -Uri $url -OutFile $destino -UseBasicParsing
    if ($sha -and (Sha256 $destino) -ne $sha) { Remove-Item $destino; throw "La descarga de $url no coincide con su checksum" }
}

# ------------------------------------------------------------------ 1. Página
Write-Host '1/5 Compilando la página (frontend)...' -ForegroundColor Cyan
Push-Location $front
try {
    # «/»: la página llama a /api en su misma dirección (el programa la sirve). No se deja vacío porque en
    # PowerShell una variable vacía se borra y Vite tomaría la URL de Render de un .env.local.
    $env:VITE_API_URL = '/'
    npm ci; if ($LASTEXITCODE -ne 0) { throw 'npm ci falló' }
    npm run build; if ($LASTEXITCODE -ne 0) { throw 'npm run build falló' }
} finally { Pop-Location }

# ------------------------------------------------------------------ 2. Programa (.jar con la página adentro)
Write-Host '2/5 Compilando el programa (backend) con la página adentro...' -ForegroundColor Cyan
if (Test-Path $static) { Remove-Item $static -Recurse -Force }
Copy-Item (Join-Path $front 'dist') $static -Recurse
Push-Location $back
try {
    .\mvnw.cmd -B -q clean package -DskipTests; if ($LASTEXITCODE -ne 0) { throw 'mvnw package falló' }
} finally { Pop-Location; Remove-Item $static -Recurse -Force -ErrorAction SilentlyContinue }
$jar = Get-ChildItem (Join-Path $back 'target') -Filter '*.jar' | Select-Object -First 1
if (-not $jar) { throw 'No se encontró el .jar en backend\target' }

# ------------------------------------------------------------------ 3. Java y PostgreSQL para Windows
Write-Host '3/5 Java 21 y PostgreSQL para Windows...' -ForegroundColor Cyan
# Si la consulta en internet falla (sin red, o el sitio responde 403), se usa lo que ya está en cache
# (se verificó con su checksum cuando se bajó).
function EnCache($patron, $mensaje) {
    $f = Get-ChildItem $cache -Filter $patron | Sort-Object LastWriteTime -Descending | Select-Object -First 1
    if (-not $f) { throw $mensaje }
    Write-Host "  (sin conexión con el sitio: uso el de cache) $($f.Name)" -ForegroundColor Yellow
    return $f.FullName
}
try {
    $jre = (Invoke-RestMethod 'https://api.adoptium.net/v3/assets/latest/21/hotspot?os=windows&architecture=x64&image_type=jre&vendor=eclipse')[0].binary.package
    $jreZip = Join-Path $cache $jre.name
    Bajar $jre.link $jreZip $jre.checksum.ToLower()
} catch {
    $jreZip = EnCache 'OpenJDK21U-jre_x64_windows_*.zip' "No se pudo bajar Java 21 y no hay uno en cache: $($_.Exception.Message)"
}

$pgNombre = "postgresql-$PostgresVersion-windows-x64-binaries.zip"
$pgUrl = "https://get.enterprisedb.com/postgresql/$pgNombre"
$pgZip = Join-Path $cache $pgNombre
try {
    $r = Invoke-WebRequest "$pgUrl.sha256" -UseBasicParsing
    $txt = if ($r.Content -is [byte[]]) { [Text.Encoding]::ASCII.GetString($r.Content) } else { [string]$r.Content }
    $pgSha = ($txt.Trim() -split '\s+')[0].ToLower()
    Bajar $pgUrl $pgZip $pgSha
} catch {
    if (Test-Path $pgZip) { Write-Host "  (sin conexión con el sitio: uso el de cache) $pgNombre" -ForegroundColor Yellow }
    else { $pgZip = EnCache 'postgresql-*-windows-x64-binaries.zip' "No se pudo bajar PostgreSQL y no hay uno en cache: $($_.Exception.Message)" }
}

# ------------------------------------------------------------------ 4. Carpeta del paquete
Write-Host '4/5 Armando el paquete...' -ForegroundColor Cyan
if (Test-Path $paquete) { Remove-Item $paquete -Recurse -Force }
New-Item -ItemType Directory -Path $paquete | Out-Null
Copy-Item $jar.FullName (Join-Path $paquete 'app.jar')
Copy-Item (Join-Path $PSScriptRoot 'plantilla\*') $paquete

$tmp = Join-Path $cache 'extraer'
if (Test-Path $tmp) { Remove-Item $tmp -Recurse -Force }
Expand-Archive $jreZip $tmp
Move-Item (Get-ChildItem $tmp -Directory | Select-Object -First 1).FullName (Join-Path $paquete 'jre')
Remove-Item $tmp -Recurse -Force
Expand-Archive $pgZip $tmp
$pgsql = Join-Path $paquete 'pgsql'
Move-Item (Join-Path $tmp 'pgsql') $pgsql
Remove-Item $tmp -Recurse -Force
# Solo el motor y sus herramientas: fuera pgAdmin, StackBuilder, documentación y archivos de compilación.
foreach ($sobra in @('pgAdmin 4', 'StackBuilder', 'doc', 'include', 'symbols')) {
    Remove-Item (Join-Path $pgsql $sobra) -Recurse -Force -ErrorAction SilentlyContinue
}

# Ícono .ico a partir del logo (Windows no usa .png en accesos directos ni instaladores).
Add-Type -AssemblyName System.Drawing
$png = [System.Drawing.Image]::FromFile((Join-Path $front 'public\favicon.png'))
$bmp = New-Object System.Drawing.Bitmap $png, 256, 256
$ico = [System.Drawing.Icon]::FromHandle($bmp.GetHicon())
$fs = [IO.File]::Create((Join-Path $paquete 'icono.ico')); $ico.Save($fs); $fs.Close()
$png.Dispose(); $bmp.Dispose()

# ------------------------------------------------------------------ 5. Instalador .exe
Write-Host '5/5 Creando el instalador...' -ForegroundColor Cyan
$iscc = @("${env:ProgramFiles(x86)}\Inno Setup 6\ISCC.exe", "$env:ProgramFiles\Inno Setup 6\ISCC.exe",
          "$env:LOCALAPPDATA\Programs\Inno Setup 6\ISCC.exe") | Where-Object { Test-Path $_ } | Select-Object -First 1
if ($iscc) {
    & $iscc "/DAppVersion=$Version" (Join-Path $PSScriptRoot 'TiendaRenacer.iss')
    if ($LASTEXITCODE -ne 0) { throw 'Inno Setup no pudo crear el instalador' }
    $exe = Join-Path $salida 'TiendaRenacer-Instalador.exe'
    Write-Host ''
    Write-Host "Listo: $exe ($([math]::Round((Get-Item $exe).Length / 1MB)) MB)" -ForegroundColor Green
} else {
    $zip = Join-Path $salida 'TiendaRenacer.zip'
    if (Test-Path $zip) { Remove-Item $zip }
    Compress-Archive -Path "$paquete\*" -DestinationPath $zip
    Write-Host ''
    Write-Host 'No encontré Inno Setup 6: dejé un .zip (instálelo con «winget install JRSoftware.InnoSetup» para tener el .exe).' -ForegroundColor Yellow
    Write-Host "Zip: $zip  ->  en el PC: descomprimir en C:\TiendaRenacer y correr instalar.ps1 como administrador."
}
