package pe.sobremesa.dominio.modelo;

import jakarta.persistence.*;
import java.time.Instant;

/** Pago de un comensal por pasarela simulada o en efectivo. */
@Entity
@Table(name = "pago")
public class Pago {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "cuenta_id")
    private Cuenta cuenta;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "comensal_id")
    private Comensal comensal;

    @Enumerated(EnumType.STRING)
    @Column(name = "medio")
    private MedioPago medio;

    @Column(name = "monto_centimos")
    private long montoCentimos;

    @Column(name = "propina_centimos")
    private long propinaCentimos;

    @Column(name = "partes")
    private Integer partes;

    @Enumerated(EnumType.STRING)
    @Column(name = "estado")
    private EstadoPago estado;

    @Column(name = "referencia")
    private String referencia;

    @Column(name = "creado_en")
    private Instant creadoEn;

    @Column(name = "resuelto_en")
    private Instant resueltoEn;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "resuelto_por")
    private Usuario resueltoPor;

    protected Pago() {
    }

    public Pago(Cuenta cuenta, Comensal comensal, MedioPago medio, long montoCentimos, long propinaCentimos,
                Integer partes, Instant creadoEn) {
        this.cuenta = cuenta;
        this.comensal = comensal;
        this.medio = medio;
        this.montoCentimos = montoCentimos;
        this.propinaCentimos = propinaCentimos;
        this.partes = partes;
        this.estado = medio == MedioPago.EFECTIVO ? EstadoPago.POR_CONFIRMAR : EstadoPago.INICIADO;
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

    public Comensal getComensal() {
        return comensal;
    }

    public void setComensal(Comensal comensal) {
        this.comensal = comensal;
    }

    public MedioPago getMedio() {
        return medio;
    }

    public void setMedio(MedioPago medio) {
        this.medio = medio;
    }

    public long getMontoCentimos() {
        return montoCentimos;
    }

    public void setMontoCentimos(long montoCentimos) {
        this.montoCentimos = montoCentimos;
    }

    public long getPropinaCentimos() {
        return propinaCentimos;
    }

    public void setPropinaCentimos(long propinaCentimos) {
        this.propinaCentimos = propinaCentimos;
    }

    public Integer getPartes() {
        return partes;
    }

    public void setPartes(Integer partes) {
        this.partes = partes;
    }

    public EstadoPago getEstado() {
        return estado;
    }

    public void setEstado(EstadoPago estado) {
        this.estado = estado;
    }

    public String getReferencia() {
        return referencia;
    }

    public void setReferencia(String referencia) {
        this.referencia = referencia;
    }

    public Instant getCreadoEn() {
        return creadoEn;
    }

    public void setCreadoEn(Instant creadoEn) {
        this.creadoEn = creadoEn;
    }

    public Instant getResueltoEn() {
        return resueltoEn;
    }

    public void setResueltoEn(Instant resueltoEn) {
        this.resueltoEn = resueltoEn;
    }

    public Usuario getResueltoPor() {
        return resueltoPor;
    }

    public void setResueltoPor(Usuario resueltoPor) {
        this.resueltoPor = resueltoPor;
    }
}
