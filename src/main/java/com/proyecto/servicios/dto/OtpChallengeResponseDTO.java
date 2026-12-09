package com.proyecto.servicios.dto;

import java.time.Instant;
import java.util.UUID;

public record OtpChallengeResponseDTO(UUID desafioId, String correoEnmascarado,
                                     String plataforma, boolean requiereOtp,
                                     int expiresIn, Instant expiresAt,
                                     int intentosRestantes, int reenviosRestantes) {}
