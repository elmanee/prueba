package com.proyecto.servicios.dto;

public record SesionUsuarioDTO(
        Long usuarioId,
        String correo,
        String rol,
        boolean permisoEdicionClientes,
        boolean permisoHistorialAjeno,
        boolean permisoConsultaClientes,
        boolean permisoRestablecimiento,
        boolean permisoGestionRoles,
        boolean permisoFondeoDemo) {
}
