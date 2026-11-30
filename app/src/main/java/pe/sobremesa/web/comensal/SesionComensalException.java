package pe.sobremesa.web.comensal;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

/** Petición a /c/** sin haber entrado con alias y PIN (RN-08): 403. */
@ResponseStatus(HttpStatus.FORBIDDEN)
public class SesionComensalException extends RuntimeException {

    public SesionComensalException() {
        super("Entra a la cuenta escaneando el QR de tu mesa");
    }
}
