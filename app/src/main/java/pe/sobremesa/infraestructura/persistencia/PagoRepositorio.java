package pe.sobremesa.infraestructura.persistencia;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import pe.sobremesa.dominio.modelo.EstadoPago;
import pe.sobremesa.dominio.modelo.Pago;

public interface PagoRepositorio extends JpaRepository<Pago, Long> {

    List<Pago> findByCuentaIdOrderByIdAsc(Long cuentaId);

    List<Pago> findByCuentaTurnoIdOrderByIdAsc(Long turnoId);

    List<Pago> findByEstadoOrderByIdAsc(EstadoPago estado);
}
