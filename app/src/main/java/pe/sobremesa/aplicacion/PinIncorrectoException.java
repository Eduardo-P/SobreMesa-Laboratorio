package pe.sobremesa.aplicacion;

/** El PIN no coincide con el de la cuenta (RN-08). El controlador cuenta el intento fallido. */
public class PinIncorrectoException extends RuntimeException {

    public PinIncorrectoException() {
        super("PIN incorrecto");
    }
}
