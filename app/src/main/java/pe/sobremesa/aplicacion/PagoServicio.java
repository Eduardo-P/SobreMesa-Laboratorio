package pe.sobremesa.aplicacion;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import pe.sobremesa.dominio.modelo.AsignacionItem;
import pe.sobremesa.dominio.modelo.Comensal;
import pe.sobremesa.dominio.modelo.Cuenta;
import pe.sobremesa.dominio.modelo.EstadoCuenta;
import pe.sobremesa.dominio.modelo.EstadoItem;
import pe.sobremesa.dominio.modelo.EstadoPago;
import pe.sobremesa.dominio.modelo.ItemCuenta;
import pe.sobremesa.dominio.modelo.MedioPago;
import pe.sobremesa.dominio.modelo.ModoDivision;
import pe.sobremesa.dominio.modelo.Pago;
import pe.sobremesa.dominio.modelo.Usuario;
import pe.sobremesa.dominio.reglas.CalculadoraDivision;
import pe.sobremesa.dominio.reglas.ControlSaldo;
import pe.sobremesa.dominio.reglas.ControlSaldo.PagoVista;
import pe.sobremesa.dominio.reglas.ParametrosNegocio;
import pe.sobremesa.dominio.reglas.PoliticaCuenta;
import pe.sobremesa.dominio.reglas.ReglaNegocioException;
import pe.sobremesa.infraestructura.pasarela.PasarelaPago;
import pe.sobremesa.infraestructura.pasarela.PasarelaPago.ResultadoCobro;
import pe.sobremesa.infraestructura.persistencia.AsignacionItemRepositorio;
import pe.sobremesa.infraestructura.persistencia.ComensalRepositorio;
import pe.sobremesa.infraestructura.persistencia.CuentaRepositorio;
import pe.sobremesa.infraestructura.persistencia.ItemCuentaRepositorio;
import pe.sobremesa.infraestructura.persistencia.PagoRepositorio;

/**
 * Proceso P4: pagar por pasarela simulada o en efectivo y resolver el saldo (RF-09, RF-10, RF-11).
 * El pago bloquea la fila de la cuenta (decisión T6) para que dos pagos simultáneos no excedan el saldo.
 */
@Service
public class PagoServicio {

    private final CuentaRepositorio cuentas;
    private final ComensalRepositorio comensales;
    private final ItemCuentaRepositorio items;
    private final AsignacionItemRepositorio asignaciones;
    private final PagoRepositorio pagos;
    private final DivisionServicio division;
    private final CalculadoraDivision calculadora;
    private final ControlSaldo controlSaldo;
    private final PoliticaCuenta politica;
    private final ParametrosNegocio parametros;
    private final PasarelaPago pasarela;
    private final BitacoraServicio bitacora;
    private final Clock reloj;

    public PagoServicio(CuentaRepositorio cuentas, ComensalRepositorio comensales, ItemCuentaRepositorio items,
                        AsignacionItemRepositorio asignaciones, PagoRepositorio pagos, DivisionServicio division,
                        CalculadoraDivision calculadora, ControlSaldo controlSaldo, PoliticaCuenta politica,
                        ParametrosNegocio parametros, PasarelaPago pasarela, BitacoraServicio bitacora, Clock reloj) {
        this.cuentas = cuentas;
        this.comensales = comensales;
        this.items = items;
        this.asignaciones = asignaciones;
        this.pagos = pagos;
        this.division = division;
        this.calculadora = calculadora;
        this.controlSaldo = controlSaldo;
        this.politica = politica;
        this.parametros = parametros;
        this.pasarela = pasarela;
        this.bitacora = bitacora;
        this.reloj = reloj;
    }

    public static PagoVista vista(Pago p) {
        return new PagoVista(p.getComensal().getId(), p.getMedio(), p.getEstado(), p.getMontoCentimos(),
                p.getPartes() == null ? 0 : p.getPartes());
    }

    /** Partes iguales ya tomadas por pagos válidos o pendientes (RN-03). */
    public static int partesTomadas(List<PagoVista> vistas) {
        return vistas.stream().filter(p -> p.estado().esValido() || p.estado().estaPendiente())
                .mapToInt(PagoVista::partes).sum();
    }

    /** Datos de la pantalla de pago S11. */
    @Transactional(readOnly = true)
    public ResumenPago resumen(Long comensalId) {
        DivisionServicio.EstadoComensal estado = division.estado(comensalId);
        int restantes = estado.numeroPartes() == null ? 0 : estado.numeroPartes() - estado.partesTomadas();
        Set<Integer> propinas = new TreeSet<>(parametros.propinasPermitidas());
        return new ResumenPago(estado.mesa(), estado.alias(), estado.modo(), estado.porPagarCentimos(),
                estado.saldoCentimos(), restantes, estado.totalCentimos(), estado.numeroPartes(), estado.partesTomadas(),
                List.copyOf(propinas), estado.tengoPagoPendiente());
    }

    /** RF-09 y RF-10. Devuelve el pago creado; si la pasarela lo rechaza queda RECHAZADO y no cambia el saldo. */
    @Transactional
    public Pago pagar(Long comensalId, MedioPago medio, int propinaPorcentaje, Integer partes, String codigoTarjeta) {
        Comensal yo = comensales.findById(comensalId)
                .orElseThrow(() -> new RecursoNoEncontradoException("Tu sesión en la mesa ya no es válida"));
        Cuenta cuenta = cuentas.bloquear(yo.getCuenta().getId()).orElseThrow();
        if (!politica.admiteAcceso(cuenta.getEstado())) {
            throw new ReglaNegocioException("La cuenta ya no admite pagos");
        }
        if (cuenta.getModoDivision() == null) {
            throw new ReglaNegocioException("Primero elijan cómo dividir la cuenta");
        }
        if (medio == null) {
            throw new ReglaNegocioException("Elige un medio de pago");
        }
        List<Pago> existentes = pagos.findByCuentaIdOrderByIdAsc(cuenta.getId());
        List<PagoVista> vistas = existentes.stream().map(PagoServicio::vista).toList();
        if (vistas.stream().anyMatch(p -> p.comensalId() == comensalId && p.estado().estaPendiente())) {
            throw new ReglaNegocioException("Ya tienes un pago por confirmar");
        }

        long monto;
        Integer partesPagadas = null;
        if (cuenta.getModoDivision() == ModoDivision.IGUALES) {
            int cantidad = partes == null ? 1 : partes;
            monto = calculadora.montoDePartes(cuenta.getTotalCentimos(), cuenta.getNumeroPartes(), partesTomadas(vistas),
                    cantidad);
            partesPagadas = cantidad;
        } else {
            monto = division.estado(comensalId).porPagarCentimos();
            if (monto <= 0) {
                throw new ReglaNegocioException("No tienes monto pendiente: marca primero lo que consumiste");
            }
        }
        controlSaldo.validarPago(monto, cuenta.getTotalCentimos(), vistas);
        long propina = calculadora.propina(monto, propinaPorcentaje);

        Instant ahora = Instant.now(reloj);
        Pago pago = pagos.save(new Pago(cuenta, yo, medio, monto, propina, partesPagadas, ahora));
        congelar(yo, true);
        cuenta.setEstado(EstadoCuenta.EN_PAGO);
        cuenta.setUltimaActividadEn(ahora);

        if (medio == MedioPago.PASARELA) {
            ResultadoCobro resultado = pasarela.cobrar(monto + propina, "CTA-" + cuenta.getId() + "-P" + pago.getId(),
                    codigoTarjeta);
            pago.setResueltoEn(Instant.now(reloj));
            if (resultado.aprobado()) {
                pago.setEstado(EstadoPago.APROBADO);
                pago.setReferencia(resultado.codigoOperacion());
            } else {
                pago.setEstado(EstadoPago.RECHAZADO);
                pago.setReferencia("RECHAZADO");
            }
            actualizarTrasResolver(cuenta, yo);
        }
        return pago;
    }

    /** RN-09: el mozo o cajero confirma el efectivo recibido. */
    @Transactional
    public void confirmarEfectivo(Long pagoId, Usuario usuario) {
        Pago pago = pagoBloqueado(pagoId);
        controlSaldo.validarResolucionEfectivo(vista(pago));
        pago.setEstado(EstadoPago.CONFIRMADO);
        pago.setResueltoEn(Instant.now(reloj));
        pago.setResueltoPor(usuario);
        pago.setReferencia("EFE-" + pago.getId());
        actualizarTrasResolver(pago.getCuenta(), pago.getComensal());
        bitacora.registrar(usuario, "CONFIRMAR_EFECTIVO", "pago", pagoId, null,
                pago.getComensal().getAlias() + ": " + pe.sobremesa.dominio.reglas.Dinero.formato(pago.getMontoCentimos()));
    }

    /** RN-09: el efectivo no se recibió; el pago pasa a RECHAZADO y se descongelan las marcas (RN-06). */
    @Transactional
    public void rechazarEfectivo(Long pagoId, Usuario usuario) {
        Pago pago = pagoBloqueado(pagoId);
        controlSaldo.validarResolucionEfectivo(vista(pago));
        pago.setEstado(EstadoPago.RECHAZADO);
        pago.setResueltoEn(Instant.now(reloj));
        pago.setResueltoPor(usuario);
        actualizarTrasResolver(pago.getCuenta(), pago.getComensal());
        bitacora.registrar(usuario, "RECHAZAR_EFECTIVO", "pago", pagoId, null,
                pago.getComensal().getAlias() + ": " + pe.sobremesa.dominio.reglas.Dinero.formato(pago.getMontoCentimos()));
    }

    @Transactional(readOnly = true)
    public Constancia constancia(Long pagoId, Long comensalId) {
        Pago pago = pagos.findById(pagoId).orElseThrow(() -> new RecursoNoEncontradoException("Pago inexistente"));
        if (!pago.getComensal().getId().equals(comensalId)) {
            throw new RecursoNoEncontradoException("Pago inexistente");
        }
        Cuenta cuenta = pago.getCuenta();
        long saldo = controlSaldo.saldo(cuenta.getTotalCentimos(),
                pagos.findByCuentaIdOrderByIdAsc(cuenta.getId()).stream().map(PagoServicio::vista).toList());
        return new Constancia(pago.getId(), cuenta.getMesa().getNumero(), pago.getComensal().getAlias(), pago.getMedio(),
                pago.getEstado(), pago.getMontoCentimos(), pago.getPropinaCentimos(), pago.getReferencia(),
                pago.getCreadoEn(), saldo, cuenta.getEstado());
    }

    // ---------- Apoyo ----------

    private Pago pagoBloqueado(Long pagoId) {
        Pago pago = pagos.findById(pagoId).orElseThrow(() -> new RecursoNoEncontradoException("Pago inexistente"));
        cuentas.bloquear(pago.getCuenta().getId());
        return pago;
    }

    /** Recalcula el estado de la cuenta y de los ítems después de resolver un pago. */
    private void actualizarTrasResolver(Cuenta cuenta, Comensal comensal) {
        List<PagoVista> vistas = pagos.findByCuentaIdOrderByIdAsc(cuenta.getId()).stream().map(PagoServicio::vista).toList();
        boolean sigueActivo = vistas.stream()
                .anyMatch(p -> p.comensalId() == comensal.getId() && (p.estado().esValido() || p.estado().estaPendiente()));
        if (!sigueActivo) {
            congelar(comensal, false);
        }
        EstadoCuenta nuevo = controlSaldo.estadoSegunPagos(cuenta.getTotalCentimos(), vistas);
        Instant ahora = Instant.now(reloj);
        cuenta.setEstado(nuevo);
        cuenta.setUltimaActividadEn(ahora);
        if (nuevo == EstadoCuenta.PAGADA) {
            cuenta.setPagadaEn(ahora);
            for (ItemCuenta item : items.findByCuentaIdOrderByIdAsc(cuenta.getId())) {
                item.setEstado(EstadoItem.PAGADO);
            }
        }
    }

    /** RN-06: congela o descongela las marcas del comensal. */
    private void congelar(Comensal comensal, boolean congelada) {
        for (AsignacionItem a : asignaciones.findByComensalId(comensal.getId())) {
            a.setCongelada(congelada);
        }
    }

    public record ResumenPago(int mesa, String alias, String modo, long porPagarCentimos, long saldoCentimos,
                              int partesRestantes, long totalCentimos, Integer numeroPartes, int partesTomadas,
                              List<Integer> propinas, boolean tengoPagoPendiente) {
    }

    public record Constancia(Long pagoId, int mesa, String alias, MedioPago medio, EstadoPago estado,
                             long montoCentimos, long propinaCentimos, String referencia, Instant fecha,
                             long saldoCentimos, EstadoCuenta estadoCuenta) {
    }
}
