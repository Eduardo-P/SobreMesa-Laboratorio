package pe.sobremesa.dominio.reglas;

import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.List;

import pe.sobremesa.dominio.modelo.EstadoCuenta;
import pe.sobremesa.dominio.modelo.ModoDivision;

/**
 * Reglas sobre el ciclo de vida de la cuenta y la participación de los comensales:
 * RN-02, RN-06, RN-07, RN-08, RN-10, RN-11, RN-12, RN-15, RN-16.
 */
public class PoliticaCuenta {

    private final ParametrosNegocio parametros;

    public PoliticaCuenta(ParametrosNegocio parametros) {
        this.parametros = parametros;
    }

    /** Pedido editable por el mozo: solo mientras la cuenta está ABIERTA. */
    public void validarEdicionPedido(EstadoCuenta estado) {
        if (estado != EstadoCuenta.ABIERTA) {
            throw new ReglaNegocioException("El pedido ya no se puede modificar: la cuenta está " + estado);
        }
    }

    /** Pedir la cuenta: ABIERTA y con al menos un ítem. */
    public void validarPedirCuenta(EstadoCuenta estado, int numeroItems) {
        validarEdicionPedido(estado);
        if (numeroItems < 1) {
            throw new ReglaNegocioException("No se puede pedir la cuenta de una mesa sin ítems");
        }
    }

    /** RN-08. Solo se entra por el QR cuando la cuenta está EN_DIVISION o EN_PAGO. */
    public boolean admiteAcceso(EstadoCuenta estado) {
        return estado == EstadoCuenta.EN_DIVISION || estado == EstadoCuenta.EN_PAGO;
    }

    /** RN-08. Registra un PIN incorrecto; al llegar al máximo de intentos bloquea la sesión. */
    public IntentosPin registrarFalloPin(IntentosPin intentos, Instant ahora) {
        int fallos = intentos.fallos() + 1;
        if (fallos >= parametros.intentosPin()) {
            return new IntentosPin(0, ahora.plus(Duration.ofMinutes(parametros.minutosBloqueoPin())));
        }
        return new IntentosPin(fallos, intentos.bloqueadoHasta());
    }

    /** RN-08. La sesión está bloqueada mientras no pase la hora de desbloqueo. */
    public boolean estaBloqueado(IntentosPin intentos, Instant ahora) {
        return intentos.bloqueadoHasta() != null && ahora.isBefore(intentos.bloqueadoHasta());
    }

    /** RN-16. Alias de 2 a 20 caracteres, único en la cuenta (sin distinguir mayúsculas). */
    public String validarAlias(String alias, Collection<String> aliasExistentes) {
        String limpio = alias == null ? "" : alias.strip();
        if (limpio.length() < 2 || limpio.length() > 20) {
            throw new ReglaNegocioException("El alias debe tener entre 2 y 20 caracteres");
        }
        boolean repetido = aliasExistentes.stream().anyMatch(a -> a.equalsIgnoreCase(limpio));
        if (repetido) {
            throw new ReglaNegocioException("El alias \"" + limpio + "\" ya está en uso en esta mesa");
        }
        return limpio;
    }

    /** RN-07. El modo y las partes solo cambian sin pagos iniciados. */
    public void validarCambioModo(EstadoCuenta estado, boolean hayPagosIniciados) {
        if (!admiteAcceso(estado)) {
            throw new ReglaNegocioException("La cuenta no está en división");
        }
        if (hayPagosIniciados) {
            throw new ReglaNegocioException("El modo ya no se puede cambiar: hay pagos iniciados");
        }
    }

    /**
     * RN-02 y RN-06. Un comensal marca un ítem.
     *
     * @param marcas marcas actuales del ítem
     */
    public void validarMarca(EstadoCuenta estado, ModoDivision modo, boolean compartible,
                             List<MarcaVista> marcas, long comensalId) {
        validarModoConsumo(estado, modo);
        if (marcas.stream().anyMatch(m -> m.comensalId() == comensalId)) {
            throw new ReglaNegocioException("Ya marcaste este ítem");
        }
        if (marcas.stream().anyMatch(MarcaVista::congelada)) {
            throw new ReglaNegocioException("Este ítem ya está incluido en un pago y no admite cambios");
        }
        if (!compartible && !marcas.isEmpty()) {
            throw new ReglaNegocioException("Este ítem ya fue tomado por " + marcas.get(0).alias());
        }
    }

    /** RN-06. Un comensal quita su marca, si el ítem no está congelado. */
    public void validarDesmarca(EstadoCuenta estado, ModoDivision modo, List<MarcaVista> marcas, long comensalId) {
        validarModoConsumo(estado, modo);
        if (marcas.stream().noneMatch(m -> m.comensalId() == comensalId)) {
            throw new ReglaNegocioException("No habías marcado este ítem");
        }
        if (marcas.stream().anyMatch(MarcaVista::congelada)) {
            throw new ReglaNegocioException("Este ítem ya está incluido en un pago y no admite cambios");
        }
    }

    /** RN-10. "Repartir lo que falta" solo en modo consumo y si queda alguien sin pagar. */
    public void validarRepartirRestante(EstadoCuenta estado, ModoDivision modo, int comensalesSinPagar) {
        validarModoConsumo(estado, modo);
        if (comensalesSinPagar < 1) {
            throw new ReglaNegocioException("Todos los comensales ya pagaron; no hay a quién repartir");
        }
    }

    private void validarModoConsumo(EstadoCuenta estado, ModoDivision modo) {
        if (!admiteAcceso(estado)) {
            throw new ReglaNegocioException("La cuenta no está en división");
        }
        if (modo != ModoDivision.CONSUMO) {
            throw new ReglaNegocioException("Esta acción solo está disponible en el modo \"Cada uno lo suyo\"");
        }
    }

    /** RN-11. Cuenta en división o pago con más de N minutos sin actividad. */
    public boolean tieneAlertaInactividad(EstadoCuenta estado, Instant ultimaActividad, Instant ahora) {
        if (!admiteAcceso(estado) || ultimaActividad == null) {
            return false;
        }
        return Duration.between(ultimaActividad, ahora).compareTo(Duration.ofMinutes(parametros.minutosInactividad())) > 0;
    }

    /** RN-12. Corrección tras pedir la cuenta: sin pagos iniciados y con motivo. */
    public void validarCorreccion(EstadoCuenta estado, boolean hayPagosIniciados, String motivo) {
        if (estado != EstadoCuenta.EN_DIVISION) {
            throw new ReglaNegocioException("Solo se corrige una cuenta en división sin pagos");
        }
        if (hayPagosIniciados) {
            throw new ReglaNegocioException("No se puede corregir: la cuenta ya tiene pagos iniciados");
        }
        exigirMotivo(motivo);
    }

    /** RN-15. Anulación: ABIERTA o EN_DIVISION, sin pagos válidos y con motivo. */
    public void validarAnulacion(EstadoCuenta estado, boolean hayPagosValidos, String motivo) {
        if (estado != EstadoCuenta.ABIERTA && estado != EstadoCuenta.EN_DIVISION) {
            throw new ReglaNegocioException("Solo se anula una cuenta abierta o en división");
        }
        if (hayPagosValidos) {
            throw new ReglaNegocioException("No se puede anular: la cuenta tiene pagos válidos");
        }
        exigirMotivo(motivo);
    }

    /** Cierre de cuenta por el cajero: solo PAGADA. */
    public void validarCierre(EstadoCuenta estado) {
        if (estado != EstadoCuenta.PAGADA) {
            throw new ReglaNegocioException("Solo se cierra una cuenta pagada");
        }
    }

    private static void exigirMotivo(String motivo) {
        if (motivo == null || motivo.strip().length() < 5) {
            throw new ReglaNegocioException("El motivo es obligatorio (al menos 5 caracteres)");
        }
    }

    /** Marca de un comensal sobre un ítem, vista por las reglas. */
    public record MarcaVista(long comensalId, String alias, boolean congelada) {
    }

    /** Intentos fallidos de PIN de una sesión (RN-08). */
    public record IntentosPin(int fallos, Instant bloqueadoHasta) {

        public static IntentosPin ninguno() {
            return new IntentosPin(0, null);
        }
    }
}
