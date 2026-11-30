package pe.sobremesa.dominio.reglas;

/**
 * Monto en céntimos enteros (decisión T4). Inmutable.
 * La única operación con redondeo es {@link #porcentaje(int)} (RN-05).
 */
public record Dinero(long centimos) implements Comparable<Dinero> {

    public static final Dinero CERO = new Dinero(0);

    public static Dinero de(long centimos) {
        return new Dinero(centimos);
    }

    public Dinero sumar(Dinero otro) {
        return new Dinero(Math.addExact(centimos, otro.centimos));
    }

    public Dinero restar(Dinero otro) {
        return new Dinero(Math.subtractExact(centimos, otro.centimos));
    }

    /** Porcentaje redondeado al céntimo más cercano; el medio céntimo sube (RN-05). */
    public Dinero porcentaje(int porcentaje) {
        if (porcentaje < 0) {
            throw new ReglaNegocioException("El porcentaje no puede ser negativo");
        }
        long producto = Math.multiplyExact(centimos, (long) porcentaje);
        return new Dinero((producto + 50) / 100);
    }

    public boolean esCero() {
        return centimos == 0;
    }

    public boolean esPositivo() {
        return centimos > 0;
    }

    @Override
    public int compareTo(Dinero otro) {
        return Long.compare(centimos, otro.centimos);
    }

    /** Formato peruano: "S/ 1 234,50". */
    public String formato() {
        return formato(centimos);
    }

    public static String formato(long centimos) {
        String signo = centimos < 0 ? "-" : "";
        long abs = Math.abs(centimos);
        long soles = abs / 100;
        long cent = abs % 100;
        String miles = String.format("%,d", soles).replace(',', ' ');
        return "S/ " + signo + miles + "," + (cent < 10 ? "0" : "") + cent;
    }

    @Override
    public String toString() {
        return formato();
    }
}
