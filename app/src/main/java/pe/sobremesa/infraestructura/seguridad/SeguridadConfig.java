package pe.sobremesa.infraestructura.seguridad;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;

import pe.sobremesa.infraestructura.persistencia.UsuarioRepositorio;

/**
 * Autenticación del personal por formulario con BCrypt y autorización por prefijo de ruta (RF-01, RF-02, RNF-02).
 * El comensal no usa cuenta de usuario: /m/** y /c/** se protegen con alias + PIN (ver InterceptorComensal).
 */
@Configuration
public class SeguridadConfig {

    @Bean
    public SecurityFilterChain cadenaSeguridad(HttpSecurity http) throws Exception {
        http
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/login", "/css/**", "/js/**", "/img/**", "/favicon.ico", "/error", "/error/**").permitAll()
                .requestMatchers("/m/**", "/c/**").permitAll()
                .requestMatchers("/admin/**").hasRole("ADMIN")
                .requestMatchers("/caja/**").hasAnyRole("CAJERO", "ADMIN")
                .requestMatchers("/mozo/**").hasAnyRole("MOZO", "CAJERO", "ADMIN")
                .anyRequest().authenticated())
            .formLogin(form -> form
                .loginPage("/login")
                .usernameParameter("usuario")
                .passwordParameter("clave")
                .successHandler(inicioPorRol())
                .failureUrl("/login?error")
                .permitAll())
            .logout(logout -> logout
                .logoutUrl("/logout")
                .logoutSuccessUrl("/login?salida")
                .invalidateHttpSession(true)
                .deleteCookies("JSESSIONID"));
        return http.build();
    }

    /** Tras iniciar sesión, cada rol entra a su panel. */
    private AuthenticationSuccessHandler inicioPorRol() {
        return (request, response, authentication) -> {
            var roles = authentication.getAuthorities().toString();
            String destino = roles.contains("ROLE_ADMIN") ? "/admin/platos"
                    : roles.contains("ROLE_CAJERO") ? "/caja" : "/mozo/mesas";
            response.sendRedirect(request.getContextPath() + destino);
        };
    }

    @Bean
    public PasswordEncoder codificadorClaves() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public UserDetailsService usuarios(UsuarioRepositorio repositorio) {
        return username -> repositorio.findByUsername(username)
                .filter(u -> u.isActivo())
                .map(u -> User.withUsername(u.getUsername())
                        .password(u.getPasswordHash())
                        .roles(u.getRol().name())
                        .build())
                .orElseThrow(() -> new UsernameNotFoundException("Usuario o contraseña incorrectos"));
    }
}
