# Restaura un respaldo de SobreMesa creado con respaldo.ps1 (control de R05, G06).
# Uso: powershell -ExecutionPolicy Bypass -File scripts\restaurar.ps1 -Archivo respaldos\sobremesa_AAAAMMDD_HHMMSS.dump [-Base sobremesa]
# ATENCIÓN: reemplaza el contenido de la base indicada. Detener la aplicación antes de restaurar.
param(
  [Parameter(Mandatory = $true)][string]$Archivo,
  [string]$Base = "sobremesa",
  [switch]$Local
)
$ErrorActionPreference = "Stop"
if (-not (Test-Path $Archivo)) { throw "No existe el archivo $Archivo" }
if ($Local) {
  $env:PGPASSWORD = $env:SOBREMESA_DB_PASSWORD
  pg_restore -h localhost -U sobremesa -d $Base --clean --if-exists --no-owner $Archivo
} else {
  docker cp $Archivo sobremesa-db:/tmp/restaurar.dump
  docker exec sobremesa-db pg_restore -U sobremesa -d $Base --clean --if-exists --no-owner /tmp/restaurar.dump
  docker exec sobremesa-db rm /tmp/restaurar.dump
}
Write-Host "Base $Base restaurada desde $Archivo"
