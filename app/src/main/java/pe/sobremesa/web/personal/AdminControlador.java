package pe.sobremesa.web.personal;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.security.Principal;

import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import pe.sobremesa.aplicacion.BitacoraServicio;
import pe.sobremesa.aplicacion.CatalogoServicio;
import pe.sobremesa.dominio.modelo.Rol;
import pe.sobremesa.dominio.reglas.ReglaNegocioException;
import pe.sobremesa.infraestructura.qr.GeneradorQr;
import pe.sobremesa.web.Acciones;

/** S06, S07, S08 y S12: carta, mesas con QR, usuarios y bitácora (P1, RF-03, RF-04). */
@Controller
@RequestMapping("/admin")
public class AdminControlador {

    private final CatalogoServicio catalogo;
    private final BitacoraServicio bitacora;
    private final GeneradorQr qr;

    public AdminControlador(CatalogoServicio catalogo, BitacoraServicio bitacora, GeneradorQr qr) {
        this.catalogo = catalogo;
        this.bitacora = bitacora;
        this.qr = qr;
    }

    // ---------- Carta ----------

    @GetMapping("/platos")
    public String platos(Model modelo) {
        modelo.addAttribute("platos", catalogo.platos());
        return "admin/platos";
    }

    @PostMapping("/platos")
    public String crearPlato(@RequestParam String nombre, @RequestParam String categoria, @RequestParam String precio,
                             @RequestParam(defaultValue = "false") boolean compartible, RedirectAttributes ra) {
        try {
            long centimos = aCentimos(precio);
            catalogo.crearPlato(nombre, categoria, centimos, compartible);
            ra.addFlashAttribute("ok", "Plato registrado: " + nombre.strip());
        } catch (ReglaNegocioException e) {
            ra.addFlashAttribute("error", e.getMessage());
            ra.addFlashAttribute("form", new FormPlato(nombre, categoria, precio, compartible));
        }
        return "redirect:/admin/platos";
    }

    @PostMapping("/platos/{id}")
    public String editarPlato(@PathVariable Long id, @RequestParam String nombre, @RequestParam String categoria,
                              @RequestParam String precio, @RequestParam(defaultValue = "false") boolean compartible,
                              RedirectAttributes ra) {
        return Acciones.ejecutar(() -> catalogo.editarPlato(id, nombre, categoria, aCentimos(precio), compartible),
                "Plato actualizado", "/admin/platos", ra);
    }

    @PostMapping("/platos/{id}/activo")
    public String activarPlato(@PathVariable Long id, RedirectAttributes ra) {
        return Acciones.ejecutar(() -> catalogo.cambiarActivoPlato(id), null, "/admin/platos", ra);
    }

    /** "18,50" o "18.50" → 1850 céntimos. */
    static long aCentimos(String texto) {
        try {
            BigDecimal valor = new BigDecimal(texto.strip().replace(',', '.'));
            if (valor.scale() > 2) {
                throw new ReglaNegocioException("El precio admite como máximo dos decimales");
            }
            return valor.setScale(2, RoundingMode.UNNECESSARY).movePointRight(2).longValueExact();
        } catch (NumberFormatException | ArithmeticException | NullPointerException e) {
            throw new ReglaNegocioException("El precio debe ser un número, por ejemplo 18,50");
        }
    }

    public record FormPlato(String nombre, String categoria, String precio, boolean compartible) {
    }

    // ---------- Mesas y QR ----------

    @GetMapping("/mesas")
    public String mesas(Model modelo) {
        modelo.addAttribute("mesas", catalogo.mesas());
        modelo.addAttribute("qr", qr);
        return "admin/mesas";
    }

    @PostMapping("/mesas")
    public String crearMesa(@RequestParam(required = false) Integer numero, @RequestParam(required = false) Integer capacidad,
                            RedirectAttributes ra) {
        return Acciones.ejecutar(() -> {
            if (numero == null || capacidad == null) {
                throw new ReglaNegocioException("Indica el número y la capacidad de la mesa");
            }
            catalogo.crearMesa(numero, capacidad);
        }, "Mesa registrada con su QR", "/admin/mesas", ra);
    }

    @PostMapping("/mesas/{id}/activa")
    public String activarMesa(@PathVariable Long id, RedirectAttributes ra) {
        return Acciones.ejecutar(() -> catalogo.cambiarActivaMesa(id), null, "/admin/mesas", ra);
    }

    @GetMapping(value = "/mesas/{id}/qr.png", produces = MediaType.IMAGE_PNG_VALUE)
    public ResponseEntity<byte[]> qr(@PathVariable Long id) {
        return ResponseEntity.ok(qr.png(catalogo.mesa(id).getTokenQr(), 320));
    }

    @GetMapping("/mesas/{id}/imprimir")
    public String imprimir(@PathVariable Long id, Model modelo) {
        var mesa = catalogo.mesa(id);
        modelo.addAttribute("mesa", mesa);
        modelo.addAttribute("enlace", qr.enlaceMesa(mesa.getTokenQr()));
        return "admin/qr";
    }

    // ---------- Usuarios ----------

    @GetMapping("/usuarios")
    public String usuarios(Model modelo) {
        modelo.addAttribute("usuarios", catalogo.usuarios());
        modelo.addAttribute("roles", Rol.values());
        return "admin/usuarios";
    }

    @PostMapping("/usuarios")
    public String crearUsuario(@RequestParam String username, @RequestParam String nombre, @RequestParam Rol rol,
                               @RequestParam String clave, RedirectAttributes ra) {
        return Acciones.ejecutar(() -> catalogo.crearUsuario(username.strip(), nombre, rol, clave),
                "Usuario creado", "/admin/usuarios", ra);
    }

    @PostMapping("/usuarios/{id}/activo")
    public String activarUsuario(@PathVariable Long id, Principal principal, RedirectAttributes ra) {
        return Acciones.ejecutar(() -> catalogo.cambiarActivoUsuario(id, principal.getName()), null,
                "/admin/usuarios", ra);
    }

    // ---------- Bitácora ----------

    @GetMapping("/bitacora")
    public String bitacora(Model modelo) {
        modelo.addAttribute("filas", bitacora.ultimas());
        return "admin/bitacora";
    }
}
