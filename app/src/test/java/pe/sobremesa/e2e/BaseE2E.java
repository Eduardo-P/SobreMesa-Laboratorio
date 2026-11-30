package pe.sobremesa.e2e;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.TestInfo;
import org.junit.jupiter.api.extension.ExtendWith;
import org.openqa.selenium.By;
import org.openqa.selenium.OutputType;
import org.openqa.selenium.TakesScreenshot;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeOptions;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.flyway.autoconfigure.FlywayMigrationStrategy;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;

import pe.sobremesa.aplicacion.CatalogoServicio;
import pe.sobremesa.aplicacion.TurnoServicio;
import pe.sobremesa.dominio.modelo.Mesa;
import pe.sobremesa.dominio.modelo.Plato;
import pe.sobremesa.dominio.modelo.Rol;
import pe.sobremesa.infraestructura.persistencia.UsuarioRepositorio;

/**
 * Base de la suite Selenium (G09). Levanta la aplicación completa en el puerto 8081 con el perfil "test"
 * (base sobremesa_test), limpia y migra el esquema al iniciar y crea los datos que cada caso necesita.
 * Navegador: Chrome sin interfaz gráfica; con -Dnavegador.visible=true se ve en pantalla (demo).
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.DEFINED_PORT)
@ExtendWith(CapturaAlFallar.class)
@org.springframework.context.annotation.Import(BaseE2E.EsquemaLimpio.class)
abstract class BaseE2E {

    static final String BASE = "http://localhost:8081";
    static final String CLAVE_PERSONAL = "Prueba.2026";
    private static final AtomicInteger SECUENCIA = new AtomicInteger((int) (System.currentTimeMillis() / 1000 % 50_000) * 10);

    @Autowired
    CatalogoServicio catalogo;
    @Autowired
    TurnoServicio turnos;
    @Autowired
    UsuarioRepositorio usuarios;

    final List<WebDriver> navegadores = new ArrayList<>();
    WebDriver driver;
    String nombreCaso;

    /** Esquema limpio en cada ejecución de la suite: datos aislados y reproducibles. */
    @TestConfiguration
    static class EsquemaLimpio {
        @Bean
        FlywayMigrationStrategy limpiarYMigrar() {
            return (Flyway flyway) -> {
                flyway.clean();
                flyway.migrate();
            };
        }
    }

    @BeforeEach
    void prepararBase(TestInfo info) {
        nombreCaso = info.getTestMethod().map(m -> m.getName()).orElse("caso");
        CapturaAlFallar.registrar(this);
        crearUsuarioSiFalta("cajero_e2e", "Cajera de prueba", Rol.CAJERO);
        crearUsuarioSiFalta("mozo_e2e", "Mozo de prueba", Rol.MOZO);
        crearUsuarioSiFalta("admin_e2e", "Admin de prueba", Rol.ADMIN);
        if (turnos.turnoAbierto().isEmpty()) {
            turnos.abrir(catalogo.usuario("cajero_e2e"));
        }
        driver = nuevoNavegador();
    }

    @AfterEach
    void cerrarNavegadores() {
        navegadores.forEach(WebDriver::quit);
        navegadores.clear();
    }

    WebDriver nuevoNavegador() {
        ChromeOptions opciones = new ChromeOptions();
        if (!Boolean.getBoolean("navegador.visible")) {
            opciones.addArguments("--headless=new");
        }
        opciones.addArguments("--window-size=1200,900", "--lang=es-PE");
        WebDriver nuevo = new ChromeDriver(opciones);
        navegadores.add(nuevo);
        return nuevo;
    }

    // ---------- Datos propios de cada caso ----------

    /** Número de mesa que ningún otro caso usa. */
    int numeroLibre() {
        return SECUENCIA.incrementAndGet();
    }

    Mesa mesaNueva() {
        return catalogo.crearMesa(SECUENCIA.incrementAndGet(), 4);
    }

    Plato platoNuevo(String nombre, long centimos, boolean compartible) {
        return catalogo.crearPlato(nombre + " " + SECUENCIA.incrementAndGet(), "Pruebas", centimos, compartible);
    }

    private void crearUsuarioSiFalta(String username, String nombre, Rol rol) {
        if (!usuarios.existsByUsername(username)) {
            catalogo.crearUsuario(username, nombre, rol, CLAVE_PERSONAL);
        }
    }

    // ---------- Utilidades con esperas explícitas (sin Thread.sleep) ----------

    static WebDriverWait espera(WebDriver d) {
        return new WebDriverWait(d, Duration.ofSeconds(10));
    }

    static WebElement visible(WebDriver d, String id) {
        return espera(d).until(ExpectedConditions.visibilityOfElementLocated(By.id(id)));
    }

    /** Clic con espera explícita; reintenta si la página se recargó (paneles con recarga cada 5 s). */
    static void clic(WebDriver d, String id) {
        for (int intento = 1; ; intento++) {
            try {
                espera(d).until(ExpectedConditions.elementToBeClickable(By.id(id))).click();
                return;
            } catch (org.openqa.selenium.StaleElementReferenceException e) {
                if (intento == 3) {
                    throw e;
                }
            }
        }
    }

    static void escribir(WebDriver d, String id, String texto) {
        WebElement campo = visible(d, id);
        campo.clear();
        campo.sendKeys(texto);
    }

    static void esperarTexto(WebDriver d, String id, String texto) {
        espera(d).until(ExpectedConditions.textToBe(By.id(id), texto));
    }

    void iniciarSesion(WebDriver d, String usuario, String clave) {
        d.get(BASE + "/login");
        escribir(d, "login-usuario", usuario);
        escribir(d, "login-clave", clave);
        clic(d, "login-entrar");
        espera(d).until(ExpectedConditions.not(ExpectedConditions.urlToBe(BASE + "/login")));
    }

    void guardarCaptura(WebDriver d, String sufijo) {
        try {
            Path carpeta = Path.of("target", "e2e-capturas");
            Files.createDirectories(carpeta);
            byte[] png = ((TakesScreenshot) d).getScreenshotAs(OutputType.BYTES);
            Files.write(carpeta.resolve(getClass().getSimpleName() + "_" + nombreCaso + sufijo + ".png"), png);
        } catch (Exception e) {
            System.err.println("No se pudo guardar la captura: " + e.getMessage());
        }
    }
}
