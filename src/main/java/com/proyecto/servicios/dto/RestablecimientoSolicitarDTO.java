package com.proyecto.servicios.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public record RestablecimientoSolicitarDTO(@NotBlank @Email String correo) {}
