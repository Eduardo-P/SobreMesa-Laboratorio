package pe.sobremesa.e2e;

import static pe.sobremesa.e2e.BaseE2E.BASE;
import static pe.sobremesa.e2e.BaseE2E.clic;
import static pe.sobremesa.e2e.BaseE2E.escribir;
import static pe.sobremesa.e2e.BaseE2E.espera;
import static pe.sobremesa.e2e.BaseE2E.visible;

import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.Select;

/** Objetos de página: cada pantalla expone acciones del usuario con selectores estables (id fijos, SDD §9). */
final class Paginas {

    private Paginas() {
    }

    /** S02 y S03: el mozo abre una mesa, carga el pedido y pide la cuenta. */
    record Pedido(WebDriver d) {

        Pedido abrirMesa(int numero) {
            d.get(BASE + "/mozo/mesas");
            clic(d, "mesas-abrir-" + numero);
            visible(d, "pedido-estado");
            return this;
        }

        Pedido agregar(String nombrePlato, int cantidad) {
            Select platos = new Select(visible(d, "pedido-plato"));
            platos.getOptions().stream().filter(o -> o.getText().startsWith(nombrePlato)).findFirst()
                    .orElseThrow(() -> new AssertionError("Plato no encontrado en la lista: " + nombrePlato)).click();
            escribir(d, "pedido-cantidad", String.valueOf(cantidad));
            clic(d, "pedido-agregar");
            visible(d, "pedido-total");
            return this;
        }

        String pedirCuenta() {
            clic(d, "pedido-pedir-cuenta");
            return visible(d, "pedido-pin").getText().strip();
        }

        String estado() {
            return visible(d, "pedido-estado").getText();
        }
    }

    /** S09 y S10: el comensal entra con alias y PIN, elige el modo y marca ítems. */
    record Comensal(WebDriver d) {

        Comensal entrar(String enlace, String alias, String pin) {
            d.get(enlace);
            escribir(d, "entrada-alias", alias);
            escribir(d, "entrada-pin", pin);
            clic(d, "entrada-unirse");
            return this;
        }

        Comensal cadaUnoLoSuyo() {
            clic(d, "cuenta-modo-consumo");
            visible(d, "cuenta-mi-parte");
            return this;
        }

        /** Marca el ítem por su nombre y espera a que el sondeo muestre la marca. */
        Comensal marcar(String nombreItem) {
            By boton = By.xpath("//div[contains(@class,'item')][.//div[@class='nom' and starts-with(normalize-space(.), '"
                    + nombreItem + "')]]//button[@aria-pressed='false']");
            // la lista se repinta cada 3 s (sondeo): si el botón quedó obsoleto se vuelve a buscar
            for (int intento = 1; ; intento++) {
                try {
                    espera(d).until(ExpectedConditions.elementToBeClickable(boton)).click();
                    break;
                } catch (org.openqa.selenium.StaleElementReferenceException e) {
                    if (intento == 3) {
                        throw e;
                    }
                }
            }
            espera(d).until(ExpectedConditions.presenceOfElementLocated(
                    By.xpath("//div[contains(@class,'item')][.//div[@class='nom' and starts-with(normalize-space(.), '"
                            + nombreItem + "')]]//button[@aria-pressed='true']")));
            return this;
        }

        String miParte() {
            return visible(d, "cuenta-mi-parte").getText();
        }

        /** Paga su parte por la pasarela simulada con el código indicado. */
        void pagarEnLinea(String codigo) {
            clic(d, "cuenta-pagar");
            clic(d, "pago-continuar");
            escribir(d, "pasarela-codigo", codigo);
            clic(d, "pasarela-autorizar");
        }

        void pagarEnEfectivo() {
            clic(d, "cuenta-pagar");
            d.findElement(By.cssSelector("label:has(#pago-medio-efectivo)")).click();
            clic(d, "pago-continuar");
            visible(d, "constancia-por-confirmar");
        }
    }
}
