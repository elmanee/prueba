package com.proyecto.servicios.service;

import com.proyecto.servicios.config.JwtTokenProvider;
import com.proyecto.servicios.dto.AuthConflictResponseDTO;
import com.proyecto.servicios.dto.OtpChallengeResponseDTO;
import com.proyecto.servicios.dto.OtpLoginResponseDTO;
import com.proyecto.servicios.dto.OtpVerificationDTO;
import com.proyecto.servicios.dto.SesionReemplazoDTO;
import com.proyecto.servicios.exception.ConflictoSesionActivaException;
import com.proyecto.servicios.security.UsuarioPrincipal;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.security.SecureRandom;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Locale;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class OtpSesionService {
    private static final int OTP_SEGUNDOS = 180;
    private static final int SESION_SEGUNDOS = 7200;
    private static final int CONFIRMACION_SEGUNDOS = 120;
    private static final int MAX_INTENTOS = 3;
    private static final int MAX_REENVIOS = 3;

    private final JdbcTemplate jdbc;
    private final PasswordEncoder passwordEncoder;
    private final JavaMailSender mailSender;
    private final JwtTokenProvider tokenProvider;
    private final SecureRandom random = new SecureRandom();

    @Value("${app.otp.from:}")
    private String remitente;

    public OtpChallengeResponseDTO iniciar(UsuarioPrincipal usuario, String plataformaSolicitada) {
        validarCorreo();
        String plataforma = normalizarPlataforma(plataformaSolicitada);
        String codigo = nuevoCodigo();
        UUID desafioId = UUID.randomUUID();
        Instant vence = Instant.now().plusSeconds(OTP_SEGUNDOS);
        jdbc.update("INSERT INTO usuario_desafios_otp " +
                        "(id, usuario_id, codigo_hash, vence_en, plataforma) VALUES (?, ?, ?, ?, ?)",
                desafioId, usuario.getUsuarioId(), passwordEncoder.encode(codigo), Timestamp.from(vence), plataforma);
        try {
            enviarCodigo(usuario.getUsername(), codigo);
        } catch (RuntimeException ex) {
            jdbc.update("DELETE FROM usuario_desafios_otp WHERE id = ?", desafioId);
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "SERVICIO_CORREO_NO_DISPONIBLE: no se pudo enviar el código OTP.");
        }
        return respuestaDesafio(desafioId, usuario.getUsername(), plataforma, vence, MAX_REENVIOS);
    }

    @Transactional(noRollbackFor = ResponseStatusException.class)
    public OtpChallengeResponseDTO reenviar(UUID desafioId) {
        OtpRow otp = cargarDesafio(desafioId, true);
        validarDesafioActivo(otp);
        if (otp.reenvios >= MAX_REENVIOS) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,
                    "LIMITE_REENVIOS_OTP: se alcanzó el máximo de reenvíos para este desafío.");
        }
        UsuarioPrincipal usuario = usuarioPorId(otp.usuarioId);
        String codigo = nuevoCodigo();
        Instant vence = Instant.now().plusSeconds(OTP_SEGUNDOS);
        jdbc.update("UPDATE usuario_desafios_otp SET codigo_hash = ?, vence_en = ?, intentos = 0, " +
                        "reenvios = reenvios + 1, token_confirmacion_hash = NULL, confirmacion_expira_en = NULL " +
                        "WHERE id = ?", passwordEncoder.encode(codigo), Timestamp.from(vence), desafioId);
        try {
            validarCorreo();
            enviarCodigo(usuario.getUsername(), codigo);
        } catch (RuntimeException ex) {
            jdbc.update("UPDATE usuario_desafios_otp SET verificado = TRUE WHERE id = ?", desafioId);
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "SERVICIO_CORREO_NO_DISPONIBLE: no se pudo reenviar el código OTP.");
        }
        return respuestaDesafio(desafioId, usuario.getUsername(), otp.plataforma, vence,
                Math.max(0, MAX_REENVIOS - otp.reenvios - 1));
    }

    @Transactional(noRollbackFor = {ResponseStatusException.class, ConflictoSesionActivaException.class})
    public OtpLoginResponseDTO verificar(OtpVerificationDTO request) {
        OtpRow otp = cargarDesafio(request.desafioId(), true);
        validarDesafioActivo(otp);
        if (request.plataforma() != null && !normalizarPlataforma(request.plataforma()).equals(otp.plataforma)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "OTP_INVALIDO: la plataforma no coincide con el desafío.");
        }
        if (!passwordEncoder.matches(request.codigoOtp(), otp.hash)) {
            int intentos = otp.intentos + 1;
            jdbc.update("UPDATE usuario_desafios_otp SET intentos = ? WHERE id = ?", intentos, request.desafioId());
            if (intentos >= MAX_INTENTOS) {
                jdbc.update("UPDATE usuario_desafios_otp SET verificado = TRUE WHERE id = ?", request.desafioId());
                throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "OTP_BLOQUEADO: se agotaron los intentos disponibles.");
            }
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "OTP_INVALIDO: el código no es correcto.");
        }

        UsuarioPrincipal usuario = usuarioPorId(otp.usuarioId);
        jdbc.update("UPDATE usuario_desafios_otp SET verificado = TRUE WHERE id = ?", request.desafioId());
        ActiveSession activa = sesionActiva(otp.usuarioId, true);
        if (activa != null) {
            String tokenConfirmacion = nuevoTokenConfirmacion();
            Instant confirmacionExpira = Instant.now().plusSeconds(CONFIRMACION_SEGUNDOS);
            jdbc.update("UPDATE usuario_desafios_otp SET token_confirmacion_hash = ?, confirmacion_expira_en = ? WHERE id = ?",
                    passwordEncoder.encode(tokenConfirmacion), Timestamp.from(confirmacionExpira), request.desafioId());
            AuthConflictResponseDTO body = new AuthConflictResponseDTO(Instant.now(), 409, "Conflict",
                    "CONFLICTO_SESION_ACTIVA: confirma el cierre de la sesión anterior para continuar.",
                    new AuthConflictResponseDTO.Datos(true, request.desafioId(), tokenConfirmacion,
                            activa.plataforma, otp.plataforma, activa.creada, confirmacionExpira));
            throw new ConflictoSesionActivaException(body);
        }
        return crearSesion(usuario, otp.plataforma, otp.usuarioId);
    }

    @Transactional
    public OtpLoginResponseDTO reemplazar(SesionReemplazoDTO request) {
        if (!Boolean.TRUE.equals(request.confirmarCierre())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "confirmarCierre debe ser true para cerrar la sesión activa.");
        }
        OtpRow otp = cargarDesafio(request.desafioId(), true);
        if (!otp.verificado || otp.tokenConfirmacionHash == null || otp.confirmacionExpira == null
                || otp.confirmacionExpira.isBefore(Instant.now())
                || !passwordEncoder.matches(request.tokenConfirmacion(), otp.tokenConfirmacionHash)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,
                    "CONFIRMACION_SESION_INVALIDA: la confirmación falta, venció o no es válida.");
        }
        ActiveSession activa = sesionActiva(otp.usuarioId, true);
        if (activa == null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "La sesión anterior ya no está activa; inicia sesión nuevamente.");
        }
        UsuarioPrincipal usuario = usuarioPorId(otp.usuarioId);
        jdbc.update("UPDATE usuario_desafios_otp SET token_confirmacion_hash = NULL, confirmacion_expira_en = NULL WHERE id = ?",
                request.desafioId());
        return crearSesion(usuario, otp.plataforma, otp.usuarioId);
    }

    public boolean sesionActiva(long usuarioId, UUID sessionId) {
        Integer count = jdbc.queryForObject("SELECT COUNT(*) FROM usuario_sesiones_activas " +
                        "WHERE usuario_id = ? AND session_id = ? AND expira_en > CURRENT_TIMESTAMP",
                Integer.class, usuarioId, sessionId);
        return count != null && count > 0;
    }

    public void cerrarSesion(long usuarioId, UUID sessionId) {
        jdbc.update("DELETE FROM usuario_sesiones_activas WHERE usuario_id = ? AND session_id = ?", usuarioId, sessionId);
    }

    private OtpLoginResponseDTO crearSesion(UsuarioPrincipal usuario, String plataforma, long usuarioId) {
        UUID sessionId = UUID.randomUUID();
        Instant expira = Instant.now().plusSeconds(SESION_SEGUNDOS);
        jdbc.update("INSERT INTO usuario_sesiones_activas(usuario_id, session_id, plataforma, expira_en) " +
                        "VALUES (?, ?, ?, ?) ON CONFLICT (usuario_id) DO UPDATE SET " +
                        "session_id = EXCLUDED.session_id, plataforma = EXCLUDED.plataforma, " +
                        "creado_en = CURRENT_TIMESTAMP, expira_en = EXCLUDED.expira_en",
                usuarioId, sessionId, plataforma, Timestamp.from(expira));
        return new OtpLoginResponseDTO(tokenProvider.generateToken(usuario, sessionId), "Bearer",
                SESION_SEGUNDOS, expira, sessionId, plataforma);
    }

    private OtpRow cargarDesafio(UUID id, boolean bloquear) {
        String lock = bloquear ? " FOR UPDATE" : "";
        try {
            return jdbc.queryForObject("SELECT usuario_id, codigo_hash, vence_en, intentos, verificado, plataforma, " +
                            "reenvios, token_confirmacion_hash, confirmacion_expira_en FROM usuario_desafios_otp WHERE id = ?" + lock,
                    (rs, row) -> new OtpRow(rs.getLong("usuario_id"), rs.getString("codigo_hash"),
                            rs.getTimestamp("vence_en").toInstant(), rs.getInt("intentos"), rs.getBoolean("verificado"),
                            rs.getString("plataforma"), rs.getInt("reenvios"), rs.getString("token_confirmacion_hash"),
                            rs.getTimestamp("confirmacion_expira_en") == null ? null : rs.getTimestamp("confirmacion_expira_en").toInstant()), id);
        } catch (EmptyResultDataAccessException ex) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "OTP_INVALIDO: el desafío no existe.");
        }
    }

    private ActiveSession sesionActiva(long usuarioId, boolean bloquear) {
        String lock = bloquear ? " FOR UPDATE" : "";
        var sessions = jdbc.query("SELECT session_id, plataforma, creado_en FROM usuario_sesiones_activas " +
                        "WHERE usuario_id = ? AND expira_en > CURRENT_TIMESTAMP" + lock,
                (rs, row) -> new ActiveSession(rs.getObject("session_id", UUID.class), rs.getString("plataforma"),
                        rs.getTimestamp("creado_en").toInstant()), usuarioId);
        return sessions.isEmpty() ? null : sessions.get(0);
    }

    private void validarDesafioActivo(OtpRow otp) {
        if (otp.verificado || otp.intentos >= MAX_INTENTOS) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "OTP_BLOQUEADO: el desafío ya fue utilizado o bloqueado.");
        }
        if (otp.expira.isBefore(Instant.now())) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "OTP_EXPIRADO: solicita un nuevo código.");
        }
    }

    private OtpChallengeResponseDTO respuestaDesafio(UUID id, String correo, String plataforma,
                                                     Instant vence, int reenviosRestantes) {
        return new OtpChallengeResponseDTO(id, enmascarar(correo), plataforma, true, OTP_SEGUNDOS,
                vence, MAX_INTENTOS, reenviosRestantes);
    }

    private String normalizarPlataforma(String valor) {
        String plataforma = valor == null || valor.isBlank() ? "WEB" : valor.trim().toUpperCase(Locale.ROOT);
        if (!plataforma.equals("WEB") && !plataforma.equals("ANDROID")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "plataforma debe ser WEB o ANDROID.");
        }
        return plataforma;
    }

    private void validarCorreo() {
        if (remitente == null || remitente.isBlank()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "SERVICIO_CORREO_NO_DISPONIBLE: SMTP no está configurado.");
        }
    }

    private void enviarCodigo(String correo, String codigo) {
        SimpleMailMessage mensaje = new SimpleMailMessage();
        mensaje.setFrom(remitente);
        mensaje.setTo(correo);
        mensaje.setSubject("Código de acceso");
        mensaje.setText("Tu código de acceso es " + codigo + ". Vence en 3 minutos.");
        mailSender.send(mensaje);
    }

    private String nuevoCodigo() { return String.format("%06d", random.nextInt(1_000_000)); }

    private String nuevoTokenConfirmacion() {
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        return java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private String enmascarar(String correo) {
        int arroba = correo.indexOf('@');
        if (arroba < 1) return "***";
        String usuario = correo.substring(0, arroba);
        String dominio = correo.substring(arroba + 1);
        return usuario.charAt(0) + "***@" + dominio;
    }

    private UsuarioPrincipal usuarioPorId(long usuarioId) {
        return jdbc.queryForObject("SELECT correo, password_hash, rol, version_token, id, " +
                        "permiso_edicion_clientes, permiso_historial_ajeno, permiso_consulta_clientes, " +
                        "permiso_restablecimiento, permiso_gestion_roles, permiso_fondeo_demo " +
                        "FROM usuarios WHERE id = ? AND estatus = 'ACTIVO'",
                (rs, row) -> new UsuarioPrincipal(rs.getString("correo"), rs.getString("password_hash"),
                        rs.getString("rol"), rs.getLong("version_token"), rs.getLong("id"),
                        rs.getBoolean("permiso_edicion_clientes"), rs.getBoolean("permiso_historial_ajeno"),
                        rs.getBoolean("permiso_consulta_clientes"), rs.getBoolean("permiso_restablecimiento"),
                        rs.getBoolean("permiso_gestion_roles"), rs.getBoolean("permiso_fondeo_demo")), usuarioId);
    }

    private record OtpRow(long usuarioId, String hash, Instant expira, int intentos,
                          boolean verificado, String plataforma, int reenvios,
                          String tokenConfirmacionHash, Instant confirmacionExpira) {}
    private record ActiveSession(UUID id, String plataforma, Instant creada) {}
}
