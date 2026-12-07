package pe.sobremesa.infraestructura.config;

import java.util.Set;

import org.springframework.boot.context.properties.ConfigurationProperties;

import pe.sobremesa.dominio.reglas.ParametrosNegocio;

/** Parámetros configurables del producto (application.properties, prefijo "sobremesa"). */
@ConfigurationProperties(prefix = "sobremesa")
public record SobreMesaPropiedades(
        String urlBase,
        Set<Integer> propinasPermitidas,
        int minutosInactividad,
        int longitudPin,
        int intentosPin,
        int minutosBloqueoPin,
        int partesMinimas,
        int partesMaximas,
        long latenciaPasarelaMs,
        int unidadCobroCentimos) {

    public ParametrosNegocio parametrosNegocio() {
        return new ParametrosNegocio(propinasPermitidas, minutosInactividad, intentosPin, minutosBloqueoPin,
                partesMinimas, partesMaximas, unidadCobroCentimos);
    }
}
