package pe.sobremesa.dominio.modelo;

import jakarta.persistence.*;
import java.time.Instant;

/** Registro de operaciones sensibles: correcciones, anulaciones, cierres y efectivos. */
@Entity
@Table(name = "bitacora")
public class Bitacora {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "usuario_id")
    private Usuario usuario;

    @Column(name = "accion")
    private String accion;

    @Column(name = "entidad")
    private String entidad;

    @Column(name = "entidad_id")
    private Long entidadId;

    @Column(name = "motivo")
    private String motivo;

    @Column(name = "detalle")
    private String detalle;

    @Column(name = "creado_en")
    private Instant creadoEn;

    protected Bitacora() {
    }

    public Bitacora(Usuario usuario, String accion, String entidad, Long entidadId, String motivo, String detalle,
                    Instant creadoEn) {
        this.usuario = usuario;
        this.accion = accion;
        this.entidad = entidad;
        this.entidadId = entidadId;
        this.motivo = motivo;
        this.detalle = detalle;
        this.creadoEn = creadoEn;
    }

    public Long getId() {
        return id;
    }

    public Usuario getUsuario() {
        return usuario;
    }

    public void setUsuario(Usuario usuario) {
        this.usuario = usuario;
    }

    public String getAccion() {
        return accion;
    }

    public void setAccion(String accion) {
        this.accion = accion;
    }

    public String getEntidad() {
        return entidad;
    }

    public void setEntidad(String entidad) {
        this.entidad = entidad;
    }

    public Long getEntidadId() {
        return entidadId;
    }

    public void setEntidadId(Long entidadId) {
        this.entidadId = entidadId;
    }

    public String getMotivo() {
        return motivo;
    }

    public void setMotivo(String motivo) {
        this.motivo = motivo;
    }

    public String getDetalle() {
        return detalle;
    }

    public void setDetalle(String detalle) {
        this.detalle = detalle;
    }

    public Instant getCreadoEn() {
        return creadoEn;
    }

    public void setCreadoEn(Instant creadoEn) {
        this.creadoEn = creadoEn;
    }
}
