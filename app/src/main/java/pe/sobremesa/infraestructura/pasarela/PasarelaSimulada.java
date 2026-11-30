package pe.sobremesa.infraestructura.pasarela;

import java.security.SecureRandom;

import org.springframework.stereotype.Component;

import pe.sobremesa.infraestructura.config.SobreMesaPropiedades;

/**
 * Pasarela simulada: espera la latencia configurada y aprueba siempre, salvo el código de prueba
 * "000000", que produce un rechazo. Permite demostrar y probar el flujo de rechazo (RF-09).
 */
@Component
public class PasarelaSimulada implements PasarelaPago {

    public static final String CODIGO_RECHAZO = "000000";

    private final long latenciaMs;
    private final SecureRandom azar = new SecureRandom();

    public PasarelaSimulada(SobreMesaPropiedades propiedades) {
        this.latenciaMs = propiedades.latenciaPasarelaMs();
    }

    @Override
    public ResultadoCobro cobrar(long montoCentimos, String referencia, String codigoTarjeta) {
        esperar();
        if (CODIGO_RECHAZO.equals(codigoTarjeta == null ? "" : codigoTarjeta.strip())) {
            return new ResultadoCobro(false, null, "Pago rechazado por la pasarela (código de prueba 000000)");
        }
        String operacion = "SIM-" + String.format("%08d", azar.nextInt(100_000_000));
        return new ResultadoCobro(true, operacion, "Pago aprobado");
    }

    private void esperar() {
        if (latenciaMs <= 0) {
            return;
        }
        try {
            Thread.sleep(latenciaMs);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
