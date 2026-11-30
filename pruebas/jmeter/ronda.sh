#!/bin/sh
# Ejecuta los cuatro escenarios seguidos. Uso: ronda.sh <carpeta de resultados>
AQUI="$(cd "$(dirname "$0")" && pwd)"
for e in carga estres pico estabilidad; do
  echo "== $e $(date '+%H:%M:%S')"
  "$AQUI/ejecutar.sh" $e "$1"
  sleep 20
done
echo "== fin $(date '+%H:%M:%S')"
