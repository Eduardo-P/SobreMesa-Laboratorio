package pe.sobremesa.infraestructura.persistencia;

import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import pe.sobremesa.dominio.modelo.ItemCuenta;

public interface ItemCuentaRepositorio extends JpaRepository<ItemCuenta, Long> {

    List<ItemCuenta> findByCuentaIdOrderByIdAsc(Long cuentaId);

    long countByCuentaId(Long cuentaId);

    /** Bloqueo pesimista de la fila del ítem al marcar (decisión T6). */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select i from ItemCuenta i where i.id = :id")
    Optional<ItemCuenta> bloquear(@Param("id") Long id);
}
