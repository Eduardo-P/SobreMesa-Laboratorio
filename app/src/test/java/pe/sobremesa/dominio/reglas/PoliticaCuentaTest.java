package pe.sobremesa.dominio.reglas;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import pe.sobremesa.dominio.modelo.EstadoCuenta;
import pe.sobremesa.dominio.modelo.ModoDivision;
import pe.sobremesa.dominio.reglas.PoliticaCuenta.IntentosPin;
import pe.sobremesa.dominio.reglas.PoliticaCuenta.MarcaVista;

/** Componente PoliticaCuenta: RN-02, RN-06, RN-07, RN-08, RN-11, RN-12, RN-15, RN-16. */
class PoliticaCuentaTest {

    private static final Instant T0 = Instant.parse("2026-11-29T20:00:00Z");
    private final PoliticaCuenta politica = new PoliticaCuenta(ParametrosNegocio.porDefecto());

    @Test
    @DisplayName("PU-15 RF-07: marcar un ítem no compartible ya tomado se rechaza con el alias del dueño")
    void pu15_duenoUnico() {
        List<MarcaVista> marcas = List.of(new MarcaVista(1, "Lucía", false));
        assertThatThrownBy(() -> politica.validarMarca(EstadoCuenta.EN_DIVISION, ModoDivision.CONSUMO, false, marcas, 2))
                .isInstanceOf(ReglaNegocioException.class)
                .hasMessage("Este ítem ya fue tomado por Lucía");
        // un compartible admite varios comensales
        assertThatCode(() -> politica.validarMarca(EstadoCuenta.EN_DIVISION, ModoDivision.CONSUMO, true, marcas, 2))
                .doesNotThrowAnyException();
        // no se marca dos veces el mismo ítem
        assertThatThrownBy(() -> politica.validarMarca(EstadoCuenta.EN_DIVISION, ModoDivision.CONSUMO, true, marcas, 1))
                .isInstanceOf(ReglaNegocioException.class);
    }

    @Test
    @DisplayName("PU-16 RF-07: el modo solo cambia sin pagos iniciados")
    void pu16_cambioDeModo() {
        assertThatThrownBy(() -> politica.validarCambioModo(EstadoCuenta.EN_PAGO, true))
                .isInstanceOf(ReglaNegocioException.class)
                .hasMessageContaining("pagos iniciados");
        assertThatCode(() -> politica.validarCambioModo(EstadoCuenta.EN_DIVISION, false)).doesNotThrowAnyException();
        assertThatThrownBy(() -> politica.validarCambioModo(EstadoCuenta.ABIERTA, false))
                .isInstanceOf(ReglaNegocioException.class);
    }

    @Test
    @DisplayName("PU-17 RF-09: un ítem con marca congelada no admite marcas ni desmarcas; descongelado sí")
    void pu17_congelamiento() {
        List<MarcaVista> congeladas = List.of(new MarcaVista(1, "Lucía", true));
        assertThatThrownBy(() -> politica.validarMarca(EstadoCuenta.EN_PAGO, ModoDivision.CONSUMO, true, congeladas, 2))
                .isInstanceOf(ReglaNegocioException.class)
                .hasMessageContaining("incluido en un pago");
        assertThatThrownBy(() -> politica.validarDesmarca(EstadoCuenta.EN_PAGO, ModoDivision.CONSUMO, congeladas, 1))
                .isInstanceOf(ReglaNegocioException.class);
        // tras el rechazo del pago, las marcas se descongelan
        List<MarcaVista> descongeladas = List.of(new MarcaVista(1, "Lucía", false));
        assertThatCode(() -> politica.validarDesmarca(EstadoCuenta.EN_DIVISION, ModoDivision.CONSUMO, descongeladas, 1))
                .doesNotThrowAnyException();
        assertThatCode(() -> politica.validarMarca(EstadoCuenta.EN_DIVISION, ModoDivision.CONSUMO, true, descongeladas, 2))
                .doesNotThrowAnyException();
    }

    @Test
    @DisplayName("PU-18 RF-14: 10 min 0 s sin actividad no alerta; 10 min 1 s sí")
    void pu18_inactividad() {
        Instant ultima = T0;
        assertThat(politica.tieneAlertaInactividad(EstadoCuenta.EN_PAGO, ultima, T0.plus(Duration.ofMinutes(10))))
                .isFalse();
        assertThat(politica.tieneAlertaInactividad(EstadoCuenta.EN_PAGO, ultima, T0.plusSeconds(601))).isTrue();
        assertThat(politica.tieneAlertaInactividad(EstadoCuenta.EN_DIVISION, ultima, T0.plusSeconds(601))).isTrue();
        // una cuenta abierta (tomando pedido) no alerta
        assertThat(politica.tieneAlertaInactividad(EstadoCuenta.ABIERTA, ultima, T0.plusSeconds(3600))).isFalse();
    }

    @ParameterizedTest(name = "PU-19 RF-06: estado {0}")
    @EnumSource(EstadoCuenta.class)
    @DisplayName("PU-19 RF-06: solo se entra por el QR con la cuenta EN_DIVISION o EN_PAGO")
    void pu19_accesoSegunEstado(EstadoCuenta estado) {
        boolean esperado = estado == EstadoCuenta.EN_DIVISION || estado == EstadoCuenta.EN_PAGO;
        assertThat(politica.admiteAcceso(estado)).isEqualTo(esperado);
    }

    @Test
    @DisplayName("PU-19 RNF-02: 5 PIN incorrectos bloquean la sesión 5 minutos")
    void pu19_bloqueoPin() {
        IntentosPin intentos = IntentosPin.ninguno();
        for (int i = 1; i <= 4; i++) {
            intentos = politica.registrarFalloPin(intentos, T0);
            assertThat(politica.estaBloqueado(intentos, T0)).as("intento %d", i).isFalse();
        }
        intentos = politica.registrarFalloPin(intentos, T0);
        assertThat(politica.estaBloqueado(intentos, T0)).isTrue();
        assertThat(politica.estaBloqueado(intentos, T0.plusSeconds(299))).isTrue();
        assertThat(politica.estaBloqueado(intentos, T0.plusSeconds(300))).isFalse();
    }

    @Test
    @DisplayName("PU-22 RF-06: el alias tiene de 2 a 20 caracteres y no se repite en la mesa")
    void pu22_alias() {
        assertThat(politica.validarAlias("  Ana ", List.of("Lucía"))).isEqualTo("Ana");
        assertThatThrownBy(() -> politica.validarAlias("A", List.of())).isInstanceOf(ReglaNegocioException.class);
        assertThatThrownBy(() -> politica.validarAlias("x".repeat(21), List.of())).isInstanceOf(ReglaNegocioException.class);
        assertThatThrownBy(() -> politica.validarAlias("lucía", List.of("Lucía")))
                .isInstanceOf(ReglaNegocioException.class)
                .hasMessageContaining("ya está en uso");
    }

    @Test
    @DisplayName("PU-23 RF-13: corregir exige cuenta en división sin pagos y con motivo; anular exige no tener pagos válidos")
    void pu23_correccionYAnulacion() {
        assertThatCode(() -> politica.validarCorreccion(EstadoCuenta.EN_DIVISION, false, "Plato devuelto"))
                .doesNotThrowAnyException();
        assertThatThrownBy(() -> politica.validarCorreccion(EstadoCuenta.EN_DIVISION, false, " "))
                .hasMessageContaining("motivo");
        assertThatThrownBy(() -> politica.validarCorreccion(EstadoCuenta.EN_DIVISION, true, "Plato devuelto"))
                .hasMessageContaining("pagos iniciados");
        assertThatThrownBy(() -> politica.validarCorreccion(EstadoCuenta.ABIERTA, false, "Plato devuelto"))
                .isInstanceOf(ReglaNegocioException.class);
        assertThatCode(() -> politica.validarAnulacion(EstadoCuenta.ABIERTA, false, "Mesa se retiró"))
                .doesNotThrowAnyException();
        assertThatThrownBy(() -> politica.validarAnulacion(EstadoCuenta.EN_DIVISION, true, "Mesa se retiró"))
                .hasMessageContaining("pagos válidos");
        assertThatThrownBy(() -> politica.validarAnulacion(EstadoCuenta.PAGADA, false, "Mesa se retiró"))
                .isInstanceOf(ReglaNegocioException.class);
    }

    @Test
    @DisplayName("PU-24 RF-05, RF-11: el pedido solo se edita ABIERTA; se pide la cuenta con ítems; se cierra solo PAGADA")
    void pu24_cicloDeVida() {
        assertThatCode(() -> politica.validarPedirCuenta(EstadoCuenta.ABIERTA, 3)).doesNotThrowAnyException();
        assertThatThrownBy(() -> politica.validarPedirCuenta(EstadoCuenta.ABIERTA, 0)).hasMessageContaining("sin ítems");
        assertThatThrownBy(() -> politica.validarEdicionPedido(EstadoCuenta.EN_DIVISION)).isInstanceOf(ReglaNegocioException.class);
        assertThatCode(() -> politica.validarCierre(EstadoCuenta.PAGADA)).doesNotThrowAnyException();
        assertThatThrownBy(() -> politica.validarCierre(EstadoCuenta.EN_PAGO)).hasMessageContaining("pagada");
    }

    @Test
    @DisplayName("PU-25 RF-08: repartir lo que falta solo en modo consumo y si alguien no pagó")
    void pu25_repartirRestante() {
        assertThatCode(() -> politica.validarRepartirRestante(EstadoCuenta.EN_PAGO, ModoDivision.CONSUMO, 1))
                .doesNotThrowAnyException();
        assertThatThrownBy(() -> politica.validarRepartirRestante(EstadoCuenta.EN_PAGO, ModoDivision.CONSUMO, 0))
                .hasMessageContaining("Todos los comensales ya pagaron");
        assertThatThrownBy(() -> politica.validarRepartirRestante(EstadoCuenta.EN_DIVISION, ModoDivision.IGUALES, 2))
                .hasMessageContaining("Cada uno lo suyo");
    }
}
