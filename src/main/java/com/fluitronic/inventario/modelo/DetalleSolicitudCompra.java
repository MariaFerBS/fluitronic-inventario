package com.fluitronic.inventario.modelo;

import jakarta.persistence.*;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@Entity
@Table(name = "detalle_solicitud_compra")
public class DetalleSolicitudCompra {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_det_solicitud")
    private Long idDetSolicitud;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_solicitud", nullable = false)
    private SolicitudCompra solicitud;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_insumo")
    private InsumoHerramienta insumo;

    @NotNull
    @Min(1)
    @Column(name = "cantidad_requerida", nullable = false)
    private Integer cantidadRequerida;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_proveedor_sugerido")
    private Proveedor proveedorSugerido;

    @Size(max = 255)
    @Column(name = "especificacion_tecnica_nuevo", length = 255)
    private String especificacionTecnicaNuevo;

    public DetalleSolicitudCompra() {
    }

    public Long getIdDetSolicitud() {
        return idDetSolicitud;
    }

    public void setIdDetSolicitud(Long idDetSolicitud) {
        this.idDetSolicitud = idDetSolicitud;
    }

    public SolicitudCompra getSolicitud() {
        return solicitud;
    }

    public void setSolicitud(SolicitudCompra solicitud) {
        this.solicitud = solicitud;
    }

    public InsumoHerramienta getInsumo() {
        return insumo;
    }

    public void setInsumo(InsumoHerramienta insumo) {
        this.insumo = insumo;
    }

    public Integer getCantidadRequerida() {
        return cantidadRequerida;
    }

    public void setCantidadRequerida(Integer cantidadRequerida) {
        this.cantidadRequerida = cantidadRequerida;
    }

    public Proveedor getProveedorSugerido() {
        return proveedorSugerido;
    }

    public void setProveedorSugerido(Proveedor proveedorSugerido) {
        this.proveedorSugerido = proveedorSugerido;
    }

    public String getEspecificacionTecnicaNuevo() {
        return especificacionTecnicaNuevo;
    }

    public void setEspecificacionTecnicaNuevo(String especificacionTecnicaNuevo) {
        this.especificacionTecnicaNuevo = especificacionTecnicaNuevo;
    }
}
