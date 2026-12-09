package com.fluitronic.inventario.servicio;

import com.fluitronic.inventario.modelo.RolUsuario;
import com.fluitronic.inventario.modelo.Usuario;
import com.fluitronic.inventario.repositorio.UsuarioRepositorio;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class UsuarioServicio {

    private final UsuarioRepositorio usuarioRepositorio;
    private final PasswordEncoder passwordEncoder;

    public UsuarioServicio(UsuarioRepositorio usuarioRepositorio, PasswordEncoder passwordEncoder) {
        this.usuarioRepositorio = usuarioRepositorio;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional(readOnly = true)
    public List<Usuario> listarTodos() {
        return usuarioRepositorio.findAllByOrderByIdUsuarioAsc();
    }

    @Transactional(readOnly = true)
    public Usuario buscarPorId(Long idUsuario) {
        return usuarioRepositorio.findById(idUsuario)
                .orElseThrow(() -> new IllegalArgumentException("Usuario no encontrado con ID: " + idUsuario));
    }

    @Transactional(readOnly = true)
    public List<Usuario> listarActivosPorRol(RolUsuario rol) {
        return usuarioRepositorio.findByRolAndEstadoActivoTrue(rol);
    }

    @Transactional
    public Usuario crearUsuario(String nombreCompleto, String correoElectronico, String passwordPlano, RolUsuario rol) {
        if (nombreCompleto == null || nombreCompleto.isBlank()) {
            throw new IllegalArgumentException("El nombre completo es obligatorio.");
        }
        if (correoElectronico == null || correoElectronico.isBlank()) {
            throw new IllegalArgumentException("El correo electrónico es obligatorio.");
        }
        if (passwordPlano == null || passwordPlano.trim().length() < 8) {
            throw new IllegalArgumentException("La contraseña inicial debe tener al menos 8 caracteres.");
        }
        if (rol == null) {
            throw new IllegalArgumentException("Debe asignar un rol válido al usuario.");
        }

        String correoNormalizado = correoElectronico.trim().toLowerCase();
        if (usuarioRepositorio.existsByCorreoElectronicoIgnoreCase(correoNormalizado)) {
            throw new IllegalArgumentException("Ya existe una cuenta registrada con el correo: " + correoNormalizado);
        }

        Usuario nuevo = new Usuario();
        nuevo.setNombreCompleto(nombreCompleto.trim());
        nuevo.setCorreoElectronico(correoNormalizado);
        nuevo.setPasswordHash(passwordEncoder.encode(passwordPlano));
        nuevo.setRol(rol);
        nuevo.setEstadoActivo(true);

        return usuarioRepositorio.save(nuevo);
    }

    @Transactional
    public Usuario actualizarUsuario(
            Long idUsuario,
            String nombreCompleto,
            String correoElectronico,
            RolUsuario rol,
            Boolean estadoActivo,
            String nuevaPasswordOpcional,
            Long idAdministradorActual
    ) {
        Usuario existente = buscarPorId(idUsuario);

        if (idAdministradorActual != null
                && idAdministradorActual.equals(idUsuario)
                && Boolean.FALSE.equals(estadoActivo)) {
            throw new IllegalStateException("No puede desactivar su propia cuenta de administrador activa.");
        }

        String correoNormalizado = correoElectronico.trim().toLowerCase();
        if (!existente.getCorreoElectronico().equalsIgnoreCase(correoNormalizado)
                && usuarioRepositorio.existsByCorreoElectronicoIgnoreCase(correoNormalizado)) {
            throw new IllegalArgumentException("El correo electrónico ya está en uso por otra cuenta.");
        }

        existente.setNombreCompleto(nombreCompleto.trim());
        existente.setCorreoElectronico(correoNormalizado);
        existente.setRol(rol);
        if (estadoActivo != null) {
            existente.setEstadoActivo(estadoActivo);
        }
        if (nuevaPasswordOpcional != null && !nuevaPasswordOpcional.isBlank()) {
            if (nuevaPasswordOpcional.trim().length() < 8) {
                throw new IllegalArgumentException("La nueva contraseña debe tener al menos 8 caracteres.");
            }
            existente.setPasswordHash(passwordEncoder.encode(nuevaPasswordOpcional));
        }

        return usuarioRepositorio.save(existente);
    }

    @Transactional
    public Usuario cambiarEstadoActivo(Long idUsuario, boolean activo, Long idAdministradorActual) {
        if (idAdministradorActual != null && idAdministradorActual.equals(idUsuario) && !activo) {
            throw new IllegalStateException("No puede desactivar su propia cuenta de administrador.");
        }
        Usuario usuario = buscarPorId(idUsuario);
        usuario.setEstadoActivo(activo);
        return usuarioRepositorio.save(usuario);
    }

    @Transactional
    public Usuario cambiarRol(Long idUsuario, RolUsuario nuevoRol) {
        if (nuevoRol == null) {
            throw new IllegalArgumentException("El rol no puede ser nulo.");
        }
        Usuario usuario = buscarPorId(idUsuario);
        usuario.setRol(nuevoRol);
        return usuarioRepositorio.save(usuario);
    }
}
