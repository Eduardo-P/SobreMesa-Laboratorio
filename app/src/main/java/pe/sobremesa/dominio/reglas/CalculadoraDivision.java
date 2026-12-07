package pe.sobremesa.dominio.reglas;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Reparto de la cuenta entre comensales (RF-07, RF-08).
 * RN-01 prorrateo de compartidos, RN-03 partes iguales, RN-05 propina, RN-10 ítems sin dueño,
 * RN-17 unidad de cobro (CC-03).
 * El prorrateo no redondea: reparte el residuo en unidades de cobro (S/ 0,10), así cada parte se puede pagar
 * con monedas en circulación y la suma siempre es exacta (RNF-03).
 */
public class CalculadoraDivision {

    private final ParametrosNegocio parametros;

    public CalculadoraDivision(ParametrosNegocio parametros) {
        this.parametros = parametros;
    }

    /**
     * RN-01 y RN-17. Divide un precio entre n comensales en unidades de cobro: con unidad de S/ 0,10,
     * S/ 10,00 entre 3 da 3,40 · 3,30 · 3,30. Los primeros (unidades mod n) pagan una unidad más.
     * El orden de la lista resultante es el orden de ingreso de los comensales.
     */
    public List<Long> prorratear(long precioCentimos, int comensales) {
        if (comensales < 1) {
            throw new ReglaNegocioException("Un ítem debe repartirse entre al menos un comensal");
        }
        if (precioCentimos < 0) {
            throw new ReglaNegocioException("El precio no puede ser negativo");
        }
        validarPrecio(precioCentimos);
        int unidad = parametros.unidadCobroCentimos();
        long unidades = precioCentimos / unidad;
        long base = unidades / comensales;
        long residuo = unidades % comensales;
        List<Long> partes = new ArrayList<>(comensales);
        for (int i = 0; i < comensales; i++) {
            partes.add((i < residuo ? base + 1 : base) * unidad);
        }
        return partes;
    }

    /** RN-17. Un precio o total debe ser múltiplo de la unidad de cobro (S/ 0,10 por defecto). */
    public void validarPrecio(long precioCentimos) {
        if (precioCentimos % parametros.unidadCobroCentimos() != 0) {
            throw new ReglaNegocioException("El precio debe ser múltiplo de "
                    + Dinero.formato(parametros.unidadCobroCentimos()));
        }
    }

    /**
     * Modo consumo. Calcula la parte de cada comensal a partir de sus marcas.
     *
     * @param items             ítems de la cuenta con los comensales que los marcaron
     * @param ordenDeIngreso    identificadores de comensal en orden de ingreso a la cuenta
     * @return parte por comensal (en el orden de ingreso) y total de ítems sin marcar
     */
    public RepartoConsumo repartirPorConsumo(List<ItemDivision> items, List<Long> ordenDeIngreso) {
        Map<Long, Long> partes = new LinkedHashMap<>();
        for (Long id : ordenDeIngreso) {
            partes.put(id, 0L);
        }
        long sinAsignar = 0;
        for (ItemDivision item : items) {
            if (item.comensales().isEmpty()) {
                sinAsignar += item.precioCentimos();
                continue;
            }
            List<Long> marcas = new ArrayList<>(item.comensales());
            marcas.forEach(id -> posicion(ordenDeIngreso, id));
            marcas.sort(Comparator.comparingInt(id -> posicion(ordenDeIngreso, id)));
            List<Long> cuotas = prorratear(item.precioCentimos(), marcas.size());
            for (int i = 0; i < marcas.size(); i++) {
                partes.merge(marcas.get(i), cuotas.get(i), Long::sum);
            }
        }
        return new RepartoConsumo(Collections.unmodifiableMap(partes), sinAsignar);
    }

    private static int posicion(List<Long> orden, Long id) {
        int pos = orden.indexOf(id);
        if (pos < 0) {
            throw new ReglaNegocioException("El comensal " + id + " no pertenece a la cuenta");
        }
        return pos;
    }

    /** RN-03. Valida el número de partes (2 a 20 por defecto). */
    public void validarNumeroPartes(int partes) {
        if (partes < parametros.partesMinimas() || partes > parametros.partesMaximas()) {
            throw new ReglaNegocioException("El número de partes debe estar entre "
                    + parametros.partesMinimas() + " y " + parametros.partesMaximas());
        }
    }

    /** RN-03. Valor de cada una de las N partes; las primeras valen una unidad de cobro más (RN-17). */
    public List<Long> partesIguales(long totalCentimos, int partes) {
        validarNumeroPartes(partes);
        return prorratear(totalCentimos, partes);
    }

    /**
     * RN-03. Monto de pagar {@code cantidad} partes cuando ya se tomaron {@code partesTomadas}.
     * No se pueden pagar más partes de las que quedan.
     */
    public long montoDePartes(long totalCentimos, int partes, int partesTomadas, int cantidad) {
        List<Long> valores = partesIguales(totalCentimos, partes);
        if (cantidad < 1) {
            throw new ReglaNegocioException("Debes pagar al menos una parte");
        }
        if (partesTomadas + cantidad > partes) {
            throw new ReglaNegocioException("Solo quedan " + (partes - partesTomadas) + " partes por pagar");
        }
        long monto = 0;
        for (int i = partesTomadas; i < partesTomadas + cantidad; i++) {
            monto += valores.get(i);
        }
        return monto;
    }

    /**
     * RN-05 y RN-17. Propina sobre la parte, redondeada hacia abajo a la unidad de cobro (a favor del cliente):
     * 5 % de 3,30 = 0,165, se cobra 0,10. Solo porcentajes permitidos.
     */
    public long propina(long parteCentimos, int porcentaje) {
        if (!parametros.propinasPermitidas().contains(porcentaje)) {
            throw new ReglaNegocioException("Porcentaje de propina no permitido: " + porcentaje + " %");
        }
        if (parteCentimos < 0) {
            throw new ReglaNegocioException("La parte no puede ser negativa");
        }
        long unidad = parametros.unidadCobroCentimos();
        long producto = Math.multiplyExact(parteCentimos, (long) porcentaje);
        return producto / (100 * unidad) * unidad;
    }

    /** Ítem visto por la calculadora: precio, si es compartible y quiénes lo marcaron. */
    public record ItemDivision(long itemId, long precioCentimos, boolean compartible, List<Long> comensales) {
    }

    /** Resultado del modo consumo. */
    public record RepartoConsumo(Map<Long, Long> partes, long sinAsignarCentimos) {

        public long parteDe(long comensalId) {
            return partes.getOrDefault(comensalId, 0L);
        }

        public long sumaPartes() {
            return partes.values().stream().mapToLong(Long::longValue).sum();
        }
    }
}
