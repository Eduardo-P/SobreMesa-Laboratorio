#!/bin/sh
# Ejecuta un escenario de G08 en modo no gráfico con monitoreo.
# Uso: ejecutar.sh <carga|estres|pico|estabilidad|humo> <carpeta de resultados>
# Requisitos: aplicación corriendo con el perfil "perf" en el puerto 8080; contenedor sobremesa-db;
# JMeter 5.6.3 en $JMETER_HOME; JDK 21 en $JAVA_HOME.
set -e
[ -n "$JAVA_HOME" ] || . /c/Users/eduar/Documents/CS/tools/entorno.sh
ESC="$1"; OUT="$2"
AQUI="$(cd "$(dirname "$0")" && pwd)"
JMETER_HOME="${JMETER_HOME:-/c/Users/eduar/Documents/CS/tools/apache-jmeter-5.6.3}"
DOCKER="/c/Program Files/Docker/Docker/resources/bin/docker.exe"

case "$ESC" in
  humo)        P="-Jg1_hilos=1 -Jg1_rampa=1 -Jg1_duracion=20" ;;
  carga)       P="-Jg1_hilos=10 -Jg1_rampa=30 -Jg1_duracion=330" ;;
  estres)      P="-Jg1_hilos=10 -Jg1_rampa=10 -Jg1_duracion=540 -Jg2_hilos=15 -Jg2_rampa=10 -Jg2_retardo=180 -Jg2_duracion=360 -Jg3_hilos=25 -Jg3_rampa=10 -Jg3_retardo=360 -Jg3_duracion=180" ;;
  pico)        P="-Jg1_hilos=10 -Jg1_rampa=10 -Jg1_duracion=300 -Jg2_hilos=40 -Jg2_rampa=10 -Jg2_retardo=120 -Jg2_duracion=60" ;;
  estabilidad) P="-Jg1_hilos=10 -Jg1_rampa=30 -Jg1_duracion=930" ;;
  *) echo "Escenario desconocido: $ESC"; exit 1 ;;
esac

mkdir -p "$OUT"; rm -rf "$OUT/$ESC"; mkdir -p "$OUT/$ESC"
D="$OUT/$ESC"

# 1. Datos iguales al inicio de cada escenario
MSYS_NO_PATHCONV=1 "$DOCKER" exec -i sobremesa-db psql -q -U sobremesa -d sobremesa_perf < "$AQUI/perf.sql"

# 2. Monitoreo: CPU y memoria del equipo (typeperf) y de la JVM de la aplicación (jstat)
PID=$(powershell -NoProfile -Command "(Get-CimInstance Win32_Process -Filter \"name='java.exe'\" | Where-Object { \$_.CommandLine -like '*sobremesa-perf.jar*' }).ProcessId")
MSYS_NO_PATHCONV=1 typeperf "\Processor(_Total)\% Processor Time" "\Memory\Available MBytes" "\Process(java*)\% Processor Time" -si 5 -o "$(cygpath -w "$D/monitoreo_equipo.csv")" -y >/dev/null 2>&1 &
TP=$!
"$JAVA_HOME/bin/jstat" -gcutil -t "$PID" 5000 > "$D/monitoreo_jvm.txt" 2>&1 &
JS=$!

# 3. Carga en modo no gráfico
inicio=$(date '+%Y-%m-%d %H:%M:%S')
cd "$AQUI"
"$JAVA_HOME/bin/java" -Xms512m -Xmx1g -jar "$JMETER_HOME/bin/ApacheJMeter.jar" -n -t sobremesa.jmx $P \
  -Jmesas="$AQUI/mesas.csv" -Jjmeter.save.saveservice.subresults=false -l "$D/resultados.jtl" -j "$D/jmeter.log" -e -o "$D/reporte" > "$D/consola.txt" 2>&1
fin=$(date '+%Y-%m-%d %H:%M:%S')

kill $TP $JS 2>/dev/null || true
taskkill //F //IM typeperf.exe >/dev/null 2>&1 || true
printf 'escenario=%s\ninicio=%s\nfin=%s\nparametros=%s\npid_app=%s\n' "$ESC" "$inicio" "$fin" "$P" "$PID" > "$D/ejecucion.txt"
tail -3 "$D/consola.txt"
