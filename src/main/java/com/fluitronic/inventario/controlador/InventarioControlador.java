package com.fluitronic.inventario.controlador;

import com.fluitronic.inventario.modelo.*;
import com.fluitronic.inventario.servicio.AutenticacionServicio;
import com.fluitronic.inventario.servicio.InventarioServicio;
import org.springframework.format.annotation.DateTimeFormat;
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

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Controller
public class InventarioControlador {

    private static final MediaType MEDIA_TYPE_XLSX = MediaType.parseMediaType(
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
    );

    private final InventarioServicio inventarioServicio;
    private final AutenticacionServicio autenticacionServicio;

    public InventarioControlador(
            InventarioServicio inventarioServicio,
            AutenticacionServicio autenticacionServicio
    ) {
        this.inventarioServicio = inventarioServicio;
        this.autenticacionServicio = autenticacionServicio;
    }

    @GetMapping("/catalogo")
    public String verCatalogo(
            @RequestParam(value = "marca", required = false) String marca,
            @RequestParam(value = "tipoItem", required = false) TipoItem tipoItem,
            @RequestParam(value = "q", required = false) String q,
            Authentication authentication,
            Model model
    ) {
        Usuario usuarioActual = autenticacionServicio.obtenerUsuarioPorCorreo(authentication.getName());
        boolean esTecnico = usuarioActual.getRol() == RolUsuario.TECNICO_MANTENIMIENTO;

        List<InsumoHerramienta> items = inventarioServicio.consultarCatalogo(marca, tipoItem, q);

        model.addAttribute("usuarioActual", usuarioActual);
        model.addAttribute("rolActual", usuarioActual.getRol().name());
        model.addAttribute("esTecnico", esTecnico);
        model.addAttribute("insumos", items);
        model.addAttribute("marcas", inventarioServicio.listarMarcasActivas());
        model.addAttribute("tiposItem", TipoItem.values());
        model.addAttribute("filtroMarca", marca != null ? marca : "");
        model.addAttribute("filtroTipo", tipoItem);
        model.addAttribute("filtroQ", q != null ? q : "");

        if (!esTecnico) {
            model.addAttribute("proveedoresActivos", inventarioServicio.listarProveedoresActivos());
        }

        return "catalogo";
    }

    @GetMapping("/api/inventario/ficha/{id}")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> obtenerFichaTecnicaJson(
            @PathVariable("id") Long idInsumo,
            Authentication authentication
    ) {
        Usuario usuarioActual = autenticacionServicio.obtenerUsuarioPorCorreo(authentication.getName());
        boolean ocultarCostos = usuarioActual.getRol() == RolUsuario.TECNICO_MANTENIMIENTO;

        InventarioServicio.FichaTecnicaDto ficha = inventarioServicio.obtenerFichaTecnica(idInsumo, ocultarCostos);
        InsumoHerramienta item = ficha.insumo();

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("idInsumo", item.getIdInsumo());
        body.put("codigoOem", item.getCodigoOem());
        body.put("tipoItem", item.getTipoItem().name());
        body.put("descripcionTecnica", item.getDescripcionTecnica());
        body.put("marca", item.getMarca());
        body.put("unidadMedida", item.getUnidadMedida());
        body.put("stockActual", item.getStockActual());
        body.put("stockMinimo", item.getStockMinimo());
        body.put("ubicacionAnaquel", item.getUbicacionAnaquel());
        body.put("ocultarCostos", ocultarCostos);
        body.put("proveedores", ficha.proveedores());

        return ResponseEntity.ok(body);
    }

    @GetMapping("/almacen/kardex")
    @PreAuthorize("hasAnyRole('JEFE_ALMACEN', 'ADMINISTRADOR')")
    public String verKardex(
            @RequestParam(value = "fechaInicio", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaInicio,
            @RequestParam(value = "fechaFin", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaFin,
            @RequestParam(value = "codigoOem", required = false) String codigoOem,
            @RequestParam(value = "tipoMovimiento", required = false) TipoMovimientoKardex tipoMovimiento,
            Authentication authentication,
            Model model
    ) {
        Usuario usuarioActual = autenticacionServicio.obtenerUsuarioPorCorreo(authentication.getName());
        LocalDateTime inicio = fechaInicio != null ? fechaInicio.atStartOfDay() : null;
        LocalDateTime fin = fechaFin != null ? fechaFin.atTime(LocalTime.MAX) : null;

        List<MovimientoKardex> movimientos = inventarioServicio.consultarKardex(inicio, fin, codigoOem, tipoMovimiento);

        model.addAttribute("usuarioActual", usuarioActual);
        model.addAttribute("movimientos", movimientos);
        model.addAttribute("insumosCatalogo", inventarioServicio.consultarCatalogo(null, null, null));
        model.addAttribute("tiposMovimiento", TipoMovimientoKardex.values());
        model.addAttribute("filtroFechaInicio", fechaInicio);
        model.addAttribute("filtroFechaFin", fechaFin);
        model.addAttribute("filtroCodigoOem", codigoOem != null ? codigoOem : "");
        model.addAttribute("filtroTipoMovimiento", tipoMovimiento);

        return "kardex";
    }

    @PostMapping("/almacen/kardex/ajuste")
    @PreAuthorize("hasAnyRole('JEFE_ALMACEN', 'ADMINISTRADOR')")
    public String registrarAjusteKardex(
            @RequestParam("idInsumo") Long idInsumo,
            @RequestParam("tipoAjuste") TipoMovimientoKardex tipoAjuste,
            @RequestParam("cantidad") Integer cantidad,
            @RequestParam(value = "documentoReferencia", required = false) String documentoReferencia,
            @RequestParam("motivoJustificacion") String motivoJustificacion,
            Authentication authentication,
            RedirectAttributes redirectAttributes
    ) {
        try {
            Usuario usuarioActual = autenticacionServicio.obtenerUsuarioPorCorreo(authentication.getName());
            MovimientoKardex ajuste = inventarioServicio.registrarAjusteAuditado(
                    idInsumo,
                    tipoAjuste,
                    cantidad,
                    documentoReferencia,
                    motivoJustificacion,
                    usuarioActual.getIdUsuario()
            );
            redirectAttributes.addFlashAttribute(
                    "mensaje",
                    "Ajuste " + ajuste.getTipoMovimiento().name() + " registrado. Nuevo saldo: " + ajuste.getStockSaldo()
            );
        } catch (IllegalArgumentException | IllegalStateException ex) {
            redirectAttributes.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/almacen/kardex";
    }

    @GetMapping("/almacen/kardex/exportar/pdf")
    @PreAuthorize("hasAnyRole('JEFE_ALMACEN', 'ADMINISTRADOR')")
    public ResponseEntity<byte[]> exportarKardexPdf(
            @RequestParam(value = "fechaInicio", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaInicio,
            @RequestParam(value = "fechaFin", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaFin,
            @RequestParam(value = "codigoOem", required = false) String codigoOem,
            @RequestParam(value = "tipoMovimiento", required = false) TipoMovimientoKardex tipoMovimiento
    ) {
        LocalDateTime inicio = fechaInicio != null ? fechaInicio.atStartOfDay() : null;
        LocalDateTime fin = fechaFin != null ? fechaFin.atTime(LocalTime.MAX) : null;
        byte[] pdfBytes = inventarioServicio.exportarKardexPdf(inicio, fin, codigoOem, tipoMovimiento);

        String nombreArchivo = "Kardex-Fluitronic-" + LocalDate.now() + ".pdf";
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_PDF);
        headers.setContentDisposition(ContentDisposition.attachment().filename(nombreArchivo).build());

        return ResponseEntity.ok().headers(headers).body(pdfBytes);
    }

    @GetMapping("/almacen/kardex/exportar/excel")
    @PreAuthorize("hasAnyRole('JEFE_ALMACEN', 'ADMINISTRADOR')")
    public ResponseEntity<byte[]> exportarKardexExcel(
            @RequestParam(value = "fechaInicio", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaInicio,
            @RequestParam(value = "fechaFin", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaFin,
            @RequestParam(value = "codigoOem", required = false) String codigoOem,
            @RequestParam(value = "tipoMovimiento", required = false) TipoMovimientoKardex tipoMovimiento
    ) {
        LocalDateTime inicio = fechaInicio != null ? fechaInicio.atStartOfDay() : null;
        LocalDateTime fin = fechaFin != null ? fechaFin.atTime(LocalTime.MAX) : null;
        byte[] excelBytes = inventarioServicio.exportarKardexExcel(inicio, fin, codigoOem, tipoMovimiento);

        String nombreArchivo = "Kardex-Fluitronic-" + LocalDate.now() + ".xlsx";
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MEDIA_TYPE_XLSX);
        headers.setContentDisposition(ContentDisposition.attachment().filename(nombreArchivo).build());

        return ResponseEntity.ok().headers(headers).body(excelBytes);
    }
}
