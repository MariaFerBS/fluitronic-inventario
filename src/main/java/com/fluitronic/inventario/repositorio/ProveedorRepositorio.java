package com.fluitronic.inventario.repositorio;

import com.fluitronic.inventario.modelo.Proveedor;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ProveedorRepositorio extends JpaRepository<Proveedor, Long> {

    Optional<Proveedor> findByRuc(String ruc);

    boolean existsByRuc(String ruc);

    List<Proveedor> findByEstadoActivoTrueOrderByRazonSocialAsc();

    List<Proveedor> findAllByOrderByRazonSocialAsc();
}
