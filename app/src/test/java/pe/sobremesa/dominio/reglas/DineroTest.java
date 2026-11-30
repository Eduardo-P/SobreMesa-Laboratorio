package pe.sobremesa.dominio.reglas;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Componente Dinero: aritmética en céntimos y formato (RNF-03). */
class DineroTest {

    @Test
    @DisplayName("PU-27 RNF-03: suma, resta, porcentaje y formato peruano en céntimos")
    void pu27_operaciones() {
        Dinero a = Dinero.de(1834);
        assertThat(a.sumar(Dinero.de(166)).centimos()).isEqualTo(2000);
        assertThat(a.restar(Dinero.de(1834)).esCero()).isTrue();
        assertThat(a.porcentaje(10)).isEqualTo(Dinero.de(183));
        assertThat(Dinero.de(5).porcentaje(10).centimos()).isEqualTo(1); // 0,5 céntimo sube
        assertThat(Dinero.de(123456).formato()).isEqualTo("S/ 1 234,56");
        assertThat(Dinero.formato(7)).isEqualTo("S/ 0,07");
        assertThat(Dinero.formato(-250)).isEqualTo("S/ -2,50");
        assertThat(a.compareTo(Dinero.de(1000))).isPositive();
        assertThat(a.esPositivo()).isTrue();
        assertThat(a.toString()).isEqualTo("S/ 18,34");
        assertThatThrownBy(() -> a.porcentaje(-1)).isInstanceOf(ReglaNegocioException.class);
        assertThatThrownBy(() -> Dinero.de(Long.MAX_VALUE).sumar(Dinero.de(1))).isInstanceOf(ArithmeticException.class);
    }
}
