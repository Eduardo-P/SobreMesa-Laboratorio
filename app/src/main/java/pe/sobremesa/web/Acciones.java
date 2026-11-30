package pe.sobremesa.web;

import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import pe.sobremesa.dominio.reglas.ReglaNegocioException;

/** Ejecuta una acción de formulario: si viola una regla, el mensaje vuelve como "error" a la página. */
public final class Acciones {

    private Acciones() {
    }

    public static String ejecutar(Runnable accion, String exito, String redireccion, RedirectAttributes atributos) {
        try {
            accion.run();
            if (exito != null) {
                atributos.addFlashAttribute("ok", exito);
            }
        } catch (ReglaNegocioException e) {
            atributos.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:" + redireccion;
    }
}
