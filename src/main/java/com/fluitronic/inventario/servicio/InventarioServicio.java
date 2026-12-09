package com.fluitronic.inventario.servicio;

import com.fluitronic.inventario.modelo.*;
import com.fluitronic.inventario.repositorio.*;
import com.lowagie.text.*;
import com.lowagie.text.Font;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import org.apache.poi.ss.usermodel.BorderStyle;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

@Service
public class InventarioServicio {

    private static final DateTimeFormatter FORMATO_FECHA = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final InsumoRepositorio insumoRepositorio;
    private final InsumoProveedorRepositorio insumoProveedorRepositorio;
    private final ProveedorRepositorio proveedorRepositorio;
    private final KardexRepositorio kardexRepositorio;
    private final UsuarioRepositorio usuarioRepositorio;

    public InventarioServicio(
            InsumoRepositorio insumoRepositorio,
            InsumoProveedorRepositorio insumoProveedorRepositorio,
            ProveedorRepositorio proveedorRepositorio,
            KardexRepositorio kardexRepositorio,
            UsuarioRepositorio usuarioRepositorio
    ) {
        this.insumoRepositorio = insumoRepositorio;
        this.insumoProveedorRepositorio = insumoProveedorRepositorio;
        this.proveedorRepositorio = proveedorRepositorio;
        this.kardexRepositorio = kardexRepositorio;
        this.usuarioRepositorio = usuarioRepositorio;
    }

    public record ProveedorFichaDto(
            Long idInsumoProveedor,
            Long idProveedor,
            String ruc,
            String razonSocial,
            String nombreContacto,
            String telefonoContacto,
            String codigoParteProveedor,
            BigDecimal precioReferencial,
            Integer tiempoEntregaDias,
            boolean esProveedorPreferente
    ) {}

    public record FichaTecnicaDto(
            InsumoHerramienta insumo,
            List<ProveedorFichaDto> proveedores
    ) {}

    @Transactional(readOnly = true)
    public List<InsumoHerramienta> consultarCatalogo(String marca, TipoItem tipoItem, String descripcionOTermino) {
        String marcaLimpia = (marca == null || marca.isBlank() || "TODAS".equalsIgnoreCase(marca)) ? null : marca.trim();
        String terminoLimpio = (descripcionOTermino == null || descripcionOTermino.isBlank()) ? null : descripcionOTermino.trim();
        return insumoRepositorio.buscarConFiltros(marcaLimpia, tipoItem, terminoLimpio);
    }

    @Transactional(readOnly = true)
    public List<String> listarMarcasActivas() {
        return insumoRepositorio.listarMarcasActivas();
    }

    @Transactional(readOnly = true)
    public List<InsumoHerramienta> listarInsumosConStockBajo() {
        return insumoRepositorio.findInsumosConStockBajo();
    }

    @Transactional(readOnly = true)
    public List<InsumoHerramienta> listarHerramientasActivas() {
        return insumoRepositorio.findByTipoItemAndEstadoActivoTrueOrderByCodigoOemAsc(TipoItem.HERRAMIENTA);
    }

    @Transactional(readOnly = true)
    public List<Proveedor> listarProveedoresActivos() {
        return proveedorRepositorio.findByEstadoActivoTrueOrderByRazonSocialAsc();
    }

    @Transactional(readOnly = true)
    public List<Proveedor> listarTodosProveedores() {
        return proveedorRepositorio.findAllByOrderByRazonSocialAsc();
    }

    @Transactional(readOnly = true)
    public FichaTecnicaDto obtenerFichaTecnica(Long idInsumo, boolean ocultarCostosProveedor) {
        InsumoHerramienta insumo = insumoRepositorio.findById(idInsumo)
                .orElseThrow(() -> new IllegalArgumentException("Insumo no encontrado con ID: " + idInsumo));

        List<InsumoProveedor> relaciones = insumoProveedorRepositorio
                .findByInsumoIdInsumoOrderByEsProveedorPreferenteDesc(idInsumo);

        List<ProveedorFichaDto> proveedores = relaciones.stream()
                .filter(rel -> Boolean.TRUE.equals(rel.getProveedor().getEstadoActivo()))
                .map(rel -> new ProveedorFichaDto(
                        rel.getIdInsumoProveedor(),
                        rel.getProveedor().getIdProveedor(),
                        rel.getProveedor().getRuc(),
                        rel.getProveedor().getRazonSocial(),
                        rel.getProveedor().getNombreContacto(),
                        rel.getProveedor().getTelefonoContacto(),
                        rel.getCodigoParteProveedor(),
                        ocultarCostosProveedor ? null : rel.getPrecioReferencial(),
                        rel.getTiempoEntregaDias(),
                        Boolean.TRUE.equals(rel.getEsProveedorPreferente())
                ))
                .toList();

        return new FichaTecnicaDto(insumo, proveedores);
    }

    @Transactional(readOnly = true)
    public List<MovimientoKardex> consultarKardex(
            LocalDateTime fechaInicio,
            LocalDateTime fechaFin,
            String codigoOem,
            TipoMovimientoKardex tipoMovimiento
    ) {
        String oemLimpio = (codigoOem == null || codigoOem.isBlank()) ? null : codigoOem.trim();
        return kardexRepositorio.buscarMovimientos(fechaInicio, fechaFin, oemLimpio, tipoMovimiento);
    }

    @Transactional
    public MovimientoKardex registrarAjusteAuditado(
            Long idInsumo,
            TipoMovimientoKardex tipoAjuste,
            Integer cantidad,
            String documentoReferencia,
            String motivoJustificacion,
            Long idUsuario
    ) {
        if (tipoAjuste != TipoMovimientoKardex.AJUSTE_POSITIVO && tipoAjuste != TipoMovimientoKardex.AJUSTE_NEGATIVO) {
            throw new IllegalArgumentException("El tipo de ajuste debe ser AJUSTE_POSITIVO o AJUSTE_NEGATIVO.");
        }
        if (cantidad == null || cantidad <= 0) {
            throw new IllegalArgumentException("La cantidad del ajuste debe ser mayor a cero.");
        }
        if (motivoJustificacion == null || motivoJustificacion.trim().length() < 8) {
            throw new IllegalArgumentException("El motivo de justificación es obligatorio (mínimo 8 caracteres).");
        }

        InsumoHerramienta insumo = insumoRepositorio.findById(idInsumo)
                .orElseThrow(() -> new IllegalArgumentException("Insumo no encontrado con ID: " + idInsumo));
        Usuario usuario = usuarioRepositorio.findById(idUsuario)
                .orElseThrow(() -> new IllegalArgumentException("Usuario responsable no encontrado."));

        int nuevoSaldo = (tipoAjuste == TipoMovimientoKardex.AJUSTE_POSITIVO)
                ? insumo.getStockActual() + cantidad
                : insumo.getStockActual() - cantidad;

        if (nuevoSaldo < 0) {
            throw new IllegalStateException(
                    "El ajuste negativo (" + cantidad + ") excede el stock actual disponible (" + insumo.getStockActual() + ").");
        }

        insumo.setStockActual(nuevoSaldo);
        insumoRepositorio.save(insumo);

        MovimientoKardex movimiento = new MovimientoKardex();
        movimiento.setInsumo(insumo);
        movimiento.setUsuario(usuario);
        movimiento.setTipoMovimiento(tipoAjuste);
        movimiento.setCantidad(cantidad);
        movimiento.setStockSaldo(nuevoSaldo);
        movimiento.setDocumentoReferencia(
                documentoReferencia != null && !documentoReferencia.isBlank()
                        ? documentoReferencia.trim()
                        : "AJ-KARDEX-" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmm"))
        );
        movimiento.setMotivoJustificacion(motivoJustificacion.trim());

        return kardexRepositorio.save(movimiento);
    }

    @Transactional(readOnly = true)
    public byte[] exportarKardexPdf(
            LocalDateTime fechaInicio,
            LocalDateTime fechaFin,
            String codigoOem,
            TipoMovimientoKardex tipoMovimiento
    ) {
        List<MovimientoKardex> movimientos = consultarKardex(fechaInicio, fechaFin, codigoOem, tipoMovimiento);

        try (ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            Document document = new Document(PageSize.A4.rotate(), 24, 24, 28, 24);
            PdfWriter.getInstance(document, baos);
            document.open();

            Color navy = new Color(15, 41, 66);
            Color steel = new Color(30, 78, 121);
            Color zebra = new Color(244, 246, 249);

            Font titleFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 14, navy);
            Font subtitleFont = FontFactory.getFont(FontFactory.HELVETICA, 9, Color.DARK_GRAY);
            Font headerFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 8, Color.WHITE);
            Font cellFont = FontFactory.getFont(FontFactory.HELVETICA, 8, Color.BLACK);

            Paragraph titulo = new Paragraph("FLUITRONIC S.A.C. — REPORTE KARDEX AUDITADO DE INVENTARIO", titleFont);
            titulo.setSpacingAfter(4f);
            document.add(titulo);

            Paragraph sub = new Paragraph(
                    "Generado el " + LocalDateTime.now().format(FORMATO_FECHA)
                            + " | Total de registros: " + movimientos.size(),
                    subtitleFont
            );
            sub.setSpacingAfter(12f);
            document.add(sub);

            PdfPTable table = new PdfPTable(new float[]{1.5f, 1.5f, 2.8f, 1.7f, 0.8f, 0.8f, 1.6f, 1.6f, 2.7f});
            table.setWidthPercentage(100);

            String[] headers = {
                    "Fecha y Hora", "Código OEM", "Descripción Técnica", "Movimiento",
                    "Cant.", "Saldo", "Documento", "Responsable", "Justificación"
            };
            for (String h : headers) {
                PdfPCell cell = new PdfPCell(new Phrase(h, headerFont));
                cell.setBackgroundColor(steel);
                cell.setPadding(5f);
                cell.setHorizontalAlignment(Element.ALIGN_LEFT);
                table.addCell(cell);
            }

            boolean alternate = false;
            for (MovimientoKardex m : movimientos) {
                Color rowBg = alternate ? zebra : Color.WHITE;
                alternate = !alternate;

                String[] values = {
                        m.getFechaHora() != null ? m.getFechaHora().format(FORMATO_FECHA) : "",
                        m.getInsumo().getCodigoOem(),
                        m.getInsumo().getDescripcionTecnica(),
                        m.getTipoMovimiento().name(),
                        String.valueOf(m.getCantidad()),
                        String.valueOf(m.getStockSaldo()),
                        m.getDocumentoReferencia(),
                        m.getUsuario().getNombreCompleto(),
                        m.getMotivoJustificacion() != null ? m.getMotivoJustificacion() : "-"
                };

                for (int idx = 0; idx < values.length; idx++) {
                    PdfPCell c = new PdfPCell(new Phrase(values[idx], cellFont));
                    c.setBackgroundColor(rowBg);
                    c.setPadding(4f);
                    if (idx == 4 || idx == 5) {
                        c.setHorizontalAlignment(Element.ALIGN_RIGHT);
                    }
                    table.addCell(c);
                }
            }

            document.add(table);
            document.close();
            return baos.toByteArray();
        } catch (DocumentException | IOException ex) {
            throw new IllegalStateException("Error generando el reporte PDF de Kardex.", ex);
        }
    }

    @Transactional(readOnly = true)
    public byte[] exportarKardexExcel(
            LocalDateTime fechaInicio,
            LocalDateTime fechaFin,
            String codigoOem,
            TipoMovimientoKardex tipoMovimiento
    ) {
        List<MovimientoKardex> movimientos = consultarKardex(fechaInicio, fechaFin, codigoOem, tipoMovimiento);

        try (Workbook workbook = new XSSFWorkbook(); ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet("Kardex Fluitronic");

            org.apache.poi.ss.usermodel.Font headerFont = workbook.createFont();
            headerFont.setBold(true);
            headerFont.setColor(IndexedColors.WHITE.getIndex());

            CellStyle headerStyle = workbook.createCellStyle();
            headerStyle.setFont(headerFont);
            headerStyle.setFillForegroundColor(IndexedColors.DARK_BLUE.getIndex());
            headerStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            headerStyle.setBorderBottom(BorderStyle.THIN);

            String[] columns = {
                    "ID Kardex", "Fecha y Hora", "Código OEM", "Tipo Ítem", "Marca",
                    "Descripción Técnica", "Tipo Movimiento", "Cantidad", "Stock Saldo",
                    "Unidad", "Documento Referencia", "Responsable", "Motivo / Justificación"
            };

            Row headerRow = sheet.createRow(0);
            for (int i = 0; i < columns.length; i++) {
                Cell cell = headerRow.createCell(i);
                cell.setCellValue(columns[i]);
                cell.setCellStyle(headerStyle);
            }

            int rowIdx = 1;
            for (MovimientoKardex m : movimientos) {
                Row row = sheet.createRow(rowIdx++);
                row.createCell(0).setCellValue(m.getIdKardex());
                row.createCell(1).setCellValue(m.getFechaHora() != null ? m.getFechaHora().format(FORMATO_FECHA) : "");
                row.createCell(2).setCellValue(m.getInsumo().getCodigoOem());
                row.createCell(3).setCellValue(m.getInsumo().getTipoItem().name());
                row.createCell(4).setCellValue(m.getInsumo().getMarca());
                row.createCell(5).setCellValue(m.getInsumo().getDescripcionTecnica());
                row.createCell(6).setCellValue(m.getTipoMovimiento().name());
                row.createCell(7).setCellValue(m.getCantidad());
                row.createCell(8).setCellValue(m.getStockSaldo());
                row.createCell(9).setCellValue(m.getInsumo().getUnidadMedida());
                row.createCell(10).setCellValue(m.getDocumentoReferencia());
                row.createCell(11).setCellValue(m.getUsuario().getNombreCompleto());
                row.createCell(12).setCellValue(m.getMotivoJustificacion() != null ? m.getMotivoJustificacion() : "");
            }

            for (int i = 0; i < columns.length; i++) {
                sheet.autoSizeColumn(i);
            }

            workbook.write(baos);
            return baos.toByteArray();
        } catch (IOException ex) {
            throw new IllegalStateException("Error generando el archivo Excel de Kardex.", ex);
        }
    }
}
