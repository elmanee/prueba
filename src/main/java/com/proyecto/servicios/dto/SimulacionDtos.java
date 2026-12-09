package com.proyecto.servicios.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

public final class SimulacionDtos {
    private SimulacionDtos() {}

    public enum Escenario {
        EXITO,
        RECHAZO,
        TIMEOUT_APLICADO,
        TIMEOUT_NO_APLICADO
    }

    public record FondeoRequest(
            @NotNull @Positive @DecimalMin("1.00") BigDecimal monto) {}

    public record CrearPagoRequest(
            @NotNull @Positive Long cuentaId,
            @NotBlank @Size(max = 50) String idServicio,
            @NotBlank @Size(max = 50) String idProducto,
            @NotBlank @Size(min = 5, max = 100) String destino,
            @NotNull @Positive @DecimalMin("1.00") BigDecimal monto,
            @NotNull Escenario escenario) {}

    public record CuentaSimulada(
            Long cuentaId,
            String terminacion,
            String moneda) {}

    public record SaldoSimulado(
            Long cuentaId,
            String terminacion,
            String moneda,
            BigDecimal contabilizado,
            BigDecimal reservado,
            BigDecimal disponible,
            boolean saldoFicticio) {}

    public record ProductoSimulado(
            String idServicio,
            String idProducto,
            String nombre,
            String descripcion,
            String categoria,
            String destino,
            BigDecimal montoMinimo,
            BigDecimal montoMaximo,
            BigDecimal montoFijo,
            boolean disponible) {}

    public record ClienteDestinoFondeo(
            Long clienteId,
            String nombreCompleto) {}

    public record CuentaDestinoFondeo(
            Long cuentaId,
            String terminacion,
            String moneda,
            String tipoCuenta) {}

    public record PagoSimulado(
            UUID id,
            String estado,
            String idServicio,
            String idProducto,
            String nombreProducto,
            String leyendaProducto,
            String referenciaInternaUpc,
            String destinoEnmascarado,
            BigDecimal monto,
            BigDecimal saldoDisponible,
            LocalDateTime creadoEn,
            boolean simulado,
            String mensaje) {}

    public record TicketSimulado(
            UUID folio,
            UUID pagoId,
            String resultado,
            String idServicio,
            String idProducto,
            String nombreProducto,
            String leyendaProducto,
            String referenciaInternaUpc,
            String destinoEnmascarado,
            BigDecimal monto,
            LocalDateTime creadoEn,
            boolean simulado) {}
}
