package pe.sobremesa.e2e;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.openqa.selenium.support.ui.ExpectedConditions;

/** Acceso del personal: RF-01, RF-02, RNF-02. */
class AccesoIT extends BaseE2E {

    @Test
    @DisplayName("CS-01 RF-01 Acceso correcto: el mozo inicia sesión y ve el panel de mesas")
    void cs01_accesoCorrecto() {
        iniciarSesion(driver, "mozo_e2e", CLAVE_PERSONAL);
        espera(driver).until(ExpectedConditions.urlToBe(BASE + "/mozo/mesas"));
        assertThat(visible(driver, "s02").getText()).contains("Panel de mesas");
        assertThat(visible(driver, "sesion-usuario").getText()).isEqualTo("mozo_e2e");
        guardarCaptura(driver, "");
    }

    @Test
    @DisplayName("CS-02 RF-01 Credenciales inválidas: mensaje de error y sigue en /login")
    void cs02_credencialesInvalidas() {
        iniciarSesion(driver, "mozo_e2e", "clave-equivocada");
        assertThat(visible(driver, "login-error").getText()).isEqualTo("Usuario o contraseña incorrectos");
        assertThat(driver.getCurrentUrl()).startsWith(BASE + "/login");
        guardarCaptura(driver, "");
    }

    @Test
    @DisplayName("CS-03 RF-02 Restricción por rol: el mozo que abre /admin/platos recibe 403 y no ve opciones de admin")
    void cs03_restriccionPorRol() {
        iniciarSesion(driver, "mozo_e2e", CLAVE_PERSONAL);
        espera(driver).until(ExpectedConditions.urlToBe(BASE + "/mozo/mesas"));
        assertThat(driver.findElements(org.openqa.selenium.By.id("nav-carta"))).isEmpty();
        driver.get(BASE + "/admin/platos");
        assertThat(visible(driver, "error-titulo").getText()).contains("403");
        driver.get(BASE + "/caja");
        assertThat(visible(driver, "error-titulo").getText()).contains("403");
        guardarCaptura(driver, "");
    }

    @Test
    @DisplayName("CS-09 RF-01 Cierre de sesión: tras salir, /mozo/mesas redirige a /login")
    void cs09_cierreDeSesion() {
        iniciarSesion(driver, "mozo_e2e", CLAVE_PERSONAL);
        espera(driver).until(ExpectedConditions.urlToBe(BASE + "/mozo/mesas"));
        clic(driver, "sesion-salir");
        visible(driver, "login-salida");
        driver.navigate().back();
        driver.get(BASE + "/mozo/mesas");
        espera(driver).until(ExpectedConditions.urlContains("/login"));
        assertThat(driver.findElements(org.openqa.selenium.By.id("s02"))).isEmpty();
        guardarCaptura(driver, "");
    }
}
