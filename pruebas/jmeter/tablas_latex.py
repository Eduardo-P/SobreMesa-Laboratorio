"""Genera tablas LaTeX con los resultados de JMeter para el informe (datos/jmeter_*.tex).

Uso: python tablas_latex.py <ronda1> <ronda2> <carpeta datos del informe>
Lee resumen.csv de cada ronda (lo produce analizar_jtl.py).
"""
import csv
import sys
from pathlib import Path

R1, R2, OUT = Path(sys.argv[1]), Path(sys.argv[2]), Path(sys.argv[3])
NOMBRES = {"carga": "Carga", "estres": "Estrés", "pico": "Pico", "estabilidad": "Estabilidad"}
CORTO = {"T1 Consultar estado": "T1 estado", "T2 Marcar ítem": "T2 marcar", "T2 Desmarcar ítem": "T2 desmarcar", "TOTAL": "Total"}


def leer(r):
    d = {}
    if not (r / "resumen.csv").exists():
        return d
    for f in csv.DictReader(open(r / "resumen.csv", encoding="utf-8")):
        d[(f["escenario"], f["tramo"], f["transaccion"])] = f
    return d


def num(x, dec=0):
    v = float(x)
    return ("%.*f" % (dec, v)).replace(".", ",")


d1, d2 = leer(R1), leer(R2)

# Tabla por escenario y transacción (escenario completo), para una ronda
for nombre, d in (("ronda1", d1), ("ronda2", d2)):
    filas = []
    for esc in NOMBRES:
        for t in CORTO:
            f = d.get((esc, "completo", t))
            if not f:
                continue
            filas.append("%s & %s & %s & %s & %s & %s & %s & %s & %s \\\\" % (
                NOMBRES[esc], CORTO[t], f["n"], num(f["error_pct"], 2), num(f["prom_ms"]), f["p90_ms"], f["p95_ms"],
                f["p99_ms"], num(f["rps"], 1)))
        filas.append("\\midrule")
    if filas:
        filas.pop()
    (OUT / ("jmeter_%s.tex" % nombre)).write_text("\n".join(filas) + "\n", encoding="utf-8")

# Tramos de estrés, pico y estabilidad (T1 y total) para ambas rondas
filas = []
for esc in ("estres", "pico", "estabilidad"):
    tramos = sorted({k[1] for k in d1 if k[0] == esc and k[1] != "completo"},
                    key=lambda t: [k[1] for k in d1 if k[0] == esc].index(t))
    for tramo in tramos:
        a = d1.get((esc, tramo, "T1 Consultar estado"))
        b = d2.get((esc, tramo, "T1 Consultar estado"))
        ta = d1.get((esc, tramo, "TOTAL"))
        tb = d2.get((esc, tramo, "TOTAL"))
        if not a:
            continue
        filas.append("%s & %s & %s & %s & %s & %s & %s & %s \\\\" % (
            NOMBRES[esc], tramo, a["p95_ms"], b["p95_ms"] if b else "--", num(ta["rps"], 1), num(tb["rps"], 1) if tb else "--",
            num(ta["error_pct"], 2), num(tb["error_pct"], 2) if tb else "--"))
(OUT / "jmeter_tramos.tex").write_text("\n".join(filas) + "\n", encoding="utf-8")

# Comparación de la transacción mejorada (T1) y total en carga
filas = []
for esc in NOMBRES:
    for t in ("T1 Consultar estado", "T2 Marcar ítem", "TOTAL"):
        a, b = d1.get((esc, "completo", t)), d2.get((esc, "completo", t))
        if not (a and b):
            continue
        cambio = 100 * (float(b["prom_ms"]) - float(a["prom_ms"])) / float(a["prom_ms"])
        filas.append("%s & %s & %s & %s & %s & %s & %s\\,\\%% \\\\" % (
            NOMBRES[esc], CORTO[t], num(a["prom_ms"]), num(b["prom_ms"]), a["p95_ms"], b["p95_ms"],
            ("+" if cambio > 0 else "") + num(cambio)))
(OUT / "jmeter_comparacion.tex").write_text("\n".join(filas) + "\n", encoding="utf-8")
print("tablas generadas")
