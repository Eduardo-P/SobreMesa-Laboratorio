package pe.sobremesa.dominio.modelo;

import jakarta.persistence.*;
import java.time.Instant;

/** Persona que entra a la cuenta por el QR con un alias (sin cuenta de usuario). */
@Entity
@Table(name = "comensal")
public class Comensal {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "cuenta_id")
    private Cuenta cuenta;

    @Column(name = "alias")
    private String alias;

    @Column(name = "orden")
    private int orden;

    @Column(name = "creado_en")
    private Instant creadoEn;

    protected Comensal() {
    }

    public Comensal(Cuenta cuenta, String alias, int orden, Instant creadoEn) {
        this.cuenta = cuenta;
        this.alias = alias;
        this.orden = orden;
        this.creadoEn = creadoEn;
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

    public String getAlias() {
        return alias;
    }

    public void setAlias(String alias) {
        this.alias = alias;
    }

    public int getOrden() {
        return orden;
    }

    public void setOrden(int orden) {
        this.orden = orden;
    }

    public Instant getCreadoEn() {
        return creadoEn;
    }

    public void setCreadoEn(Instant creadoEn) {
        this.creadoEn = creadoEn;
    }
}
