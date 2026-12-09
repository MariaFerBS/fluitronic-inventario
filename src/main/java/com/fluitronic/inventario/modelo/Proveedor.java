package com.fluitronic.inventario.modelo;

import jakarta.persistence.*;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "proveedor")
public class Proveedor {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_proveedor")
    private Long idProveedor;

    @NotBlank(message = "El RUC es obligatorio")
    @Pattern(regexp = "^[0-9]{11}$", message = "El RUC debe tener exactamente 11 dígitos numéricos")
    @Column(name = "ruc", nullable = false, unique = true, length = 11, columnDefinition = "CHAR(11)")
    private String ruc;

    @NotBlank(message = "La razón social es obligatoria")
    @Size(max = 180)
    @Column(name = "razon_social", nullable = false, length = 180)
    private String razonSocial;

    @NotBlank(message = "El nombre de contacto es obligatorio")
    @Size(max = 120)
    @Column(name = "nombre_contacto", nullable = false, length = 120)
    private String nombreContacto;

    @NotBlank(message = "El teléfono de contacto es obligatorio")
    @Size(max = 30)
    @Column(name = "telefono_contacto", nullable = false, length = 30)
    private String telefonoContacto;

    @NotBlank
    @Email(message = "Correo de contacto inválido")
    @Size(max = 120)
    @Column(name = "correo_contacto", nullable = false, length = 120)
    private String correoContacto;

    @NotBlank
    @Size(max = 255)
    @Column(name = "direccion", nullable = false, length = 255)
    private String direccion;

    @Column(name = "estado_activo", nullable = false)
    private Boolean estadoActivo = true;

    @OneToMany(mappedBy = "proveedor", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<InsumoProveedor> insumosAsociados = new ArrayList<>();

    public Proveedor() {
    }

    public Long getIdProveedor() {
        return idProveedor;
    }

    public void setIdProveedor(Long idProveedor) {
        this.idProveedor = idProveedor;
    }

    public String getRuc() {
        return ruc;
    }

    public void setRuc(String ruc) {
        this.ruc = ruc;
    }

    public String getRazonSocial() {
        return razonSocial;
    }

    public void setRazonSocial(String razonSocial) {
        this.razonSocial = razonSocial;
    }

    public String getNombreContacto() {
        return nombreContacto;
    }

    public void setNombreContacto(String nombreContacto) {
        this.nombreContacto = nombreContacto;
    }

    public String getTelefonoContacto() {
        return telefonoContacto;
    }

    public void setTelefonoContacto(String telefonoContacto) {
        this.telefonoContacto = telefonoContacto;
    }

    public String getCorreoContacto() {
        return correoContacto;
    }

    public void setCorreoContacto(String correoContacto) {
        this.correoContacto = correoContacto;
    }

    public String getDireccion() {
        return direccion;
    }

    public void setDireccion(String direccion) {
        this.direccion = direccion;
    }

    public Boolean getEstadoActivo() {
        return estadoActivo;
    }

    public void setEstadoActivo(Boolean estadoActivo) {
        this.estadoActivo = estadoActivo;
    }

    public List<InsumoProveedor> getInsumosAsociados() {
        return insumosAsociados;
    }

    public void setInsumosAsociados(List<InsumoProveedor> insumosAsociados) {
        this.insumosAsociados = insumosAsociados;
    }
}
