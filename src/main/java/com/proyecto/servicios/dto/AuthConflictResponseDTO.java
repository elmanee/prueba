package com.proyecto.servicios.dto;

import java.time.Instant;
import java.util.UUID;

public record AuthConflictResponseDTO(Instant timestamp, int status, String error,
                                     String message, Datos datos) {
    public record Datos(boolean conflictoSesion, UUID desafioId,
                        String tokenConfirmacion, String plataformaActiva,
                        String plataformaNueva, Instant sesionActivaDesde,
                        Instant expiraConfirmacionEn) {}
}
