package pe.sobremesa.e2e;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.openqa.selenium.By;

/** Proceso P1, carta: RF-03. */
class CartaIT extends BaseE2E {

    @Test
    @DisplayName("CS-04 RF-03 Registro válido: el admin crea un plato y aparece en la carta")
    void cs04_registroValido() {
        String nombre = "Causa limeña " + System.nanoTime() % 100000;
        iniciarSesion(driver, "admin_e2e", CLAVE_PERSONAL);
        visible(driver, "s06");
        escribir(driver, "plato-nombre", nombre);
        escribir(driver, "plato-categoria", "Entradas");
        escribir(driver, "plato-precio", "18,50");
        clic(driver, "plato-guardar");
        assertThat(visible(driver, "aviso-ok").getText()).contains(nombre);
        assertThat(driver.findElements(By.xpath("//td[@class='plato-nombre-celda' and text()='" + nombre + "']"))).hasSize(1);
        assertThat(driver.findElement(By.xpath("//td[text()='" + nombre + "']/following-sibling::td[2]")).getText())
                .isEqualTo("S/ 18,50");
        guardarCaptura(driver, "");
    }

    @Test
    @DisplayName("CS-05 RF-03 Datos inválidos: un plato con precio -5 o 18,55 muestra el mensaje y no se crea")
    void cs05_datosInvalidos() {
        String nombre = "Plato inválido " + System.nanoTime() % 100000;
        iniciarSesion(driver, "admin_e2e", CLAVE_PERSONAL);
        visible(driver, "s06");
        escribir(driver, "plato-nombre", nombre);
        escribir(driver, "plato-categoria", "Platos");
        escribir(driver, "plato-precio", "-5");
        clic(driver, "plato-guardar");
        assertThat(visible(driver, "plato-error-precio").getText()).isEqualTo("El precio debe ser mayor que cero");
        assertThat(driver.findElements(By.xpath("//td[text()='" + nombre + "']"))).isEmpty();
        // RN-17 (CC-03): un precio que no se puede pagar con monedas en circulación tampoco se acepta
        escribir(driver, "plato-nombre", nombre);
        escribir(driver, "plato-categoria", "Platos");
        escribir(driver, "plato-precio", "18,55");
        clic(driver, "plato-guardar");
        assertThat(visible(driver, "plato-error-precio").getText()).isEqualTo("El precio debe ser múltiplo de S/ 0,10");
        assertThat(driver.findElements(By.xpath("//td[text()='" + nombre + "']"))).isEmpty();
        guardarCaptura(driver, "");
    }
}
