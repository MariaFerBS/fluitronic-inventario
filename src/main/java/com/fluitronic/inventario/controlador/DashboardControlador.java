package com.fluitronic.inventario.controlador;

import com.fluitronic.inventario.modelo.*;
import com.fluitronic.inventario.servicio.AtencionPedidosServicio;
import com.fluitronic.inventario.servicio.AutenticacionServicio;
import com.fluitronic.inventario.servicio.InventarioServicio;
import com.fluitronic.inventario.servicio.RequerimientoCompraServicio;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

import java.util.List;

@Controller
@RequestMapping("/dashboard")
@PreAuthorize("hasAnyRole('ADMINISTRADOR', 'JEFE_ALMACEN')")
public class DashboardControlador {

    private final AutenticacionServicio autenticacionServicio;
    private final InventarioServicio inventarioServicio;
    private final AtencionPedidosServicio atencionPedidosServicio;
    private final RequerimientoCompraServicio requerimientoCompraServicio;

    public DashboardControlador(
            AutenticacionServicio autenticacionServicio,
            InventarioServicio inventarioServicio,
            AtencionPedidosServicio atencionPedidosServicio,
            RequerimientoCompraServicio requerimientoCompraServicio
    ) {
        this.autenticacionServicio = autenticacionServicio;
        this.inventarioServicio = inventarioServicio;
        this.atencionPedidosServicio = atencionPedidosServicio;
        this.requerimientoCompraServicio = requerimientoCompraServicio;
    }

    @GetMapping
    public String verDashboard(Authentication authentication, Model model) {
        Usuario usuarioActual = autenticacionServicio.obtenerUsuarioPorCorreo(authentication.getName());

        List<InsumoHerramienta> catalogo = inventarioServicio.consultarCatalogo(null, null, null);
        List<InsumoHerramienta> insumosCriticos = inventarioServicio.listarInsumosConStockBajo();
        List<PedidoMaterial> pedidos = atencionPedidosServicio.listarBandejaAlmacen();
        List<AtencionPedidosServicio.PrestamoHerramientaDto> prestamosActivos =
                atencionPedidosServicio.listarPrestamosActivosHerramientas();
        List<SolicitudCompra> solicitudes = requerimientoCompraServicio.listarTodas();
        List<MovimientoKardex> kardex = inventarioServicio.consultarKardex(null, null, null, null);

        long totalRepuestos = catalogo.stream()
                .filter(i -> i.getTipoItem() == TipoItem.REPUESTO)
                .count();
        long totalHerramientas = catalogo.stream()
                .filter(i -> i.getTipoItem() == TipoItem.HERRAMIENTA)
                .count();

        long pedidosPendientes = pedidos.stream()
                .filter(p -> p.getEstadoPedido() == EstadoPedido.PENDIENTE)
                .count();
        long pedidosIncompletos = pedidos.stream()
                .filter(p -> p.getEstadoPedido() == EstadoPedido.INCOMPLETO)
                .count();
        long pedidosListos = pedidos.stream()
                .filter(p -> p.getEstadoPedido() == EstadoPedido.LISTO)
                .count();
        long pedidosDespachados = pedidos.stream()
                .filter(p -> p.getEstadoPedido() == EstadoPedido.DESPACHADO)
                .count();

        int herramientasPendientesTotal = prestamosActivos.stream()
                .mapToInt(AtencionPedidosServicio.PrestamoHerramientaDto::cantidadPendiente)
                .sum();
        long herramientasOtsTerminadas = prestamosActivos.stream()
                .filter(AtencionPedidosServicio.PrestamoHerramientaDto::servicioTerminado)
                .count();

        long reqBorrador = solicitudes.stream()
                .filter(s -> s.getEstado() == EstadoSolicitudCompra.BORRADOR)
                .count();
        long reqEmitidas = solicitudes.stream()
                .filter(s -> s.getEstado() == EstadoSolicitudCompra.EMITIDA)
                .count();
        long reqAtendidas = solicitudes.stream()
                .filter(s -> s.getEstado() == EstadoSolicitudCompra.ATENDIDA)
                .count();

        model.addAttribute("usuarioActual", usuarioActual);
        model.addAttribute("totalItems", catalogo.size());
        model.addAttribute("totalRepuestos", totalRepuestos);
        model.addAttribute("totalHerramientas", totalHerramientas);
        model.addAttribute("insumosCriticos", insumosCriticos);
        model.addAttribute("pedidosPendientes", pedidosPendientes);
        model.addAttribute("pedidosIncompletos", pedidosIncompletos);
        model.addAttribute("pedidosListos", pedidosListos);
        model.addAttribute("pedidosDespachados", pedidosDespachados);
        model.addAttribute("prestamosActivos", prestamosActivos);
        model.addAttribute("herramientasPendientesTotal", herramientasPendientesTotal);
        model.addAttribute("herramientasOtsTerminadas", herramientasOtsTerminadas);
        model.addAttribute("solicitudesCompra", solicitudes);
        model.addAttribute("reqBorrador", reqBorrador);
        model.addAttribute("reqEmitidas", reqEmitidas);
        model.addAttribute("reqAtendidas", reqAtendidas);
        model.addAttribute("ultimosMovimientos", kardex.stream().limit(10).toList());
        return "dashboard";
    }
}
