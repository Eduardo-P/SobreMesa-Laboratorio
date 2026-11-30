package pe.sobremesa.dominio.modelo;

import jakarta.persistence.*;

/** Marca de un comensal sobre un ítem (RN-01, RN-02, RN-06). */
@Entity
@Table(name = "asignacion_item")
public class AsignacionItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "item_id")
    private ItemCuenta item;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "comensal_id")
    private Comensal comensal;

    @Column(name = "congelada")
    private boolean congelada;

    protected AsignacionItem() {
    }

    public AsignacionItem(ItemCuenta item, Comensal comensal) {
        this.item = item;
        this.comensal = comensal;
    }

    public Long getId() {
        return id;
    }

    public ItemCuenta getItem() {
        return item;
    }

    public void setItem(ItemCuenta item) {
        this.item = item;
    }

    public Comensal getComensal() {
        return comensal;
    }

    public void setComensal(Comensal comensal) {
        this.comensal = comensal;
    }

    public boolean isCongelada() {
        return congelada;
    }

    public void setCongelada(boolean congelada) {
        this.congelada = congelada;
    }
}
