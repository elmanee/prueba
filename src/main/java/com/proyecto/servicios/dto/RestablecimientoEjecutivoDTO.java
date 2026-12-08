package com.proyecto.servicios.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record RestablecimientoEjecutivoDTO(@NotNull @Positive Long usuarioId) {}
