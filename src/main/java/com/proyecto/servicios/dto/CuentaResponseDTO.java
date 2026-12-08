package com.proyecto.servicios.dto;

import java.math.BigDecimal;

public record CuentaResponseDTO(Long cuentaId, String numeroCuenta, Long clienteId,
                                BigDecimal saldo, String moneda, String tipoCuenta,
                                boolean activa) {}
