"""Resume los resultados de JMeter (.jtl en CSV) por transacción y escenario.

Uso: python analizar_jtl.py <carpeta de la ronda> [<carpeta de otra ronda> ...]
Escribe resumen.csv y resumen.md en cada carpeta de ronda y, si recibe dos rondas, comparacion.md en la segunda.
Percentiles por el método del rango más cercano (el mismo criterio que el reporte HTML de JMeter puede diferir
en décimas de milisegundo porque JMeter interpola).
"""
import csv
import math
import os
import sys

ESCENARIOS = ["carga", "estres", "pico", "estabilidad"]
TRANSACCIONES = ["T1 Consultar estado", "T2 Marcar ítem", "T2 Desmarcar ítem", "Ingreso GET /m/token", "Ingreso POST unirse"]


def percentil(valores, p):
    if not valores:
        return 0
    k = max(0, math.ceil(p / 100 * len(valores)) - 1)
    return valores[k]


def leer(jtl):
    filas = []
    with open(jtl, encoding="utf-8", errors="replace") as f:
        for r in csv.DictReader(f):
            if not r.get("allThreads"):
                continue  # línea incompleta (archivo en escritura)
            etiqueta = next((t for t in TRANSACCIONES if r["label"].startswith(t[:9])), r["label"])
            filas.append((int(r["timeStamp"]), etiqueta, int(r["elapsed"]), r["success"] == "true", int(r["allThreads"])))
    return filas


def resumir(filas, desde=None, hasta=None):
    if not filas:
        return {}
    t0 = min(f[0] for f in filas)
    sel = [f for f in filas if (desde is None or f[0] - t0 >= desde * 1000) and (hasta is None or f[0] - t0 < hasta * 1000)]
    dur = (max(f[0] for f in sel) - min(f[0] for f in sel)) / 1000 if sel else 1
    res = {}
    for t in TRANSACCIONES + ["TOTAL"]:
        s = [f for f in sel if t == "TOTAL" or f[1] == t]
        if not s:
            continue
        tiempos = sorted(f[2] for f in s)
        errores = sum(1 for f in s if not f[3])
        res[t] = {
            "n": len(s), "errores": errores, "error_pct": 100 * errores / len(s),
            "prom": sum(tiempos) / len(tiempos), "p50": percentil(tiempos, 50), "p90": percentil(tiempos, 90),
            "p95": percentil(tiempos, 95), "p99": percentil(tiempos, 99), "max": tiempos[-1],
            "rps": len(s) / dur if dur else 0, "hilos_max": max(f[4] for f in s),
        }
    return res


def tramos(escenario):
    """Tramos de tiempo relevantes por escenario (segundos desde el inicio)."""
    return {
        "estres": [("10 usuarios", 30, 180), ("25 usuarios", 200, 360), ("50 usuarios", 380, 540)],
        "pico": [("antes del pico", 30, 120), ("pico (50)", 130, 180), ("después", 190, 300)],
        "estabilidad": [("min 1-5", 30, 330), ("min 6-10", 330, 630), ("min 11-15", 630, 930)],
    }.get(escenario, [])


def procesar(ronda):
    salida_csv = [["escenario", "tramo", "transaccion", "n", "errores", "error_pct", "prom_ms", "p50_ms", "p90_ms",
                   "p95_ms", "p99_ms", "max_ms", "rps", "hilos_max"]]
    md = ["# Resumen de la ronda `%s`\n" % os.path.basename(ronda.rstrip("/\\"))]
    datos = {}
    for esc in ESCENARIOS:
        jtl = os.path.join(ronda, esc, "resultados.jtl")
        if not os.path.exists(jtl):
            continue
        filas = leer(jtl)
        datos[esc] = {"completo": resumir(filas)}
        for nombre, a, b in tramos(esc):
            datos[esc][nombre] = resumir(filas, a, b)
        md.append("\n## %s\n" % esc.capitalize())
        md.append("| Tramo | Transacción | n | Error % | Prom. ms | p50 | p90 | p95 | p99 | Máx. | Peticiones/s |")
        md.append("|---|---|---|---|---|---|---|---|---|---|---|")
        for tramo, res in datos[esc].items():
            for t, v in res.items():
                if tramo != "completo" and t not in ("TOTAL", "T1 Consultar estado", "T2 Marcar ítem"):
                    continue
                md.append("| %s | %s | %d | %.2f | %.0f | %d | %d | %d | %d | %d | %.1f |" % (
                    tramo, t, v["n"], v["error_pct"], v["prom"], v["p50"], v["p90"], v["p95"], v["p99"], v["max"], v["rps"]))
                salida_csv.append([esc, tramo, t, v["n"], v["errores"], round(v["error_pct"], 3), round(v["prom"], 1),
                                   v["p50"], v["p90"], v["p95"], v["p99"], v["max"], round(v["rps"], 2), v["hilos_max"]])
    with open(os.path.join(ronda, "resumen.csv"), "w", newline="", encoding="utf-8") as f:
        csv.writer(f).writerows(salida_csv)
    with open(os.path.join(ronda, "resumen.md"), "w", encoding="utf-8") as f:
        f.write("\n".join(md) + "\n")
    return datos


def comparar(r1, d1, r2, d2):
    md = ["# Comparación ronda 1 frente a ronda 2\n",
          "| Escenario | Tramo | Transacción | p95 ronda 1 (ms) | p95 ronda 2 (ms) | Cambio p95 | Prom. r1 | Prom. r2 | Error % r1 | Error % r2 | Pet./s r1 | Pet./s r2 |",
          "|---|---|---|---|---|---|---|---|---|---|---|---|"]
    for esc in ESCENARIOS:
        if esc not in d1 or esc not in d2:
            continue
        for tramo in d1[esc]:
            for t in ("T1 Consultar estado", "T2 Marcar ítem", "TOTAL"):
                a = d1[esc][tramo].get(t)
                b = d2[esc].get(tramo, {}).get(t)
                if not a or not b:
                    continue
                cambio = 100 * (b["p95"] - a["p95"]) / a["p95"] if a["p95"] else 0
                md.append("| %s | %s | %s | %d | %d | %+.0f %% | %.0f | %.0f | %.2f | %.2f | %.1f | %.1f |" % (
                    esc, tramo, t, a["p95"], b["p95"], cambio, a["prom"], b["prom"], a["error_pct"], b["error_pct"], a["rps"], b["rps"]))
    with open(os.path.join(r2, "comparacion.md"), "w", encoding="utf-8") as f:
        f.write("\n".join(md) + "\n")


if __name__ == "__main__":
    rondas = sys.argv[1:]
    datos = [procesar(r) for r in rondas]
    for r in rondas:
        print(open(os.path.join(r, "resumen.md"), encoding="utf-8").read())
    if len(rondas) == 2:
        comparar(rondas[0], datos[0], rondas[1], datos[1])
        print(open(os.path.join(rondas[1], "comparacion.md"), encoding="utf-8").read())
