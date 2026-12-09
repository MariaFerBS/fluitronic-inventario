package com.fluitronic.inventario.servicio;

import com.fluitronic.inventario.modelo.*;
import com.fluitronic.inventario.repositorio.*;
import com.lowagie.text.*;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class AtencionPedidosServicio {

    private static final DateTimeFormatter FORMATO_FECHA = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final PedidoRepositorio pedidoRepositorio;
    private final InsumoRepositorio insumoRepositorio;
    private final KardexRepositorio kardexRepositorio;
    private final UsuarioRepositorio usuarioRepositorio;
    private final RequerimientoCompraServicio requerimientoCompraServicio;
    private final NotificacionServicio notificacionServicio;

    public AtencionPedidosServicio(
            PedidoRepositorio pedidoRepositorio,
            InsumoRepositorio insumoRepositorio,
            KardexRepositorio kardexRepositorio,
            UsuarioRepositorio usuarioRepositorio,
            RequerimientoCompraServicio requerimientoCompraServicio,
            NotificacionServicio notificacionServicio
    ) {
        this.pedidoRepositorio = pedidoRepositorio;
        this.insumoRepositorio = insumoRepositorio;
        this.kardexRepositorio = kardexRepositorio;
        this.usuarioRepositorio = usuarioRepositorio;
        this.requerimientoCompraServicio = requerimientoCompraServicio;
        this.notificacionServicio = notificacionServicio;
    }

    public record ItemPedidoInput(
            Long idInsumo,
            Integer cantidadSolicitada,
            boolean esProductoNuevo,
            String datosReferencialesNuevo
    ) {}

    public record ValeDespachoDto(
            String numeroVale,
            String codigoOt,
            String tecnicoSolicitante,
            String fechaEmision,
            EstadoPedido estadoPedido,
            String observaciones,
            List<DetallePedido> itemsDespachados
    ) {}

    public record ResultadoEvaluacionPedido(
            PedidoMaterial pedido,
            boolean despachadoCompleto,
            ValeDespachoDto valeDespacho,
            String codigoRequerimientoGenerado
    ) {}

    public record PrestamoHerramientaDto(
            Long idPedido,
            String codigoOt,
            Long idTecnico,
            String nombreTecnico,
            String fechaSolicitud,
            boolean servicioTerminado,
            Long idInsumo,
            String codigoOem,
            String descripcionTecnica,
            String marca,
            String ubicacionAnaquel,
            String unidadMedida,
            int cantidadDespachada,
            int cantidadDevuelta,
            int cantidadPendiente
    ) {}

    @Transactional(readOnly = true)
    public List<PedidoMaterial> listarPedidosPorTecnico(Long idTecnico) {
        return pedidoRepositorio.findByTecnicoIdUsuarioOrderByFechaSolicitudDesc(idTecnico);
    }

    @Transactional(readOnly = true)
    public List<PedidoMaterial> listarBandejaAlmacen() {
        return pedidoRepositorio.findAllByOrderByFechaSolicitudDesc();
    }

    @Transactional(readOnly = true)
    public PedidoMaterial buscarPedidoPorId(Long idPedido) {
        return pedidoRepositorio.findById(idPedido)
                .orElseThrow(() -> new IllegalArgumentException("Pedido no encontrado con ID: " + idPedido));
    }

    @Transactional
    public PedidoMaterial crearPedidoTaller(
            String codigoOt,
            String observaciones,
            List<ItemPedidoInput> items,
            Long idTecnico
    ) {
        if (codigoOt == null || codigoOt.isBlank()) {
            throw new IllegalArgumentException("El código de Orden de Trabajo (OT) es obligatorio.");
        }
        if (items == null || items.isEmpty()) {
            throw new IllegalArgumentException("El pedido debe contener al menos un ítem.");
        }

        Usuario tecnico = usuarioRepositorio.findById(idTecnico)
                .orElseThrow(() -> new IllegalArgumentException("Técnico solicitante no encontrado."));

        PedidoMaterial pedido = new PedidoMaterial();
        pedido.setCodigoOt(codigoOt.trim().toUpperCase());
        pedido.setTecnico(tecnico);
        pedido.setEstadoPedido(EstadoPedido.PENDIENTE);
        pedido.setServicioTerminado(false);
        pedido.setObservaciones(observaciones != null && !observaciones.isBlank() ? observaciones.trim() : null);

        for (ItemPedidoInput input : items) {
            if (input.cantidadSolicitada() == null || input.cantidadSolicitada() <= 0) {
                throw new IllegalArgumentException("Todas las cantidades solicitadas deben ser mayores a cero.");
            }

            if (input.esProductoNuevo()) {
                if (input.datosReferencialesNuevo() == null || input.datosReferencialesNuevo().isBlank()) {
                    throw new IllegalArgumentException("Debe describir los datos referenciales del producto nuevo.");
                }
                DetallePedido detNuevo = new DetallePedido();
                detNuevo.setInsumo(null);
                detNuevo.setCantidadSolicitada(input.cantidadSolicitada());
                detNuevo.setCantidadDespachada(0);
                detNuevo.setEstadoItem(EstadoItemPedido.NUEVO_POR_COTIZAR);
                detNuevo.setEsProductoNuevo(true);
                detNuevo.setDatosReferencialesNuevo(input.datosReferencialesNuevo().trim());
                pedido.agregarDetalle(detNuevo);
            } else {
                InsumoHerramienta insumo = insumoRepositorio.findById(input.idInsumo())
                        .orElseThrow(() -> new IllegalArgumentException("Insumo no encontrado con ID: " + input.idInsumo()));
                EstadoItemPedido estadoInicial = insumo.getStockActual() >= input.cantidadSolicitada()
                        ? EstadoItemPedido.DISPONIBLE
                        : EstadoItemPedido.FALTANTE;

                DetallePedido det = new DetallePedido();
                det.setInsumo(insumo);
                det.setCantidadSolicitada(input.cantidadSolicitada());
                det.setCantidadDespachada(0);
                det.setEstadoItem(estadoInicial);
                det.setEsProductoNuevo(false);
                det.setDatosReferencialesNuevo(null);
                pedido.agregarDetalle(det);
            }
        }

        PedidoMaterial guardado = pedidoRepositorio.save(pedido);

        List<Long> jefesIds = usuarioRepositorio.findByRolAndEstadoActivoTrue(RolUsuario.JEFE_ALMACEN)
                .stream()
                .map(Usuario::getIdUsuario)
                .toList();
        notificacionServicio.notificarNuevoPedidoAlmacen(
                jefesIds,
                guardado.getCodigoOt(),
                tecnico.getNombreCompleto(),
                guardado.getDetalles().size()
        );

        return guardado;
    }

    @Transactional
    public ResultadoEvaluacionPedido evaluarYAtenderPedido(Long idPedido, Long idUsuarioAlmacen) {
        PedidoMaterial pedido = buscarPedidoPorId(idPedido);
        if (pedido.getEstadoPedido() == EstadoPedido.DESPACHADO) {
            throw new IllegalStateException("El pedido " + pedido.getCodigoOt() + " ya fue despachado.");
        }

        Usuario usuarioAlmacen = usuarioRepositorio.findById(idUsuarioAlmacen)
                .orElseThrow(() -> new IllegalArgumentException("Usuario de almacén no encontrado."));

        List<RequerimientoCompraServicio.ItemFaltanteInput> faltantesParaCompra = new ArrayList<>();
        List<String> resumenFaltantes = new ArrayList<>();

        for (DetallePedido detalle : pedido.getDetalles()) {
            if (Boolean.TRUE.equals(detalle.getEsProductoNuevo()) || detalle.getInsumo() == null) {
                detalle.setEstadoItem(EstadoItemPedido.NUEVO_POR_COTIZAR);
                String spec = detalle.getDatosReferencialesNuevo() != null
                        ? detalle.getDatosReferencialesNuevo()
                        : "Pieza nueva solicitada por taller";
                faltantesParaCompra.add(new RequerimientoCompraServicio.ItemFaltanteInput(
                        null, detalle.getCantidadSolicitada(), spec));
                resumenFaltantes.add("Nuevo: " + spec);
            } else {
                InsumoHerramienta insumo = detalle.getInsumo();
                if (insumo.getStockActual() >= detalle.getCantidadSolicitada()) {
                    detalle.setEstadoItem(EstadoItemPedido.DISPONIBLE);
                } else {
                    int deficit = detalle.getCantidadSolicitada() - insumo.getStockActual();
                    detalle.setEstadoItem(EstadoItemPedido.FALTANTE);
                    faltantesParaCompra.add(new RequerimientoCompraServicio.ItemFaltanteInput(
                            insumo.getIdInsumo(), deficit, null));
                    resumenFaltantes.add(insumo.getCodigoOem() + " (faltan " + deficit + ")");
                }
            }
        }

        if (faltantesParaCompra.isEmpty()) {
            String numeroVale = "VD-" + pedido.getCodigoOt();
            for (DetallePedido detalle : pedido.getDetalles()) {
                InsumoHerramienta insumo = detalle.getInsumo();
                int nuevoSaldo = insumo.getStockActual() - detalle.getCantidadSolicitada();
                insumo.setStockActual(nuevoSaldo);
                insumoRepositorio.save(insumo);

                detalle.setCantidadDespachada(detalle.getCantidadSolicitada());
                detalle.setEstadoItem(EstadoItemPedido.DISPONIBLE);

                MovimientoKardex salida = new MovimientoKardex();
                salida.setInsumo(insumo);
                salida.setUsuario(usuarioAlmacen);
                salida.setTipoMovimiento(TipoMovimientoKardex.SALIDA);
                salida.setCantidad(detalle.getCantidadSolicitada());
                salida.setStockSaldo(nuevoSaldo);
                salida.setDocumentoReferencia(numeroVale);
                salida.setMotivoJustificacion("Despacho aprobado para Orden de Trabajo " + pedido.getCodigoOt());
                kardexRepositorio.save(salida);
            }

            pedido.setEstadoPedido(EstadoPedido.LISTO);
            PedidoMaterial guardado = pedidoRepositorio.save(pedido);

            notificacionServicio.notificarPedidoListo(
                    guardado.getTecnico().getIdUsuario(),
                    guardado.getCodigoOt(),
                    "Despacho aprobado con Vale " + numeroVale + ". Puede recoger los ítems en almacén."
            );

            ValeDespachoDto vale = construirValeDespacho(guardado);
            return new ResultadoEvaluacionPedido(guardado, true, vale, null);
        }

        pedido.setEstadoPedido(EstadoPedido.INCOMPLETO);
        PedidoMaterial guardado = pedidoRepositorio.save(pedido);

        SolicitudCompra solicitud = requerimientoCompraServicio.consolidarFaltantesDesdePedido(
                guardado.getCodigoOt(),
                faltantesParaCompra,
                idUsuarioAlmacen
        );

        notificacionServicio.notificarPedidoIncompletoEnCompra(
                guardado.getTecnico().getIdUsuario(),
                guardado.getCodigoOt(),
                solicitud.getCodigoRequerimiento(),
                resumenFaltantes.stream().collect(Collectors.joining(", "))
        );

        return new ResultadoEvaluacionPedido(guardado, false, null, solicitud.getCodigoRequerimiento());
    }

    @Transactional
    public PedidoMaterial confirmarEntregaFisica(Long idPedido) {
        PedidoMaterial pedido = buscarPedidoPorId(idPedido);
        if (pedido.getEstadoPedido() != EstadoPedido.LISTO) {
            throw new IllegalStateException("Solo se puede confirmar entrega física de pedidos en estado LISTO.");
        }
        pedido.setEstadoPedido(EstadoPedido.DESPACHADO);
        PedidoMaterial guardado = pedidoRepositorio.save(pedido);

        notificacionServicio.notificarPedidoDespachado(
                guardado.getTecnico().getIdUsuario(),
                guardado.getCodigoOt()
        );
        return guardado;
    }

    @Transactional(readOnly = true)
    public List<PrestamoHerramientaDto> listarPrestamosActivosHerramientas() {
        List<PedidoMaterial> despachados = pedidoRepositorio.findAllByOrderByFechaSolicitudDesc().stream()
                .filter(p -> p.getEstadoPedido() == EstadoPedido.DESPACHADO || p.getEstadoPedido() == EstadoPedido.LISTO)
                .toList();

        List<MovimientoKardex> devoluciones = kardexRepositorio.findAll().stream()
                .filter(m -> m.getTipoMovimiento() == TipoMovimientoKardex.DEVOLUCION_HERRAMIENTA)
                .toList();

        List<PrestamoHerramientaDto> prestamos = new ArrayList<>();
        for (PedidoMaterial ped : despachados) {
            for (DetallePedido det : ped.getDetalles()) {
                if (det.getInsumo() == null || det.getInsumo().getTipoItem() != TipoItem.HERRAMIENTA) {
                    continue;
                }
                int despachada = det.getCantidadDespachada() != null ? det.getCantidadDespachada() : 0;
                if (despachada <= 0) {
                    continue;
                }
                String docEsperado = "DEV-" + ped.getCodigoOt().toUpperCase();
                int devuelta = devoluciones.stream()
                        .filter(m -> m.getInsumo().getIdInsumo().equals(det.getInsumo().getIdInsumo())
                                && (docEsperado.equalsIgnoreCase(m.getDocumentoReferencia())
                                || ped.getCodigoOt().equalsIgnoreCase(m.getDocumentoReferencia())))
                        .mapToInt(MovimientoKardex::getCantidad)
                        .sum();

                int pendiente = Math.max(0, despachada - devuelta);
                if (pendiente > 0) {
                    prestamos.add(new PrestamoHerramientaDto(
                            ped.getIdPedido(),
                            ped.getCodigoOt(),
                            ped.getTecnico().getIdUsuario(),
                            ped.getTecnico().getNombreCompleto(),
                            ped.getFechaSolicitud().format(FORMATO_FECHA),
                            Boolean.TRUE.equals(ped.getServicioTerminado()),
                            det.getInsumo().getIdInsumo(),
                            det.getInsumo().getCodigoOem(),
                            det.getInsumo().getDescripcionTecnica(),
                            det.getInsumo().getMarca(),
                            det.getInsumo().getUbicacionAnaquel(),
                            det.getInsumo().getUnidadMedida(),
                            despachada,
                            devuelta,
                            pendiente
                    ));
                }
            }
        }
        prestamos.sort((a, b) -> Boolean.compare(b.servicioTerminado(), a.servicioTerminado()));
        return prestamos;
    }

    @Transactional
    public PedidoMaterial actualizarServicioTerminado(Long idPedido, boolean servicioTerminado) {
        PedidoMaterial pedido = buscarPedidoPorId(idPedido);
        if (pedido.getEstadoPedido() != EstadoPedido.DESPACHADO && pedido.getEstadoPedido() != EstadoPedido.LISTO) {
            throw new IllegalStateException("Solo las OTs despachadas pueden marcarse como servicio terminado.");
        }
        pedido.setServicioTerminado(servicioTerminado);
        return pedidoRepositorio.save(pedido);
    }

    @Transactional
    public List<PrestamoHerramientaDto> finalizarServicioPorTecnico(Long idPedido, Long idTecnico) {
        PedidoMaterial pedido = buscarPedidoPorId(idPedido);
        if (!pedido.getTecnico().getIdUsuario().equals(idTecnico)) {
            throw new IllegalStateException("Solo puede finalizar Órdenes de Trabajo emitidas por su cuenta.");
        }
        if (pedido.getEstadoPedido() != EstadoPedido.DESPACHADO) {
            throw new IllegalStateException("Solo se pueden cerrar desde taller las OTs en estado DESPACHADO.");
        }

        pedido.setServicioTerminado(true);
        pedidoRepositorio.save(pedido);

        List<PrestamoHerramientaDto> pendientesOt = listarPrestamosActivosHerramientas().stream()
                .filter(p -> p.idPedido().equals(idPedido))
                .toList();

        List<String> resumenHerramientas = pendientesOt.stream()
                .map(h -> h.codigoOem() + " (x" + h.cantidadPendiente() + ")")
                .toList();

        List<Long> destinatarios = new ArrayList<>();
        usuarioRepositorio.findByRolAndEstadoActivoTrue(RolUsuario.JEFE_ALMACEN)
                .forEach(u -> destinatarios.add(u.getIdUsuario()));
        usuarioRepositorio.findByRolAndEstadoActivoTrue(RolUsuario.ADMINISTRADOR)
                .forEach(u -> destinatarios.add(u.getIdUsuario()));

        notificacionServicio.notificarCierreOtDesdeTaller(
                destinatarios,
                pedido.getCodigoOt(),
                pedido.getTecnico().getNombreCompleto(),
                resumenHerramientas
        );

        return pendientesOt;
    }

    @Transactional
    public PrestamoHerramientaDto notificarDevolucionHerramienta(Long idPedido, Long idInsumo) {
        PrestamoHerramientaDto prestamo = listarPrestamosActivosHerramientas().stream()
                .filter(p -> p.idPedido().equals(idPedido) && p.idInsumo().equals(idInsumo))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException(
                        "No existe un préstamo activo pendiente de devolución para esa OT y herramienta."));

        notificacionServicio.notificarDevolucionHerramientaPendiente(
                prestamo.idTecnico(),
                prestamo.codigoOt(),
                prestamo.codigoOem(),
                prestamo.descripcionTecnica(),
                prestamo.cantidadPendiente(),
                prestamo.servicioTerminado()
        );
        return prestamo;
    }

    @Transactional
    public MovimientoKardex registrarDevolucionHerramienta(
            Long idInsumo,
            Integer cantidadDevuelta,
            String codigoOt,
            String observaciones,
            Long idUsuarioAlmacen
    ) {
        if (cantidadDevuelta == null || cantidadDevuelta <= 0) {
            throw new IllegalArgumentException("La cantidad devuelta debe ser mayor a cero.");
        }
        if (codigoOt == null || codigoOt.isBlank()) {
            throw new IllegalArgumentException("Debe indicar el código de Orden de Trabajo (OT) activa.");
        }

        String otNorm = codigoOt.trim().toUpperCase();
        PrestamoHerramientaDto prestamo = listarPrestamosActivosHerramientas().stream()
                .filter(p -> p.codigoOt().equalsIgnoreCase(otNorm) && p.idInsumo().equals(idInsumo))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException(
                        "No existe una herramienta pendiente de devolución para la OT " + otNorm + "."));

        if (cantidadDevuelta > prestamo.cantidadPendiente()) {
            throw new IllegalArgumentException(
                    "La cantidad devuelta (" + cantidadDevuelta + ") supera el saldo pendiente de la OT "
                            + otNorm + " (" + prestamo.cantidadPendiente() + " " + prestamo.unidadMedida() + ").");
        }

        InsumoHerramienta herramienta = insumoRepositorio.findById(idInsumo)
                .orElseThrow(() -> new IllegalArgumentException("Herramienta no encontrada con ID: " + idInsumo));

        if (herramienta.getTipoItem() != TipoItem.HERRAMIENTA) {
            throw new IllegalArgumentException(
                    "El ítem " + herramienta.getCodigoOem() + " es un REPUESTO; solo las HERRAMIENTAS admiten devolución.");
        }

        Usuario usuario = usuarioRepositorio.findById(idUsuarioAlmacen)
                .orElseThrow(() -> new IllegalArgumentException("Usuario de almacén no encontrado."));

        int nuevoSaldo = herramienta.getStockActual() + cantidadDevuelta;
        herramienta.setStockActual(nuevoSaldo);
        insumoRepositorio.save(herramienta);

        MovimientoKardex devolucion = new MovimientoKardex();
        devolucion.setInsumo(herramienta);
        devolucion.setUsuario(usuario);
        devolucion.setTipoMovimiento(TipoMovimientoKardex.DEVOLUCION_HERRAMIENTA);
        devolucion.setCantidad(cantidadDevuelta);
        devolucion.setStockSaldo(nuevoSaldo);
        devolucion.setDocumentoReferencia("DEV-" + otNorm);
        devolucion.setMotivoJustificacion(
                observaciones != null && !observaciones.isBlank()
                        ? observaciones.trim()
                        : "Retorno de herramienta en buenas condiciones desde " + otNorm
        );

        return kardexRepositorio.save(devolucion);
    }

    @Transactional(readOnly = true)
    public ValeDespachoDto construirValeDespacho(PedidoMaterial pedido) {
        return new ValeDespachoDto(
                "VD-" + pedido.getCodigoOt(),
                pedido.getCodigoOt(),
                pedido.getTecnico().getNombreCompleto(),
                LocalDateTime.now().format(FORMATO_FECHA),
                pedido.getEstadoPedido(),
                pedido.getObservaciones(),
                pedido.getDetalles()
        );
    }

    @Transactional(readOnly = true)
    public byte[] exportarValeDespachoPdf(Long idPedido) {
        PedidoMaterial pedido = buscarPedidoPorId(idPedido);
        ValeDespachoDto vale = construirValeDespacho(pedido);

        try (ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            Document document = new Document(PageSize.A4, 32, 32, 32, 32);
            PdfWriter.getInstance(document, baos);
            document.open();

            Color navy = new Color(15, 41, 66);
            Color steel = new Color(30, 78, 121);

            Font titleFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 14, navy);
            Font bodyFont = FontFactory.getFont(FontFactory.HELVETICA, 9.5f, Color.DARK_GRAY);
            Font headerFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 8.5f, Color.WHITE);
            Font cellFont = FontFactory.getFont(FontFactory.HELVETICA, 8.5f, Color.BLACK);

            Paragraph title = new Paragraph("FLUITRONIC S.A.C. — VALE DE DESPACHO " + vale.numeroVale(), titleFont);
            title.setSpacingAfter(6f);
            document.add(title);

            Paragraph info = new Paragraph(
                    "Orden de Trabajo: " + vale.codigoOt()
                            + "  |  Técnico: " + vale.tecnicoSolicitante()
                            + "  |  Fecha: " + vale.fechaEmision(),
                    bodyFont
            );
            info.setSpacingAfter(12f);
            document.add(info);

            PdfPTable table = new PdfPTable(new float[]{1.6f, 1.3f, 3.6f, 1.3f, 1.1f, 1.1f});
            table.setWidthPercentage(100);

            String[] headers = {"Código OEM", "Tipo", "Descripción Técnica", "Anaquel", "Solicitado", "Despachado"};
            for (String h : headers) {
                PdfPCell c = new PdfPCell(new Phrase(h, headerFont));
                c.setBackgroundColor(steel);
                c.setPadding(5f);
                table.addCell(c);
            }

            for (DetallePedido d : vale.itemsDespachados()) {
                String oem = d.getInsumo() != null ? d.getInsumo().getCodigoOem() : "NUEVO";
                String tipo = d.getInsumo() != null ? d.getInsumo().getTipoItem().name() : "POR COTIZAR";
                String desc = d.getInsumo() != null ? d.getInsumo().getDescripcionTecnica() : d.getDatosReferencialesNuevo();
                String anaquel = d.getInsumo() != null ? d.getInsumo().getUbicacionAnaquel() : "-";
                String unidad = d.getInsumo() != null ? d.getInsumo().getUnidadMedida() : "UND";

                table.addCell(new PdfPCell(new Phrase(oem, cellFont)));
                table.addCell(new PdfPCell(new Phrase(tipo, cellFont)));
                table.addCell(new PdfPCell(new Phrase(desc != null ? desc : "-", cellFont)));
                table.addCell(new PdfPCell(new Phrase(anaquel, cellFont)));
                table.addCell(new PdfPCell(new Phrase(d.getCantidadSolicitada() + " " + unidad, cellFont)));
                table.addCell(new PdfPCell(new Phrase(d.getCantidadDespachada() + " " + unidad, cellFont)));
            }

            document.add(table);

            Paragraph firmas = new Paragraph(
                    "\n\n\n_______________________________                    _______________________________\n"
                            + "      Entregado por: Jefe de Almacén                         Recibido por: " + vale.tecnicoSolicitante(),
                    bodyFont
            );
            firmas.setSpacingBefore(24f);
            document.add(firmas);

            document.close();
            return baos.toByteArray();
        } catch (DocumentException | IOException ex) {
            throw new IllegalStateException("Error generando PDF del Vale de Despacho.", ex);
        }
    }
}
