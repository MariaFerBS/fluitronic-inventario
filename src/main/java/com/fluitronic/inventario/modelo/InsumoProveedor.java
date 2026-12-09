package com.fluitronic.inventario.modelo;

import jakarta.persistence.*;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

@Entity
@Table(
    name = "insumo_proveedor",
    uniqueConstraints = @UniqueConstraint(name = "uq_insumo_proveedor", columnNames = {"id_insumo", "id_proveedor"})
)
public class InsumoProveedor {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_insumo_proveedor")
    private Long idInsumoProveedor;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_insumo", nullable = false)
    private InsumoHerramienta insumo;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_proveedor", nullable = false)
    private Proveedor proveedor;

    @NotBlank
    @Column(name = "codigo_parte_proveedor", nullable = false, length = 60)
    private String codigoParteProveedor;

    @NotNull
    @DecimalMin("0.00")
    @Column(name = "precio_referencial", nullable = false, precision = 10, scale = 2)
    private BigDecimal precioReferencial;

    @NotNull
    @Min(1)
    @Column(name = "tiempo_entrega_dias", nullable = false)
    private Integer tiempoEntregaDias = 3;

    @Column(name = "es_proveedor_preferente", nullable = false)
    private Boolean esProveedorPreferente = false;

    public InsumoProveedor() {
    }

    public Long getIdInsumoProveedor() {
        return idInsumoProveedor;
    }

    public void setIdInsumoProveedor(Long idInsumoProveedor) {
        this.idInsumoProveedor = idInsumoProveedor;
    }

    public InsumoHerramienta getInsumo() {
        return insumo;
    }

    public void setInsumo(InsumoHerramienta insumo) {
        this.insumo = insumo;
    }

    public Proveedor getProveedor() {
        return proveedor;
    }

    public void setProveedor(Proveedor proveedor) {
        this.proveedor = proveedor;
    }

    public String getCodigoParteProveedor() {
        return codigoParteProveedor;
    }

    public void setCodigoParteProveedor(String codigoParteProveedor) {
        this.codigoParteProveedor = codigoParteProveedor;
    }

    public BigDecimal getPrecioReferencial() {
        return precioReferencial;
    }

    public void setPrecioReferencial(BigDecimal precioReferencial) {
        this.precioReferencial = precioReferencial;
    }

    public Integer getTiempoEntregaDias() {
        return tiempoEntregaDias;
    }

    public void setTiempoEntregaDias(Integer tiempoEntregaDias) {
        this.tiempoEntregaDias = tiempoEntregaDias;
    }

    public Boolean getEsProveedorPreferente() {
        return esProveedorPreferente;
    }

    public void setEsProveedorPreferente(Boolean esProveedorPreferente) {
        this.esProveedorPreferente = esProveedorPreferente;
    }
}
