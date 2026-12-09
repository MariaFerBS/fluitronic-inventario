package com.fluitronic.inventario.repositorio;

import com.fluitronic.inventario.modelo.EstadoPedido;
import com.fluitronic.inventario.modelo.PedidoMaterial;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface PedidoRepositorio extends JpaRepository<PedidoMaterial, Long> {

    List<PedidoMaterial> findByTecnicoIdUsuarioOrderByFechaSolicitudDesc(Long idTecnico);

    List<PedidoMaterial> findByEstadoPedidoOrderByFechaSolicitudAsc(EstadoPedido estadoPedido);

    List<PedidoMaterial> findAllByOrderByFechaSolicitudDesc();

    @Query("""
        SELECT DISTINCT p FROM PedidoMaterial p
        JOIN FETCH p.detalles d
        JOIN FETCH p.tecnico t
        WHERE p.estadoPedido = com.fluitronic.inventario.modelo.EstadoPedido.INCOMPLETO
          AND d.insumo.idInsumo = :idInsumo
        """)
    List<PedidoMaterial> findPedidosIncompletosConInsumo(@Param("idInsumo") Long idInsumo);

    List<PedidoMaterial> findByCodigoOtContainingIgnoreCaseOrderByFechaSolicitudDesc(String codigoOt);
}
