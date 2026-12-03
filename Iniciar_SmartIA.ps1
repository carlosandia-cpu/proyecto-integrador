$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot
function LeerClave([string]$mensaje) {
    $segura = Read-Host $mensaje -AsSecureString
    return [System.Net.NetworkCredential]::new('', $segura).Password
}
# El frontend incluido se reconstruye antes de iniciar para evitar servir un dist anterior.
Push-Location (Join-Path $PSScriptRoot 'frontend/usuario-web')
try {
    if (-not (Get-Command npm.cmd -ErrorAction SilentlyContinue)) { throw 'Instala Node.js con npm para compilar el frontend.' }
    if (-not (Test-Path 'node_modules')) {
        & npm.cmd ci --no-audit --no-fund
        if ($LASTEXITCODE -ne 0) { throw 'No se pudieron instalar las dependencias del frontend.' }
    }
    & npm.cmd run build
    if ($LASTEXITCODE -ne 0) { throw 'No se pudo compilar el frontend actualizado.' }
} finally { Pop-Location }
$env:DB_HOST = '127.0.0.1'
if (-not $env:DB_PORT) { $env:DB_PORT = '3306' }
if (-not $env:DB_USER) {
    $env:DB_USER = Read-Host 'Usuario MariaDB (Enter para root)'
    if (-not $env:DB_USER) { $env:DB_USER = 'root' }
}
if (-not (Test-Path Env:DB_PASSWORD)) { $env:DB_PASSWORD = LeerClave 'Clave MariaDB (Enter si XAMPP no tiene clave)' }
$env:DB_NAME = 'smartia_expo'
$env:SPRING_DATASOURCE_URL = "jdbc:mariadb://127.0.0.1:$($env:DB_PORT)/smartia_expo"
$java = (Get-Command java -ErrorAction Stop).Source
$version = & $java --version | Out-String
if ($version -notmatch '(?:openjdk|java) (\d+)' -or [int]$Matches[1] -lt 21) { throw 'Instala Java 21 y comprueba java -version.' }
$python = Join-Path $PSScriptRoot '.venv\Scripts\python.exe'
if (-not (Test-Path $python)) {
    if (Get-Command py -ErrorAction SilentlyContinue) { & py -3 -m venv .venv }
    else { & python -m venv .venv }
    if ($LASTEXITCODE -ne 0) { throw 'Se necesita Python 3.10 o superior.' }
}
& $python -m pip install --disable-pip-version-check -r 'backend/administracion-django/requirements.txt'
if ($LASTEXITCODE -ne 0) { throw 'No se pudieron instalar los paquetes de Django.' }
& $python scripts/preparar_demo.py
if ($LASTEXITCODE -ne 0) { throw 'Revisa la conexión a MariaDB y el mensaje de instalación.' }
$env:SMARTIA_BOOTSTRAP_ADMIN_ENABLED='true'
$env:SMARTIA_ADMIN_EMAIL=Read-Host 'Correo ADMIN (si ya existe una cuenta, presiona Enter)'
if ($env:SMARTIA_ADMIN_EMAIL) {
    $env:SMARTIA_ADMIN_PASSWORD=LeerClave 'Contraseña del nuevo ADMIN (12 a 72 caracteres)'
} else { $env:SMARTIA_BOOTSTRAP_ADMIN_ENABLED='false' }
if (-not $env:GEMINI_API_KEY) { $env:GEMINI_API_KEY=LeerClave 'Clave privada Gemini para Kairos (Enter para iniciar sin IA)' }
Write-Host 'Compilando backend Spring Boot...'
Push-Location (Join-Path $PSScriptRoot 'backend/usuario-springboot')
try {
    & .\mvnw.cmd clean package -DskipTests
    if ($LASTEXITCODE -ne 0) {
        throw 'No se pudo compilar Spring Boot.'
    }

    $jars = @(Get-ChildItem .\target -Filter '*.jar' -File |
        Where-Object { $_.Name -notmatch 'sources|javadoc|plain' })

    if ($jars.Count -ne 1) {
        throw 'No se encontro un unico JAR ejecutable.'
    }

    $jar = $jars[0].FullName
} finally {
    Pop-Location
}
Write-Host 'Abriendo Spring Boot en 8081. Deja esta ventana abierta.'
$spring=Start-Process $java -ArgumentList @('-jar',('"' + $jar + '"')) -PassThru -NoNewWindow
try {
    $listo=$false
    for ($i=0; $i -lt 75; $i++) {
        if ($spring.HasExited) { throw 'Spring Boot se cerró. Revisa su mensaje arriba.' }
        try { $null=Invoke-RestMethod 'http://127.0.0.1:8081/api/areas' -TimeoutSec 2; $listo=$true; break }
        catch { Start-Sleep -Seconds 1 }
    }
    if (-not $listo) { throw 'Spring Boot no respondió en el puerto 8081.' }
    Write-Host 'SmartIA web: http://127.0.0.1:8000  |  Emulador Android: http://10.0.2.2:8000'
    & $python backend/administracion-django/manage.py runserver 127.0.0.1:8000 --noreload
} finally {
    if (-not $spring.HasExited) { Stop-Process -Id $spring.Id }
    Remove-Item Env:SMARTIA_ADMIN_PASSWORD,Env:GEMINI_API_KEY,Env:DB_PASSWORD -ErrorAction SilentlyContinue
}


