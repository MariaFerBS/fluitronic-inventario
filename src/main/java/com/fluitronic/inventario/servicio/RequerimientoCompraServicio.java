package com.fluitronic.inventario.servicio;

import com.fluitronic.inventario.modelo.*;
import com.fluitronic.inventario.repositorio.*;
import com.lowagie.text.*;
import com.lowagie.text.Font;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;

@Service
public class RequerimientoCompraServicio {

    private static final DateTimeFormatter FORMATO_FECHA = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final SolicitudCompraRepositorio solicitudCompraRepositorio;
    private final InsumoRepositorio insumoRepositorio;
    private final ProveedorRepositorio proveedorRepositorio;
    private final InsumoProveedorRepositorio insumoProveedorRepositorio;
    private final UsuarioRepositorio usuarioRepositorio;

    public RequerimientoCompraServicio(
            SolicitudCompraRepositorio solicitudCompraRepositorio,
            InsumoRepositorio insumoRepositorio,
            ProveedorRepositorio proveedorRepositorio,
            InsumoProveedorRepositorio insumoProveedorRepositorio,
            UsuarioRepositorio usuarioRepositorio
    ) {
        this.solicitudCompraRepositorio = solicitudCompraRepositorio;
        this.insumoRepositorio = insumoRepositorio;
        this.proveedorRepositorio = proveedorRepositorio;
        this.insumoProveedorRepositorio = insumoProveedorRepositorio;
        this.usuarioRepositorio = usuarioRepositorio;
    }

    public record ItemFaltanteInput(
            Long idInsumo,
            Integer cantidadRequerida,
            String especificacionTecnicaNuevo
    ) {}

    public record ActualizacionDetalleInput(
            Long idDetSolicitud,
            Integer cantidadRequerida,
            Long idProveedorSugerido
    ) {}

    @Transactional(readOnly = true)
    public List<SolicitudCompra> listarTodas() {
        return solicitudCompraRepositorio.findAllByOrderByFechaEmisionDesc();
    }

    @Transactional(readOnly = true)
    public SolicitudCompra buscarPorId(Long idSolicitud) {
        return solicitudCompraRepositorio.findById(idSolicitud)
                .orElseThrow(() -> new IllegalArgumentException("Solicitud de compra no encontrada: " + idSolicitud));
    }

    @Transactional
    public SolicitudCompra consolidarFaltantesDesdePedido(
            String codigoOt,
            List<ItemFaltanteInput> faltantes,
            Long idUsuarioAlmacen
    ) {
        if (faltantes == null || faltantes.isEmpty()) {
            throw new IllegalArgumentException("No hay ítems faltantes para consolidar en requerimiento.");
        }

        Usuario usuarioAlmacen = usuarioRepositorio.findById(idUsuarioAlmacen)
                .orElseThrow(() -> new IllegalArgumentException("Usuario de almacén no encontrado."));

        SolicitudCompra solicitud = solicitudCompraRepositorio
                .findFirstByEstadoOrderByIdSolicitudDesc(EstadoSolicitudCompra.BORRADOR)
                .orElseGet(() -> {
                    SolicitudCompra nueva = new SolicitudCompra();
                    nueva.setCodigoRequerimiento(generarSiguienteCodigoRequerimiento());
                    nueva.setUsuarioAlmacen(usuarioAlmacen);
                    nueva.setEstado(EstadoSolicitudCompra.BORRADOR);
                    nueva.setObservacionesTaller("Consolidado desde " + codigoOt);
                    return nueva;
                });

        String notaOt = "Derivado de " + codigoOt;
        if (solicitud.getObservacionesTaller() == null || solicitud.getObservacionesTaller().isBlank()) {
            solicitud.setObservacionesTaller(notaOt);
        } else if (!solicitud.getObservacionesTaller().contains(codigoOt)) {
            solicitud.setObservacionesTaller(solicitud.getObservacionesTaller() + " | " + notaOt);
        }

        for (ItemFaltanteInput item : faltantes) {
            if (item.cantidadRequerida() == null || item.cantidadRequerida() <= 0) {
                continue;
            }

            if (item.idInsumo() != null) {
                Optional<DetalleSolicitudCompra> existente = solicitud.getDetalles().stream()
                        .filter(d -> d.getInsumo() != null && d.getInsumo().getIdInsumo().equals(item.idInsumo()))
                        .findFirst();

                if (existente.isPresent()) {
                    existente.get().setCantidadRequerida(
                            existente.get().getCantidadRequerida() + item.cantidadRequerida());
                    continue;
                }

                InsumoHerramienta insumo = insumoRepositorio.findById(item.idInsumo())
                        .orElseThrow(() -> new IllegalArgumentException("Insumo no encontrado: " + item.idInsumo()));
                Proveedor proveedorPreferente = resolverProveedorPreferente(item.idInsumo()).orElse(null);

                DetalleSolicitudCompra detalle = new DetalleSolicitudCompra();
                detalle.setInsumo(insumo);
                detalle.setCantidadRequerida(item.cantidadRequerida());
                detalle.setProveedorSugerido(proveedorPreferente);
                detalle.setEspecificacionTecnicaNuevo(null);
                solicitud.agregarDetalle(detalle);
            } else {
                DetalleSolicitudCompra detalleNuevo = new DetalleSolicitudCompra();
                detalleNuevo.setInsumo(null);
                detalleNuevo.setCantidadRequerida(item.cantidadRequerida());
                detalleNuevo.setProveedorSugerido(null);
                detalleNuevo.setEspecificacionTecnicaNuevo(
                        item.especificacionTecnicaNuevo() != null
                                ? item.especificacionTecnicaNuevo().trim()
                                : "Pieza nueva solicitada por taller"
                );
                solicitud.agregarDetalle(detalleNuevo);
            }
        }

        return solicitudCompraRepositorio.save(solicitud);
    }

    @Transactional
    public SolicitudCompra actualizarBorrador(
            Long idSolicitud,
            String observacionesTaller,
            List<ActualizacionDetalleInput> detallesActualizados
    ) {
        SolicitudCompra solicitud = buscarPorId(idSolicitud);
        if (solicitud.getEstado() != EstadoSolicitudCompra.BORRADOR) {
            throw new IllegalStateException("Solo se pueden editar requerimientos en estado BORRADOR.");
        }

        solicitud.setObservacionesTaller(observacionesTaller != null ? observacionesTaller.trim() : null);

        if (detallesActualizados != null) {
            for (ActualizacionDetalleInput upd : detallesActualizados) {
                solicitud.getDetalles().stream()
                        .filter(d -> d.getIdDetSolicitud().equals(upd.idDetSolicitud()))
                        .findFirst()
                        .ifPresent(det -> {
                            if (upd.cantidadRequerida() != null && upd.cantidadRequerida() > 0) {
                                det.setCantidadRequerida(upd.cantidadRequerida());
                            }
                            if (upd.idProveedorSugerido() != null) {
                                Proveedor prov = proveedorRepositorio.findById(upd.idProveedorSugerido())
                                        .orElseThrow(() -> new IllegalArgumentException(
                                                "Proveedor sugerido no encontrado: " + upd.idProveedorSugerido()));
                                det.setProveedorSugerido(prov);
                            } else {
                                det.setProveedorSugerido(null);
                            }
                        });
            }
        }

        return solicitudCompraRepositorio.save(solicitud);
    }

    @Transactional
    public SolicitudCompra emitirSolicitud(Long idSolicitud) {
        SolicitudCompra solicitud = buscarPorId(idSolicitud);
        if (solicitud.getEstado() != EstadoSolicitudCompra.BORRADOR) {
            throw new IllegalStateException("La solicitud " + solicitud.getCodigoRequerimiento() + " ya fue formalizada.");
        }
        if (solicitud.getDetalles().isEmpty()) {
            throw new IllegalStateException("No se puede emitir una solicitud de compra sin ítems.");
        }
        solicitud.setEstado(EstadoSolicitudCompra.EMITIDA);
        return solicitudCompraRepositorio.save(solicitud);
    }

    @Transactional
    public SolicitudCompra marcarAtendida(Long idSolicitud) {
        SolicitudCompra solicitud = buscarPorId(idSolicitud);
        solicitud.setEstado(EstadoSolicitudCompra.ATENDIDA);
        return solicitudCompraRepositorio.save(solicitud);
    }

    @Transactional(readOnly = true)
    public byte[] exportarSolicitudCompraPdf(Long idSolicitud) {
        SolicitudCompra solicitud = buscarPorId(idSolicitud);

        try (ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            Document document = new Document(PageSize.A4, 32, 32, 32, 32);
            PdfWriter.getInstance(document, baos);
            document.open();

            Color navy = new Color(15, 41, 66);
            Color steel = new Color(30, 78, 121);
            Color zebra = new Color(244, 246, 249);

            Font titleFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 14, navy);
            Font labelFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 9, navy);
            Font bodyFont = FontFactory.getFont(FontFactory.HELVETICA, 9, Color.DARK_GRAY);
            Font headerFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 8.5f, Color.WHITE);
            Font cellFont = FontFactory.getFont(FontFactory.HELVETICA, 8.5f, Color.BLACK);

            Paragraph header = new Paragraph(
                    "FLUITRONIC S.A.C. — SOLICITUD DE COMPRA " + solicitud.getCodigoRequerimiento(),
                    titleFont
            );
            header.setSpacingAfter(6f);
            document.add(header);

            Paragraph meta = new Paragraph(
                    "Estado: " + solicitud.getEstado().name()
                            + "  |  Emitido por: " + solicitud.getUsuarioAlmacen().getNombreCompleto()
                            + "  |  Fecha: " + (solicitud.getFechaEmision() != null
                                    ? solicitud.getFechaEmision().format(FORMATO_FECHA)
                                    : LocalDateTime.now().format(FORMATO_FECHA)),
                    bodyFont
            );
            meta.setSpacingAfter(6f);
            document.add(meta);

            if (solicitud.getObservacionesTaller() != null && !solicitud.getObservacionesTaller().isBlank()) {
                Paragraph obs = new Paragraph("Referencia de taller: " + solicitud.getObservacionesTaller(), labelFont);
                obs.setSpacingAfter(12f);
                document.add(obs);
            }

            PdfPTable table = new PdfPTable(new float[]{1.6f, 3.3f, 0.9f, 2.7f, 1.3f});
            table.setWidthPercentage(100);

            String[] headers = {"Código OEM", "Descripción / Especificación", "Cant.", "Proveedor Sugerido", "Precio Ref."};
            for (String h : headers) {
                PdfPCell c = new PdfPCell(new Phrase(h, headerFont));
                c.setBackgroundColor(steel);
                c.setPadding(5f);
                table.addCell(c);
            }

            BigDecimal totalReferencial = BigDecimal.ZERO;
            boolean alternate = false;
            for (DetalleSolicitudCompra d : solicitud.getDetalles()) {
                Color bg = alternate ? zebra : Color.WHITE;
                alternate = !alternate;

                String codigo = d.getInsumo() != null ? d.getInsumo().getCodigoOem() : "PIEZA NUEVA";
                String desc = d.getInsumo() != null
                        ? d.getInsumo().getDescripcionTecnica()
                        : d.getEspecificacionTecnicaNuevo();
                String unidad = d.getInsumo() != null ? d.getInsumo().getUnidadMedida() : "UND";
                String proveedorTexto = d.getProveedorSugerido() != null
                        ? d.getProveedorSugerido().getRazonSocial() + " (RUC " + d.getProveedorSugerido().getRuc() + ")"
                        : "Por cotizar en compras";

                BigDecimal precioUnit = obtenerPrecioReferencial(d.getInsumo(), d.getProveedorSugerido());
                String precioTexto = precioUnit != null ? "S/ " + precioUnit.toPlainString() : "Por cotizar";
                if (precioUnit != null) {
                    totalReferencial = totalReferencial.add(
                            precioUnit.multiply(BigDecimal.valueOf(d.getCantidadRequerida())));
                }

                String[] rowVals = {
                        codigo,
                        desc != null ? desc : "-",
                        d.getCantidadRequerida() + " " + unidad,
                        proveedorTexto,
                        precioTexto
                };

                for (int i = 0; i < rowVals.length; i++) {
                    PdfPCell cell = new PdfPCell(new Phrase(rowVals[i], cellFont));
                    cell.setBackgroundColor(bg);
                    cell.setPadding(4.5f);
                    if (i == 2 || i == 4) {
                        cell.setHorizontalAlignment(Element.ALIGN_RIGHT);
                    }
                    table.addCell(cell);
                }
            }

            document.add(table);

            Paragraph total = new Paragraph(
                    "Monto referencial estimado (ítems con tarifa): S/ " + totalReferencial.toPlainString(),
                    labelFont
            );
            total.setSpacingBefore(12f);
            document.add(total);

            document.close();
            return baos.toByteArray();
        } catch (DocumentException | IOException ex) {
            throw new IllegalStateException("Error generando PDF de Solicitud de Compra.", ex);
        }
    }

    private Optional<Proveedor> resolverProveedorPreferente(Long idInsumo) {
        Optional<InsumoProveedor> preferente = insumoProveedorRepositorio
                .findFirstByInsumoIdInsumoAndEsProveedorPreferenteTrue(idInsumo);
        if (preferente.isPresent()) {
            return Optional.of(preferente.get().getProveedor());
        }
        return insumoProveedorRepositorio.findByInsumoIdInsumoOrderByEsProveedorPreferenteDesc(idInsumo)
                .stream()
                .findFirst()
                .map(InsumoProveedor::getProveedor);
    }

    private BigDecimal obtenerPrecioReferencial(InsumoHerramienta insumo, Proveedor proveedor) {
        if (insumo == null || proveedor == null) {
            return null;
        }
        return insumoProveedorRepositorio
                .findByInsumoIdInsumoAndProveedorIdProveedor(insumo.getIdInsumo(), proveedor.getIdProveedor())
                .map(InsumoProveedor::getPrecioReferencial)
                .orElse(null);
    }

    private String generarSiguienteCodigoRequerimiento() {
        String prefijo = "REQ-" + LocalDate.now().getYear() + "-";
        long correlativo = solicitudCompraRepositorio.countByCodigoRequerimientoStartingWith(prefijo) + 1;
        String codigo = String.format("%s%04d", prefijo, correlativo);
        while (solicitudCompraRepositorio.findByCodigoRequerimiento(codigo).isPresent()) {
            correlativo++;
            codigo = String.format("%s%04d", prefijo, correlativo);
        }
        return codigo;
    }
}
