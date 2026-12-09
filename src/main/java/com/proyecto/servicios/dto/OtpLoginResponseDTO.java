package com.proyecto.servicios.dto;

import java.time.Instant;
import java.util.UUID;

public record OtpLoginResponseDTO(String accessToken, String tokenType, int expiresIn,
                                  Instant expiresAt, UUID sesionId, String plataforma) {}
