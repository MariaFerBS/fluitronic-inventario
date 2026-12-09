package com.fluitronic.inventario.controlador;

import com.fluitronic.inventario.modelo.DetalleSolicitudCompra;
import com.fluitronic.inventario.modelo.EstadoSolicitudCompra;
import com.fluitronic.inventario.modelo.InsumoProveedor;
import com.fluitronic.inventario.modelo.SolicitudCompra;
import com.fluitronic.inventario.modelo.Usuario;
import com.fluitronic.inventario.servicio.AutenticacionServicio;
import com.fluitronic.inventario.servicio.InventarioServicio;
import com.fluitronic.inventario.servicio.RequerimientoCompraServicio;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Controller
@RequestMapping("/compras/requerimientos")
@PreAuthorize("hasAnyRole('JEFE_ALMACEN', 'ADMINISTRADOR')")
public class CompraControlador {

    private final RequerimientoCompraServicio requerimientoCompraServicio;
    private final InventarioServicio inventarioServicio;
    private final AutenticacionServicio autenticacionServicio;

    public CompraControlador(
            RequerimientoCompraServicio requerimientoCompraServicio,
            InventarioServicio inventarioServicio,
            AutenticacionServicio autenticacionServicio
    ) {
        this.requerimientoCompraServicio = requerimientoCompraServicio;
        this.inventarioServicio = inventarioServicio;
        this.autenticacionServicio = autenticacionServicio;
    }

    public record ActualizarBorradorRequest(
            String observacionesTaller,
            List<RequerimientoCompraServicio.ActualizacionDetalleInput> detalles
    ) {}

    @GetMapping
    public String listarRequerimientos(Authentication authentication, Model model) {
        Usuario usuarioActual = autenticacionServicio.obtenerUsuarioPorCorreo(authentication.getName());
        List<SolicitudCompra> solicitudes = requerimientoCompraServicio.listarTodas();

        Map<Long, List<DetalleSolicitudCompra>> habitualesPorSolicitud = new HashMap<>();
        Map<Long, List<DetalleSolicitudCompra>> nuevosPorSolicitud = new HashMap<>();
        Map<Long, Set<Long>> homologadosIdsPorInsumo = new HashMap<>();
        Map<Long, BigDecimal> precioReferencialPorDetalle = new HashMap<>();

        long countBorrador = 0;
        long countEmitidas = 0;
        long countAtendidas = 0;

        for (SolicitudCompra sol : solicitudes) {
            if (sol.getEstado() == EstadoSolicitudCompra.BORRADOR) countBorrador++;
            else if (sol.getEstado() == EstadoSolicitudCompra.EMITIDA) countEmitidas++;
            else if (sol.getEstado() == EstadoSolicitudCompra.ATENDIDA) countAtendidas++;

            List<DetalleSolicitudCompra> hab = new ArrayList<>();
            List<DetalleSolicitudCompra> nue = new ArrayList<>();
            if (sol.getDetalles() != null) {
                for (DetalleSolicitudCompra det : sol.getDetalles()) {
                    if (det.getInsumo() != null) {
                        hab.add(det);
                        Long idInsumo = det.getInsumo().getIdInsumo();
                        Set<Long> provIds = homologadosIdsPorInsumo.computeIfAbsent(idInsumo, k -> new HashSet<>());
                        if (det.getInsumo().getProveedores() != null) {
                            for (InsumoProveedor ip : det.getInsumo().getProveedores()) {
                                if (ip.getProveedor() != null) {
                                    provIds.add(ip.getProveedor().getIdProveedor());
                                    if (det.getProveedorSugerido() != null
                                            && ip.getProveedor().getIdProveedor().equals(det.getProveedorSugerido().getIdProveedor())
                                            && ip.getPrecioReferencial() != null) {
                                        precioReferencialPorDetalle.put(det.getIdDetSolicitud(), ip.getPrecioReferencial());
                                    }
                                }
                            }
                        }
                    } else {
                        nue.add(det);
                    }
                }
            }
            habitualesPorSolicitud.put(sol.getIdSolicitud(), hab);
            nuevosPorSolicitud.put(sol.getIdSolicitud(), nue);
        }

        model.addAttribute("usuarioActual", usuarioActual);
        model.addAttribute("solicitudes", solicitudes);
        model.addAttribute("proveedoresActivos", inventarioServicio.listarProveedoresActivos());
        model.addAttribute("habitualesPorSolicitud", habitualesPorSolicitud);
        model.addAttribute("nuevosPorSolicitud", nuevosPorSolicitud);
        model.addAttribute("homologadosIdsPorInsumo", homologadosIdsPorInsumo);
        model.addAttribute("precioReferencialPorDetalle", precioReferencialPorDetalle);
        model.addAttribute("countBorrador", countBorrador);
        model.addAttribute("countEmitidas", countEmitidas);
        model.addAttribute("countAtendidas", countAtendidas);
        return "requerimiento-compra";
    }

    @PostMapping("/{id}/actualizar")
    public String actualizarBorradorFormulario(
            @PathVariable("id") Long idSolicitud,
            @RequestParam(value = "observacionesTaller", required = false) String observacionesTaller,
            @RequestParam(value = "detalleId", required = false) List<Long> detalleIds,
            @RequestParam(value = "cantidadRequerida", required = false) List<Integer> cantidades,
            @RequestParam(value = "proveedorSugeridoId", required = false) List<String> proveedorIds,
            RedirectAttributes redirectAttributes
    ) {
        try {
            List<RequerimientoCompraServicio.ActualizacionDetalleInput> updates = new ArrayList<>();
            if (detalleIds != null && cantidades != null) {
                for (int i = 0; i < detalleIds.size(); i++) {
                    Integer cant = i < cantidades.size() ? cantidades.get(i) : 1;
                    Long idProv = null;
                    if (proveedorIds != null && i < proveedorIds.size() && !proveedorIds.get(i).isBlank()) {
                        idProv = Long.parseLong(proveedorIds.get(i));
                    }
                    updates.add(new RequerimientoCompraServicio.ActualizacionDetalleInput(
                            detalleIds.get(i), cant, idProv));
                }
            }

            SolicitudCompra actualizada = requerimientoCompraServicio.actualizarBorrador(
                    idSolicitud, observacionesTaller, updates);
            redirectAttributes.addFlashAttribute(
                    "mensaje",
                    "Borrador " + actualizada.getCodigoRequerimiento() + " actualizado correctamente."
            );
        } catch (IllegalArgumentException | IllegalStateException ex) {
            redirectAttributes.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/compras/requerimientos";
    }

    @PutMapping("/{id}/api")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> actualizarBorradorJson(
            @PathVariable("id") Long idSolicitud,
            @RequestBody ActualizarBorradorRequest request
    ) {
        try {
            SolicitudCompra actualizada = requerimientoCompraServicio.actualizarBorrador(
                    idSolicitud, request.observacionesTaller(), request.detalles());
            return ResponseEntity.ok(Map.of(
                    "ok", true,
                    "codigoRequerimiento", actualizada.getCodigoRequerimiento(),
                    "estado", actualizada.getEstado().name()
            ));
        } catch (IllegalArgumentException | IllegalStateException ex) {
            return ResponseEntity.badRequest().body(Map.of("ok", false, "error", ex.getMessage()));
        }
    }

    @PostMapping("/{id}/emitir")
    public String emitirRequerimiento(
            @PathVariable("id") Long idSolicitud,
            RedirectAttributes redirectAttributes
    ) {
        try {
            SolicitudCompra emitida = requerimientoCompraServicio.emitirSolicitud(idSolicitud);
            redirectAttributes.addFlashAttribute(
                    "mensaje",
                    "Requerimiento " + emitida.getCodigoRequerimiento() + " formalizado en estado EMITIDA."
            );
        } catch (IllegalArgumentException | IllegalStateException ex) {
            redirectAttributes.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/compras/requerimientos";
    }

    @PostMapping("/{id}/atender")
    public String marcarRequerimientoAtendido(
            @PathVariable("id") Long idSolicitud,
            RedirectAttributes redirectAttributes
    ) {
        try {
            SolicitudCompra atendida = requerimientoCompraServicio.marcarAtendida(idSolicitud);
            redirectAttributes.addFlashAttribute(
                    "mensaje",
                    "Requerimiento " + atendida.getCodigoRequerimiento() + " marcado como ATENDIDA."
            );
        } catch (IllegalArgumentException | IllegalStateException ex) {
            redirectAttributes.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/compras/requerimientos";
    }

    @GetMapping("/{id}/pdf")
    public ResponseEntity<byte[]> descargarRequerimientoPdf(@PathVariable("id") Long idSolicitud) {
        SolicitudCompra solicitud = requerimientoCompraServicio.buscarPorId(idSolicitud);
        byte[] pdfBytes = requerimientoCompraServicio.exportarSolicitudCompraPdf(idSolicitud);

        String nombreArchivo = "Solicitud-Compra-"
                + solicitud.getCodigoRequerimiento().replaceAll("[^A-Za-z0-9_-]", "") + ".pdf";
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_PDF);
        headers.setContentDisposition(ContentDisposition.attachment().filename(nombreArchivo).build());

        return ResponseEntity.ok().headers(headers).body(pdfBytes);
    }
}
