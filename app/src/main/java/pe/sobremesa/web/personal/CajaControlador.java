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
import pe.sobremesa.aplicacion.ReporteServicio;
import pe.sobremesa.aplicacion.TurnoServicio;
import pe.sobremesa.dominio.modelo.Turno;
import pe.sobremesa.dominio.reglas.ReglaNegocioException;
import pe.sobremesa.web.Acciones;

/** S04 y S05: turno, cierre de cuentas, corrección, anulación y reporte (P5, RF-12, RF-13). */
@Controller
@RequestMapping("/caja")
public class CajaControlador {

    private final TurnoServicio turnos;
    private final CuentaServicio cuentas;
    private final CatalogoServicio catalogo;
    private final ReporteServicio reportes;

    public CajaControlador(TurnoServicio turnos, CuentaServicio cuentas, CatalogoServicio catalogo,
                           ReporteServicio reportes) {
        this.turnos = turnos;
        this.cuentas = cuentas;
        this.catalogo = catalogo;
        this.reportes = reportes;
    }

    @GetMapping
    public String caja(Model modelo) {
        modelo.addAttribute("turno", turnos.turnoAbierto().orElse(null));
        modelo.addAttribute("mesas", cuentas.panel().stream().filter(m -> m.cuentaId() != null).toList());
        modelo.addAttribute("turnos", turnos.recientes());
        return "caja/caja";
    }

    @PostMapping("/turno/abrir")
    public String abrirTurno(Principal principal, RedirectAttributes ra) {
        return Acciones.ejecutar(() -> turnos.abrir(catalogo.usuario(principal.getName())), "Turno abierto", "/caja", ra);
    }

    @PostMapping("/turno/cerrar")
    public String cerrarTurno(Principal principal, RedirectAttributes ra) {
        try {
            Turno turno = turnos.cerrar(catalogo.usuario(principal.getName()));
            ra.addFlashAttribute("ok", "Turno cerrado");
            return "redirect:/caja/turnos/" + turno.getId() + "/reporte";
        } catch (ReglaNegocioException e) {
            ra.addFlashAttribute("error", e.getMessage());
            return "redirect:/caja";
        }
    }

    @PostMapping("/cuentas/{id}/cerrar")
    public String cerrarCuenta(@PathVariable Long id, Principal principal, RedirectAttributes ra) {
        return Acciones.ejecutar(() -> cuentas.cerrar(id, catalogo.usuario(principal.getName())),
                "Cuenta cerrada; la mesa quedó libre", "/caja", ra);
    }

    @PostMapping("/cuentas/{id}/corregir")
    public String corregir(@PathVariable Long id, @RequestParam String accion,
                           @RequestParam(required = false) Long platoId, @RequestParam(required = false) Long itemId,
                           @RequestParam String motivo, Principal principal, RedirectAttributes ra) {
        var usuario = catalogo.usuario(principal.getName());
        Runnable tarea = "quitar".equals(accion)
                ? () -> cuentas.corregirQuitando(id, requerido(itemId, "Elige el ítem a quitar"), motivo, usuario)
                : () -> cuentas.corregirAgregando(id, requerido(platoId, "Elige el plato a agregar"), motivo, usuario);
        return Acciones.ejecutar(tarea, "Corrección registrada en la bitácora", "/mozo/cuentas/" + id, ra);
    }

    @PostMapping("/cuentas/{id}/anular")
    public String anular(@PathVariable Long id, @RequestParam String motivo, Principal principal,
                         RedirectAttributes ra) {
        try {
            cuentas.anular(id, motivo, catalogo.usuario(principal.getName()));
            ra.addFlashAttribute("ok", "Cuenta anulada; quedó registrada en la bitácora");
            return "redirect:/caja";
        } catch (ReglaNegocioException e) {
            ra.addFlashAttribute("error", e.getMessage());
            return "redirect:/mozo/cuentas/" + id;
        }
    }

    @GetMapping("/turnos/{id}/reporte")
    public String reporte(@PathVariable Long id, Model modelo) {
        modelo.addAttribute("r", reportes.reporte(id));
        return "caja/reporte";
    }

    private static Long requerido(Long valor, String mensaje) {
        if (valor == null) {
            throw new ReglaNegocioException(mensaje);
        }
        return valor;
    }
}
