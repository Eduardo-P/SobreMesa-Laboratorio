package pe.sobremesa.aplicacion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import pe.sobremesa.dominio.modelo.AsignacionItem;
import pe.sobremesa.dominio.modelo.Comensal;
import pe.sobremesa.dominio.modelo.Cuenta;
import pe.sobremesa.dominio.modelo.EstadoCuenta;
import pe.sobremesa.dominio.modelo.EstadoPago;
import pe.sobremesa.dominio.modelo.ItemCuenta;
import pe.sobremesa.dominio.modelo.MedioPago;
import pe.sobremesa.dominio.modelo.Mesa;
import pe.sobremesa.dominio.modelo.ModoDivision;
import pe.sobremesa.dominio.modelo.Pago;
import pe.sobremesa.dominio.modelo.Plato;
import pe.sobremesa.dominio.reglas.CalculadoraDivision;
import pe.sobremesa.dominio.reglas.ControlSaldo;
import pe.sobremesa.dominio.reglas.ParametrosNegocio;
import pe.sobremesa.dominio.reglas.PoliticaCuenta;
import pe.sobremesa.infraestructura.pasarela.PasarelaPago;
import pe.sobremesa.infraestructura.persistencia.AsignacionItemRepositorio;
import pe.sobremesa.infraestructura.persistencia.ComensalRepositorio;
import pe.sobremesa.infraestructura.persistencia.CuentaRepositorio;
import pe.sobremesa.infraestructura.persistencia.ItemCuentaRepositorio;
import pe.sobremesa.infraestructura.persistencia.PagoRepositorio;

/**
 * PU-21 RF-09: PagoServicio con dobles de prueba (Mockito). La pasarela y los repositorios se reemplazan
 * por dobles; no se usa base de datos ni red.
 */
class PagoServicioTest {

    private static final Instant AHORA = Instant.parse("2026-11-29T21:00:00Z");

    private CuentaRepositorio cuentas;
    private ComensalRepositorio comensales;
    private ItemCuentaRepositorio items;
    private AsignacionItemRepositorio asignaciones;
    private PagoRepositorio pagos;
    private DivisionServicio division;
    private PasarelaPago pasarela;
    private BitacoraServicio bitacora;
    private PagoServicio servicio;

    private Cuenta cuenta;
    private Comensal lucia;
    private AsignacionItem marca;
    private final List<Pago> guardados = new ArrayList<>();

    @BeforeEach
    void preparar() {
        cuentas = mock(CuentaRepositorio.class);
        comensales = mock(ComensalRepositorio.class);
        items = mock(ItemCuentaRepositorio.class);
        asignaciones = mock(AsignacionItemRepositorio.class);
        pagos = mock(PagoRepositorio.class);
        division = mock(DivisionServicio.class);
        pasarela = mock(PasarelaPago.class);
        bitacora = mock(BitacoraServicio.class);
        ParametrosNegocio parametros = ParametrosNegocio.porDefecto();
        servicio = new PagoServicio(cuentas, comensales, items, asignaciones, pagos, division,
                new CalculadoraDivision(parametros), new ControlSaldo(), new PoliticaCuenta(parametros), parametros,
                pasarela, bitacora, Clock.fixed(AHORA, ZoneOffset.UTC));

        Mesa mesa = new Mesa(7, 4, "t".repeat(43));
        cuenta = new Cuenta(mesa, null, null, AHORA);
        ReflectionTestUtils.setField(cuenta, "id", 100L);
        cuenta.setEstado(EstadoCuenta.EN_DIVISION);
        cuenta.setModoDivision(ModoDivision.CONSUMO);
        cuenta.setTotalCentimos(8100);
        lucia = new Comensal(cuenta, "Lucía", 1, AHORA);
        ReflectionTestUtils.setField(lucia, "id", 1L);
        ItemCuenta menu = new ItemCuenta(cuenta, new Plato("Menú ejecutivo", "Platos", 1830, false));
        marca = new AsignacionItem(menu, lucia);

        when(comensales.findById(1L)).thenReturn(Optional.of(lucia));
        when(cuentas.bloquear(100L)).thenReturn(Optional.of(cuenta));
        when(pagos.findByCuentaIdOrderByIdAsc(100L)).thenAnswer(inv -> List.copyOf(guardados));
        when(pagos.save(any(Pago.class))).thenAnswer(inv -> {
            Pago p = inv.getArgument(0);
            ReflectionTestUtils.setField(p, "id", 500L + guardados.size());
            guardados.add(p);
            return p;
        });
        when(asignaciones.findByComensalId(1L)).thenReturn(List.of(marca));
        when(division.estado(1L)).thenReturn(new DivisionServicio.EstadoComensal(100L, 7, "EN_DIVISION", "CONSUMO", null,
                0, 8100, 8100, 1830, 1830, 0, "Lucía", true, false, List.of(), List.of(new DivisionServicio.ComensalEstado("Lucía", "PENDIENTE"))));
    }

    @Test
    @DisplayName("PU-21 RF-09: con la pasarela que rechaza, el pago queda RECHAZADO, el saldo no cambia y se descongelan las marcas")
    void pu21_pasarelaRechaza() {
        when(pasarela.cobrar(anyLong(), any(), eq("000000")))
                .thenReturn(new PasarelaPago.ResultadoCobro(false, null, "rechazado"));

        Pago pago = servicio.pagar(1L, MedioPago.PASARELA, 0, null, "000000");

        assertThat(pago.getEstado()).isEqualTo(EstadoPago.RECHAZADO);
        assertThat(pago.getMontoCentimos()).isEqualTo(1830);
        assertThat(cuenta.getEstado()).isEqualTo(EstadoCuenta.EN_DIVISION);
        assertThat(new ControlSaldo().saldo(8100, guardados.stream().map(PagoServicio::vista).toList())).isEqualTo(8100);
        assertThat(marca.isCongelada()).isFalse();
        verify(pasarela).cobrar(1830, "CTA-100-P500", "000000");
    }

    @Test
    @DisplayName("PU-21b RF-09: con la pasarela que aprueba, el pago queda APROBADO con propina aparte y las marcas congeladas")
    void pu21b_pasarelaAprueba() {
        when(pasarela.cobrar(anyLong(), any(), any()))
                .thenReturn(new PasarelaPago.ResultadoCobro(true, "SIM-00000001", "ok"));

        Pago pago = servicio.pagar(1L, MedioPago.PASARELA, 10, null, "123456");

        assertThat(pago.getEstado()).isEqualTo(EstadoPago.APROBADO);
        assertThat(pago.getPropinaCentimos()).isEqualTo(180);
        assertThat(pago.getReferencia()).isEqualTo("SIM-00000001");
        assertThat(cuenta.getEstado()).isEqualTo(EstadoCuenta.EN_PAGO);
        assertThat(marca.isCongelada()).isTrue();
        verify(pasarela).cobrar(1830 + 180, "CTA-100-P500", "123456");
    }

    @Test
    @DisplayName("PU-21c RF-10: un pago en efectivo queda POR_CONFIRMAR, no llama a la pasarela y no reduce el saldo")
    void pu21c_efectivoPorConfirmar() {
        Pago pago = servicio.pagar(1L, MedioPago.EFECTIVO, 0, null, null);

        assertThat(pago.getEstado()).isEqualTo(EstadoPago.POR_CONFIRMAR);
        assertThat(cuenta.getEstado()).isEqualTo(EstadoCuenta.EN_PAGO);
        assertThat(new ControlSaldo().saldo(8100, guardados.stream().map(PagoServicio::vista).toList())).isEqualTo(8100);
        org.mockito.Mockito.verifyNoInteractions(pasarela);
    }
}
