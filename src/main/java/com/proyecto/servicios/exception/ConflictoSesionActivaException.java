package com.proyecto.servicios.exception;

import com.proyecto.servicios.dto.AuthConflictResponseDTO;
import lombok.Getter;

@Getter
public class ConflictoSesionActivaException extends RuntimeException {
    private final AuthConflictResponseDTO response;

    public ConflictoSesionActivaException(AuthConflictResponseDTO response) {
        super(response.message());
        this.response = response;
    }
}
