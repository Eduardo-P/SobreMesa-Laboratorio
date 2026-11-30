package pe.sobremesa.dominio.reglas;

/** RN-13 (turno) y RN-14 (una cuenta viva por mesa). */
public class PoliticaTurno {

    /** Solo puede haber un turno ABIERTO. */
    public void validarAperturaTurno(boolean existeTurnoAbierto) {
        if (existeTurnoAbierto) {
            throw new ReglaNegocioException("Ya hay un turno abierto");
        }
    }

    /** No se cierra un turno con cuentas que no estén CERRADA o ANULADA. */
    public void validarCierreTurno(boolean turnoAbierto, long cuentasVivas) {
        if (!turnoAbierto) {
            throw new ReglaNegocioException("No hay un turno abierto");
        }
        if (cuentasVivas > 0) {
            throw new ReglaNegocioException("No se puede cerrar el turno: quedan " + cuentasVivas
                    + (cuentasVivas == 1 ? " cuenta abierta" : " cuentas abiertas"));
        }
    }

    /** Abrir una mesa exige turno abierto, mesa activa y que no tenga otra cuenta viva. */
    public void validarAperturaMesa(boolean turnoAbierto, boolean mesaActiva, boolean mesaConCuentaViva) {
        if (!turnoAbierto) {
            throw new ReglaNegocioException("No hay un turno abierto: pide al cajero que abra el turno");
        }
        if (!mesaActiva) {
            throw new ReglaNegocioException("La mesa está desactivada");
        }
        if (mesaConCuentaViva) {
            throw new ReglaNegocioException("La mesa ya tiene una cuenta en curso");
        }
    }
}
