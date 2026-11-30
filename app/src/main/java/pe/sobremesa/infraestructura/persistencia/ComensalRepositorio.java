package pe.sobremesa.infraestructura.persistencia;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import pe.sobremesa.dominio.modelo.Comensal;

public interface ComensalRepositorio extends JpaRepository<Comensal, Long> {

    List<Comensal> findByCuentaIdOrderByOrdenAsc(Long cuentaId);

    long countByCuentaId(Long cuentaId);

    /** Mejora de G08: comensal, cuenta y mesa en una consulta (antes: tres). */
    @org.springframework.data.jpa.repository.Query("select c from Comensal c join fetch c.cuenta cu join fetch cu.mesa where c.id = :id")
    java.util.Optional<Comensal> buscarConCuenta(@org.springframework.data.repository.query.Param("id") Long id);
}
