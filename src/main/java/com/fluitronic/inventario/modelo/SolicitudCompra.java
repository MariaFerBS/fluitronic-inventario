package com.fluitronic.inventario.modelo;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "solicitud_compra")
public class SolicitudCompra {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_solicitud")
    private Long idSolicitud;

    @NotBlank
    @Size(max = 30)
    @Column(name = "codigo_requerimiento", nullable = false, unique = true, length = 30)
    private String codigoRequerimiento;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_usuario_almacen", nullable = false)
    private Usuario usuarioAlmacen;

    @Column(name = "fecha_emision", nullable = false, updatable = false)
    private LocalDateTime fechaEmision;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "estado", nullable = false, length = 20)
    private EstadoSolicitudCompra estado = EstadoSolicitudCompra.BORRADOR;

    @Size(max = 500)
    @Column(name = "observaciones_taller", length = 500)
    private String observacionesTaller;

    @OneToMany(mappedBy = "solicitud", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<DetalleSolicitudCompra> detalles = new ArrayList<>();

    public SolicitudCompra() {
    }

    @PrePersist
    protected void onCreate() {
        if (this.fechaEmision == null) {
            this.fechaEmision = LocalDateTime.now();
        }
        if (this.estado == null) {
            this.estado = EstadoSolicitudCompra.BORRADOR;
        }
    }

    public void agregarDetalle(DetalleSolicitudCompra detalle) {
        detalle.setSolicitud(this);
        this.detalles.add(detalle);
    }

    public Long getIdSolicitud() {
        return idSolicitud;
    }

    public void setIdSolicitud(Long idSolicitud) {
        this.idSolicitud = idSolicitud;
    }

    public String getCodigoRequerimiento() {
        return codigoRequerimiento;
    }

    public void setCodigoRequerimiento(String codigoRequerimiento) {
        this.codigoRequerimiento = codigoRequerimiento;
    }

    public Usuario getUsuarioAlmacen() {
        return usuarioAlmacen;
    }

    public void setUsuarioAlmacen(Usuario usuarioAlmacen) {
        this.usuarioAlmacen = usuarioAlmacen;
    }

    public LocalDateTime getFechaEmision() {
        return fechaEmision;
    }

    public void setFechaEmision(LocalDateTime fechaEmision) {
        this.fechaEmision = fechaEmision;
    }

    public EstadoSolicitudCompra getEstado() {
        return estado;
    }

    public void setEstado(EstadoSolicitudCompra estado) {
        this.estado = estado;
    }

    public String getObservacionesTaller() {
        return observacionesTaller;
    }

    public void setObservacionesTaller(String observacionesTaller) {
        this.observacionesTaller = observacionesTaller;
    }

    public List<DetalleSolicitudCompra> getDetalles() {
        return detalles;
    }

    public void setDetalles(List<DetalleSolicitudCompra> detalles) {
        this.detalles = detalles;
    }
}
