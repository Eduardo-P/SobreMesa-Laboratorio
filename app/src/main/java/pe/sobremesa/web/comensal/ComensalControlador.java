package pe.sobremesa.web.comensal;

import java.time.Clock;
import java.time.Instant;
import java.util.Map;

import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import jakarta.servlet.http.HttpSession;
import pe.sobremesa.aplicacion.DivisionServicio;
import pe.sobremesa.aplicacion.PagoServicio;
import pe.sobremesa.aplicacion.PinIncorrectoException;
import pe.sobremesa.dominio.modelo.EstadoPago;
import pe.sobremesa.dominio.modelo.MedioPago;
import pe.sobremesa.dominio.modelo.ModoDivision;
import pe.sobremesa.dominio.modelo.Pago;
import pe.sobremesa.dominio.reglas.PoliticaCuenta;
import pe.sobremesa.dominio.reglas.PoliticaCuenta.IntentosPin;
import pe.sobremesa.dominio.reglas.ReglaNegocioException;
import pe.sobremesa.web.Acciones;

/**
 * Flujo del comensal: S09 entrada con alias y PIN, S10 cuenta, S11 pago, pasarela y constancia (P3, P4).
 * El comensal no tiene usuario: tras alias y PIN correctos, la sesión HTTP guarda su identificador.
 */
@Controller
public class ComensalControlador {

    public static final String SESION_COMENSAL = "comensalId";
    private static final String SESION_FALLOS = "pinFallos";
    private static final String SESION_BLOQUEO = "pinBloqueadoHasta";

    private final DivisionServicio division;
    private final PagoServicio pagos;
    private final PoliticaCuenta politica;
    private final Clock reloj;

    public ComensalControlador(DivisionServicio division, PagoServicio pagos, PoliticaCuenta politica, Clock reloj) {
        this.division = division;
        this.pagos = pagos;
        this.politica = politica;
        this.reloj = reloj;
    }

    // ---------- S09 Entrada ----------

    @GetMapping("/m/{token}")
    public String entrada(@PathVariable String token, Model modelo, HttpSession sesion) {
        modelo.addAttribute("token", token);
        modelo.addAttribute("entrada", division.entrada(token));
        modelo.addAttribute("bloqueado", politica.estaBloqueado(intentos(sesion), Instant.now(reloj)));
        return "comensal/entrada";
    }

    @PostMapping("/m/{token}/unirse")
    public String unirse(@PathVariable String token, @RequestParam String alias, @RequestParam String pin,
                         HttpSession sesion, RedirectAttributes ra) {
        Instant ahora = Instant.now(reloj);
        IntentosPin intentos = intentos(sesion);
        if (politica.estaBloqueado(intentos, ahora)) {
            ra.addFlashAttribute("error", "Demasiados intentos con PIN incorrecto. Espera 5 minutos o pide ayuda al mozo.");
            return "redirect:/m/" + token;
        }
        try {
            Long comensalId = division.unirse(token, alias, pin);
            sesion.setAttribute(SESION_COMENSAL, comensalId);
            guardar(sesion, IntentosPin.ninguno());
            return "redirect:/c/cuenta";
        } catch (PinIncorrectoException e) {
            IntentosPin nuevos = politica.registrarFalloPin(intentos, ahora);
            guardar(sesion, nuevos);
            ra.addFlashAttribute("alias", alias);
            ra.addFlashAttribute("error", politica.estaBloqueado(nuevos, ahora)
                    ? "Demasiados intentos con PIN incorrecto. Espera 5 minutos o pide ayuda al mozo."
                    : "PIN incorrecto. Pídelo al mozo de tu mesa.");
        } catch (ReglaNegocioException e) {
            ra.addFlashAttribute("alias", alias);
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/m/" + token;
    }

    // ---------- S10 Cuenta ----------

    @GetMapping("/c/cuenta")
    public String cuenta(HttpSession sesion, Model modelo) {
        modelo.addAttribute("e", division.estado(comensal(sesion)));
        return "comensal/cuenta";
    }

    /** Transacción T1 de JMeter: estado de la cuenta en JSON para el sondeo cada 3 s. */
    @GetMapping("/c/estado")
    @ResponseBody
    public DivisionServicio.EstadoComensal estado(HttpSession sesion) {
        return division.estado(comensal(sesion));
    }

    @PostMapping("/c/modo")
    public String modo(@RequestParam ModoDivision modo, @RequestParam(required = false) Integer partes,
                       HttpSession sesion, RedirectAttributes ra) {
        return Acciones.ejecutar(() -> division.elegirModo(comensal(sesion), modo, partes), null, "/c/cuenta", ra);
    }

    /** Transacción T2 de JMeter. Responde 200 si se marcó o 409 con el motivo del rechazo. */
    @PostMapping("/c/items/{id}/marcar")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> marcar(@PathVariable Long id, HttpSession sesion) {
        return accionJson(() -> division.marcar(comensal(sesion), id));
    }

    @PostMapping("/c/items/{id}/desmarcar")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> desmarcar(@PathVariable Long id, HttpSession sesion) {
        return accionJson(() -> division.desmarcar(comensal(sesion), id));
    }

    @PostMapping("/c/repartir-restante")
    public String repartir(HttpSession sesion, RedirectAttributes ra) {
        return Acciones.ejecutar(() -> division.repartirRestante(comensal(sesion)),
                "Lo que faltaba se repartió entre quienes aún no pagan", "/c/cuenta", ra);
    }

    // ---------- S11 Pago ----------

    @GetMapping("/c/pago")
    public String pago(HttpSession sesion, Model modelo) {
        modelo.addAttribute("r", pagos.resumen(comensal(sesion)));
        return "comensal/pago";
    }

    /** Paso intermedio: la pasarela simulada en una pantalla aparte (SDD §9). */
    @PostMapping("/c/pasarela")
    public String pasarela(@RequestParam int propina, @RequestParam(required = false) Integer partes,
                           HttpSession sesion, Model modelo) {
        var resumen = pagos.resumen(comensal(sesion));
        modelo.addAttribute("r", resumen);
        modelo.addAttribute("propina", propina);
        modelo.addAttribute("partes", partes);
        return "comensal/pasarela";
    }

    @PostMapping("/c/pago")
    public String pagar(@RequestParam MedioPago medio, @RequestParam int propina,
                        @RequestParam(required = false) Integer partes,
                        @RequestParam(required = false) String codigo, HttpSession sesion, RedirectAttributes ra) {
        try {
            Pago pago = pagos.pagar(comensal(sesion), medio, propina, partes, codigo);
            if (pago.getEstado() == EstadoPago.RECHAZADO) {
                ra.addFlashAttribute("error", "La pasarela rechazó el pago. No se cobró nada; puedes intentarlo de nuevo.");
                return "redirect:/c/pago";
            }
            return "redirect:/c/constancia/" + pago.getId();
        } catch (ReglaNegocioException e) {
            ra.addFlashAttribute("error", e.getMessage());
            return "redirect:/c/pago";
        }
    }

    @GetMapping("/c/constancia/{id}")
    public String constancia(@PathVariable Long id, HttpSession sesion, Model modelo) {
        modelo.addAttribute("c", pagos.constancia(id, comensal(sesion)));
        return "comensal/constancia";
    }

    // ---------- Apoyo ----------

    private static Long comensal(HttpSession sesion) {
        Object id = sesion.getAttribute(SESION_COMENSAL);
        if (id == null) {
            throw new SesionComensalException();
        }
        return (Long) id;
    }

    private static IntentosPin intentos(HttpSession sesion) {
        Integer fallos = (Integer) sesion.getAttribute(SESION_FALLOS);
        Instant hasta = (Instant) sesion.getAttribute(SESION_BLOQUEO);
        return new IntentosPin(fallos == null ? 0 : fallos, hasta);
    }

    private static void guardar(HttpSession sesion, IntentosPin intentos) {
        sesion.setAttribute(SESION_FALLOS, intentos.fallos());
        sesion.setAttribute(SESION_BLOQUEO, intentos.bloqueadoHasta());
    }

    private static ResponseEntity<Map<String, Object>> accionJson(Runnable accion) {
        try {
            accion.run();
            return ResponseEntity.ok(Map.of("ok", true));
        } catch (ReglaNegocioException e) {
            return ResponseEntity.status(409).body(Map.of("ok", false, "mensaje", e.getMessage()));
        }
    }
}
