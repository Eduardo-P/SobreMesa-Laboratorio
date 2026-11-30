package pe.sobremesa.aplicacion;

import java.time.Clock;
import java.time.Instant;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import pe.sobremesa.dominio.modelo.EstadoCuenta;
import pe.sobremesa.dominio.modelo.EstadoTurno;
import pe.sobremesa.dominio.modelo.Turno;
import pe.sobremesa.dominio.modelo.Usuario;
import pe.sobremesa.dominio.reglas.PoliticaTurno;
import pe.sobremesa.infraestructura.persistencia.CuentaRepositorio;
import pe.sobremesa.infraestructura.persistencia.TurnoRepositorio;

/** Apertura y cierre del turno de caja (RN-13, RF-12). */
@Service
public class TurnoServicio {

    static final EnumSet<EstadoCuenta> TERMINADAS = EnumSet.of(EstadoCuenta.CERRADA, EstadoCuenta.ANULADA);

    private final TurnoRepositorio turnos;
    private final CuentaRepositorio cuentas;
    private final PoliticaTurno politica;
    private final BitacoraServicio bitacora;
    private final Clock reloj;

    public TurnoServicio(TurnoRepositorio turnos, CuentaRepositorio cuentas, PoliticaTurno politica,
                         BitacoraServicio bitacora, Clock reloj) {
        this.turnos = turnos;
        this.cuentas = cuentas;
        this.politica = politica;
        this.bitacora = bitacora;
        this.reloj = reloj;
    }

    @Transactional(readOnly = true)
    public Optional<Turno> turnoAbierto() {
        return turnos.findFirstByEstado(EstadoTurno.ABIERTO);
    }

    @Transactional(readOnly = true)
    public List<Turno> recientes() {
        return turnos.findTop20ByOrderByIdDesc();
    }

    @Transactional
    public Turno abrir(Usuario usuario) {
        politica.validarAperturaTurno(turnoAbierto().isPresent());
        Turno turno = turnos.save(new Turno(usuario, Instant.now(reloj)));
        bitacora.registrar(usuario, "ABRIR_TURNO", "turno", turno.getId(), null, null);
        return turno;
    }

    @Transactional
    public Turno cerrar(Usuario usuario) {
        Optional<Turno> abierto = turnoAbierto();
        long vivas = abierto.map(t -> cuentas.countByTurnoIdAndEstadoNotIn(t.getId(), TERMINADAS)).orElse(0L);
        politica.validarCierreTurno(abierto.isPresent(), vivas);
        Turno turno = abierto.orElseThrow();
        turno.setEstado(EstadoTurno.CERRADO);
        turno.setCerradoPor(usuario);
        turno.setCerradoEn(Instant.now(reloj));
        bitacora.registrar(usuario, "CERRAR_TURNO", "turno", turno.getId(), null, null);
        return turno;
    }
}
