package com.proyecto.servicios.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record CodigoPostalRequestDTO(@NotBlank @Pattern(regexp = "[0-9]{5}") String codigoPostal) {}
