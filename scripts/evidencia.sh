#!/bin/sh
# Copia reportes de Maven a la carpeta de evidencias. Uso: evidencia.sh junit|e2e <carpeta destino>
A=/c/Users/eduar/Documents/CS/project/app/target
DEST="$2"; mkdir -p "$DEST"
if [ "$1" = junit ]; then
  mkdir -p "$DEST/surefire" && cp $A/surefire-reports/*.txt $A/surefire-reports/*.xml "$DEST/surefire/"
  rm -rf "$DEST/jacoco"; [ -d $A/site/jacoco ] && cp -r $A/site/jacoco "$DEST/jacoco" || echo "(sin reporte JaCoCo: la ejecución falló)"
else
  mkdir -p "$DEST/failsafe" && cp $A/failsafe-reports/*.txt $A/failsafe-reports/*.xml "$DEST/failsafe/" 2>/dev/null
  rm -rf "$DEST/capturas" && cp -r $A/e2e-capturas "$DEST/capturas"
fi
