package com.fluitronic.inventario.repositorio;

import com.fluitronic.inventario.modelo.RolUsuario;
import com.fluitronic.inventario.modelo.Usuario;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface UsuarioRepositorio extends JpaRepository<Usuario, Long> {

    Optional<Usuario> findByCorreoElectronicoIgnoreCase(String correoElectronico);

    boolean existsByCorreoElectronicoIgnoreCase(String correoElectronico);

    List<Usuario> findByRolAndEstadoActivoTrue(RolUsuario rol);

    List<Usuario> findAllByOrderByIdUsuarioAsc();
}
