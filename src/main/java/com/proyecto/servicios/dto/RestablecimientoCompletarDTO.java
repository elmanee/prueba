package com.proyecto.servicios.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RestablecimientoCompletarDTO(@NotBlank String token,
                                           @NotBlank @Size(min = 8, max = 72) String passwordNueva) {}
