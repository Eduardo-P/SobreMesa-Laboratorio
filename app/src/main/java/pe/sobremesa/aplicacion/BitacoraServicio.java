package pe.sobremesa.aplicacion;

import java.time.Clock;
import java.time.Instant;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import pe.sobremesa.dominio.modelo.Bitacora;
import pe.sobremesa.dominio.modelo.Usuario;
import pe.sobremesa.infraestructura.persistencia.BitacoraRepositorio;

/** Registro de operaciones sensibles (RN-12, RN-15, control E2 de G06). */
@Service
public class BitacoraServicio {

    private final BitacoraRepositorio repositorio;
    private final Clock reloj;

    public BitacoraServicio(BitacoraRepositorio repositorio, Clock reloj) {
        this.repositorio = repositorio;
        this.reloj = reloj;
    }

    @Transactional
    public void registrar(Usuario usuario, String accion, String entidad, Long entidadId, String motivo, String detalle) {
        repositorio.save(new Bitacora(usuario, accion, entidad, entidadId, recortar(motivo, 200), recortar(detalle, 400),
                Instant.now(reloj)));
    }

    @Transactional(readOnly = true)
    public List<FilaBitacora> ultimas() {
        return repositorio.findTop200ByOrderByIdDesc().stream()
                .map(b -> new FilaBitacora(b.getId(), b.getCreadoEn(),
                        b.getUsuario() == null ? "comensal" : b.getUsuario().getUsername(),
                        b.getAccion(), b.getEntidad(), b.getEntidadId(), b.getMotivo(), b.getDetalle()))
                .toList();
    }

    private static String recortar(String texto, int max) {
        return texto == null || texto.length() <= max ? texto : texto.substring(0, max);
    }

    public record FilaBitacora(Long id, Instant fecha, String usuario, String accion, String entidad, Long entidadId,
                               String motivo, String detalle) {
    }
}
