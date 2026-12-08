package com.proyecto.servicios.service;

import com.proyecto.servicios.entity.Usuario;
import com.proyecto.servicios.repository.UsuarioRepository;
import com.proyecto.servicios.security.UsuarioPrincipal;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class CustomUserDetailsService implements UserDetailsService {

    private final UsuarioRepository usuarioRepository;

    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        Usuario usuario = usuarioRepository.findByCorreo(username)
                .orElseThrow(() -> new UsernameNotFoundException("Usuario no encontrado con correo: " + username));

        if ("INACTIVO".equalsIgnoreCase(usuario.getEstatus())) {
            throw new com.proyecto.servicios.exception.UsuarioInactivoException("El usuario se encuentra inactivo");
        }

        return new UsuarioPrincipal(usuario.getCorreo(), usuario.getPasswordHash(),
                usuario.getRol(), usuario.getVersionToken(), usuario.getId(),
                Boolean.TRUE.equals(usuario.getPermisoEdicionClientes()),
                Boolean.TRUE.equals(usuario.getPermisoHistorialAjeno()),
                Boolean.TRUE.equals(usuario.getPermisoConsultaClientes()),
                Boolean.TRUE.equals(usuario.getPermisoRestablecimiento()),
                Boolean.TRUE.equals(usuario.getPermisoGestionRoles()),
                Boolean.TRUE.equals(usuario.getPermisoFondeoDemo()));
    }
}
