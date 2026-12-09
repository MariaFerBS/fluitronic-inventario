package com.fluitronic.inventario.controlador;

import com.fluitronic.inventario.modelo.RolUsuario;
import com.fluitronic.inventario.modelo.Usuario;
import com.fluitronic.inventario.servicio.AutenticacionServicio;
import com.fluitronic.inventario.servicio.UsuarioServicio;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/admin/usuarios")
@PreAuthorize("hasRole('ADMINISTRADOR')")
public class UsuarioControlador {

    private final UsuarioServicio usuarioServicio;
    private final AutenticacionServicio autenticacionServicio;

    public UsuarioControlador(
            UsuarioServicio usuarioServicio,
            AutenticacionServicio autenticacionServicio
    ) {
        this.usuarioServicio = usuarioServicio;
        this.autenticacionServicio = autenticacionServicio;
    }

    @GetMapping
    public String listarUsuarios(Authentication authentication, Model model) {
        Usuario adminActual = autenticacionServicio.obtenerUsuarioPorCorreo(authentication.getName());
        model.addAttribute("usuarioActual", adminActual);
        model.addAttribute("usuarios", usuarioServicio.listarTodos());
        model.addAttribute("roles", RolUsuario.values());
        return "usuarios";
    }

    @PostMapping("/crear")
    public String crearUsuario(
            @RequestParam("nombreCompleto") String nombreCompleto,
            @RequestParam("correoElectronico") String correoElectronico,
            @RequestParam("password") String password,
            @RequestParam("rol") RolUsuario rol,
            RedirectAttributes redirectAttributes
    ) {
        try {
            Usuario creado = usuarioServicio.crearUsuario(nombreCompleto, correoElectronico, password, rol);
            redirectAttributes.addFlashAttribute(
                    "mensaje",
                    "Usuario " + creado.getNombreCompleto() + " creado con rol " + creado.getRol().name() + "."
            );
        } catch (IllegalArgumentException | IllegalStateException ex) {
            redirectAttributes.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/admin/usuarios";
    }

    @PostMapping("/{id}/editar")
    public String editarUsuario(
            @PathVariable("id") Long idUsuario,
            @RequestParam("nombreCompleto") String nombreCompleto,
            @RequestParam("correoElectronico") String correoElectronico,
            @RequestParam("rol") RolUsuario rol,
            @RequestParam(value = "estadoActivo", defaultValue = "true") Boolean estadoActivo,
            @RequestParam(value = "nuevaPassword", required = false) String nuevaPassword,
            Authentication authentication,
            RedirectAttributes redirectAttributes
    ) {
        try {
            Usuario adminActual = autenticacionServicio.obtenerUsuarioPorCorreo(authentication.getName());
            Usuario actualizado = usuarioServicio.actualizarUsuario(
                    idUsuario,
                    nombreCompleto,
                    correoElectronico,
                    rol,
                    estadoActivo,
                    nuevaPassword,
                    adminActual.getIdUsuario()
            );
            redirectAttributes.addFlashAttribute(
                    "mensaje",
                    "Cuenta de " + actualizado.getNombreCompleto() + " actualizada correctamente."
            );
        } catch (IllegalArgumentException | IllegalStateException ex) {
            redirectAttributes.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/admin/usuarios";
    }

    @PostMapping("/{id}/rol")
    public String cambiarRolUsuario(
            @PathVariable("id") Long idUsuario,
            @RequestParam("rol") RolUsuario nuevoRol,
            RedirectAttributes redirectAttributes
    ) {
        try {
            Usuario actualizado = usuarioServicio.cambiarRol(idUsuario, nuevoRol);
            redirectAttributes.addFlashAttribute(
                    "mensaje",
                    "Rol de " + actualizado.getNombreCompleto() + " cambiado a " + nuevoRol.name() + "."
            );
        } catch (IllegalArgumentException | IllegalStateException ex) {
            redirectAttributes.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/admin/usuarios";
    }

    @PostMapping("/{id}/toggle-estado")
    public String alternarEstadoUsuario(
            @PathVariable("id") Long idUsuario,
            Authentication authentication,
            RedirectAttributes redirectAttributes
    ) {
        try {
            Usuario adminActual = autenticacionServicio.obtenerUsuarioPorCorreo(authentication.getName());
            Usuario objetivo = usuarioServicio.buscarPorId(idUsuario);
            boolean nuevoEstado = !Boolean.TRUE.equals(objetivo.getEstadoActivo());

            Usuario actualizado = usuarioServicio.cambiarEstadoActivo(
                    idUsuario, nuevoEstado, adminActual.getIdUsuario());
            redirectAttributes.addFlashAttribute(
                    "mensaje",
                    "Cuenta de " + actualizado.getNombreCompleto()
                            + (nuevoEstado ? " activada." : " desactivada.")
            );
        } catch (IllegalArgumentException | IllegalStateException ex) {
            redirectAttributes.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/admin/usuarios";
    }
}
