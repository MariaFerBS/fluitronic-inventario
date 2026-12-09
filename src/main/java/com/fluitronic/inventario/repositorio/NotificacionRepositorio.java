package com.fluitronic.inventario.repositorio;

import com.fluitronic.inventario.modelo.Notificacion;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface NotificacionRepositorio extends JpaRepository<Notificacion, Long> {

    List<Notificacion> findTop30ByUsuarioIdUsuarioOrderByFechaHoraDescIdNotificacionDesc(Long idUsuario);

    Optional<Notificacion> findByIdNotificacionAndUsuarioIdUsuario(Long idNotificacion, Long idUsuario);

    @Modifying
    @Query("UPDATE Notificacion n SET n.leida = true WHERE n.usuario.idUsuario = :idUsuario AND n.leida = false")
    int marcarTodasLeidasPorUsuario(@Param("idUsuario") Long idUsuario);
}
