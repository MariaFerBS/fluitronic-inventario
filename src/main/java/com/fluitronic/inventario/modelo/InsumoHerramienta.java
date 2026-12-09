package com.fluitronic.inventario.modelo;

import jakarta.persistence.*;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "insumo_herramienta")
public class InsumoHerramienta {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_insumo")
    private Long idInsumo;

    @NotBlank(message = "El código OEM es obligatorio")
    @Size(max = 50)
    @Column(name = "codigo_oem", nullable = false, unique = true, length = 50)
    private String codigoOem;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "tipo_item", nullable = false, length = 20)
    private TipoItem tipoItem;

    @NotBlank(message = "La descripción técnica es obligatoria")
    @Size(max = 255)
    @Column(name = "descripcion_tecnica", nullable = false, length = 255)
    private String descripcionTecnica;

    @NotBlank(message = "La marca es obligatoria")
    @Size(max = 80)
    @Column(name = "marca", nullable = false, length = 80)
    private String marca;

    @NotBlank(message = "La unidad de medida es obligatoria")
    @Size(max = 20)
    @Column(name = "unidad_medida", nullable = false, length = 20)
    private String unidadMedida;

    @NotNull
    @Min(0)
    @Column(name = "stock_actual", nullable = false)
    private Integer stockActual = 0;

    @NotNull
    @Min(0)
    @Column(name = "stock_minimo", nullable = false)
    private Integer stockMinimo = 0;

    @NotBlank(message = "La ubicación en anaquel es obligatoria")
    @Size(max = 40)
    @Column(name = "ubicacion_anaquel", nullable = false, length = 40)
    private String ubicacionAnaquel;

    @Column(name = "estado_activo", nullable = false)
    private Boolean estadoActivo = true;

    @OneToMany(mappedBy = "insumo", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<InsumoProveedor> proveedores = new ArrayList<>();

    public InsumoHerramienta() {
    }

    public Long getIdInsumo() {
        return idInsumo;
    }

    public void setIdInsumo(Long idInsumo) {
        this.idInsumo = idInsumo;
    }

    public String getCodigoOem() {
        return codigoOem;
    }

    public void setCodigoOem(String codigoOem) {
        this.codigoOem = codigoOem;
    }

    public TipoItem getTipoItem() {
        return tipoItem;
    }

    public void setTipoItem(TipoItem tipoItem) {
        this.tipoItem = tipoItem;
    }

    public String getDescripcionTecnica() {
        return descripcionTecnica;
    }

    public void setDescripcionTecnica(String descripcionTecnica) {
        this.descripcionTecnica = descripcionTecnica;
    }

    public String getMarca() {
        return marca;
    }

    public void setMarca(String marca) {
        this.marca = marca;
    }

    public String getUnidadMedida() {
        return unidadMedida;
    }

    public void setUnidadMedida(String unidadMedida) {
        this.unidadMedida = unidadMedida;
    }

    public Integer getStockActual() {
        return stockActual;
    }

    public void setStockActual(Integer stockActual) {
        this.stockActual = stockActual;
    }

    public Integer getStockMinimo() {
        return stockMinimo;
    }

    public void setStockMinimo(Integer stockMinimo) {
        this.stockMinimo = stockMinimo;
    }

    public String getUbicacionAnaquel() {
        return ubicacionAnaquel;
    }

    public void setUbicacionAnaquel(String ubicacionAnaquel) {
        this.ubicacionAnaquel = ubicacionAnaquel;
    }

    public Boolean getEstadoActivo() {
        return estadoActivo;
    }

    public void setEstadoActivo(Boolean estadoActivo) {
        this.estadoActivo = estadoActivo;
    }

    public List<InsumoProveedor> getProveedores() {
        return proveedores;
    }

    public void setProveedores(List<InsumoProveedor> proveedores) {
        this.proveedores = proveedores;
    }
}
