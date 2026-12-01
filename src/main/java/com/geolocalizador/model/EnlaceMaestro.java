package com.geolocalizador.model;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(
        name = "enlaces_maestros",
        indexes = {
                @Index(name = "idx_maestro_pais_zona", columnList = "pais, zona"),
                @Index(name = "idx_maestro_fecha_creacion", columnList = "fechaCreacion")
        }
)
public class EnlaceMaestro {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Version
    private Long version;

    @Column(nullable = false, unique = true, length = 64)
    private String token;

    @Column(nullable = false, length = 120)
    private String nombre;

    @Column(nullable = false, length = 80)
    private String pais;

    @Column(nullable = false, length = 100)
    private String zona;

    @Column(nullable = false, length = 64)
    private String pinSalt;

    @Column(nullable = false, length = 128)
    private String pinHash;

    @Column(nullable = false)
    private boolean activo;

    @Column(nullable = false)
    private int maxUsos;

    @Column(nullable = false)
    private int usosActuales;

    @Column(nullable = false, updatable = false)
    private Instant fechaCreacion;

    @Column(nullable = false)
    private Instant fechaExpiracion;

    public EnlaceMaestro() {
    }

    public EnlaceMaestro(String token,
                         String nombre,
                         String pais,
                         String zona,
                         String pinSalt,
                         String pinHash,
                         int maxUsos,
                         Instant fechaExpiracion) {
        this.token = token;
        this.nombre = nombre;
        this.pais = pais;
        this.zona = zona;
        this.pinSalt = pinSalt;
        this.pinHash = pinHash;
        this.activo = true;
        this.maxUsos = maxUsos;
        this.usosActuales = 0;
        this.fechaCreacion = Instant.now();
        this.fechaExpiracion = fechaExpiracion;
    }

    public boolean estaExpirado() {
        return Instant.now().isAfter(this.fechaExpiracion);
    }

    public boolean alcanzoLimite() {
        return this.usosActuales >= this.maxUsos;
    }

    public boolean estaDisponible() {
        return this.activo && !estaExpirado() && !alcanzoLimite();
    }

    public Long getId() {
        return id;
    }

    public String getToken() {
        return token;
    }

    public String getNombre() {
        return nombre;
    }

    public String getPais() {
        return pais;
    }

    public String getZona() {
        return zona;
    }

    public String getPinSalt() {
        return pinSalt;
    }

    public String getPinHash() {
        return pinHash;
    }

    public boolean isActivo() {
        return activo;
    }

    public void setActivo(boolean activo) {
        this.activo = activo;
    }

    public int getMaxUsos() {
        return maxUsos;
    }

    public int getUsosActuales() {
        return usosActuales;
    }

    public void incrementarUsos() {
        this.usosActuales += 1;
    }

    public Instant getFechaCreacion() {
        return fechaCreacion;
    }

    public Instant getFechaExpiracion() {
        return fechaExpiracion;
    }

    public void setFechaExpiracion(Instant fechaExpiracion) {
        this.fechaExpiracion = fechaExpiracion;
    }
}
