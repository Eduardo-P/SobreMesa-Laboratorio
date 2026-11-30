package pe.sobremesa.dominio.modelo;

/** Estados de un pago (ERS §3.5). */
public enum EstadoPago {
    INICIADO, POR_CONFIRMAR, APROBADO, CONFIRMADO, RECHAZADO;

    /** Pago valido: por pasarela APROBADO o en efectivo CONFIRMADO. */
    public boolean esValido() {
        return this == APROBADO || this == CONFIRMADO;
    }

    /** Pago iniciado que aun no se resuelve. */
    public boolean estaPendiente() {
        return this == INICIADO || this == POR_CONFIRMAR;
    }
}
