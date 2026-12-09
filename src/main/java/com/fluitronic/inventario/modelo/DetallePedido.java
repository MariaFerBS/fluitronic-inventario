package com.fluitronic.inventario.modelo;

import jakarta.persistence.*;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@Entity
@Table(name = "detalle_pedido")
public class DetallePedido {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_detalle_pedido")
    private Long idDetallePedido;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_pedido", nullable = false)
    private PedidoMaterial pedido;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_insumo")
    private InsumoHerramienta insumo;

    @NotNull
    @Min(1)
    @Column(name = "cantidad_solicitada", nullable = false)
    private Integer cantidadSolicitada;

    @NotNull
    @Min(0)
    @Column(name = "cantidad_despachada", nullable = false)
    private Integer cantidadDespachada = 0;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "estado_item", nullable = false, length = 25)
    private EstadoItemPedido estadoItem = EstadoItemPedido.DISPONIBLE;

    @Column(name = "es_producto_nuevo", nullable = false)
    private Boolean esProductoNuevo = false;

    @Size(max = 255)
    @Column(name = "datos_referenciales_nuevo", length = 255)
    private String datosReferencialesNuevo;

    public DetallePedido() {
    }

    public Long getIdDetallePedido() {
        return idDetallePedido;
    }

    public void setIdDetallePedido(Long idDetallePedido) {
        this.idDetallePedido = idDetallePedido;
    }

    public PedidoMaterial getPedido() {
        return pedido;
    }

    public void setPedido(PedidoMaterial pedido) {
        this.pedido = pedido;
    }

    public InsumoHerramienta getInsumo() {
        return insumo;
    }

    public void setInsumo(InsumoHerramienta insumo) {
        this.insumo = insumo;
    }

    public Integer getCantidadSolicitada() {
        return cantidadSolicitada;
    }

    public void setCantidadSolicitada(Integer cantidadSolicitada) {
        this.cantidadSolicitada = cantidadSolicitada;
    }

    public Integer getCantidadDespachada() {
        return cantidadDespachada;
    }

    public void setCantidadDespachada(Integer cantidadDespachada) {
        this.cantidadDespachada = cantidadDespachada;
    }

    public EstadoItemPedido getEstadoItem() {
        return estadoItem;
    }

    public void setEstadoItem(EstadoItemPedido estadoItem) {
        this.estadoItem = estadoItem;
    }

    public Boolean getEsProductoNuevo() {
        return esProductoNuevo;
    }

    public void setEsProductoNuevo(Boolean esProductoNuevo) {
        this.esProductoNuevo = esProductoNuevo;
    }

    public String getDatosReferencialesNuevo() {
        return datosReferencialesNuevo;
    }

    public void setDatosReferencialesNuevo(String datosReferencialesNuevo) {
        this.datosReferencialesNuevo = datosReferencialesNuevo;
    }
}
