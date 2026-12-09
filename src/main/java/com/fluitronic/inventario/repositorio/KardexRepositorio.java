package com.fluitronic.inventario.repositorio;

import com.fluitronic.inventario.modelo.MovimientoKardex;
import com.fluitronic.inventario.modelo.TipoMovimientoKardex;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface KardexRepositorio extends JpaRepository<MovimientoKardex, Long> {

    @Query("""
        SELECT k FROM MovimientoKardex k
        JOIN FETCH k.insumo i
        JOIN FETCH k.usuario u
        LEFT JOIN FETCH k.proveedor p
        WHERE (:fechaInicio IS NULL OR k.fechaHora >= :fechaInicio)
          AND (:fechaFin IS NULL OR k.fechaHora <= :fechaFin)
          AND (:codigoOem IS NULL OR :codigoOem = '' OR LOWER(i.codigoOem) LIKE LOWER(CONCAT('%', :codigoOem, '%')))
          AND (:tipoMovimiento IS NULL OR k.tipoMovimiento = :tipoMovimiento)
        ORDER BY k.fechaHora DESC, k.idKardex DESC
        """)
    List<MovimientoKardex> buscarMovimientos(
        @Param("fechaInicio") LocalDateTime fechaInicio,
        @Param("fechaFin") LocalDateTime fechaFin,
        @Param("codigoOem") String codigoOem,
        @Param("tipoMovimiento") TipoMovimientoKardex tipoMovimiento
    );

    List<MovimientoKardex> findByInsumoIdInsumoOrderByFechaHoraDesc(Long idInsumo);
}
