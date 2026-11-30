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
        int partesMaximas) {

    /** Valores de la línea base ERS 1.0. */
    public static ParametrosNegocio porDefecto() {
        return new ParametrosNegocio(Set.of(0, 5, 10), 10, 5, 5, 2, 20);
    }
}
