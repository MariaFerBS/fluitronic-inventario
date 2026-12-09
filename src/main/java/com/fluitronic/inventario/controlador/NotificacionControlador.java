package com.fluitronic.inventario.controlador;

import com.fluitronic.inventario.modelo.Usuario;
import com.fluitronic.inventario.servicio.AutenticacionServicio;
import com.fluitronic.inventario.servicio.NotificacionServicio;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/notificaciones")
public class NotificacionControlador {

    private final NotificacionServicio notificacionServicio;
    private final AutenticacionServicio autenticacionServicio;

    public NotificacionControlador(
            NotificacionServicio notificacionServicio,
            AutenticacionServicio autenticacionServicio
    ) {
        this.notificacionServicio = notificacionServicio;
        this.autenticacionServicio = autenticacionServicio;
    }

    @GetMapping
    public ResponseEntity<Map<String, Object>> listarMisNotificaciones(Authentication authentication) {
        Usuario usuarioActual = autenticacionServicio.obtenerUsuarioPorCorreo(authentication.getName());
        List<Map<String, Object>> lista = notificacionServicio.listarPorUsuario(usuarioActual.getIdUsuario());
        return ResponseEntity.ok(Map.of("notificaciones", lista));
    }

    @PatchMapping("/leer-todas")
    public ResponseEntity<Map<String, Object>> marcarTodasLeidas(Authentication authentication) {
        Usuario usuarioActual = autenticacionServicio.obtenerUsuarioPorCorreo(authentication.getName());
        int actualizadas = notificacionServicio.marcarTodasLeidas(usuarioActual.getIdUsuario());
        return ResponseEntity.ok(Map.of("ok", true, "actualizadas", actualizadas));
    }

    @PatchMapping("/{id}/leer")
    public ResponseEntity<Map<String, Object>> marcarUnaLeida(
            @PathVariable("id") Long idNotificacion,
            Authentication authentication
    ) {
        Usuario usuarioActual = autenticacionServicio.obtenerUsuarioPorCorreo(authentication.getName());
        boolean ok = notificacionServicio.marcarLeida(idNotificacion, usuarioActual.getIdUsuario());
        return ResponseEntity.ok(Map.of("ok", ok));
    }
}
