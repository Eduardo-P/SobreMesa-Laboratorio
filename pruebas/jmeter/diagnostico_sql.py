"""Cuenta las consultas SQL y mide el tiempo de una petición GET /c/estado (G08, búsqueda del cuello de botella).

La aplicación debe correr con el perfil perf y el registro SQL activado:
  java -jar sobremesa-perf.jar --spring.profiles.active=perf --logging.level.org.hibernate.SQL=debug > app_sql.log
Uso: python diagnostico_sql.py <url base> <log de la aplicación> <archivo de salida>
"""
import http.cookiejar
import re
import sys
import time
import urllib.parse
import urllib.request

BASE, LOG, SALIDA = sys.argv[1], sys.argv[2], sys.argv[3]
TOKEN, PIN = "perf001" + "x" * 36, "1001"

cj = http.cookiejar.CookieJar()
op = urllib.request.build_opener(urllib.request.HTTPCookieProcessor(cj))
html = op.open(BASE + "/m/" + TOKEN).read().decode("utf-8")
csrf = re.search(r'name="_csrf" value="([^"]+)"', html).group(1)
datos = urllib.parse.urlencode({"alias": "diag-%d" % (time.time() % 10000), "pin": PIN, "_csrf": csrf}).encode()
op.open(BASE + "/m/%s/unirse" % TOKEN, datos).read()
for _ in range(20):  # calentamiento
    op.open(BASE + "/c/estado").read()


def lineas_sql():
    with open(LOG, encoding="utf-8", errors="replace") as f:
        return [l for l in f if "org.hibernate.SQL" in l]


antes = len(lineas_sql())
tiempos = []
for _ in range(50):
    t = time.perf_counter()
    op.open(BASE + "/c/estado").read()
    tiempos.append((time.perf_counter() - t) * 1000)
time.sleep(1)
sql = lineas_sql()[antes:]
por_peticion = len(sql) / 50
tiempos.sort()
muestra = [re.sub(r"^.*org\.hibernate\.SQL\s*:\s*", "", l).strip() for l in sql[: int(por_peticion)]]
with open(SALIDA, "w", encoding="utf-8") as f:
    f.write("Peticiones GET /c/estado medidas: 50 (tras 20 de calentamiento), 1 usuario\n")
    f.write("Consultas SQL por petición: %.1f\n" % por_peticion)
    f.write("Tiempo por petición (ms): mediana %.1f, p90 %.1f, máximo %.1f\n" % (tiempos[25], tiempos[45], tiempos[-1]))
    f.write("\nConsultas de una petición:\n")
    for i, s in enumerate(muestra, 1):
        f.write("%2d. %s\n" % (i, s[:220]))
print(open(SALIDA, encoding="utf-8").read())
