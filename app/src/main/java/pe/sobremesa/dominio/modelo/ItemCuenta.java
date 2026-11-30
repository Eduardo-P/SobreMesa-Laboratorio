package pe.sobremesa.dominio.modelo;

import jakarta.persistence.*;

/** Una unidad pedida en una cuenta. */
@Entity
@Table(name = "item_cuenta")
public class ItemCuenta {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "cuenta_id")
    private Cuenta cuenta;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "plato_id")
    private Plato plato;

    @Column(name = "nombre")
    private String nombre;

    @Column(name = "precio_centimos")
    private long precioCentimos;

    @Column(name = "compartible")
    private boolean compartible;

    @Enumerated(EnumType.STRING)
    @Column(name = "estado")
    private EstadoItem estado;

    @Version
    private long version;

    protected ItemCuenta() {
    }

    /** Copia nombre, precio y compartible del plato: un cambio posterior de la carta no altera la cuenta. */
    public ItemCuenta(Cuenta cuenta, Plato plato) {
        this.cuenta = cuenta;
        this.plato = plato;
        this.nombre = plato.getNombre();
        this.precioCentimos = plato.getPrecioCentimos();
        this.compartible = plato.isCompartible();
        this.estado = EstadoItem.SIN_ASIGNAR;
    }

    public Long getId() {
        return id;
    }

    public Cuenta getCuenta() {
        return cuenta;
    }

    public void setCuenta(Cuenta cuenta) {
        this.cuenta = cuenta;
    }

    public Plato getPlato() {
        return plato;
    }

    public void setPlato(Plato plato) {
        this.plato = plato;
    }

    public String getNombre() {
        return nombre;
    }

    public void setNombre(String nombre) {
        this.nombre = nombre;
    }

    public long getPrecioCentimos() {
        return precioCentimos;
    }

    public void setPrecioCentimos(long precioCentimos) {
        this.precioCentimos = precioCentimos;
    }

    public boolean isCompartible() {
        return compartible;
    }

    public void setCompartible(boolean compartible) {
        this.compartible = compartible;
    }

    public EstadoItem getEstado() {
        return estado;
    }

    public void setEstado(EstadoItem estado) {
        this.estado = estado;
    }
}
