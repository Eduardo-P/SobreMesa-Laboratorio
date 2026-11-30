package pe.sobremesa.dominio.reglas;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import pe.sobremesa.dominio.modelo.EstadoCuenta;
import pe.sobremesa.dominio.modelo.EstadoPago;
import pe.sobremesa.dominio.modelo.MedioPago;
import pe.sobremesa.dominio.reglas.ControlSaldo.PagoVista;

/** Componente ControlSaldo: RN-04 y RN-09 (RF-09, RF-10, RF-11). */
class ControlSaldoTest {

    private final ControlSaldo control = new ControlSaldo();

    private static PagoVista pago(long comensal, MedioPago medio, EstadoPago estado, long monto) {
        return new PagoVista(comensal, medio, estado, monto, 0);
    }

    @Test
    @DisplayName("PU-10 RF-11: solo los pagos válidos (aprobado, confirmado) reducen el saldo")
    void pu10_soloValidosReducen() {
        List<PagoVista> pagos = List.of(
                pago(1, MedioPago.PASARELA, EstadoPago.APROBADO, 1834),
                pago(2, MedioPago.PASARELA, EstadoPago.RECHAZADO, 3133),
                pago(2, MedioPago.EFECTIVO, EstadoPago.POR_CONFIRMAR, 3133),
                pago(3, MedioPago.EFECTIVO, EstadoPago.CONFIRMADO, 1000));
        assertThat(control.saldo(8100, pagos)).isEqualTo(8100 - 1834 - 1000);
        assertThat(control.comprometido(pagos)).isEqualTo(3133);
    }

    @Test
    @DisplayName("PU-11 RF-11: un pago igual al saldo lo deja en cero y la cuenta pasa a PAGADA")
    void pu11_pagoExactoPagada() {
        List<PagoVista> antes = List.of(pago(1, MedioPago.PASARELA, EstadoPago.APROBADO, 3000));
        control.validarPago(5000, 8000, antes);
        List<PagoVista> despues = List.of(
                pago(1, MedioPago.PASARELA, EstadoPago.APROBADO, 3000),
                pago(2, MedioPago.PASARELA, EstadoPago.APROBADO, 5000));
        assertThat(control.saldo(8000, despues)).isZero();
        assertThat(control.estadoSegunPagos(8000, despues)).isEqualTo(EstadoCuenta.PAGADA);
        assertThat(control.estadoSegunPagos(8000, antes)).isEqualTo(EstadoCuenta.EN_PAGO);
    }

    @Test
    @DisplayName("PU-12 RF-09: un pago que excede el saldo en 1 céntimo se rechaza")
    void pu12_excedeSaldo() {
        List<PagoVista> pagos = List.of(pago(1, MedioPago.PASARELA, EstadoPago.APROBADO, 3000));
        assertThatThrownBy(() -> control.validarPago(5001, 8000, pagos))
                .isInstanceOf(ReglaNegocioException.class)
                .hasMessageContaining("excede el saldo");
        assertThatThrownBy(() -> control.validarPago(0, 8000, pagos))
                .isInstanceOf(ReglaNegocioException.class)
                .hasMessageContaining("mayor que cero");
        // un efectivo por confirmar también reserva saldo: evita sobrepago simultáneo
        List<PagoVista> conPendiente = List.of(pago(2, MedioPago.EFECTIVO, EstadoPago.POR_CONFIRMAR, 6000));
        assertThatThrownBy(() -> control.validarPago(2001, 8000, conPendiente))
                .isInstanceOf(ReglaNegocioException.class);
    }

    @Test
    @DisplayName("PU-13 RF-10: el efectivo no cuenta hasta que se confirma; luego sí")
    void pu13_efectivoAntesYDespues() {
        PagoVista porConfirmar = pago(1, MedioPago.EFECTIVO, EstadoPago.POR_CONFIRMAR, 2000);
        control.validarResolucionEfectivo(porConfirmar);
        assertThat(control.saldo(2000, List.of(porConfirmar))).isEqualTo(2000);
        assertThat(control.estadoSegunPagos(2000, List.of(porConfirmar))).isEqualTo(EstadoCuenta.EN_PAGO);

        PagoVista confirmado = pago(1, MedioPago.EFECTIVO, EstadoPago.CONFIRMADO, 2000);
        assertThat(control.saldo(2000, List.of(confirmado))).isZero();
        assertThat(control.estadoSegunPagos(2000, List.of(confirmado))).isEqualTo(EstadoCuenta.PAGADA);

        assertThatThrownBy(() -> control.validarResolucionEfectivo(confirmado))
                .isInstanceOf(ReglaNegocioException.class);
        assertThatThrownBy(() -> control.validarResolucionEfectivo(pago(1, MedioPago.PASARELA, EstadoPago.INICIADO, 10)))
                .isInstanceOf(ReglaNegocioException.class);
    }

    @Test
    @DisplayName("PU-28 RF-11 (CC-01): cada comensal se ve pendiente, por confirmar o pagado según sus pagos")
    void pu28_estadoPagoPorComensal() {
        List<PagoVista> pagos = List.of(
                pago(1, MedioPago.PASARELA, EstadoPago.APROBADO, 1834),
                pago(2, MedioPago.PASARELA, EstadoPago.RECHAZADO, 3133),
                pago(2, MedioPago.EFECTIVO, EstadoPago.POR_CONFIRMAR, 3133),
                pago(4, MedioPago.EFECTIVO, EstadoPago.CONFIRMADO, 500));
        assertThat(control.estadoPagoDe(1, pagos)).isEqualTo(EstadoPagoComensal.PAGADO);
        assertThat(control.estadoPagoDe(2, pagos)).isEqualTo(EstadoPagoComensal.POR_CONFIRMAR);
        assertThat(control.estadoPagoDe(3, pagos)).isEqualTo(EstadoPagoComensal.PENDIENTE);
        assertThat(control.estadoPagoDe(4, pagos)).isEqualTo(EstadoPagoComensal.PAGADO);
        // un pago rechazado no cuenta como pagado
        assertThat(control.estadoPagoDe(2, List.of(pago(2, MedioPago.PASARELA, EstadoPago.RECHAZADO, 100))))
                .isEqualTo(EstadoPagoComensal.PENDIENTE);
    }

    @Test
    @DisplayName("PU-13b RF-09: si el único pago se rechaza la cuenta vuelve a EN_DIVISION")
    void pu13b_rechazoVuelveADivision() {
        List<PagoVista> pagos = List.of(pago(1, MedioPago.PASARELA, EstadoPago.RECHAZADO, 2000));
        assertThat(control.estadoSegunPagos(5000, pagos)).isEqualTo(EstadoCuenta.EN_DIVISION);
        assertThat(control.saldo(5000, pagos)).isEqualTo(5000);
    }
}
