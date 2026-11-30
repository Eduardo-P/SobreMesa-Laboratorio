package pe.sobremesa.infraestructura.persistencia;

import jakarta.persistence.LockModeType;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import pe.sobremesa.dominio.modelo.Cuenta;
import pe.sobremesa.dominio.modelo.EstadoCuenta;

public interface CuentaRepositorio extends JpaRepository<Cuenta, Long> {

    /** Bloqueo pesimista de la fila de la cuenta (decisión T6). */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from Cuenta c where c.id = :id")
    Optional<Cuenta> bloquear(@Param("id") Long id);

    /**
     * Registra actividad sin pasar por el control de versión: varios comensales marcan a la vez
     * y no deben chocar por esta marca de tiempo (RN-11).
     */
    @org.springframework.data.jpa.repository.Modifying
    @Query("update Cuenta c set c.ultimaActividadEn = :ahora where c.id = :id")
    void registrarActividad(@Param("id") Long id, @Param("ahora") java.time.Instant ahora);

    Optional<Cuenta> findFirstByMesaIdAndEstadoNotIn(Long mesaId, Collection<EstadoCuenta> estados);

    List<Cuenta> findByEstadoNotIn(Collection<EstadoCuenta> estados);

    long countByTurnoIdAndEstadoNotIn(Long turnoId, Collection<EstadoCuenta> estados);

    List<Cuenta> findByTurnoIdOrderById(Long turnoId);
}
