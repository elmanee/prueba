package com.proyecto.servicios.dto;

public record DomicilioResponseDTO(
        Long id,
        String calle,
        String numeroExterior,
        String numeroInterior,
        String colonia,
        String codigoPostal,
        String municipio,
        String estado,
        String pais,
        Integer asentamientoId,
        Short paisId) {}
