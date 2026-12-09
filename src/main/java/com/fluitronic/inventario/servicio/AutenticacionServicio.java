package com.fluitronic.inventario.servicio;

import com.fluitronic.inventario.modelo.Usuario;
import com.fluitronic.inventario.repositorio.UsuarioRepositorio;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class AutenticacionServicio implements UserDetailsService {

    private static final Logger log = LoggerFactory.getLogger(AutenticacionServicio.class);
    private static final int VIGENCIA_MINUTOS = 10;
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final UsuarioRepositorio usuarioRepositorio;
    private final PasswordEncoder passwordEncoder;

    private final Map<String, CodigoTemporal> codigosActivos = new ConcurrentHashMap<>();

    public AutenticacionServicio(UsuarioRepositorio usuarioRepositorio, PasswordEncoder passwordEncoder) {
        this.usuarioRepositorio = usuarioRepositorio;
        this.passwordEncoder = passwordEncoder;
    }

    private record CodigoTemporal(String codigo, LocalDateTime expiraEn) {
        boolean estaVencido() {
            return LocalDateTime.now().isAfter(expiraEn);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String correoElectronico) throws UsernameNotFoundException {
        Usuario usuario = usuarioRepositorio
                .findByCorreoElectronicoIgnoreCase(correoElectronico.trim())
                .orElseThrow(() -> new UsernameNotFoundException(
                        "No existe un usuario registrado con el correo: " + correoElectronico));

        if (!Boolean.TRUE.equals(usuario.getEstadoActivo())) {
            throw new DisabledException("La cuenta se encuentra desactivada. Contacte al Administrador.");
        }

        SimpleGrantedAuthority authority = new SimpleGrantedAuthority("ROLE_" + usuario.getRol().name());

        return User.builder()
                .username(usuario.getCorreoElectronico())
                .password(usuario.getPasswordHash())
                .authorities(List.of(authority))
                .disabled(false)
                .accountExpired(false)
                .accountLocked(false)
                .credentialsExpired(false)
                .build();
    }

    @Transactional(readOnly = true)
    public Usuario obtenerUsuarioPorCorreo(String correoElectronico) {
        return usuarioRepositorio.findByCorreoElectronicoIgnoreCase(correoElectronico.trim())
                .orElseThrow(() -> new IllegalArgumentException(
                        "Usuario no encontrado para el correo: " + correoElectronico));
    }

    @Transactional(readOnly = true)
    public void solicitarCodigoRecuperacion(String correoElectronico) {
        if (correoElectronico == null || correoElectronico.isBlank()) {
            throw new IllegalArgumentException("Debe ingresar un correo electrónico válido.");
        }

        String correoNormalizado = correoElectronico.trim().toLowerCase();
        Usuario usuario = usuarioRepositorio.findByCorreoElectronicoIgnoreCase(correoNormalizado)
                .orElseThrow(() -> new IllegalArgumentException(
                        "No existe una cuenta registrada con el correo ingresado."));

        if (!Boolean.TRUE.equals(usuario.getEstadoActivo())) {
            throw new IllegalStateException("La cuenta está desactivada y no puede recuperar contraseña.");
        }

        String codigo = String.format("%06d", SECURE_RANDOM.nextInt(1_000_000));
        LocalDateTime expiraEn = LocalDateTime.now().plusMinutes(VIGENCIA_MINUTOS);
        codigosActivos.put(correoNormalizado, new CodigoTemporal(codigo, expiraEn));

        log.info("==================================================================");
        log.info("[FLUITRONIC CUS-01] CÓDIGO TEMPORAL DE RECUPERACIÓN DE CONTRASEÑA");
        log.info("Usuario : {} ({})", usuario.getNombreCompleto(), usuario.getCorreoElectronico());
        log.info("Código  : {}", codigo);
        log.info("Vigencia: {} minutos (expira {})", VIGENCIA_MINUTOS, expiraEn);
        log.info("==================================================================");
    }

    @Transactional
    public void confirmarRecuperacionPassword(String correoElectronico, String codigoIngresado, String nuevaPassword) {
        if (correoElectronico == null || codigoIngresado == null || nuevaPassword == null) {
            throw new IllegalArgumentException("Todos los campos de recuperación son obligatorios.");
        }
        if (nuevaPassword.trim().length() < 8) {
            throw new IllegalArgumentException("La nueva contraseña debe tener al menos 8 caracteres.");
        }

        String correoNormalizado = correoElectronico.trim().toLowerCase();
        CodigoTemporal registro = codigosActivos.get(correoNormalizado);
        if (registro == null) {
            throw new IllegalArgumentException("No existe un código de recuperación activo para este correo.");
        }
        if (registro.estaVencido()) {
            codigosActivos.remove(correoNormalizado);
            throw new IllegalArgumentException("El código temporal ha expirado (vigencia máxima 10 minutos).");
        }
        if (!registro.codigo().equals(codigoIngresado.trim())) {
            throw new IllegalArgumentException("El código temporal ingresado es incorrecto.");
        }

        Usuario usuario = usuarioRepositorio.findByCorreoElectronicoIgnoreCase(correoNormalizado)
                .orElseThrow(() -> new IllegalArgumentException("Cuenta de usuario no encontrada."));

        usuario.setPasswordHash(passwordEncoder.encode(nuevaPassword));
        usuarioRepositorio.save(usuario);
        codigosActivos.remove(correoNormalizado);

        log.info("[FLUITRONIC CUS-01] Contraseña actualizada correctamente para {}", usuario.getCorreoElectronico());
    }
}
