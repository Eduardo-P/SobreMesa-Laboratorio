package pe.sobremesa.dominio.reglas;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import pe.sobremesa.dominio.reglas.CalculadoraDivision.ItemDivision;
import pe.sobremesa.dominio.reglas.CalculadoraDivision.RepartoConsumo;

/** Componente CalculadoraDivision: RN-01, RN-03, RN-05 (RF-07, RF-08, RNF-03). */
class CalculadoraDivisionTest {

    private CalculadoraDivision calculadora;

    @BeforeEach
    void preparar() {
        calculadora = new CalculadoraDivision(ParametrosNegocio.porDefecto());
    }

    @Test
    @DisplayName("PU-01 RF-08: un ítem de S/ 10,00 entre 2 comensales da 5,00 y 5,00")
    void pu01_prorrateoExacto() {
        assertThat(calculadora.prorratear(1000, 2)).containsExactly(500L, 500L);
    }

    @Test
    @DisplayName("PU-02 RF-08: un ítem de S/ 10,00 entre 3 da 3,40 · 3,30 · 3,30 por orden de ingreso (RN-17)")
    void pu02_prorrateoConResiduo() {
        assertThat(calculadora.prorratear(1000, 3)).containsExactly(340L, 330L, 330L);
        assertThat(calculadora.prorratear(2550, 4)).containsExactly(640L, 640L, 640L, 630L);

        // Los 10 céntimos extra van al primero en ingresar aunque haya marcado después
        List<ItemDivision> items = List.of(new ItemDivision(1, 1000, true, List.of(30L, 10L, 20L)));
        RepartoConsumo reparto = calculadora.repartirPorConsumo(items, List.of(10L, 20L, 30L));
        assertThat(reparto.parteDe(10L)).isEqualTo(340);
        assertThat(reparto.parteDe(20L)).isEqualTo(330);
        assertThat(reparto.parteDe(30L)).isEqualTo(330);
    }

    @Test
    @DisplayName("PU-03 RF-08: un ítem con un solo comensal se cobra completo y lo no marcado queda aparte")
    void pu03_unSoloComensal() {
        List<ItemDivision> items = List.of(
                new ItemDivision(1, 1500, false, List.of(10L)),
                new ItemDivision(2, 2800, true, List.of()));
        RepartoConsumo reparto = calculadora.repartirPorConsumo(items, List.of(10L, 20L));
        assertThat(reparto.parteDe(10L)).isEqualTo(1500);
        assertThat(reparto.parteDe(20L)).isZero();
        assertThat(reparto.sinAsignarCentimos()).isEqualTo(2800);
    }

    @Test
    @DisplayName("PU-04 RF-08: repartir entre cero comensales o con un comensal ajeno lanza excepción")
    void pu04_sinComensales() {
        assertThatThrownBy(() -> calculadora.prorratear(1000, 0))
                .isInstanceOf(ReglaNegocioException.class)
                .hasMessageContaining("al menos un comensal");
        List<ItemDivision> items = List.of(new ItemDivision(1, 1000, true, List.of(99L)));
        assertThatThrownBy(() -> calculadora.repartirPorConsumo(items, List.of(10L)))
                .isInstanceOf(ReglaNegocioException.class)
                .hasMessageContaining("no pertenece");
    }

    @Test
    @DisplayName("PU-05 RF-08: S/ 100,00 en 3 partes iguales da 33,40 · 33,30 · 33,30")
    void pu05_partesIguales() {
        assertThat(calculadora.partesIguales(10000, 3)).containsExactly(3340L, 3330L, 3330L);
        assertThat(calculadora.montoDePartes(10000, 3, 0, 1)).isEqualTo(3340);
        assertThat(calculadora.montoDePartes(10000, 3, 1, 2)).isEqualTo(6660);
    }

    @ParameterizedTest(name = "PU-06 RF-07: {0} partes está fuera del rango 2..20")
    @ValueSource(ints = {1, 21, 0, -3})
    @DisplayName("PU-06 RF-07: número de partes fuera de 2..20 lanza excepción")
    void pu06_limitesPartesInvalidos(int partes) {
        assertThatThrownBy(() -> calculadora.partesIguales(10000, partes))
                .isInstanceOf(ReglaNegocioException.class)
                .hasMessageContaining("entre 2 y 20");
    }

    @Test
    @DisplayName("PU-06 RF-07: los límites 2 y 20 partes se aceptan")
    void pu06_limitesPartesValidos() {
        assertThat(calculadora.partesIguales(10000, 2)).hasSize(2);
        assertThat(calculadora.partesIguales(10000, 20)).hasSize(20).allMatch(v -> v == 500L);
    }

    @Test
    @DisplayName("PU-07 RF-08: propina 10 % de 33,40 = 3,30; 5 % de 33,30 = 1,60; 0 % = 0 (hacia abajo a S/ 0,10)")
    void pu07_propinaRedondeo() {
        assertThat(calculadora.propina(3340, 10)).isEqualTo(330);
        assertThat(calculadora.propina(3330, 5)).isEqualTo(160);
        assertThat(calculadora.propina(3330, 0)).isZero();
        assertThat(calculadora.propina(1830, 10)).isEqualTo(180);
        assertThat(calculadora.propina(330, 5)).isEqualTo(10);
    }

    @Test
    @DisplayName("PU-08 RF-08: una propina de 7 % no está permitida")
    void pu08_propinaNoPermitida() {
        assertThatThrownBy(() -> calculadora.propina(3330, 7))
                .isInstanceOf(ReglaNegocioException.class)
                .hasMessageContaining("7 %");
    }

    @Test
    @DisplayName("PU-09 RNF-03: en 1 000 cuentas al azar (semilla 42) la suma de partes más lo no marcado es el total y cada parte es múltiplo de S/ 0,10")
    void pu09_exactitudAleatoria() {
        Random azar = new Random(42);
        for (int cuenta = 0; cuenta < 1000; cuenta++) {
            int comensales = 1 + azar.nextInt(8);
            List<Long> orden = new ArrayList<>();
            for (long c = 1; c <= comensales; c++) {
                orden.add(c);
            }
            List<ItemDivision> items = new ArrayList<>();
            long total = 0;
            int numeroItems = 1 + azar.nextInt(12);
            for (int i = 0; i < numeroItems; i++) {
                long precio = 10L * (1 + azar.nextInt(2000));
                total += precio;
                List<Long> marcas = new ArrayList<>();
                for (Long c : orden) {
                    if (azar.nextInt(3) == 0) {
                        marcas.add(c);
                    }
                }
                items.add(new ItemDivision(i, precio, marcas.size() > 1, marcas));
            }
            RepartoConsumo reparto = calculadora.repartirPorConsumo(items, orden);
            assertThat(reparto.sumaPartes() + reparto.sinAsignarCentimos())
                    .as("cuenta %d", cuenta).isEqualTo(total);
            assertThat(reparto.partes().values()).as("cuenta %d", cuenta).allMatch(p -> p % 10 == 0);

            int partes = 2 + azar.nextInt(19);
            assertThat(calculadora.partesIguales(total, partes).stream().mapToLong(Long::longValue).sum())
                    .as("partes iguales de la cuenta %d", cuenta).isEqualTo(total);
        }
    }

    @Test
    @DisplayName("PU-14 RF-09: no se pueden pagar más partes de las que quedan")
    void pu14_masPartesDeLasQueQuedan() {
        assertThatThrownBy(() -> calculadora.montoDePartes(10000, 3, 2, 2))
                .isInstanceOf(ReglaNegocioException.class)
                .hasMessageContaining("Solo quedan 1 partes");
        assertThatThrownBy(() -> calculadora.montoDePartes(10000, 3, 0, 0))
                .isInstanceOf(ReglaNegocioException.class);
        assertThat(calculadora.montoDePartes(10000, 3, 2, 1)).isEqualTo(3330);
    }

    @Test
    @DisplayName("PU-29 RN-17: un precio que no es múltiplo de S/ 0,10 se rechaza")
    void pu29_precioNoMultiplo() {
        assertThatThrownBy(() -> calculadora.validarPrecio(1855))
                .isInstanceOf(ReglaNegocioException.class)
                .hasMessageContaining("múltiplo de S/ 0,10");
        assertThatThrownBy(() -> calculadora.prorratear(1005, 2))
                .isInstanceOf(ReglaNegocioException.class);
        calculadora.validarPrecio(1850);
    }

    @Test
    @DisplayName("PU-30 RN-17: con unidad de cobro de 1 céntimo se recupera el reparto anterior (3,34 · 3,33 · 3,33)")
    void pu30_unidadConfigurable() {
        ParametrosNegocio base = ParametrosNegocio.porDefecto();
        CalculadoraDivision alCentimo = new CalculadoraDivision(new ParametrosNegocio(base.propinasPermitidas(),
                base.minutosInactividad(), base.intentosPin(), base.minutosBloqueoPin(), base.partesMinimas(),
                base.partesMaximas(), 1));
        assertThat(alCentimo.prorratear(1000, 3)).containsExactly(334L, 333L, 333L);
        assertThat(alCentimo.propina(3330, 5)).isEqualTo(166);
        assertThatThrownBy(() -> new ParametrosNegocio(base.propinasPermitidas(), 10, 5, 5, 2, 20, 7))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
