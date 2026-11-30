package pe.sobremesa.dominio.modelo;

import jakarta.persistence.*;
import java.time.Instant;

/** Consumo de una mesa desde que se abre hasta que se cierra. */
@Entity
@Table(name = "cuenta")
public class Cuenta {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "mesa_id")
    private Mesa mesa;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "turno_id")
    private Turno turno;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "mozo_id")
    private Usuario mozo;

    @Enumerated(EnumType.STRING)
    @Column(name = "estado")
    private EstadoCuenta estado;

    @Enumerated(EnumType.STRING)
    @Column(name = "modo_division")
    private ModoDivision modoDivision;

    @Column(name = "numero_partes")
    private Integer numeroPartes;

    @Column(name = "pin")
    private String pin;

    @Column(name = "total_centimos")
    private long totalCentimos;

    @Column(name = "abierta_en")
    private Instant abiertaEn;

    @Column(name = "cuenta_pedida_en")
    private Instant cuentaPedidaEn;

    @Column(name = "ultima_actividad_en")
    private Instant ultimaActividadEn;

    @Column(name = "pagada_en")
    private Instant pagadaEn;

    @Column(name = "cerrada_en")
    private Instant cerradaEn;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "cerrada_por")
    private Usuario cerradaPor;

    @Version
    private long version;

    protected Cuenta() {
    }

    public Cuenta(Mesa mesa, Turno turno, Usuario mozo, Instant ahora) {
        this.mesa = mesa;
        this.turno = turno;
        this.mozo = mozo;
        this.estado = EstadoCuenta.ABIERTA;
        this.abiertaEn = ahora;
        this.ultimaActividadEn = ahora;
    }

    public Long getId() {
        return id;
    }

    public Mesa getMesa() {
        return mesa;
    }

    public void setMesa(Mesa mesa) {
        this.mesa = mesa;
    }

    public Turno getTurno() {
        return turno;
    }

    public void setTurno(Turno turno) {
        this.turno = turno;
    }

    public Usuario getMozo() {
        return mozo;
    }

    public void setMozo(Usuario mozo) {
        this.mozo = mozo;
    }

    public EstadoCuenta getEstado() {
        return estado;
    }

    public void setEstado(EstadoCuenta estado) {
        this.estado = estado;
    }

    public ModoDivision getModoDivision() {
        return modoDivision;
    }

    public void setModoDivision(ModoDivision modoDivision) {
        this.modoDivision = modoDivision;
    }

    public Integer getNumeroPartes() {
        return numeroPartes;
    }

    public void setNumeroPartes(Integer numeroPartes) {
        this.numeroPartes = numeroPartes;
    }

    public String getPin() {
        return pin;
    }

    public void setPin(String pin) {
        this.pin = pin;
    }

    public long getTotalCentimos() {
        return totalCentimos;
    }

    public void setTotalCentimos(long totalCentimos) {
        this.totalCentimos = totalCentimos;
    }

    public Instant getAbiertaEn() {
        return abiertaEn;
    }

    public void setAbiertaEn(Instant abiertaEn) {
        this.abiertaEn = abiertaEn;
    }

    public Instant getCuentaPedidaEn() {
        return cuentaPedidaEn;
    }

    public void setCuentaPedidaEn(Instant cuentaPedidaEn) {
        this.cuentaPedidaEn = cuentaPedidaEn;
    }

    public Instant getUltimaActividadEn() {
        return ultimaActividadEn;
    }

    public void setUltimaActividadEn(Instant ultimaActividadEn) {
        this.ultimaActividadEn = ultimaActividadEn;
    }

    public Instant getPagadaEn() {
        return pagadaEn;
    }

    public void setPagadaEn(Instant pagadaEn) {
        this.pagadaEn = pagadaEn;
    }

    public Instant getCerradaEn() {
        return cerradaEn;
    }

    public void setCerradaEn(Instant cerradaEn) {
        this.cerradaEn = cerradaEn;
    }

    public Usuario getCerradaPor() {
        return cerradaPor;
    }

    public void setCerradaPor(Usuario cerradaPor) {
        this.cerradaPor = cerradaPor;
    }
}
