package com.proyecto.servicios.controller;

import com.proyecto.servicios.config.JwtTokenProvider;
import com.proyecto.servicios.dto.AuthDTO;
import com.proyecto.servicios.dto.SesionUsuarioDTO;
import com.proyecto.servicios.dto.OtpChallengeResponseDTO;
import com.proyecto.servicios.dto.OtpLoginResponseDTO;
import com.proyecto.servicios.dto.OtpVerificationDTO;
import com.proyecto.servicios.dto.OtpReenvioDTO;
import com.proyecto.servicios.dto.SesionReemplazoDTO;
import com.proyecto.servicios.dto.RestablecimientoSolicitarDTO;
import com.proyecto.servicios.dto.RestablecimientoCompletarDTO;
import com.proyecto.servicios.service.OtpSesionService;
import com.proyecto.servicios.service.RestablecimientoPasswordService;
import com.proyecto.servicios.security.UsuarioPrincipal;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthenticationManager authenticationManager;
    private final JwtTokenProvider tokenProvider;
    private final OtpSesionService otpSesionService;
    private final RestablecimientoPasswordService restablecimientoPassword;

    @PostMapping("/login")
    public ResponseEntity<OtpChallengeResponseDTO> authenticateUser(@Valid @RequestBody AuthDTO authDTO) {
        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(
                        authDTO.getCorreo(),
                        authDTO.getPassword()
                )
        );

        UsuarioPrincipal principal = (UsuarioPrincipal) authentication.getPrincipal();
        return ResponseEntity.ok(otpSesionService.iniciar(principal, authDTO.getPlataforma()));
    }

    @PostMapping("/otp/reenviar")
    public ResponseEntity<OtpChallengeResponseDTO> reenviarOtp(@Valid @RequestBody OtpReenvioDTO request) {
        return ResponseEntity.ok(otpSesionService.reenviar(request.desafioId()));
    }

    @PostMapping("/otp/verificar")
    public ResponseEntity<OtpLoginResponseDTO> verificarOtp(@Valid @RequestBody OtpVerificationDTO request) {
        return ResponseEntity.ok(otpSesionService.verificar(request));
    }

    @PostMapping("/sesion/reemplazar")
    public ResponseEntity<OtpLoginResponseDTO> reemplazarSesion(@Valid @RequestBody SesionReemplazoDTO request) {
        return ResponseEntity.ok(otpSesionService.reemplazar(request));
    }

    @PostMapping("/restablecimiento/solicitar")
    public ResponseEntity<Void> solicitarRestablecimiento(@Valid @RequestBody RestablecimientoSolicitarDTO request,
                                                          jakarta.servlet.http.HttpServletRequest httpRequest) {
        restablecimientoPassword.solicitarPublico(request.correo(), httpRequest.getRemoteAddr());
        return ResponseEntity.accepted().build();
    }

    @PostMapping("/restablecimiento/completar")
    public ResponseEntity<Void> completarRestablecimiento(@Valid @RequestBody RestablecimientoCompletarDTO request) {
        restablecimientoPassword.completar(request);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> cerrarSesion(Authentication authentication,
                                              @RequestHeader("Authorization") String authorization) {
        UsuarioPrincipal principal = (UsuarioPrincipal) authentication.getPrincipal();
        String jwt = authorization.substring("Bearer ".length());
        otpSesionService.cerrarSesion(principal.getUsuarioId(), tokenProvider.getSessionIdFromJWT(jwt));
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/me")
    public ResponseEntity<SesionUsuarioDTO> obtenerSesion(Authentication authentication) {
        UsuarioPrincipal principal = (UsuarioPrincipal) authentication.getPrincipal();
        String rol = principal.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .filter(authority -> authority.startsWith("ROLE_"))
                .map(authority -> authority.substring("ROLE_".length()))
                .findFirst()
                .orElse("CLIENTE");

        return ResponseEntity.ok(new SesionUsuarioDTO(
                principal.getUsuarioId(),
                principal.getUsername(),
                rol,
                tienePermiso(principal, "PERM_EDICION_CLIENTES"),
                tienePermiso(principal, "PERM_HISTORIAL_AJENO"),
                tienePermiso(principal, "PERM_CONSULTA_CLIENTES"),
                tienePermiso(principal, "PERM_RESTABLECIMIENTO"),
                tienePermiso(principal, "PERM_GESTION_ROLES"),
                tienePermiso(principal, "PERM_FONDEO_DEMO")));
    }

    private boolean tienePermiso(UsuarioPrincipal principal, String permiso) {
        return principal.getAuthorities().stream()
                .anyMatch(authority -> permiso.equals(authority.getAuthority()));
    }
}
