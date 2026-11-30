package pe.sobremesa.infraestructura.persistencia;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import pe.sobremesa.dominio.modelo.AsignacionItem;

public interface AsignacionItemRepositorio extends JpaRepository<AsignacionItem, Long> {

    List<AsignacionItem> findByItemIdOrderByIdAsc(Long itemId);

    List<AsignacionItem> findByComensalId(Long comensalId);

    /** Mejora de G08: todas las marcas de la cuenta en una consulta, con el comensal (antes: una consulta por ítem). */
    @org.springframework.data.jpa.repository.Query("select a from AsignacionItem a join fetch a.comensal "
            + "where a.item.cuenta.id = :cuentaId order by a.id")
    List<AsignacionItem> findByCuentaConComensal(@org.springframework.data.repository.query.Param("cuentaId") Long cuentaId);
}
