package com.proyecto.servicios.controller;

import com.proyecto.servicios.dto.CuentaResponseDTO;
import com.proyecto.servicios.service.ClienteService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/cuentas")
@RequiredArgsConstructor
public class CuentaController {
    private final ClienteService clienteService;

    @GetMapping("/me")
    public ResponseEntity<List<CuentaResponseDTO>> obtenerCuentasPropias(Authentication authentication) {
        return ResponseEntity.ok(clienteService.obtenerCuentasPropias(authentication));
    }
}
