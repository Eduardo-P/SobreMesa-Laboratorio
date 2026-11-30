package pe.sobremesa.infraestructura.pasarela;

/**
 * Servicio externo de cobro. En este producto solo existe la implementación simulada
 * ({@link PasarelaSimulada}); no se mueve dinero real (decisión T7).
 */
public interface PasarelaPago {

    ResultadoCobro cobrar(long montoCentimos, String referencia, String codigoTarjeta);

    record ResultadoCobro(boolean aprobado, String codigoOperacion, String mensaje) {
    }
}
