package pe.sobremesa.web.personal;

import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/** S01: inicio de sesión del personal (RF-01). */
@Controller
public class InicioControlador {

    @GetMapping("/login")
    public String login() {
        return "login";
    }

    @GetMapping("/")
    public String inicio(Authentication autenticacion) {
        if (autenticacion == null) {
            return "redirect:/login";
        }
        String roles = autenticacion.getAuthorities().toString();
        if (roles.contains("ROLE_ADMIN")) {
            return "redirect:/admin/platos";
        }
        return roles.contains("ROLE_CAJERO") ? "redirect:/caja" : "redirect:/mozo/mesas";
    }
}
