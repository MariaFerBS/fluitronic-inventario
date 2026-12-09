package com.fluitronic.inventario.servicio;

import com.fluitronic.inventario.modelo.Notificacion;
import com.fluitronic.inventario.modelo.Usuario;
import com.fluitronic.inventario.repositorio.NotificacionRepositorio;
import com.fluitronic.inventario.repositorio.UsuarioRepositorio;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class NotificacionServicio {

    private static final Logger log = LoggerFactory.getLogger(NotificacionServicio.class);
    private static final DateTimeFormatter FORMATO_FECHA = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final SimpMessagingTemplate messagingTemplate;
    private final NotificacionRepositorio notificacionRepositorio;
    private final UsuarioRepositorio usuarioRepositorio;

    public NotificacionServicio(
            SimpMessagingTemplate messagingTemplate,
            NotificacionRepositorio notificacionRepositorio,
            UsuarioRepositorio usuarioRepositorio
    ) {
        this.messagingTemplate = messagingTemplate;
        this.notificacionRepositorio = notificacionRepositorio;
        this.usuarioRepositorio = usuarioRepositorio;
    }

    public void notificarPedidoListo(Long idTecnico, String codigoOt, String detalleAdicional) {
        String titulo = "Pedido " + codigoOt + " LISTO para despacho";
        String mensaje = (detalleAdicional != null && !detalleAdicional.isBlank())
                ? detalleAdicional
                : "Todos los materiales de la Orden de Trabajo " + codigoOt + " se encuentran listos en almacén.";

        enviarNotificacionTecnico(idTecnico, codigoOt, "LISTO", titulo, mensaje);
    }

    public void notificarPedidoDespachado(Long idTecnico, String codigoOt) {
        String titulo = "Pedido " + codigoOt + " DESPACHADO";
        String mensaje = "Almacén confirmó la entrega física de los materiales de la OT "
                + codigoOt + ". Cuando concluyas tu servicio, cierra la OT desde Mis Pedidos.";

        enviarNotificacionTecnico(idTecnico, codigoOt, "DESPACHADO", titulo, mensaje);
    }

    public void notificarPedidoIncompletoEnCompra(Long idTecnico, String codigoOt, String codigoRequerimiento, String resumenFaltantes) {
        String titulo = "Pedido " + codigoOt + " INCOMPLETO - EN COMPRA";
        String mensaje = String.format(
                "El pedido %s presenta faltantes o piezas nuevas derivadas al requerimiento %s (%s).",
                codigoOt,
                codigoRequerimiento,
                resumenFaltantes
        );

        enviarNotificacionTecnico(idTecnico, codigoOt, "INCOMPLETO - EN COMPRA", titulo, mensaje);
    }

    public void notificarDevolucionHerramientaPendiente(
            Long idTecnico,
            String codigoOt,
            String codigoOem,
            String descripcionHerramienta,
            int cantidadPendiente,
            boolean servicioTerminado
    ) {
        String titulo = "Devolución pendiente: " + codigoOem + " (" + codigoOt + ")";
        String estadoServicio = servicioTerminado
                ? "El servicio de esta OT ya figura como TERMINADO."
                : "La herramienta sigue registrada a su cargo en taller.";
        String mensaje = String.format(
                "Por favor devolver %d und. de %s asignadas a %s. %s",
                cantidadPendiente,
                descripcionHerramienta,
                codigoOt,
                estadoServicio
        );
        enviarNotificacionTecnico(idTecnico, codigoOt, "DEVOLUCION_PENDIENTE", titulo, mensaje);
    }

    public void notificarNuevoPedidoAlmacen(
            List<Long> idsJefesAlmacen,
            String codigoOt,
            String nombreTecnico,
            int totalItems
    ) {
        if (idsJefesAlmacen == null || idsJefesAlmacen.isEmpty()) {
            return;
        }
        String titulo = "Nuevo pedido OT " + codigoOt;
        String mensaje = String.format(
                "El técnico %s registró el pedido %s con %d ítem(s) en la Bandeja de Despacho.",
                nombreTecnico,
                codigoOt,
                totalItems
        );
        for (Long idDestino : idsJefesAlmacen) {
            enviarNotificacionTecnico(idDestino, codigoOt, "PENDIENTE", titulo, mensaje);
        }
    }

    public void notificarCierreOtDesdeTaller(
            List<Long> idsDestinatarios,
            String codigoOt,
            String nombreTecnico,
            List<String> herramientasPendientes
    ) {
        if (idsDestinatarios == null || idsDestinatarios.isEmpty()) {
            return;
        }
        boolean conPendientes = herramientasPendientes != null && !herramientasPendientes.isEmpty();
        String estado = conPendientes ? "DEVOLUCION_PENDIENTE" : "LISTO";
        String titulo = conPendientes
                ? "OT " + codigoOt + " cerrada con herramientas pendientes"
                : "OT " + codigoOt + " finalizada en Taller";
        String mensaje = conPendientes
                ? String.format(
                        "El técnico %s cerró el servicio de %s, pero aún mantiene prestado(s): %s. Coordinar devolución inmediata.",
                        nombreTecnico,
                        codigoOt,
                        String.join(", ", herramientasPendientes)
                )
                : String.format(
                        "El técnico %s marcó el servicio de %s como TERMINADO sin herramientas pendientes de retorno.",
                        nombreTecnico,
                        codigoOt
                );

        for (Long idDestino : idsDestinatarios) {
            enviarNotificacionTecnico(idDestino, codigoOt, estado, titulo, mensaje);
        }
    }

    @Transactional
    public void enviarNotificacionTecnico(
            Long idUsuarioDestino,
            String codigoOt,
            String estado,
            String titulo,
            String mensaje
    ) {
        if (idUsuarioDestino == null) {
            return;
        }

        LocalDateTime ahora = LocalDateTime.now();
        Long idNotificacion = null;

        Usuario destinoUsuario = usuarioRepositorio.findById(idUsuarioDestino).orElse(null);
        if (destinoUsuario != null) {
            Notificacion entity = new Notificacion();
            entity.setUsuario(destinoUsuario);
            entity.setCodigoOt(codigoOt != null ? codigoOt : "OT");
            entity.setEstado(estado != null ? estado : "INFO");
            entity.setTitulo(titulo != null ? titulo : "Actualización de OT");
            entity.setMensaje(mensaje != null ? mensaje : "");
            entity.setLeida(Boolean.FALSE);
            entity.setFechaHora(ahora);
            Notificacion guardada = notificacionRepositorio.save(entity);
            idNotificacion = guardada.getIdNotificacion();
        }

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("idNotificacion", idNotificacion);
        payload.put("idUsuario", idUsuarioDestino);
        payload.put("codigoOt", codigoOt);
        payload.put("estado", estado);
        payload.put("titulo", titulo);
        payload.put("mensaje", mensaje);
        payload.put("leida", false);
        payload.put("fechaHora", ahora.format(FORMATO_FECHA));

        String destino = "/topic/notificaciones/" + idUsuarioDestino;
        messagingTemplate.convertAndSend(destino, payload);

        log.info("[FLUITRONIC WS CUS-07] Persistida (#{}) y enviada a {} -> [{}] {}",
                idNotificacion, destino, estado, codigoOt);
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listarPorUsuario(Long idUsuario) {
        return notificacionRepositorio
                .findTop30ByUsuarioIdUsuarioOrderByFechaHoraDescIdNotificacionDesc(idUsuario)
                .stream()
                .map(n -> {
                    Map<String, Object> item = new LinkedHashMap<>();
                    item.put("idNotificacion", n.getIdNotificacion());
                    item.put("idUsuario", idUsuario);
                    item.put("codigoOt", n.getCodigoOt());
                    item.put("estado", n.getEstado());
                    item.put("titulo", n.getTitulo());
                    item.put("mensaje", n.getMensaje());
                    item.put("leida", Boolean.TRUE.equals(n.getLeida()));
                    item.put("fechaHora", n.getFechaHora() != null ? n.getFechaHora().format(FORMATO_FECHA) : "");
                    return item;
                })
                .toList();
    }

    @Transactional
    public int marcarTodasLeidas(Long idUsuario) {
        return notificacionRepositorio.marcarTodasLeidasPorUsuario(idUsuario);
    }

    @Transactional
    public boolean marcarLeida(Long idNotificacion, Long idUsuario) {
        return notificacionRepositorio.findByIdNotificacionAndUsuarioIdUsuario(idNotificacion, idUsuario)
                .map(n -> {
                    n.setLeida(Boolean.TRUE);
                    notificacionRepositorio.save(n);
                    return true;
                })
                .orElse(false);
    }
}
