package pe.sobremesa.web;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

import org.springframework.stereotype.Component;

import pe.sobremesa.dominio.reglas.Dinero;

/** Utilidades de presentación disponibles en las plantillas como ${@vistas}. */
@Component("vistas")
public class Vistas {

    private static final ZoneId LIMA = ZoneId.of("America/Lima");
    private static final DateTimeFormatter FECHA_HORA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm:ss");

    public String soles(long centimos) {
        return Dinero.formato(centimos);
    }

    public String fecha(Instant instante) {
        return instante == null ? "—" : FECHA_HORA.format(instante.atZone(LIMA));
    }

    public String hora(Instant instante) {
        return instante == null ? "—" : HORA.format(instante.atZone(LIMA));
    }

    /** El personal ve etiquetas comprensibles en lugar de los estados técnicos (SDD §9). */
    public String estadoCuenta(Object estado) {
        if (estado == null) {
            return "Libre";
        }
        return switch (estado.toString()) {
            case "ABIERTA" -> "Tomando pedido";
            case "EN_DIVISION" -> "Dividiendo";
            case "EN_PAGO" -> "Pagando";
            case "PAGADA" -> "Pagada";
            case "CERRADA" -> "Cerrada";
            case "ANULADA" -> "Anulada";
            default -> estado.toString();
        };
    }

    public String estadoPago(Object estado) {
        return switch (estado.toString()) {
            case "INICIADO" -> "Procesando";
            case "POR_CONFIRMAR" -> "Por confirmar";
            case "APROBADO" -> "Aprobado";
            case "CONFIRMADO" -> "Confirmado";
            case "RECHAZADO" -> "Rechazado";
            default -> estado.toString();
        };
    }

    public String medio(Object medio) {
        return "EFECTIVO".equals(medio.toString()) ? "Efectivo" : "Pago en línea";
    }
}
