package pe.sobremesa.infraestructura.seguridad;

import java.security.SecureRandom;
import java.util.Base64;

import org.springframework.stereotype.Component;

import pe.sobremesa.infraestructura.config.SobreMesaPropiedades;

/** Token de mesa de 256 bits y PIN de cuenta (RNF-02, RN-08). */
@Component
public class GeneradorSecretos {

    private final SecureRandom azar = new SecureRandom();
    private final int longitudPin;

    public GeneradorSecretos(SobreMesaPropiedades propiedades) {
        this.longitudPin = propiedades.longitudPin();
    }

    /** 32 bytes aleatorios en Base64 URL sin relleno: 43 caracteres. */
    public String tokenMesa() {
        byte[] bytes = new byte[32];
        azar.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    public String pin() {
        StringBuilder pin = new StringBuilder(longitudPin);
        for (int i = 0; i < longitudPin; i++) {
            pin.append(azar.nextInt(10));
        }
        return pin.toString();
    }
}
