package com.fluitronic.inventario.repositorio;

import com.fluitronic.inventario.modelo.InsumoProveedor;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface InsumoProveedorRepositorio extends JpaRepository<InsumoProveedor, Long> {

    List<InsumoProveedor> findByInsumoIdInsumoOrderByEsProveedorPreferenteDesc(Long idInsumo);

    List<InsumoProveedor> findByInsumoIdInsumoOrderByEsProveedorPreferenteDescPrecioReferencialAsc(Long idInsumo);

    Optional<InsumoProveedor> findFirstByInsumoIdInsumoAndEsProveedorPreferenteTrue(Long idInsumo);

    Optional<InsumoProveedor> findByInsumoIdInsumoAndProveedorIdProveedor(Long idInsumo, Long idProveedor);

    @Modifying
    @Query("UPDATE InsumoProveedor ip SET ip.esProveedorPreferente = false WHERE ip.insumo.idInsumo = :idInsumo")
    void limpiarPreferentePorInsumo(@Param("idInsumo") Long idInsumo);
}
