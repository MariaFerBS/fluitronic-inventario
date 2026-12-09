package com.fluitronic.inventario.controlador;

import com.fluitronic.inventario.modelo.DetallePedido;
import com.fluitronic.inventario.modelo.EstadoPedido;
import com.fluitronic.inventario.modelo.MovimientoKardex;
import com.fluitronic.inventario.modelo.PedidoMaterial;
import com.fluitronic.inventario.modelo.Usuario;
import com.fluitronic.inventario.servicio.AtencionPedidosServicio;
import com.fluitronic.inventario.servicio.AutenticacionServicio;
import com.fluitronic.inventario.servicio.InventarioServicio;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;
import java.util.Map;

@Controller
public class PedidoControlador {

    private final AtencionPedidosServicio atencionPedidosServicio;
    private final InventarioServicio inventarioServicio;
    private final AutenticacionServicio autenticacionServicio;

    public PedidoControlador(
            AtencionPedidosServicio atencionPedidosServicio,
            InventarioServicio inventarioServicio,
            AutenticacionServicio autenticacionServicio
    ) {
        this.atencionPedidosServicio = atencionPedidosServicio;
        this.inventarioServicio = inventarioServicio;
        this.autenticacionServicio = autenticacionServicio;
    }

    public record CrearPedidoRequest(
            String codigoOt,
            String observaciones,
            List<AtencionPedidosServicio.ItemPedidoInput> items
    ) {}

    // ==================== VISTAS Y ENDPOINTS EXCLUSIVOS DE TALLER (CUS-05) ====================

    @GetMapping("/taller/pedidos")
    @PreAuthorize("hasRole('TECNICO_MANTENIMIENTO')")
    public String verPedidosTaller(Authentication authentication, Model model) {
        Usuario tecnico = autenticacionServicio.obtenerUsuarioPorCorreo(authentication.getName());
        List<PedidoMaterial> misPedidos = atencionPedidosServicio.listarPedidosPorTecnico(tecnico.getIdUsuario());
        Map<Long, List<AtencionPedidosServicio.PrestamoHerramientaDto>> prestamosPorPedido =
                atencionPedidosServicio.listarPrestamosActivosHerramientas().stream()
                        .filter(p -> p.idTecnico().equals(tecnico.getIdUsuario()))
                        .collect(java.util.stream.Collectors.groupingBy(
                                AtencionPedidosServicio.PrestamoHerramientaDto::idPedido));

        List<PedidoMaterial> pedidosListosTecnico = misPedidos.stream()
                .filter(p -> p.getEstadoPedido() == EstadoPedido.LISTO)
                .toList();

        model.addAttribute("usuarioActual", tecnico);
        model.addAttribute("misPedidos", misPedidos);
        model.addAttribute("pedidosListosTecnico", pedidosListosTecnico);
        model.addAttribute("prestamosPorPedido", prestamosPorPedido);
        model.addAttribute("catalogoInsumos", inventarioServicio.consultarCatalogo(null, null, null));
        return "pedidos-taller";
    }

    @PostMapping("/taller/pedidos/{id}/finalizar-servicio")
    @PreAuthorize("hasRole('TECNICO_MANTENIMIENTO')")
    public String finalizarServicioDesdeTaller(
            @PathVariable("id") Long idPedido,
            Authentication authentication,
            RedirectAttributes redirectAttributes
    ) {
        try {
            Usuario tecnico = autenticacionServicio.obtenerUsuarioPorCorreo(authentication.getName());
            List<AtencionPedidosServicio.PrestamoHerramientaDto> pendientes =
                    atencionPedidosServicio.finalizarServicioPorTecnico(idPedido, tecnico.getIdUsuario());
            if (!pendientes.isEmpty()) {
                redirectAttributes.addFlashAttribute(
                        "advertencia",
                        "Servicio marcado como TERMINADO y notificado en vivo a Almacén. Recuerda devolver "
                                + pendientes.size() + " herramienta(s) prestada(s)."
                );
            } else {
                redirectAttributes.addFlashAttribute(
                        "mensaje",
                        "Servicio marcado como TERMINADO y notificado en vivo a Almacén."
                );
            }
        } catch (IllegalArgumentException | IllegalStateException ex) {
            redirectAttributes.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/taller/pedidos";
    }

    @PostMapping("/taller/pedidos/crear")
    @PreAuthorize("hasRole('TECNICO_MANTENIMIENTO')")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> crearPedidoTallerJson(
            @RequestBody CrearPedidoRequest request,
            Authentication authentication
    ) {
        try {
            Usuario tecnico = autenticacionServicio.obtenerUsuarioPorCorreo(authentication.getName());
            PedidoMaterial creado = atencionPedidosServicio.crearPedidoTaller(
                    request.codigoOt(),
                    request.observaciones(),
                    request.items(),
                    tecnico.getIdUsuario()
            );
            return ResponseEntity.status(HttpStatus.CREATED).body(Map.of(
                    "ok", true,
                    "idPedido", creado.getIdPedido(),
                    "codigoOt", creado.getCodigoOt(),
                    "estadoPedido", creado.getEstadoPedido().name()
            ));
        } catch (IllegalArgumentException | IllegalStateException ex) {
            return ResponseEntity.badRequest().body(Map.of("ok", false, "error", ex.getMessage()));
        }
    }

    // ==================== VISTAS Y ENDPOINTS EXCLUSIVOS DE JEFE DE ALMACÉN (CUS-06) ====================

    @GetMapping("/almacen/bandeja")
    @PreAuthorize("hasRole('JEFE_ALMACEN')")
    public String verBandejaPedidos(Authentication authentication, Model model) {
        Usuario usuarioAlmacen = autenticacionServicio.obtenerUsuarioPorCorreo(authentication.getName());
        List<PedidoMaterial> todos = atencionPedidosServicio.listarBandejaAlmacen();
        List<AtencionPedidosServicio.PrestamoHerramientaDto> prestamosActivos =
                atencionPedidosServicio.listarPrestamosActivosHerramientas();

        java.util.Set<Long> pedidosConHerramientasPendientes = new java.util.HashSet<>();
        for (AtencionPedidosServicio.PrestamoHerramientaDto p : prestamosActivos) {
            pedidosConHerramientasPendientes.add(p.idPedido());
        }

        List<PedidoMaterial> pedidosActivos = new java.util.ArrayList<>();
        List<PedidoMaterial> pedidosCompletados = new java.util.ArrayList<>();
        Map<Long, Boolean> tieneDeficitPorPedido = new java.util.HashMap<>();

        long countPendientes = 0;
        long countIncompletos = 0;
        long countListos = 0;

        for (PedidoMaterial ped : todos) {
            boolean esDespachado = ped.getEstadoPedido() == EstadoPedido.DESPACHADO;
            boolean tienePrestamoPendiente = pedidosConHerramientasPendientes.contains(ped.getIdPedido());
            boolean esCompletado = esDespachado
                    && Boolean.TRUE.equals(ped.getServicioTerminado())
                    && !tienePrestamoPendiente;

            boolean tieneDeficit = false;
            if (ped.getDetalles() != null) {
                for (DetallePedido det : ped.getDetalles()) {
                    if (Boolean.TRUE.equals(det.getEsProductoNuevo())
                            || det.getInsumo() == null
                            || det.getInsumo().getStockActual() < det.getCantidadSolicitada()) {
                        tieneDeficit = true;
                        break;
                    }
                }
            }
            tieneDeficitPorPedido.put(ped.getIdPedido(), tieneDeficit);

            if (esCompletado) {
                pedidosCompletados.add(ped);
            } else {
                pedidosActivos.add(ped);
                if (ped.getEstadoPedido() == EstadoPedido.PENDIENTE) countPendientes++;
                else if (ped.getEstadoPedido() == EstadoPedido.INCOMPLETO) countIncompletos++;
                else if (ped.getEstadoPedido() == EstadoPedido.LISTO) countListos++;
            }
        }

        model.addAttribute("usuarioActual", usuarioAlmacen);
        model.addAttribute("pedidos", todos);
        model.addAttribute("pedidosActivos", pedidosActivos);
        model.addAttribute("pedidosCompletados", pedidosCompletados);
        model.addAttribute("pedidosConHerramientasPendientes", pedidosConHerramientasPendientes);
        model.addAttribute("tieneDeficitPorPedido", tieneDeficitPorPedido);
        model.addAttribute("prestamosActivos", prestamosActivos);
        model.addAttribute("countPendientes", countPendientes);
        model.addAttribute("countIncompletos", countIncompletos);
        model.addAttribute("countListos", countListos);
        return "bandeja-pedidos";
    }

    @PostMapping("/almacen/pedidos/{id}/despachar")
    @PreAuthorize("hasRole('JEFE_ALMACEN')")
    public String despacharPedido(
            @PathVariable("id") Long idPedido,
            Authentication authentication,
            RedirectAttributes redirectAttributes
    ) {
        try {
            Usuario usuarioAlmacen = autenticacionServicio.obtenerUsuarioPorCorreo(authentication.getName());
            AtencionPedidosServicio.ResultadoEvaluacionPedido resultado =
                    atencionPedidosServicio.evaluarYAtenderPedido(idPedido, usuarioAlmacen.getIdUsuario());

            if (resultado.despachadoCompleto()) {
                redirectAttributes.addFlashAttribute(
                        "mensaje",
                        "Pedido " + resultado.pedido().getCodigoOt()
                                + " aprobado y descontado en Kardex. Vale generado: "
                                + resultado.valeDespacho().numeroVale()
                );
                return "redirect:/almacen/pedidos/" + idPedido + "/vale";
            }

            redirectAttributes.addFlashAttribute(
                    "advertencia",
                    "Stock insuficiente o pieza nueva en " + resultado.pedido().getCodigoOt()
                            + ". Pedido marcado INCOMPLETO y derivado a "
                            + resultado.codigoRequerimientoGenerado() + "."
            );
        } catch (IllegalArgumentException | IllegalStateException ex) {
            redirectAttributes.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/almacen/bandeja";
    }

    @PostMapping("/almacen/pedidos/{id}/derivar-compras")
    @PreAuthorize("hasRole('JEFE_ALMACEN')")
    public String derivarPedidoACompras(
            @PathVariable("id") Long idPedido,
            Authentication authentication,
            RedirectAttributes redirectAttributes
    ) {
        try {
            Usuario usuarioAlmacen = autenticacionServicio.obtenerUsuarioPorCorreo(authentication.getName());
            AtencionPedidosServicio.ResultadoEvaluacionPedido resultado =
                    atencionPedidosServicio.evaluarYAtenderPedido(idPedido, usuarioAlmacen.getIdUsuario());

            if (!resultado.despachadoCompleto()) {
                redirectAttributes.addFlashAttribute(
                        "mensaje",
                        "Faltantes de " + resultado.pedido().getCodigoOt()
                                + " consolidados en el requerimiento "
                                + resultado.codigoRequerimientoGenerado()
                                + " y técnico notificado en tiempo real."
                );
            } else {
                redirectAttributes.addFlashAttribute(
                        "mensaje",
                        "El pedido " + resultado.pedido().getCodigoOt()
                                + " ya contaba con stock completo y fue aprobado para despacho."
                );
                return "redirect:/almacen/pedidos/" + idPedido + "/vale";
            }
        } catch (IllegalArgumentException | IllegalStateException ex) {
            redirectAttributes.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/almacen/bandeja";
    }

    @PostMapping("/almacen/pedidos/{id}/confirmar-entrega")
    @PreAuthorize("hasRole('JEFE_ALMACEN')")
    public String confirmarEntregaFisica(
            @PathVariable("id") Long idPedido,
            RedirectAttributes redirectAttributes
    ) {
        try {
            PedidoMaterial entregado = atencionPedidosServicio.confirmarEntregaFisica(idPedido);
            redirectAttributes.addFlashAttribute(
                    "mensaje",
                    "Entrega física confirmada para la OT " + entregado.getCodigoOt() + " (DESPACHADO)."
            );
        } catch (IllegalArgumentException | IllegalStateException ex) {
            redirectAttributes.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/almacen/bandeja";
    }

    @PostMapping("/almacen/pedidos/{id}/servicio-terminado")
    @PreAuthorize("hasAnyRole('JEFE_ALMACEN', 'ADMINISTRADOR')")
    public String marcarServicioTerminado(
            @PathVariable("id") Long idPedido,
            @RequestParam(value = "terminado", defaultValue = "true") boolean terminado,
            @RequestParam(value = "origen", defaultValue = "/almacen/bandeja") String origen,
            RedirectAttributes redirectAttributes
    ) {
        try {
            PedidoMaterial pedido = atencionPedidosServicio.actualizarServicioTerminado(idPedido, terminado);
            redirectAttributes.addFlashAttribute(
                    "mensaje",
                    "OT " + pedido.getCodigoOt() + (terminado
                            ? " marcada como SERVICIO TERMINADO."
                            : " reabierta como EN SERVICIO.")
            );
        } catch (IllegalArgumentException | IllegalStateException ex) {
            redirectAttributes.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:" + ("/dashboard".equals(origen) ? "/dashboard" : "/almacen/bandeja");
    }

    @PostMapping("/almacen/herramientas/notificar-devolucion")
    @PreAuthorize("hasAnyRole('JEFE_ALMACEN', 'ADMINISTRADOR')")
    public String notificarDevolucionHerramienta(
            @RequestParam("idPedido") Long idPedido,
            @RequestParam("idInsumo") Long idInsumo,
            @RequestParam(value = "origen", defaultValue = "/dashboard") String origen,
            RedirectAttributes redirectAttributes
    ) {
        try {
            AtencionPedidosServicio.PrestamoHerramientaDto prestamo =
                    atencionPedidosServicio.notificarDevolucionHerramienta(idPedido, idInsumo);
            redirectAttributes.addFlashAttribute(
                    "mensaje",
                    "Recordatorio en tiempo real enviado a " + prestamo.nombreTecnico()
                            + " por herramienta " + prestamo.codigoOem() + " (" + prestamo.codigoOt() + ")."
            );
        } catch (IllegalArgumentException | IllegalStateException ex) {
            redirectAttributes.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:" + ("/dashboard".equals(origen) ? "/dashboard" : "/almacen/bandeja");
    }

    @PostMapping("/almacen/herramientas/devolver")
    @PreAuthorize("hasRole('JEFE_ALMACEN')")
    public String devolverHerramienta(
            @RequestParam("idInsumo") Long idInsumo,
            @RequestParam("cantidad") Integer cantidad,
            @RequestParam("codigoOt") String codigoOt,
            @RequestParam(value = "observaciones", required = false) String observaciones,
            @RequestParam(value = "origen", defaultValue = "/almacen/bandeja") String origen,
            Authentication authentication,
            RedirectAttributes redirectAttributes
    ) {
        try {
            Usuario usuarioAlmacen = autenticacionServicio.obtenerUsuarioPorCorreo(authentication.getName());
            MovimientoKardex mov = atencionPedidosServicio.registrarDevolucionHerramienta(
                    idInsumo,
                    cantidad,
                    codigoOt,
                    observaciones,
                    usuarioAlmacen.getIdUsuario()
            );
            redirectAttributes.addFlashAttribute(
                    "mensaje",
                    "Devolución registrada (" + mov.getDocumentoReferencia() + "). Nuevo saldo en anaquel: " + mov.getStockSaldo()
            );
        } catch (IllegalArgumentException | IllegalStateException ex) {
            redirectAttributes.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:" + ("/dashboard".equals(origen) ? "/dashboard" : "/almacen/bandeja");
    }

    @GetMapping("/almacen/pedidos/{id}/vale")
    @PreAuthorize("hasAnyRole('JEFE_ALMACEN', 'ADMINISTRADOR')")
    public String verValeDespacho(
            @PathVariable("id") Long idPedido,
            Authentication authentication,
            Model model
    ) {
        Usuario usuarioAlmacen = autenticacionServicio.obtenerUsuarioPorCorreo(authentication.getName());
        PedidoMaterial pedido = atencionPedidosServicio.buscarPedidoPorId(idPedido);
        AtencionPedidosServicio.ValeDespachoDto vale = atencionPedidosServicio.construirValeDespacho(pedido);

        model.addAttribute("usuarioActual", usuarioAlmacen);
        model.addAttribute("pedido", pedido);
        model.addAttribute("vale", vale);
        return "vale-despacho";
    }

    @GetMapping("/almacen/pedidos/{id}/vale/pdf")
    @PreAuthorize("hasAnyRole('JEFE_ALMACEN', 'ADMINISTRADOR')")
    public ResponseEntity<byte[]> descargarValeDespachoPdf(@PathVariable("id") Long idPedido) {
        PedidoMaterial pedido = atencionPedidosServicio.buscarPedidoPorId(idPedido);
        byte[] pdfBytes = atencionPedidosServicio.exportarValeDespachoPdf(idPedido);

        String nombreArchivo = "Vale-Despacho-" + pedido.getCodigoOt().replaceAll("[^A-Za-z0-9_-]", "") + ".pdf";
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_PDF);
        headers.setContentDisposition(ContentDisposition.attachment().filename(nombreArchivo).build());

        return ResponseEntity.ok().headers(headers).body(pdfBytes);
    }
}
