package pe.sobremesa.dominio.reglas;

/** Violación de una regla de negocio. El mensaje se muestra tal cual al usuario. */
public class ReglaNegocioException extends RuntimeException {

    public ReglaNegocioException(String mensaje) {
        super(mensaje);
    }
}
