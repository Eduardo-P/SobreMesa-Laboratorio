package pe.sobremesa.e2e;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.support.ui.ExpectedConditions;

import pe.sobremesa.dominio.modelo.Mesa;
import pe.sobremesa.dominio.modelo.Plato;
import pe.sobremesa.infraestructura.qr.GeneradorQr;

/** Procesos P2 a P5: RF-05 a RF-11, RF-13, RNF-02. */
class CuentaIT extends BaseE2E {

    @org.springframework.beans.factory.annotation.Autowired
    GeneradorQr qr;

    @Test
    @DisplayName("CS-06 RF-05 RF-06 Registro válido: el mozo abre la mesa, agrega 3 ítems y pide la cuenta; ve el PIN y 'Dividiendo'")
    void cs06_pedidoYPin() {
        Mesa mesa = mesaNueva();
        Plato lomo = platoNuevo("Lomo", 2800, false);
        Plato jarra = platoNuevo("Jarra", 1000, true);
        iniciarSesion(driver, "mozo_e2e", CLAVE_PERSONAL);
        Paginas.Pedido pedido = new Paginas.Pedido(driver).abrirMesa(mesa.getNumero());
        assertThat(pedido.estado()).isEqualTo("Tomando pedido");
        pedido.agregar(lomo.getNombre(), 2).agregar(jarra.getNombre(), 1);
        assertThat(visible(driver, "pedido-total").getText()).isEqualTo("S/ 66,00");
        String pin = pedido.pedirCuenta();
        assertThat(pin).matches("\\d{4}");
        assertThat(pedido.estado()).isEqualTo("Dividiendo");
        assertThat(driver.findElements(By.id("pedido-agregar"))).isEmpty();
        guardarCaptura(driver, "");
    }

    @Test
    @DisplayName("CS-07 RF-07 RF-08 Consulta: el comensal entra con alias y PIN, marca 2 ítems y 'Mi parte' muestra 18,40")
    void cs07_consultaMiParte() {
        Mesa mesa = mesaNueva();
        Plato menu = platoNuevo("Menu", 1500, false);
        Plato jarra = platoNuevo("Jarra", 1000, true);
        iniciarSesion(driver, "mozo_e2e", CLAVE_PERSONAL);
        String pin = new Paginas.Pedido(driver).abrirMesa(mesa.getNumero())
                .agregar(menu.getNombre(), 1).agregar(jarra.getNombre(), 1).pedirCuenta();
        String enlace = qr.enlaceMesa(mesa.getTokenQr());

        Paginas.Comensal lucia = new Paginas.Comensal(nuevoNavegador()).entrar(enlace, "Lucía", pin).cadaUnoLoSuyo();
        Paginas.Comensal diego = new Paginas.Comensal(nuevoNavegador()).entrar(enlace, "Diego", pin);
        Paginas.Comensal ana = new Paginas.Comensal(nuevoNavegador()).entrar(enlace, "Ana", pin);
        lucia.marcar(menu.getNombre()).marcar(jarra.getNombre());
        diego.marcar(jarra.getNombre());
        ana.marcar(jarra.getNombre());
        // la parte de Lucía se actualiza por sondeo: 15,00 + 3,40 (primera en ingresar, RN-01 y RN-17)
        esperarTexto(lucia.d(), "cuenta-mi-parte", "S/ 18,40");
        esperarTexto(diego.d(), "cuenta-mi-parte", "S/ 3,30");
        esperarTexto(ana.d(), "cuenta-saldo", "S/ 25,00");
        // RN-02: el menú (no compartible) ya es de Lucía; Diego no puede marcarlo
        WebDriver d = diego.d();
        d.navigate().refresh();
        espera(d).until(ExpectedConditions.presenceOfElementLocated(By.cssSelector("button[id^=item-marcar-]")));
        String idMenu = d.findElement(By.xpath("//div[@class='nom' and starts-with(normalize-space(.), '"
                + menu.getNombre() + "')]/ancestor::div[contains(@class,'item')]")).getDomAttribute("id").replace("item-", "");
        assertThat(d.findElement(By.id("item-marcar-" + idMenu)).isEnabled()).isFalse();
        assertThat(d.findElement(By.id("item-quien-" + idMenu)).getText()).isEqualTo("Lucía");
        guardarCaptura(lucia.d(), "_lucia");
    }

    @Test
    @DisplayName("CS-08 RF-09 RF-10 RF-11 Cambio de estado: dos comensales pagan (uno en línea, otro en efectivo confirmado); la cuenta pasa a PAGADA y el cajero la cierra")
    void cs08_cambioDeEstado() {
        Mesa mesa = mesaNueva();
        Plato menu = platoNuevo("Menu", 1500, false);
        Plato jarra = platoNuevo("Jarra", 1000, true);
        iniciarSesion(driver, "cajero_e2e", CLAVE_PERSONAL);
        Paginas.Pedido pedido = new Paginas.Pedido(driver).abrirMesa(mesa.getNumero());
        String pin = pedido.agregar(menu.getNombre(), 1).agregar(jarra.getNombre(), 1).pedirCuenta();
        String urlCuenta = driver.getCurrentUrl();
        String enlace = qr.enlaceMesa(mesa.getTokenQr());

        Paginas.Comensal lucia = new Paginas.Comensal(nuevoNavegador()).entrar(enlace, "Lucía", pin).cadaUnoLoSuyo();
        Paginas.Comensal diego = new Paginas.Comensal(nuevoNavegador()).entrar(enlace, "Diego", pin);
        lucia.marcar(menu.getNombre()).marcar(jarra.getNombre());
        diego.marcar(jarra.getNombre());
        esperarTexto(lucia.d(), "cuenta-mi-parte", "S/ 20,00");

        // Lucía: un rechazo con el código de prueba y luego un pago aprobado
        lucia.pagarEnLinea("000000");
        assertThat(visible(lucia.d(), "pago-error").getText()).contains("rechazó");
        clic(lucia.d(), "pago-continuar");
        clic(lucia.d(), "pasarela-autorizar");
        assertThat(visible(lucia.d(), "constancia-monto").getText()).isEqualTo("S/ 20,00");
        assertThat(visible(lucia.d(), "constancia-saldo").getText()).isEqualTo("S/ 5,00");

        // Diego paga en efectivo: queda por confirmar y no reduce el saldo
        diego.d().get(BASE + "/c/cuenta");
        esperarTexto(diego.d(), "cuenta-mi-parte", "S/ 5,00");
        diego.pagarEnEfectivo();
        assertThat(visible(diego.d(), "constancia-saldo").getText()).isEqualTo("S/ 5,00");

        // El cajero confirma el efectivo: la cuenta pasa a Pagada
        driver.get(urlCuenta);
        espera(driver).until(ExpectedConditions.presenceOfElementLocated(By.cssSelector("button[id^=pago-confirmar-]"))).click();
        esperarTexto(driver, "pedido-estado", "Pagada");
        assertThat(visible(driver, "pedido-saldo").getText()).isEqualTo("S/ 0,00");
        lucia.d().get(BASE + "/c/cuenta");
        esperarTexto(lucia.d(), "cuenta-saldo", "S/ 0,00");
        assertThat(visible(lucia.d(), "cuenta-pagada").isDisplayed()).isTrue();

        // Cierra la cuenta y la mesa queda libre
        driver.get(BASE + "/caja");
        clic(driver, "caja-cerrar-" + mesa.getNumero());
        assertThat(visible(driver, "aviso-ok").getText()).contains("mesa quedó libre");
        driver.get(BASE + "/mozo/mesas");
        assertThat(visible(driver, "mesa-estado-" + mesa.getNumero()).getText()).isEqualTo("Libre");
        guardarCaptura(driver, "");
    }

    @Test
    @DisplayName("CS-11 RF-11 (CC-01): todos ven quién pagó, quién tiene un efectivo por confirmar y quién falta; el mozo también")
    void cs11_estadoDePagoPorComensal() {
        Mesa mesa = mesaNueva();
        Plato menu = platoNuevo("Menu", 1500, false);
        Plato lomo = platoNuevo("Lomo", 2800, false);
        Plato jugo = platoNuevo("Jugo", 700, false);
        iniciarSesion(driver, "mozo_e2e", CLAVE_PERSONAL);
        String pin = new Paginas.Pedido(driver).abrirMesa(mesa.getNumero()).agregar(menu.getNombre(), 1)
                .agregar(lomo.getNombre(), 1).agregar(jugo.getNombre(), 1).pedirCuenta();
        String urlCuenta = driver.getCurrentUrl();
        String enlace = qr.enlaceMesa(mesa.getTokenQr());
        Paginas.Comensal lucia = new Paginas.Comensal(nuevoNavegador()).entrar(enlace, "Lucía", pin).cadaUnoLoSuyo();
        Paginas.Comensal diego = new Paginas.Comensal(nuevoNavegador()).entrar(enlace, "Diego", pin);
        Paginas.Comensal ana = new Paginas.Comensal(nuevoNavegador()).entrar(enlace, "Ana", pin);
        lucia.marcar(menu.getNombre());
        diego.marcar(lomo.getNombre());
        ana.marcar(jugo.getNombre());
        esperarTexto(ana.d(), "cuenta-estado-1", "Lucía · ○ pendiente");

        lucia.pagarEnLinea("123456");
        visible(lucia.d(), "constancia-monto");
        diego.d().get(BASE + "/c/cuenta");
        esperarTexto(diego.d(), "cuenta-mi-parte", "S/ 28,00");
        diego.pagarEnEfectivo();

        // Ana ve el cambio por sondeo, sin recargar
        esperarTexto(ana.d(), "cuenta-estado-1", "Lucía · ✓ pagó");
        esperarTexto(ana.d(), "cuenta-estado-2", "Diego · ⏳ por confirmar");
        esperarTexto(ana.d(), "cuenta-estado-3", "Ana · ○ pendiente");
        driver.get(urlCuenta);
        assertThat(visible(driver, "pedido-estado-comensal-1").getText()).isEqualTo("Lucía · ✓ pagó");
        assertThat(visible(driver, "pedido-estado-comensal-2").getText()).isEqualTo("Diego · ⏳ por confirmar");
        assertThat(visible(driver, "pedido-estado-comensal-3").getText()).isEqualTo("Ana · ○ pendiente");
        guardarCaptura(ana.d(), "_ana");
        guardarCaptura(driver, "_mozo");
    }

    @Test
    @DisplayName("CS-10 RF-06 RNF-02 Seguridad: con PIN incorrecto no entra y al quinto intento la sesión queda bloqueada")
    void cs10_pinIncorrectoYBloqueo() {
        Mesa mesa = mesaNueva();
        Plato menu = platoNuevo("Menu", 1500, false);
        iniciarSesion(driver, "mozo_e2e", CLAVE_PERSONAL);
        String pin = new Paginas.Pedido(driver).abrirMesa(mesa.getNumero()).agregar(menu.getNombre(), 1).pedirCuenta();
        String errado = pin.equals("0000") ? "1111" : "0000";
        WebDriver c = nuevoNavegador();
        String enlace = qr.enlaceMesa(mesa.getTokenQr());
        for (int intento = 1; intento <= 4; intento++) {
            new Paginas.Comensal(c).entrar(enlace, "Intruso", errado);
            assertThat(visible(c, "entrada-error").getText()).isEqualTo("PIN incorrecto. Pídelo al mozo de tu mesa.");
            assertThat(c.getCurrentUrl()).doesNotContain("/c/cuenta");
        }
        new Paginas.Comensal(c).entrar(enlace, "Intruso", errado);
        assertThat(visible(c, "entrada-error").getText()).startsWith("Demasiados intentos");
        assertThat(c.findElement(By.id("entrada-unirse")).isEnabled()).isFalse();
        // incluso con el PIN correcto, la sesión bloqueada no entra (se envía el formulario sin la interfaz)
        ((org.openqa.selenium.JavascriptExecutor) c).executeScript(
                "document.getElementById('entrada-unirse').disabled=false;"
                        + "document.getElementById('entrada-alias').value='Intruso';"
                        + "document.getElementById('entrada-pin').value=arguments[0];"
                        + "document.getElementById('entrada-unirse').click();", pin);
        assertThat(visible(c, "entrada-error").getText()).startsWith("Demasiados intentos");
        // sin haber entrado, /c/cuenta responde 403
        c.get(BASE + "/c/cuenta");
        assertThat(visible(c, "error-titulo").getText()).contains("403");
        guardarCaptura(c, "");
    }

    @Test
    @DisplayName("CS-12 RF-13 Control G06-E2: el cajero anula una cuenta con motivo y la anulación aparece en la bitácora del admin")
    void cs12_anulacionEnBitacora() {
        Mesa mesa = mesaNueva();
        Plato menu = platoNuevo("Menu", 1500, false);
        iniciarSesion(driver, "cajero_e2e", CLAVE_PERSONAL);
        new Paginas.Pedido(driver).abrirMesa(mesa.getNumero()).agregar(menu.getNombre(), 1);
        clic(driver, "anular-guardar");
        assertThat(visible(driver, "aviso-error").getText()).contains("motivo es obligatorio");
        String motivo = "Clientes se retiraron sin consumir " + mesa.getNumero();
        escribir(driver, "anular-motivo", motivo);
        clic(driver, "anular-guardar");
        assertThat(visible(driver, "aviso-ok").getText()).contains("bitácora");

        WebDriver admin = nuevoNavegador();
        iniciarSesion(admin, "admin_e2e", CLAVE_PERSONAL);
        admin.get(BASE + "/admin/bitacora");
        assertThat(visible(admin, "bitacora-tabla").getText()).contains("ANULAR_CUENTA").contains(motivo).contains("cajero_e2e");
        guardarCaptura(admin, "");
    }

    @org.springframework.beans.factory.annotation.Autowired
    org.springframework.jdbc.core.JdbcTemplate jdbc;

    @Test
    @DisplayName("CS-13 RF-04: el admin registra una mesa; se genera su enlace /m/{token} de 43 caracteres y su QR; el número no se repite")
    void cs13_mesaYQr() throws Exception {
        int numero = numeroLibre();
        iniciarSesion(driver, "admin_e2e", CLAVE_PERSONAL);
        driver.get(BASE + "/admin/mesas");
        escribir(driver, "mesa-numero", String.valueOf(numero));
        escribir(driver, "mesa-capacidad", "6");
        clic(driver, "mesa-guardar");
        assertThat(visible(driver, "aviso-ok").getText()).contains("QR");
        String enlace = visible(driver, "mesa-enlace-" + numero).getText();
        assertThat(enlace).matches(java.util.regex.Pattern.quote(BASE + "/m/") + "[A-Za-z0-9_-]{43}");
        clic(driver, "mesa-imprimir-qr-" + numero);
        java.util.List<String> pestanas = new java.util.ArrayList<>(driver.getWindowHandles());
        driver.switchTo().window(pestanas.get(pestanas.size() - 1));
        Object ancho = ((org.openqa.selenium.JavascriptExecutor) driver).executeAsyncScript(
                "const fin = arguments[arguments.length - 1]; const img = document.getElementById('qr-imagen');"
                        + "if (img.complete) { fin(img.naturalWidth); } else { img.onload = () => fin(img.naturalWidth); img.onerror = () => fin(0); }");
        assertThat(((Number) ancho).intValue()).isEqualTo(320);
        assertThat(visible(driver, "qr-enlace").getText()).isEqualTo(enlace);
        guardarCaptura(driver, "_qr");
        driver.switchTo().window(pestanas.get(0));
        escribir(driver, "mesa-numero", String.valueOf(numero));
        clic(driver, "mesa-guardar");
        assertThat(visible(driver, "aviso-error").getText()).isEqualTo("Ya existe la mesa " + numero);
    }

    @Test
    @DisplayName("CS-14 RF-12: el turno no se cierra con cuentas vivas y el reporte suma exactamente los pagos válidos del turno")
    void cs14_turnoYReporte() {
        Mesa mesa = mesaNueva();
        Plato menu = platoNuevo("Menu", 1500, false);
        iniciarSesion(driver, "cajero_e2e", CLAVE_PERSONAL);
        new Paginas.Pedido(driver).abrirMesa(mesa.getNumero()).agregar(menu.getNombre(), 1);
        driver.get(BASE + "/caja");
        clic(driver, "caja-cerrar-turno");
        assertThat(visible(driver, "aviso-error").getText()).startsWith("No se puede cerrar el turno: quedan");
        Long turno = jdbc.queryForObject("select id from turno where estado = 'ABIERTO'", Long.class);
        Long esperado = jdbc.queryForObject("select coalesce(sum(p.monto_centimos), 0) from pago p join cuenta c on c.id = p.cuenta_id"
                + " where c.turno_id = ? and p.estado in ('APROBADO', 'CONFIRMADO')", Long.class, turno);
        driver.get(BASE + "/caja/turnos/" + turno + "/reporte");
        assertThat(visible(driver, "reporte-total").getText())
                .isEqualTo(pe.sobremesa.dominio.reglas.Dinero.formato(esperado));
        guardarCaptura(driver, "");
    }

    @Test
    @DisplayName("CS-15 RF-14: una cuenta con más de 10 minutos sin actividad se resalta en el panel de mesas")
    void cs15_alertaInactividad() {
        Mesa mesa = mesaNueva();
        Plato menu = platoNuevo("Menu", 1500, false);
        iniciarSesion(driver, "mozo_e2e", CLAVE_PERSONAL);
        new Paginas.Pedido(driver).abrirMesa(mesa.getNumero()).agregar(menu.getNombre(), 1).pedirCuenta();
        driver.get(BASE + "/mozo/mesas");
        assertThat(driver.findElements(By.id("mesa-alerta-" + mesa.getNumero()))).isEmpty();
        // se simula el paso del tiempo moviendo la última actividad 11 minutos atrás
        jdbc.update("update cuenta set ultima_actividad_en = now() - interval '11 minutes' where mesa_id = ? and estado = 'EN_DIVISION'",
                mesa.getId());
        driver.get(BASE + "/mozo/mesas");
        assertThat(visible(driver, "mesa-alerta-" + mesa.getNumero()).getText()).contains("Sin actividad 11 min");
        assertThat(driver.findElement(By.id("mesa-" + mesa.getNumero())).getDomAttribute("class")).contains("alerta");
        guardarCaptura(driver, "");
    }
}
