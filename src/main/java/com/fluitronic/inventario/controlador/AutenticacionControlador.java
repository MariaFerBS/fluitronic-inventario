package com.fluitronic.inventario.controlador;

import com.fluitronic.inventario.servicio.AutenticacionServicio;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class AutenticacionControlador {

    private final AutenticacionServicio autenticacionServicio;

    public AutenticacionControlador(AutenticacionServicio autenticacionServicio) {
        this.autenticacionServicio = autenticacionServicio;
    }

    @GetMapping("/")
    public String redirigirSegunRol(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()) {
            return "redirect:/login";
        }
        for (GrantedAuthority authority : authentication.getAuthorities()) {
            String rol = authority.getAuthority();
            if ("ROLE_ADMINISTRADOR".equals(rol) || "ROLE_JEFE_ALMACEN".equals(rol)) {
                return "redirect:/dashboard";
            }
            if ("ROLE_TECNICO_MANTENIMIENTO".equals(rol)) {
                return "redirect:/taller/pedidos";
            }
        }
        return "redirect:/catalogo";
    }

    @GetMapping("/login")
    public String mostrarLogin(
            @RequestParam(value = "error", required = false) String error,
            @RequestParam(value = "logout", required = false) String logout,
            @RequestParam(value = "expired", required = false) String expired,
            Authentication authentication,
            Model model
    ) {
        if (authentication != null && authentication.isAuthenticated()
                && !"anonymousUser".equals(authentication.getPrincipal())) {
            return redirigirSegunRol(authentication);
        }
        if (error != null) {
            model.addAttribute("error", "Correo o contraseña incorrectos, o cuenta desactivada.");
        }
        if (logout != null) {
            model.addAttribute("mensaje", "Sesión cerrada correctamente.");
        }
        if (expired != null) {
            model.addAttribute("error", "Su sesión expiró. Vuelva a iniciar sesión.");
        }
        return "login";
    }

    @GetMapping("/recuperar-password")
    public String mostrarRecuperarPassword(
            @RequestParam(value = "correo", required = false) String correo,
            @RequestParam(value = "paso", defaultValue = "solicitar") String paso,
            Model model
    ) {
        model.addAttribute("correo", correo != null ? correo : "");
        model.addAttribute("paso", paso);
        return "recuperar-password";
    }

    @PostMapping("/recuperar-password/solicitar")
    public String solicitarCodigoRecuperacion(
            @RequestParam("correo") String correo,
            RedirectAttributes redirectAttributes
    ) {
        try {
            autenticacionServicio.solicitarCodigoRecuperacion(correo);
            redirectAttributes.addFlashAttribute(
                    "mensaje",
                    "Código temporal de 6 dígitos generado (vigencia 10 min) e impreso en el log del servidor."
            );
            redirectAttributes.addAttribute("correo", correo.trim());
            redirectAttributes.addAttribute("paso", "confirmar");
            return "redirect:/recuperar-password";
        } catch (IllegalArgumentException | IllegalStateException ex) {
            redirectAttributes.addFlashAttribute("error", ex.getMessage());
            redirectAttributes.addAttribute("correo", correo);
            redirectAttributes.addAttribute("paso", "solicitar");
            return "redirect:/recuperar-password";
        }
    }

    @PostMapping("/recuperar-password/confirmar")
    public String confirmarRecuperacionPassword(
            @RequestParam("correo") String correo,
            @RequestParam("codigo") String codigo,
            @RequestParam("nuevaPassword") String nuevaPassword,
            RedirectAttributes redirectAttributes
    ) {
        try {
            autenticacionServicio.confirmarRecuperacionPassword(correo, codigo, nuevaPassword);
            redirectAttributes.addFlashAttribute(
                    "mensaje",
                    "Contraseña actualizada correctamente. Ya puede iniciar sesión."
            );
            return "redirect:/login";
        } catch (IllegalArgumentException | IllegalStateException ex) {
            redirectAttributes.addFlashAttribute("error", ex.getMessage());
            redirectAttributes.addAttribute("correo", correo);
            redirectAttributes.addAttribute("paso", "confirmar");
            return "redirect:/recuperar-password";
        }
    }

    @GetMapping("/acceso-denegado")
    public String accesoDenegado(Authentication authentication, Model model) {
        model.addAttribute("rutaRetorno", authentication != null ? "/" : "/login");
        model.addAttribute("error", "No tiene permisos para acceder al módulo solicitado.");
        return "login";
    }
}
