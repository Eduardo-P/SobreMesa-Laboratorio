package pe.sobremesa.web.personal;

import java.security.Principal;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import pe.sobremesa.aplicacion.CatalogoServicio;
import pe.sobremesa.aplicacion.CuentaServicio;
import pe.sobremesa.aplicacion.PagoServicio;
import pe.sobremesa.aplicacion.TurnoServicio;
import pe.sobremesa.dominio.reglas.ReglaNegocioException;
import pe.sobremesa.web.Acciones;

/** S02 y S03: panel de mesas, pedido y confirmación de efectivo (P2, RF-05, RF-06, RF-10). */
@Controller
@RequestMapping("/mozo")
public class MozoControlador {

    private final CuentaServicio cuentas;
    private final CatalogoServicio catalogo;
    private final PagoServicio pagos;
    private final TurnoServicio turnos;

    public MozoControlador(CuentaServicio cuentas, CatalogoServicio catalogo, PagoServicio pagos, TurnoServicio turnos) {
        this.cuentas = cuentas;
        this.catalogo = catalogo;
        this.pagos = pagos;
        this.turnos = turnos;
    }

    @GetMapping("/mesas")
    public String mesas(Model modelo) {
        modelo.addAttribute("mesas", cuentas.panel());
        modelo.addAttribute("turnoAbierto", turnos.turnoAbierto().isPresent());
        return "mozo/mesas";
    }

    @PostMapping("/mesas/{id}/abrir")
    public String abrir(@PathVariable Long id, Principal principal, RedirectAttributes ra) {
        try {
            Long cuentaId = cuentas.abrirMesa(id, catalogo.usuario(principal.getName()));
            return "redirect:/mozo/cuentas/" + cuentaId;
        } catch (ReglaNegocioException e) {
            ra.addFlashAttribute("error", e.getMessage());
            return "redirect:/mozo/mesas";
        }
    }

    @GetMapping("/cuentas/{id}")
    public String cuenta(@PathVariable Long id, Model modelo) {
        modelo.addAttribute("cuenta", cuentas.detalle(id));
        modelo.addAttribute("platos", catalogo.platosActivos());
        return "mozo/cuenta";
    }

    @PostMapping("/cuentas/{id}/items")
    public String agregar(@PathVariable Long id, @RequestParam Long platoId,
                          @RequestParam(defaultValue = "1") int cantidad, RedirectAttributes ra) {
        return Acciones.ejecutar(() -> cuentas.agregarItem(id, platoId, cantidad), null, "/mozo/cuentas/" + id, ra);
    }

    @PostMapping("/cuentas/{id}/items/{itemId}/quitar")
    public String quitar(@PathVariable Long id, @PathVariable Long itemId, RedirectAttributes ra) {
        return Acciones.ejecutar(() -> cuentas.quitarItem(id, itemId), null, "/mozo/cuentas/" + id, ra);
    }

    @PostMapping("/cuentas/{id}/pedir-cuenta")
    public String pedirCuenta(@PathVariable Long id, RedirectAttributes ra) {
        return Acciones.ejecutar(() -> cuentas.pedirCuenta(id), "Cuenta pedida: dicta el PIN a la mesa",
                "/mozo/cuentas/" + id, ra);
    }

    @PostMapping("/pagos/{pagoId}/confirmar")
    public String confirmar(@PathVariable Long pagoId, @RequestParam Long cuentaId, Principal principal,
                            RedirectAttributes ra) {
        return Acciones.ejecutar(() -> pagos.confirmarEfectivo(pagoId, catalogo.usuario(principal.getName())),
                "Efectivo confirmado", "/mozo/cuentas/" + cuentaId, ra);
    }

    @PostMapping("/pagos/{pagoId}/rechazar")
    public String rechazar(@PathVariable Long pagoId, @RequestParam Long cuentaId, Principal principal,
                           RedirectAttributes ra) {
        return Acciones.ejecutar(() -> pagos.rechazarEfectivo(pagoId, catalogo.usuario(principal.getName())),
                "Efectivo rechazado", "/mozo/cuentas/" + cuentaId, ra);
    }
}
