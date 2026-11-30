package pe.sobremesa.dominio.reglas;

import java.util.Collection;

import pe.sobremesa.dominio.modelo.EstadoCuenta;
import pe.sobremesa.dominio.modelo.EstadoPago;
import pe.sobremesa.dominio.modelo.MedioPago;

/**
 * Saldo de la cuenta (RN-04) y efecto de los pagos (RN-09).
 * Solo los pagos válidos (pasarela APROBADO, efectivo CONFIRMADO) reducen el saldo.
 */
public class ControlSaldo {

    /** Saldo pendiente = total − suma de pagos válidos. */
    public long saldo(long totalCentimos, Collection<PagoVista> pagos) {
        return totalCentimos - sumar(pagos, true);
    }

    /** Monto de pagos iniciados que aún no se resuelven (pasarela INICIADO, efectivo POR_CONFIRMAR). */
    public long comprometido(Collection<PagoVista> pagos) {
        return sumar(pagos, false);
    }

    /**
     * RN-04. Un pago nuevo debe ser positivo y no puede exceder lo que queda por cubrir,
     * contando también los pagos pendientes para evitar sobrepagos simultáneos.
     */
    public void validarPago(long montoCentimos, long totalCentimos, Collection<PagoVista> pagos) {
        if (montoCentimos <= 0) {
            throw new ReglaNegocioException("El monto a pagar debe ser mayor que cero");
        }
        long disponible = saldo(totalCentimos, pagos) - comprometido(pagos);
        if (montoCentimos > disponible) {
            throw new ReglaNegocioException("El pago de " + Dinero.formato(montoCentimos)
                    + " excede el saldo pendiente de " + Dinero.formato(disponible));
        }
    }

    /**
     * Estado de la cuenta después de registrar o resolver un pago (ERS §3.5):
     * saldo 0 → PAGADA; con algún pago válido o pendiente → EN_PAGO; sin ninguno → EN_DIVISION.
     */
    public EstadoCuenta estadoSegunPagos(long totalCentimos, Collection<PagoVista> pagos) {
        if (saldo(totalCentimos, pagos) == 0) {
            return EstadoCuenta.PAGADA;
        }
        boolean hayActivos = pagos.stream().anyMatch(p -> p.estado().esValido() || p.estado().estaPendiente());
        return hayActivos ? EstadoCuenta.EN_PAGO : EstadoCuenta.EN_DIVISION;
    }

    /** RN-09. Solo un efectivo POR_CONFIRMAR puede confirmarse o rechazarse. */
    public void validarResolucionEfectivo(PagoVista pago) {
        if (pago.medio() != MedioPago.EFECTIVO || pago.estado() != EstadoPago.POR_CONFIRMAR) {
            throw new ReglaNegocioException("Solo se confirma o rechaza un pago en efectivo por confirmar");
        }
    }

    /**
     * CC-01. Estado de pago de un comensal: POR_CONFIRMAR si tiene un pago pendiente (efectivo sin confirmar),
     * PAGADO si tiene al menos un pago válido y ninguno pendiente, PENDIENTE en otro caso.
     */
    public EstadoPagoComensal estadoPagoDe(long comensalId, Collection<PagoVista> pagos) {
        boolean pendiente = pagos.stream().anyMatch(p -> p.comensalId() == comensalId && p.estado().estaPendiente());
        if (pendiente) {
            return EstadoPagoComensal.POR_CONFIRMAR;
        }
        boolean valido = pagos.stream().anyMatch(p -> p.comensalId() == comensalId && p.estado().esValido());
        return valido ? EstadoPagoComensal.PAGADO : EstadoPagoComensal.PENDIENTE;
    }

    private static long sumar(Collection<PagoVista> pagos, boolean validos) {
        return pagos.stream()
                .filter(p -> validos ? p.estado().esValido() : p.estado().estaPendiente())
                .mapToLong(PagoVista::montoCentimos)
                .sum();
    }

    /** Pago visto por las reglas, sin dependencias de persistencia. */
    public record PagoVista(long comensalId, MedioPago medio, EstadoPago estado, long montoCentimos, int partes) {
    }
}
