package com.proyecto.servicios.service.impl;

import com.proyecto.servicios.dto.CambioPasswordRequestDTO;
import com.proyecto.servicios.dto.UsuarioResponseDTO;
import com.proyecto.servicios.dto.UsuarioSearchRequestDTO;
import com.proyecto.servicios.dto.GestionRolRequestDTO;
import com.proyecto.servicios.entity.Usuario;
import com.proyecto.servicios.exception.UsuarioNoEncontradoException;
import com.proyecto.servicios.exception.AccesoDenegadoException;
import com.proyecto.servicios.repository.UsuarioRepository;
import com.proyecto.servicios.service.UsuarioService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;
import java.util.stream.Collectors;

/**
 * Implementación del servicio de administración de usuarios.
 * Devuelve DTOs, nunca entidades JPA directamente.
 */
@Service
@RequiredArgsConstructor
public class UsuarioServiceImpl implements UsuarioService {

    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;
    private final JdbcTemplate jdbc;

    @Override
    public List<UsuarioResponseDTO> buscar(UsuarioSearchRequestDTO req, Authentication authentication) {
        // Búsqueda dinámica: si viene id, busca por id; si viene correo, por correo;
        // si viene estatus, filtra por estatus; de lo contrario devuelve todos.
        List<Usuario> usuarios;

        boolean puedeConsultarAjeno = tienePermiso(authentication, "ROLE_EJECUTIVO")
                && tienePermiso(authentication, "PERM_CONSULTA_CLIENTES");

        if (!puedeConsultarAjeno) {
            usuarios = usuarioRepository.findByCorreo(authentication.getName())
                    .map(List::of)
                    .orElseGet(List::of);
        } else if (req.getId() != null) {
            Usuario u = usuarioRepository.findById(req.getId())
                    .orElseThrow(() -> new UsuarioNoEncontradoException(
                            "Usuario no encontrado con id: " + req.getId()));
            usuarios = List.of(u);
        } else if (req.getCorreo() != null && !req.getCorreo().isBlank()) {
            Usuario u = usuarioRepository.findByCorreo(req.getCorreo())
                    .orElseThrow(() -> new UsuarioNoEncontradoException(
                            "Usuario no encontrado con correo: " + req.getCorreo()));
            usuarios = List.of(u);
        } else {
            usuarios = usuarioRepository.findAll();
        }

        // Filtro en memoria por estatus y clienteId si se especificaron
        return usuarios.stream()
                .filter(u -> req.getEstatus() == null || req.getEstatus().equalsIgnoreCase(u.getEstatus()))
                .filter(u -> req.getId() == null || req.getId().equals(u.getId()))
                .filter(u -> req.getCorreo() == null || req.getCorreo().equalsIgnoreCase(u.getCorreo()))
                .filter(u -> req.getClienteId() == null
                        || (u.getCliente() != null && req.getClienteId().equals(u.getCliente().getId())))
                .map(this::toDTO)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public void cambiarPassword(CambioPasswordRequestDTO req, Authentication authentication) {
        if (!req.getCorreo().equalsIgnoreCase(authentication.getName())) {
            throw new AccesoDenegadoException("Solo puedes cambiar la contraseña de tu propia cuenta.");
        }
        Usuario usuario = usuarioRepository.findByCorreo(authentication.getName())
                .orElseThrow(() -> new UsuarioNoEncontradoException(
                        "Usuario no encontrado con correo: " + authentication.getName()));
        usuario.setPasswordHash(passwordEncoder.encode(req.getNuevaPassword()));
        usuario.setVersionToken(usuario.getVersionToken() + 1);
        usuarioRepository.save(usuario);
        jdbc.update("DELETE FROM usuario_sesiones_activas WHERE usuario_id = ?", usuario.getId());
        jdbc.update("UPDATE usuario_desafios_otp SET verificado = TRUE WHERE usuario_id = ?", usuario.getId());
    }

    @Override
    @Transactional
    public void gestionarRol(GestionRolRequestDTO req, Authentication authentication) {
        Usuario actor = usuarioRepository.findByCorreo(authentication.getName())
                .orElseThrow(() -> new AccesoDenegadoException("No se encontró el usuario que inició sesión."));
        if (!"EJECUTIVO".equals(actor.getRol()) || !Boolean.TRUE.equals(actor.getPermisoGestionRoles())) {
            throw new AccesoDenegadoException("No tiene permiso para administrar roles.");
        }
        if (actor.getId().equals(req.getUsuarioId())) {
            throw new AccesoDenegadoException("No puedes cambiar tu propio rol o permisos.");
        }
        if ("CLIENTE".equals(req.getRol()) && (Boolean.TRUE.equals(req.getPermisoEdicionClientes())
                || Boolean.TRUE.equals(req.getPermisoHistorialAjeno())
                || Boolean.TRUE.equals(req.getPermisoConsultaClientes())
                || Boolean.TRUE.equals(req.getPermisoRestablecimiento())
                || Boolean.TRUE.equals(req.getPermisoGestionRoles())
                || Boolean.TRUE.equals(req.getPermisoFondeoDemo()))) {
            throw new IllegalArgumentException("Un usuario CLIENTE no puede recibir permisos administrativos.");
        }

        jdbc.queryForObject("SELECT id FROM gestion_control WHERE id = 1 FOR UPDATE", Integer.class);
        List<EstadoRol> objetivos = jdbc.query("""
                SELECT u.rol, u.permiso_gestion_roles
                  FROM usuarios u
                  JOIN clientes c ON c.id = u.cliente_id
                 WHERE u.id = ? AND u.estatus = 'ACTIVO' AND c.activo = TRUE
                 FOR UPDATE OF u, c
                """, (rs, row) -> new EstadoRol(rs.getString("rol"), rs.getBoolean("permiso_gestion_roles")),
                req.getUsuarioId());
        if (objetivos.isEmpty()) {
            throw new UsuarioNoEncontradoException("No se encontró un usuario activo para actualizar.");
        }

        EstadoRol anterior = objetivos.get(0);
        boolean eraAdministrador = "EJECUTIVO".equals(anterior.rol()) && anterior.permisoGestionRoles();
        boolean seraAdministrador = "EJECUTIVO".equals(req.getRol()) && req.getPermisoGestionRoles();
        if (eraAdministrador && !seraAdministrador) {
            Long otrosAdministradores = jdbc.queryForObject("""
                    SELECT COUNT(*)
                      FROM usuarios u JOIN clientes c ON c.id = u.cliente_id
                     WHERE u.id <> ? AND u.rol = 'EJECUTIVO'
                       AND u.permiso_gestion_roles = TRUE AND u.estatus = 'ACTIVO' AND c.activo = TRUE
                    """, Long.class, req.getUsuarioId());
            if (otrosAdministradores == null || otrosAdministradores == 0) {
                throw new AccesoDenegadoException("No se puede retirar el último permiso de gestión de roles.");
            }
        }

        jdbc.update("""
                UPDATE usuarios
                   SET rol = ?,
                       permiso_edicion_clientes = ?,
                       permiso_historial_ajeno = ?,
                       permiso_fondeo_demo = ?,
                       permiso_consulta_clientes = ?,
                       permiso_restablecimiento = ?,
                       permiso_gestion_roles = ?,
                       version_token = version_token + 1
                 WHERE id = ?
                """, req.getRol(), req.getPermisoEdicionClientes(), req.getPermisoHistorialAjeno(),
                req.getPermisoFondeoDemo(), req.getPermisoConsultaClientes(), req.getPermisoRestablecimiento(), req.getPermisoGestionRoles(),
                req.getUsuarioId());
        jdbc.update("DELETE FROM usuario_sesiones_activas WHERE usuario_id = ?", req.getUsuarioId());
        jdbc.update("UPDATE usuario_desafios_otp SET verificado = TRUE WHERE usuario_id = ?", req.getUsuarioId());

        if (!anterior.rol().equals(req.getRol())) {
            jdbc.update("""
                    INSERT INTO usuario_cambios_rol(usuario_id, rol_anterior, rol_nuevo, asignado_por)
                    VALUES (?, ?, ?, ?)
                    """, req.getUsuarioId(), anterior.rol(), req.getRol(), actor.getCorreo());
        }
        jdbc.update("""
                INSERT INTO auditoria_eventos(actor_usuario_id, accion, objetivo_tipo, objetivo_id, resultado, folio)
                VALUES (?, 'ACTUALIZAR_ROL_PERMISOS', 'USUARIO', ?, 'OK', ?)
                """, actor.getId(), req.getUsuarioId(), java.util.UUID.randomUUID());
    }

    // -------------------------------------------------------------------------
    // Mapeo entidad → DTO
    // -------------------------------------------------------------------------

    private UsuarioResponseDTO toDTO(Usuario u) {
        String nombreCompleto = null;
        Long clienteId = null;
        if (u.getCliente() != null) {
            clienteId = u.getCliente().getId();
            nombreCompleto = u.getCliente().getNombre() + " " + u.getCliente().getApellidoPaterno();
        }
        return UsuarioResponseDTO.builder()
                .id(u.getId())
                .correo(u.getCorreo())
                .estatus(u.getEstatus())
                .rol(u.getRol())
                .clienteId(clienteId)
                .nombreCompleto(nombreCompleto)
                .permisoEdicionClientes(Boolean.TRUE.equals(u.getPermisoEdicionClientes()))
                .permisoHistorialAjeno(Boolean.TRUE.equals(u.getPermisoHistorialAjeno()))
                .permisoConsultaClientes(Boolean.TRUE.equals(u.getPermisoConsultaClientes()))
                .permisoRestablecimiento(Boolean.TRUE.equals(u.getPermisoRestablecimiento()))
                .permisoGestionRoles(Boolean.TRUE.equals(u.getPermisoGestionRoles()))
                .permisoFondeoDemo(Boolean.TRUE.equals(u.getPermisoFondeoDemo()))
                .build();
    }

    private boolean tienePermiso(Authentication authentication, String authority) {
        return authentication.getAuthorities().stream()
                .anyMatch(item -> authority.equals(item.getAuthority()));
    }

    private record EstadoRol(String rol, boolean permisoGestionRoles) {}
}
