package pe.sobremesa.infraestructura.persistencia;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import pe.sobremesa.dominio.modelo.Mesa;

public interface MesaRepositorio extends JpaRepository<Mesa, Long> {

    Optional<Mesa> findByTokenQr(String tokenQr);

    boolean existsByNumero(int numero);

    List<Mesa> findAllByOrderByNumeroAsc();

    List<Mesa> findByActivaTrueOrderByNumeroAsc();
}
