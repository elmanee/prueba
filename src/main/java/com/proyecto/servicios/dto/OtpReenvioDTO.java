package com.proyecto.servicios.dto;

import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record OtpReenvioDTO(@NotNull UUID desafioId) {}
