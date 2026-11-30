package pe.sobremesa.dominio.modelo;

/** Estados de la cuenta (ERS §3.5). */
public enum EstadoCuenta {
    ABIERTA, EN_DIVISION, EN_PAGO, PAGADA, CERRADA, ANULADA;

    /** RN-14: una cuenta viva es la que no esta CERRADA ni ANULADA. */
    public boolean esViva() {
        return this != CERRADA && this != ANULADA;
    }
}
