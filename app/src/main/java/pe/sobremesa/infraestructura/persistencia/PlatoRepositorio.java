package pe.sobremesa.infraestructura.persistencia;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import pe.sobremesa.dominio.modelo.Plato;

public interface PlatoRepositorio extends JpaRepository<Plato, Long> {

    List<Plato> findAllByOrderByCategoriaAscNombreAsc();

    List<Plato> findByActivoTrueOrderByCategoriaAscNombreAsc();
}
