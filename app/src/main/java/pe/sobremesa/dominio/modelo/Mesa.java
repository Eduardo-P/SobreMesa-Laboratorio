package pe.sobremesa.dominio.modelo;

import jakarta.persistence.*;

/** Mesa del local con su token de QR (RF-04). */
@Entity
@Table(name = "mesa")
public class Mesa {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "numero")
    private int numero;

    @Column(name = "capacidad")
    private int capacidad;

    @Column(name = "token_qr")
    private String tokenQr;

    @Column(name = "activa")
    private boolean activa;

    protected Mesa() {
    }

    public Mesa(int numero, int capacidad, String tokenQr) {
        this.numero = numero;
        this.capacidad = capacidad;
        this.tokenQr = tokenQr;
        this.activa = true;
    }

    public Long getId() {
        return id;
    }

    public int getNumero() {
        return numero;
    }

    public void setNumero(int numero) {
        this.numero = numero;
    }

    public int getCapacidad() {
        return capacidad;
    }

    public void setCapacidad(int capacidad) {
        this.capacidad = capacidad;
    }

    public String getTokenQr() {
        return tokenQr;
    }

    public void setTokenQr(String tokenQr) {
        this.tokenQr = tokenQr;
    }

    public boolean isActiva() {
        return activa;
    }

    public void setActiva(boolean activa) {
        this.activa = activa;
    }
}
