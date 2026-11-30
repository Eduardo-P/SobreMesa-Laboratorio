package pe.sobremesa.aplicacion;

import java.time.Clock;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import pe.sobremesa.dominio.modelo.Comensal;
import pe.sobremesa.dominio.modelo.Cuenta;
import pe.sobremesa.dominio.modelo.EstadoCuenta;
import pe.sobremesa.dominio.modelo.EstadoPago;
import pe.sobremesa.dominio.modelo.ItemCuenta;
import pe.sobremesa.dominio.modelo.Mesa;
import pe.sobremesa.dominio.modelo.Pago;
import pe.sobremesa.dominio.modelo.Plato;
import pe.sobremesa.dominio.modelo.Turno;
import pe.sobremesa.dominio.modelo.Usuario;
import pe.sobremesa.dominio.reglas.ControlSaldo;
import pe.sobremesa.dominio.reglas.PoliticaCuenta;
import pe.sobremesa.dominio.reglas.PoliticaTurno;
import pe.sobremesa.dominio.reglas.ReglaNegocioException;
import pe.sobremesa.infraestructura.persistencia.ComensalRepositorio;
import pe.sobremesa.infraestructura.persistencia.CuentaRepositorio;
import pe.sobremesa.infraestructura.persistencia.ItemCuentaRepositorio;
import pe.sobremesa.infraestructura.persistencia.MesaRepositorio;
import pe.sobremesa.infraestructura.persistencia.PagoRepositorio;
import pe.sobremesa.infraestructura.persistencia.PlatoRepositorio;
import pe.sobremesa.infraestructura.seguridad.GeneradorSecretos;

/**
 * Proceso P2 (abrir mesa, pedido, pedir cuenta) y operaciones del cajero de P5 (cerrar cuenta),
 * más corrección y anulación (RF-13). Las reglas viven en dominio.reglas.
 */
@Service
public class CuentaServicio {

    private final CuentaRepositorio cuentas;
    private final ItemCuentaRepositorio items;
    private final MesaRepositorio mesas;
    private final PlatoRepositorio platos;
    private final ComensalRepositorio comensales;
    private final PagoRepositorio pagos;
    private final TurnoServicio turnos;
    private final BitacoraServicio bitacora;
    private final PoliticaCuenta politicaCuenta;
    private final PoliticaTurno politicaTurno;
    private final ControlSaldo controlSaldo;
    private final GeneradorSecretos secretos;
    private final Clock reloj;

    public CuentaServicio(CuentaRepositorio cuentas, ItemCuentaRepositorio items, MesaRepositorio mesas,
                          PlatoRepositorio platos, ComensalRepositorio comensales, PagoRepositorio pagos,
                          TurnoServicio turnos, BitacoraServicio bitacora, PoliticaCuenta politicaCuenta,
                          PoliticaTurno politicaTurno, ControlSaldo controlSaldo, GeneradorSecretos secretos,
                          Clock reloj) {
        this.cuentas = cuentas;
        this.items = items;
        this.mesas = mesas;
        this.platos = platos;
        this.comensales = comensales;
        this.pagos = pagos;
        this.turnos = turnos;
        this.bitacora = bitacora;
        this.politicaCuenta = politicaCuenta;
        this.politicaTurno = politicaTurno;
        this.controlSaldo = controlSaldo;
        this.secretos = secretos;
        this.reloj = reloj;
    }

    // ---------- Panel de mesas (S02) ----------

    @Transactional(readOnly = true)
    public List<MesaPanel> panel() {
        Instant ahora = Instant.now(reloj);
        Map<Long, Cuenta> vivasPorMesa = cuentas.findByEstadoNotIn(TurnoServicio.TERMINADAS).stream()
                .collect(Collectors.toMap(c -> c.getMesa().getId(), Function.identity(), (a, b) -> a));
        List<Pago> porConfirmar = pagos.findByEstadoOrderByIdAsc(EstadoPago.POR_CONFIRMAR);
        Map<Long, Long> efectivosPorCuenta = porConfirmar.stream()
                .collect(Collectors.groupingBy(p -> p.getCuenta().getId(), Collectors.counting()));
        return mesas.findByActivaTrueOrderByNumeroAsc().stream().map(mesa -> {
            Cuenta c = vivasPorMesa.get(mesa.getId());
            if (c == null) {
                return new MesaPanel(mesa.getId(), mesa.getNumero(), mesa.getCapacidad(), null, null, 0, false, 0, null);
            }
            boolean alerta = politicaCuenta.tieneAlertaInactividad(c.getEstado(), c.getUltimaActividadEn(), ahora);
            long minutos = java.time.Duration.between(c.getUltimaActividadEn(), ahora).toMinutes();
            return new MesaPanel(mesa.getId(), mesa.getNumero(), mesa.getCapacidad(), c.getId(), c.getEstado(),
                    totalActual(c), alerta, efectivosPorCuenta.getOrDefault(c.getId(), 0L), minutos);
        }).toList();
    }

    // ---------- P2: abrir mesa y pedido ----------

    @Transactional
    public Long abrirMesa(Long mesaId, Usuario mozo) {
        Mesa mesa = mesas.findById(mesaId).orElseThrow(() -> new RecursoNoEncontradoException("Mesa inexistente"));
        Turno turno = turnos.turnoAbierto().orElse(null);
        boolean conCuenta = cuentas.findFirstByMesaIdAndEstadoNotIn(mesaId, TurnoServicio.TERMINADAS).isPresent();
        politicaTurno.validarAperturaMesa(turno != null, mesa.isActiva(), conCuenta);
        Cuenta cuenta = cuentas.save(new Cuenta(mesa, turno, mozo, Instant.now(reloj)));
        return cuenta.getId();
    }

    @Transactional
    public void agregarItem(Long cuentaId, Long platoId, int cantidad) {
        Cuenta cuenta = bloquear(cuentaId);
        politicaCuenta.validarEdicionPedido(cuenta.getEstado());
        agregar(cuenta, platoId, cantidad);
    }

    @Transactional
    public void quitarItem(Long cuentaId, Long itemId) {
        Cuenta cuenta = bloquear(cuentaId);
        politicaCuenta.validarEdicionPedido(cuenta.getEstado());
        items.delete(itemDe(cuenta, itemId));
        cuenta.setUltimaActividadEn(Instant.now(reloj));
    }

    /** RF-06: fija el total, genera el PIN y pasa a EN_DIVISION. */
    @Transactional
    public void pedirCuenta(Long cuentaId) {
        Cuenta cuenta = bloquear(cuentaId);
        List<ItemCuenta> lista = items.findByCuentaIdOrderByIdAsc(cuentaId);
        politicaCuenta.validarPedirCuenta(cuenta.getEstado(), lista.size());
        Instant ahora = Instant.now(reloj);
        cuenta.setTotalCentimos(lista.stream().mapToLong(ItemCuenta::getPrecioCentimos).sum());
        cuenta.setPin(secretos.pin());
        cuenta.setEstado(EstadoCuenta.EN_DIVISION);
        cuenta.setCuentaPedidaEn(ahora);
        cuenta.setUltimaActividadEn(ahora);
    }

    // ---------- RF-13: corrección y anulación ----------

    @Transactional
    public void corregirAgregando(Long cuentaId, Long platoId, String motivo, Usuario usuario) {
        Cuenta cuenta = bloquear(cuentaId);
        politicaCuenta.validarCorreccion(cuenta.getEstado(), hayPagosIniciados(cuentaId), motivo);
        ItemCuenta item = agregar(cuenta, platoId, 1).get(0);
        cuenta.setTotalCentimos(cuenta.getTotalCentimos() + item.getPrecioCentimos());
        bitacora.registrar(usuario, "CORREGIR_AGREGAR", "cuenta", cuentaId, motivo,
                "Agrega " + item.getNombre() + " (" + pe.sobremesa.dominio.reglas.Dinero.formato(item.getPrecioCentimos()) + ")");
    }

    @Transactional
    public void corregirQuitando(Long cuentaId, Long itemId, String motivo, Usuario usuario) {
        Cuenta cuenta = bloquear(cuentaId);
        politicaCuenta.validarCorreccion(cuenta.getEstado(), hayPagosIniciados(cuentaId), motivo);
        ItemCuenta item = itemDe(cuenta, itemId);
        items.delete(item);
        cuenta.setTotalCentimos(cuenta.getTotalCentimos() - item.getPrecioCentimos());
        cuenta.setUltimaActividadEn(Instant.now(reloj));
        bitacora.registrar(usuario, "CORREGIR_QUITAR", "cuenta", cuentaId, motivo,
                "Quita " + item.getNombre() + " (" + pe.sobremesa.dominio.reglas.Dinero.formato(item.getPrecioCentimos()) + ")");
    }

    @Transactional
    public void anular(Long cuentaId, String motivo, Usuario usuario) {
        Cuenta cuenta = bloquear(cuentaId);
        boolean hayValidos = pagos.findByCuentaIdOrderByIdAsc(cuentaId).stream().anyMatch(p -> p.getEstado().esValido());
        politicaCuenta.validarAnulacion(cuenta.getEstado(), hayValidos, motivo);
        cuenta.setEstado(EstadoCuenta.ANULADA);
        cuenta.setCerradaEn(Instant.now(reloj));
        cuenta.setCerradaPor(usuario);
        bitacora.registrar(usuario, "ANULAR_CUENTA", "cuenta", cuentaId, motivo,
                "Mesa " + cuenta.getMesa().getNumero() + ", total " + pe.sobremesa.dominio.reglas.Dinero.formato(totalActual(cuenta)));
    }

    // ---------- P5: cerrar cuenta ----------

    @Transactional
    public void cerrar(Long cuentaId, Usuario cajero) {
        Cuenta cuenta = bloquear(cuentaId);
        politicaCuenta.validarCierre(cuenta.getEstado());
        cuenta.setEstado(EstadoCuenta.CERRADA);
        cuenta.setCerradaEn(Instant.now(reloj));
        cuenta.setCerradaPor(cajero);
        bitacora.registrar(cajero, "CERRAR_CUENTA", "cuenta", cuentaId, null,
                "Mesa " + cuenta.getMesa().getNumero() + " liberada");
    }

    // ---------- Consultas ----------

    @Transactional(readOnly = true)
    public DetalleCuenta detalle(Long cuentaId) {
        Cuenta cuenta = cuentas.findById(cuentaId).orElseThrow(() -> new RecursoNoEncontradoException("Cuenta inexistente"));
        List<ItemCuenta> lista = items.findByCuentaIdOrderByIdAsc(cuentaId);
        List<Comensal> participantes = comensales.findByCuentaIdOrderByOrdenAsc(cuentaId);
        List<Pago> listaPagos = pagos.findByCuentaIdOrderByIdAsc(cuentaId);
        long total = cuenta.getEstado() == EstadoCuenta.ABIERTA
                ? lista.stream().mapToLong(ItemCuenta::getPrecioCentimos).sum() : cuenta.getTotalCentimos();
        long saldo = controlSaldo.saldo(total, listaPagos.stream().map(PagoServicio::vista).toList());
        List<FilaItem> filas = lista.stream()
                .map(i -> new FilaItem(i.getId(), i.getNombre(), i.getPrecioCentimos(), i.isCompartible(), i.getEstado().name()))
                .toList();
        List<FilaPago> filasPago = listaPagos.stream()
                .sorted(Comparator.comparing(Pago::getId))
                .map(p -> new FilaPago(p.getId(), p.getComensal().getAlias(), p.getMedio(), p.getMontoCentimos(),
                        p.getPropinaCentimos(), p.getEstado(), p.getCreadoEn()))
                .toList();
        return new DetalleCuenta(cuenta.getId(), cuenta.getMesa().getNumero(), cuenta.getEstado(), cuenta.getPin(),
                cuenta.getModoDivision(), total, saldo, cuenta.getMozo().getNombre(), filas,
                participantes.stream().map(x -> new DivisionServicio.ComensalEstado(x.getAlias(),
                        controlSaldo.estadoPagoDe(x.getId(), listaPagos.stream().map(PagoServicio::vista).toList()).name()))
                        .toList(), filasPago);
    }

    // ---------- Apoyo ----------

    private Cuenta bloquear(Long cuentaId) {
        return cuentas.bloquear(cuentaId).orElseThrow(() -> new RecursoNoEncontradoException("Cuenta inexistente"));
    }

    private ItemCuenta itemDe(Cuenta cuenta, Long itemId) {
        ItemCuenta item = items.findById(itemId).orElseThrow(() -> new RecursoNoEncontradoException("Ítem inexistente"));
        if (!item.getCuenta().getId().equals(cuenta.getId())) {
            throw new ReglaNegocioException("El ítem no pertenece a esta cuenta");
        }
        return item;
    }

    private List<ItemCuenta> agregar(Cuenta cuenta, Long platoId, int cantidad) {
        if (cantidad < 1 || cantidad > 20) {
            throw new ReglaNegocioException("La cantidad debe estar entre 1 y 20");
        }
        Plato plato = platos.findById(platoId).orElseThrow(() -> new RecursoNoEncontradoException("Plato inexistente"));
        if (!plato.isActivo()) {
            throw new ReglaNegocioException("El plato " + plato.getNombre() + " no está disponible");
        }
        cuenta.setUltimaActividadEn(Instant.now(reloj));
        List<ItemCuenta> nuevos = new java.util.ArrayList<>();
        for (int i = 0; i < cantidad; i++) {
            nuevos.add(items.save(new ItemCuenta(cuenta, plato)));
        }
        return nuevos;
    }

    private boolean hayPagosIniciados(Long cuentaId) {
        return pagos.findByCuentaIdOrderByIdAsc(cuentaId).stream().anyMatch(p -> p.getEstado() != EstadoPago.RECHAZADO);
    }

    private long totalActual(Cuenta c) {
        return c.getEstado() == EstadoCuenta.ABIERTA
                ? items.findByCuentaIdOrderByIdAsc(c.getId()).stream().mapToLong(ItemCuenta::getPrecioCentimos).sum()
                : c.getTotalCentimos();
    }

    public record MesaPanel(Long mesaId, int numero, int capacidad, Long cuentaId, EstadoCuenta estado,
                            long totalCentimos, boolean alerta, long efectivosPorConfirmar, Long minutosSinActividad) {
    }

    public record FilaItem(Long id, String nombre, long precioCentimos, boolean compartible, String estado) {
    }

    public record FilaPago(Long id, String alias, pe.sobremesa.dominio.modelo.MedioPago medio, long montoCentimos,
                           long propinaCentimos, EstadoPago estado, Instant creadoEn) {
    }

    public record DetalleCuenta(Long id, int mesa, EstadoCuenta estado, String pin,
                                pe.sobremesa.dominio.modelo.ModoDivision modo, long totalCentimos, long saldoCentimos,
                                String mozo, List<FilaItem> items, List<DivisionServicio.ComensalEstado> comensales,
                                List<FilaPago> pagos) {
    }
}
