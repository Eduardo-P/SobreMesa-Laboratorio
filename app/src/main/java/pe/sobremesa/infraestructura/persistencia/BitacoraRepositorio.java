package pe.sobremesa.infraestructura.persistencia;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import pe.sobremesa.dominio.modelo.Bitacora;

public interface BitacoraRepositorio extends JpaRepository<Bitacora, Long> {

    List<Bitacora> findTop200ByOrderByIdDesc();

    List<Bitacora> findByEntidadAndEntidadIdIn(String entidad, java.util.Collection<Long> ids);
}
