package com.fluitronic.inventario.servicio;

import com.fluitronic.inventario.modelo.*;
import com.fluitronic.inventario.repositorio.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

@Service
public class IngresoAlmacenServicio {

    private static final Logger log = LoggerFactory.getLogger(IngresoAlmacenServicio.class);
    private static final Pattern PATRON_RUC_PERU = Pattern.compile("^[0-9]{11}$");

    private final InsumoRepositorio insumoRepositorio;
    private final ProveedorRepositorio proveedorRepositorio;
    private final InsumoProveedorRepositorio insumoProveedorRepositorio;
    private final KardexRepositorio kardexRepositorio;
    private final PedidoRepositorio pedidoRepositorio;
    private final UsuarioRepositorio usuarioRepositorio;
    private final NotificacionServicio notificacionServicio;

    public IngresoAlmacenServicio(
            InsumoRepositorio insumoRepositorio,
            ProveedorRepositorio proveedorRepositorio,
            InsumoProveedorRepositorio insumoProveedorRepositorio,
            KardexRepositorio kardexRepositorio,
            PedidoRepositorio pedidoRepositorio,
            UsuarioRepositorio usuarioRepositorio,
            NotificacionServicio notificacionServicio
    ) {
        this.insumoRepositorio = insumoRepositorio;
        this.proveedorRepositorio = proveedorRepositorio;
        this.insumoProveedorRepositorio = insumoProveedorRepositorio;
        this.kardexRepositorio = kardexRepositorio;
        this.pedidoRepositorio = pedidoRepositorio;
        this.usuarioRepositorio = usuarioRepositorio;
        this.notificacionServicio = notificacionServicio;
    }

    public record ResultadoIngresoAlmacen(
            InsumoHerramienta insumoActualizado,
            MovimientoKardex movimientoKardex,
            List<String> pedidosPromovidosAListo
    ) {}

    @Transactional(readOnly = true)
    public Optional<InsumoHerramienta> buscarPorCodigoOem(String codigoOem) {
        if (codigoOem == null || codigoOem.isBlank()) {
            return Optional.empty();
        }
        return insumoRepositorio.findByCodigoOemIgnoreCase(codigoOem.trim());
    }

    @Transactional(readOnly = true)
    public List<InsumoProveedor> listarProveedoresDeInsumo(Long idInsumo) {
        return insumoProveedorRepositorio.findByInsumoIdInsumoOrderByEsProveedorPreferenteDescPrecioReferencialAsc(idInsumo);
    }

    @Transactional
    public InsumoHerramienta registrarNuevoInsumo(
            String codigoOem,
            TipoItem tipoItem,
            String descripcionTecnica,
            String marca,
            String unidadMedida,
            Integer stockMinimo,
            String ubicacionAnaquel
    ) {
        String oemNormalizado = codigoOem == null ? "" : codigoOem.trim().toUpperCase();
        if (oemNormalizado.isBlank()) {
            throw new IllegalArgumentException("El código OEM es obligatorio.");
        }
        if (tipoItem == null) {
            throw new IllegalArgumentException("Debe indicar si el ítem es REPUESTO o HERRAMIENTA.");
        }
        if (insumoRepositorio.existsByCodigoOemIgnoreCase(oemNormalizado)) {
            throw new IllegalArgumentException("Ya existe un ítem registrado con el código OEM: " + oemNormalizado);
        }

        InsumoHerramienta insumo = new InsumoHerramienta();
        insumo.setCodigoOem(oemNormalizado);
        insumo.setTipoItem(tipoItem);
        insumo.setDescripcionTecnica(descripcionTecnica.trim());
        insumo.setMarca(marca.trim());
        insumo.setUnidadMedida(unidadMedida.trim().toUpperCase());
        insumo.setStockActual(0);
        insumo.setStockMinimo(stockMinimo != null && stockMinimo >= 0 ? stockMinimo : 0);
        insumo.setUbicacionAnaquel(ubicacionAnaquel.trim().toUpperCase());
        insumo.setEstadoActivo(true);

        return insumoRepositorio.save(insumo);
    }

    @Transactional
    public Proveedor registrarOActualizarProveedor(
            Long idProveedorOpcional,
            String ruc,
            String razonSocial,
            String nombreContacto,
            String telefonoContacto,
            String correoContacto,
            String direccion,
            Boolean estadoActivo
    ) {
        String rucLimpio = ruc == null ? "" : ruc.trim();
        if (!PATRON_RUC_PERU.matcher(rucLimpio).matches()) {
            throw new IllegalArgumentException("El RUC peruano debe contener exactamente 11 dígitos numéricos.");
        }

        Proveedor proveedor;
        if (idProveedorOpcional != null) {
            proveedor = proveedorRepositorio.findById(idProveedorOpcional)
                    .orElseThrow(() -> new IllegalArgumentException("Proveedor no encontrado con ID: " + idProveedorOpcional));
            if (!proveedor.getRuc().equals(rucLimpio) && proveedorRepositorio.existsByRuc(rucLimpio)) {
                throw new IllegalArgumentException("Ya existe otro proveedor registrado con el RUC: " + rucLimpio);
            }
        } else {
            if (proveedorRepositorio.existsByRuc(rucLimpio)) {
                throw new IllegalArgumentException("Ya existe un proveedor registrado con el RUC: " + rucLimpio);
            }
            proveedor = new Proveedor();
            proveedor.setEstadoActivo(true);
        }

        proveedor.setRuc(rucLimpio);
        proveedor.setRazonSocial(razonSocial.trim());
        proveedor.setNombreContacto(nombreContacto.trim());
        proveedor.setTelefonoContacto(telefonoContacto.trim());
        proveedor.setCorreoContacto(correoContacto.trim());
        proveedor.setDireccion(direccion.trim());
        if (estadoActivo != null) {
            proveedor.setEstadoActivo(estadoActivo);
        }

        return proveedorRepositorio.save(proveedor);
    }

    @Transactional
    public InsumoProveedor vincularProveedorAInsumo(
            Long idInsumo,
            Long idProveedor,
            String codigoParteProveedor,
            BigDecimal precioReferencial,
            Integer tiempoEntregaDias,
            boolean esProveedorPreferente
    ) {
        InsumoHerramienta insumo = insumoRepositorio.findById(idInsumo)
                .orElseThrow(() -> new IllegalArgumentException("Insumo no encontrado con ID: " + idInsumo));
        Proveedor proveedor = proveedorRepositorio.findById(idProveedor)
                .orElseThrow(() -> new IllegalArgumentException("Proveedor no encontrado con ID: " + idProveedor));

        if (precioReferencial == null || precioReferencial.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("El precio referencial no puede ser negativo.");
        }
        if (tiempoEntregaDias == null || tiempoEntregaDias < 1) {
            throw new IllegalArgumentException("El tiempo de entrega debe ser al menos 1 día.");
        }

        if (esProveedorPreferente) {
            insumoProveedorRepositorio.limpiarPreferentePorInsumo(idInsumo);
        }

        InsumoProveedor relacion = insumoProveedorRepositorio
                .findByInsumoIdInsumoAndProveedorIdProveedor(idInsumo, idProveedor)
                .orElseGet(() -> {
                    InsumoProveedor nueva = new InsumoProveedor();
                    nueva.setInsumo(insumo);
                    nueva.setProveedor(proveedor);
                    return nueva;
                });

        relacion.setCodigoParteProveedor(codigoParteProveedor.trim());
        relacion.setPrecioReferencial(precioReferencial);
        relacion.setTiempoEntregaDias(tiempoEntregaDias);
        relacion.setEsProveedorPreferente(esProveedorPreferente);

        return insumoProveedorRepositorio.save(relacion);
    }

    @Transactional
    public ResultadoIngresoAlmacen registrarIngresoMercaderia(
            Long idInsumo,
            Long idProveedor,
            Integer cantidadIngreso,
            String documentoReferencia,
            String motivoOpcional,
            Long idUsuarioAlmacen
    ) {
        if (cantidadIngreso == null || cantidadIngreso <= 0) {
            throw new IllegalArgumentException("La cantidad de ingreso debe ser mayor a cero.");
        }
        if (idProveedor == null) {
            throw new IllegalArgumentException("Debe seleccionar el proveedor correspondiente al producto.");
        }
        if (documentoReferencia == null || documentoReferencia.isBlank()) {
            throw new IllegalArgumentException("Debe especificar el documento de referencia (Guía/Factura).");
        }

        InsumoHerramienta insumo = insumoRepositorio.findById(idInsumo)
                .orElseThrow(() -> new IllegalArgumentException("Insumo no encontrado con ID: " + idInsumo));
        Proveedor proveedor = proveedorRepositorio.findById(idProveedor)
                .orElseThrow(() -> new IllegalArgumentException("Proveedor no encontrado con ID: " + idProveedor));
        Usuario usuario = usuarioRepositorio.findById(idUsuarioAlmacen)
                .orElseThrow(() -> new IllegalArgumentException("Usuario de almacén no encontrado."));

        // Garantiza que el proveedor quede vinculado al producto en insumo_proveedor
        boolean yaVinculado = insumoProveedorRepositorio
                .findByInsumoIdInsumoAndProveedorIdProveedor(idInsumo, idProveedor)
                .isPresent();
        if (!yaVinculado) {
            boolean esPrimero = insumoProveedorRepositorio
                    .findByInsumoIdInsumoOrderByEsProveedorPreferenteDescPrecioReferencialAsc(idInsumo)
                    .isEmpty();
            InsumoProveedor nuevoVinculo = new InsumoProveedor();
            nuevoVinculo.setInsumo(insumo);
            nuevoVinculo.setProveedor(proveedor);
            nuevoVinculo.setCodigoParteProveedor(insumo.getCodigoOem());
            nuevoVinculo.setPrecioReferencial(BigDecimal.ZERO);
            nuevoVinculo.setTiempoEntregaDias(3);
            nuevoVinculo.setEsProveedorPreferente(esPrimero);
            insumoProveedorRepositorio.save(nuevoVinculo);
        }

        int nuevoSaldo = insumo.getStockActual() + cantidadIngreso;
        insumo.setStockActual(nuevoSaldo);
        InsumoHerramienta insumoGuardado = insumoRepositorio.save(insumo);

        String notaBase = motivoOpcional != null && !motivoOpcional.isBlank()
                ? motivoOpcional.trim()
                : "Ingreso de mercadería por recepción de almacén";
        String motivoConProveedor = notaBase + " [Proveedor: " + proveedor.getRazonSocial() + " - RUC " + proveedor.getRuc() + "]";

        MovimientoKardex asiento = new MovimientoKardex();
        asiento.setInsumo(insumoGuardado);
        asiento.setUsuario(usuario);
        asiento.setProveedor(proveedor);
        asiento.setTipoMovimiento(TipoMovimientoKardex.ENTRADA);
        asiento.setCantidad(cantidadIngreso);
        asiento.setStockSaldo(nuevoSaldo);
        asiento.setDocumentoReferencia(documentoReferencia.trim());
        asiento.setMotivoJustificacion(motivoConProveedor);
        MovimientoKardex kardexGuardado = kardexRepositorio.save(asiento);

        // CUS-02: Reevaluación automática de pedidos INCOMPLETO que esperan este insumo
        List<String> pedidosPromovidos = reevaluarPedidosIncompletos(insumoGuardado, cantidadIngreso);

        return new ResultadoIngresoAlmacen(insumoGuardado, kardexGuardado, pedidosPromovidos);
    }

    private List<String> reevaluarPedidosIncompletos(InsumoHerramienta insumoIngresado, int cantidadIngresada) {
        List<PedidoMaterial> candidatos = pedidoRepositorio.findPedidosIncompletosConInsumo(insumoIngresado.getIdInsumo());
        List<String> otsPromovidas = new ArrayList<>();

        for (PedidoMaterial pedido : candidatos) {
            boolean todosCubiertos = !pedido.getDetalles().isEmpty();

            for (DetallePedido detalle : pedido.getDetalles()) {
                if (Boolean.TRUE.equals(detalle.getEsProductoNuevo()) || detalle.getInsumo() == null) {
                    todosCubiertos = false;
                    continue;
                }

                int stockDisponible = detalle.getInsumo().getIdInsumo().equals(insumoIngresado.getIdInsumo())
                        ? insumoIngresado.getStockActual()
                        : detalle.getInsumo().getStockActual();

                if (stockDisponible >= detalle.getCantidadSolicitada()) {
                    detalle.setEstadoItem(EstadoItemPedido.DISPONIBLE);
                } else {
                    detalle.setEstadoItem(EstadoItemPedido.FALTANTE);
                    todosCubiertos = false;
                }
            }

            if (todosCubiertos) {
                pedido.setEstadoPedido(EstadoPedido.LISTO);
                pedidoRepositorio.save(pedido);
                otsPromovidas.add(pedido.getCodigoOt());

                String mensaje = String.format(
                        "Ingresó stock de %s (+%d %s). Todos los materiales de la OT %s ya están disponibles y LISTOS en almacén.",
                        insumoIngresado.getCodigoOem(),
                        cantidadIngresada,
                        insumoIngresado.getUnidadMedida(),
                        pedido.getCodigoOt()
                );
                notificacionServicio.notificarPedidoListo(
                        pedido.getTecnico().getIdUsuario(),
                        pedido.getCodigoOt(),
                        mensaje
                );
                log.info("[FLUITRONIC CUS-02] Pedido {} promovido automáticamente de INCOMPLETO a LISTO", pedido.getCodigoOt());
            } else {
                pedidoRepositorio.save(pedido);
            }
        }

        return otsPromovidas;
    }
}
