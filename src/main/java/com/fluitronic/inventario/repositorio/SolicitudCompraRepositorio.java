package com.fluitronic.inventario.repositorio;

import com.fluitronic.inventario.modelo.EstadoSolicitudCompra;
import com.fluitronic.inventario.modelo.SolicitudCompra;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SolicitudCompraRepositorio extends JpaRepository<SolicitudCompra, Long> {

    Optional<SolicitudCompra> findByCodigoRequerimiento(String codigoRequerimiento);

    Optional<SolicitudCompra> findFirstByEstadoOrderByIdSolicitudDesc(EstadoSolicitudCompra estado);

    List<SolicitudCompra> findAllByOrderByFechaEmisionDesc();

    long countByCodigoRequerimientoStartingWith(String prefijoAnio);
}
