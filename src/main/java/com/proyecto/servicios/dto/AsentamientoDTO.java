package com.proyecto.servicios.dto;

public record AsentamientoDTO(Integer id, String codigoPostal, String colonia, String tipo,
                              Integer municipioId, String municipio, Short estadoId, String estado) {}
