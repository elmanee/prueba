package com.proyecto.servicios.controller;

import com.proyecto.servicios.dto.AsentamientoDTO;
import com.proyecto.servicios.dto.CodigoPostalRequestDTO;
import com.proyecto.servicios.dto.OpcionCatalogoDTO;
import com.proyecto.servicios.service.CatalogoService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/catalogos")
@RequiredArgsConstructor
public class CatalogoController {
    private final CatalogoService catalogos;

    @GetMapping("/sexos") public ResponseEntity<List<OpcionCatalogoDTO>> sexos() {
        return ResponseEntity.ok(catalogos.sexos());
    }
    @GetMapping("/nacionalidades") public ResponseEntity<List<OpcionCatalogoDTO>> nacionalidades() {
        return ResponseEntity.ok(catalogos.nacionalidades());
    }
    @GetMapping("/paises") public ResponseEntity<List<OpcionCatalogoDTO>> paises() {
        return ResponseEntity.ok(catalogos.paises());
    }
    @GetMapping("/estados-civiles") public ResponseEntity<List<OpcionCatalogoDTO>> estadosCiviles() {
        return ResponseEntity.ok(catalogos.estadosCiviles());
    }
    @GetMapping("/ocupaciones") public ResponseEntity<List<OpcionCatalogoDTO>> ocupaciones() {
        return ResponseEntity.ok(List.of(new OpcionCatalogoDTO((short)1,"Administración"),
                new OpcionCatalogoDTO((short)2,"Comercio"), new OpcionCatalogoDTO((short)3,"Docencia"),
                new OpcionCatalogoDTO((short)4,"Ingeniería"), new OpcionCatalogoDTO((short)5,"Servicios")));
    }
    @PostMapping("/codigos-postales/consultar")
    public ResponseEntity<List<AsentamientoDTO>> consultarCodigoPostal(@Valid @RequestBody CodigoPostalRequestDTO request) {
        return ResponseEntity.ok(catalogos.asentamientosPorCodigoPostal(request.codigoPostal()));
    }
}
