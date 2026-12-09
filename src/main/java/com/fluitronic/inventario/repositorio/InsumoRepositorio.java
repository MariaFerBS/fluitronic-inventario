package com.fluitronic.inventario.repositorio;

import com.fluitronic.inventario.modelo.InsumoHerramienta;
import com.fluitronic.inventario.modelo.TipoItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface InsumoRepositorio extends JpaRepository<InsumoHerramienta, Long> {

    Optional<InsumoHerramienta> findByCodigoOemIgnoreCase(String codigoOem);

    boolean existsByCodigoOemIgnoreCase(String codigoOem);

    List<InsumoHerramienta> findByTipoItemAndEstadoActivoTrueOrderByCodigoOemAsc(TipoItem tipoItem);

    @Query("""
        SELECT i FROM InsumoHerramienta i
        WHERE i.estadoActivo = true
          AND (:marca IS NULL OR :marca = '' OR LOWER(i.marca) = LOWER(:marca))
          AND (:tipoItem IS NULL OR i.tipoItem = :tipoItem)
          AND (:termino IS NULL OR :termino = ''
               OR LOWER(i.codigoOem) LIKE LOWER(CONCAT('%', :termino, '%'))
               OR LOWER(i.descripcionTecnica) LIKE LOWER(CONCAT('%', :termino, '%'))
               OR LOWER(i.ubicacionAnaquel) LIKE LOWER(CONCAT('%', :termino, '%')))
        ORDER BY i.codigoOem ASC
        """)
    List<InsumoHerramienta> buscarConFiltros(
        @Param("marca") String marca,
        @Param("tipoItem") TipoItem tipoItem,
        @Param("termino") String termino
    );

    @Query("SELECT DISTINCT i.marca FROM InsumoHerramienta i WHERE i.estadoActivo = true ORDER BY i.marca ASC")
    List<String> listarMarcasActivas();

    @Query("SELECT i FROM InsumoHerramienta i WHERE i.estadoActivo = true AND i.stockActual <= i.stockMinimo ORDER BY i.stockActual ASC")
    List<InsumoHerramienta> findInsumosConStockBajo();
}
