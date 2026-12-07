# Carga datos de demostración o de carga (plan §4.9).
# Uso: powershell -ExecutionPolicy Bypass -File scripts\cargar-datos.ps1 demo
#      powershell -ExecutionPolicy Bypass -File scripts\cargar-datos.ps1 perf
# demo: usuarios cajero/mozo/mozo2, 10 mesas y 20 platos en la base sobremesa (la aplicación debe haber
#       arrancado una vez para que Flyway cree el esquema).
# perf: 60 mesas con cuenta en división en la base sobremesa_perf (pruebas JMeter de G08).
param([Parameter(Mandatory = $true)][ValidateSet("demo", "perf")][string]$Conjunto)
$ErrorActionPreference = "Stop"
$raiz = Split-Path -Parent $PSScriptRoot
if ($Conjunto -eq "demo") {
  $sql = Join-Path $raiz "app\db\datos\demo.sql"; $base = "sobremesa"
} else {
  $sql = Join-Path $raiz "pruebas\jmeter\perf.sql"; $base = "sobremesa_perf"
}
# DEF-03: el archivo se copia al contenedor y psql lo lee directamente. Pasarlo por tuberia desde
# Windows PowerShell 5.1 lo convierte a la pagina de codigos ANSI y danaba las tildes.
docker cp $sql sobremesa-db:/tmp/datos.sql
if ($LASTEXITCODE -ne 0) { throw "No se pudo copiar $sql al contenedor sobremesa-db" }
docker exec sobremesa-db psql -q -v ON_ERROR_STOP=1 -U sobremesa -d $base -f /tmp/datos.sql
if ($LASTEXITCODE -ne 0) { throw "psql termino con error al cargar $Conjunto" }
Write-Host "Datos '$Conjunto' cargados en $base"
