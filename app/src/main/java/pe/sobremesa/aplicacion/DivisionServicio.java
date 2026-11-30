package pe.sobremesa.aplicacion;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import pe.sobremesa.dominio.modelo.AsignacionItem;
import pe.sobremesa.dominio.modelo.Comensal;
import pe.sobremesa.dominio.modelo.Cuenta;
import pe.sobremesa.dominio.modelo.EstadoItem;
import pe.sobremesa.dominio.modelo.ItemCuenta;
import pe.sobremesa.dominio.modelo.Mesa;
import pe.sobremesa.dominio.modelo.ModoDivision;
import pe.sobremesa.dominio.modelo.Pago;
import pe.sobremesa.dominio.reglas.CalculadoraDivision;
import pe.sobremesa.dominio.reglas.CalculadoraDivision.ItemDivision;
import pe.sobremesa.dominio.reglas.CalculadoraDivision.RepartoConsumo;
import pe.sobremesa.dominio.reglas.ControlSaldo;
import pe.sobremesa.dominio.reglas.ControlSaldo.PagoVista;
import pe.sobremesa.dominio.reglas.PoliticaCuenta;
import pe.sobremesa.dominio.reglas.PoliticaCuenta.MarcaVista;
import pe.sobremesa.dominio.reglas.ReglaNegocioException;
import pe.sobremesa.infraestructura.persistencia.AsignacionItemRepositorio;
import pe.sobremesa.infraestructura.persistencia.ComensalRepositorio;
import pe.sobremesa.infraestructura.persistencia.CuentaRepositorio;
import pe.sobremesa.infraestructura.persistencia.ItemCuentaRepositorio;
import pe.sobremesa.infraestructura.persistencia.MesaRepositorio;
import pe.sobremesa.infraestructura.persistencia.PagoRepositorio;

/** Proceso P3: el comensal entra por el QR, elige el modo, marca sus ítems y ve su parte (RF-06 a RF-08). */
@Service
public class DivisionServicio {

    private final MesaRepositorio mesas;
    private final CuentaRepositorio cuentas;
    private final ItemCuentaRepositorio items;
    private final ComensalRepositorio comensales;
    private final AsignacionItemRepositorio asignaciones;
    private final PagoRepositorio pagos;
    private final CalculadoraDivision calculadora;
    private final ControlSaldo controlSaldo;
    private final PoliticaCuenta politica;
    private final Clock reloj;

    public DivisionServicio(MesaRepositorio mesas, CuentaRepositorio cuentas, ItemCuentaRepositorio items,
                            ComensalRepositorio comensales, AsignacionItemRepositorio asignaciones,
                            PagoRepositorio pagos, CalculadoraDivision calculadora, ControlSaldo controlSaldo,
                            PoliticaCuenta politica, Clock reloj) {
        this.mesas = mesas;
        this.cuentas = cuentas;
        this.items = items;
        this.comensales = comensales;
        this.asignaciones = asignaciones;
        this.pagos = pagos;
        this.calculadora = calculadora;
        this.controlSaldo = controlSaldo;
        this.politica = politica;
        this.reloj = reloj;
    }

    /** Datos para la pantalla de entrada S09. */
    @Transactional(readOnly = true)
    public EntradaMesa entrada(String token) {
        Mesa mesa = mesas.findByTokenQr(token).orElseThrow(() -> new RecursoNoEncontradoException("Mesa inexistente"));
        Cuenta cuenta = cuentas.findFirstByMesaIdAndEstadoNotIn(mesa.getId(), TurnoServicio.TERMINADAS).orElse(null);
        boolean admite = cuenta != null && politica.admiteAcceso(cuenta.getEstado());
        long participantes = cuenta == null ? 0 : comensales.countByCuentaId(cuenta.getId());
        return new EntradaMesa(mesa.getNumero(), admite, participantes);
    }

    /** RN-08 y RN-16: entra con alias y PIN. Devuelve el identificador del comensal. */
    @Transactional
    public Long unirse(String token, String alias, String pin) {
        Mesa mesa = mesas.findByTokenQr(token).orElseThrow(() -> new RecursoNoEncontradoException("Mesa inexistente"));
        Cuenta cuenta = cuentas.findFirstByMesaIdAndEstadoNotIn(mesa.getId(), TurnoServicio.TERMINADAS)
                .filter(c -> politica.admiteAcceso(c.getEstado()))
                .orElseThrow(() -> new ReglaNegocioException("Esta mesa aún no ha pedido la cuenta"));
        if (pin == null || !pin.strip().equals(cuenta.getPin())) {
            throw new PinIncorrectoException();
        }
        cuentas.bloquear(cuenta.getId());
        List<Comensal> actuales = comensales.findByCuentaIdOrderByOrdenAsc(cuenta.getId());
        String limpio = politica.validarAlias(alias, actuales.stream().map(Comensal::getAlias).toList());
        Instant ahora = Instant.now(reloj);
        Comensal nuevo = comensales.save(new Comensal(cuenta, limpio, actuales.size() + 1, ahora));
        cuentas.registrarActividad(cuenta.getId(), ahora);
        return nuevo.getId();
    }

    /** Estado completo que ve el comensal (S10 y GET /c/estado, transacción T1 de JMeter). */
    @Transactional(readOnly = true)
    public EstadoComensal estado(Long comensalId) {
        Comensal yo = comensales.buscarConCuenta(comensalId)
                .orElseThrow(() -> new RecursoNoEncontradoException("Tu sesión en la mesa ya no es válida"));
        Cuenta cuenta = yo.getCuenta();
        List<ItemCuenta> lista = items.findByCuentaIdOrderByIdAsc(cuenta.getId());
        List<Comensal> todos = comensales.findByCuentaIdOrderByOrdenAsc(cuenta.getId());
        Map<Long, String> alias = todos.stream().collect(Collectors.toMap(Comensal::getId, Comensal::getAlias));
        List<Pago> listaPagos = pagos.findByCuentaIdOrderByIdAsc(cuenta.getId());
        List<PagoVista> vistas = listaPagos.stream().map(PagoServicio::vista).toList();

        // Mejora de G08: una consulta para todas las marcas de la cuenta (antes, una por ítem)
        Map<Long, List<AsignacionItem>> marcasPorItem = new java.util.HashMap<>();
        for (ItemCuenta item : lista) {
            marcasPorItem.put(item.getId(), new ArrayList<>());
        }
        for (AsignacionItem a : asignaciones.findByCuentaConComensal(cuenta.getId())) {
            marcasPorItem.computeIfAbsent(a.getItem().getId(), k -> new ArrayList<>()).add(a);
        }
        List<Long> orden = todos.stream().map(Comensal::getId).toList();
        List<ItemDivision> division = lista.stream()
                .map(i -> new ItemDivision(i.getId(), i.getPrecioCentimos(), i.isCompartible(),
                        marcasPorItem.get(i.getId()).stream().map(a -> a.getComensal().getId()).toList()))
                .toList();
        RepartoConsumo reparto = calculadora.repartirPorConsumo(division, orden);

        List<ItemEstado> filas = new ArrayList<>();
        for (ItemCuenta item : lista) {
            List<AsignacionItem> marcas = marcasPorItem.get(item.getId());
            List<Long> ids = marcas.stream().map(a -> a.getComensal().getId())
                    .sorted(java.util.Comparator.comparingInt(orden::indexOf)).toList();
            long miCuota = 0;
            if (ids.contains(comensalId)) {
                miCuota = calculadora.prorratear(item.getPrecioCentimos(), ids.size()).get(ids.indexOf(comensalId));
            }
            filas.add(new ItemEstado(item.getId(), item.getNombre(), item.getPrecioCentimos(), item.isCompartible(),
                    ids.contains(comensalId), marcas.stream().anyMatch(AsignacionItem::isCongelada),
                    ids.stream().map(alias::get).toList(), miCuota));
        }

        long total = cuenta.getTotalCentimos();
        long saldo = controlSaldo.saldo(total, vistas);
        long pagadoPorMi = vistas.stream().filter(p -> p.comensalId() == comensalId)
                .filter(p -> p.estado().esValido() || p.estado().estaPendiente())
                .mapToLong(PagoVista::montoCentimos).sum();
        boolean tengoPendiente = vistas.stream()
                .anyMatch(p -> p.comensalId() == comensalId && p.estado().estaPendiente());
        int partesTomadas = PagoServicio.partesTomadas(vistas);
        long miParte;
        long porPagar;
        if (cuenta.getModoDivision() == ModoDivision.IGUALES) {
            int n = cuenta.getNumeroPartes();
            miParte = partesTomadas < n ? calculadora.montoDePartes(total, n, partesTomadas, 1) : 0;
            porPagar = miParte;
        } else {
            miParte = reparto.parteDe(comensalId);
            porPagar = Math.max(0, miParte - pagadoPorMi);
        }
        boolean hayIniciados = vistas.stream().anyMatch(p -> p.estado() != pe.sobremesa.dominio.modelo.EstadoPago.RECHAZADO);
        return new EstadoComensal(cuenta.getId(), cuenta.getMesa().getNumero(), cuenta.getEstado().name(),
                cuenta.getModoDivision() == null ? null : cuenta.getModoDivision().name(), cuenta.getNumeroPartes(),
                partesTomadas, total, saldo, miParte, porPagar, reparto.sinAsignarCentimos(), yo.getAlias(),
                !hayIniciados && politica.admiteAcceso(cuenta.getEstado()), tengoPendiente, filas,
                todos.stream().map(c -> new ComensalEstado(c.getAlias(),
                        controlSaldo.estadoPagoDe(c.getId(), vistas).name())).toList());
    }

    /** RN-07: elegir o cambiar el modo mientras no haya pagos iniciados. */
    @Transactional
    public void elegirModo(Long comensalId, ModoDivision modo, Integer partes) {
        Comensal yo = comensal(comensalId);
        Cuenta cuenta = cuentas.bloquear(yo.getCuenta().getId()).orElseThrow();
        boolean hayIniciados = pagos.findByCuentaIdOrderByIdAsc(cuenta.getId()).stream()
                .anyMatch(p -> p.getEstado() != pe.sobremesa.dominio.modelo.EstadoPago.RECHAZADO);
        politica.validarCambioModo(cuenta.getEstado(), hayIniciados);
        if (modo == null) {
            throw new ReglaNegocioException("Elige un modo de división");
        }
        if (modo == ModoDivision.IGUALES) {
            if (partes == null) {
                throw new ReglaNegocioException("Indica en cuántas partes se divide la cuenta");
            }
            calculadora.validarNumeroPartes(partes);
            cuenta.setNumeroPartes(partes);
        } else {
            cuenta.setNumeroPartes(null);
        }
        cuenta.setModoDivision(modo);
        cuenta.setUltimaActividadEn(Instant.now(reloj));
    }

    /** RN-02 y RN-06 con bloqueo de la fila del ítem (transacción T2 de JMeter). */
    @Transactional
    public void marcar(Long comensalId, Long itemId) {
        Comensal yo = comensal(comensalId);
        ItemCuenta item = itemBloqueado(yo, itemId);
        Cuenta cuenta = yo.getCuenta();
        List<AsignacionItem> marcas = asignaciones.findByItemIdOrderByIdAsc(itemId);
        politica.validarMarca(cuenta.getEstado(), cuenta.getModoDivision(), item.isCompartible(), vistas(marcas), comensalId);
        asignaciones.save(new AsignacionItem(item, yo));
        item.setEstado(EstadoItem.ASIGNADO);
        cuentas.registrarActividad(cuenta.getId(), Instant.now(reloj));
    }

    @Transactional
    public void desmarcar(Long comensalId, Long itemId) {
        Comensal yo = comensal(comensalId);
        ItemCuenta item = itemBloqueado(yo, itemId);
        Cuenta cuenta = yo.getCuenta();
        List<AsignacionItem> marcas = asignaciones.findByItemIdOrderByIdAsc(itemId);
        politica.validarDesmarca(cuenta.getEstado(), cuenta.getModoDivision(), vistas(marcas), comensalId);
        marcas.stream().filter(a -> a.getComensal().getId().equals(comensalId)).forEach(asignaciones::delete);
        if (marcas.size() == 1) {
            item.setEstado(EstadoItem.SIN_ASIGNAR);
        }
        cuentas.registrarActividad(cuenta.getId(), Instant.now(reloj));
    }

    /** RN-10: los ítems sin dueño se reparten entre quienes aún no pagan. */
    @Transactional
    public int repartirRestante(Long comensalId) {
        Comensal yo = comensal(comensalId);
        Cuenta cuenta = cuentas.bloquear(yo.getCuenta().getId()).orElseThrow();
        List<Pago> listaPagos = pagos.findByCuentaIdOrderByIdAsc(cuenta.getId());
        Set<Long> conPago = listaPagos.stream()
                .filter(p -> p.getEstado().esValido() || p.getEstado().estaPendiente())
                .map(p -> p.getComensal().getId()).collect(Collectors.toSet());
        List<Comensal> sinPagar = comensales.findByCuentaIdOrderByOrdenAsc(cuenta.getId()).stream()
                .filter(c -> !conPago.contains(c.getId())).toList();
        politica.validarRepartirRestante(cuenta.getEstado(), cuenta.getModoDivision(), sinPagar.size());
        int repartidos = 0;
        for (ItemCuenta item : items.findByCuentaIdOrderByIdAsc(cuenta.getId())) {
            if (asignaciones.findByItemIdOrderByIdAsc(item.getId()).isEmpty()) {
                for (Comensal c : sinPagar) {
                    asignaciones.save(new AsignacionItem(item, c));
                }
                item.setEstado(EstadoItem.ASIGNADO);
                repartidos++;
            }
        }
        if (repartidos == 0) {
            throw new ReglaNegocioException("No quedan ítems sin marcar");
        }
        cuenta.setUltimaActividadEn(Instant.now(reloj));
        return repartidos;
    }

    // ---------- Apoyo ----------

    private Comensal comensal(Long comensalId) {
        return comensales.findById(comensalId)
                .orElseThrow(() -> new RecursoNoEncontradoException("Tu sesión en la mesa ya no es válida"));
    }

    private ItemCuenta itemBloqueado(Comensal yo, Long itemId) {
        ItemCuenta item = items.bloquear(itemId).orElseThrow(() -> new RecursoNoEncontradoException("Ítem inexistente"));
        if (!item.getCuenta().getId().equals(yo.getCuenta().getId())) {
            throw new ReglaNegocioException("El ítem no pertenece a tu mesa");
        }
        return item;
    }

    private static List<MarcaVista> vistas(List<AsignacionItem> marcas) {
        return marcas.stream()
                .map(a -> new MarcaVista(a.getComensal().getId(), a.getComensal().getAlias(), a.isCongelada()))
                .toList();
    }

    public record EntradaMesa(int mesa, boolean admiteAcceso, long participantes) {
    }

    public record ItemEstado(Long id, String nombre, long precioCentimos, boolean compartible, boolean marcadoPorMi,
                             boolean congelado, List<String> marcadoPor, long miCuotaCentimos) {
    }

    public record EstadoComensal(Long cuentaId, int mesa, String estado, String modo, Integer numeroPartes,
                                 int partesTomadas, long totalCentimos, long saldoCentimos, long miParteCentimos,
                                 long porPagarCentimos, long sinAsignarCentimos, String alias,
                                 boolean puedeCambiarModo, boolean tengoPagoPendiente, List<ItemEstado> items,
                                 List<ComensalEstado> comensales) {
    }

    /** CC-01: alias del comensal y su estado de pago (PENDIENTE, POR_CONFIRMAR, PAGADO). */
    public record ComensalEstado(String alias, String estadoPago) {
    }
}
