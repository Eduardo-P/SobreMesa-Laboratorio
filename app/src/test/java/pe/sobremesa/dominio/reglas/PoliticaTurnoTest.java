package pe.sobremesa.dominio.reglas;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Componente PoliticaTurno: RN-13 y RN-14 (RF-05, RF-12). */
class PoliticaTurnoTest {

    private final PoliticaTurno politica = new PoliticaTurno();

    @Test
    @DisplayName("PU-20 RF-12: no se cierra un turno con cuentas vivas ni se abre una mesa sin turno")
    void pu20_turno() {
        assertThatThrownBy(() -> politica.validarCierreTurno(true, 2))
                .isInstanceOf(ReglaNegocioException.class)
                .hasMessage("No se puede cerrar el turno: quedan 2 cuentas abiertas");
        assertThatThrownBy(() -> politica.validarCierreTurno(true, 1)).hasMessageContaining("1 cuenta abierta");
        assertThatCode(() -> politica.validarCierreTurno(true, 0)).doesNotThrowAnyException();
        assertThatThrownBy(() -> politica.validarCierreTurno(false, 0)).hasMessageContaining("No hay un turno");

        assertThatThrownBy(() -> politica.validarAperturaMesa(false, true, false))
                .hasMessageContaining("No hay un turno abierto");
    }

    @Test
    @DisplayName("PU-26 RF-05: una mesa con cuenta viva o desactivada no se abre; solo un turno abierto a la vez")
    void pu26_mesaYTurnoUnico() {
        assertThatThrownBy(() -> politica.validarAperturaMesa(true, true, true)).hasMessageContaining("cuenta en curso");
        assertThatThrownBy(() -> politica.validarAperturaMesa(true, false, false)).hasMessageContaining("desactivada");
        assertThatCode(() -> politica.validarAperturaMesa(true, true, false)).doesNotThrowAnyException();
        assertThatThrownBy(() -> politica.validarAperturaTurno(true)).hasMessage("Ya hay un turno abierto");
        assertThatCode(() -> politica.validarAperturaTurno(false)).doesNotThrowAnyException();
    }
}
