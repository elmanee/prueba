package com.proyecto.servicios.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record SesionReemplazoDTO(@NotNull UUID desafioId,
                                @NotBlank String tokenConfirmacion,
                                @NotNull Boolean confirmarCierre) {}
