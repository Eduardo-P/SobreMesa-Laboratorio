package pe.sobremesa.dominio.modelo;

import jakarta.persistence.*;
import java.time.Instant;

/** Turno de caja (RN-13). */
@Entity
@Table(name = "turno")
public class Turno {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(name = "estado")
    private EstadoTurno estado;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "abierto_por")
    private Usuario abiertoPor;

    @Column(name = "abierto_en")
    private Instant abiertoEn;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "cerrado_por")
    private Usuario cerradoPor;

    @Column(name = "cerrado_en")
    private Instant cerradoEn;

    protected Turno() {
    }

    public Turno(Usuario abiertoPor, Instant abiertoEn) {
        this.estado = EstadoTurno.ABIERTO;
        this.abiertoPor = abiertoPor;
        this.abiertoEn = abiertoEn;
    }

    public Long getId() {
        return id;
    }

    public EstadoTurno getEstado() {
        return estado;
    }

    public void setEstado(EstadoTurno estado) {
        this.estado = estado;
    }

    public Usuario getAbiertoPor() {
        return abiertoPor;
    }

    public void setAbiertoPor(Usuario abiertoPor) {
        this.abiertoPor = abiertoPor;
    }

    public Instant getAbiertoEn() {
        return abiertoEn;
    }

    public void setAbiertoEn(Instant abiertoEn) {
        this.abiertoEn = abiertoEn;
    }

    public Usuario getCerradoPor() {
        return cerradoPor;
    }

    public void setCerradoPor(Usuario cerradoPor) {
        this.cerradoPor = cerradoPor;
    }

    public Instant getCerradoEn() {
        return cerradoEn;
    }

    public void setCerradoEn(Instant cerradoEn) {
        this.cerradoEn = cerradoEn;
    }
}
