package pe.sobremesa.dominio.modelo;

import jakarta.persistence.*;

/** Plato de la carta (RF-03). */
@Entity
@Table(name = "plato")
public class Plato {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "nombre")
    private String nombre;

    @Column(name = "categoria")
    private String categoria;

    @Column(name = "precio_centimos")
    private long precioCentimos;

    @Column(name = "compartible")
    private boolean compartible;

    @Column(name = "activo")
    private boolean activo;

    protected Plato() {
    }

    public Plato(String nombre, String categoria, long precioCentimos, boolean compartible) {
        this.nombre = nombre;
        this.categoria = categoria;
        this.precioCentimos = precioCentimos;
        this.compartible = compartible;
        this.activo = true;
    }

    public Long getId() {
        return id;
    }

    public String getNombre() {
        return nombre;
    }

    public void setNombre(String nombre) {
        this.nombre = nombre;
    }

    public String getCategoria() {
        return categoria;
    }

    public void setCategoria(String categoria) {
        this.categoria = categoria;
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

    public boolean isActivo() {
        return activo;
    }

    public void setActivo(boolean activo) {
        this.activo = activo;
    }
}
