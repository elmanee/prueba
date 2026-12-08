package com.proyecto.servicios.controller;

import com.proyecto.servicios.dto.SimulacionDtos.*;
import com.proyecto.servicios.service.simulacion.PagoSimuladoService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.List;
import java.util.UUID;

@RestController
@Profile("simulacion")
@RequestMapping("/api/simulacion")
@RequiredArgsConstructor
public class PagoSimuladoController {
    private final PagoSimuladoService pagos;

    @GetMapping("/productos")
    public List<ProductoSimulado> productos() {
        return pagos.productos();
    }

    @GetMapping("/productos/{idProducto}")
    public ProductoSimulado producto(@PathVariable String idProducto) {
        return pagos.producto(idProducto);
    }

    @GetMapping("/ejecutivo/clientes")
    public List<ClienteDestinoFondeo> clientesParaFondeo(Authentication authentication) {
        return pagos.clientesParaFondeo(authentication.getName());
    }

    @GetMapping("/ejecutivo/clientes/{clienteId}/cuentas")
    public List<CuentaDestinoFondeo> cuentasParaFondeo(Authentication authentication, @PathVariable long clienteId) {
        return pagos.cuentasParaFondeo(authentication.getName(), clienteId);
    }

    @GetMapping("/cuentas")
    public List<CuentaSimulada> cuentas(Authentication authentication) {
        return pagos.cuentas(authentication.getName());
    }

    @GetMapping("/cuentas/{cuentaId}/saldo")
    public SaldoSimulado saldo(Authentication authentication, @PathVariable long cuentaId) {
        return pagos.saldo(authentication.getName(), cuentaId);
    }

    @PostMapping("/ejecutivo/cuentas/{cuentaId}/fondear")
    public SaldoSimulado fondearComoEjecutivo(Authentication authentication, @PathVariable long cuentaId,
                                               @Valid @RequestBody FondeoRequest request) {
        return pagos.fondearComoEjecutivo(authentication.getName(), cuentaId, request);
    }

    @PostMapping("/pagos")
    public ResponseEntity<PagoSimulado> crear(Authentication authentication,
                                               @RequestHeader("Idempotency-Key") String key,
                                               @Valid @RequestBody CrearPagoRequest request) {
        PagoSimulado pago = pagos.crear(authentication.getName(), key, request);
        return ResponseEntity.accepted()
                .location(URI.create("/api/simulacion/pagos/" + pago.id()))
                .body(pago);
    }

    @PostMapping("/pagos/{id}/procesar")
    public PagoSimulado procesar(Authentication authentication, @PathVariable UUID id) {
        return pagos.procesar(authentication.getName(), id);
    }

    @GetMapping("/pagos/{id}")
    public PagoSimulado consultar(Authentication authentication, @PathVariable UUID id) {
        return pagos.consultar(authentication.getName(), id);
    }

    @GetMapping("/historial")
    public List<PagoSimulado> historial(Authentication authentication) {
        boolean historialAjeno = authentication.getAuthorities().stream()
                .anyMatch(authority -> "ROLE_EJECUTIVO".equals(authority.getAuthority()))
                && authentication.getAuthorities().stream()
                .anyMatch(authority -> "PERM_HISTORIAL_AJENO".equals(authority.getAuthority()));
        return pagos.historial(authentication.getName(), historialAjeno);
    }

    @GetMapping("/pagos/{id}/ticket")
    public TicketSimulado ticket(Authentication authentication, @PathVariable UUID id) {
        return pagos.ticket(authentication.getName(), id);
    }

    @PostMapping("/pagos/{id}/conciliar")
    public PagoSimulado conciliar(Authentication authentication, @PathVariable UUID id) {
        boolean ejecutivo = authentication.getAuthorities().stream()
                .anyMatch(authority -> "ROLE_EJECUTIVO".equals(authority.getAuthority()));
        if (ejecutivo) {
            return pagos.conciliarComoEjecutivo(id);
        }
        return pagos.conciliar(authentication.getName(), id);
    }
}
