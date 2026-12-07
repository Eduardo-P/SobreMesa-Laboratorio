package pe.sobremesa.dominio.reglas;

import java.util.Set;

/**
 * Parámetros configurables de las reglas (ERS §3.4). Los valores reales se leen de
 * application.properties (prefijo "sobremesa"); este registro mantiene las reglas sin Spring.
 */
public record ParametrosNegocio(
        Set<Integer> propinasPermitidas,
        int minutosInactividad,
        int intentosPin,
        int minutosBloqueoPin,
        int partesMinimas,
        int partesMaximas,
        int unidadCobroCentimos) {

    /**
     * RN-17 (CC-03). La unidad de cobro es la moneda más pequeña en circulación (S/ 0,10):
     * precios, partes y propinas son múltiplos de ella. Debe dividir exactamente a 100.
     */
    public ParametrosNegocio {
        if (unidadCobroCentimos < 1 || 100 % unidadCobroCentimos != 0) {
            throw new IllegalArgumentException("La unidad de cobro debe dividir exactamente a 100 céntimos: "
                    + unidadCobroCentimos);
        }
    }

    /** Valores de la ERS 1.2 (línea base 1.0 con CC-01 y CC-03). */
    public static ParametrosNegocio porDefecto() {
        return new ParametrosNegocio(Set.of(0, 5, 10), 10, 5, 5, 2, 20, 10);
    }
}
