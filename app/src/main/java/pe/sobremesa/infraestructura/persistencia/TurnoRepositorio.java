package pe.sobremesa.infraestructura.persistencia;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import pe.sobremesa.dominio.modelo.EstadoTurno;
import pe.sobremesa.dominio.modelo.Turno;

public interface TurnoRepositorio extends JpaRepository<Turno, Long> {

    Optional<Turno> findFirstByEstado(EstadoTurno estado);

    List<Turno> findTop20ByOrderByIdDesc();
}
