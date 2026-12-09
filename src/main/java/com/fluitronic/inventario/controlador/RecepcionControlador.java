package com.fluitronic.inventario.controlador;

import com.fluitronic.inventario.modelo.*;
import com.fluitronic.inventario.servicio.AutenticacionServicio;
import com.fluitronic.inventario.servicio.IngresoAlmacenServicio;
import com.fluitronic.inventario.servicio.InventarioServicio;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

@Controller
@PreAuthorize("hasAnyRole('JEFE_ALMACEN', 'ADMINISTRADOR')")
public class RecepcionControlador {

    private final IngresoAlmacenServicio ingresoAlmacenServicio;
    private final InventarioServicio inventarioServicio;
    private final AutenticacionServicio autenticacionServicio;

    public RecepcionControlador(
            IngresoAlmacenServicio ingresoAlmacenServicio,
            InventarioServicio inventarioServicio,
            AutenticacionServicio autenticacionServicio
    ) {
        this.ingresoAlmacenServicio = ingresoAlmacenServicio;
        this.inventarioServicio = inventarioServicio;
        this.autenticacionServicio = autenticacionServicio;
    }

    public record AltaInsumoRequest(
            String codigoOem,
            TipoItem tipoItem,
            String descripcionTecnica,
            String marca,
            String unidadMedida,
            Integer stockMinimo,
            String ubicacionAnaquel
    ) {}

    public record AltaProveedorRequest(
            Long idProveedor,
            String ruc,
            String razonSocial,
            String nombreContacto,
            String telefonoContacto,
            String correoContacto,
            String direccion,
            Boolean estadoActivo
    ) {}

    public record VinculoInsumoProveedorRequest(
            Long idInsumo,
            Long idProveedor,
            String codigoParteProveedor,
            BigDecimal precioReferencial,
            Integer tiempoEntregaDias,
            boolean esProveedorPreferente
    ) {}

    @GetMapping("/almacen/recepcion")
    @PreAuthorize("hasRole('JEFE_ALMACEN')")
    public String verRecepcion(Authentication authentication, Model model) {
        Usuario usuarioActual = autenticacionServicio.obtenerUsuarioPorCorreo(authentication.getName());
        model.addAttribute("usuarioActual", usuarioActual);
        model.addAttribute("tiposItem", TipoItem.values());
        model.addAttribute("proveedoresActivos", inventarioServicio.listarProveedoresActivos());
        model.addAttribute("catalogoInsumos", inventarioServicio.consultarCatalogo(null, null, null));
        model.addAttribute("insumosStockBajo", inventarioServicio.listarInsumosConStockBajo());
        model.addAttribute("ultimasEntradas", inventarioServicio.consultarKardex(
                null, null, null, TipoMovimientoKardex.ENTRADA));
        return "recepcion";
    }

    @GetMapping("/api/almacen/insumo/{codigoOem}")
    @PreAuthorize("hasRole('JEFE_ALMACEN')")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> buscarInsumoPorCodigoOem(@PathVariable("codigoOem") String codigoOem) {
        Optional<InsumoHerramienta> opt = ingresoAlmacenServicio.buscarPorCodigoOem(codigoOem);
        Map<String, Object> response = new LinkedHashMap<>();

        if (opt.isEmpty()) {
            response.put("encontrado", false);
            response.put("codigoOem", codigoOem.trim().toUpperCase());
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(response);
        }

        InsumoHerramienta item = opt.get();
        java.util.List<Map<String, Object>> proveedoresProducto = ingresoAlmacenServicio
                .listarProveedoresDeInsumo(item.getIdInsumo())
                .stream()
                .map(ip -> {
                    Map<String, Object> pm = new LinkedHashMap<>();
                    pm.put("idProveedor", ip.getProveedor().getIdProveedor());
                    pm.put("ruc", ip.getProveedor().getRuc());
                    pm.put("razonSocial", ip.getProveedor().getRazonSocial());
                    pm.put("codigoParteProveedor", ip.getCodigoParteProveedor());
                    pm.put("precioReferencial", ip.getPrecioReferencial());
                    pm.put("tiempoEntregaDias", ip.getTiempoEntregaDias());
                    pm.put("esProveedorPreferente", Boolean.TRUE.equals(ip.getEsProveedorPreferente()));
                    return pm;
                })
                .toList();

        response.put("encontrado", true);
        response.put("idInsumo", item.getIdInsumo());
        response.put("codigoOem", item.getCodigoOem());
        response.put("tipoItem", item.getTipoItem().name());
        response.put("descripcionTecnica", item.getDescripcionTecnica());
        response.put("marca", item.getMarca());
        response.put("unidadMedida", item.getUnidadMedida());
        response.put("stockActual", item.getStockActual());
        response.put("stockMinimo", item.getStockMinimo());
        response.put("ubicacionAnaquel", item.getUbicacionAnaquel());
        response.put("proveedores", proveedoresProducto);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/almacen/recepcion/registrar")
    @PreAuthorize("hasRole('JEFE_ALMACEN')")
    public String registrarRecepcion(
            @RequestParam("idInsumo") Long idInsumo,
            @RequestParam("idProveedor") Long idProveedor,
            @RequestParam("cantidad") Integer cantidad,
            @RequestParam("documentoReferencia") String documentoReferencia,
            @RequestParam(value = "motivoJustificacion", required = false) String motivoJustificacion,
            Authentication authentication,
            RedirectAttributes redirectAttributes
    ) {
        try {
            Usuario usuarioActual = autenticacionServicio.obtenerUsuarioPorCorreo(authentication.getName());
            IngresoAlmacenServicio.ResultadoIngresoAlmacen resultado =
                    ingresoAlmacenServicio.registrarIngresoMercaderia(
                            idInsumo,
                            idProveedor,
                            cantidad,
                            documentoReferencia,
                            motivoJustificacion,
                            usuarioActual.getIdUsuario()
                    );

            String proveedorNombre = resultado.movimientoKardex().getProveedor() != null
                    ? resultado.movimientoKardex().getProveedor().getRazonSocial()
                    : "Proveedor registrado";

            String mensajeBase = String.format(
                    "Ingreso registrado para %s (+%d %s) de %s. Nuevo saldo: %d.",
                    resultado.insumoActualizado().getCodigoOem(),
                    cantidad,
                    resultado.insumoActualizado().getUnidadMedida(),
                    proveedorNombre,
                    resultado.insumoActualizado().getStockActual()
            );

            if (!resultado.pedidosPromovidosAListo().isEmpty()) {
                mensajeBase += " Pedidos reevaluados automáticamente a LISTO: "
                        + String.join(", ", resultado.pedidosPromovidosAListo()) + ".";
            }

            Map<String, Object> comprobante = new LinkedHashMap<>();
            comprobante.put("documentoReferencia", resultado.movimientoKardex().getDocumentoReferencia());
            comprobante.put("codigoOem", resultado.insumoActualizado().getCodigoOem());
            comprobante.put("descripcion", resultado.insumoActualizado().getDescripcionTecnica());
            comprobante.put("proveedor", proveedorNombre);
            comprobante.put("cantidad", cantidad);
            comprobante.put("unidadMedida", resultado.insumoActualizado().getUnidadMedida());
            comprobante.put("nuevoSaldo", resultado.insumoActualizado().getStockActual());
            comprobante.put("fechaHora", resultado.movimientoKardex().getFechaHora().toString().replace('T', ' '));

            redirectAttributes.addFlashAttribute("mensaje", mensajeBase);
            redirectAttributes.addFlashAttribute("comprobanteResumen", comprobante);
            redirectAttributes.addFlashAttribute("pedidosPromovidos", resultado.pedidosPromovidosAListo());
        } catch (IllegalArgumentException | IllegalStateException ex) {
            redirectAttributes.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/almacen/recepcion";
    }

    @PostMapping("/api/almacen/insumo/alta-rapida")
    @PreAuthorize("hasRole('JEFE_ALMACEN')")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> altaRapidaInsumo(@RequestBody AltaInsumoRequest req) {
        try {
            InsumoHerramienta creado = ingresoAlmacenServicio.registrarNuevoInsumo(
                    req.codigoOem(),
                    req.tipoItem(),
                    req.descripcionTecnica(),
                    req.marca(),
                    req.unidadMedida(),
                    req.stockMinimo(),
                    req.ubicacionAnaquel()
            );
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("ok", true);
            body.put("idInsumo", creado.getIdInsumo());
            body.put("codigoOem", creado.getCodigoOem());
            body.put("tipoItem", creado.getTipoItem().name());
            body.put("descripcionTecnica", creado.getDescripcionTecnica());
            body.put("marca", creado.getMarca());
            body.put("unidadMedida", creado.getUnidadMedida());
            body.put("stockActual", creado.getStockActual());
            body.put("ubicacionAnaquel", creado.getUbicacionAnaquel());
            return ResponseEntity.status(HttpStatus.CREATED).body(body);
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(Map.of("ok", false, "error", ex.getMessage()));
        }
    }

    @PostMapping("/api/almacen/proveedor/alta-rapida")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> altaRapidaProveedor(@RequestBody AltaProveedorRequest req) {
        try {
            Proveedor guardado = ingresoAlmacenServicio.registrarOActualizarProveedor(
                    req.idProveedor(),
                    req.ruc(),
                    req.razonSocial(),
                    req.nombreContacto(),
                    req.telefonoContacto(),
                    req.correoContacto(),
                    req.direccion(),
                    req.estadoActivo()
            );
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("ok", true);
            body.put("idProveedor", guardado.getIdProveedor());
            body.put("ruc", guardado.getRuc());
            body.put("razonSocial", guardado.getRazonSocial());
            body.put("estadoActivo", guardado.getEstadoActivo());
            return ResponseEntity.status(HttpStatus.CREATED).body(body);
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(Map.of("ok", false, "error", ex.getMessage()));
        }
    }

    @GetMapping("/almacen/proveedores")
    public String verCatalogoProveedores(Authentication authentication, Model model) {
        Usuario usuarioActual = autenticacionServicio.obtenerUsuarioPorCorreo(authentication.getName());
        model.addAttribute("usuarioActual", usuarioActual);
        model.addAttribute("proveedores", inventarioServicio.listarTodosProveedores());
        model.addAttribute("insumos", inventarioServicio.consultarCatalogo(null, null, null));
        return "catalogo-proveedores";
    }

    @PostMapping("/almacen/proveedores/guardar")
    public String guardarProveedorFormulario(
            @RequestParam(value = "idProveedor", required = false) Long idProveedor,
            @RequestParam("ruc") String ruc,
            @RequestParam("razonSocial") String razonSocial,
            @RequestParam("nombreContacto") String nombreContacto,
            @RequestParam("telefonoContacto") String telefonoContacto,
            @RequestParam("correoContacto") String correoContacto,
            @RequestParam("direccion") String direccion,
            @RequestParam(value = "estadoActivo", defaultValue = "true") Boolean estadoActivo,
            RedirectAttributes redirectAttributes
    ) {
        try {
            Proveedor guardado = ingresoAlmacenServicio.registrarOActualizarProveedor(
                    idProveedor, ruc, razonSocial, nombreContacto, telefonoContacto, correoContacto, direccion, estadoActivo);
            redirectAttributes.addFlashAttribute(
                    "mensaje",
                    "Proveedor " + guardado.getRazonSocial() + " (RUC " + guardado.getRuc() + ") guardado correctamente."
            );
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/almacen/proveedores";
    }

    @PostMapping("/almacen/proveedores/vincular")
    public String vincularProveedorFormulario(
            @RequestParam("idInsumo") Long idInsumo,
            @RequestParam("idProveedor") Long idProveedor,
            @RequestParam("codigoParteProveedor") String codigoParteProveedor,
            @RequestParam("precioReferencial") BigDecimal precioReferencial,
            @RequestParam("tiempoEntregaDias") Integer tiempoEntregaDias,
            @RequestParam(value = "esProveedorPreferente", defaultValue = "false") boolean esProveedorPreferente,
            RedirectAttributes redirectAttributes
    ) {
        try {
            ingresoAlmacenServicio.vincularProveedorAInsumo(
                    idInsumo, idProveedor, codigoParteProveedor, precioReferencial, tiempoEntregaDias, esProveedorPreferente);
            redirectAttributes.addFlashAttribute("mensaje", "Relación ítem-proveedor actualizada correctamente.");
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/almacen/proveedores";
    }

    @PostMapping("/api/almacen/insumo-proveedor")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> vincularProveedorJson(@RequestBody VinculoInsumoProveedorRequest req) {
        try {
            InsumoProveedor vinculo = ingresoAlmacenServicio.vincularProveedorAInsumo(
                    req.idInsumo(),
                    req.idProveedor(),
                    req.codigoParteProveedor(),
                    req.precioReferencial(),
                    req.tiempoEntregaDias(),
                    req.esProveedorPreferente()
            );
            return ResponseEntity.ok(Map.of(
                    "ok", true,
                    "idInsumoProveedor", vinculo.getIdInsumoProveedor(),
                    "esProveedorPreferente", vinculo.getEsProveedorPreferente()
            ));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(Map.of("ok", false, "error", ex.getMessage()));
        }
    }
}
