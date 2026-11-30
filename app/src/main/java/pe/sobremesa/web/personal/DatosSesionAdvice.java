package pe.sobremesa.web.personal;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.ui.Model;

/** Expone a las plantillas el usuario y sus roles para mostrar solo las opciones permitidas (RF-02). */
@ControllerAdvice
public class DatosSesionAdvice {

    @ModelAttribute
    public void datosSesion(Model modelo) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        String roles = auth == null ? "" : auth.getAuthorities().toString();
        modelo.addAttribute("usuarioActual", auth == null ? null : auth.getName());
        modelo.addAttribute("esAdmin", roles.contains("ROLE_ADMIN"));
        modelo.addAttribute("esCajero", roles.contains("ROLE_CAJERO") || roles.contains("ROLE_ADMIN"));
    }
}
