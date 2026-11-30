# Respaldo de la base de SobreMesa con pg_dump (control de R05, G06).
# Uso: powershell -ExecutionPolicy Bypass -File scripts\respaldo.ps1 [-Base sobremesa] [-Carpeta respaldos]
# Con PostgreSQL en el contenedor sobremesa-db (docker-compose.yml). Si PostgreSQL está instalado en Windows,
# usar -Local para llamar a pg_dump directamente (requiere la variable SOBREMESA_DB_PASSWORD).
param(
  [string]$Base = "sobremesa",
  [string]$Carpeta = "respaldos",
  [switch]$Local
)
$ErrorActionPreference = "Stop"
New-Item -ItemType Directory -Force $Carpeta | Out-Null
$archivo = Join-Path $Carpeta ("{0}_{1}.dump" -f $Base, (Get-Date -Format "yyyyMMdd_HHmmss"))
if ($Local) {
  $env:PGPASSWORD = $env:SOBREMESA_DB_PASSWORD
  pg_dump -h localhost -U sobremesa -d $Base -Fc -f $archivo
} else {
  docker exec sobremesa-db pg_dump -U sobremesa -d $Base -Fc -f /tmp/respaldo.dump
  docker cp sobremesa-db:/tmp/respaldo.dump $archivo
  docker exec sobremesa-db rm /tmp/respaldo.dump
}
$tam = (Get-Item $archivo).Length
Write-Host "Respaldo creado: $archivo ($tam bytes)"
