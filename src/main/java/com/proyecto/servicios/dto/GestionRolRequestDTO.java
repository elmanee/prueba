package com.proyecto.servicios.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import lombok.Data;

@Data
public class GestionRolRequestDTO {
    @NotNull @Positive
    private Long usuarioId;

    @NotNull
    @Pattern(regexp = "CLIENTE|EJECUTIVO")
    private String rol;

    @NotNull private Boolean permisoEdicionClientes;
    @NotNull private Boolean permisoHistorialAjeno;
    @NotNull private Boolean permisoConsultaClientes;
    @NotNull private Boolean permisoRestablecimiento;
    @NotNull private Boolean permisoGestionRoles;
    @NotNull private Boolean permisoFondeoDemo;
}
