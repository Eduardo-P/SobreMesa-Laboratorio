package pe.sobremesa.aplicacion;

import java.time.Clock;
import java.time.Instant;
import java.util.List;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import pe.sobremesa.dominio.modelo.Mesa;
import pe.sobremesa.dominio.modelo.Plato;
import pe.sobremesa.dominio.modelo.Rol;
import pe.sobremesa.dominio.modelo.Usuario;
import pe.sobremesa.dominio.reglas.CalculadoraDivision;
import pe.sobremesa.dominio.reglas.ReglaNegocioException;
import pe.sobremesa.infraestructura.persistencia.MesaRepositorio;
import pe.sobremesa.infraestructura.persistencia.PlatoRepositorio;
import pe.sobremesa.infraestructura.persistencia.UsuarioRepositorio;
import pe.sobremesa.infraestructura.seguridad.GeneradorSecretos;

/** Proceso P1: carta, mesas con QR y usuarios (RF-03, RF-04). */
@Service
public class CatalogoServicio {

    private final PlatoRepositorio platos;
    private final MesaRepositorio mesas;
    private final UsuarioRepositorio usuarios;
    private final GeneradorSecretos secretos;
    private final PasswordEncoder codificador;
    private final Clock reloj;
    private final CalculadoraDivision calculadora;

    public CatalogoServicio(PlatoRepositorio platos, MesaRepositorio mesas, UsuarioRepositorio usuarios,
                            GeneradorSecretos secretos, PasswordEncoder codificador, Clock reloj,
                            CalculadoraDivision calculadora) {
        this.platos = platos;
        this.mesas = mesas;
        this.usuarios = usuarios;
        this.secretos = secretos;
        this.codificador = codificador;
        this.reloj = reloj;
        this.calculadora = calculadora;
    }

    // ---------- Carta (RF-03) ----------

    @Transactional(readOnly = true)
    public List<Plato> platos() {
        return platos.findAllByOrderByCategoriaAscNombreAsc();
    }

    @Transactional(readOnly = true)
    public List<Plato> platosActivos() {
        return platos.findByActivoTrueOrderByCategoriaAscNombreAsc();
    }

    @Transactional
    public Plato crearPlato(String nombre, String categoria, long precioCentimos, boolean compartible) {
        validarPlato(nombre, categoria, precioCentimos);
        return platos.save(new Plato(nombre.strip(), categoria.strip(), precioCentimos, compartible));
    }

    @Transactional
    public void editarPlato(Long id, String nombre, String categoria, long precioCentimos, boolean compartible) {
        validarPlato(nombre, categoria, precioCentimos);
        Plato plato = plato(id);
        plato.setNombre(nombre.strip());
        plato.setCategoria(categoria.strip());
        plato.setPrecioCentimos(precioCentimos);
        plato.setCompartible(compartible);
    }

    @Transactional
    public void cambiarActivoPlato(Long id) {
        Plato plato = plato(id);
        plato.setActivo(!plato.isActivo());
    }

    @Transactional(readOnly = true)
    public Plato plato(Long id) {
        return platos.findById(id).orElseThrow(() -> new RecursoNoEncontradoException("Plato inexistente"));
    }

    private void validarPlato(String nombre, String categoria, long precioCentimos) {
        if (nombre == null || nombre.isBlank()) {
            throw new ReglaNegocioException("El nombre del plato es obligatorio");
        }
        if (categoria == null || categoria.isBlank()) {
            throw new ReglaNegocioException("La categoría es obligatoria");
        }
        if (precioCentimos <= 0) {
            throw new ReglaNegocioException("El precio debe ser mayor que cero");
        }
        calculadora.validarPrecio(precioCentimos); // RN-17: el precio se puede pagar con monedas en circulación
    }

    // ---------- Mesas y QR (RF-04) ----------

    @Transactional(readOnly = true)
    public List<Mesa> mesas() {
        return mesas.findAllByOrderByNumeroAsc();
    }

    @Transactional
    public Mesa crearMesa(int numero, int capacidad) {
        if (numero <= 0) {
            throw new ReglaNegocioException("El número de mesa debe ser mayor que cero");
        }
        if (capacidad < 1 || capacidad > 30) {
            throw new ReglaNegocioException("La capacidad debe estar entre 1 y 30");
        }
        if (mesas.existsByNumero(numero)) {
            throw new ReglaNegocioException("Ya existe la mesa " + numero);
        }
        return mesas.save(new Mesa(numero, capacidad, secretos.tokenMesa()));
    }

    @Transactional
    public void cambiarActivaMesa(Long id) {
        Mesa mesa = mesa(id);
        mesa.setActiva(!mesa.isActiva());
    }

    @Transactional(readOnly = true)
    public Mesa mesa(Long id) {
        return mesas.findById(id).orElseThrow(() -> new RecursoNoEncontradoException("Mesa inexistente"));
    }

    // ---------- Usuarios ----------

    @Transactional(readOnly = true)
    public List<Usuario> usuarios() {
        return usuarios.findAllByOrderByRolAscUsernameAsc();
    }

    @Transactional
    public Usuario crearUsuario(String username, String nombre, Rol rol, String clave) {
        if (username == null || !username.matches("[a-z0-9._]{3,40}")) {
            throw new ReglaNegocioException("El usuario debe tener de 3 a 40 caracteres: minúsculas, números, punto o guion bajo");
        }
        if (nombre == null || nombre.isBlank()) {
            throw new ReglaNegocioException("El nombre es obligatorio");
        }
        if (clave == null || clave.length() < 8) {
            throw new ReglaNegocioException("La contraseña debe tener al menos 8 caracteres");
        }
        if (usuarios.existsByUsername(username)) {
            throw new ReglaNegocioException("El usuario " + username + " ya existe");
        }
        return usuarios.save(new Usuario(username, codificador.encode(clave), nombre.strip(), rol, Instant.now(reloj)));
    }

    @Transactional
    public void cambiarActivoUsuario(Long id, String usernameActual) {
        Usuario usuario = usuarios.findById(id).orElseThrow(() -> new RecursoNoEncontradoException("Usuario inexistente"));
        if (usuario.getUsername().equals(usernameActual)) {
            throw new ReglaNegocioException("No puedes desactivar tu propio usuario");
        }
        usuario.setActivo(!usuario.isActivo());
    }

    @Transactional(readOnly = true)
    public Usuario usuario(String username) {
        return usuarios.findByUsername(username).orElseThrow(() -> new RecursoNoEncontradoException("Usuario inexistente"));
    }
}
