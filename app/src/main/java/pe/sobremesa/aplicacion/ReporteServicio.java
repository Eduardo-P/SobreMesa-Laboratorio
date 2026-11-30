package pe.sobremesa.aplicacion;

import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import pe.sobremesa.dominio.modelo.Bitacora;
import pe.sobremesa.dominio.modelo.Cuenta;
import pe.sobremesa.dominio.modelo.EstadoCuenta;
import pe.sobremesa.dominio.modelo.MedioPago;
import pe.sobremesa.dominio.modelo.Pago;
import pe.sobremesa.dominio.modelo.Turno;
import pe.sobremesa.infraestructura.persistencia.BitacoraRepositorio;
import pe.sobremesa.infraestructura.persistencia.CuentaRepositorio;
import pe.sobremesa.infraestructura.persistencia.PagoRepositorio;
import pe.sobremesa.infraestructura.persistencia.TurnoRepositorio;

/** Reporte consolidado del turno (RF-12, ERS §3.6). Los totales salen solo de pagos válidos. */
@Service
public class ReporteServicio {

    private final TurnoRepositorio turnos;
    private final CuentaRepositorio cuentas;
    private final PagoRepositorio pagos;
    private final BitacoraRepositorio bitacora;

    public ReporteServicio(TurnoRepositorio turnos, CuentaRepositorio cuentas, PagoRepositorio pagos,
                           BitacoraRepositorio bitacora) {
        this.turnos = turnos;
        this.cuentas = cuentas;
        this.pagos = pagos;
        this.bitacora = bitacora;
    }

    @Transactional(readOnly = true)
    public ReporteTurno reporte(Long turnoId) {
        Turno turno = turnos.findById(turnoId).orElseThrow(() -> new RecursoNoEncontradoException("Turno inexistente"));
        List<Cuenta> lista = cuentas.findByTurnoIdOrderById(turnoId);
        List<Pago> validos = pagos.findByCuentaTurnoIdOrderByIdAsc(turnoId).stream()
                .filter(p -> p.getEstado().esValido()).toList();

        long cerradas = lista.stream().filter(c -> c.getEstado() == EstadoCuenta.CERRADA).count();
        long anuladas = lista.stream().filter(c -> c.getEstado() == EstadoCuenta.ANULADA).count();
        long totalVendido = validos.stream().mapToLong(Pago::getMontoCentimos).sum();
        long pasarela = validos.stream().filter(p -> p.getMedio() == MedioPago.PASARELA).mapToLong(Pago::getMontoCentimos).sum();
        long efectivo = validos.stream().filter(p -> p.getMedio() == MedioPago.EFECTIVO).mapToLong(Pago::getMontoCentimos).sum();
        long propinas = validos.stream().mapToLong(Pago::getPropinaCentimos).sum();

        Map<String, long[]> porMozo = new LinkedHashMap<>();
        for (Pago p : validos) {
            long[] acum = porMozo.computeIfAbsent(p.getCuenta().getMozo().getNombre(), k -> new long[2]);
            acum[0] += p.getMontoCentimos();
            acum[1] += p.getPropinaCentimos();
        }
        List<FilaMozo> mozos = porMozo.entrySet().stream()
                .map(e -> new FilaMozo(e.getKey(), e.getValue()[0], e.getValue()[1])).toList();

        Map<Long, Long> pagosPorCuenta = validos.stream()
                .collect(Collectors.groupingBy(p -> p.getCuenta().getId(), Collectors.counting()));
        long divididas = pagosPorCuenta.values().stream().filter(n -> n >= 2).count();
        long unPago = pagosPorCuenta.values().stream().filter(n -> n == 1).count();
        double promedioPagos = pagosPorCuenta.isEmpty() ? 0
                : pagosPorCuenta.values().stream().mapToLong(Long::longValue).average().orElse(0);

        List<Long> tiempos = lista.stream()
                .filter(c -> c.getCuentaPedidaEn() != null && c.getPagadaEn() != null)
                .map(c -> Duration.between(c.getCuentaPedidaEn(), c.getPagadaEn()).toSeconds())
                .toList();
        long tiempoMedioSeg = tiempos.isEmpty() ? 0 : Math.round(tiempos.stream().mapToLong(Long::longValue).average().orElse(0));

        List<Long> ids = lista.stream().map(Cuenta::getId).toList();
        List<FilaIncidencia> incidencias = new ArrayList<>();
        if (!ids.isEmpty()) {
            for (Bitacora b : bitacora.findByEntidadAndEntidadIdIn("cuenta", ids)) {
                if (b.getAccion().startsWith("CORREGIR") || b.getAccion().equals("ANULAR_CUENTA")) {
                    incidencias.add(new FilaIncidencia(b.getCreadoEn(), b.getUsuario().getUsername(), b.getAccion(),
                            b.getEntidadId(), b.getMotivo(), b.getDetalle()));
                }
            }
        }
        return new ReporteTurno(turno.getId(), turno.getEstado().name(), turno.getAbiertoEn(), turno.getCerradoEn(),
                lista.size(), cerradas, anuladas, totalVendido, pasarela, efectivo, propinas, mozos, divididas, unPago,
                promedioPagos, tiempoMedioSeg, incidencias);
    }

    public record FilaMozo(String mozo, long ventasCentimos, long propinasCentimos) {
    }

    public record FilaIncidencia(java.time.Instant fecha, String usuario, String accion, Long cuentaId, String motivo,
                                 String detalle) {
    }

    public record ReporteTurno(Long turnoId, String estado, java.time.Instant abiertoEn, java.time.Instant cerradoEn,
                               int cuentas, long cerradas, long anuladas, long totalVendidoCentimos,
                               long pasarelaCentimos, long efectivoCentimos, long propinasCentimos,
                               List<FilaMozo> porMozo, long cuentasDivididas, long cuentasUnPago,
                               double promedioPagosPorCuenta, long tiempoMedioCobroSegundos,
                               List<FilaIncidencia> incidencias) {

        public String tiempoMedioCobro() {
            return String.format("%d min %02d s", tiempoMedioCobroSegundos / 60, tiempoMedioCobroSegundos % 60);
        }
    }
}
